package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.prefs.UserProfile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupplementGuideTest {
    private val adult = UserProfile(weightKg = 80.0, birthYear = LocalDate.now().year - 30)
    private fun guide(s: Supplement, p: UserProfile = adult, left: Int = 40, creatine: Int = 0, fast: Boolean = false) =
        SupplementGuide.of(s, p, left, creatine, fast)

    @Test
    fun remindsOnlyAboutHabit() {
        val today = 100L
        val c = Supplement.CREATINE
        assertEquals(listOf(c), SupplementGuide.due(mapOf(c to setOf(93L, 96L, 99L)), today))
        assertTrue("уже принят", SupplementGuide.due(mapOf(c to setOf(97L, 98L, 99L, 100L)), today).isEmpty())
        assertTrue("два раза ещё не привычка", SupplementGuide.due(mapOf(c to setOf(98L, 99L)), today).isEmpty())
        assertTrue("давно бросили", SupplementGuide.due(mapOf(c to setOf(80L, 81L, 82L, 92L)), today).isEmpty())
        assertTrue("до 18 лет про креатин молчим", SupplementGuide.due(mapOf(c to setOf(93L, 96L, 99L)), today, adult = false).isEmpty())
        val d = Supplement.VITAMIN_D
        assertEquals("витамин мог назначить врач", listOf(d), SupplementGuide.due(mapOf(d to setOf(93L, 96L, 99L)), today, adult = false))
        assertTrue("предтреник не каждый день", SupplementGuide.due(mapOf(Supplement.PREWORKOUT to setOf(97L, 98L, 99L)), today).isEmpty())
    }

    @Test
    fun dueReadsWell() {
        assertNull(SupplementGuide.dueText(emptyList()))
        assertEquals("Сегодня ещё не приняли: креатин, витамин D", SupplementGuide.dueText(listOf(Supplement.CREATINE, Supplement.VITAMIN_D)))
    }

    @Test
    fun guideIsPersonal() {
        assertTrue(guide(Supplement.PREWORKOUT).text.contains("240 мг"))
        assertTrue(guide(Supplement.PREWORKOUT, adult.copy(weightKg = 150.0)).text.contains("300 мг"))
        assertTrue(guide(Supplement.PROTEIN).dose.contains("40 г"))
        assertFalse(guide(Supplement.PROTEIN, left = -5).dose.contains("не хватает"))
        assertTrue(guide(Supplement.GAINER, adult.copy(goal = Goal.FAT_LOSS)).dose.contains("не нужен"))
        assertTrue(guide(Supplement.CREATINE, creatine = 5).dose.contains("хватит"))
        assertTrue(guide(Supplement.CREATINE, creatine = 3).dose.contains("3–5 г"))
        assertTrue(guide(Supplement.CREATINE, fast = true).text.contains("после заката"))
        val teen = adult.copy(birthYear = LocalDate.now().year - 16)
        Supplement.entries.forEach { assertTrue(guide(it, teen).dose.contains("врач")) }
    }

    @Test
    fun creatineIsCountedFromRecord() {
        val d = SupplementCalc.dose(Supplement.CREATINE, 4, Liquid.WATER, 250)
        assertEquals(4, SupplementGuide.creatineGrams(d.name, d.grams))
        assertEquals(5, SupplementGuide.creatineGrams("Креатин моногидрат", 5.0))
    }
}
