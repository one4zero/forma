package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Перерывы, крайний вес тела, ночь поста: случаи, где подсказки раньше ошибались. */
class EdgeCasesTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    private fun ex(track: TrackType = TrackType.WEIGHT_REPS, id: String = "barbell_bench_press", equipment: Equipment = Equipment.BARBELL) = Exercise(
        id, id, BodyPart.CHEST, listOf(Muscle.CHEST), emptyList(), equipment, Mechanic.COMPOUND, Level.BEGINNER,
        track, 8, 12, 2.5, emptyList(), emptyList(), emptyList(), isCustom = false,
    )

    private fun sets(weight: Double, vararg reps: Int, sec: Int = 0) = reps.mapIndexed { i, r ->
        WorkoutSetEntity(sessionId = 1, exerciseId = "x", exerciseOrder = 0, setIndex = i, weight = weight, reps = r, durationSec = sec, isDone = true)
    }

    private fun suggest(e: Exercise, last: List<WorkoutSetEntity>, gap: Int, min: Int = 6, max: Int = 10) =
        Progression.suggest(e, 3, min, max, last, reentry = true, ctx = ProgressionContext(gapDays = gap))

    @Test
    fun `после перерыва вес меньше прежнего`() {
        val last = sets(100.0, 10, 10, 10)
        assertEquals(102.5, suggest(ex(), last, 5).weight!!, 0.001)
        assertEquals(85.0, suggest(ex(), last, 90).weight!!, 0.001)
        val long = suggest(ex(), last, 210)
        assertEquals(75.0, long.weight!!, 0.001)
        assertEquals(listOf(6, 6, 6), long.reps)
        assertTrue(long.message, "7 месяцев назад" in long.message)
        // Подтягивания: меньше повторов. Планка: меньше секунд. Гриф легче не становится.
        assertEquals(listOf(7, 7, 7), suggest(ex(TrackType.BODYWEIGHT_REPS), sets(0.0, 10, 10, 10), 200).reps)
        assertEquals(listOf(45, 45, 45), suggest(ex(TrackType.TIME), sets(0.0, 0, sec = 60), 200, 20, 60).reps)
        assertEquals(20.0, suggest(ex(), sets(20.0, 10), 200).weight!!, 0.001)
    }

    @Test
    fun `штангу не облегчают ниже грифа`() {
        assertEquals(20.0, suggest(ex(), sets(20.0, 3, 3, 3), 3).weight!!, 0.001)
        // Записаны только блины: снаряд легче грифа, шаг вниз как обычно.
        assertEquals(12.5, suggest(ex(), sets(15.0, 5, 5, 5), 3).weight!!, 0.001)
        val girl = UserProfile(sex = Sex.FEMALE, weightKg = 50.0, experience = Experience.BEGINNER)
        assertNull(StartingWeights.estimate(ex(), girl, 6, 10))
    }

    @Test
    fun `минуты кардио не меньше, чем в программе`() {
        val run = ex(TrackType.CARDIO, "run", Equipment.MACHINE)
        assertEquals(listOf(30), Progression.suggest(run, 1, 30, 40, sets(0.0, 0, sec = 1200), false).reps)
        assertEquals(listOf(40), Progression.suggest(run, 1, 20, 30, sets(0.0, 0, sec = 2400), false).reps)
    }

    private fun history(gapAfter: Int, vararg s: List<WorkoutSetEntity>) = s.mapIndexed { i, list ->
        val at = now - (s.size - i) * 3 * day - if (i <= gapAfter) 50 * day else 0
        ExerciseSession(i + 1L, at, list, false)
    }

    @Test
    fun `рост после перерыва не считается падением`() {
        val h = history(0, sets(80.0, 10), sets(60.0, 10), sets(62.5, 10), sets(65.0, 10), sets(67.5, 10))
        assertEquals(Trend.RISING, Plateau.status(TrackType.WEIGHT_REPS, h, now = now).trend)
    }

    @Test
    fun `планка на верху плана не застой`() {
        val h = history(-1, *Array(5) { sets(0.0, 0, sec = 60) })
        assertEquals(Trend.HOLDING, Plateau.status(TrackType.TIME, h, now = now, ceiling = 60).trend)
        assertEquals(Trend.STALLED, Plateau.status(TrackType.TIME, h, now = now, ceiling = 90).trend)
    }

    @Test
    fun `подтягивания с весом не сравниваются с повторами`() {
        val h = history(-1, sets(0.0, 10), sets(5.0, 8), sets(5.0, 8), sets(5.0, 8), sets(5.0, 8))
        assertEquals(Trend.STALLED, Plateau.status(TrackType.BODYWEIGHT_REPS, h, now = now).trend)
    }

    @Test
    fun `новый план не отменяет выполненную неделю`() {
        val mon = mondayOf(20_000)
        val old = mapOf(mon - 70 to 3)
        val later = WeekStreaks.record(old, mon, 5, done = 3)
        assertEquals(3, WeekStreaks.planOf(later, mon, 0))
        assertEquals(5, WeekStreaks.planOf(later, mon + 7, 0))
        // Передумали: прежний план остаётся и дальше.
        assertEquals(old, WeekStreaks.record(later, mon, 3, done = 3))
        // Неделя ещё не выполнена или план стал меньше: новый действует сразу.
        assertEquals(5, WeekStreaks.planOf(WeekStreaks.record(old, mon, 5, done = 1), mon, 0))
        assertEquals(2, WeekStreaks.planOf(WeekStreaks.record(old, mon, 2, done = 3), mon, 0))
        assertEquals(mapOf(mon to 4), WeekStreaks.record(emptyMap(), mon, 4, done = 4))
    }

    @Test
    fun `набранный вес не отнимает достижения`() {
        val row = ExerciseSetRow(sets(80.0, 1).first().copy(exerciseId = "barbell_bench_press"), 100 * day, false)
        fun all(weights: List<Pair<Long, Double>>, seen: Set<String> = emptySet()) = Achievements.all(
            AchievementData(
                workouts = listOf(100), streak = WeekStreak(0, 0, 0, 3), sets = listOf(row), exercises = mapOf("barbell_bench_press" to ex()),
                food = listOf(DayKcal(100, 2000.0, 128.0)), water = emptyList(), weighIns = emptyList(), profile = UserProfile(weightKg = 84.0),
                targets = NutritionCalculator.targets(UserProfile(weightKg = 84.0)), fast = FastSettings(), dayOf = { it / day }, weights = weights, seen = seen,
            ),
        ).associateBy { it.id }
        val a = all(listOf(90L to 80.0, 150L to 84.0), setOf("p7"))
        assertTrue(a.getValue("bench").unlocked)
        assertEquals(100L, a.getValue("bench").day)
        assertTrue(a.getValue("p7").unlocked)
        assertTrue(!all(listOf(90L to 84.0)).getValue("bench").unlocked)
        assertTrue(!all(emptyList()).getValue("p7").unlocked)
    }

    @Test
    fun `вода и кофеин в разумных пределах`() {
        val evening = NutritionCoach.waterHint(2650, 0, LocalTime.of(21, 0))!!
        assertTrue(evening.text, "2650" !in evening.text)
        assertEquals(4000, NutritionCalculator.targets(UserProfile(weightKg = 250.0)).waterMl)
        val fast = FastTimes(LocalTime.of(5, 0), LocalTime.of(6, 30), LocalTime.of(18, 0))
        assertNull(NutritionCoach.fastWaterHint(2650, 0, LocalTime.of(1, 0), fast))
        assertNotNull(NutritionCoach.fastWaterHint(2650, 500, LocalTime.of(19, 0), fast))
        val tips = SupplementAdvice.tips(UserProfile(weightKg = 150.0), 180, null, LocalDate.of(2026, 12, 24))
        assertTrue(tips.first { it.kind == SupplementKind.CAFFEINE }.title.contains("300 мг"))
    }

    @Test
    fun `за полярным кругом времени поста нет, но ничего не ломается`() {
        val s = FastSettings(city = City("Мурманск", 68.97, 33.08), daysOn = setOf(LocalDate.of(2026, 12, 20).toEpochDay()))
        val zone = ZoneId.of("Europe/Moscow")
        assertNull(s.times(LocalDate.of(2026, 12, 20), zone))
        assertNull(s.times(LocalDate.of(2026, 6, 20), zone))
        (0L..365L).forEach { d -> s.times(LocalDate.of(2026, 1, 1).plusDays(d), zone)?.let { assertTrue(it.suhoorEnd < it.iftar) } }
    }
}
