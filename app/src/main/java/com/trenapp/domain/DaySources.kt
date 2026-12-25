package com.trenapp.domain

import com.trenapp.data.db.MealEntryEntity

/** Откуда пришла часть нормы: продукт, где он записан и сколько дал. */
data class DaySource(val name: String, val note: String, val value: Double)

object DaySources {
    /**
     * Продукты дня по вкладу, больший сверху. Один и тот же продукт из разных приёмов складывается в одну строку.
     *
     * @param value сколько запись даёт того, что считаем
     * @param mealTitle название приёма для записи
     * @param withGrams писать вес съеденного; для воды он повторил бы само число
     */
    fun of(
        entries: List<MealEntryEntity>,
        mealTitle: (MealEntryEntity) -> String,
        withGrams: Boolean = true,
        value: (MealEntryEntity) -> Double,
    ): List<DaySource> = entries
        .filter { value(it) >= MIN }
        .groupBy { it.name.trim().lowercase() }
        .values
        .map { same ->
            val meals = same.map(mealTitle).distinct().joinToString(", ")
            // У добавки доза уже в названии: «Креатин 5 г на воде 330 мл».
            val grams = if (withGrams && same.all { it.supplement.isEmpty() }) ", ${Math.round(same.sumOf { it.grams })} г" else ""
            DaySource(same.first().name.trim(), (meals + grams).replaceFirstChar { it.uppercase() }, same.sumOf(value))
        }
        .sortedByDescending { it.value }

    /** Вода дня: отмеченная кнопкой одной строкой и напитки из дневника. */
    fun water(entries: List<MealEntryEntity>, plainMl: Int, mealTitle: (MealEntryEntity) -> String): List<DaySource> {
        val drinks = of(entries, mealTitle, withGrams = false) { it.waterMl }
        val plain = if (plainMl > 0) listOf(DaySource("Вода", "Добавлена кнопкой", plainMl.toDouble())) else emptyList()
        return (plain + drinks).sortedByDescending { it.value }
    }

    /** Меньше этого на экране было бы «0». */
    private const val MIN = 0.05
}
