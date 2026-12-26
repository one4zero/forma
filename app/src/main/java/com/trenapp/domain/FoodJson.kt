package com.trenapp.domain

import com.trenapp.i18n.cap
import com.trenapp.i18n.quoted
import com.trenapp.i18n.t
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
    /** Витамины, минералы и омега-3 на 100 г; чего нет в JSON, того нет и здесь. */
    val micros: Map<Micro, Double> = emptyMap(),
)

sealed interface FoodJsonResult {
    /** @param skipped что не прочиталось и почему; только при чтении одних витаминов */
    data class Ok(val foods: List<FoodDraft>, val skipped: List<String> = emptyList()) : FoodJsonResult
    data class Error(val message: String) : FoodJsonResult
}

/**
 * Продукты из JSON: один объект, массив или объект со списком в «products» / «foods» / «items».
 * Несколько таких кусков подряд (завтрак и обед двумя блоками) складываются вместе.
 * Текст вокруг JSON (ответ ИИ, блок ```json) пропускается. Ключи можно писать по-английски
 * или по-русски, числа — строкой и с запятой.
 */
object FoodJson {

    private const val SHAPE = """[
  {
    "name": "%NAME%",
    "kcal": 121,
    "protein": 17.2,
    "fat": 5,
    "carbs": 1.8,
    "fiber": 0,
    "grams": 200,
    "micro": {
      "a_mcg": 42, "b1_mg": 0.04, "b2_mg": 0.38, "b6_mg": 0.03, "b9_mcg": 15, "b12_mcg": 0.8,
      "c_mg": 0, "d_mcg": 0, "e_mg": 0.15, "k_mcg": 0.4, "pp_mg": 4,
      "calcium_mg": 144, "magnesium_mg": 18, "iron_mg": 0.25, "zinc_mg": 0.8, "potassium_mg": 229,
      "epa_dha_mg": 0, "ala_g": 0.02
    }
  }
]"""

    val TEMPLATE: String get() = SHAPE.replace("%NAME%", t("Творог 5%"))

    private val MICRO_RULES: String get() = t("micro — на 100 г, единицы стоят в названиях полей: mcg — микрограммы, mg — миллиграммы. " +
        "Для блюда сложи состав продуктов из таблиц (USDA) с учётом готовки. a — ретиноловый эквивалент, pp — ниациновый, " +
        "b9 — фолаты, epa_dha — сумма EPA и DHA, ala — альфа-линоленовая кислота. Чего совсем не знаешь, то поле пропусти, а не ставь 0.")

    /** Что копируется кнопкой «Скопировать шаблон»: просьба для ИИ и сам шаблон. */
    val PROMPT: String get() = t("Посчитай КБЖУ, витамины и минералы на 100 г и верни продукты в JSON по шаблону. " +
        "grams — сколько съедено, если не знаешь — не пиши. Для штучных продуктов добавь piece_g — вес одной штуки, " +
        "для напитков drink: true.") + "\n" + MICRO_RULES + "\n\n" + TEMPLATE

    const val MAX_ITEMS = 50

    /** Просьба дописать витамины продуктам, у которых их ещё нет. Ответ читает [parse], КБЖУ в нём не важны. */
    fun microRequest(foods: List<FoodDraft>): String = t("Допиши этим продуктам витамины и минералы. Верни тот же JSON с теми же " +
        "названиями и числами, у каждого продукта заполни micro. Поля в нём: {0}.", MICRO_KEYS) + "\n" + MICRO_RULES + "\n\n" +
        foods.joinToString(",\n", "[\n", "\n]") { f ->
            "  {\"name\": ${JSONObject.quote(f.name)}, \"kcal\": ${plain(f.kcal)}, \"protein\": ${plain(f.protein)}, \"fat\": ${plain(f.fat)}, " +
                "\"carbs\": ${plain(f.carbs)}, \"micro\": {}}"
        }

    private const val MICRO_KEYS = "a_mcg, b1_mg, b2_mg, b6_mg, b9_mcg, b12_mcg, c_mg, d_mcg, e_mg, k_mcg, pp_mg, " +
        "calcium_mg, magnesium_mg, iron_mg, zinc_mg, potassium_mg, epa_dha_mg, ala_g"

    private fun plain(v: Double): String = if (v % 1.0 == 0.0) "${v.toLong()}" else "$v"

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

    /**
     * @param onlyMicros ответ на [microRequest]: нужны название и витамины, остальное не проверяем, а продукт с ошибкой
     * пропускаем, чтобы из-за него не пропали остальные
     */
    fun parse(text: String, onlyMicros: Boolean = false): FoodJsonResult {
        val unreadable = FoodJsonResult.Error(t("JSON не читается: проверьте скобки, кавычки и запятые."))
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
            return if (text.any { it == '[' || it == '{' }) unreadable else FoodJsonResult.Error(t("Не нашёл JSON. Вставьте объект {…} или список […], как в шаблоне."))
        }
        // Списки без единого объекта рядом с настоящими — тоже текст: сноска «[1]».
        val items = chunks.filter { c -> c.any { it is JSONObject } }.ifEmpty { chunks.take(1) }.flatten()
        if (items.isEmpty()) return FoodJsonResult.Error(t("Список пустой."))
        if (items.size > MAX_ITEMS) return FoodJsonResult.Error(t("За раз — не больше {0} продуктов.", MAX_ITEMS))
        val out = ArrayList<FoodDraft>(items.size)
        val skipped = ArrayList<String>()
        items.forEachIndexed { i, item ->
            val label = if (items.size > 1) t("Продукт {0}", i + 1) else t("Продукт")
            val o = item as? JSONObject ?: return FoodJsonResult.Error(t("{0}: нужен объект {…}.", label))
            val draft = if (onlyMicros) vitamins(o, label) else draft(o, label)
            out += draft.getOrElse {
                if (!onlyMicros) return FoodJsonResult.Error(it.message.orEmpty())
                skipped += it.message.orEmpty()
                return@forEachIndexed
            }
        }
        return if (out.isEmpty()) FoodJsonResult.Error(skipped.first()) else FoodJsonResult.Ok(out, skipped)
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

    private fun vitamins(o: JSONObject, label: String): Result<FoodDraft> = runCatching {
        val name = text(o, NAME)?.trim()
        require(!name.isNullOrBlank()) { t("{0}: нет названия (name).", label) }
        FoodDraft(name, 0.0, 0.0, 0.0, 0.0, micros = micros(o, quoted(name)))
    }

    private fun draft(o: JSONObject, label: String): Result<FoodDraft> = runCatching {
        val name = text(o, NAME)?.trim()?.take(80)?.cap()
        require(!name.isNullOrBlank()) { t("{0}: нет названия (name).", label) }
        val who = quoted(name)
        fun need(keys: List<String>, field: String, max: Double): Double {
            val v = number(o, keys) ?: throw IllegalArgumentException(t("{0}: нет поля {1}.", who, field))
            require(v in 0.0..max) { t("{0}: {1} должно быть от 0 до {2}.", who, field, max.toInt()) }
            return v
        }
        val kcal = need(KCAL, "kcal", 950.0)
        val protein = need(PROTEIN, "protein", 100.0)
        val fat = need(FAT, "fat", 100.0)
        val carbs = need(CARBS, "carbs", 100.0)
        require(protein + fat + carbs <= 101.0) { t("{0}: белков, жиров и углеводов вместе больше 100 г на 100 г.", who) }
        val fiber = number(o, FIBER) ?: 0.0
        require(fiber in 0.0..100.0) { t("{0}: fiber должно быть от 0 до 100.", who) }
        val piece = number(o, PIECE)?.takeIf { it > 0 }
        require(piece == null || piece <= 2000) { t("{0}: piece_g больше 2000 г.", who) }
        val grams = number(o, GRAMS)?.takeIf { it > 0 }
        require(grams == null || grams <= 5000) { t("{0}: grams больше 5000 г.", who) }
        FoodDraft(name, kcal, protein, fat, carbs, fiber, piece, flag(o, DRINK), grams, micros(o, who))
    }

    /**
     * Как называют каждый нутриент: по-английски, по-русски и значком. Кириллические «а», «с», «е» выглядят как латинские.
     * Просто «омега-3» здесь нет: у ореха это растительная, у рыбы — EPA и DHA, и спутать их значит насчитать лишнее.
     */
    private val MICRO_NAMES: Map<String, Micro> = buildMap {
        fun add(m: Micro, vararg names: String) = names.forEach { put(it, m) }
        add(Micro.A, "a", "а", "retinol", "ретинол")
        add(Micro.B1, "b1", "в1", "б1", "thiamin", "thiamine", "тиамин")
        add(Micro.B2, "b2", "в2", "б2", "riboflavin", "рибофлавин")
        add(Micro.B6, "b6", "в6", "б6", "pyridoxine", "пиридоксин")
        add(Micro.B9, "b9", "в9", "б9", "folate", "folates", "folic_acid", "фолат", "фолаты", "фолиевая_кислота")
        add(Micro.B12, "b12", "в12", "б12", "cobalamin", "кобаламин")
        add(Micro.C, "c", "с", "ascorbic_acid", "аскорбиновая_кислота")
        add(Micro.D, "d", "д", "d3", "д3")
        add(Micro.E, "e", "е", "tocopherol", "токоферол")
        add(Micro.K, "k", "к", "k1", "к1")
        add(Micro.PP, "pp", "рр", "пп", "b3", "в3", "б3", "niacin", "ниацин")
        add(Micro.CALCIUM, "ca", "calcium", "кальций")
        add(Micro.MAGNESIUM, "mg", "magnesium", "магний")
        add(Micro.IRON, "fe", "iron", "железо")
        add(Micro.ZINC, "zn", "zinc", "цинк")
        add(Micro.POTASSIUM, "potassium", "калий")
        add(Micro.OMEGA3, "epa_dha", "dha_epa", "omega3_epa_dha", "омега3_epa_dha", "эпк_дгк")
        add(Micro.ALA, "ala", "алк", "omega3_ala", "омега3_алк")
    }

    /** Единица, в которой число записано: сколько в ней микрограммов. МЕ понимаем только у витамина D. */
    private val UNITS = mapOf(
        "mcg" to 1.0, "ug" to 1.0, "µg" to 1.0, "μg" to 1.0, "мкг" to 1.0, "mg" to 1e3, "мг" to 1e3, "g" to 1e6, "г" to 1e6,
        "iu" to null, "ме" to null, "me" to null,
    )
    private val ownUnit: Map<Micro, Double> = Micro.entries.associateWith {
        when (it) {
            Micro.A, Micro.B9, Micro.B12, Micro.D, Micro.K -> 1.0
            Micro.ALA -> 1e6
            else -> 1e3
        }
    }
    private val PREFIX = Regex("^(?:vitamin|vit|витамин|вит)_(?=.)")
    private val GLUE = Regex("[\\s\\-+,.()/:]+")
    private val NOISE = setOf("rae", "dfe", "ne", "рэ", "нэ", "per", "100g")

    /** Слова после числа, которые о единице не говорят. */
    private val FILLER = setOf("на", "в", "per", "in", "около", "примерно") + NOISE

    /**
     * Единица сразу после числа: «40 МЕ/100 г» — «ме». Пусто — её не написали.
     * null — написано то, чего мы не понимаем («20 %» от чьей-то нормы): такое число лучше пропустить, чем прочитать неверно.
     */
    private fun unitAfter(rest: String): String? {
        val tail = rest.trimStart(' ', '\u00A0', '\u202F', '(', '[', ',')
        if (tail.startsWith('%')) return null
        val word = tail.takeWhile { it.isLetter() }
        return when {
            word.isEmpty() || word in FILLER -> ""
            word in UNITS -> word
            word.startsWith("микрог") || word.startsWith("microg") -> "mcg"
            word.startsWith("миллиг") || word.startsWith("millig") -> "mg"
            word.startsWith("грам") || word.startsWith("gram") -> "g"
            else -> null
        }
    }

    /** Витамины лежат отдельным объектом («micro», «vitamins», «минералы») или прямо рядом с КБЖУ. */
    private fun micros(o: JSONObject, who: String): Map<Micro, Double> {
        val out = LinkedHashMap<Micro, Double>()
        /** @param group название блока, в котором лежит поле: «minerals» */
        fun take(key: String, value: Any?, group: String?) {
            val nested = group != null
            val prefixed = key.trim().lowercase().replace('ё', 'е').replace(GLUE, "_").trim('_')
            val bare = prefixed.replace(PREFIX, "").replace(Regex("^(omega|омега)_3"), "$1" + "3").replace(Regex("^b_(?=\\d)"), "b")
            val words = bare.split('_').filter { it !in NOISE }.toMutableList()
            val unit = words.lastOrNull()?.takeIf { words.size > 1 && it in UNITS }?.also { words.removeAt(words.lastIndex) }
            var micro = MICRO_NAMES[words.joinToString("_")] ?: return
            // Рядом с КБЖУ одинокие «c» и «e» — это не витамины.
            if (!nested && unit == null && bare == prefixed && (words[0].length < 2 || micro == Micro.MAGNESIUM && words[0] == "mg")) return
            val number = when (value) {
                is Number -> value.toDouble()
                is String -> numberIn(value)
                else -> null
            } ?: return
            // Единица у самого числа («42 мкг») точнее той, что в названии поля.
            val own = if (value is String) unitAfter(value.lowercase().substring(numberRegex.find(value)!!.range.last + 1)) ?: return else ""
            val said = own.ifEmpty { unit }
            // Значок K есть и у витамина, и у калия. Витамин K считают только в микрограммах, а среди минералов его нет.
            val lone = words.singleOrNull().let { it == "k" || it == "к" } && !prefixed.contains(PREFIX)
            if (lone && (said == "mg" || said == "мг" || group.orEmpty().lowercase().let { g -> MINERAL_GROUPS.any { it in g } })) micro = Micro.POTASSIUM
            val scale = when {
                said == null -> 1.0
                UNITS[said] != null -> UNITS.getValue(said)!! / ownUnit.getValue(micro)
                micro == Micro.D -> 1 / Micro.IU_PER_MCG
                else -> return
            }
            val v = number * scale
            require(v >= 0) { t("{0}: {1} меньше нуля.", who, micro.title) }
            // Больше даже в печени и рыбьем жире не бывает: перепутали миллиграммы с микрограммами.
            require(v <= micro.most) { t("{0}: {1} — {2} на 100 г, так не бывает. Проверьте единицы.", who, micro.title, micro.amountOf(v)) }
            if (micro !in out) out[micro] = v
        }
        o.keys().asSequence().toList().forEach { key ->
            val value = o.opt(key)
            if (value is JSONObject) value.keys().asSequence().toList().forEach { take(it, value.opt(it), group = key) } else take(key, value, group = null)
        }
        return out
    }

    private fun keyOf(o: JSONObject, wanted: String): String? =
        o.keys().asSequence().firstOrNull { it.trim().lowercase() == wanted }

    private fun raw(o: JSONObject, keys: List<String>): Any? =
        keys.firstNotNullOfOrNull { k -> keyOf(o, k)?.let { o.opt(it) }?.takeIf { it != JSONObject.NULL } }

    private fun text(o: JSONObject, keys: List<String>): String? = raw(o, keys)?.toString()

    /** Тысячи бывают отделены пробелом: «1 200». */
    private val numberRegex = Regex("""-?\d{1,3}(?:[ \u00A0\u202F]\d{3})+(?!\d)(?:[.,]\d+)?|-?\d+(?:[.,]\d+)?""")
    private val spaces = Regex("[ \\u00A0\\u202F]")
    private val MINERAL_GROUPS = listOf("mineral", "минерал", "элемент")

    private fun numberIn(text: String): Double? = numberRegex.find(text)?.value?.replace(spaces, "")?.replace(',', '.')?.toDoubleOrNull()

    private fun number(o: JSONObject, keys: List<String>): Double? = when (val v = raw(o, keys)) {
        is Number -> v.toDouble()
        is String -> numberIn(v)
        else -> null
    }

    private fun flag(o: JSONObject, keys: List<String>): Boolean = when (val v = raw(o, keys)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.trim().lowercase() in setOf("true", "да", "yes", "1")
        else -> false
    }
}
