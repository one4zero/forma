package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class IntakeLinkTest {
    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2026, 12, 15)
    private val epochDay = day.toEpochDay()
    private fun at(h: Int, m: Int = 0): Long = day.atTime(h, m).toInstant(zone).toEpochMilli()

    /** Тренировка 18:00–19:30. */
    private val workout = listOf(SessionSpan(at(18), at(19, 30)))

    @Test
    fun `приём за час до начала — до тренировки`() {
        assertEquals(IntakeTiming.BEFORE, IntakeLink.resolve("", at(17), epochDay, workout, zone))
    }

    @Test
    fun `приём во время и сразу после`() {
        assertEquals(IntakeTiming.DURING, IntakeLink.resolve("", at(18, 40), epochDay, workout, zone))
        assertEquals(IntakeTiming.AFTER, IntakeLink.resolve("", at(20), epochDay, workout, zone))
    }

    @Test
    fun `дальше трёх часов от тренировки — без тренировки`() {
        assertEquals(IntakeTiming.NONE, IntakeLink.resolve("", at(9), epochDay, workout, zone))
        assertEquals(IntakeTiming.NONE, IntakeLink.resolve("", at(23), epochDay, workout, zone))
    }

    @Test
    fun `идущая тренировка без конца — во время`() {
        val running = listOf(SessionSpan(at(18), null))
        assertEquals(IntakeTiming.DURING, IntakeLink.resolve("", at(21), epochDay, running, zone))
        assertEquals(IntakeTiming.BEFORE, IntakeLink.resolve("", at(16), epochDay, running, zone))
    }

    @Test
    fun `забытая незавершённая тренировка не тянет за собой приёмы на следующий день`() {
        val forgotten = listOf(SessionSpan(at(8), null))
        assertEquals(IntakeTiming.DURING, IntakeLink.byTime(at(12), forgotten))
        assertEquals(IntakeTiming.NONE, IntakeLink.byTime(at(8) + 24 * 3_600_000L, forgotten))
    }

    @Test
    fun `выбранное вручную важнее времени записи`() {
        assertEquals(IntakeTiming.AFTER, IntakeLink.resolve("AFTER", at(9), epochDay, workout, zone))
        assertEquals(IntakeTiming.NONE, IntakeLink.resolve("NONE", at(17), epochDay, workout, zone))
    }

    @Test
    fun `вчерашний приём, отмеченный сегодня, по времени не связываем`() {
        assertEquals(IntakeTiming.NONE, IntakeLink.resolve("", at(17), epochDay - 1, workout, zone))
    }

    @Test
    fun `между двумя тренировками выбирается ближняя`() {
        val two = listOf(SessionSpan(at(8), at(9)), SessionSpan(at(12), at(13)))
        assertEquals(IntakeTiming.AFTER, IntakeLink.byTime(at(9, 30), two))
        assertEquals(IntakeTiming.BEFORE, IntakeLink.byTime(at(11, 30), two))
    }

    @Test
    fun `подсказка — идёт тренировка во время, закончилась после, иначе без`() {
        assertEquals(IntakeTiming.DURING, IntakeLink.suggest(at(18, 30), workout))
        assertEquals(IntakeTiming.AFTER, IntakeLink.suggest(at(20), workout))
        assertEquals(IntakeTiming.NONE, IntakeLink.suggest(at(17), workout))
    }

    @Test
    fun `приём после прошлой тренировки не относится к следующей`() {
        // Верх 7:00–8:28, креатин «после» в 8:28, следующая тренировка с 8:29.
        val next = SessionSpan(at(8, 29), null)
        assertEquals(false, IntakeLink.belongsTo("AFTER", at(8, 28), epochDay, next, epochDay, zone))
        assertEquals(true, IntakeLink.belongsTo("AFTER", at(9, 30), epochDay, next, epochDay, zone))
        assertEquals(true, IntakeLink.belongsTo("BEFORE", at(8, 0), epochDay, next, epochDay, zone))
    }

    @Test
    fun `приём «до» после конца тренировки относится к следующей, а не к этой`() {
        assertEquals(false, IntakeLink.belongsTo("BEFORE", at(20), epochDay, workout.first(), epochDay, zone))
        assertEquals(true, IntakeLink.belongsTo("", at(20), epochDay, workout.first(), epochDay, zone))
        assertEquals(false, IntakeLink.belongsTo("NONE", at(18, 30), epochDay, workout.first(), epochDay, zone))
    }

    @Test
    fun `забытый приём, дописанный на следующий день, относится к тренировке своего дня`() {
        val nextDay = day.plusDays(1).atTime(10, 0).toInstant(zone).toEpochMilli()
        assertEquals(true, IntakeLink.belongsTo("AFTER", nextDay, epochDay, workout.first(), epochDay, zone))
        assertEquals(false, IntakeLink.belongsTo("", nextDay, epochDay, workout.first(), epochDay, zone))
    }

    @Test
    fun `дни подряд считаются от сегодня или от вчера`() {
        val days = setOf(10L, 11L, 12L, 14L)
        assertEquals(1, intakeStreak(days, 14))
        assertEquals(1, intakeStreak(days, 15))
        assertEquals(3, intakeStreak(days, 13))
        assertEquals(0, intakeStreak(days, 17))
    }

    @Test
    fun `добавка узнаётся по названию своего продукта`() {
        assertEquals(Supplement.CREATINE, Supplement.detect("Креатин моногидрат"))
        assertEquals(Supplement.PROTEIN, Supplement.detect("протеин"))
        assertEquals(Supplement.OMEGA3, Supplement.detect("Рыбий жир"))
        assertEquals(Supplement.VITAMIN_D, Supplement.detect("Витамин D3 2000"))
        assertNull(Supplement.detect("Протеиновый батончик"))
        assertNull(Supplement.detect("Гречка"))
    }

    @Test
    fun `готовые позиции базы продуктов, батончик — не добавка`() {
        assertEquals(Supplement.PROTEIN, Supplement.forSeedKey("whey_milk"))
        assertEquals(Supplement.CREATINE, Supplement.forSeedKey("creatine"))
        assertNull(Supplement.forSeedKey("protein_bar"))
        assertNull(Supplement.forSeedKey(null))
    }

    @Test
    fun `капсулы омега-3 считают жир, вода по желанию`() {
        val d = SupplementCalc.dose(Supplement.OMEGA3, 2, Liquid.WATER, 0)
        assertEquals("Омега-3, 2 капсулы", d.name)
        assertEquals(18.0, d.kcal, 0.01)
        assertEquals(2.0, d.fat, 0.01)
        assertEquals(0.0, d.waterMl, 0.01)
        val withWater = SupplementCalc.dose(Supplement.VITAMIN_D, 1, Liquid.WATER, 200)
        assertEquals("Витамин D, 1 капсула, вода 200 мл", withWater.name)
        assertEquals(200.0, withWater.waterMl, 0.01)
    }
}
