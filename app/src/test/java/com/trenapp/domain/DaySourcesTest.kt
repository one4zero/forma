package com.trenapp.domain

import com.trenapp.data.db.MealEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DaySourcesTest {
    private fun entry(name: String, meal: String, grams: Double, fat: Double, water: Double = 0.0, supplement: String = "") = MealEntryEntity(
        epochDay = 1, mealType = meal, ruName = name, grams = grams, kcal = 100.0, protein = 1.0, fat = fat, carbs = 0.0,
        createdAt = 0, waterMl = water, supplement = supplement,
    )

    private val title: (MealEntryEntity) -> String = { if (it.mealType == "LUNCH") "обед" else "завтрак" }

    @Test
    fun `больший вклад сверху а нулевой не показываем`() {
        val r = DaySources.of(listOf(entry("Огурец", "LUNCH", 100.0, 0.0), entry("Курица", "LUNCH", 200.0, 7.0), entry("Миндаль", "BREAKFAST", 30.0, 16.0)), title) { it.fat }
        assertEquals(listOf("Миндаль", "Курица"), r.map { it.name })
        assertEquals("Завтрак, 30 г", r.first().note)
    }

    @Test
    fun `один продукт из двух приёмов складывается`() {
        val r = DaySources.of(listOf(entry("Курица", "BREAKFAST", 150.0, 5.0), entry("курица ", "LUNCH", 200.0, 7.0)), title) { it.fat }
        assertEquals(listOf(DaySource("Курица", "Завтрак, обед, 350 г", 12.0)), r)
    }

    @Test
    fun `вода кнопкой и из напитков вместе`() {
        val list = listOf(entry("Кофе", "BREAKFAST", 250.0, 0.0, 248.0), entry("Креатин 5 г на воде 330 мл", "LUNCH", 335.0, 0.0, 330.0, "CREATINE"), entry("Курица", "LUNCH", 200.0, 7.0))
        val r = DaySources.water(list, 300, title)
        assertEquals(listOf(330.0, 300.0, 248.0), r.map { it.value })
        assertEquals("Добавлена кнопкой", r[1].note)
        assertEquals("Завтрак", r[2].note)
        assertEquals(emptyList<DaySource>(), DaySources.water(emptyList(), 0, title))
    }

    @Test
    fun `у добавки вес не повторяется`() {
        val r = DaySources.of(listOf(entry("Протеин 30 г на воде 250 мл", "LUNCH", 280.0, 1.5, 250.0, "PROTEIN")), title) { it.fat }
        assertEquals("Обед", r.single().note)
    }
}
