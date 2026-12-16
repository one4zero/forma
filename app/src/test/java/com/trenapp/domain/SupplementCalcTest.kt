package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SupplementCalcTest {

    @Test
    fun `протеин на воде — вся вода идёт в норму`() {
        val d = SupplementCalc.dose(Supplement.PROTEIN, 30, Liquid.WATER, 300)
        assertEquals("Протеин 30 г на воде 300 мл", d.name)
        assertEquals(112.5, d.kcal, 0.01)
        assertEquals(22.5, d.protein, 0.01)
        assertEquals(300.0, d.waterMl, 0.01)
        assertEquals(330.0, d.grams, 0.01)
    }

    @Test
    fun `протеин на молоке складывает порошок и молоко`() {
        val d = SupplementCalc.dose(Supplement.PROTEIN, 40, Liquid.MILK, 200)
        // 40 г порошка: 150 ккал, 30 г белка; 200 мл молока: 104 ккал, 5,6 г белка, 178 мл воды.
        assertEquals(254.0, d.kcal, 0.01)
        assertEquals(35.6, d.protein, 0.01)
        assertEquals(178.0, d.waterMl, 0.01)
        assertEquals("254 ккал, белок 36 г, +178 мл к воде", SupplementCalc.summary(d))
    }

    @Test
    fun `креатин без воды не добавляет ни калорий, ни воды`() {
        val d = SupplementCalc.dose(Supplement.CREATINE, 5, Liquid.WATER, 0)
        assertEquals("Креатин 5 г", d.name)
        assertEquals(0.0, d.waterMl, 0.0)
        assertEquals("0 ккал", SupplementCalc.summary(d))
    }

    @Test
    fun `изотоник считается по объёму`() {
        val d = SupplementCalc.dose(Supplement.ISOTONIC, 0, null, 330)
        assertEquals("Изотоник 330 мл", d.name)
        assertEquals(79.2, d.kcal, 0.01)
        assertEquals(310.2, d.waterMl, 0.01)
    }

    @Test
    fun `порция по умолчанию совпадает со старыми готовыми продуктами`() {
        // Раньше «Протеин на воде» был 280 г по 40 ккал на 100 г.
        val d = SupplementCalc.dose(Supplement.PROTEIN, Supplement.PROTEIN.powderDefault, Liquid.WATER, Supplement.PROTEIN.liquidDefault)
        assertEquals(112.0, d.kcal, 1.0)
        val g = SupplementCalc.dose(Supplement.GAINER, Supplement.GAINER.powderDefault, Liquid.WATER, Supplement.GAINER.liquidDefault)
        assertEquals(380.0, g.kcal, 1.0)
    }
}
