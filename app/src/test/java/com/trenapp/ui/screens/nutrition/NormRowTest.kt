package com.trenapp.ui.screens.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class NormRowTest {
    @Test
    fun `до нормы показываем остаток`() {
        Nutrient.entries.forEach { assertEquals("ещё" to 69.0, leftWords(it, 69.0)) }
    }

    @Test
    fun `ровно норма значит набрано`() {
        Nutrient.entries.forEach { assertEquals("набрано" to null, leftWords(it, 0.0)) }
    }

    @Test
    fun `сверх нормы пишем только у жиров и углеводов`() {
        assertEquals("сверх" to 12.0, leftWords(Nutrient.FAT, -12.0))
        assertEquals("сверх" to 12.0, leftWords(Nutrient.CARBS, -12.0))
        listOf(Nutrient.PROTEIN, Nutrient.WATER, Nutrient.FIBER).forEach { assertEquals("набрано" to null, leftWords(it, -12.0)) }
    }
}
