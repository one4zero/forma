package com.trenapp.domain

import com.trenapp.data.db.FoodEntity
import com.trenapp.data.model.MealType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalTime

class FoodAdvisorTest {
    private val foods: List<FoodEntity> by lazy {
        val file = listOf("src/main/assets/data/foods.json", "app/src/main/assets/data/foods.json").map(::File).first { it.exists() }
        val arr = JSONObject(file.readText()).getJSONArray("foods")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FoodEntity(
                id = i + 1L,
                seedKey = o.getString("key"),
                ruName = o.getString("name"),
                ruCategory = o.optString("cat"),
                kcal = o.getDouble("kcal"),
                protein = o.getDouble("p"),
                fat = o.getDouble("f"),
                carbs = o.getDouble("c"),
                ruServingName = o.optString("sn"),
                servingGrams = o.optDouble("sg", 0.0),
                waterPer100 = o.optDouble("w", 0.0),
            )
        }
    }

    private val targets = NutritionTargets(bmr = 1800, maintenance = 2600, kcal = 2300, protein = 170, fat = 65, carbs = 255, waterMl = 2700)

    private val bl = mapOf(MealType.BREAKFAST to FoodAdvisor.Eaten(600.0), MealType.LUNCH to FoodAdvisor.Eaten(900.0))

    private fun idOf(key: String) = foods.first { it.seedKey == key }.id

    @Test
    fun `nothing eaten in the morning gives a breakfast close to a quarter of the day`() {
        val left = FoodAdvisor.remaining(targets, 0.0, 0.0, 0.0, 0.0)
        val a = FoodAdvisor.advise(targets, left, foods, emptyMap(), emptyMap(), emptySet(), LocalTime.of(8, 0))
        assertEquals(MealType.BREAKFAST, a.meal)
        assertEquals(575, a.mealKcal)
        assertTrue(a.ideas.isNotEmpty())
        a.ideas.forEach { idea ->
            assertTrue("${idea.kcal}", idea.kcal in 300.0..650.0)
            assertTrue(idea.protein >= 25)
        }
    }

    @Test
    fun `dinner after lunch and breakfast takes the whole rest`() {
        val left = FoodAdvisor.remaining(targets, 1500.0, 110.0, 40.0, 170.0)
        val a = FoodAdvisor.advise(
            targets, left, foods, emptyMap(), bl, emptySet(), LocalTime.of(18, 30),
        )
        assertEquals(MealType.DINNER, a.meal)
        assertEquals(800, a.mealKcal)
        val best = a.ideas.first()
        assertTrue("${best.kcal}", best.kcal in 550.0..880.0)
        assertTrue("${best.protein}", best.protein >= 35)
    }

    @Test
    fun `no fat left means no nuts or oil and lean protein`() {
        val left = FoodAdvisor.remaining(targets, 1700.0, 100.0, 63.0, 150.0)
        val a = FoodAdvisor.advise(targets, left, foods, emptyMap(), bl, emptySet(), LocalTime.of(19, 0))
        a.ideas.forEach { idea ->
            assertTrue(idea.items.none { it.role == FoodRole.FAT })
            assertTrue("${idea.fat}", idea.fat < 15)
        }
        assertTrue(FoodRole.FAT !in a.singles)
        assertTrue(a.notes.any { it.contains("Жиров") })
    }

    @Test
    fun `calories used up but protein short suggests only lean protein and vegetables`() {
        val left = FoodAdvisor.remaining(targets, 2300.0, 120.0, 60.0, 250.0)
        val a = FoodAdvisor.advise(targets, left, foods, emptyMap(), bl + (MealType.DINNER to FoodAdvisor.Eaten(800.0)), emptySet(), LocalTime.of(21, 0))
        assertTrue(a.ideas.isEmpty())
        assertTrue(a.notes.first().contains("белка не хватает"))
        assertTrue(a.singles.keys.all { it == FoodRole.PROTEIN || it == FoodRole.VEG })
        a.singles[FoodRole.PROTEIN].orEmpty().forEach { assertTrue(it.fat <= 5) }
    }

    @Test
    fun `familiar food comes first and its usual form is used`() {
        val left = FoodAdvisor.remaining(targets, 1000.0, 60.0, 30.0, 100.0)
        val uses = mapOf(idOf("turkey_breast_raw") to 8, idOf("rice_boiled") to 6)
        val a = FoodAdvisor.advise(targets, left, foods, uses, mapOf(MealType.BREAKFAST to FoodAdvisor.Eaten(600.0)), emptySet(), LocalTime.of(13, 0))
        val best = a.ideas.first()
        assertEquals("turkey_breast_raw", best.items.first().food.seedKey)
        assertTrue(best.items.any { it.food.seedKey == "rice_boiled" })
        assertTrue(a.ideas.flatMap { it.items }.none { it.food.seedKey == "rice_dry" })
    }

    @Test
    fun `protein shake is suggested only to those who log it`() {
        val left = FoodAdvisor.remaining(targets, 0.0, 0.0, 0.0, 0.0)
        val none = FoodAdvisor.advise(targets, left, foods, emptyMap(), emptyMap(), emptySet(), LocalTime.of(8, 0))
        assertTrue(none.singles.values.flatten().none { it.food.seedKey?.startsWith("whey") == true })
        val some = FoodAdvisor.advise(targets, left, foods, mapOf(idOf("whey_water") to 3), emptyMap(), emptySet(), LocalTime.of(8, 0))
        assertTrue(some.singles.getValue(FoodRole.PROTEIN).any { it.food.seedKey == "whey_water" })
    }

    @Test
    fun `eggs are counted in whole pieces`() {
        val left = FoodAdvisor.remaining(targets, 0.0, 0.0, 0.0, 0.0)
        val a = FoodAdvisor.advise(targets, left, foods, mapOf(idOf("egg") to 10), emptyMap(), emptySet(), LocalTime.of(8, 0))
        val egg = a.ideas.flatMap { it.items }.first { it.food.seedKey == "egg" }
        assertEquals(0.0, egg.grams % 55.0, 0.001)
        assertTrue(egg.pieces.endsWith("шт"))
    }

    @Test
    fun `custom foods get a role by their macros`() {
        val bar = FoodEntity(id = 999, ruName = "Мой творожок", kcal = 100.0, protein = 15.0, fat = 2.0, carbs = 5.0, isCustom = true)
        assertEquals(FoodRole.PROTEIN, FoodAdvisor.roleByMacros(bar))
        val cereal = FoodEntity(id = 998, ruName = "Хлопья", kcal = 370.0, protein = 8.0, fat = 3.0, carbs = 78.0, isCustom = true)
        assertEquals(FoodRole.CARB, FoodAdvisor.roleByMacros(cereal))
    }

    @Test
    fun `a cucumber at lunch does not close lunch`() {
        val left = FoodAdvisor.remaining(targets, 620.0, 40.0, 20.0, 70.0)
        val eaten = mapOf(MealType.BREAKFAST to FoodAdvisor.Eaten(600.0, 40.0, 20.0, 68.0), MealType.LUNCH to FoodAdvisor.Eaten(20.0, 0.0, 0.0, 2.0))
        val a = FoodAdvisor.advise(targets, left, foods, emptyMap(), eaten, emptySet(), LocalTime.of(13, 0))
        assertEquals(MealType.LUNCH, a.meal)
        // Обед и ужин делят остаток вместе с огурцом: (1680 + 20) × 0,4 / 0,75 − 20.
        assertEquals(887, a.mealKcal)
    }

    @Test
    fun `picking dinner in the morning keeps room for lunch`() {
        val left = FoodAdvisor.remaining(targets, 0.0, 0.0, 0.0, 0.0)
        val a = FoodAdvisor.advise(targets, left, foods, emptyMap(), emptyMap(), emptySet(), LocalTime.of(8, 0), meal = MealType.DINNER)
        assertEquals(805, a.mealKcal)
    }
}
