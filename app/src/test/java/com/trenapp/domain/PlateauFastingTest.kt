package com.trenapp.domain

import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Level
import com.trenapp.data.model.MealType
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import kotlin.math.abs

class PlateauFastingTest {

    private fun ex(
        id: String = "barbell_bench_press",
        equipment: Equipment = Equipment.BARBELL,
        mechanic: Mechanic = Mechanic.COMPOUND,
        track: TrackType = TrackType.WEIGHT_REPS,
        muscle: Muscle = Muscle.CHEST,
    ) = Exercise(
        id, id, BodyPart.CHEST, listOf(muscle), emptyList(), equipment, mechanic, Level.BEGINNER,
        track, 8, 12, 2.5, emptyList(), emptyList(), emptyList(), isCustom = false,
    )

    private val now = 1_800_000_000_000L
    private val day = Plateau.DAY

    private fun sets(w: Double, vararg reps: Int, session: Long = 1, deload: Boolean = false, rpe: Double? = null) =
        reps.mapIndexed { i, r ->
            WorkoutSetEntity(sessionId = session, exerciseId = "x", exerciseOrder = 0, setIndex = i, weight = w, reps = r, isDone = true, deload = deload, rpe = rpe)
        }

    /** Тренировки раз в 3 дня, последняя — вчера. */
    private fun history(vararg s: List<WorkoutSetEntity>, fasting: Set<Int> = emptySet()): List<ExerciseSession> =
        s.mapIndexed { i, list ->
            ExerciseSession(i.toLong() + 1, now - (s.size - i) * 3 * day, list.map { it.copy(sessionId = i.toLong() + 1) }, i in fasting)
        }

    @Test
    fun weightJumpWithFewerRepsIsProgress() {
        val before = listOf(Performance(60.0, 12.0, 84.0))
        assertTrue(Plateau.isProgress(Performance(62.5, 8.0, 79.0), before))
        assertTrue(Plateau.isProgress(Performance(60.0, 12.3, 85.0), before))
        assertFalse(Plateau.isProgress(Performance(60.0, 11.0, 82.0), before))
        assertFalse(Plateau.isProgress(Performance(57.5, 12.0, 80.0), before))
        // Один подход на 10 после трёх (10, 10, 9) — неполная тренировка, не рост.
        val full = Plateau.performance(TrackType.BODYWEIGHT_REPS, sets(0.0, 10, 10, 9))!!
        val partial = Plateau.performance(TrackType.BODYWEIGHT_REPS, sets(0.0, 10))!!
        assertFalse(Plateau.isProgress(partial, listOf(full)))
        // А три по 10 — рост.
        assertTrue(Plateau.isProgress(Plateau.performance(TrackType.BODYWEIGHT_REPS, sets(0.0, 10, 10, 10))!!, listOf(full)))
    }

    @Test
    fun doubleProgressionIsRising() {
        val h = history(sets(60.0, 10, 9, 8), sets(60.0, 11, 10, 9), sets(60.0, 12, 12, 11), sets(62.5, 8, 8, 7))
        val st = Plateau.status(TrackType.WEIGHT_REPS, h, now = now)
        assertEquals(Trend.RISING, st.trend)
        assertEquals(0, st.without)
    }

    @Test
    fun threeSessionsWithoutGrowthIsStall() {
        val h = history(sets(60.0, 10, 10, 9), sets(60.0, 10, 9, 8), sets(60.0, 9, 9, 9), sets(60.0, 10, 9, 9))
        val st = Plateau.status(TrackType.WEIGHT_REPS, h, threshold = 3, now = now)
        assertEquals(Trend.STALLED, st.trend)
        assertEquals(3, st.without)
        // В дефиците порог выше: три тренировки — ещё «держится».
        assertEquals(Trend.HOLDING, Plateau.status(TrackType.WEIGHT_REPS, h, threshold = Plateau.threshold(Goal.RECOMP), now = now).trend)
    }

    @Test
    fun deloadAndFastingSessionsDoNotCount() {
        val h = history(
            sets(60.0, 12, 11, 10),
            sets(54.0, 8, 8, 8, deload = true),
            sets(60.0, 9, 8, 8),
            sets(60.0, 12, 12, 12),
            fasting = setOf(2),
        )
        val st = Plateau.status(TrackType.WEIGHT_REPS, h, now = now)
        assertEquals(2, st.sessions)
        assertEquals(Trend.RISING, st.trend)
    }

    @Test
    fun stepResetsTheStallCount() {
        val h = history(sets(60.0, 10, 10, 9), sets(60.0, 10, 9, 8), sets(60.0, 9, 9, 9), sets(60.0, 10, 9, 9))
        // Разгрузку назначили после второй тренировки: после неё только две без роста.
        val since = h[2].startedAt - 1
        val st = Plateau.status(TrackType.WEIGHT_REPS, h, since = since, now = now)
        assertEquals(Trend.HOLDING, st.trend)
        assertEquals(3, st.without)
    }

    @Test
    fun declineIsSeparateFromStall() {
        val h = history(sets(70.0, 10, 10, 10), sets(70.0, 8, 7, 7), sets(65.0, 8, 7, 6), sets(62.5, 8, 8, 7))
        assertEquals(Trend.DECLINING, Plateau.status(TrackType.WEIGHT_REPS, h, now = now).trend)
    }

    @Test
    fun ladderGoesDeloadRangeVariant() {
        val e = ex()
        val v = ex("dumbbell_bench_press", Equipment.DUMBBELL)
        fun step(kind: StepKind, daysAgo: Int) = PlateauStepEntity(exerciseId = e.id, kind = kind.name, appliedAt = now - daysAgo * day)
        assertEquals(StepKind.DELOAD, Plateau.nextStep(e, emptyList(), inProgram = true, variant = v, now = now))
        // Разгрузка была 3 недели назад — теперь другой диапазон.
        assertEquals(StepKind.RANGE, Plateau.nextStep(e, listOf(step(StepKind.DELOAD, 21)), true, v, now))
        assertEquals(StepKind.VARIANT, Plateau.nextStep(e, listOf(step(StepKind.DELOAD, 21), step(StepKind.RANGE, 10)), true, v, now))
        // Давняя разгрузка не считается.
        assertEquals(StepKind.DELOAD, Plateau.nextStep(e, listOf(step(StepKind.DELOAD, 60)), true, v, now))
        // Вне программы менять нечего — снова разгрузка.
        assertEquals(StepKind.DELOAD, Plateau.nextStep(e, listOf(step(StepKind.DELOAD, 21)), false, v, now))
    }

    @Test
    fun rangeAndWeights() {
        assertEquals(5 to 8, Plateau.altRange(8, 12, Mechanic.COMPOUND))
        assertEquals(8 to 12, Plateau.altRange(5, 8, Mechanic.COMPOUND))
        assertEquals(15 to 20, Plateau.altRange(10, 15, Mechanic.ISOLATION))
        // 60 × 12 → максимум 84 кг → на 5–8 повторов около 70 кг.
        assertEquals(70.0, Plateau.weightForRange(Plateau.e1rm(60.0, 12), 5, 2.5), 0.001)
        assertEquals(52.5, Plateau.deloadWeight(60.0, 2.5), 0.001)
        assertEquals(18.0, Plateau.deloadWeight(20.0, 2.0), 0.001)
    }

    @Test
    fun variantKeepsMusclesAndChangesEquipment() {
        val bench = ex()
        val all = listOf(
            bench,
            ex("dumbbell_bench_press", Equipment.DUMBBELL),
            ex("cable_fly", Equipment.CABLE, Mechanic.ISOLATION),
            ex("squat", muscle = Muscle.QUADS),
        )
        assertEquals("dumbbell_bench_press", Plateau.variantFor(bench, all, emptySet())?.id)
        assertEquals("cable_fly", Plateau.variantFor(bench, all, setOf("dumbbell_bench_press"))?.id)
    }

    @Test
    fun weekDueAfterStallsOrLongBlock() {
        assertNotNull(Plateau.weekDue(3, emptyList(), emptyList(), now))
        val starts = (0 until 20).map { now - it * 3 * day - day }
        assertNotNull(Plateau.weekDue(0, starts, emptyList(), now))
        // Лёгкая неделя была недавно — не предлагаем.
        val recent = listOf(PlateauStepEntity(kind = StepKind.WEEK.name, appliedAt = now - 10 * day))
        assertNull(Plateau.weekDue(3, starts, recent, now))
        // Перерыв в 3 недели обрывает блок.
        val broken = (0 until 8).map { now - it * 3 * day } + (0 until 12).map { now - 50 * day - it * 3 * day }
        assertNull(Plateau.weekDue(0, broken, emptyList(), now))
    }

    @Test
    fun effortChangesTheNextStep() {
        val e = ex()
        val top = sets(60.0, 12, 12, 12)
        val easy = Progression.suggest(e, 3, 8, 12, top, false, ctx = ProgressionContext(effort = Effort.EASY))
        assertEquals(65.0, easy.weight!!, 0.001)
        val hard = Progression.suggest(e, 3, 8, 12, top, false, ctx = ProgressionContext(effort = Effort.HARD))
        assertEquals(60.0, hard.weight!!, 0.001)
        assertTrue(hard.message.contains("тяжело"))
        // Тяжело второй раз подряд на том же весе — всё же прибавляем.
        val again = Progression.suggest(e, 3, 8, 12, top, false, ctx = ProgressionContext(effort = Effort.HARD, previous = top))
        assertEquals(62.5, again.weight!!, 0.001)
        val easyMid = Progression.suggest(e, 3, 8, 12, sets(60.0, 9, 9, 8), false, ctx = ProgressionContext(effort = Effort.EASY))
        assertEquals(listOf(11, 11, 10), easyMid.reps)
        val hardMid = Progression.suggest(e, 3, 8, 12, sets(60.0, 9, 9, 8), false, ctx = ProgressionContext(effort = Effort.HARD))
        assertEquals(listOf(9, 9, 8), hardMid.reps)
    }

    @Test
    fun fastingAndDeloadSuggestions() {
        val e = ex()
        val top = sets(60.0, 12, 12, 12)
        val fasting = Progression.suggest(e, 3, 8, 12, top, false, ctx = ProgressionContext(fastingNow = true))
        assertEquals(60.0, fasting.weight!!, 0.001)
        assertTrue(fasting.message.contains("Пост"))
        // Недобор в пост вес не снижает.
        val afterFast = Progression.suggest(e, 3, 8, 12, sets(60.0, 6, 6, 5), false, ctx = ProgressionContext(lastFasting = true))
        assertEquals(60.0, afterFast.weight!!, 0.001)
        val deload = Progression.suggest(e, 3, 8, 12, top, false, ctx = ProgressionContext(deload = DeloadKind.WEEK))
        assertEquals(52.5, deload.weight!!, 0.001)
        assertTrue(deload.message.startsWith("Лёгкая неделя"))
        val range = Progression.suggest(e, 3, 5, 8, top, false, ctx = ProgressionContext(rangeStart = 70.0))
        assertEquals(70.0, range.weight!!, 0.001)
        assertEquals(listOf(5, 5, 5), range.reps)
        val cardio = Progression.suggest(ex("treadmill_walk", track = TrackType.CARDIO), 1, 20, 40, emptyList(), false, ctx = ProgressionContext(fastingNow = true))
        assertEquals(listOf(Progression.FAST_CARDIO_MIN), cardio.reps)
    }

    private val moscow = City("Москва", 55.7558, 37.6173)
    private val msk = ZoneId.of("Europe/Moscow")

    private fun near(expected: LocalTime, actual: LocalTime, minutes: Int = 3) {
        val d = abs(expected.toSecondOfDay() - actual.toSecondOfDay()) / 60
        assertTrue("ожидали около $expected, вышло $actual", d <= minutes)
    }

    @Test
    fun sunriseAndSunsetInMoscow() {
        val winter = SolarTimes.compute(LocalDate.of(2026, 12, 22), moscow.lat, moscow.lon, 16.0, msk)!!
        near(LocalTime.of(8, 59), winter.sunrise)
        near(LocalTime.of(15, 58), winter.sunset)
        assertTrue(winter.fajr < winter.sunrise)
        val summer = SolarTimes.compute(LocalDate.of(2026, 6, 22), moscow.lat, moscow.lon, 16.0, msk)!!
        near(LocalTime.of(3, 44), summer.sunrise)
        near(LocalTime.of(21, 18), summer.sunset)
        // Летом солнце не опускается на 16°: рассвет считается по доле ночи, но он есть и он раньше восхода.
        assertTrue(summer.fajr < summer.sunrise)
        assertTrue(summer.fajr > LocalTime.of(1, 0))
    }

    @Test
    fun fastDaysFromAllSources() {
        val monday = LocalDate.of(2026, 12, 21)
        val s = FastSettings(
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            periods = listOf(FastPeriod(LocalDate.of(2027, 2, 8).toEpochDay(), LocalDate.of(2027, 3, 9).toEpochDay(), "Рамадан")),
            daysOn = setOf(monday.plusDays(1).toEpochDay()),
            daysOff = setOf(monday.plusDays(3).toEpochDay()),
        )
        assertTrue(s.isFastDay(monday.toEpochDay()))
        assertTrue(s.isFastDay(monday.plusDays(1).toEpochDay()))
        assertFalse(s.isFastDay(monday.plusDays(2).toEpochDay()))
        assertFalse(s.isFastDay(monday.plusDays(3).toEpochDay())) // четверг снят вручную
        assertTrue(s.isFastDay(LocalDate.of(2027, 2, 20).toEpochDay()))
        val withCity = s.copy(city = moscow)
        val t = withCity.times(monday, msk)!!
        assertTrue(withCity.fastingAt(monday.atTime(12, 0), msk))
        assertFalse(withCity.fastingAt(monday.atTime(t.iftar.plusMinutes(5)), msk))
        assertFalse(withCity.fastingAt(LocalDateTime.of(monday.plusDays(2), LocalTime.NOON), msk))
        assertEquals(s.periods.first(), FastPeriod.decode(s.periods.first().encode()))
    }

    @Test
    fun ramadanFromHijriCalendar() {
        val r = Ramadan.next(LocalDate.of(2026, 12, 21))
        val start = LocalDate.ofEpochDay(r.start)
        assertEquals(2027, start.year)
        assertEquals(Month.FEBRUARY, start.month)
        assertTrue(r.end - r.start in 28..29)
        assertTrue(r.name.contains("1448"))
    }

    @Test
    fun mealPlanOnFastDay() {
        val t = NutritionTargets(1800, 2500, 2200, 180, 70, 220, 2800)
        val times = FastTimes(LocalTime.of(6, 30), LocalTime.of(8, 50), LocalTime.of(16, 0))
        val plan = MealPlan.fasting(times)
        val noon = NutritionCoach.nextMeal(t, emptyMap(), LocalTime.of(12, 0), plan)!!
        assertTrue(noon.title, noon.title.startsWith("На ифтар"))
        assertEquals("Сухур", plan.title(MealType.BREAKFAST))
        // Днём о воде не напоминаем: пить нельзя. После ифтара — план до сухура.
        assertNull(NutritionCoach.fastWaterHint(2800, 0, LocalTime.of(13, 0), times))
        val evening = NutritionCoach.fastWaterHint(2800, 800, LocalTime.of(18, 0), times)!!
        assertTrue(evening.text.contains("до сухура"))
    }

    @Test
    fun cityFromPhoneLocation() {
        // Рядом с Москвой — название Москвы, но координаты свои: время считается для этого места.
        val near = Cities.locate(55.70, 37.50)
        assertEquals("Москва", near.name)
        assertEquals(55.70, near.lat, 1e-9)
        // Посреди океана ближайший город далеко — просто «Ваше местоположение».
        assertEquals("Ваше местоположение", Cities.locate(0.0, -30.0).name)
        assertTrue(Cities.km(55.7558, 37.6173, 59.9343, 30.3351) in 620.0..650.0) // Москва — Петербург
    }

    @Test
    fun fastLineThroughTheDay() {
        val day = LocalDate.of(2026, 12, 21)
        val s = FastSettings(city = moscow, daysOn = setOf(day.toEpochDay()))
        val t = s.times(day)!!
        val before = com.trenapp.ui.screens.fasting.fastState(s, day, day.atTime(t.suhoorEnd.minusMinutes(30)))
        assertTrue(before.title.startsWith("Сухур до"))
        val noon = com.trenapp.ui.screens.fasting.fastState(s, day, day.atTime(t.suhoorEnd.plusMinutes(60)))
        assertTrue(noon.title.startsWith("Ифтар в"))
        assertTrue(noon.progress!! in 0f..1f)
        val evening = com.trenapp.ui.screens.fasting.fastState(s, day, day.atTime(t.iftar.plusMinutes(30)))
        assertTrue(evening.title.startsWith("Ифтар был"))
        assertEquals("завтра без поста", evening.trailing)
        // Без города времени нет.
        assertEquals("выберите город", com.trenapp.ui.screens.fasting.fastState(FastSettings(), day, day.atTime(12, 0)).trailing)
    }
}
