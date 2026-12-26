package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MotivationTest {
    /** Понедельник. */
    private val mon = LocalDate.of(2026, 12, 7).toEpochDay()
    private val day = 86_400_000L

    private fun streak(vararg perWeek: Int, today: Long, plan: (Long) -> Int = { 3 }, gentle: (Long) -> Boolean = { false }): WeekStreak {
        val days = perWeek.flatMapIndexed { w, n -> List(n) { mon + w * 7L + it } }
        return WeekStreaks.compute(days, plan, gentle, today)
    }

    @Test
    fun `current week adds to the streak only when met and never breaks it`() {
        // План — три тренировки: неделя засчитана в день третьей.
        assertEquals(WeekStreak(2, 2, 1, 3, listOf(mon + 2, mon + 9)), streak(3, 3, 1, today = mon + 15))
        assertEquals(WeekStreak(3, 3, 3, 3, listOf(mon + 2, mon + 9, mon + 16)), streak(3, 3, 3, today = mon + 17))
        // Неделя кончилась без плана — серия с нуля, лучшая остаётся.
        assertEquals(WeekStreak(0, 2, 0, 3, listOf(mon + 2, mon + 9)), streak(3, 3, 1, today = mon + 21))
        assertEquals(WeekStreak(0, 0, 0, 3), streak(today = mon))
    }

    @Test
    fun `gentle weeks are skipped and plan changes do not rewrite the past`() {
        assertEquals(3, streak(3, 1, 3, 3, today = mon + 27, gentle = { it == mon + 7 }).current)
        val history = mapOf(mon to 3, mon + 14 to 4)
        assertEquals(3, WeekStreaks.planOf(history, mon + 7, 5))
        assertEquals(4, WeekStreaks.planOf(history, mon + 21, 5))
        assertEquals(3, WeekStreaks.planOf(history, mon - 70, 5))
        assertEquals(5, WeekStreaks.planOf(emptyMap(), mon, 5))
        assertEquals(2, streak(3, 3, 3, today = mon + 20, plan = { WeekStreaks.planOf(history, it, 3) }).best)
    }

    private fun ex(id: String, track: TrackType = TrackType.WEIGHT_REPS, primary: List<Muscle> = listOf(Muscle.CHEST), secondary: List<Muscle> = listOf(Muscle.TRICEPS)) =
        Exercise(id, id, BodyPart.CHEST, primary, secondary, Equipment.BARBELL, Mechanic.COMPOUND, Level.BEGINNER, track, 8, 12, 2.5, emptyList(), emptyList(), emptyList(), isCustom = false)

    @Test
    fun `strength level grows with the ratio to body weight`() {
        val bench = ex("barbell_bench_press")
        // 80 × 10 → 106,7 кг при весе 80: 1,33 — средний, до продвинутого 120.
        val s = StrengthLevels.standing(bench, listOf(80.0 to 10, 60.0 to 12), 80.0, Sex.MALE)!!
        assertEquals(StrengthLevel.INTERMEDIATE, s.level)
        assertEquals(StrengthLevel.ADVANCED, s.nextLevel)
        assertEquals(120.0, s.next!!, 0.01)
        assertEquals(StrengthLevel.ADVANCED, StrengthLevels.standing(bench, listOf(80.0 to 10), 80.0, Sex.FEMALE)!!.level)
        val low = StrengthLevels.standing(bench, listOf(20.0 to 5), 80.0, Sex.MALE)!!
        assertNull(low.level)
        assertEquals(StrengthLevel.BEGINNER, low.nextLevel)
        val top = StrengthLevels.standing(bench, listOf(170.0 to 1), 80.0, Sex.MALE)!!
        assertEquals(StrengthLevel.ELITE, top.level)
        assertEquals(1f, top.fraction, 0f)
        // Подход на 25 повторов максимум не показывает, а у махов нормативов нет.
        assertNull(StrengthLevels.standing(bench, listOf(40.0 to 25), 80.0, Sex.MALE))
        assertNull(StrengthLevels.standing(ex("lateral_raise"), listOf(10.0 to 10), 80.0, Sex.MALE))
        assertEquals(StrengthLevel.NOVICE, StrengthLevels.standing(ex("pull_up", TrackType.BODYWEIGHT_REPS), listOf(0.0 to 8), 80.0, Sex.MALE)!!.level)
    }

    @Test
    fun `общий уровень складывается из групп`() {
        val bench = ex("barbell_bench_press") to listOf(80.0 to 10)
        val squat = ex("barbell_back_squat") to listOf(100.0 to 1)
        val row = ex("barbell_row") to listOf(60.0 to 1)
        val two = OverallStrength.of(listOf(bench, row), 80.0, Sex.MALE)
        assertFalse("по двум группам уровень не называем", two.known)
        assertEquals(listOf(StrengthArea.LEGS, StrengthArea.SHOULDERS, StrengthArea.ARMS), two.missing)
        // Жим 106,7: до «Продвинутого» треть; присед 100 — ровно «Любитель», тяга 60 — тоже.
        val o = OverallStrength.of(listOf(bench, squat, row, ex("lateral_raise") to listOf(10.0 to 10)), 80.0, Sex.MALE)
        assertTrue(o.known)
        assertEquals((3 + 1 / 3.0 + 2 + 2) / 3, o.score, 0.01)
        assertEquals(StrengthLevel.NOVICE, o.level)
        assertEquals(StrengthLevel.INTERMEDIATE, o.next)
        assertEquals(StrengthArea.LEGS, o.behind!!.area)
        // В группе считается лучшее упражнение.
        assertEquals("barbell_bench_press", OverallStrength.of(listOf(bench, ex("dumbbell_bench_press") to listOf(10.0 to 10)), 80.0, Sex.MALE).areas.single().exercise.id)
        assertEquals(0.0, OverallStrength.of(emptyList(), 80.0, Sex.MALE).score, 0.0)
        val top = OverallStrength.of(listOf("barbell_bench_press", "deadlift", "barbell_row").map { ex(it) to listOf(400.0 to 1) }, 80.0, Sex.MALE)
        assertEquals(5.0, top.score, 0.0)
        assertEquals(StrengthLevel.ELITE, top.level)
        assertNull(top.next)
        // У каждого упражнения с нормативами есть группа, и ступени идут вверх.
        StrengthArea.entries.flatMap { it.exercises }.also { assertEquals(16, it.toSet().size) }.forEach { id ->
            assertTrue(id, StrengthLevels.has(id))
            Sex.entries.forEach { sex -> StrengthLevels.steps(id, 80.0, sex)!!.zipWithNext { a, b -> assertTrue(id, b >= a) } }
        }
    }

    private val targets = NutritionCalculator.targets(UserProfile())

    @Test
    fun `month goal counts only this month and finished days for calories`() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val nov = LocalDate.of(2026, 11, 30).toEpochDay()
        val w = MonthGoals.progress(MonthGoal(GoalType.WORKOUTS, 2), today, listOf(nov, today - 1, today), emptyList(), emptyList(), targets)
        assertEquals(2, w.done)
        assertTrue(w.reached)
        assertEquals(12, w.daysLeft)
        val food = listOf(today - 1, today).map { DayKcal(it, targets.kcal.toDouble(), 0.0) }
        val k = MonthGoals.progress(MonthGoal(GoalType.KCAL, 20), today, emptyList(), food, emptyList(), targets)
        assertEquals(1, k.done)
        assertFalse(k.reachable)
        assertEquals(MonthGoal(GoalType.WATER, 20), MonthGoal.decode(MonthGoal(GoalType.WATER, 20).encode()))
        assertNull(MonthGoal.decode("WATER"))
        assertNull(MonthGoal.decode("X:3"))
        assertNull(MonthGoal.decode(null))
    }

    private fun row(id: String, session: Long, at: Long, weight: Double, reps: Int, fasting: Boolean = false) =
        ExerciseSetRow(WorkoutSetEntity(id = 0, sessionId = session, exerciseId = id, exerciseOrder = 0, setIndex = 0, weight = weight, reps = reps, isDone = true), at * day, fasting)

    @Test
    fun `muscle load gives half a set to helpers and ignores cardio`() {
        val byId = mapOf("b" to ex("b"), "run" to ex("run", TrackType.CARDIO, listOf(Muscle.CARDIO), listOf(Muscle.CALVES)))
        val load = MuscleWeek.load(listOf(row("b", 1, mon, 50.0, 8), row("b", 1, mon, 50.0, 8), row("run", 1, mon, 0.0, 0)), byId)
        assertEquals(mapOf(Muscle.CHEST to 2.0, Muscle.TRICEPS to 1.0), load)
    }

    @Test
    fun `achievements are computed from records`() {
        val byId = mapOf("barbell_bench_press" to ex("barbell_bench_press"))
        val list = Achievements.all(
            AchievementData(
                workouts = List(12) { mon + it }, streak = WeekStreak(4, 4, 0, 3, listOf(1, 2, 3, mon + 5)),
                sets = listOf(row("barbell_bench_press", 1, mon, 80.0, 1, fasting = true)), exercises = byId,
                food = List(8) { DayKcal(mon + it, 2000.0, if (it == 3) 0.0 else 999.0) }, water = List(7) { DayWater(mon + it, 9000) },
                weighIns = listOf(mon, mon + 1, mon + 2), profile = UserProfile(weightKg = 80.0), targets = targets, fast = FastSettings(), dayOf = { it / day },
            ),
        )
        assertEquals("id не повторяются", list.size, list.map { it.id }.toSet().size)
        val got = list.filter { it.unlocked }.map { it.id }.toSet()
        assertEquals(setOf("w1", "w10", "s4", "bench", "wt7", "f1"), got)
        // У каждого полученного виден день: он выгравирован на обороте значка.
        assertEquals(
            mapOf("w1" to mon, "w10" to mon + 9, "s4" to mon + 5, "bench" to mon, "wt7" to mon + 6, "f1" to mon),
            list.filter { it.unlocked }.associate { it.id to it.day },
        )
        assertEquals("4 из 7", list.first { it.id == "p7" }.progress)
        assertEquals(3, Achievements.longestRun(listOf(5, 1, 2, 3, 3, 7)))
    }

    @Test
    fun `month report finds records against everything before it`() {
        val month = YearMonth.of(2026, 12)
        val byId = mapOf("b" to ex("b"), "n" to ex("n"))
        val old = LocalDate.of(2026, 10, 1).toEpochDay()
        val sets = listOf(row("b", 2, mon, 65.0, 8), row("n", 2, mon, 40.0, 8))
        fun s(id: Long, d: Long, min: Long) = SessionSummary(id, "t", d * day, d * day + min * 60_000, 10, 1000.0)
        val r = MonthReports.build(
            month, listOf(s(1, old, 60), s(2, mon, 50), s(3, mon + 1, 900)), sets, mapOf("b" to 60.0), byId, emptyList(), emptyList(),
            listOf(mon to 83.0, mon + 5 to 82.0), targets, dayOf = { it / day },
        )
        assertEquals(2, r.workouts)
        assertEquals("забытая на 15 часов не в счёт", 50, r.minutes)
        assertEquals("новое упражнение — не рекорд", listOf(MonthRecord("b", 65.0, 60.0)), r.records)
        assertEquals(83.0 to 82.0, r.weight)
        assertFalse(r.isEmpty)
    }
}
