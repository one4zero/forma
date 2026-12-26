package com.trenapp.domain

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Продукт из JSON: значения на 100 г; [grams] — сколько съели, если запись сразу идёт в дневник. */
data class FoodDraft(
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double = 0.0,
    val pieceGrams: Double? = null,
    val drink: Boolean = false,
    val grams: Double? = null,
)

sealed interface FoodJsonResult {
    data class Ok(val foods: List<FoodDraft>) : FoodJsonResult
    data class Error(val message: String) : FoodJsonResult
}

/**
 * Продукты из JSON: один объект, массив или объект со списком в «products» / «foods» / «items».
 * Несколько таких кусков подряд (завтрак и обед двумя блоками) складываются вместе.
 * Текст вокруг JSON (ответ ИИ, блок ```json) пропускается. Ключи можно писать по-английски
 * или по-русски, числа — строкой и с запятой.
 */
object FoodJson {

    const val TEMPLATE = """[
  {
    "name": "Творог 5%",
    "kcal": 121,
    "protein": 17.2,
    "fat": 5,
    "carbs": 1.8,
    "fiber": 0,
    "grams": 200
  }
]"""

    /** Что копируется кнопкой «Скопировать шаблон»: просьба для ИИ и сам шаблон. */
    const val PROMPT = "Посчитай КБЖУ на 100 г и верни продукты в JSON по шаблону. " +
        "grams — сколько съедено, если не знаешь — не пиши. Для штучных продуктов добавь piece_g — вес одной штуки, " +
        "для напитков drink: true.\n\n" + TEMPLATE

    private const val MAX_ITEMS = 50

    private val NAME = listOf("name", "title", "product", "food", "название", "продукт")
    private val KCAL = listOf("kcal", "calories", "energy", "ккал", "калории", "калорийность")
    private val PROTEIN = listOf("protein", "proteins", "p", "белки", "белок")
    private val FAT = listOf("fat", "fats", "f", "жиры", "жир")
    private val CARBS = listOf("carbs", "carbohydrates", "c", "углеводы")
    private val FIBER = listOf("fiber", "fibre", "клетчатка")
    private val PIECE = listOf("piece_g", "piece", "serving_g", "вес_штуки", "штука")
    private val DRINK = listOf("drink", "is_drink", "напиток")
    private val GRAMS = listOf("grams", "g", "weight", "amount", "граммы", "вес", "съедено")
    private val LISTS = listOf("products", "foods", "items", "продукты")

    fun parse(text: String): FoodJsonResult {
        val unreadable = FoodJsonResult.Error("JSON не читается: проверьте скобки, кавычки и запятые.")
        val chunks = ArrayList<List<Any?>>()
        var at = 0
        while (true) {
            val start = text.indexOfAny(charArrayOf('[', '{'), at)
            if (start < 0) break
            val end = closing(text, start)
            val chunk = text.substring(start, if (end < 0) text.length else end + 1)
            val root = if (end < 0) null else runCatching { JSONTokener(chunk).nextValue() }.getOrNull()
            when {
                root is JSONArray -> chunks.add(List(root.length()) { root.opt(it) })
                root is JSONObject -> {
                    val list = LISTS.firstNotNullOfOrNull { k -> keyOf(root, k)?.let { root.opt(it) as? JSONArray } }
                    if (list != null) {
                        chunks.add(List(list.length()) { list.opt(it) })
                    } else if (raw(root, NAME) != null || chunks.none { c -> c.any { it is JSONObject } }) {
                        chunks.add(listOf(root))
                    }
                    // Иначе это итог после списка: «{"kcal": 1500, …}» без названия.
                }
                // Пропустить испорченный кусок молча нельзя: человек решил бы, что добавилось всё.
                '{' in chunk && ':' in chunk -> return unreadable
            }
            // Скобка в обычном тексте, например «[на 100 г]», — не JSON, идём дальше.
            at = if (end < 0) start + 1 else end + 1
        }
        if (chunks.isEmpty()) {
            return if (text.any { it == '[' || it == '{' }) unreadable else FoodJsonResult.Error("Не нашёл JSON. Вставьте объект {…} или список […], как в шаблоне.")
        }
        // Списки без единого объекта рядом с настоящими — тоже текст: сноска «[1]».
        val items = chunks.filter { c -> c.any { it is JSONObject } }.ifEmpty { chunks.take(1) }.flatten()
        if (items.isEmpty()) return FoodJsonResult.Error("Список пустой.")
        if (items.size > MAX_ITEMS) return FoodJsonResult.Error("За раз — не больше $MAX_ITEMS продуктов.")
        val out = ArrayList<FoodDraft>(items.size)
        items.forEachIndexed { i, item ->
            val label = if (items.size > 1) "Продукт ${i + 1}" else "Продукт"
            val o = item as? JSONObject ?: return FoodJsonResult.Error("$label: нужен объект {…}.")
            out += draft(o, label).getOrElse { return FoodJsonResult.Error(it.message.orEmpty()) }
        }
        return FoodJsonResult.Ok(out)
    }

    /** Где закрывается скобка, открытая в [start]; скобки внутри строк не считаются. -1 — не закрыта. */
    private fun closing(text: String, start: Int): Int {
        var depth = 0
        var quoted = false
        var i = start
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '\\' -> i++
                c == '"' -> quoted = !quoted
                quoted -> Unit
                c == '[' || c == '{' -> depth++
                c == ']' || c == '}' -> if (--depth == 0) return i
            }
            i++
        }
        return -1
    }

    private fun draft(o: JSONObject, label: String): Result<FoodDraft> = runCatching {
        val name = text(o, NAME)?.trim()?.take(80)?.replaceFirstChar { it.uppercase() }
        require(!name.isNullOrBlank()) { "$label: нет названия (name)." }
        val who = "«$name»"
        fun need(keys: List<String>, field: String, max: Double): Double {
            val v = number(o, keys) ?: throw IllegalArgumentException("$who: нет поля $field.")
            require(v in 0.0..max) { "$who: $field должно быть от 0 до ${max.toInt()}." }
            return v
        }
        val kcal = need(KCAL, "kcal", 950.0)
        val protein = need(PROTEIN, "protein", 100.0)
        val fat = need(FAT, "fat", 100.0)
        val carbs = need(CARBS, "carbs", 100.0)
        require(protein + fat + carbs <= 101.0) { "$who: белков, жиров и углеводов вместе больше 100 г на 100 г." }
        val fiber = number(o, FIBER) ?: 0.0
        require(fiber in 0.0..100.0) { "$who: fiber должно быть от 0 до 100." }
        val piece = number(o, PIECE)?.takeIf { it > 0 }
        require(piece == null || piece <= 2000) { "$who: piece_g больше 2000 г." }
        val grams = number(o, GRAMS)?.takeIf { it > 0 }
        require(grams == null || grams <= 5000) { "$who: grams больше 5000 г." }
        FoodDraft(name, kcal, protein, fat, carbs, fiber, piece, flag(o, DRINK), grams)
    }

    private fun keyOf(o: JSONObject, wanted: String): String? =
        o.keys().asSequence().firstOrNull { it.trim().lowercase() == wanted }

    private fun raw(o: JSONObject, keys: List<String>): Any? =
        keys.firstNotNullOfOrNull { k -> keyOf(o, k)?.let { o.opt(it) }?.takeIf { it != JSONObject.NULL } }

    private fun text(o: JSONObject, keys: List<String>): String? = raw(o, keys)?.toString()

    private val numberRegex = Regex("""-?\d+(?:[.,]\d+)?""")

    private fun number(o: JSONObject, keys: List<String>): Double? = when (val v = raw(o, keys)) {
        is Number -> v.toDouble()
        is String -> numberRegex.find(v)?.value?.replace(',', '.')?.toDoubleOrNull()
        else -> null
    }

    private fun flag(o: JSONObject, keys: List<String>): Boolean = when (val v = raw(o, keys)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.trim().lowercase() in setOf("true", "да", "yes", "1")
        else -> false
    }
}
