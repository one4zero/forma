package com.trenapp.domain

import com.trenapp.data.repo.searchKey
import com.trenapp.i18n.cap
import com.trenapp.i18n.uncap

/** Какой рисунок поставить рядом с приёмом пищи. Рисунок обозначает вид еды, а не точное блюдо. */
enum class FoodKind { BOWL, GRAIN, SOUP, PLATE, FISH, EGG, FRUIT, VEG, SALAD, BREAD, DAIRY, PASTA, SWEET, DRINK, NUTS, JAR }

object FoodArt {
    private val words: List<Pair<FoodKind, List<String>>> = listOf(
        FoodKind.SOUP to listOf(
            "суп", "борщ", "щи", "солянк", "уха", "бульон", "рассольник", "лагман", "окрошк", "харчо", "шурп", "soup", "broth",
            "stew", "corba",
        ),
        FoodKind.NUTS to listOf(
            "орех", "миндал", "арахис", "кешью", "семеч", "семен", "фисташ", "фундук", "nut", "nuts", "almond", "peanut",
            "cashew", "walnut", "pistach", "hazelnut", "seed", "findik", "badem", "ceviz", "fistig", "cekirde", "tohum",
        ),
        FoodKind.SWEET to listOf(
            "печенье", "печенья", "шокол", "морожен", "конфет", "торт", "сахар", "мёд", "мед", "батончик", "чипс", "кекс", "вафл",
            "халв", "десерт", "зефир", "варень", "пряник", "сникерс", "cookie", "biscuit", "chocol", "candy", "cake", "sugar",
            "honey", "chips", "crisps", "waffle", "jam", "dessert", "cikolat", "seker", "bal", "kek", "kurabiye", "dondurm",
            "helva", "baklav", "recel", "lokum",
        ),
        FoodKind.FISH to listOf(
            "лосос", "сёмг", "семг", "тунец", "тунц", "минта", "треск", "хек", "скумбри", "рыб", "кревет", "форел", "сельд",
            "икра", "морепрод", "кальмар", "судак", "камбал", "горбуш", "семужн", "шпрот", "сардин", "salmon", "tuna", "cod",
            "hake", "mackerel", "fish", "shrimp", "prawn", "trout", "herring", "sardin", "seafood", "balik", "baligi", "somon",
            "karides", "levrek", "cipura", "hamsi", "uskumru",
        ),
        FoodKind.EGG to listOf(
            "яйц", "яиц", "яичн", "омлет", "глазунь", "egg", "eggs", "omelet", "yumurta",
        ),
        FoodKind.PLATE to listOf(
            "кури", "курин", "индей", "индюш", "говяд", "говяж", "свин", "фарш", "печень", "печени", "котлет", "стейк", "мяс",
            "баран", "плов", "колбас", "сосиск", "ветчин", "гуляш", "кролик", "утк", "утин", "бекон", "шашлык", "манты",
            "пельмен", "хинкал", "бедро", "филе", "голуб", "тефтел", "наггет", "телят", "конин", "chicken", "turkey", "beef",
            "mince", "liver", "steak", "meat", "lamb", "veal", "sausage", "ham", "kebab", "kofte", "dumpling", "pilaf", "tavuk",
            "hindi", "dana", "kiyma", "ciger", "kuzu", "sucuk", "biftek", "doner", "manti", "sosis",
        ),
        FoodKind.PASTA to listOf(
            "макарон", "спагетт", "паста", "пасты", "лапш", "вермишел", "лазань", "pasta", "spaghet", "macaron", "noodle",
            "makarna", "eriste", "lasagn",
        ),
        FoodKind.SALAD to listOf(
            "салат", "винегрет", "капуст", "шпинат", "зелень", "рукол", "salad", "salata", "lettuce", "spinach", "cabbage",
            "ispanak", "marul", "lahana",
        ),
        FoodKind.VEG to listOf(
            "овощ", "помидор", "томат", "огур", "броккол", "морков", "перец", "кабач", "свёкл", "свекл", "лук", "гриб", "шампин",
            "авокад", "тыкв", "баклаж", "редис", "горошек", "кукуруз", "vegetab", "tomato", "cucumber", "broccoli", "carrot",
            "pepper", "zucchini", "courgette", "beet", "onion", "mushroom", "avocado", "pumpkin", "eggplant", "aubergine", "corn",
            "peas", "domates", "salatalik", "havuc", "biber", "kabak", "pancar", "sogan", "mantar", "patlican", "misir",
            "bezelye", "brokoli", "sebze",
        ),
        FoodKind.FRUIT to listOf(
            "банан", "яблок", "апельс", "груш", "мандар", "киви", "виноград", "черник", "ягод", "клубник", "малин", "финик",
            "изюм", "кураг", "черносл", "арбуз", "дын", "манго", "персик", "слив", "фрукт", "грейпфр", "ананас", "вишн", "хурм",
            "гранат", "инжир", "banana", "apple", "orange", "pear", "mandarin", "tangerin", "kiwi", "grape", "berry", "berries",
            "blueberr", "strawberr", "raspberr", "dates", "raisin", "apricot", "prune", "watermelon", "melon", "mango", "peach",
            "plum", "fruit", "pineapple", "cherry", "pomegranate", "fig", "muz", "elma", "portakal", "armut", "uzum", "cilek",
            "hurma", "kayisi", "erik", "karpuz", "kavun", "seftali", "meyve", "kiraz", "nar", "incir",
        ),
        FoodKind.DAIRY to listOf(
            "творог", "творож", "кефир", "йогурт", "сметан", "моцарел", "молок", "ряженк", "скир", "сырник", "сливк", "айран",
            "тан", "cottage", "curd", "kefir", "yogurt", "yoghurt", "cream", "milk", "cheese", "skyr", "ayran", "mozzarel", "sut",
            "sutu", "peynir", "lor", "kaymak", "quark",
        ),
        FoodKind.BREAD to listOf(
            "хлеб", "батон", "лаваш", "булк", "булочк", "тост", "бутерброд", "сэндвич", "пицц", "бургер", "шаурм", "лепёш",
            "лепеш", "блин", "оладь", "пирог", "пирож", "круассан", "хачапур", "чебурек", "сухар", "bread", "bun", "toast",
            "sandwich", "pizza", "burger", "shawarma", "wrap", "pancake", "pie", "croissant", "bagel", "tortilla", "ekmek",
            "simit", "pide", "lahmacun", "borek", "gozleme", "tost", "pogaca", "durum", "lavas",
        ),
        FoodKind.DRINK to listOf(
            "кофе", "чай", "капучино", "латте", "сок", "кола", "пиво", "компот", "вода", "какао", "морс", "напит", "лимонад",
            "квас", "изотоник", "coffee", "tea", "latte", "cappuc", "juice", "cola", "water", "cocoa", "lemonade", "soda",
            "drink", "kahve", "cay", "suyu", "su", "mesrub",
        ),
        FoodKind.GRAIN to listOf(
            "гречк", "гречн", "рис", "булгур", "чечев", "перлов", "пшён", "пшен", "киноа", "кускус", "горох", "нут", "фасол",
            "buckwheat", "rice", "bulgur", "lentil", "barley", "quinoa", "couscous", "chickpea", "bean", "pirinc", "pilav",
            "mercimek", "nohut", "fasulye", "karabugday", "arpa",
        ),
        FoodKind.BOWL to listOf(
            "каша", "каши", "овсян", "картоф", "картош", "пюре", "хлопь", "мюсли", "гранол", "манк", "porridge", "oat", "oats",
            "oatmeal", "potato", "mash", "cereal", "muesli", "granola", "yulaf", "patates", "lapa",
        ),
        FoodKind.JAR to listOf(
            "протеин", "гейнер", "креатин", "bcaa", "амино", "предтрен", "витамин", "омега", "protein", "whey", "gainer",
            "creatine", "kreatin", "preworkout", "vitamin", "omega",
        ),
    )

    /** Масло и соусы много весят в калориях, но блюдо по ним не узнать. */
    private val sides = listOf(
        "масло", "майонез", "кетчуп", "соус", "соль", "уксус", "чиа",
        "oil", "butter", "mayo", "ketchup", "sauce", "salt", "vinegar", "chia", "yag", "yagi", "zeytinyag", "tereyag", "sos", "tuz", "sirke",
    )

    /**
     * Вид продукта по названию: решает первое знакомое слово. null — слово незнакомо или это приправа.
     * У встроенного продукта берут русское название, у своего — на каком языке записали. «Pasta» отдана английскому:
     * по-турецки это торт, но встречается реже.
     */
    fun kind(name: String): FoodKind? {
        val tokens = searchKey(name).split(Regex("[^а-яa-z]+")).filter { it.isNotEmpty() }
        if (tokens.any { it.startsWith("батончик") || it == "bar" || it == "bari" }) return FoodKind.SWEET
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
        names.map { it.substringBefore(", ").substringBefore(':').trim() }.filter { it.isNotEmpty() }.distinct()
            .mapIndexed { i, n -> if (i == 0) n.cap() else n.uncap() }
            .joinToString(", ")
}
