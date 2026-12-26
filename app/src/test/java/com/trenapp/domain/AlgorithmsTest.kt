package com.trenapp.domain

import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.ActivityLevel
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import kotlin.math.abs

class NutritionTest {

    private fun profile(
        sex: Sex = Sex.MALE,
        age: Int = 32,
        height: Int = 180,
        weight: Double = 85.0,
        goal: Goal = Goal.RECOMP,
        days: Int = 4,
        activity: ActivityLevel = ActivityLevel.SEDENTARY,
    ) = UserProfile(
        sex = sex,
        birthYear = LocalDate.now().year - age,
        heightCm = height,
        weightKg = weight,
        goal = goal,
        daysPerWeek = days,
        activity = activity,
    )

    @Test
    fun mifflinStJeor() {
        // 10*85 + 6,25*180 - 5*32 + 5 = 1820
        assertEquals(1820.0, NutritionCalculator.bmr(Sex.MALE, 85.0, 180, 32), 0.01)
        // 10*60 + 6,25*165 - 5*28 - 161 = 1330,25
        assertEquals(1330.25, NutritionCalculator.bmr(Sex.FEMALE, 60.0, 165, 28), 0.01)
    }

    @Test
    fun macrosAddUpToCalories() {
        for (goal in Goal.entries) for (sex in Sex.entries) for (w in listOf(45.0, 60.0, 85.0, 120.0, 160.0)) {
            val t = NutritionCalculator.targets(profile(sex = sex, weight = w, height = if (sex == Sex.MALE) 180 else 162, goal = goal, days = 2))
            val fromMacros = t.protein * 4 + t.fat * 9 + t.carbs * 4
            assertTrue("$goal $sex $w: ${t.kcal} vs $fromMacros", abs(fromMacros - t.kcal) <= 40)
            assertTrue("$goal $sex $w: carbs ${t.carbs}", t.carbs >= 50)
            assertTrue("$goal $sex $w: kcal ${t.kcal} below bmr ${t.bmr}", t.kcal >= t.bmr - 10)
        }
    }

    @Test
    fun goalsOrderCalories() {
        val base = profile()
        val kcal = Goal.entries.associateWith { NutritionCalculator.targets(base.copy(goal = it)).kcal }
        assertTrue(kcal.getValue(Goal.FAT_LOSS) < kcal.getValue(Goal.RECOMP))
        assertTrue(kcal.getValue(Goal.RECOMP) < kcal.getValue(Goal.FITNESS))
        assertTrue(kcal.getValue(Goal.FITNESS) < kcal.getValue(Goal.MUSCLE_GAIN))
    }

    @Test
    fun recompDeficitDependsOnBmi() {
        val lean = NutritionCalculator.targets(profile(weight = 68.0)) // ИМТ 21
        val heavy = NutritionCalculator.targets(profile(weight = 95.0)) // ИМТ 29,3
        assertEquals(0.95, lean.kcal.toDouble() / lean.maintenance, 0.01)
        assertEquals(0.85, heavy.kcal.toDouble() / heavy.maintenance, 0.01)
    }

    @Test
    fun proteinHasNoJumpAroundObesityLine() {
        // Раньше при ИМТ 30 белок резко падал. Теперь при росте веса он не уменьшается.
        var prev = 0
        var w = 80.0
        while (w <= 130.0) {
            val p = NutritionCalculator.targets(profile(weight = w)).protein
            assertTrue("weight $w: $p < $prev", p >= prev)
            prev = p
            w += 0.5
        }
    }
}

class ProgressionTest {

    private fun exercise(track: TrackType = TrackType.WEIGHT_REPS, step: Double = 2.5) = Exercise(
        id = "x", name = "x", bodyPart = BodyPart.CHEST, primary = listOf(Muscle.CHEST), secondary = emptyList(),
        equipment = Equipment.BARBELL, mechanic = Mechanic.COMPOUND, level = Level.BEGINNER, trackType = track,
        repsMin = 8, repsMax = 12, weightStep = step, steps = emptyList(), tips = emptyList(), mistakes = emptyList(),
        isCustom = false,
    )

    private fun sets(weight: Double, vararg reps: Int) = reps.mapIndexed { i, r ->
        WorkoutSetEntity(sessionId = 1, exerciseId = "x", exerciseOrder = 0, setIndex = i, weight = weight, reps = r, isDone = true)
    }

    @Test
    fun firstTimeHasNoWeight() {
        val s = Progression.suggest(exercise(), 3, 8, 12, emptyList(), reentry = false)
        assertNull(s.weight)
        assertEquals(listOf(8, 8, 8), s.reps)
    }

    @Test
    fun addsOneStepWhenTopReached() {
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(60.0, 12, 12, 12), reentry = false)
        assertEquals(62.5, s.weight!!, 0.001)
        assertEquals(listOf(8, 8, 8), s.reps)
    }

    @Test
    fun addsExactlyOneStepFromOddWeight() {
        // Раньше 22,5 + 5 округлялось до 30.
        val s = Progression.suggest(exercise(step = 5.0), 3, 8, 12, sets(22.5, 12, 12, 12), reentry = false)
        assertEquals(27.5, s.weight!!, 0.001)
    }

    @Test
    fun reentryStillProgressesWeight() {
        val s = Progression.suggest(exercise(), 2, 8, 12, sets(40.0, 12, 12), reentry = true)
        assertEquals(42.5, s.weight!!, 0.001)
        assertTrue(s.message.contains("без отказа"))
    }

    @Test
    fun addsRepWithinRange() {
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(60.0, 10, 9, 8), reentry = false)
        assertEquals(60.0, s.weight!!, 0.001)
        assertEquals(listOf(11, 10, 9), s.reps)
    }

    @Test
    fun stepsBackAfterSlightMiss() {
        // После прибавки до 62,5 вышло 7, 7, 6 при минимуме 8: шаг назад, а не минус 10%.
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(62.5, 7, 7, 6), reentry = false)
        assertEquals(60.0, s.weight!!, 0.001)
    }

    @Test
    fun dropsTenPercentAfterBigMiss() {
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(100.0, 4, 3, 3), reentry = false)
        assertEquals(90.0, s.weight!!, 0.001)
    }

    @Test
    fun keepsWeightWhenOnlySomeSetsMissed() {
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(60.0, 8, 7, 7), reentry = false)
        assertEquals(60.0, s.weight!!, 0.001)
    }

    @Test
    fun missingWeightIsNotProgressed() {
        // Вес не записали: нельзя предлагать 2,5 кг на штангу.
        val s = Progression.suggest(exercise(), 3, 8, 12, sets(0.0, 12, 12, 12), reentry = false)
        assertNull(s.weight)
    }

    @Test
    fun bodyweightAtTopSuggestsLoad() {
        val s = Progression.suggest(exercise(TrackType.BODYWEIGHT_REPS), 3, 8, 12, sets(0.0, 12, 12, 12), reentry = false)
        assertEquals(0.0, s.weight!!, 0.001)
        assertTrue(s.message.contains("отягощение"))
    }
}

class ProgramGeneratorTest {

    private val exercises: List<Exercise> by lazy {
        val file = listOf("src/main/assets/data/exercises.json", "app/src/main/assets/data/exercises.json")
            .map(::File).first { it.exists() }
        val items = JSONObject(file.readText()).getJSONArray("exercises")
        (0 until items.length()).map { i ->
            val o = items.getJSONObject(i)
            val reps = o.getJSONArray("reps")
            fun arr(name: String) = o.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            Exercise(
                id = o.getString("id"),
                name = o.getString("name"),
                bodyPart = BodyPart.valueOf(o.getString("bodyPart")),
                primary = arr("primary").map { Muscle.valueOf(it) },
                secondary = arr("secondary").map { Muscle.valueOf(it) },
                equipment = Equipment.valueOf(o.getString("equipment")),
                mechanic = Mechanic.valueOf(o.getString("mechanic")),
                level = Level.valueOf(o.optString("level", "BEGINNER")),
                trackType = TrackType.valueOf(o.optString("track", "WEIGHT_REPS")),
                repsMin = reps.getInt(0),
                repsMax = reps.getInt(1),
                weightStep = o.optDouble("step", 2.5),
                steps = arr("steps"),
                tips = arr("tips"),
                mistakes = arr("mistakes"),
                isCustom = false,
                cautions = arr("cautions"),
                highImpact = o.optBoolean("highImpact", false),
            )
        }
    }

    @Test
    fun everyCombinationIsComplete() {
        val byId = exercises.associateBy { it.id }
        for (goal in Goal.entries) for (exp in Experience.entries) for (days in 2..6) {
            val p = ProgramGenerator.generate(goal, exp, days, exercises)
            val expectedDays = if (days <= 2) 2 else days
            assertEquals("$goal $exp $days", expectedDays, p.days.size)
            val slots = when (exp) {
                Experience.BEGINNER -> 5
                Experience.INTERMEDIATE -> 6
                Experience.ADVANCED -> 7
            }
            for (d in p.days) {
                val strength = d.items.filter { byId.getValue(it.exerciseId).bodyPart != BodyPart.CARDIO }
                assertEquals("$goal $exp $days ${d.name}", slots, strength.size)
                assertEquals("duplicates in ${d.name}", d.items.size, d.items.map { it.exerciseId }.toSet().size)
                d.items.forEach { item ->
                    assertTrue(item.repsMin <= item.repsMax)
                    val e = byId.getValue(item.exerciseId)
                    // Интервалы считаются раундами: 5–8, у остальных 1–5 подходов.
                    val range = if (e.bodyPart == BodyPart.CARDIO && e.trackType == TrackType.TIME) 5..8 else 1..5
                    assertTrue("${e.id} ${item.sets}", item.sets in range)
                }
            }
        }
    }

    private val byId by lazy { exercises.associateBy { it.id } }

    private fun generate(goal: Goal, exp: Experience = Experience.INTERMEDIATE, days: Int = 4, limits: ConditioningLimits? = null) =
        if (limits == null) ProgramGenerator.generate(goal, exp, days, exercises)
        else ProgramGenerator.generate(goal, exp, days, exercises, limits)

    private fun intervalIds(p: GeneratedProgram) =
        p.days.flatMap { d -> d.items.map { byId.getValue(it.exerciseId) } }.filter { it.bodyPart == BodyPart.CARDIO && it.trackType == TrackType.TIME }

    @Test
    fun cardioOnlyWhereGoalNeedsIt() {
        val cardioIds = exercises.filter { it.bodyPart == BodyPart.CARDIO }.map { it.id }.toSet()
        fun cardioDays(goal: Goal, days: Int) =
            generate(goal, days = days).days.count { d -> d.items.any { it.exerciseId in cardioIds } }
        assertEquals(4, cardioDays(Goal.FAT_LOSS, 4))
        assertEquals(2, cardioDays(Goal.RECOMP, 4))
        assertEquals(2, cardioDays(Goal.RECOMP, 3))
        assertEquals(2, cardioDays(Goal.RECOMP, 2))
        assertEquals(0, cardioDays(Goal.MUSCLE_GAIN, 4))
        assertEquals(0, cardioDays(Goal.STRENGTH, 4))
    }

    @Test
    fun intervalsOnlyForCompatibleGoals() {
        for (days in 2..6) {
            assertEquals("fat loss $days", if (days <= 2) 1 else 2, intervalIds(generate(Goal.FAT_LOSS, days = days)).size)
            assertEquals("recomp $days", 1, intervalIds(generate(Goal.RECOMP, days = days)).size)
            assertEquals("fitness $days", 1, intervalIds(generate(Goal.FITNESS, days = days)).size)
            assertTrue(intervalIds(generate(Goal.MUSCLE_GAIN, days = days)).isEmpty())
            assertTrue(intervalIds(generate(Goal.STRENGTH, days = days)).isEmpty())
        }
    }

    @Test
    fun noIntervalsForBeginnersAndAfterBreak() {
        assertTrue(intervalIds(generate(Goal.FAT_LOSS, Experience.BEGINNER)).isEmpty())
        assertTrue(intervalIds(generate(Goal.FAT_LOSS, limits = ConditioningLimits(intervalsAllowed = false))).isEmpty())
        // Без интервалов снижение веса всё равно получает спокойное кардио каждый день.
        val steady = exercises.filter { it.trackType == TrackType.CARDIO }.map { it.id }.toSet()
        assertEquals(4, generate(Goal.FAT_LOSS, Experience.BEGINNER).days.count { d -> d.items.any { it.exerciseId in steady } })
    }

    @Test
    fun noJumpsWhenLowImpactOnly() {
        for (goal in Goal.entries) for (days in 2..6) {
            val p = generate(goal, days = days, limits = ConditioningLimits(lowImpactOnly = true))
            assertTrue("$goal $days", intervalIds(p).none { it.highImpact })
        }
        // Без ограничений прыжковые варианты встречаются.
        assertTrue(intervalIds(generate(Goal.FAT_LOSS, days = 3)).any { it.highImpact })
    }

    @Test
    fun limitsFollowProfile() {
        val base = com.trenapp.data.prefs.UserProfile(heightCm = 180, weightKg = 80.0, experience = Experience.INTERMEDIATE)
        assertEquals(ConditioningLimits(intervalsAllowed = true, lowImpactOnly = false), ConditioningLimits.of(base))
        assertTrue(ConditioningLimits.of(base.copy(weightKg = 100.0)).lowImpactOnly)
        assertTrue(ConditioningLimits.of(base.copy(birthYear = java.time.LocalDate.now().year - 55)).lowImpactOnly)
        assertFalse(ConditioningLimits.of(base.copy(experience = Experience.BEGINNER)).intervalsAllowed)
        assertFalse(ConditioningLimits.of(base.copy(trainingBreak = com.trenapp.data.model.TrainingBreak.SHORT)).intervalsAllowed)
    }

    @Test
    fun intervalsAreSafeAndDifferentAcrossWeek() {
        val p = generate(Goal.FAT_LOSS, Experience.ADVANCED, days = 4)
        val items = p.days.flatMap { it.items }.filter { byId.getValue(it.exerciseId).bodyPart == BodyPart.CARDIO && byId.getValue(it.exerciseId).trackType == TrackType.TIME }
        assertEquals(2, items.map { it.exerciseId }.toSet().size)
        items.forEach {
            assertEquals(8, it.sets)
            assertTrue(it.restSec >= 30)
            assertTrue(it.repsMax <= 30)
        }
        // Интервалы всегда последние в дне.
        p.days.forEach { d ->
            val idx = d.items.indexOfFirst { byId.getValue(it.exerciseId).trackType == TrackType.TIME && byId.getValue(it.exerciseId).bodyPart == BodyPart.CARDIO }
            if (idx >= 0) assertEquals(d.items.size - 1, idx)
        }
        assertTrue(p.description.contains("Интервалы"))
    }

    @Test
    fun jumpingExercisesCarryWarnings() {
        exercises.filter { it.highImpact }.forEach { assertTrue(it.id, it.cautions.isNotEmpty()) }
        exercises.filter { it.bodyPart == BodyPart.CARDIO && it.trackType == TrackType.TIME }.forEach { assertTrue(it.id, it.steps.size >= 3) }
    }

    @Test
    fun durationIsRealistic() {
        val cardioIds = exercises.filter { it.trackType == TrackType.CARDIO }.map { it.id }.toSet()
        val timedIds = exercises.filter { it.trackType == TrackType.TIME }.map { it.id }.toSet()
        for (goal in Goal.entries) for (exp in Experience.entries) {
            ProgramGenerator.generate(goal, exp, 4, exercises).days.forEach { d ->
                val min = ProgramGenerator.estimateMinutes(d.items, cardioIds, timedIds)
                assertTrue("$goal $exp ${d.name}: $min min", min in 30..110)
            }
        }
    }
}

class WeightTrendTest {
    private fun pts(vararg kg: Double) = kg.mapIndexed { i, v -> WeighIn(i.toLong() * 2, v) }

    @Test
    fun slopeIsKgPerWeek() {
        // −0,1 кг каждые 2 дня = −0,35 кг в неделю.
        val p = pts(*DoubleArray(10) { 90.0 - it * 0.1 })
        assertEquals(-0.35, WeightTrend.kgPerWeek(p)!!, 0.001)
    }

    @Test
    fun needsAWeekOfData() {
        assertNull(WeightTrend.kgPerWeek(pts(90.0, 89.8, 89.5)))
        assertNull(WeightTrend.kgPerWeek(pts(90.0, 89.0)))
    }

    @Test
    fun smoothingAveragesLastSevenDays() {
        val s = WeightTrend.smoothed(listOf(WeighIn(0, 90.0), WeighIn(3, 91.0), WeighIn(6, 89.0), WeighIn(10, 88.0)))
        assertEquals(90.0, s[2].kg, 0.001)
        assertEquals(88.5, s[3].kg, 0.001)
    }

    @Test
    fun verdictMatchesGoal() {
        assertEquals(PaceVerdict.Status.ON_TRACK, WeightTrend.verdict(Goal.FAT_LOSS, 90.0, -0.6).status)
        assertEquals(PaceVerdict.Status.ABOVE, WeightTrend.verdict(Goal.FAT_LOSS, 90.0, -0.1).status)
        assertEquals(PaceVerdict.Status.BELOW, WeightTrend.verdict(Goal.FAT_LOSS, 90.0, -1.5).status)
        assertEquals(PaceVerdict.Status.BELOW, WeightTrend.verdict(Goal.MUSCLE_GAIN, 80.0, 0.0).status)
        assertEquals(PaceVerdict.Status.ON_TRACK, WeightTrend.verdict(Goal.MUSCLE_GAIN, 80.0, 0.3).status)
        assertEquals(PaceVerdict.Status.ON_TRACK, WeightTrend.verdict(Goal.FITNESS, 80.0, 0.0).status)
    }
}
