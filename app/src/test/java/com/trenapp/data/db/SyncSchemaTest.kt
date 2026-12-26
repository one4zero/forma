package com.trenapp.data.db

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/** Учёт записей для синхронизации на настоящем SQLite: база версии 9 с данными, перенос на 10 и обычная работа. */
class SyncSchemaTest {
    private val opened = ArrayList<Connection>()

    @After
    fun close() = opened.forEach { it.close() }

    private fun schema(version: Int): JSONObject {
        val name = "schemas/com.trenapp.data.db.AppDatabase/$version.json"
        return JSONObject(listOf(name, "app/$name").map(::File).first { it.exists() }.readText()).getJSONObject("database")
    }

    /** Все запросы, которыми Room создаёт базу этой версии. */
    private fun create(version: Int): List<String> {
        val entities = schema(version).getJSONArray("entities")
        return (0 until entities.length()).map { entities.getJSONObject(it) }.flatMap { e ->
            val table = e.getString("tableName")
            val indices = e.optJSONArray("indices")
            (listOf(e.getString("createSql")) + (0 until (indices?.length() ?: 0)).map { indices!!.getJSONObject(it).getString("createSql") })
                .map { it.replace("\${TABLE_NAME}", table) }
        }
    }

    private fun Connection.run(vararg sql: String) = createStatement().use { s -> sql.forEach { s.executeUpdate(it) } }

    private fun Connection.rows(sql: String): List<List<String?>> = createStatement().use { s ->
        s.executeQuery(sql).use { r -> buildList { while (r.next()) add((1..r.metaData.columnCount).map(r::getString)) } }
    }

    private fun Connection.one(sql: String): String? = rows(sql).single().single()

    private fun Connection.install(): List<String> {
        val now = rows("SELECT name, sql FROM sqlite_master WHERE type = 'trigger' AND substr(name, 1, 5) = 'sync_'").associate { it[0]!! to it[1]!! }
        return SyncSchema.plan(now) { t -> rows("PRAGMA table_info($t)").map { it[1]!! } }.also { run(*it.toTypedArray()) }
    }

    private fun open(version: Int): Connection = DriverManager.getConnection("jdbc:sqlite::memory:").also { c ->
        opened += c
        c.run("PRAGMA foreign_keys = ON", *create(version).toTypedArray())
    }

    /** Запись со всеми обязательными столбцами: заданные значения, остальным — ноль или пустая строка. */
    private fun Connection.add(table: String, vararg values: Pair<String, Any?>): Long {
        val given = values.toMap()
        val need = rows("PRAGMA table_info($table)").filter { it[3] == "1" && it[4] == null && it[5] == "0" }.associate { it[1]!! to (if (it[2] == "TEXT") "" else 0) }
        val all = need + given
        run("INSERT OR ABORT INTO $table (${all.keys.joinToString { "`$it`" }}) VALUES (${all.values.joinToString { if (it is String) "'$it'" else "$it" }})")
        return one("SELECT last_insert_rowid()")!!.toLong()
    }

    private fun Connection.fillOld() {
        val p = add("programs", "name" to "Верх / низ", "createdAt" to 1000, "isActive" to 1)
        val d = add("program_days", "programId" to p, "name" to "Верх А")
        add("program_exercises", "dayId" to d, "exerciseId" to "bench")
        val s = add("workout_sessions", "title" to "Верх А", "startedAt" to 5000, "finishedAt" to 9000)
        add("workout_sets", "sessionId" to s, "exerciseId" to "bench", "setIndex" to 0, "isDone" to 1, "completedAt" to 6000)
        add("workout_sets", "sessionId" to s, "exerciseId" to "bench", "setIndex" to 1)
        add("plateau_steps", "kind" to "DELOAD", "appliedAt" to 7000, "closedAt" to 7500)
        add("body_metrics", "epochDay" to 20500, "weight" to 80.5)
        val rice = add("foods", "seedKey" to "rice", "name" to "Рис")
        val own = add("foods", "name" to "Омлет / мой", "isCustom" to 1, "isRecipe" to 1)
        add("recipe_ingredients", "recipeId" to own, "foodId" to rice, "grams" to 50.0)
        add("meal_entries", "epochDay" to 20500, "foodId" to rice, "name" to "Рис", "createdAt" to 8000)
        add("water_entries", "epochDay" to 20500, "ml" to 250, "createdAt" to 8100)
    }

    /** База версии 9 после обновления приложения. */
    private fun migrated(): Connection = open(9).apply {
        fillOld()
        run(*AppDatabase.SYNC_TABLES.toTypedArray(), *AppDatabase.MEASURES_TABLE.toTypedArray())
        install()
    }

    private fun Connection.sync(table: String, id: Long) =
        rows("SELECT uid, updatedAt, syncedAt, deleted FROM sync_rows WHERE tbl = '$table' AND rowKey = '$id'").singleOrNull()

    @Test
    fun `перенос создаёт те же таблицы, что ждёт Room`() {
        val sync = create(10).filter { "sync_" in it }
        assertEquals(AppDatabase.SYNC_TABLES.toSet(), sync.toSet())
        assertEquals(create(9).toSet(), create(10).toSet() - sync.toSet())
    }

    @Test
    fun `витамины продуктов — новый столбец, учёт после него продолжает работать`() {
        val c = open(10).apply { run(*AppDatabase.MEASURES_TABLE.toTypedArray()); install(); fillOld() }
        val before = c.rows("SELECT id, seedKey, name FROM foods")
        val at = c.sync("foods", 1)!![1]!!.toLong()
        c.run(AppDatabase.MICROS_COLUMN)
        // Новый столбец попал в условие «запись изменилась», поэтому триггеры ставятся заново, один раз.
        assertTrue(c.install().isNotEmpty())
        assertTrue(c.install().isEmpty())
        assertEquals(before, c.rows("SELECT id, seedKey, name FROM foods"))
        assertEquals(at, c.sync("foods", 1)!![1]!!.toLong())
        // Столбцы те же, что ждёт Room от чистой установки.
        fun columns(x: Connection) = x.rows("PRAGMA table_info(foods)").map { it.drop(1) }.toSet()
        assertEquals(columns(open(11)), columns(c))
        // Встроенная база витамины дописывает тихо, а человек — правкой, которая уйдёт на другой телефон.
        c.quietly { c.run("UPDATE foods SET micros = 'a=1' WHERE id = 1") }
        assertEquals(at, c.sync("foods", 1)!![1]!!.toLong())
        c.run("UPDATE foods SET micros = 'a=2' WHERE id = 1")
        assertTrue(c.sync("foods", 1)!![1]!!.toLong() > at)
    }

    @Test
    fun `программа помнит, под что собрана, прежние записи не меняются`() {
        assertEquals(13, AppDatabase.VERSION)
        val c = open(12).apply { fillOld(); install() }
        val before = c.rows("SELECT * FROM programs")
        val at = c.sync("programs", 1)!![1]
        c.run(*AppDatabase.SETUP_COLUMNS.toTypedArray())
        assertTrue(c.install().isNotEmpty())
        fun columns(x: Connection) = x.rows("PRAGMA table_info(programs)").map { it.drop(1) }.toSet()
        assertEquals(columns(open(13)), columns(c))
        assertEquals(before, c.rows("SELECT * FROM programs").map { it.dropLast(3) })
        assertEquals("|", c.one("SELECT place || '|' || accent || gear FROM programs"))
        assertEquals(at, c.sync("programs", 1)!![1])
        c.run("UPDATE programs SET place = 'HOME'")
        assertTrue(c.sync("programs", 1)!![1]!!.toLong() > at!!.toLong())
    }

    @Test
    fun `замеры — новая таблица, прежние записи не меняются`() {
        val c = open(11).apply { fillOld(); run(*AppDatabase.MEASURES_TABLE.toTypedArray()); install() }
        fun columns(x: Connection) = x.rows("PRAGMA table_info(body_measures)")
        fun indices(x: Connection) = x.rows("SELECT sql FROM sqlite_master WHERE type = 'index' AND tbl_name = 'body_measures'")
        assertEquals(columns(open(12)), columns(c))
        assertEquals(indices(open(12)), indices(c))
        assertEquals("80.5", c.one("SELECT weight FROM body_metrics"))
        val id = c.add("body_measures", "epochDay" to 20500, "waist" to 88.5)
        assertEquals("day-20500", c.sync("body_measures", id)!![0])
        val at = c.sync("body_measures", id)!![1]!!.toLong()
        c.run("UPDATE body_measures SET calf = 38")
        assertTrue(c.sync("body_measures", id)!![1]!!.toLong() > at)
    }

    @Test
    fun `у каждой прежней записи появляется учёт, данные не меняются`() {
        val before = open(9).apply { fillOld() }
        val c = migrated()
        SyncSchema.tables.filter { it.name != "body_measures" }.forEach { t ->
            assertEquals(t.name, before.rows("SELECT * FROM ${t.name}"), c.rows("SELECT * FROM ${t.name}"))
            assertEquals(t.name, c.one("SELECT count(*) FROM ${t.name}"), c.one("SELECT count(*) FROM sync_rows WHERE tbl = '${t.name}'"))
            assertEquals(t.name, "0", c.one("SELECT count(*) FROM sync_rows WHERE tbl = '${t.name}' AND (uid = '' OR updatedAt <= 0 OR syncedAt <> 0 OR deleted <> 0)"))
        }
        assertEquals(listOf("1-5000", "9000", "0", "0"), c.sync("workout_sessions", 1))
        assertEquals(listOf("1-5000", "6000", "0", "0"), c.sync("workout_sets", 1))
        assertEquals("day-20500", c.sync("body_metrics", 1)!![0])
        assertEquals("seed-rice", c.sync("foods", 1)!![0])
        // Косая черта в названии сломала бы путь к записи на сервере.
        assertEquals("0", c.one("SELECT count(*) FROM sync_rows WHERE uid LIKE '%/%'"))
    }

    @Test
    fun `одна и та же старая копия на двух телефонах даёт одинаковые номера`() {
        val all = "SELECT tbl, rowKey, uid FROM sync_rows ORDER BY tbl, rowKey"
        assertEquals(migrated().rows(all), migrated().rows(all))
    }

    @Test
    fun `новые записи с одинаковыми id на двух телефонах получают разные номера`() {
        val (a, b) = migrated() to migrated()
        val ids = listOf(a, b).map { it.add("water_entries", "epochDay" to 20501, "ml" to 300, "createdAt" to 9000) }
        assertEquals(ids[0], ids[1])
        assertNotEquals(a.sync("water_entries", ids[0])!![0], b.sync("water_entries", ids[1])!![0])
        // А день замеров и встроенный продукт — одно и то же на любом телефоне.
        val day = listOf(a, b).map { it.sync("body_metrics", it.add("body_metrics", "epochDay" to 20501))!![0] }
        assertEquals(listOf("day-20501", "day-20501"), day)
        val seed = listOf(a, b).map { it.sync("foods", it.add("foods", "seedKey" to "egg", "name" to "Яйцо"))!![0] }
        assertEquals(listOf("seed-egg", "seed-egg"), seed)
        assertEquals(32, a.sync("foods", a.add("foods", "name" to "Своё"))!![0]!!.length)
    }

    @Test
    fun `правка двигает время, сохранение без изменений — нет`() {
        val c = migrated()
        c.run("UPDATE workout_sets SET weight = 0, reps = 0 WHERE id = 1")
        assertEquals("6000", c.sync("workout_sets", 1)!![1])
        val from = System.currentTimeMillis()
        c.run("UPDATE workout_sets SET weight = 60 WHERE id = 1")
        val at = c.sync("workout_sets", 1)!![1]!!.toLong()
        assertTrue("$at", at in from - 1000..System.currentTimeMillis() + 1000)
        // null → значение тоже правка.
        c.run("UPDATE workout_sets SET rpe = 8 WHERE id = 2")
        assertTrue(c.sync("workout_sets", 2)!![1]!!.toLong() >= from - 1000)
        // Часы перевели назад: время правки всё равно растёт.
        c.run("UPDATE sync_rows SET updatedAt = 99999999999999 WHERE tbl = 'workout_sets' AND rowKey = '1'", "UPDATE workout_sets SET weight = 65 WHERE id = 1")
        assertEquals("100000000000000", c.sync("workout_sets", 1)!![1])
        // Правка всех записей сразу отмечает каждую.
        c.run("UPDATE workout_sets SET reps = 9")
        assertEquals("0", c.one("SELECT count(*) FROM sync_rows WHERE tbl = 'workout_sets' AND updatedAt < ${from - 1000}"))
    }

    @Test
    fun `удаление оставляет отметку, и у вложенных тоже`() {
        val c = migrated()
        c.run("UPDATE sync_rows SET syncedAt = updatedAt WHERE tbl <> 'workout_sets' OR rowKey = '1'")
        c.run("DELETE FROM workout_sessions WHERE id = 1")
        assertEquals("0", c.one("SELECT count(*) FROM workout_sets"))
        assertEquals("1", c.sync("workout_sessions", 1)!![3])
        assertEquals("1", c.sync("workout_sets", 1)!![3])
        // Второй подход не отправляли, но на другом телефоне он может быть из той же копии.
        assertEquals(listOf("0", "1"), c.sync("workout_sets", 2)!!.drop(2))
        assertEquals("3", c.one("SELECT count(*) FROM sync_rows WHERE deleted = 1 AND updatedAt > syncedAt"))
    }

    @Test
    fun `день взвешивания можно удалить и записать снова`() {
        val c = migrated()
        c.run("UPDATE sync_rows SET syncedAt = updatedAt", "DELETE FROM body_metrics WHERE epochDay = 20500")
        assertEquals("1", c.sync("body_metrics", 1)!![3])
        val id = c.add("body_metrics", "epochDay" to 20500, "weight" to 81.0)
        val sent = (20500 * 86_400_000L).toString()
        assertEquals(listOf("day-20500", sent, "0"), c.sync("body_metrics", id)!!.let { listOf(it[0], it[2], it[3]) })
        assertEquals("1", c.one("SELECT count(*) FROM sync_rows WHERE tbl = 'body_metrics'"))
        // Передумали ещё раз: на сервере запись есть, отметка об удалении должна уйти.
        c.run("DELETE FROM body_metrics WHERE epochDay = 20500")
        assertEquals(listOf(sent, "1"), c.sync("body_metrics", id)!!.drop(2))
        // Удалили на телефоне, где часы спешат: новая запись всё равно позже.
        c.run("UPDATE sync_rows SET updatedAt = 99999999999999 WHERE tbl = 'body_metrics'")
        assertEquals("100000000000000", c.sync("body_metrics", c.add("body_metrics", "epochDay" to 20500, "weight" to 82.0))!![1])
    }

    /** То же, что AppDatabase.quietly. */
    private fun Connection.quietly(block: () -> Unit) {
        run("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 1)")
        block()
        run("UPDATE sync_state SET applying = 0")
        SyncSchema.tables.forEach { run(SyncSchema.fill(it)) }
    }

    @Test
    fun `встроенные продукты не спорят с исправленными`() {
        // Первый телефон обновился: рис исправлен, пиво убрано, яйцо не трогали.
        val old = open(9).apply {
            add("foods", "seedKey" to "rice", "name" to "Рис", "isEdited" to 1)
            add("foods", "seedKey" to "beer", "name" to "Пиво", "isArchived" to 1)
            add("foods", "seedKey" to "egg", "name" to "Яйцо")
            run(*AppDatabase.SYNC_TABLES.toTypedArray(), *AppDatabase.MEASURES_TABLE.toTypedArray())
            install()
        }
        assertEquals(listOf("2", "2", "1"), (1L..3L).map { old.sync("foods", it)!![1] })
        // Второй поставил приложение с нуля.
        val fresh = open(13).apply { install() }
        fresh.quietly { listOf("rice", "beer", "egg").forEach { fresh.add("foods", "seedKey" to it, "name" to it) } }
        assertEquals(listOf(listOf("seed-rice", "1"), listOf("seed-beer", "1"), listOf("seed-egg", "1")), (1L..3L).map { fresh.sync("foods", it)!!.take(2) })
        // Обновление встроенной базы время не двигает, правка человека — двигает.
        fresh.quietly { fresh.run("UPDATE foods SET kcal = 5") }
        assertEquals("1", fresh.sync("foods", 1)!![1])
        fresh.run("UPDATE foods SET isArchived = 1 WHERE id = 1")
        assertTrue(fresh.sync("foods", 1)!![1]!!.toLong() > 1_000_000)
    }

    @Test
    fun `исправленное время приёма не меняет номер старой записи`() {
        val uids = listOf(8000, 9000).map { at ->
            open(9).run {
                val id = add("meal_entries", "epochDay" to 20500, "supplement" to "CREATINE", "name" to "Креатин ${at / 1000} г", "createdAt" to at)
                run(*AppDatabase.SYNC_TABLES.toTypedArray(), *AppDatabase.MEASURES_TABLE.toTypedArray())
                install()
                sync("meal_entries", id)!![0]
            }
        }
        assertEquals(listOf("1-20500-CREATINE", "1-20500-CREATINE"), uids)
    }

    @Test
    fun `пришедшее с другого телефона своей правкой не считается`() {
        val c = migrated()
        val before = c.rows("SELECT * FROM sync_rows ORDER BY tbl, rowKey")
        c.run("INSERT INTO sync_state (id, applying) VALUES (0, 1)", "UPDATE workout_sets SET weight = 70", "DELETE FROM water_entries")
        c.add("meal_entries", "name" to "Чужая", "createdAt" to 1)
        assertEquals(before, c.rows("SELECT * FROM sync_rows ORDER BY tbl, rowKey"))
        c.run("UPDATE sync_state SET applying = 0", "UPDATE workout_sets SET weight = 71")
        assertFalse(before == c.rows("SELECT * FROM sync_rows ORDER BY tbl, rowKey"))
    }

    @Test
    fun `при втором открытии делать нечего, после нового столбца триггеры обновляются`() {
        val c = migrated()
        assertEquals(emptyList<String>(), c.install())
        c.run("ALTER TABLE water_entries ADD COLUMN cup TEXT NOT NULL DEFAULT ''")
        assertTrue(c.install().isNotEmpty())
        assertEquals(emptyList<String>(), c.install())
        c.run("UPDATE water_entries SET cup = 'своя'")
        assertNotEquals("8100", c.sync("water_entries", 1)!![1])
        // Новая установка: база сразу версии 10, без записей.
        val fresh = open(13)
        assertTrue(fresh.install().isNotEmpty())
        assertEquals("0", fresh.one("SELECT count(*) FROM sync_rows"))
        fresh.fillOld()
        assertEquals("13", fresh.one("SELECT count(*) FROM sync_rows"))
    }
}
