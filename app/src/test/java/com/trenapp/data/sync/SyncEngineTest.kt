package com.trenapp.data.sync

import com.trenapp.data.db.AppDatabase
import com.trenapp.data.db.SyncSchema
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import java.util.Base64

/**
 * Два телефона и сервер: настоящий SQLite у каждого, сервер в памяти. Те же проверки идут и на официальном эмуляторе
 * Firebase, если задать FIREBASE_EMULATOR=127.0.0.1 (порты 9099 и 8080, правила из firebase/firestore.rules).
 */
class SyncEngineTest {
    private val opened = ArrayList<Connection>()

    @After
    fun close() = opened.forEach { it.close() }

    /** Сервер в памяти: время записи, условие на версию, страницы — как у Firestore. */
    private class FakeCloud : PartsApi {
        val docs = HashMap<String, CloudDoc>()
        var clock = 0L
        var beforeCommit: (() -> Unit)? = null
        var fail = false

        /** Сколько ещё отправок пройдёт, прежде чем пропадёт связь. */
        var left = Int.MAX_VALUE
        var commits = 0

        /** Документы по отправкам: каждая записывается целиком или никак. */
        val sent = ArrayList<List<String>>()

        override fun fresh(s: Session) = s

        override fun changed(s: Session, since: String?, after: CloudDoc?): List<CloudDoc> = docs.values
            .filter { since == null || Instant.parse(it.at) > Instant.parse(since) }
            .sortedWith(compareBy({ Instant.parse(it.at) }, { it.id }))
            .dropWhile { after != null && compareValuesBy(it, after, { d -> Instant.parse(d.at) }, { d -> d.id }) <= 0 }
            .take(Cloud.PAGE)

        override fun get(s: Session, parts: List<String>) = docs.filterKeys { it in parts }

        override fun commit(s: Session, writes: List<CloudWrite>) {
            beforeCommit?.also { beforeCommit = null }?.invoke()
            if (fail || left <= 0) throw java.io.IOException("нет сети")
            left--
            if (writes.any { docs[it.id]?.version != it.version }) throw CloudException.Conflict("версия")
            clock += 120_000
            commits++
            val at = Instant.ofEpochMilli(1_800_000_000_000 + clock).toString()
            writes.forEach { docs[it.id] = CloudDoc(it.id, at, at, it.rows) }
            sent += writes.map { it.id }
        }
    }

    /** @param old приложение 1.4: о витаминах у продуктов и о месте программы оно ещё не знает */
    private inner class Phone(
        private val api: PartsApi,
        private val session: Session = Session("u", "", "", "", "", Long.MAX_VALUE),
        old: Boolean = false,
    ) : SyncHome, SyncMemory, SyncSql {
        val db: Connection = DriverManager.getConnection("jdbc:sqlite::memory:").also { c ->
            opened += c
            c.createStatement().use { s ->
                s.executeUpdate("PRAGMA foreign_keys = ON")
                create().forEach(s::executeUpdate)
                if (old) {
                    s.executeUpdate("ALTER TABLE foods DROP COLUMN micros")
                    listOf("place", "gear", "accent").forEach { s.executeUpdate("ALTER TABLE programs DROP COLUMN $it") }
                    listOf("home", "dumbbells").forEach { s.executeUpdate("ALTER TABLE workout_sessions DROP COLUMN $it") }
                }
            }
        }
        val prefs = HashMap<String, Any>()
        override var owner = ""
        override var cursor: String? = null
        override var settings: Map<String, WireRow> = emptyMap()
        override var format = ""
        var store = SyncStore(this)

        init {
            install()
        }

        private fun install() {
            val now = query("SELECT name, sql FROM sqlite_master WHERE type = 'trigger' AND substr(name, 1, 5) = 'sync_'").associate { it["name"] as String to it["sql"] as String }
            SyncSchema.plan(now) { t -> query("PRAGMA table_info($t)").map { it["name"] as String } }.forEach { exec(it) }
        }

        /** Приложение обновили до нынешней версии. */
        fun upgrade() {
            exec(AppDatabase.MICROS_COLUMN)
            AppDatabase.SETUP_COLUMNS.forEach { exec(it) }
            install()
            store = SyncStore(this)
        }

        override suspend fun format() = tx { it.format() } + unknown

        fun sync() = runBlocking { SyncEngine(api, this@Phone, this@Phone).sync(session) }

        override suspend fun <T> tx(block: (SyncStore) -> T): T {
            db.autoCommit = false
            try {
                return block(store).also { db.commit() }
            } catch (e: Exception) {
                db.rollback()
                throw e
            } finally {
                db.autoCommit = true
            }
        }

        /** Настройки, которых в этой версии приложения ещё нет. */
        var unknown = emptySet<String>()
        override fun knows(key: String, value: Any?) = key !in unknown
        /** Как в приложении: вес в профиле равен последнему взвешиванию. */
        override suspend fun arrived() {
            val kg = query("SELECT weight FROM body_metrics WHERE weight IS NOT NULL ORDER BY epochDay DESC LIMIT 1").firstOrNull()?.get("weight") ?: return
            if (prefs["onboarded"] == true) prefs["weight_kg"] = kg
        }

        override suspend fun settings() = prefs.toMap()
        override suspend fun setSettings(values: Map<String, Any?>) = values.forEach { (k, v) -> if (v == null) prefs.remove(k) else prefs[k] = v }

        override fun query(sql: String, vararg args: Any?): List<Map<String, Any?>> = db.prepareStatement(sql).use { s ->
            args.forEachIndexed { i, a -> s.setObject(i + 1, a) }
            s.executeQuery().use { r ->
                buildList {
                    while (r.next()) add((1..r.metaData.columnCount).associate { r.metaData.getColumnLabel(it) to r.getObject(it).let { v -> if (v is Int) v.toLong() else v } })
                }
            }
        }

        override fun exec(sql: String, vararg args: Any?) {
            db.prepareStatement(sql).use { s ->
                args.forEachIndexed { i, a -> s.setObject(i + 1, a) }
                s.executeUpdate()
            }
        }

        override fun insert(sql: String, vararg args: Any?): Long {
            exec(sql, *args)
            return query("SELECT last_insert_rowid() AS id").single()["id"] as Long
        }

        fun one(sql: String): Any? = query(sql).single().values.single()

        fun add(table: String, vararg values: Pair<String, Any?>): Long {
            val given = values.toMap()
            val need = query("PRAGMA table_info($table)").filter { it["notnull"] == 1L && it["dflt_value"] == null && it["pk"] == 0L }
                .associate { it["name"] as String to (if (it["type"] == "TEXT") "" else 0) }
            val all = need + given
            return insert("INSERT INTO $table (${all.keys.joinToString { "`$it`" }}) VALUES (${all.keys.joinToString { "?" }})", *all.values.toTypedArray())
        }

        fun program(name: String, active: Boolean = true, made: Long = 1000): Long {
            val p = add("programs", "name" to name, "createdAt" to made, "isActive" to if (active) 1 else 0)
            val d = add("program_days", "programId" to p, "name" to "$name, день")
            add("program_exercises", "dayId" to d, "exerciseId" to "bench", "repsMin" to 8, "repsMax" to 12)
            return p
        }

        fun workout(title: String, sets: Int, finished: Boolean = true, program: Long? = null): Long {
            val now = System.currentTimeMillis()
            val s = add("workout_sessions", "title" to title, "startedAt" to now, "finishedAt" to if (finished) now + 5 else null, "programId" to program)
            repeat(sets) { add("workout_sets", "sessionId" to s, "exerciseId" to "bench", "setIndex" to it, "weight" to 60.5, "reps" to 8, "isDone" to 1) }
            return s
        }

        /** Всё, что видит человек, без номеров этого телефона. */
        fun view(): String = listOf(
            "SELECT name, isActive FROM programs ORDER BY name",
            "SELECT p.name AS p, d.name AS d FROM program_days d JOIN programs p ON p.id = d.programId ORDER BY p, d",
            "SELECT d.name AS d, e.exerciseId, e.repsMin, e.repsMax FROM program_exercises e JOIN program_days d ON d.id = e.dayId ORDER BY d, e.exerciseId, e.repsMin",
            "SELECT s.title, s.note, s.startedAt, p.name FROM workout_sessions s LEFT JOIN programs p ON p.id = s.programId WHERE finishedAt IS NOT NULL ORDER BY s.title, s.startedAt",
            "SELECT s.title, t.setIndex, t.weight, t.reps, t.rpe FROM workout_sets t JOIN workout_sessions s ON s.id = t.sessionId WHERE finishedAt IS NOT NULL ORDER BY s.title, t.setIndex, t.weight",
            "SELECT epochDay, weight FROM body_metrics ORDER BY epochDay",
            "SELECT epochDay, waist, hips, chest, arm, thigh, calf, neck FROM body_measures ORDER BY epochDay",
            "SELECT name, kcal, isEdited, isArchived FROM foods ORDER BY name",
            "SELECT f.name AS r, g.name AS f, i.grams FROM recipe_ingredients i JOIN foods f ON f.id = i.recipeId JOIN foods g ON g.id = i.foodId ORDER BY r, f",
            "SELECT m.epochDay, m.name, m.grams, f.name AS f FROM meal_entries m LEFT JOIN foods f ON f.id = m.foodId ORDER BY m.epochDay, m.name, m.grams",
            "SELECT epochDay, ml, createdAt FROM water_entries ORDER BY epochDay, createdAt, ml",
        ).joinToString("\n") { sql -> query(sql).toString() }

        fun waiting(): Long = one("SELECT count(*) FROM sync_rows WHERE updatedAt <> syncedAt AND NOT (tbl = 'foods' AND updatedAt = 1)") as Long
    }

    private fun create(): List<String> {
        val dir = listOf("schemas", "app/schemas").map { File(it, "com.trenapp.data.db.AppDatabase") }.first { it.exists() }
        val newest = dir.listFiles()!!.maxBy { it.nameWithoutExtension.toInt() }
        val entities = JSONObject(newest.readText()).getJSONObject("database").getJSONArray("entities")
        return (0 until entities.length()).map(entities::getJSONObject).flatMap { e ->
            val indices = e.optJSONArray("indices")
            (listOf(e.getString("createSql")) + (0 until (indices?.length() ?: 0)).map { indices!!.getJSONObject(it).getString("createSql") })
                .map { it.replace("\${TABLE_NAME}", e.getString("tableName")) }
        }
    }

    private fun same(a: Phone, b: Phone) {
        assertEquals(a.view(), b.view())
        assertEquals(0L, a.waiting())
        assertEquals(0L, b.waiting())
        assertEquals(0L, a.one("SELECT count(*) FROM sync_state WHERE applying = 1"))
    }

    private fun Phone.fill() {
        val p = program("Верх / низ")
        workout("Верх А", 3, program = p)
        val rice = add("foods", "name" to "Рис", "seedKey" to "rice", "kcal" to 116.0)
        val dish = add("foods", "name" to "Плов", "isRecipe" to 1, "kcal" to 180.0)
        add("recipe_ingredients", "recipeId" to dish, "foodId" to rice, "grams" to 50.0)
        add("meal_entries", "epochDay" to 20500, "foodId" to dish, "name" to "Плов", "grams" to 250.0, "createdAt" to 5)
        add("water_entries", "epochDay" to 20500, "ml" to 330, "createdAt" to 6)
        add("body_metrics", "epochDay" to 20500, "weight" to 80.5)
        add("body_measures", "epochDay" to 20500, "waist" to 88.5, "calf" to 38.0)
    }

    private fun check(api: PartsApi, session: Session) {
        val (a, b) = Phone(api, session) to Phone(api, session)
        a.fill()
        a.prefs += mapOf("name" to "Проба", "height_cm" to 180, "weight_kg" to 80.0, "onboarded" to true, "fast_days_on" to setOf("20501", "20500"))
        a.sync()
        // Второй телефон уже чем-то занят: свои номера записей у него другие.
        b.workout("Своя", 2)
        b.sync()
        a.sync()
        same(a, b)
        assertEquals(a.prefs, b.prefs)
        assertEquals("Верх / низ", b.one("SELECT p.name FROM workout_sessions s JOIN programs p ON p.id = s.programId"))

        // Правки одной тренировки с двух телефонов не мешают друг другу.
        a.exec("UPDATE workout_sets SET weight = 70 WHERE setIndex = 0 AND sessionId = (SELECT id FROM workout_sessions WHERE title = 'Верх А')")
        b.exec("UPDATE workout_sets SET rpe = 8 WHERE setIndex = 1 AND sessionId = (SELECT id FROM workout_sessions WHERE title = 'Верх А')")
        b.prefs["height_cm"] = 181
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals(70.0, b.one("SELECT max(weight) FROM workout_sets"))
        assertEquals(181, a.prefs["height_cm"])

        // Удаление доходит вместе с подходами.
        a.exec("DELETE FROM workout_sessions WHERE title = 'Своя'")
        a.exec("DELETE FROM water_entries")
        a.prefs.remove("name")
        a.sync()
        b.sync()
        same(a, b)
        assertEquals(3L, b.one("SELECT count(*) FROM workout_sets"))
        assertNull(b.prefs["name"])

        // Новый телефон получает всё.
        val c = Phone(api, session)
        c.sync()
        same(a, c)
        assertEquals(a.prefs, c.prefs)
    }

    private fun Phone.micros(name: String) = one("SELECT micros FROM foods WHERE name = '$name'")

    @Test
    fun `витамины доходят до телефона, который обновился позже`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        a.add("foods", "name" to "Сырники", "isCustom" to 1, "kcal" to 230.0, "micros" to "ca=120 d=1")
        a.sync()
        b.sync()
        assertEquals(230.0, b.one("SELECT kcal FROM foods"))
        // Дальше в аккаунте многое меняется, и документ с сырниками старше отметки «уже получено».
        repeat(3) { a.add("water_entries", "epochDay" to 20600 + it, "ml" to 250, "createdAt" to it); a.sync() }
        b.sync()
        b.upgrade()
        assertEquals("", b.micros("Сырники"))
        b.sync()
        assertEquals("ca=120 d=1", b.micros("Сырники"))
        val commits = cloud.commits
        // Правка на обновившемся телефоне витаминов не стирает, а лишних отправок после обновления нет.
        b.sync()
        a.sync()
        assertEquals(commits, cloud.commits)
        b.exec("UPDATE foods SET kcal = 240")
        b.sync()
        a.sync()
        assertEquals("ca=120 d=1", a.micros("Сырники"))
        same(a, b)
    }

    @Test
    fun `правка со старой версии витаминов не стирает`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        a.add("foods", "name" to "Сырники", "isCustom" to 1, "kcal" to 230.0, "micros" to "ca=120")
        a.sync()
        b.sync()
        b.exec("UPDATE foods SET kcal = 250")
        b.sync()
        a.sync()
        assertEquals(250.0, a.one("SELECT kcal FROM foods"))
        assertEquals("ca=120", a.micros("Сырники"))
        // Новый телефон берёт всё с сервера: витамины туда вернулись.
        val c = Phone(cloud).apply { sync() }
        assertEquals("ca=120", c.micros("Сырники"))
        assertEquals(250.0, c.one("SELECT kcal FROM foods"))
        b.sync()
        a.sync()
        val commits = cloud.commits
        b.sync()
        a.sync()
        assertEquals("телефоны не перекидываются одной записью", commits, cloud.commits)
    }

    @Test
    fun `продукт базы, из которого сделали другой, чужих витаминов не получает`() {
        val cloud = FakeCloud()
        fun Phone.seed(micros: Boolean) {
            exec("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 1)")
            listOf("cottage_5" to "Творог 5%", "pizza" to "Пицца, в среднем", "rice" to "Рис").forEach { (k, n) ->
                add("foods", "seedKey" to k, "name" to n, "kcal" to 120.0, *(if (micros) arrayOf("micros" to "ca=164") else emptyArray()))
            }
            exec("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 0)")
            SyncSchema.tables.first { it.name == "foods" }
        }
        val b = Phone(cloud, old = true).apply { seed(false) }
        b.exec("INSERT OR IGNORE INTO sync_rows (tbl, rowKey, uid, updatedAt) SELECT 'foods', CAST(id AS TEXT), 'seed-' || seedKey, 1 FROM foods")
        b.exec("UPDATE foods SET name = 'Сырники', kcal = 230, isEdited = 1 WHERE seedKey = 'cottage_5'")
        b.exec("UPDATE foods SET kcal = 115, isEdited = 1 WHERE seedKey = 'pizza'")
        b.exec("UPDATE foods SET isFavorite = 1 WHERE seedKey = 'rice'")
        b.sync()
        val c = Phone(cloud).apply { seed(true) }
        c.exec("UPDATE foods SET name = 'Пицца с сыром' WHERE seedKey = 'pizza'")
        c.exec("DELETE FROM sync_rows")
        c.exec("INSERT INTO sync_rows (tbl, rowKey, uid, updatedAt) SELECT 'foods', CAST(id AS TEXT), 'seed-' || seedKey, 1 FROM foods")
        c.sync()
        assertEquals("", c.micros("Сырники"))
        assertEquals("ca=164", c.one("SELECT micros FROM foods WHERE seedKey = 'pizza'"))
        assertEquals("ca=164", c.micros("Рис"))
    }

    @Test
    fun `настройку из новой версии старая не трогает и не стирает`() {
        val cloud = FakeCloud()
        val new = Phone(cloud).apply { prefs["name"] = "Проба"; prefs["new_key"] = "да"; sync() }
        val old = Phone(cloud).apply { unknown = setOf("new_key"); sync() }
        assertNull("незнакомое не записываем", old.prefs["new_key"])
        assertNull("и согласованным не считаем", old.settings["new_key"])
        old.prefs["height_cm"] = 181
        old.sync()
        new.sync()
        assertEquals("да", new.prefs["new_key"])
        assertEquals(181, new.prefs["height_cm"])
        // Телефон обновился: настройка приходит, хотя её с тех пор никто не менял.
        old.unknown = emptySet()
        old.sync()
        assertEquals("да", old.prefs["new_key"])
        new.prefs["new_key"] = "нет"
        new.sync()
        old.sync()
        assertEquals("нет", old.prefs["new_key"])
    }

    @Test
    fun `два телефона и новый третий приходят к одному`() = check(FakeCloud(), Session("u", "", "", "", "", Long.MAX_VALUE))

    @Test
    fun `повторный обмен ничего не пишет`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill(); prefs["goal"] = "RECOMP" }
        a.sync()
        val n = cloud.commits
        val rows = a.query("SELECT * FROM sync_rows ORDER BY tbl, rowKey")
        repeat(3) { a.sync() }
        assertEquals(n, cloud.commits)
        assertEquals(rows, a.query("SELECT * FROM sync_rows ORDER BY tbl, rowKey"))
    }

    @Test
    fun `побеждает более поздняя правка, кто бы ни пришёл первым`() {
        listOf(true, false).forEach { aFirst ->
            val cloud = FakeCloud()
            val (a, b) = Phone(cloud) to Phone(cloud)
            a.fill()
            a.sync()
            b.sync()
            a.exec("UPDATE body_metrics SET weight = 79")
            Thread.sleep(5)
            b.exec("UPDATE body_metrics SET weight = 78")
            val order = if (aFirst) listOf(a, b, a) else listOf(b, a, b)
            order.forEach { it.sync() }
            same(a, b)
            assertEquals(78.0, a.one("SELECT weight FROM body_metrics"))
        }
    }

    @Test
    fun `вес с одного телефона и замеры с другого за один день остаются оба`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.add("body_metrics", "epochDay" to 20501, "weight" to 80.0)
        b.add("body_measures", "epochDay" to 20501, "waist" to 88.0, "arm" to 37.5)
        listOf(a, b, a).forEach { it.sync() }
        same(a, b)
        assertEquals(80.0, b.one("SELECT weight FROM body_metrics"))
        assertEquals(88.0, a.one("SELECT waist FROM body_measures"))
        // Убрали одно место на одном телефоне: на другом его тоже нет, остальное цело.
        a.exec("UPDATE body_measures SET arm = NULL")
        listOf(a, b).forEach { it.sync() }
        assertEquals(null, b.one("SELECT arm FROM body_measures"))
        assertEquals(88.0, b.one("SELECT waist FROM body_measures"))
        b.exec("DELETE FROM body_measures")
        listOf(b, a).forEach { it.sync() }
        assertEquals(0L, a.one("SELECT count(*) FROM body_measures"))
        same(a, b)
    }

    @Test
    fun `чужая запись во время отправки не теряется`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.fill()
        a.sync()
        b.sync()
        a.add("water_entries", "epochDay" to 20500, "ml" to 200, "createdAt" to 7)
        b.add("water_entries", "epochDay" to 20500, "ml" to 500, "createdAt" to 8)
        cloud.beforeCommit = { b.sync() }
        a.sync()
        b.sync()
        same(a, b)
        assertEquals(1030L, a.one("SELECT sum(ml) FROM water_entries"))
    }

    @Test
    fun `правка во время отправки уйдёт в следующий раз`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill() }
        cloud.beforeCommit = { a.exec("UPDATE body_metrics SET weight = 77") }
        a.sync()
        assertEquals(1L, a.waiting())
        a.sync()
        val b = Phone(cloud).apply { sync() }
        assertEquals(77.0, b.one("SELECT weight FROM body_metrics"))
    }

    @Test
    fun `обрыв связи ничего не портит`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill() }
        val before = a.view()
        cloud.fail = true
        assertTrue(runCatching { a.sync() }.exceptionOrNull() is java.io.IOException)
        assertEquals(before, a.view())
        cloud.fail = false
        a.sync()
        same(a, Phone(cloud).apply { sync() })
    }

    @Test
    fun `идущая тренировка остаётся на телефоне`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val s = a.workout("Идёт", 2, finished = false)
        a.sync()
        assertTrue(cloud.docs.isEmpty())
        a.exec("UPDATE workout_sessions SET finishedAt = startedAt + 9 WHERE id = ?", s)
        a.sync()
        same(a, Phone(cloud).apply { sync() })
        // Закончили и открыли снова: пока идёт, на сервере прежняя.
        a.exec("UPDATE workout_sessions SET finishedAt = NULL WHERE id = ?", s)
        a.exec("UPDATE workout_sets SET weight = 99")
        a.sync()
        val b = Phone(cloud).apply { sync() }
        assertEquals(60.5, b.one("SELECT max(weight) FROM workout_sets"))
        // На другом её удалили, а здесь она идёт: не трогаем, после конца она вернётся.
        b.exec("DELETE FROM workout_sessions")
        b.sync()
        a.sync()
        assertEquals(1L, a.one("SELECT count(*) FROM workout_sessions"))
        a.exec("UPDATE workout_sessions SET finishedAt = startedAt + 9 WHERE id = ?", s)
        a.sync()
        b.sync()
        same(a, b)
        assertEquals(99.0, b.one("SELECT max(weight) FROM workout_sets"))
    }

    @Test
    fun `удалили на одном, позже исправили на другом — тренировка возвращается с подходами`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.fill()
        a.sync()
        b.sync()
        a.exec("DELETE FROM workout_sessions")
        Thread.sleep(5)
        b.exec("UPDATE workout_sessions SET note = 'тяжело'")
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals(3L, a.one("SELECT count(*) FROM workout_sets"))
        // Наоборот: удаление позже правки.
        b.exec("UPDATE workout_sessions SET note = 'легко'")
        Thread.sleep(5)
        a.exec("DELETE FROM workout_sessions")
        b.sync()
        a.sync()
        b.sync()
        same(a, b)
        assertEquals(0L, b.one("SELECT count(*) FROM workout_sets"))
        assertEquals(setOf("workout_sessions"), Wire.unpack(cloud.docs.getValue(cloud.docs.keys.single { it.startsWith("w-") }).rows).keys)
    }

    @Test
    fun `первый вход на телефоне со своей программой оставляет программу из аккаунта`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill(); sync() }
        val b = Phone(cloud).apply { program("Из анкеты"); prefs["goal"] = "BULK" }
        a.prefs["goal"] = "RECOMP"
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals("Верх / низ", b.one("SELECT name FROM programs WHERE isActive = 1"))
        assertEquals("RECOMP", b.prefs["goal"])
        // А потом сменили программу — новая действует везде.
        b.exec("UPDATE programs SET isActive = CASE WHEN name = 'Из анкеты' THEN 1 ELSE 0 END")
        b.sync()
        a.sync()
        same(a, b)
        assertEquals("Из анкеты", a.one("SELECT name FROM programs WHERE isActive = 1"))
    }

    @Test
    fun `тренировка на старой версии место у программы не стирает`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        a.program("Домашняя")
        a.exec("UPDATE programs SET place = 'HOME', gear = 'BAND', accent = 'LOWER'")
        a.workout("Дома", 2)
        a.exec("UPDATE workout_sessions SET home = 1")
        a.sync()
        b.sync()
        b.exec("UPDATE programs SET nextDayIndex = 1")
        b.exec("UPDATE workout_sessions SET note = 'легко'")
        b.sync()
        a.sync()
        assertEquals(1L, a.one("SELECT nextDayIndex FROM programs"))
        assertEquals("HOME", a.one("SELECT place FROM programs"))
        // На сервер место тоже вернулось: его видят новый телефон и тот, что обновился.
        b.sync()
        b.upgrade()
        b.sync()
        listOf(b, Phone(cloud).apply { sync() }).forEach { p ->
            assertEquals(listOf("HOME", "BAND", "LOWER"), listOf("place", "gear", "accent").map { p.one("SELECT $it FROM programs") })
            assertEquals(listOf<Any?>(1L, "легко"), listOf("home", "note").map { p.one("SELECT $it FROM workout_sessions") })
        }
        val commits = cloud.commits
        a.sync()
        b.sync()
        assertEquals("телефоны не перекидываются одной записью", commits, cloud.commits)
    }

    @Test
    fun `тренировка дома, записанная старой версией, залу не достаётся`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        a.program("Домашняя")
        a.exec("UPDATE programs SET place = 'HOME', gear = 'DUMBBELLS'")
        a.sync()
        b.sync()
        b.workout("По программе", 2)
        b.exec("UPDATE workout_sessions SET programId = (SELECT id FROM programs)")
        b.workout("Свободная", 1)
        b.sync()
        a.sync()
        fun Phone.home(title: String) = one("SELECT home FROM workout_sessions WHERE title = '$title'")
        assertEquals(listOf<Any?>(1L, 0L), listOf(a.home("По программе"), a.home("Свободная")))
        assertEquals("гантели — из программы", 1L, a.one("SELECT dumbbells FROM workout_sessions WHERE home = 1"))
        // Обновлённый телефон узнаёт место своих же тренировок.
        b.upgrade()
        b.sync()
        assertEquals(listOf<Any?>(1L, 0L), listOf(b.home("По программе"), b.home("Свободная")))
        val commits = cloud.commits
        a.sync()
        b.sync()
        assertEquals("телефоны не перекидываются одной записью", commits, cloud.commits)
    }

    @Test
    fun `домашняя программа, удалённая здесь и вернувшаяся со старой версии, места не теряет`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        a.program("Для зала", active = false, made = 1000)
        val home = a.program("Для дома", made = 2000)
        a.exec("UPDATE programs SET place = 'HOME', gear = 'DUMBBELLS,BAND' WHERE id = $home")
        a.workout("Дома", 1, program = home)
        a.exec("UPDATE workout_sessions SET home = 1, dumbbells = 1")
        a.sync()
        b.sync()
        // Здесь программу пересобрали, а там по прежней без сети прошла ещё одна тренировка.
        a.exec("DELETE FROM programs WHERE id = $home")
        a.program("Для дома, новая", made = 3000)
        a.exec("UPDATE programs SET place = 'HOME', gear = 'DUMBBELLS' WHERE name = 'Для дома, новая'")
        Thread.sleep(5)
        b.exec("UPDATE programs SET nextDayIndex = 1 WHERE name = 'Для дома'")
        b.workout("Без сети", 1)
        b.exec("UPDATE workout_sessions SET programId = (SELECT id FROM programs WHERE name = 'Для дома') WHERE title = 'Без сети'")
        a.sync()
        b.sync()
        a.sync()
        assertEquals(listOf<Any?>("HOME", "DUMBBELLS"), listOf("place", "gear").map { a.one("SELECT $it FROM programs WHERE name = 'Для дома'") })
        assertEquals(listOf<Any?>(1L, 1L), listOf("home", "dumbbells").map { a.one("SELECT $it FROM workout_sessions WHERE title = 'Без сети'") })
        assertEquals("", a.one("SELECT place FROM programs WHERE name = 'Для зала'"))
        repeat(2) { b.sync(); a.sync() }
        val commits = cloud.commits
        a.sync()
        b.sync()
        assertEquals("телефоны не перекидываются одной записью", commits, cloud.commits)
    }

    @Test
    fun `тренировка по уже удалённой домашней программе остаётся домашней`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud, old = true)
        val home = a.program("Для дома", made = 2000)
        a.exec("UPDATE programs SET place = 'HOME'")
        a.workout("Дома", 1, program = home)
        a.exec("UPDATE workout_sessions SET home = 1")
        a.sync()
        b.sync()
        b.workout("Без сети", 1)
        b.exec("UPDATE workout_sessions SET programId = (SELECT id FROM programs) WHERE title = 'Без сети'")
        Thread.sleep(5)
        a.exec("DELETE FROM programs WHERE id = $home")
        a.program("Новая", made = 3000)
        a.sync()
        b.sync()
        a.sync()
        assertEquals(listOf<Any?>(1L, 0L), listOf("home", "dumbbells").map { a.one("SELECT $it FROM workout_sessions WHERE title = 'Без сети'") })
    }

    @Test
    fun `возвращённая программа остаётся, даже если на другом телефоне доделали день отложенной`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.program("Для зала", active = false, made = 1000)
        a.program("Для дома", made = 2000)
        a.sync()
        b.sync()
        // То же, что делает возврат: программа включается и считается собранной сейчас.
        a.exec("UPDATE programs SET isActive = CASE WHEN name = 'Для зала' THEN 1 ELSE 0 END, createdAt = CASE WHEN name = 'Для зала' THEN 3000 ELSE createdAt END")
        Thread.sleep(5)
        b.exec("UPDATE programs SET nextDayIndex = 1 WHERE name = 'Для дома'")
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals("Для зала", active(a, b))
    }

    @Test
    fun `новая анкета не навязывает аккаунту дом`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { prefs["onboarded"] = true; prefs["goal"] = "RECOMP"; sync() }
        val b = Phone(cloud).apply {
            prefs["onboarded"] = true
            prefs["train_place"] = "HOME"
            prefs["home_gear"] = setOf("BAND")
            sync()
        }
        a.sync()
        listOf(a, b).forEach { assertEquals(null, it.prefs["train_place"]); assertEquals(null, it.prefs["home_gear"]) }
        // А потом место сменили по-настоящему.
        b.prefs["train_place"] = "HOME"
        b.sync()
        a.sync()
        assertEquals("HOME", a.prefs["train_place"])
        // Аккаунт завели с дома: анкета отправляется целиком.
        val other = FakeCloud()
        Phone(other).apply { prefs["onboarded"] = true; prefs["train_place"] = "HOME"; sync() }
        assertEquals("HOME", Phone(other).apply { sync() }.prefs["train_place"])
    }

    @Test
    fun `новую программу не вытесняет старая, по которой позже занимались`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.program("Старая", made = 1000)
        a.sync()
        b.sync()
        // На первом составили новую, старая при этом удаляется.
        a.exec("UPDATE programs SET isActive = 0")
        a.program("Новая", made = 2000)
        a.exec("DELETE FROM programs WHERE isActive = 0")
        Thread.sleep(5)
        // На втором без связи закончили день старой.
        b.exec("UPDATE programs SET description = 'день 1 сделан'")
        a.sync()
        b.sync()
        a.sync()
        b.sync()
        same(a, b)
        listOf(a, b, Phone(cloud).apply { sync() }).forEach { assertEquals("Новая", it.one("SELECT name FROM programs WHERE isActive = 1")) }
    }

    @Test
    fun `аккаунт завели на новом телефоне, а занимались на старом - программа остаётся со старого`() {
        val cloud = FakeCloud()
        val new = Phone(cloud).apply { program("Из анкеты", made = 9000); sync() }
        val old = Phone(cloud).apply { workout("Верх А", 3, program = program("Своя", made = 1000)) }
        old.sync()
        new.sync()
        old.sync()
        same(old, new)
        listOf(old, new, Phone(cloud).apply { sync() }).forEach { assertEquals("Своя", it.one("SELECT name FROM programs WHERE isActive = 1")) }
    }

    private fun active(vararg phones: Phone) = phones.map { it.query("SELECT name FROM programs WHERE isActive = 1").map { r -> r["name"] } }.distinct().single().single()

    @Test
    fun `программу пересобрали и ещё не занимались - одна тренировка на другом телефоне её не вытесняет`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { repeat(5) { workout("Тренировка $it", 2) }; program("Пересобранная", made = 5000); sync() }
        val b = Phone(cloud).apply { workout("Проба", 1, program = program("Из анкеты", made = 9000)); sync() }
        a.sync()
        same(a, b)
        assertEquals("Пересобранная", active(a, b, Phone(cloud).apply { sync() }))
    }

    @Test
    fun `аккаунт завели на новом телефоне, а на старом программу только что пересобрали`() {
        val cloud = FakeCloud()
        val new = Phone(cloud).apply { program("Из анкеты", made = 9000); sync() }
        val old = Phone(cloud).apply { repeat(5) { workout("Тренировка $it", 2) }; program("Пересобранная", made = 5000); sync() }
        new.sync()
        same(old, new)
        assertEquals("Пересобранная", active(old, new))
    }

    @Test
    fun `отправка оборвалась на середине - действующая программа всё равно одна`() {
        repeat(10) {
            val cloud = FakeCloud()
            val new = Phone(cloud).apply { program("Из анкеты", made = 9000); sync(); sync() }
            val old = Phone(cloud).apply {
                repeat(25) { add("foods", "name" to "Продукт $it") }
                workout("Верх А", 3, program = program("Своя", made = 1000))
            }
            cloud.left = 1
            runCatching { old.sync() }
            cloud.left = Int.MAX_VALUE
            new.sync()
            old.sync()
            new.sync()
            same(old, new)
            assertEquals("Своя", active(old, new))
        }
    }

    @Test
    fun `второй телефон вошёл посреди первой отправки - остаётся программа первого`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply {
            prefs["onboarded"] = true
            repeat(25) { add("foods", "name" to "Продукт $it") }
            repeat(5) { workout("Тренировка $it", 2) }
            program("Своя", made = 1000)
        }
        cloud.left = 1
        runCatching { a.sync() }
        cloud.left = Int.MAX_VALUE
        val b = Phone(cloud).apply { workout("Проба", 1, program = program("Из анкеты", made = 9000)); sync() }
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals("Своя", active(a, b))
    }

    @Test
    fun `если все программы выключены, одна включается сама и одинаково везде`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { workout("Верх А", 1, program = program("Своя", active = false, made = 1000)); program("Из анкеты", active = false, made = 9000); sync() }
        val b = Phone(cloud).apply { sync() }
        a.sync()
        b.sync()
        same(a, b)
        assertEquals("Своя", active(a, b))
        val n = cloud.commits
        repeat(2) { a.sync(); b.sync() }
        assertEquals(n, cloud.commits)
    }

    @Test
    fun `план со второго телефона не меняет недели, которые уже есть в аккаунте`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { prefs += mapOf("onboarded" to true, "plan_history" to setOf("86:3")); sync() }
        val b = Phone(cloud).apply { prefs += mapOf("onboarded" to true, "plan_history" to setOf("79:2", "93:4")); sync() }
        a.sync()
        assertEquals(setOf("79:2", "86:3"), a.prefs["plan_history"])
        assertEquals(a.prefs, b.prefs)
    }

    @Test
    fun `удалённое до первого обмена не возвращает второй телефон с той же копией`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.fill()
        // Второй телефон поднят из той же копии: общие номера у записей те же.
        listOf("programs", "program_days", "program_exercises", "workout_sessions", "workout_sets", "foods", "recipe_ingredients", "meal_entries", "water_entries", "body_metrics", "body_measures", "sync_rows").forEach { t ->
            b.exec("DELETE FROM $t")
            a.query("SELECT * FROM $t").forEach { r ->
                b.exec("INSERT INTO $t (${r.keys.joinToString { "`$it`" }}) VALUES (${r.keys.joinToString { "?" }})", *r.values.toTypedArray())
            }
        }
        b.exec("DELETE FROM sync_rows WHERE deleted = 1")
        assertEquals(a.view(), b.view())
        Thread.sleep(5)
        a.exec("DELETE FROM workout_sessions")
        a.exec("DELETE FROM water_entries")
        a.sync()
        assertEquals("отметка об удалении отправки не ждёт", 0L, a.waiting())
        b.sync()
        a.sync()
        b.sync()
        same(a, b)
        assertEquals(0L, b.one("SELECT count(*) FROM workout_sets"))
        assertEquals(0L, b.one("SELECT count(*) FROM water_entries"))
    }

    @Test
    fun `дни поста, периоды и план с двух телефонов складываются`() {
        val cloud = FakeCloud()
        val (a, b) = Phone(cloud) to Phone(cloud)
        a.prefs += mapOf("onboarded" to true, "weight_kg" to 80.0, "fast_days_on" to setOf("1", "2"), "fast_days_off" to setOf("5"), "plan_history" to setOf("100:4"))
        b.prefs += mapOf("onboarded" to true, "weight_kg" to 80.0, "fast_days_on" to setOf("3", "5"), "plan_history" to setOf("100:3", "93:3"), "hidden_tips" to setOf("t1"))
        a.sync()
        b.sync()
        a.sync()
        assertEquals(a.prefs, b.prefs)
        assertEquals("общий день берём как в аккаунте", setOf("1", "2", "3"), a.prefs["fast_days_on"])
        assertEquals(setOf("5"), a.prefs["fast_days_off"])
        assertEquals(setOf("100:4", "93:3"), a.prefs["plan_history"])
        // Правят оба, пока связи нет: ни одна отметка не пропадает, снятая не возвращается.
        a.prefs["fast_days_on"] = setOf("1", "3", "7")
        a.prefs["fast_days_off"] = setOf("5", "2")
        b.prefs["fast_days_on"] = setOf("1", "2", "3", "8")
        b.prefs["fast_periods"] = setOf("10:20:Рамадан")
        b.prefs["plan_history"] = setOf("100:4", "93:3", "107:5")
        a.sync()
        b.sync()
        a.sync()
        assertEquals(a.prefs, b.prefs)
        assertEquals(setOf("1", "3", "7", "8"), a.prefs["fast_days_on"])
        assertEquals(setOf("5", "2"), a.prefs["fast_days_off"])
        assertEquals(setOf("10:20:Рамадан"), a.prefs["fast_periods"])
        assertEquals(setOf("100:4", "93:3", "107:5"), a.prefs["plan_history"])
        // Один и тот же день отметили по-разному: остаётся в одном списке, у обоих одинаково.
        a.prefs["fast_days_on"] = setOf("1", "3", "7", "8", "9")
        b.prefs["fast_days_off"] = setOf("5", "2", "9")
        a.sync()
        b.sync()
        a.sync()
        assertEquals(a.prefs, b.prefs)
        assertEquals(setOf("1", "3", "7", "8"), a.prefs["fast_days_on"])
        // Скрытые советы вернули все разом: пустой список обратно не наполняется.
        a.prefs.remove("hidden_tips")
        a.sync()
        b.sync()
        assertNull(b.prefs["hidden_tips"])
        val n = cloud.commits
        repeat(2) { a.sync(); b.sync() }
        assertEquals(n, cloud.commits)
    }

    @Test
    fun `план по умолчанию с телефона без анкеты не считается первым обменом`() {
        val cloud = FakeCloud()
        val old = Phone(cloud).apply { prefs += mapOf("onboarded" to true, "goal" to "RECOMP", "weight_kg" to 82.0, "plan_history" to setOf("100:3")) }
        // Новый вошёл раньше, в пустой аккаунт: отправлять ему нечего.
        val new = Phone(cloud).apply { prefs["plan_history"] = setOf("100:4"); sync() }
        assertTrue(cloud.docs.isEmpty())
        // Потом на нём заполнили анкету, а старый тем временем отправил настоящую.
        new.prefs += mapOf("onboarded" to true, "goal" to "BULK", "weight_kg" to 90.0)
        old.sync()
        new.sync()
        old.sync()
        assertEquals(old.prefs, new.prefs)
        assertEquals("RECOMP", new.prefs["goal"])
        assertEquals(setOf("100:3"), new.prefs["plan_history"])
    }

    @Test
    fun `вес в профиле после обмена равен последнему взвешиванию`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { prefs += mapOf("onboarded" to true, "weight_kg" to 82.0); add("body_metrics", "epochDay" to 20400, "weight" to 82.0); sync() }
        val b = Phone(cloud).apply { prefs += mapOf("onboarded" to true, "weight_kg" to 78.0); add("body_metrics", "epochDay" to 20500, "weight" to 78.0); sync() }
        a.sync()
        assertEquals(78.0, a.prefs["weight_kg"])
        assertEquals(78.0, b.prefs["weight_kg"])
        // Без связи записали на втором вчерашний вес, а на первом сегодняшний.
        a.add("body_metrics", "epochDay" to 20502, "weight" to 77.0)
        a.prefs["weight_kg"] = 77.0
        b.add("body_metrics", "epochDay" to 20501, "weight" to 79.0)
        b.prefs["weight_kg"] = 79.0
        a.sync()
        b.sync()
        a.sync()
        same(a, b)
        assertEquals(77.0, a.prefs["weight_kg"])
        assertEquals(77.0, b.prefs["weight_kg"])
        val n = cloud.commits
        repeat(2) { b.sync(); a.sync() }
        assertEquals("телефоны не перекидывают вес друг другу", n, cloud.commits)
    }

    @Test
    fun `первым уходит профиль, потом то, на что ссылаются`() {
        val cloud = FakeCloud()
        Phone(cloud).apply {
            fill()
            prefs["onboarded"] = true
            val dish = one("SELECT id FROM foods WHERE isRecipe = 1")
            repeat(45) { add("recipe_ingredients", "recipeId" to dish, "foodId" to add("foods", "name" to "Продукт $it"), "grams" to 10.0) }
            repeat(25) { workout("Тренировка $it", 1) }
            repeat(45) { add("water_entries", "epochDay" to 20000 + it, "ml" to 100, "createdAt" to it) }
            sync()
        }
        assertTrue("отправок несколько", cloud.sent.size > 5)
        assertTrue("settings" in cloud.sent.first())
        // Пачка может захватить два вида подряд, но более ранний вид после более позднего не идёт.
        val kinds = listOf("settings", "p", "w", "f", "steps", "d")
        listOf("p-", "w-").forEach { k -> assertTrue("$k уходит вместе с профилем", cloud.sent.first().any { it.startsWith(k) }) }
        val ranks = cloud.sent.map { b -> b.map { kinds.indexOf(it.substringBefore('-')) } }
        ranks.zipWithNext().forEach { (a, b) -> assertTrue(a.max() <= b.min()) }
        val dish = cloud.docs.keys.single { it.startsWith("f-") && Wire.unpack(cloud.docs.getValue(it).rows).containsKey("recipe_ingredients") }
        assertEquals("блюдо после своих продуктов", cloud.sent.indexOfLast { b -> b.any { it.startsWith("f-") } }, cloud.sent.indexOfFirst { dish in it })
    }

    @Test
    fun `другой аккаунт получает все записи телефона`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill(); prefs["name"] = "Проба"; sync() }
        cloud.docs.clear()
        a.owner = "другой"
        a.sync()
        val b = Phone(cloud).apply { sync() }
        same(a, b)
        assertEquals("Проба", b.prefs["name"])
    }

    @Test
    fun `восстановленная копия сливается с аккаунтом, а не затирает его`() {
        val cloud = FakeCloud()
        val a = Phone(cloud).apply { fill(); sync() }
        val b = Phone(cloud).apply { sync() }
        a.exec("UPDATE body_metrics SET weight = 77")
        a.exec("DELETE FROM water_entries")
        a.workout("Новая", 1)
        a.sync()
        // b — старая копия: последнего обмена у неё не было, отметки сброшены.
        b.owner = ""
        b.sync()
        a.sync()
        same(a, b)
        assertEquals(77.0, b.one("SELECT weight FROM body_metrics"))
        assertEquals(0L, b.one("SELECT count(*) FROM water_entries"))
    }

    @Test
    fun `нетронутые встроенные продукты не отправляются, исправленный доходит`() {
        val cloud = FakeCloud()
        fun Phone.seed() {
            exec("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 1)")
            listOf("rice", "egg").forEach { add("foods", "seedKey" to it, "name" to it, "kcal" to 100.0) }
            exec("UPDATE sync_state SET applying = 0")
            SyncSchema.tables.forEach { exec(SyncSchema.fill(it)) }
        }
        val (a, b) = Phone(cloud).apply { seed() } to Phone(cloud).apply { seed() }
        a.sync()
        assertTrue(cloud.docs.isEmpty())
        a.exec("UPDATE foods SET kcal = 130, isEdited = 1 WHERE seedKey = 'rice'")
        a.sync()
        assertEquals(setOf("f-seed-rice"), cloud.docs.keys)
        b.sync()
        same(a, b)
        assertEquals(2L, b.one("SELECT count(*) FROM foods"))
    }

    @Test
    fun `номера программы внутри шага при застое переводятся`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        val b = Phone(cloud).apply { program("Лишняя", active = false) }
        a.program("Верх / низ")
        val item = a.one("SELECT id FROM program_exercises") as Long
        a.add("plateau_steps", "kind" to "RANGE", "appliedAt" to 5, "programExerciseId" to item, "fromValue" to "8-12|$item,999", "toValue" to "5-8")
        a.add("plateau_steps", "kind" to "VARIANT", "appliedAt" to 6, "programExerciseId" to item, "fromValue" to "bench|$item:8:12:120", "toValue" to "press")
        a.add("plateau_steps", "kind" to "DELOAD", "appliedAt" to 7)
        a.sync()
        b.sync()
        val there = b.one("SELECT e.id FROM program_exercises e JOIN program_days d ON d.id = e.dayId JOIN programs p ON p.id = d.programId WHERE p.name = 'Верх / низ'") as Long
        assertTrue(there != item)
        assertEquals(
            listOf("8-12|$there", "bench|$there:8:12:120", ""),
            b.query("SELECT fromValue FROM plateau_steps ORDER BY appliedAt").map { it["fromValue"] },
        )
        assertEquals(there, b.one("SELECT programExerciseId FROM plateau_steps WHERE appliedAt = 5"))
    }

    @Test
    fun `столбец из более новой версии не мешает`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        a.exec("ALTER TABLE water_entries ADD COLUMN cup TEXT NOT NULL DEFAULT 'стакан'")
        a.store.let { }
        val fresh = SyncSchema.plan(emptyMap()) { t -> a.query("PRAGMA table_info($t)").map { it["name"] as String } }
        SyncSchema.tables.forEach { t -> listOf("insert", "update", "delete").forEach { a.exec("DROP TRIGGER IF EXISTS sync_${t.name}_$it") } }
        fresh.forEach { a.exec(it) }
        a.add("water_entries", "epochDay" to 20500, "ml" to 330, "createdAt" to 6, "cup" to "бутылка")
        a.sync()
        val b = Phone(cloud).apply { sync() }
        assertEquals(330L, b.one("SELECT ml FROM water_entries"))
        // Старая версия добавила свою запись в тот же день и не стёрла чужой столбец.
        b.add("water_entries", "epochDay" to 20500, "ml" to 500, "createdAt" to 7)
        b.sync()
        a.sync()
        assertEquals(listOf("бутылка", "стакан"), a.query("SELECT cup FROM water_entries ORDER BY createdAt").map { it["cup"] })
    }

    @Test
    fun `много документов приходят по страницам`() {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        repeat(Cloud.PAGE + 60) { a.add("water_entries", "epochDay" to 20000 + it, "ml" to 100 + it, "createdAt" to it) }
        a.sync()
        assertEquals(Cloud.PAGE + 60, cloud.docs.size)
        same(a, Phone(cloud).apply { sync() })
    }

    @Test
    fun `на эмуляторе Firebase то же самое, чужое не видно`() {
        val host = System.getenv("FIREBASE_EMULATOR").orEmpty()
        assumeTrue(host.isNotEmpty())
        val cloud = Cloud(
            CloudConfig(
                apiKey = "test", project = "demo-kuwatup", webClientId = "x",
                auth = "http://$host:9099/identitytoolkit.googleapis.com/v1", token = "http://$host:9099/securetoken.googleapis.com/v1",
                firestore = "http://$host:8080/v1",
            ),
        )
        fun google(name: String): String {
            fun part(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            return part("""{"alg":"none","typ":"JWT"}""") + "." +
                part("""{"iss":"https://accounts.google.com","aud":"x","sub":"$name","email":"$name@example.com","email_verified":true,"iat":1700000000,"exp":4000000000}""") + "."
        }
        val stamp = System.nanoTime().toString()
        val me = cloud.signIn(google("me$stamp"))
        assertEquals("me$stamp@example.com", me.email)
        assertEquals(me.uid, cloud.signIn(google("me$stamp")).uid)
        check(cloud, me)

        // Токен кончается: берётся новый, вход тот же.
        val renewed = cloud.fresh(me.copy(until = 0))
        assertTrue(renewed.until > System.currentTimeMillis())
        assertTrue(cloud.changed(renewed, null, null).isNotEmpty())

        // Больше страницы, и точно в том же порядке.
        val many = cloud.signIn(google("many$stamp"))
        val a = Phone(cloud, many)
        repeat(Cloud.PAGE + 30) { a.add("water_entries", "epochDay" to 20000 + it, "ml" to 100 + it, "createdAt" to it) }
        a.sync()
        same(a, Phone(cloud, many).apply { sync() })

        // Два телефона пишут один документ: второй узнаёт о чужой правке.
        val doc = cloud.get(me, listOf("d-20500")).getValue("d-20500")
        cloud.commit(me, listOf(CloudWrite("d-20500", doc.rows, doc.version)))
        assertTrue(runCatching { cloud.commit(me, listOf(CloudWrite("d-20500", doc.rows, doc.version))) }.exceptionOrNull() is CloudException.Conflict)
        assertTrue(runCatching { cloud.commit(me, listOf(CloudWrite("d-20500", doc.rows, null))) }.exceptionOrNull() is CloudException.Conflict)

        // Чужие записи закрыты и на чтение, и на запись; без входа закрыто всё.
        val stranger = cloud.signIn(google("other$stamp")).copy(uid = me.uid)
        listOf<() -> Unit>(
            { cloud.changed(stranger, null, null) },
            { cloud.get(stranger, listOf("d-20500")) },
            { cloud.commit(stranger, listOf(CloudWrite("d-1", doc.rows, null))) },
            { cloud.deleteAll(stranger) },
        ).forEach { assertEquals(403, (runCatching(it).exceptionOrNull() as? CloudException.Failed)?.code) }
        assertTrue(runCatching { cloud.commit(me, listOf(CloudWrite("d-1", ByteArray(900_001), null))) }.exceptionOrNull() is CloudException.Failed)

        // Удаляют свежим входом. Прежний токен второго телефона годен ещё час, но записать удалённое снова он не может.
        Thread.sleep(1100)
        val again = cloud.signIn(google("me$stamp"), create = false)
        assertEquals(me.uid, again.uid)
        cloud.deleteAll(again)
        assertTrue(cloud.changed(renewed, null, null).isEmpty())
        assertEquals(403, (runCatching { cloud.commit(renewed, listOf(CloudWrite("d-1", doc.rows, null))) }.exceptionOrNull() as? CloudException.Failed)?.code)
        // А если удаление оборвалось и человек вошёл заново, всё работает.
        Thread.sleep(1100)
        val later = cloud.signIn(google("me$stamp"))
        cloud.commit(later, (1..20).map { CloudWrite("d-$it", doc.rows, null) })
        assertEquals(20, cloud.changed(later, null, null).size)
        cloud.deleteAll(later)
        cloud.deleteUser(later)
        assertTrue(runCatching { cloud.fresh(renewed.copy(until = 0)) }.exceptionOrNull().let { it is CloudException.NoAccount || it is CloudException.SignedOut })
        assertTrue("нового аккаунта удаление не заводит", runCatching { cloud.signIn(google("me$stamp"), create = false) }.exceptionOrNull() is CloudException.NoAccount)

        // Сервер не принял токен: это не выход из аккаунта.
        assertTrue(runCatching { cloud.changed(many.copy(idToken = "x.y.z"), null, null) }.exceptionOrNull().let { it != null && it !is CloudException.SignedOut })
    }
}
