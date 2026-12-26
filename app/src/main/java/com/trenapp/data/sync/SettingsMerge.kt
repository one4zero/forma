package com.trenapp.data.sync

import org.json.JSONArray
import org.json.JSONObject

/**
 * Настройки (профиль, пост, цель месяца) своего времени правки не хранят, поэтому рядом лежит список того, что
 * уже согласовано с сервером: отличие от него и есть новая правка.
 *
 * Обычную настройку берём целиком, более позднюю. Дни поста, периоды, скрытые советы и план по неделям — это списки,
 * которые пополняют с обоих телефонов: в них складываем правки по одной, иначе один телефон стёр бы отметки другого.
 */
object SettingsMerge {
    /**
     * @param apply что записать в настройки; null — убрать
     * @param rows полный список для сервера
     * @param push есть чем дополнить сервер
     * @param settled что согласовано уже сейчас, до отправки: всё, что пришло с сервера и учтено здесь
     */
    data class Result(val apply: Map<String, Any?>, val rows: Map<String, WireRow>, val push: Boolean, val settled: Map<String, WireRow>)

    /**
     * @param agreed согласованное в прошлый раз. Пока в нём нет заполненной анкеты, это первый обмен, и тогда главнее
     *   то, что в аккаунте. Пустым список бывает не всегда: план недели телефон записывает и до анкеты
     */
    fun merge(local: Map<String, Any>, agreed: Map<String, WireRow>, server: Map<String, WireRow>, now: Long): Result {
        val apply = LinkedHashMap<String, Any?>()
        val rows = LinkedHashMap<String, WireRow>()
        val settled = LinkedHashMap<String, WireRow>()
        var push = false
        val first = agreed[ONBOARDED] == null
        val account = first && server[ONBOARDED]?.value != null
        (local.keys + agreed.keys + server.keys).sorted().forEach { key ->
            if (key in LISTS) {
                val theirs = server[key]
                val here = items(local[key])
                val there = items(decode(theirs?.value))
                val all = list(key, local, agreed, server, first)
                if (all != here) apply[key] = all.ifEmpty { null }
                if (theirs != null) settled[key] = theirs
                if (all != there) {
                    rows[key] = WireRow(maxOf(now, (theirs?.at ?: 0) + 1), all.ifEmpty { null }?.let(::encode))
                    push = true
                } else if (theirs != null) {
                    rows[key] = theirs
                }
                return@forEach
            }
            val value = local[key]
            val before = agreed[key]
            val theirs = server[key]
            val mine = when {
                before == null -> if (value == null) null else WireRow(if (first) 0 else now, encode(value))
                decode(before.value) == value -> before
                else -> WireRow(maxOf(now, before.at + 1), value?.let(::encode))
            }
            if (theirs != null && (mine == null || theirs.at >= mine.at)) {
                rows[key] = theirs
                settled[key] = theirs
                val v = decode(theirs.value)
                if (v != value) apply[key] = v
            } else if (mine != null && account && theirs == null && key in SILENT) {
                // В аккаунте это не записано, потому что там обычное значение: главнее оно, а не ответ новой анкеты.
                apply[key] = null
            } else if (mine != null) {
                rows[key] = if (mine.at == 0L) mine.copy(at = now) else mine
                push = true
            }
        }
        return Result(apply, rows, push, settled)
    }

    /** Список с сервера и правки этого телефона: что здесь добавили и убрали с прошлого обмена. */
    private fun list(key: String, local: Map<String, Any>, agreed: Map<String, WireRow>, server: Map<String, WireRow>, first: Boolean): Set<String> {
        fun here(k: String) = items(local[k])
        fun before(k: String) = items(decode(agreed[k]?.value))
        fun there(k: String) = items(decode(server[k]?.value))
        if (key == PLAN) {
            // «понедельник:план». Телефон, где анкеты ещё не было, записал план по умолчанию: он ничей.
            if (local[ONBOARDED] != true) return there(key)
            val (mine, was, theirs) = Triple(weeks(here(key)), weeks(before(key)), weeks(there(key)))
            // План действует до следующей записи. Неделя, вписанная между чужими, поменяла бы его задним числом и оборвала
            // бы серию, поэтому в первый раз берём отсюда только то, что было до аккаунта.
            val start = theirs.keys.mapNotNull { it.toLongOrNull() }.minOrNull() ?: Long.MAX_VALUE
            val all = if (first) mine.filterKeys { (it.toLongOrNull() ?: Long.MAX_VALUE) < start } + theirs else theirs - (was.keys - mine.keys) + mine.filter { (k, v) -> was[k] != v }
            return all.map { "${it.key}:${it.value}" }.toSet()
        }
        val added = here(key) - before(key)
        val removed = before(key) - here(key)
        val other = OPPOSITE[key] ?: return there(key) + added - removed
        // Один и тот же день на двух телефонах отметили по-разному: в первый раз верим аккаунту, потом — тому, кто отправил позже.
        val opposite = here(other) - before(other)
        return if (first) there(key) + (added - there(other)) - removed else there(key) + added - removed - (opposite - added)
    }

    private fun items(v: Any?): Set<String> = (v as? Set<*>)?.map { it.toString() }?.toSet().orEmpty()

    private fun weeks(items: Set<String>): Map<String, String> = items.associate { it.substringBefore(':') to it.substringAfter(':') }

    private const val ONBOARDED = "onboarded"
    private const val PLAN = "plan_history"

    /** Записываются, только когда отличаются от обычного: зал, без снаряжения, без акцента. */
    private val SILENT = setOf("train_place", "home_gear", "train_accent")
    private val OPPOSITE = mapOf("fast_days_on" to "fast_days_off", "fast_days_off" to "fast_days_on")
    private val LISTS = OPPOSITE.keys + setOf("fast_periods", "hidden_tips", PLAN)

    private fun encode(v: Any): JSONObject = JSONObject().apply {
        when (v) {
            is Boolean -> put("b", v)
            is Int -> put("i", v)
            is Long -> put("i", v)
            is Double -> put("d", v)
            is Set<*> -> put("l", JSONArray(v.map { it.toString() }.sorted()))
            else -> put("s", v.toString())
        }
    }

    fun decode(o: JSONObject?): Any? = when {
        o == null -> null
        o.has("b") -> o.getBoolean("b")
        o.has("i") -> o.getInt("i")
        o.has("d") -> o.getDouble("d")
        o.has("l") -> o.getJSONArray("l").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        o.has("s") -> o.getString("s")
        else -> null
    }
}
