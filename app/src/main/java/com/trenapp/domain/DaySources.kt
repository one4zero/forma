package com.trenapp.domain

import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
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
        /** Меньше этого на экране был бы «0»: у витаминов числа мельче, чем у белка. */
        min: Double = MIN,
        value: (MealEntryEntity) -> Double,
    ): List<DaySource> = entries
        .filter { value(it) >= min }
        .groupBy { it.name.trim().lowercase() }
        .values
        .map { same ->
            val meals = same.map(mealTitle).distinct().joinToString(", ")
            // У добавки доза уже в названии: «Креатин 5 г на воде 330 мл».
            val grams = if (withGrams && same.all { it.supplement.isEmpty() }) t(", {0} г", Math.round(same.sumOf { it.grams })) else ""
            DaySource(same.first().name.trim(), (meals + grams).cap(), same.sumOf(value))
        }
        .sortedByDescending { it.value }

    /**
     * То же за несколько дней: сколько продукт даёт в среднем за день и сколько дней его ели.
     * @param days по скольким дням среднее, в том числе по тем, где продукта не было
     */
    fun average(entries: List<MealEntryEntity>, days: Int, min: Double, value: (MealEntryEntity) -> Double): List<DaySource> = entries
        .groupBy { if (it.supplement.isEmpty()) it.name.trim().lowercase() else it.supplement }
        .values
        .map { same ->
            val n = same.map { it.epochDay }.distinct().size
            // Доза у добавки в названии, а она могла меняться: пишем просто «Витамин D».
            val name = Supplement.byName(same.first().supplement)?.title ?: same.first().name.trim()
            DaySource(name, t("{0} {1} из {2}", n, plural(n, "день", "дня", "дней"), days), same.sumOf(value) / days.coerceAtLeast(1))
        }
        .filter { it.value >= min }
        .sortedByDescending { it.value }

    /** Вода дня: отмеченная кнопкой одной строкой и напитки из дневника. */
    fun water(entries: List<MealEntryEntity>, plainMl: Int, mealTitle: (MealEntryEntity) -> String): List<DaySource> {
        val drinks = of(entries, mealTitle, withGrams = false) { it.waterMl }
        val plain = if (plainMl > 0) listOf(DaySource(t("Вода"), t("Добавлена кнопкой"), plainMl.toDouble())) else emptyList()
        return (plain + drinks).sortedByDescending { it.value }
    }

    private const val MIN = 0.05
}
