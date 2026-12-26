package com.trenapp.domain

import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.WorkoutExercise
import com.trenapp.ui.screens.nutrition.portionLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutFeaturesTest {

    private fun ex(
        id: String,
        equipment: Equipment = Equipment.BARBELL,
        mechanic: Mechanic = Mechanic.COMPOUND,
        track: TrackType = TrackType.WEIGHT_REPS,
        step: Double = 2.5,
    ) = Exercise(
        id, id, BodyPart.CHEST, listOf(Muscle.CHEST), emptyList(), equipment, mechanic, Level.BEGINNER,
        track, 8, 12, step, emptyList(), emptyList(), emptyList(), isCustom = false,
    )

    private val man = UserProfile(sex = Sex.MALE, weightKg = 80.0, experience = Experience.INTERMEDIATE)

    @Test
    fun startingWeightFollowsBodyWeightAndExperience() {
        val bench = ex("barbell_bench_press")
        assertEquals(47.5, StartingWeights.estimate(bench, man, 8, 12)!!, 0.001) // 80 × 0,6 = 48 → вниз до шага
        val beginner = StartingWeights.estimate(bench, man.copy(experience = Experience.BEGINNER), 8, 12)!!
        assertTrue(beginner < 47.5)
        val woman = StartingWeights.estimate(bench, man.copy(sex = Sex.FEMALE, weightKg = 60.0), 8, 12)!!
        assertTrue(woman >= 20.0) // не меньше пустого грифа
        val afterBreak = StartingWeights.estimate(bench, man.copy(trainingBreak = TrainingBreak.LONG), 8, 12)!!
        assertTrue(afterBreak < 47.5)
        // Тренажёры и неизвестные упражнения — без ориентира.
        assertNull(StartingWeights.estimate(ex("leg_press", Equipment.MACHINE), man, 8, 12))
    }

    @Test
    fun firstTimeSuggestionUsesEstimate() {
        val s = Progression.suggest(ex("barbell_bench_press"), 3, 8, 12, emptyList(), reentry = false, start = 47.5)
        assertEquals(47.5, s.weight!!, 0.001)
        assertTrue(s.message.contains("47,5"))
    }

    @Test
    fun warmupRampStaysBelowWorkWeight() {
        val ramp = Warmup.ramp(ex("barbell_back_squat"), 100.0, firstForMuscles = true)
        assertTrue(ramp.size >= 3)
        assertEquals(20.0, ramp.first().weight, 0.001) // пустой гриф
        assertTrue(ramp.all { it.weight < 100.0 })
        assertTrue(ramp.zipWithNext().all { (a, b) -> a.weight < b.weight })
        // Второе упражнение на те же мышцы — один лёгкий подход.
        assertEquals(1, Warmup.ramp(ex("incline_barbell_press"), 80.0, firstForMuscles = false).size)
        // Изоляция и лёгкие веса — без подводящих.
        assertTrue(Warmup.ramp(ex("curl", mechanic = Mechanic.ISOLATION), 40.0, true).isEmpty())
        assertTrue(Warmup.ramp(ex("barbell_bench_press"), 25.0, true).isEmpty())
    }

    @Test
    fun nextWorkoutDate() {
        val mon = LocalDate.of(2026, 12, 14)
        // Никогда не тренировался — сегодня.
        assertEquals(mon, Schedule.nextDate(emptyList(), 3, mon))
        // 3 раза в неделю: через день.
        assertEquals(mon.plusDays(2), Schedule.nextDate(listOf(mon), 3, mon))
        // 4 раза: на следующий день, но не третий день подряд.
        assertEquals(mon.plusDays(1), Schedule.nextDate(listOf(mon), 4, mon))
        assertEquals(mon.plusDays(2), Schedule.nextDate(listOf(mon, mon.minusDays(1)), 4, mon))
        // Неделя уже выполнена — следующая в понедельник.
        val thu = mon.plusDays(3)
        assertEquals(mon.plusWeeks(1), Schedule.nextDate(listOf(mon, mon.plusDays(2), thu), 3, thu))
        // Давно не тренировался — сегодня.
        // Две тренировки в один день закрывают неделю так же, как в разные.
        assertEquals(mon.plusWeeks(1), Schedule.nextDate(listOf(mon, mon, mon.plusDays(2)), 3, thu))
        assertEquals(thu, Schedule.nextDate(listOf(mon.minusDays(20)), 3, thu))
        assertEquals("завтра", Schedule.label(mon.plusDays(1), mon))
        assertEquals("послезавтра", Schedule.label(mon.plusDays(2), mon))
        assertEquals("в пятницу", Schedule.label(mon.plusDays(4), mon))
        assertEquals("вчера", Schedule.ago(mon.minusDays(1), mon))
    }

    @Test
    fun remainingTimeShrinksAsSetsAreDone() {
        val e = ex("barbell_bench_press")
        fun sets(done: Int) = (0 until 4).map { WorkoutSetEntity(id = it.toLong(), sessionId = 1, exerciseId = e.id, exerciseOrder = 0, setIndex = it, reps = 10, isDone = it < done) }
        val before = WorkoutEstimate.remainingMs(listOf(WorkoutExercise(e, 0, sets(0), 8, 12, 90)), 0)
        val after = WorkoutEstimate.remainingMs(listOf(WorkoutExercise(e, 0, sets(3), 8, 12, 90)), 6 * 60_000L)
        assertTrue(before > after)
        assertEquals(0L, WorkoutEstimate.remainingMs(listOf(WorkoutExercise(e, 0, sets(4), 8, 12, 90)), 8 * 60_000L))
        // 4 подхода по 40 с + отдых 90 с + переход 60 с ≈ 9,7 мин.
        assertEquals(580_000L, before)
    }

    @Test
    fun remainingTimeDoesNotGrowDuringCardio() {
        val bench = ex("barbell_bench_press")
        val walk = ex("treadmill_incline_walk", Equipment.CARDIO_MACHINE, track = TrackType.CARDIO)
        val benchSets = (0 until 4).map {
            WorkoutSetEntity(id = it.toLong(), sessionId = 1, exerciseId = bench.id, exerciseOrder = 0, setIndex = it, reps = 10, isDone = true)
        }
        val walkSet = WorkoutSetEntity(id = 10, sessionId = 1, exerciseId = walk.id, exerciseOrder = 1, setIndex = 0, durationSec = 20 * 60)
        val list = listOf(WorkoutExercise(bench, 0, benchSets, 8, 12, 90), WorkoutExercise(walk, 1, listOf(walkSet), 20, 30, 0))
        // Силовая часть заняла 10 минут, потом идёт ходьба: каждую минуту остаток только уменьшается.
        val strength = 10 * 60_000L
        val left = (0..25).map { m ->
            WorkoutEstimate.remainingMs(list, strength + m * 60_000L, sinceLastDoneMs = m * 60_000L, runningSetId = 10)
        }
        left.zipWithNext().forEach { (a, b) -> assertTrue("остаток вырос: $a → $b", b <= a) }
        assertTrue(left.first() > 15 * 60_000L)
        assertTrue(left[10] < left.first() - 9 * 60_000L)
    }

    @Test
    fun programFitNoticesProfileChanges() {
        val program = ProgramEntity(
            id = 7, ruName = "", ruDescription = "", goal = Goal.RECOMP.name, level = Experience.INTERMEDIATE.name,
            daysPerWeek = 4, createdAt = 0,
        )
        val same = UserProfile(goal = Goal.RECOMP, experience = Experience.INTERMEDIATE, daysPerWeek = 4)
        assertTrue(ProgramFit.changes(program, same).isEmpty())
        assertEquals(1, ProgramFit.changes(program, same.copy(daysPerWeek = 3)).size)
        assertEquals(2, ProgramFit.changes(program, same.copy(goal = Goal.FAT_LOSS, experience = Experience.ADVANCED)).size)
        assertEquals(1, ProgramFit.changes(program, same.copy(trainingBreak = TrainingBreak.LONG)).size)
    }

    @Test
    fun portionLabels() {
        assertEquals("3 шт", portionLabel(165.0, "1 шт", 55.0))
        assertEquals("1,5 шт", portionLabel(82.5, "1 шт", 55.0))
        assertEquals("2 × стакан", portionLabel(500.0, "1 стакан", 250.0))
        assertEquals("", portionLabel(100.0, "1 шт", 55.0))
        assertEquals("", portionLabel(100.0, "", 0.0))
    }

    @Test
    fun cardioParamsDescribe() {
        val s = WorkoutSetEntity(sessionId = 1, exerciseId = "treadmill_incline_walk", exerciseOrder = 0, setIndex = 0, speedKmh = 5.5, incline = 10.0)
        assertEquals("5,5 км/ч, наклон 10%", CardioFields.describe(s, CardioFields.of("treadmill_incline_walk")))
        assertEquals("", CardioFields.describe(s.copy(speedKmh = 0.0, incline = 0.0), CardioFields.of("treadmill_incline_walk")))
    }

    @Test
    fun supplementAdviceIsPersonal() {
        val tips = SupplementAdvice.tips(man, proteinTarget = 160, avgProtein = 110.0)
        val protein = tips.first { it.kind == SupplementKind.PROTEIN }
        assertTrue(protein.title, protein.title.contains("3 порции") || protein.title.contains("2 порции"))
        assertTrue(tips.first { it.kind == SupplementKind.CAFFEINE }.title.contains("240"))
        val teen = SupplementAdvice.tips(man.copy(birthYear = LocalDate.now().year - 16), 120, null)
        assertEquals(listOf(SupplementKind.DOCTOR), teen.map { it.kind })
    }
}
