package com.trenapp.domain

import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.data.repo.searchKey

/**
 * Поиск по словам: «рис варёный» находит «Рис белый, варёный», а «курица» — «Куриное филе».
 * Слова запроса могут стоять в любом порядке и в любой форме: сравниваются их начала без окончания.
 */
object WordSearch {
    /** Слова, у которых в названиях другой корень или беглая буква. */
    private val roots = listOf(
        // Без этих строк короткая основа цепляла чужое: «сало» — салат, «варенье» — всё варёное, «сырок» — всё сырое.
        "варень" to "варенье", "сырок" to "сырок", "сырк" to "сырок", "сало" to "сало", "суши" to "суши", "морс" to "морс",
        "пшено" to "пшенн", "пшена" to "пшенн", "пшенк" to "пшенн", "сухар" to "сухар", "сливк" to "сливк", "слива" to "слива",
        "сливы" to "слива", "гречк" to "гречк", "греча" to "гречк", "стоя" to "стоя",
        "перц" to "перец", "тунц" to "тунец", "творож" to "творо", "грудк" to "филе",
        "куриц" to "кури", "курин" to "кури", "картош" to "картоф", "свинин" to "свин", "яиц" to "яйц",
        "томат" to "помидор", "индюш" to "индей", "говяж" to "говя", "говяд" to "говя", "макарон" to "макарон",
    )

    private val adjective = Regex("(ый|ий|ой|ая|яя|ое|ее|ые|ие|ого|его|ую|юю)$")

    private fun words(s: String): List<String> = searchKey(s).split(Regex("[^\\p{L}\\p{Nd}]+")).filter { it.isNotEmpty() }

    /** Начало слова без окончания; короче трёх букв не режем, иначе находилось бы всё подряд. */
    internal fun stem(word: String): String {
        if (word.any { it.isDigit() }) return word
        roots.firstOrNull { word.startsWith(it.first) }?.let { return it.second }
        // По-английски меняется только число: «eggs» — «egg».
        if (word[0] in 'a'..'z' && I18n.lang != Lang.TR) return if (word.length > 3) word.removeSuffix("s") else word
        val short = adjective.replace(word, "").takeIf { it != word } ?: word.dropLast(if (word.length >= 6) 2 else if (word.length >= 4) 1 else 0)
        return if (short.length >= 3) short else word
    }

    /** Все слова запроса есть в названии. */
    fun matches(query: String, name: String): Boolean {
        // «рис с курицей»: предлог ничего не уточняет.
        val need = words(query).filter { it.length > 1 || it[0].isDigit() }.ifEmpty { return false }
        val have = words(name)
        return need.all { q ->
            val s = stem(q)
            // Свой продукт могли назвать тем же словом, что и в запросе: «Куриная грудка».
            val own = roots.firstOrNull { q.startsWith(it.first) }?.first
            have.any { w -> if (q[0].isDigit()) w == q else w.startsWith(q) || w.startsWith(s) || (own != null && w.startsWith(own)) }
        }
    }

    /** Насколько точно название подходит: 0 — начинается с запроса, 1 — содержит его, 2 — совпали слова; null — не подходит. */
    fun rank(query: String, name: String): Int? {
        val q = searchKey(query.trim())
        if (q.isEmpty()) return null
        val n = searchKey(name)
        return when {
            n.startsWith(q) -> 0
            n.contains(q) -> 1
            matches(q, n) -> 2
            else -> null
        }
    }

    /** Подходящие по названию, от точных к похожим. Если таких нет — все из подходящей категории: «рыба», «фрукты». */
    fun <T> find(items: List<T>, query: String, name: (T) -> String, category: (T) -> String): List<T> {
        val found = items.mapNotNull { i -> rank(query, name(i))?.let { it to i } }.sortedBy { it.first }.map { it.second }
        return found.ifEmpty { items.filter { matches(query, category(it)) } }
    }
}
