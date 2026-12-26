package com.trenapp.data.sync

import com.trenapp.data.db.SyncSchema
import com.trenapp.domain.SeedFood
import com.trenapp.domain.StepKind
import org.json.JSONObject

/** Запись в том виде, в каком она лежит на сервере. [value] пустой — запись удалили. */
data class WireRow(val at: Long, val value: JSONObject?)

/** Записи одного документа: таблица → общий номер → запись. */
typealias PartRows = Map<String, Map<String, WireRow>>

/** База для синхронизации. Отдельно от Room, чтобы проверять слияние на настоящем SQLite без телефона. */
interface SyncSql {
    /** Числа приходят как Long и Double, текст — как String. */
    fun query(sql: String, vararg args: Any?): List<Map<String, Any?>>
    fun exec(sql: String, vararg args: Any?)
    fun insert(sql: String, vararg args: Any?): Long
}

/**
 * Записи пользователя для сервера и обратно. Правила — в docs/SYNC.md.
 *
 * На сервере записи лежат не по одной, а документами: тренировка с подходами, программа с днями, один день дневника.
 * Так за год набираются сотни документов, а не десятки тысяч, и хватает бесплатного объёма.
 *
 * Все функции вызываются внутри транзакции.
 */
class SyncStore(private val sql: SyncSql) {

    /**
     * @param part SQL: документ записи `r`; пусто — отправлять ещё рано
     * @param refs столбцы с номерами этого телефона: на сервер уходят общие номера
     */
    private class Table(val name: String, val part: String, val refs: Map<String, Ref> = emptyMap(), val parent: String? = null)

    /** @param must без этой записи нет и самой записи; иначе ссылка просто остаётся пустой */
    private class Ref(val table: String, val must: Boolean)

    /** Отправленное: какая запись и какое её изменение. */
    data class Mark(val table: String, val uid: String, val at: Long)

    data class Payload(val rows: PartRows, val marks: List<Mark>, val changed: Boolean)

    private val columns = HashMap<String, List<String>>()

    private fun columnsOf(table: String): List<String> = columns.getOrPut(table) {
        sql.query("PRAGMA table_info($table)").map { it["name"] as String }.filter { it != "id" }
    }

    /** Столбцы, которые уходят на сервер: по ним видно, что приложение обновилось и понимает больше. */
    fun format(): String = TABLES.joinToString(";") { t -> t.name + ":" + columnsOf(t.name).sorted().joinToString(",") }.hashCode().toString()

    /** Вход под другим аккаунтом или восстановленная копия: что было отправлено, неизвестно. */
    fun resetSent() = sql.exec("UPDATE sync_rows SET syncedAt = 0, part = ''")

    /** Раскладывает новые правки по документам. Вызывать после приёма: он сообщает, где лежат уже известные серверу записи. */
    fun prepare() {
        TABLES.forEach { t ->
            sql.exec(
                "UPDATE sync_rows SET part = ifnull((SELECT ${t.part} FROM ${t.name} r WHERE r.id = CAST(sync_rows.rowKey AS INTEGER)), '') " +
                    "WHERE tbl = '${t.name}' AND deleted = 0 AND updatedAt <> syncedAt" +
                    // Нетронутый встроенный продукт есть на каждом телефоне.
                    if (t.name == "foods") " AND updatedAt > 1" else "",
            )
        }
        // Удалили то, о чём сервер не знает: рассказывать не о чем. Но отметка нужна: такая же запись может прийти с
        // телефона, где стоит та же копия, и тогда удаление уйдёт следом ([accept]).
        sql.exec("UPDATE sync_rows SET syncedAt = updatedAt WHERE deleted = 1 AND part = '' AND syncedAt = 0")
    }

    /** Документы, которые ждут отправки, в том порядке, в каком записи ссылаются друг на друга: программы, тренировки, продукты,
     * блюда из них, дни. Программы и первые тренировки идут вместе с профилем: пачка записывается целиком, и телефон, который
     * вошёл посреди отправки, уже видит, какая программа настоящая ([oneProgram]). */
    fun waiting(): List<String> =
        sql.query("SELECT part, max(tbl = 'recipe_ingredients') AS dish FROM sync_rows WHERE updatedAt <> syncedAt AND part <> '' GROUP BY part")
            .map { Triple(it["part"] as String, ORDER.indexOf((it["part"] as String).substringBefore('-')), it["dish"] as Long) }
            .sortedWith(compareBy({ it.second }, { it.third }, { it.first }))
            .map { it.first }

    /**
     * Записывает пришедшее с сервера. Побеждает более поздняя правка; при равном времени — та, что уже на сервере:
     * тогда на всех телефонах получится одно и то же.
     * @param first первый обмен на этом телефоне: действующей остаётся программа из аккаунта
     */
    fun apply(parts: Map<String, PartRows>, first: Boolean = false) {
        if (parts.isEmpty()) return
        sql.exec("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 1)")
        val revived = HashSet<String>()
        var removed = false
        // Родители раньше вложенных, иначе ссылаться ещё не на что.
        TABLES.forEach { t ->
            parts.forEach { (part, tables) ->
                tables[t.name]?.forEach { (uid, row) -> if (accept(t, part, uid, row, revived)) removed = true }
            }
        }
        if (removed) TABLES.filter { it.parent != null }.forEach { t ->
            // Вложенные записи удалила сама база вместе с родителем: сервер об этом уже знает.
            sql.exec(
                "UPDATE sync_rows SET deleted = 1, syncedAt = updatedAt WHERE tbl = '${t.name}' AND deleted = 0 " +
                    "AND NOT EXISTS (SELECT 1 FROM ${t.name} r WHERE r.id = CAST(sync_rows.rowKey AS INTEGER))",
            )
        }
        oneProgram(if (first) parts else emptyMap())
        sql.exec("INSERT OR REPLACE INTO sync_state (id, applying) VALUES (0, 0)")
    }

    /** @return true — запись удалена, и с ней могли уйти вложенные */
    private fun accept(t: Table, part: String, uid: String, row: WireRow, revived: MutableSet<String>): Boolean {
        val known = sql.query("SELECT rowKey, updatedAt, syncedAt, deleted, part FROM sync_rows WHERE tbl = ? AND uid = ?", t.name, uid).firstOrNull()
        if (known != null) {
            val mine = known["updatedAt"] as Long
            val gone = known["deleted"] == 1L
            val sent = known["syncedAt"] == mine
            if (known["part"] != part) sql.exec("UPDATE sync_rows SET part = ? WHERE tbl = ? AND uid = ?", part, t.name, uid)
            if (row.at == mine && sent && gone == (row.value == null)) return false
            if (!gone && inProgress(t, known["rowKey"] as String)) return false
            // Тренировку удалили здесь, но позже исправили на другом телефоне: она возвращается вместе с подходами.
            val back = gone && t.parent != null && part in revived
            if (row.at < mine && !back) {
                if (sent) sql.exec("UPDATE sync_rows SET syncedAt = 0 WHERE tbl = ? AND uid = ?", t.name, uid)
                return false
            }
            val id = (known["rowKey"] as String).toLong()
            if (row.value == null) {
                if (!gone) sql.exec("DELETE FROM ${t.name} WHERE id = ?", id)
                sql.exec("UPDATE sync_rows SET deleted = 1, updatedAt = ?, syncedAt = ? WHERE tbl = ? AND uid = ?", row.at, row.at, t.name, uid)
                return !gone
            }
            val came = toLocal(t, row.value, fresh = gone) ?: return false
            // Правку сделала старая версия, которая о витаминах не знает.
            val before = if (t.name == "foods" && !gone && !row.value.has(MICROS)) sql.query("SELECT * FROM foods WHERE id = ?", id).firstOrNull() else null
            val other = before != null && before["seedKey"] != null && !sameFood(before, came)
            val values = if (other) came + (MICROS to "") else came
            if (gone) {
                if (t.parent == null) revived += part
                val new = insert(t, values)
                sql.exec(
                    "UPDATE sync_rows SET rowKey = ?, deleted = 0, updatedAt = ?, syncedAt = ? WHERE tbl = ? AND uid = ?",
                    new.toString(), row.at, row.at, t.name, uid,
                )
                placeSession(t, uid, new, row.value)
                placeProgram(t, uid, new, id, row.value)
            } else {
                if (values.isNotEmpty()) {
                    sql.exec("UPDATE ${t.name} SET ${values.keys.joinToString { "`$it` = ?" }} WHERE id = ?", *values.values.toTypedArray(), id)
                }
                sql.exec("UPDATE sync_rows SET updatedAt = ?, syncedAt = ? WHERE tbl = ? AND uid = ?", row.at, row.at, t.name, uid)
                // На сервере витаминов больше нет, а здесь они есть: возвращаем.
                if (before != null && !other && before[MICROS] != "") {
                    sql.exec("UPDATE sync_rows SET ${SyncSchema.TOUCH} WHERE tbl = 'foods' AND uid = ?", uid)
                }
                // Так же с местом программы и тренировки: старая версия отправила их без него.
                PLACE[t.name]?.takeIf { !row.value.has(it) && it in columnsOf(t.name) }?.let { column ->
                    if (sql.query("SELECT 1 AS x FROM ${t.name} WHERE id = ? AND $column NOT IN ('', 0)", id).isNotEmpty()) {
                        sql.exec("UPDATE sync_rows SET ${SyncSchema.TOUCH} WHERE tbl = ? AND uid = ?", t.name, uid)
                    }
                }
            }
            return false
        }
        val value = row.value ?: return false
        val values = toLocal(t, value, fresh = true) ?: return false
        val id = insert(t, values)
        sql.exec(
            "INSERT INTO sync_rows (tbl, rowKey, uid, updatedAt, syncedAt, deleted, part) VALUES (?, ?, ?, ?, ?, 0, ?)",
            t.name, id.toString(), uid, row.at, row.at, part,
        )
        placeSession(t, uid, id, value)
        return false
    }

    /** Тренировку записал телефон со старой версией, а она о местах не знает: дома это было или нет, говорит программа. */
    private fun placeSession(t: Table, uid: String, id: Long, value: JSONObject) {
        if (t.name != "workout_sessions" || value.has("home") || "home" !in columnsOf(t.name)) return
        // Программу могли тем временем и удалить: её номер остался в учёте.
        val program = value.opt("programId") as? String ?: return
        val key = sql.query("SELECT rowKey FROM sync_rows WHERE tbl = 'programs' AND uid = ?", program).firstOrNull()?.get("rowKey") as String? ?: return
        val dumbbells = trainedAtHome(key.toLong()) ?: return
        sql.exec("UPDATE workout_sessions SET home = 1, dumbbells = ? WHERE id = ?", if (dumbbells) 1 else 0, id)
        sql.exec("UPDATE sync_rows SET ${SyncSchema.TOUCH} WHERE tbl = 'workout_sessions' AND uid = ?", uid)
    }

    /**
     * Удалённую здесь программу вернул телефон со старой версией, и пришла она без места. Домашняя сошла бы за программу
     * для зала и заняла место настоящей.
     *
     * @param was под каким номером она была здесь до удаления
     */
    private fun placeProgram(t: Table, uid: String, id: Long, was: Long, value: JSONObject) {
        if (t.name != "programs" || value.has("place") || "place" !in columnsOf(t.name)) return
        val dumbbells = trainedAtHome(was) ?: return
        sql.exec("UPDATE programs SET place = 'HOME', gear = ? WHERE id = ?", if (dumbbells) "DUMBBELLS" else "", id)
        sql.exec("UPDATE sync_rows SET ${SyncSchema.TOUCH} WHERE tbl = 'programs' AND uid = ?", uid)
    }

    /** По этой программе занимаются дома: с гантелями или нет; null — в зале. Удалённую помнят её тренировки. */
    private fun trainedAtHome(program: Long): Boolean? {
        val now = sql.query("SELECT place, gear FROM programs WHERE id = ?", program).firstOrNull()
        if (now != null && now["place"] != "") return if (now["place"] == "HOME") "DUMBBELLS" in (now["gear"] as String).split(",") else null
        return sql.query("SELECT dumbbells FROM workout_sessions WHERE programId = ? AND home = 1 ORDER BY startedAt DESC LIMIT 1", program)
            .firstOrNull()?.let { it["dumbbells"] == 1L }
    }

    /** Из продукта базы сделали другой: витамины прежнего ему не подходят. */
    private fun sameFood(before: Map<String, Any?>, now: Map<String, Any?>): Boolean = SeedFood.same(
        before["name"] as String, (before["kcal"] as Number).toDouble(),
        (now["name"] ?: before["name"]) as String, ((now["kcal"] ?: before["kcal"]) as Number).toDouble(),
    )

    private fun insert(t: Table, values: Map<String, Any?>): Long = sql.insert(
        "INSERT INTO ${t.name} (${values.keys.joinToString { "`$it`" }}) VALUES (${values.keys.joinToString { "?" }})",
        *values.values.toTypedArray(),
    )

    /** Тренировку, которая идёт прямо сейчас, приём не трогает. */
    private fun inProgress(t: Table, rowKey: String): Boolean = when (t.name) {
        "workout_sessions" -> sql.query("SELECT 1 AS x FROM workout_sessions WHERE id = ? AND finishedAt IS NULL", rowKey.toLong()).isNotEmpty()
        "workout_sets" -> sql.query(
            "SELECT 1 AS x FROM workout_sets r JOIN workout_sessions s ON s.id = r.sessionId WHERE r.id = ? AND s.finishedAt IS NULL", rowKey.toLong(),
        ).isNotEmpty()
        else -> false
    }

    /**
     * Действующая программа одна. Если их несколько, остаётся та, которую составили позже. Время правки не подходит:
     * законченная тренировка тоже правит программу, и старая вытеснила бы новую.
     *
     * При первом обмене остаётся программа из аккаунта. Но если в аккаунте нет ни одной тренировки, а здесь они есть,
     * то его завели на новом телефоне сразу после анкеты, и настоящая — здешняя. По самой программе судить нельзя:
     * после перестройки она новая, сколько бы человек ни занимался.
     */
    private fun oneProgram(first: Map<String, PartRows>) {
        val all = sql.query(
            "SELECT p.id AS id, k.uid AS uid, p.createdAt AS made, " +
                "p.isActive AS active, EXISTS (SELECT 1 FROM workout_sessions s WHERE s.programId = p.id AND s.finishedAt IS NOT NULL) AS used " +
                "FROM programs p JOIN sync_rows k ON k.tbl = 'programs' AND k.rowKey = CAST(p.id AS TEXT)",
        )
        val newer = compareBy<Map<String, Any?>>({ it["made"] as Long }, { it["uid"] as String })
        val active = all.filter { it["active"] == 1L }
        if (active.isEmpty()) {
            // Два телефона выключили программы друг друга. Вернуть её в приложении нечем, поэтому включаем сами.
            all.maxWithOrNull(compareBy<Map<String, Any?>> { it["used"] as Long }.then(newer))?.let { turn(it, on = 1) }
            return
        }
        if (active.size == 1) return
        val account = first.values.flatMap { it["programs"].orEmpty().filterValues { r -> r.value?.optInt("isActive") == 1 }.keys }.toSet()
        val (theirs, mine) = active.partition { it["uid"] in account }
        val there = theirs.maxWithOrNull(newer)
        val here = mine.maxWithOrNull(newer)
        val keep = when {
            there == null || here == null -> active.maxWith(newer)
            first.values.any { it["workout_sessions"].orEmpty().any { r -> r.value.value != null } } -> there
            sql.query("SELECT 1 AS x FROM workout_sessions WHERE finishedAt IS NOT NULL LIMIT 1").isEmpty() -> there
            else -> here
        }
        active.filter { it !== keep }.forEach { turn(it, on = 0) }
    }

    /** Это правка: на сервере и на других телефонах должно стать так же. */
    private fun turn(program: Map<String, Any?>, on: Int) {
        sql.exec("UPDATE programs SET isActive = ? WHERE id = ?", on, program["id"])
        sql.exec("UPDATE sync_rows SET ${SyncSchema.TOUCH} WHERE tbl = 'programs' AND uid = ?", program["uid"])
    }

    /**
     * Содержимое документа: что было на сервере плюс свои более новые правки. Вызывать сразу после [apply] с тем же
     * ответом сервера. Строки, которых этот телефон не понял, остаются как были.
     */
    fun payload(part: String, server: PartRows): Payload {
        val out = server.mapValuesTo(LinkedHashMap()) { LinkedHashMap(it.value) }
        val marks = ArrayList<Mark>()
        var changed = false
        sql.query("SELECT tbl, rowKey, uid, updatedAt, deleted FROM sync_rows WHERE part = ? ORDER BY tbl, uid", part).forEach { r ->
            val t = TABLES.first { it.name == r["tbl"] }
            val uid = r["uid"] as String
            val at = r["updatedAt"] as Long
            val theirs = server[t.name]?.get(uid)
            if (theirs != null && theirs.at > at) return@forEach
            if (theirs == null || theirs.at < at) {
                val value = if (r["deleted"] == 1L) null else toWire(t, (r["rowKey"] as String).toLong()) ?: return@forEach
                out.getOrPut(t.name) { LinkedHashMap() }[uid] = WireRow(at, value)
                changed = true
            }
            marks += Mark(t.name, uid, at)
        }
        // Удалили тренировку или программу целиком: подходы и дни на сервере больше не нужны.
        val root = TABLES.firstOrNull { it.parent == null && out[it.name]?.values?.any { r -> r.value == null } == true && ROOTS[it.name]?.let(part::startsWith) == true }
        if (root != null && out.size > 1) return Payload(mapOf(root.name to out.getValue(root.name)), marks, true)
        return Payload(out, marks, changed)
    }

    /** Отправленным считается то изменение, которое ушло: пока шёл ответ, запись могли исправить ещё раз. */
    fun markSent(marks: List<Mark>) = marks.forEach { sql.exec("UPDATE sync_rows SET syncedAt = ? WHERE tbl = ? AND uid = ?", it.at, it.table, it.uid) }

    private fun uidOf(table: String, id: Any?): String? =
        sql.query("SELECT uid FROM sync_rows WHERE tbl = ? AND rowKey = ?", table, id.toString()).firstOrNull()?.get("uid") as String?

    private fun idOf(table: String, uid: String): Long? =
        (sql.query("SELECT rowKey FROM sync_rows WHERE tbl = ? AND uid = ? AND deleted = 0", table, uid).firstOrNull()?.get("rowKey") as String?)?.toLong()

    private fun toWire(t: Table, id: Long): JSONObject? {
        val row = sql.query("SELECT * FROM ${t.name} WHERE id = ?", id).firstOrNull() ?: return null
        val out = JSONObject()
        columnsOf(t.name).forEach { c ->
            val ref = t.refs[c]
            val v = when {
                row[c] == null -> null
                ref != null -> uidOf(ref.table, row[c])
                t.name == "plateau_steps" && c == "fromValue" -> mapItems(row["kind"] as String, row[c] as String) { uidOf("program_exercises", it) }
                else -> row[c]
            }
            out.put(c, v ?: JSONObject.NULL)
        }
        return out
    }

    /**
     * Значения для этой базы; null — нет записи, к которой эта относится. Столбцы, о которых здесь не знают (на другом
     * телефоне приложение новее), пропускаем, недостающие остаются прежними.
     */
    private fun toLocal(t: Table, value: JSONObject, fresh: Boolean): Map<String, Any?>? {
        val out = LinkedHashMap<String, Any?>()
        columnsOf(t.name).forEach { c ->
            if (!value.has(c)) return@forEach
            val v = value.get(c).takeIf { it != JSONObject.NULL }
            val ref = t.refs[c]
            when {
                ref != null && v != null -> {
                    val id = idOf(ref.table, v as String)
                    if (id == null && ref.must) return null
                    if (id != null || fresh) out[c] = id
                }
                ref != null && ref.must -> return null
                t.name == "plateau_steps" && c == "fromValue" && v != null ->
                    out[c] = mapItems(value.optString("kind"), v as String) { idOf("program_exercises", it)?.toString() }
                else -> out[c] = v
            }
        }
        return out
    }

    companion object {
        private const val MICROS = "micros"

        private fun uid(table: String, id: String) = "(SELECT k.uid FROM sync_rows k WHERE k.tbl = '$table' AND k.rowKey = CAST($id AS TEXT))"

        /** Начала номеров документов, от того, на что ссылаются, к тому, что ссылается. */
        private val ORDER = listOf("p", "w", "f", "steps", "d")

        /** Чьим удалением опустошается документ. */
        private val ROOTS = mapOf("programs" to "p-", "workout_sessions" to "w-", "foods" to "f-")

        /** Где записано место. Пусто или 0 — зал. */
        private val PLACE = mapOf("programs" to "place", "workout_sessions" to "home")

        private val TABLES = listOf(
            Table("programs", "'p-' || ${uid("programs", "r.id")}"),
            Table("program_days", "'p-' || ${uid("programs", "r.programId")}", mapOf("programId" to Ref("programs", true)), "programs"),
            Table(
                "program_exercises", "(SELECT 'p-' || ${uid("programs", "d.programId")} FROM program_days d WHERE d.id = r.dayId)",
                mapOf("dayId" to Ref("program_days", true)), "program_days",
            ),
            Table("foods", "'f-' || ${uid("foods", "r.id")}"),
            Table(
                "recipe_ingredients", "'f-' || ${uid("foods", "r.recipeId")}",
                mapOf("recipeId" to Ref("foods", true), "foodId" to Ref("foods", true)), "foods",
            ),
            Table(
                "workout_sessions", "CASE WHEN r.finishedAt IS NULL THEN '' ELSE 'w-' || ${uid("workout_sessions", "r.id")} END",
                mapOf("programId" to Ref("programs", false), "programDayId" to Ref("program_days", false)),
            ),
            Table(
                "workout_sets",
                "(SELECT 'w-' || ${uid("workout_sessions", "s.id")} FROM workout_sessions s WHERE s.id = r.sessionId AND s.finishedAt IS NOT NULL)",
                mapOf("sessionId" to Ref("workout_sessions", true)), "workout_sessions",
            ),
            Table(
                "plateau_steps", "'steps'",
                mapOf("sessionId" to Ref("workout_sessions", false), "programExerciseId" to Ref("program_exercises", false)),
            ),
            Table("body_metrics", "'d-' || r.epochDay"),
            Table("body_measures", "'d-' || r.epochDay"),
            Table("meal_entries", "'d-' || r.epochDay", mapOf("foodId" to Ref("foods", false))),
            Table("water_entries", "'d-' || r.epochDay"),
        )

        init {
            check(TABLES.map { it.name }.toSet() == SyncSchema.tables.map { it.name }.toSet())
        }

        /**
         * Пункты программы внутри [com.trenapp.data.db.PlateauStepEntity.fromValue]: «8-12|41,57» у нового диапазона,
         * «bench|41:8:12:120|…» у замены упражнения. Пункт, которого больше нет, выпадает из списка.
         */
        internal fun mapItems(kind: String, value: String, map: (String) -> String?): String {
            val head = value.substringBefore('|')
            if (head == value) return value
            val tail = value.substringAfter('|')
            return when (kind) {
                StepKind.RANGE.name -> head + "|" + tail.split(',').mapNotNull { if (it.isEmpty()) null else map(it) }.joinToString(",")
                StepKind.VARIANT.name -> (
                    listOf(head) + tail.split('|').mapNotNull { p -> map(p.substringBefore(':'))?.let { it + ":" + p.substringAfter(':') } }
                    ).joinToString("|")
                else -> value
            }
        }
    }
}
