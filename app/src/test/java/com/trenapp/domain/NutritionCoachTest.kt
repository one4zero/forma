package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NutritionCoachTest {

    private val t = NutritionTargets(bmr = 1800, maintenance = 2700, kcal = 2400, protein = 160, fat = 70, carbs = 280, waterMl = 2500)

    @Test
    fun `после завтрака по плану на обед приходится доля остатка`() {
        val h = NutritionCoach.nextMeal(t, mapOf(MealType.BREAKFAST to MealIntake(600.0, 40.0)), LocalTime.of(10, 0))!!
        // Осталось 1800 ккал на обед и ужин в пропорции 40 : 35.
        assertEquals("На обед — около 960 ккал", h.title)
        assertTrue(h.text.contains("64 г белка"))
        assertTrue(h.text.contains("ужин"))
    }

    @Test
    fun `большой завтрак уменьшает обед и объясняется`() {
        val h = NutritionCoach.nextMeal(t, mapOf(MealType.BREAKFAST to MealIntake(1000.0, 30.0)), LocalTime.of(10, 30))!!
        assertEquals("На обед — около 750 ккал", h.title)
        assertTrue(h.text.startsWith("Завтрак вышел на 1000 ккал, это на 400 больше плана"))
    }

    @Test
    fun `пропущенный завтрак переходит на обед и ужин`() {
        val h = NutritionCoach.nextMeal(t, emptyMap(), LocalTime.of(12, 0))!!
        assertEquals("На обед — около 1280 ккал", h.title)
    }

    @Test
    fun `норма съедена — без урезания на завтра`() {
        val meals = mapOf(
            MealType.BREAKFAST to MealIntake(700.0, 40.0),
            MealType.LUNCH to MealIntake(1000.0, 60.0),
            MealType.DINNER to MealIntake(900.0, 50.0),
        )
        val h = NutritionCoach.nextMeal(t, meals, LocalTime.of(20, 0))!!
        assertEquals("Норма на сегодня уже съедена, плюс 200 ккал", h.title)
        assertTrue(h.text.contains("урезать её не нужно"))
    }

    @Test
    fun `после ужина и позже 22 часов подсказки нет`() {
        val meals = mapOf(MealType.LUNCH to MealIntake(900.0, 50.0), MealType.DINNER to MealIntake(800.0, 50.0))
        assertNull(NutritionCoach.nextMeal(t, meals, LocalTime.of(22, 30)))
        assertNotNull(NutritionCoach.nextMeal(t, meals, LocalTime.of(20, 0)))
    }

    @Test
    fun `вчерашний перебор — не голодать`() {
        val h = NutritionCoach.yesterdayHint(t, Goal.RECOMP, MealIntake(2800.0, 150.0))!!
        assertEquals("Вчера плюс 400 ккал", h.title)
        assertTrue(h.text.startsWith("Голодать сегодня не нужно"))
    }

    @Test
    fun `вчерашний недобор на наборе — доесть норму`() {
        val h = NutritionCoach.yesterdayHint(t, Goal.MUSCLE_GAIN, MealIntake(1700.0, 150.0))!!
        assertEquals("Вчера минус 700 ккал", h.title)
        assertTrue(h.text.contains("доешьте норму"))
    }

    @Test
    fun `вчера в норме, но мало белка`() {
        val h = NutritionCoach.yesterdayHint(t, Goal.FAT_LOSS, MealIntake(2350.0, 100.0))!!
        assertEquals("Вчера белка 100 из 160 г", h.title)
    }

    @Test
    fun `вчера всё ровно — подсказки нет`() {
        assertNull(NutritionCoach.yesterdayHint(t, Goal.FAT_LOSS, MealIntake(2450.0, 165.0)))
    }

    @Test
    fun `вода — только днём и только при заметном отставании`() {
        assertNull(NutritionCoach.waterHint(2500, 0, LocalTime.of(10, 0)))
        assertNull(NutritionCoach.waterHint(2500, 1000, LocalTime.of(15, 0)))
        val h = NutritionCoach.waterHint(2500, 300, LocalTime.of(15, 0))!!
        assertEquals("Воды пока 300 из 2500 мл", h.title)
        assertTrue(h.text.contains("2200 мл"))
    }
}
