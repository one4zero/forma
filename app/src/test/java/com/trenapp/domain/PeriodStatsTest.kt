package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneOffset

class PeriodStatsTest {
    private val today = 20_000L
    private val never: (Long) -> Boolean = { false }

    @Test
    fun `week is seven finished days for food and includes today for workouts`() {
        assertEquals(DayRange(today - 7, today - 1), PeriodStats.range(StatPeriod.WEEK, today, null, withToday = false))
        assertEquals(DayRange(today - 6, today), PeriodStats.range(StatPeriod.WEEK, today, null, withToday = true))
        assertEquals(90, PeriodStats.range(StatPeriod.QUARTER, today, null, withToday = false)!!.days)
    }

    @Test
    fun `custom range drops the unfinished today`() {
        assertEquals(DayRange(today - 3, today - 1), PeriodStats.range(StatPeriod.CUSTOM, today, DayRange(today - 3, today), withToday = false))
        assertNull(PeriodStats.range(StatPeriod.CUSTOM, today, DayRange(today, today), withToday = false))
        assertNull(PeriodStats.range(StatPeriod.CUSTOM, today, null, withToday = true))
    }

    @Test
    fun `food average counts only days with records inside the range`() {
        val rows = listOf(
            DayKcal(today - 1, 2000.0, 150.0, 60.0, 200.0, 20.0),
            DayKcal(today - 3, 1000.0, 50.0, 20.0, 100.0, 10.0),
            DayKcal(today - 40, 9000.0, 0.0),
        )
        val a = PeriodStats.food(rows, DayRange(today - 7, today - 1), 2000, never)!!
        assertEquals(2, a.days)
        assertEquals(1500.0, a.kcal, 0.01)
        assertEquals(100.0, a.protein, 0.01)
        assertEquals(15.0, a.fiber, 0.01)
        assertEquals(1, a.inNorm)
        assertNull(a.fast)
        assertNull(PeriodStats.food(emptyList(), DayRange(0, today), 2000, never))
    }

    @Test
    fun `fast days are split only when both kinds exist`() {
        val rows = listOf(DayWater(today - 1, 3000), DayWater(today - 2, 1000), DayWater(today - 3, 0))
        val range = DayRange(today - 7, today - 1)
        val a = PeriodStats.water(rows, range, 2800) { it == today - 2 }!!
        assertEquals(2, a.days)
        assertEquals(1, a.reached)
        assertEquals(FastSplit(1, 1000.0, 3000.0), a.fast)
        assertNull(PeriodStats.water(rows, range, 2800) { true }!!.fast)
    }

    @Test
    fun `rate per week starts from the first workout ever`() {
        fun s(day: Long, min: Long) = (day * 86_400_000L + 36_000_000L).let { SessionSummary(day, "t", it, it + min * 60_000 + 600_000, 10, 5000.0, pausedMs = 600_000) }
        val all = listOf(s(today, 60), s(today - 4, 40), s(today - 9, 50), s(today - 13, 50))
        val a = PeriodStats.training(all, DayRange(today - 89, today), ZoneOffset.UTC)!!
        assertEquals(2.0, a.perWeek, 0.01)
        assertEquals(50.0, a.minutes!!, 0.01)
        // Забыли завершить до утра: в «сколько длится» не идёт, но тренировкой остаётся.
        val forgotten = PeriodStats.training(all + s(today - 2, 900), DayRange(today - 89, today), ZoneOffset.UTC)!!
        assertEquals(5, forgotten.count)
        assertEquals(50.0, forgotten.minutes!!, 0.01)
        // Первая тренировка сегодня: одна в неделю, а не семь.
        assertEquals(1.0, PeriodStats.training(listOf(s(today, 60)), DayRange(today - 6, today), ZoneOffset.UTC)!!.perWeek, 0.01)
    }

    @Test
    fun `two doses in one day are one day of supplements`() {
        val r = PeriodStats.supplements(
            listOf(Triple(today, "C", "Креатин"), Triple(today, "C", "Креатин"), Triple(today - 1, "C", "Креатин"), Triple(today, "P", "Протеин")),
            DayRange(today - 6, today),
        )
        assertEquals(listOf("Креатин" to 2, "Протеин" to 1), r.map { it.title to it.days })
        assertEquals(2.0, r.first().perWeek, 0.01)
    }

    @Test
    fun `goals are reached at the norm and calories not when over`() {
        val t = NutritionCalculator.targets(com.trenapp.data.prefs.UserProfile())
        assertTrue(DayGoals.reached(t, 0.0, 0.0, 0.0, t.waterMl - 1).isEmpty())
        assertEquals(setOf(DayGoal.WATER), DayGoals.reached(t, 0.0, 0.0, 0.0, t.waterMl))
        assertEquals(setOf(DayGoal.KCAL, DayGoal.PROTEIN, DayGoal.FIBER), DayGoals.reached(t, t.kcal.toDouble(), t.protein.toDouble(), t.fiber.toDouble(), 0))
        assertTrue(DayGoals.reached(t, t.kcal * 1.2, 0.0, 0.0, 0).isEmpty())
    }

    @Test
    fun `open tab follows the clock and the fast`() {
        assertEquals(MealType.BREAKFAST, MealPlan.NORMAL.current(LocalTime.of(8, 0)))
        assertEquals(MealType.LUNCH, MealPlan.NORMAL.current(LocalTime.of(13, 0)))
        assertNull(MealPlan.NORMAL.current(LocalTime.of(23, 0)))
        val fast = MealPlan.fasting(FastTimes(LocalTime.of(6, 5), LocalTime.of(8, 0), LocalTime.of(15, 11)))
        assertEquals(MealType.BREAKFAST, fast.current(LocalTime.of(5, 0)))
        // В часы поста впереди ифтар, обеда нет.
        assertEquals(MealType.DINNER, fast.current(LocalTime.of(12, 0)))
        assertEquals(MealType.SNACK, fast.current(LocalTime.of(20, 0)))
    }
}
