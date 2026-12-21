package com.trenapp.ui

import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.MealType
import com.trenapp.ui.screens.nutrition.mealCollapsedByDefault
import com.trenapp.ui.screens.nutrition.mealSummary
import com.trenapp.ui.screens.progress.moreSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class CompactUiTest {

    @Test
    fun historyStepsEndExactlyOnRemainder() {
        assertEquals(listOf(10, 14), moreSteps(14))
        assertEquals(listOf(4), moreSteps(4))
        assertEquals(listOf(10, 20, 50, 75), moreSteps(75))
        assertEquals(listOf(10, 20, 50, 100), moreSteps(100))
        assertEquals(listOf(10, 20, 50, 100), moreSteps(340))
        assertEquals(emptyList<Int>(), moreSteps(0))
    }

    @Test
    fun pastMealsCollapseByDefault() {
        val today = 20805L
        val morning = LocalTime.of(9, 0)
        // Завтрак в разгаре — открыт; после обеда в дневнике — свёрнут.
        assertFalse(mealCollapsedByDefault(MealType.BREAKFAST, today, today, morning, setOf(MealType.BREAKFAST)))
        assertTrue(mealCollapsedByDefault(MealType.BREAKFAST, today, today, LocalTime.of(10, 0), setOf(MealType.BREAKFAST, MealType.LUNCH)))
        // Время приёма вышло.
        assertTrue(mealCollapsedByDefault(MealType.BREAKFAST, today, today, LocalTime.of(11, 30), setOf(MealType.BREAKFAST)))
        assertFalse(mealCollapsedByDefault(MealType.DINNER, today, today, LocalTime.of(19, 0), setOf(MealType.DINNER)))
        // Перекус до конца дня открыт.
        assertFalse(mealCollapsedByDefault(MealType.SNACK, today, today, LocalTime.of(18, 0), setOf(MealType.SNACK, MealType.DINNER)))
        // Прошлые дни свёрнуты целиком.
        assertTrue(mealCollapsedByDefault(MealType.SNACK, today - 1, today, morning, setOf(MealType.SNACK)))
    }

    @Test
    fun collapsedMealSummary() {
        fun e(p: Double, f: Double, c: Double) = MealEntryEntity(
            epochDay = 1, mealType = "BREAKFAST", foodId = null, name = "x", grams = 100.0,
            kcal = 100.0, protein = p, fat = f, carbs = c, createdAt = 0,
        )
        assertEquals("3 продукта: белок 31, жиры 24, углеводы 70 г", mealSummary(listOf(e(10.4, 8.0, 30.0), e(20.2, 16.0, 10.0), e(0.4, 0.0, 30.0))))
        assertEquals("1 продукт: белок 10, жиры 8, углеводы 30 г", mealSummary(listOf(e(10.0, 8.0, 30.0))))
    }
}
