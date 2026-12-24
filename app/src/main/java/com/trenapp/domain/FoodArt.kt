package com.trenapp.domain

/** Какой рисунок поставить рядом с приёмом пищи. Рисунок обозначает вид еды, а не точное блюдо. */
enum class FoodKind { BOWL, GRAIN, SOUP, PLATE, FISH, EGG, FRUIT, VEG, SALAD, BREAD, DAIRY, PASTA, SWEET, DRINK, NUTS, JAR }

object FoodArt {
    private val words: List<Pair<FoodKind, List<String>>> = listOf(
        FoodKind.SOUP to listOf("суп", "борщ", "щи", "солянк", "уха", "бульон", "рассольник", "лагман", "окрошк", "харчо", "шурп"),
        FoodKind.NUTS to listOf("орех", "миндал", "арахис", "кешью", "семеч", "семен", "фисташ", "фундук"),
        FoodKind.SWEET to listOf(
            "печенье", "печенья", "шокол", "морожен", "конфет", "торт", "сахар", "мёд", "мед", "батончик", "чипс", "кекс", "вафл",
            "халв", "десерт", "зефир", "варень", "пряник", "сникерс",
        ),
        FoodKind.FISH to listOf(
            "лосос", "сёмг", "семг", "тунец", "тунц", "минта", "треск", "хек", "скумбри", "рыб", "кревет", "форел", "сельд", "икра",
            "морепрод", "кальмар", "судак", "камбал", "горбуш", "сёмужн", "шпрот", "сардин",
        ),
        FoodKind.EGG to listOf("яйц", "яиц", "яичн", "омлет", "глазунь"),
        FoodKind.PLATE to listOf(
            "кури", "курин", "индей", "индюш", "говяд", "говяж", "свин", "фарш", "печень", "печени", "котлет", "стейк", "мяс", "баран",
            "плов", "колбас", "сосиск", "ветчин", "гуляш", "кролик", "утк", "утин", "бекон", "шашлык", "манты", "пельмен", "хинкал",
            "бедро", "филе", "голуб", "тефтел", "наггет", "телят", "конин",
        ),
        FoodKind.PASTA to listOf("макарон", "спагетт", "паста", "пасты", "лапш", "вермишел", "лазань"),
        FoodKind.SALAD to listOf("салат", "винегрет", "капуст", "шпинат", "зелень", "рукол"),
        FoodKind.VEG to listOf(
            "овощ", "помидор", "томат", "огур", "броккол", "морков", "перец", "кабач", "свёкл", "свекл", "лук", "гриб", "шампин",
            "авокад", "тыкв", "баклаж", "редис", "горошек", "кукуруз",
        ),
        FoodKind.FRUIT to listOf(
            "банан", "яблок", "апельс", "груш", "мандар", "киви", "виноград", "черник", "ягод", "клубник", "малин", "финик", "изюм",
            "кураг", "черносл", "арбуз", "дын", "манго", "персик", "слив", "фрукт", "грейпфр", "ананас", "вишн", "хурм", "гранат", "инжир",
        ),
        FoodKind.DAIRY to listOf("творог", "творож", "кефир", "йогурт", "сметан", "моцарел", "молок", "ряженк", "скир", "сырник", "сливк", "айран", "тан"),
        FoodKind.BREAD to listOf(
            "хлеб", "батон", "лаваш", "булк", "булочк", "тост", "бутерброд", "сэндвич", "пицц", "бургер", "шаурм", "лепёш", "лепеш",
            "блин", "оладь", "пирог", "пирож", "круассан", "хачапур", "чебурек", "сухар",
        ),
        FoodKind.DRINK to listOf("кофе", "чай", "капучино", "латте", "сок", "кола", "пиво", "компот", "вода", "какао", "морс", "напит", "лимонад", "квас", "изотоник"),
        FoodKind.GRAIN to listOf("гречк", "гречн", "рис", "булгур", "чечев", "перлов", "пшён", "пшен", "киноа", "кускус", "горох", "нут", "фасол"),
        FoodKind.BOWL to listOf("каша", "каши", "овсян", "картоф", "картош", "пюре", "хлопь", "мюсли", "гранол", "манк"),
        FoodKind.JAR to listOf("протеин", "гейнер", "креатин", "bcaa", "амино", "предтрен", "витамин", "омега"),
    )

    /** Масло и соусы много весят в калориях, но блюдо по ним не узнать. */
    private val sides = listOf("масло", "майонез", "кетчуп", "соус", "соль", "уксус", "чиа")

    /** Вид продукта по названию: решает первое знакомое слово. null — слово незнакомо или это приправа. */
    fun kind(name: String): FoodKind? {
        val tokens = name.lowercase().split(Regex("[^а-яёa-z]+")).filter { it.isNotEmpty() }
        if (tokens.any { it.startsWith("батончик") }) return FoodKind.SWEET
        for (t in tokens) {
            if (sides.any { t.startsWith(it) }) return null
            // «Сырой», «сырая» говорят о мясе и крупе, а «сыр» — о сыре.
            if (t == "сыр" || t == "сыра" || t == "сыром") return FoodKind.DAIRY
            words.firstOrNull { (_, stems) -> stems.any { matches(t, it) } }?.let { return it.first }
        }
        return null
    }

    /** Короткие корни («рис», «сок», «чай», «тан») сравниваем целым словом: «рис» не должен найтись в «рислинге». */
    private fun matches(token: String, stem: String): Boolean =
        if (stem.length <= 3) token == stem || (token.startsWith(stem) && token.length <= stem.length + 2) else token.startsWith(stem)

    /** Рисунок приёма пищи: мясо или рыба, если их заметная доля, иначе то, в чём больше всего калорий. */
    fun ofMeal(items: List<Pair<String, Double>>): FoodKind {
        val byKind = HashMap<FoodKind, Double>()
        items.forEach { (name, kcal) -> kind(name)?.let { byKind[it] = (byKind[it] ?: 0.0) + kcal.coerceAtLeast(1.0) } }
        if (byKind.isEmpty()) return FoodKind.PLATE
        val total = byKind.values.sum()
        val main = byKind.filterKeys { it == FoodKind.PLATE || it == FoodKind.FISH }.maxByOrNull { it.value }
        if (main != null && main.value >= total * 0.2) return main.key
        return byKind.maxBy { it.value }.key
    }

    /** «Овсянка на воде, банан, миндаль»: названия без уточнений после запятой, каждое один раз. */
    fun caption(names: List<String>): String =
        names.map { it.substringBefore(',').substringBefore(':').trim() }.filter { it.isNotEmpty() }.distinct()
            .mapIndexed { i, n -> if (i == 0) n.replaceFirstChar { it.uppercase() } else if (n.drop(1).any { it.isUpperCase() }) n else n.replaceFirstChar { it.lowercase() } }
            .joinToString(", ")
}
