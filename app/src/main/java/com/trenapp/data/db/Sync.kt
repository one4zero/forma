package com.trenapp.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Учёт записей для синхронизации между телефонами: по строке на каждую запись пользователя.
 *
 * Свои номера (id) у каждого телефона собственные и совпадают с чужими, поэтому у записи есть ещё общий номер [uid].
 * Удалённая запись остаётся здесь с отметкой: иначе другой телефон вернул бы её обратно. Строки ведут триггеры базы
 * ([SyncSchema]), остальной код про них не знает.
 */
@Entity(tableName = "sync_rows", primaryKeys = ["tbl", "rowKey"], indices = [Index(value = ["tbl", "uid"], unique = true), Index("part")])
data class SyncRowEntity(
    /** Таблица записи. */
    val tbl: String,
    /** id записи на этом телефоне. */
    val rowKey: String,
    /** Общий номер записи: один и тот же на всех телефонах. */
    val uid: String,
    /** Когда запись последний раз меняли или удалили, мс. */
    val updatedAt: Long,
    /** Какое изменение ([updatedAt]) уже отправлено; 0 — не отправляли. Запись ждёт отправки, пока они различаются. */
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
    /** В каком документе на сервере лежит запись ([com.trenapp.data.sync.SyncStore]); пусто — ещё не отправляли и не получали. */
    @ColumnInfo(defaultValue = "") val part: String = "",
)

/**
 * Одна строка с id = 0. Пока [applying] включён, триггеры молчат: так записывают пришедшее с другого телефона,
 * иначе оно выглядело бы своей новой правкой. Включать и выключать только внутри одной транзакции.
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: Int = 0,
    @ColumnInfo(defaultValue = "0") val applying: Boolean = false,
)

@Dao
interface SyncDao {
    @Upsert
    suspend fun setState(state: SyncStateEntity)

    /**
     * Правки, которые ждут отправки; 0 — таких нет. Это сумма их времён: число меняется с каждой правкой, но не от того,
     * что отправка не удалась. Нетронутые встроенные продукты (время 1) не отправляем, идущую тренировку — после её конца.
     */
    @Query(
        "SELECT ifnull(sum(updatedAt), 0) FROM sync_rows k WHERE updatedAt <> syncedAt AND NOT (tbl = 'foods' AND updatedAt = 1) " +
            "AND NOT (tbl = 'workout_sessions' AND deleted = 0 AND EXISTS (SELECT 1 FROM workout_sessions s WHERE s.id = CAST(k.rowKey AS INTEGER) AND s.finishedAt IS NULL)) " +
            "AND NOT (tbl = 'workout_sets' AND EXISTS (SELECT 1 FROM workout_sessions s WHERE s.finishedAt IS NULL) AND updatedAt >= (SELECT max(startedAt) FROM workout_sessions s WHERE s.finishedAt IS NULL))",
    )
    fun waiting(): Flow<Long>
}

/**
 * Записи, которые сделал не человек: встроенные продукты и дополнения при обновлении приложения. Своей правкой они не
 * считаются, иначе чистая установка на втором телефоне затёрла бы то, что человек исправил на первом.
 */
suspend fun AppDatabase.quietly(block: suspend () -> Unit) = withTransaction {
    syncDao().setState(SyncStateEntity(applying = true))
    block()
    syncDao().setState(SyncStateEntity(applying = false))
    // Новым записям учёт нужен тоже, но с давним временем.
    SyncSchema.tables.forEach { openHelper.writableDatabase.execSQL(SyncSchema.fill(it)) }
}

/**
 * SQL учёта для синхронизации. Старый SQLite в Android 8 (3.18) не знает UPSERT и новых функций времени,
 * поэтому только простые запросы.
 */
object SyncSchema {

    /**
     * @param uid общий номер новой записи, `new` — сама запись. У того, что и так одно на всех телефонах
     *   (день замеров, встроенный продукт), номер постоянный, у остального случайный
     * @param known общий номер записи, которая появилась до учёта, `r` — сама запись. Он выводится из её содержимого:
     *   у одной и той же записи из старой копии на двух телефонах номер получится одинаковый, и она не задвоится
     * @param at когда её меняли, по её же данным
     */
    class Table(val name: String, val uid: String = RANDOM, val known: String, val at: String, val join: String = "")

    private const val RANDOM = "lower(hex(randomblob(16)))"
    private const val NOW = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
    /** Отметить правку. Часы телефона могли перевести назад: новая правка всё равно позже прежней. */
    const val TOUCH = "updatedAt = max(updatedAt + 1, $NOW)"
    private const val PROGRAM = "JOIN program_days d ON d.id = r.dayId JOIN programs p ON p.id = d.programId"

    val tables = listOf(
        Table("programs", known = "r.id || '-' || r.createdAt", at = "r.createdAt"),
        Table("program_days", known = "r.id || '-' || p.createdAt", at = "p.createdAt", join = "JOIN programs p ON p.id = r.programId"),
        Table("program_exercises", known = "r.id || '-' || p.createdAt", at = "p.createdAt", join = PROGRAM),
        Table("workout_sessions", known = "r.id || '-' || r.startedAt", at = "ifnull(r.finishedAt, r.startedAt)"),
        Table(
            "workout_sets", known = "r.id || '-' || s.startedAt", at = "ifnull(r.completedAt, s.startedAt)",
            join = "JOIN workout_sessions s ON s.id = r.sessionId",
        ),
        Table("plateau_steps", known = "r.id || '-' || r.appliedAt", at = "max(r.appliedAt, ifnull(r.closedAt, 0))"),
        Table("body_metrics", uid = "'day-' || new.epochDay", known = "'day-' || r.epochDay", at = "r.epochDay * 86400000"),
        Table("body_measures", uid = "'day-' || new.epochDay", known = "'day-' || r.epochDay", at = "r.epochDay * 86400000"),
        Table(
            "foods",
            uid = "CASE WHEN new.seedKey IS NOT NULL THEN 'seed-' || new.seedKey ELSE $RANDOM END",
            known = "CASE WHEN r.seedKey IS NOT NULL THEN 'seed-' || r.seedKey ELSE r.id || '-' || hex(r.name) END",
            // Исправленный, убранный или свой продукт важнее нетронутого встроенного.
            at = "CASE WHEN r.seedKey IS NULL OR r.isEdited = 1 OR r.isArchived = 1 OR r.isFavorite = 1 THEN 2 ELSE 1 END",
        ),
        Table(
            "recipe_ingredients", known = "r.id || '-' || r.foodId || '-' || hex(f.name)", at = "1",
            join = "JOIN foods f ON f.id = r.recipeId",
        ),
        // Время приёма и доза правятся, поэтому в номер идут день и продукт.
        Table("meal_entries", known = "r.id || '-' || r.epochDay || '-' || ifnull(r.foodId, r.supplement)", at = "r.createdAt"),
        Table("water_entries", known = "r.id || '-' || r.createdAt", at = "r.createdAt"),
    )

    /** Завести учёт для записей, у которых его ещё нет. */
    fun fill(t: Table): String =
        "INSERT OR IGNORE INTO sync_rows (tbl, rowKey, uid, updatedAt, syncedAt, deleted) " +
            "SELECT '${t.name}', CAST(r.id AS TEXT), ${t.known}, ${t.at}, 0, 0 FROM ${t.name} r ${t.join} " +
            "WHERE NOT EXISTS (SELECT 1 FROM sync_rows k WHERE k.tbl = '${t.name}' AND k.rowKey = CAST(r.id AS TEXT))"

    /**
     * Триггеры таблицы: имя и текст.
     * @param columns все столбцы таблицы: запись, сохранённую без изменений, правкой не считаем
     */
    fun triggers(t: Table, columns: List<String>): Map<String, String> {
        val own = "NOT EXISTS (SELECT 1 FROM sync_state WHERE applying = 1)"
        val changed = columns.joinToString(" OR ") { "old.`$it` IS NOT new.`$it`" }
        fun row(r: String) = "tbl = '${t.name}' AND rowKey = CAST($r.id AS TEXT)"
        fun trigger(event: String, `when`: String, body: String): Pair<String, String> {
            val name = "sync_${t.name}_${event.lowercase()}"
            return name to "CREATE TRIGGER $name AFTER $event ON ${t.name} WHEN $`when` BEGIN $body END"
        }
        // День взвешивания удалили и записали снова: это та же запись, и что её уже отправляли, забывать нельзя.
        val again = if (t.uid == RANDOM) "" else
            "UPDATE sync_rows SET rowKey = CAST(new.id AS TEXT), deleted = 0, $TOUCH WHERE tbl = '${t.name}' AND uid = ${t.uid}; "
        return mapOf(
            // Не INSERT OR REPLACE: внутри триггера правило берётся у внешнего запроса, и вместо замены вышла бы ошибка.
            trigger(
                "INSERT", own,
                "$again" +
                    "INSERT INTO sync_rows (tbl, rowKey, uid, updatedAt, syncedAt, deleted) " +
                    "SELECT '${t.name}', CAST(new.id AS TEXT), ${t.uid}, $NOW, 0, 0 " +
                    "WHERE NOT EXISTS (SELECT 1 FROM sync_rows WHERE ${row("new")});",
            ),
            trigger("UPDATE", "$own AND ($changed)", "UPDATE sync_rows SET $TOUCH WHERE ${row("new")};"),
            // Отметка нужна, даже если запись не отправляли: на другом телефоне она может быть из той же копии.
            trigger("DELETE", own, "UPDATE sync_rows SET deleted = 1, $TOUCH WHERE ${row("old")};"),
        )
    }

    /**
     * Что выполнить, чтобы триггеры стояли как надо, а у прежних записей появился учёт. Пусто, если всё уже на месте.
     * @param now триггеры, которые есть в базе: имя и текст
     * @param columns столбцы таблицы: новый столбец должен попасть в условие, тогда триггеры ставятся заново
     */
    fun plan(now: Map<String, String>, columns: (String) -> List<String>): List<String> {
        val need = tables.associateWith { triggers(it, columns(it.name)) }
        if (now == need.values.fold(emptyMap<String, String>()) { a, b -> a + b }) return emptyList()
        return now.keys.map { "DROP TRIGGER IF EXISTS $it" } + need.flatMap { (t, list) -> listOf(fill(t)) + list.values }
    }

    /** Вызывается при каждом открытии базы, но пишет в неё, только если есть что менять. */
    fun install(db: SupportSQLiteDatabase) {
        val now = HashMap<String, String>()
        db.query("SELECT name, sql FROM sqlite_master WHERE type = 'trigger' AND substr(name, 1, 5) = 'sync_'").use { c ->
            while (c.moveToNext()) now[c.getString(0)] = c.getString(1)
        }
        val todo = plan(now) { table ->
            db.query("PRAGMA table_info($table)").use { c ->
                val name = c.getColumnIndexOrThrow("name")
                buildList { while (c.moveToNext()) add(c.getString(name)) }
            }
        }
        if (todo.isEmpty()) return
        db.beginTransaction()
        try {
            todo.forEach(db::execSQL)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
