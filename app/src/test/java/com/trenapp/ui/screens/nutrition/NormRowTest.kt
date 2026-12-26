package com.trenapp.ui.screens.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class NormRowTest {
    @Test
    fun `до нормы показываем остаток`() {
        Nutrient.entries.forEach { assertEquals("ещё 69 г", leftText(it, 69.0, "г")) }
    }

    @Test
    fun `ровно норма значит набрано`() {
        Nutrient.entries.forEach { assertEquals("набрано", leftText(it, 0.0, "г")) }
    }

    @Test
    fun `сверх нормы пишем только у жиров и углеводов`() {
        assertEquals("сверх 12 г", leftText(Nutrient.FAT, -12.0, "г"))
        assertEquals("сверх 12 г", leftText(Nutrient.CARBS, -12.0, "г"))
        listOf(Nutrient.PROTEIN, Nutrient.WATER, Nutrient.FIBER).forEach { assertEquals("набрано", leftText(it, -12.0, "г")) }
    }
}
