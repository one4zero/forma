package com.trenapp.ui

import com.trenapp.data.db.MealEntryEntity
import com.trenapp.ui.screens.nutrition.mealSummary
import com.trenapp.ui.screens.progress.moreSteps
import org.junit.Assert.assertEquals
import org.junit.Test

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
    fun collapsedMealSummary() {
        fun e(p: Double, f: Double, c: Double) = MealEntryEntity(
            epochDay = 1, mealType = "BREAKFAST", foodId = null, ruName = "x", grams = 100.0,
            kcal = 100.0, protein = p, fat = f, carbs = c, createdAt = 0,
        )
        assertEquals("3 продукта: белок 31, жиры 24, углеводы 70 г", mealSummary(listOf(e(10.4, 8.0, 30.0), e(20.2, 16.0, 10.0), e(0.4, 0.0, 30.0))))
        assertEquals("1 продукт: белок 10, жиры 8, углеводы 30 г", mealSummary(listOf(e(10.0, 8.0, 30.0))))
    }
}
