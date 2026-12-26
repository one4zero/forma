package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BodyTest {
    private fun who(sex: Sex = Sex.MALE, age: Int = 30, cm: Int = 178, kg: Double = 80.0, goal: Goal = Goal.RECOMP) =
        UserProfile(sex = sex, birthYear = LocalDate.now().year - age, heightCm = cm, weightKg = kg, goal = goal)

    @Test
    fun `талия к росту не округляется вверх`() {
        listOf(71.1 to 39, 71.2 to 40, 88.9 to 49, 89.0 to 50, 106.7 to 59, 106.8 to 60).forEach { (waist, want) ->
            assertEquals("$waist", want, BodyAssessor.ratio100(waist, 178))
        }
        // В дробных числах 62,4 / 156 чуть меньше 0,4.
        assertEquals(40, BodyAssessor.ratio100(62.4, 156))
    }

    @Test
    fun `имт как на экране`() {
        listOf(Triple(178, 79.0, 24.9), Triple(178, 79.1, 25.0), Triple(170, 53.4, 18.5), Triple(180, 97.1, 30.0)).forEach { (cm, kg, want) ->
            assertEquals("$cm, $kg", want, Bmi.shown(kg, cm), 1e-9)
        }
    }

    @Test
    fun `вес для роста не спорит со своим имт`() {
        for (cm in 120..230) {
            val w = Bmi.weights(cm)
            assertTrue("$cm", Bmi.shown(w.first.toDouble(), cm) >= 18.5 && Bmi.shown(w.last.toDouble(), cm) < 25)
            assertTrue("$cm", Bmi.shown(w.first - 1.0, cm) < 18.5 && Bmi.shown(w.last + 1.0, cm) >= 25)
        }
        assertEquals(48..63, Bmi.weights(160))
    }

    @Test
    fun `жир по талии и весу`() {
        assertEquals(20.811, BodyAssessor.fat(Sex.MALE, 80.0, 88.0)!!, 0.001)
        assertEquals(27.800, BodyAssessor.fat(Sex.FEMALE, 62.0, 78.0)!!, 0.001)
        assertEquals(15.275, BodyAssessor.fat(Sex.MALE, 95.0, 86.0)!!, 0.001)
        assertNull(BodyAssessor.fat(Sex.MALE, 90.0, 65.0))
        assertNull(BodyAssessor.fat(Sex.FEMALE, 90.0, 45.0))
    }

    @Test
    fun `оценка с талией и без`() {
        val none = BodyAssessor.assess(who(), null)
        assertEquals("Вес выше среднего для вашего роста", none.title)
        assertEquals(25.2, none.bmi!!, 1e-9)
        assertEquals("без талии вес цветом не осуждаем", BodyAssessment.Tone.FINE, none.bmiTone)
        assertNull(none.fat)
        val waist = BodyAssessor.assess(who(), 86.0)
        assertEquals("Талия меньше половины роста", waist.title)
        assertEquals(48, waist.ratio100)
        assertEquals(14..24, waist.fat)
        assertEquals(61..69, waist.lean)
        assertEquals("Талия около половины роста", BodyAssessor.assess(who(), 89.0).title)
        val big = BodyAssessor.assess(who(kg = 92.0), 97.0)
        assertEquals("Талия больше половины роста", big.title)
        assertEquals(BodyAssessment.Tone.MORE, big.ratioTone)
        assertEquals(BodyAssessment.Tone.MORE, big.bmiTone)
        assertEquals("Вес обычный, талия больше половины роста", BodyAssessor.assess(who(kg = 72.0), 95.0).title)
        assertEquals("Талия заметно больше половины роста", BodyAssessor.assess(who(kg = 105.0), 110.0).title)
    }

    @Test
    fun `семнадцатилетний не взрослеет первого января`() {
        val typed = LocalDate.of(2026, 12, 26)
        val p = UserProfile(birthYear = 2009, bornBy = typed.minusYears(17).toEpochDay().toInt())
        assertEquals(17, p.ageOn(typed))
        assertEquals("новый год ещё не день рождения", 17, p.ageOn(LocalDate.of(2027, 1, 1)))
        assertEquals(17, p.ageOn(LocalDate.of(2027, 12, 25)))
        assertEquals(18, p.ageOn(LocalDate.of(2027, 12, 26)))
        assertEquals("год поменяли в старой версии", 27, p.copy(birthYear = 2000).ageOn(LocalDate.of(2027, 1, 1)))
        assertEquals("взрослым хватает года", 30, UserProfile(birthYear = 1997).ageOn(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `до 18 лет обмен считаем по подростковой формуле`() {
        // Henry 2005, 10–18 лет, вес и рост.
        assertEquals(1778.5, NutritionCalculator.bmr(Sex.MALE, 65.0, 175, 16), 0.1)
        assertEquals(1389.9, NutritionCalculator.bmr(Sex.FEMALE, 55.0, 165, 17), 0.1)
        assertEquals("с 18 лет Миффлин", 10 * 65.0 + 6.25 * 175 - 5 * 18 + 5, NutritionCalculator.bmr(Sex.MALE, 65.0, 175, 18), 1e-9)
        val teen = who(age = 16, cm = 175, kg = 65.0, goal = Goal.FAT_LOSS)
        NutritionCalculator.targets(teen).let { assertEquals(it.maintenance, it.kcal) }
    }

    @Test
    fun `крайние случаи`() {
        val teen = BodyAssessor.assess(who(age = 16), 80.0)
        assertNull(teen.bmi); assertNull(teen.fat); assertNull(teen.ratio100)
        assertEquals("Вес ниже обычного для вашего роста", BodyAssessor.assess(who(kg = 55.0), 70.0).title)
        val heavy = BodyAssessor.assess(who(kg = 125.0), 120.0)
        assertEquals("Вес заметно выше обычного для вашего роста", heavy.title)
        assertNull(heavy.fat)
        assertEquals(67, heavy.ratio100)
        assertEquals("Худеть не стоит", BodyAssessor.assess(who(age = 70, kg = 68.0), 84.0).title)
        assertNull(BodyAssessor.assess(who(age = 70), 84.0).weights)
        // Ни один рост, вес и обхват из анкеты ничего не роняет.
        for (cm in 120..230 step 5) for (kg in 30..250 step 10) for (w in listOf(null, 40.0, 90.0, 200.0)) for (age in listOf(10, 18, 40, 65, 100)) {
            Sex.entries.forEach { assertTrue(BodyAssessor.assess(who(it, age, cm, kg.toDouble()), w).title.isNotEmpty()) }
        }
    }

    @Test
    fun `подростку и слишком лёгкому дефицит не считаем`() {
        val teen = who(age = 16, goal = Goal.FAT_LOSS)
        assertEquals(NoDeficit.TEEN, NutritionCalculator.noDeficit(teen))
        assertEquals(NutritionCalculator.targets(teen).maintenance, NutritionCalculator.targets(teen).kcal)
        val light = who(kg = 55.0, goal = Goal.FAT_LOSS)
        assertEquals(NoDeficit.LIGHT, NutritionCalculator.noDeficit(light))
        assertEquals(NutritionCalculator.targets(light).maintenance, NutritionCalculator.targets(light).kcal)
        assertNull(NutritionCalculator.noDeficit(who(age = 16, goal = Goal.MUSCLE_GAIN)))
        assertNull(NutritionCalculator.noDeficit(who(goal = Goal.FAT_LOSS)))
        val old = who(age = 70, kg = 68.0, goal = Goal.FAT_LOSS)
        assertEquals(NoDeficit.OLDER, NutritionCalculator.noDeficit(old))
        assertEquals(NutritionCalculator.targets(old).maintenance, NutritionCalculator.targets(old).kcal)
        assertNull(NutritionCalculator.fragile(who(age = 70, kg = 80.0)))
        // Лёгкому с любой целью не советуем есть меньше, когда вес растёт.
        val fit = who(kg = 55.0, goal = Goal.FITNESS)
        val grows = WeightTrend.verdict(Goal.FITNESS, 55.0, 0.2)
        assertEquals("Вес растёт, сейчас это на пользу.", WeightTrend.advice(NutritionCalculator.keepWeight(fit, grows)!!, grows))
        assertNull(NutritionCalculator.keepWeight(fit, WeightTrend.verdict(Goal.FITNESS, 55.0, -0.3)))
        assertNull(NutritionCalculator.keepWeight(who(goal = Goal.FITNESS), WeightTrend.verdict(Goal.FITNESS, 80.0, 0.5)))
        assertTrue(NutritionCalculator.targets(who(goal = Goal.FAT_LOSS)).let { it.kcal < it.maintenance })
        assertTrue(ProfileAdvice.forProfile(light, NutritionCalculator.targets(light)).none { "ефицит" in it.title })
    }

    @Test
    fun `ввод`() {
        assertEquals(88.5, MeasureInput.parse(BodySite.WAIST, "88,5")!!, 0.0)
        assertEquals(88.5, MeasureInput.parse(BodySite.WAIST, " 88.46 ")!!, 0.0)
        listOf("", "8,,5", ",", "8", "888").forEach { assertNull(it, MeasureInput.parse(BodySite.WAIST, it)) }
        assertTrue(MeasureInput.odd(72.0, 82.0))
        assertFalse(MeasureInput.odd(78.0, 82.0))
        assertFalse(MeasureInput.odd(78.0, null))
    }

    private fun day(day: Long, vararg cm: Pair<BodySite, Double>) = BodyMeasure(day, cm.toMap())
    private fun weigh(vararg w: Pair<Long, Double>) = w.map { WeighIn(it.first, it.second) }

    @Test
    fun `изменение считается от замера месячной давности`() {
        val list = listOf(day(100, BodySite.WAIST to 92.0), day(130, BodySite.WAIST to 90.0, BodySite.ARM to 36.0), day(150, BodySite.WAIST to 88.0))
        val c = BodyChange.of(list, BodySite.WAIST)!!
        assertEquals(100L, c.from)
        assertEquals(-4.0, c.diff, 0.0)
        assertTrue(c.real)
        assertNull("один замер сравнить не с чем", BodyChange.of(list, BodySite.ARM))
        assertEquals("месяца ещё нет: от первого", 130L, BodyChange.of(list.drop(1), BodySite.WAIST)!!.from)
        assertNull("за три недели вывода нет", BodyChange.conclusion(list.drop(1), emptyList(), 150))
        assertEquals(4.0, BodyChange.waistDown(list, 150)!!, 0.0)
        assertNull("старый замер о сегодня не говорит", BodyChange.waistDown(list, 200))
        // Весы судим за последний месяц, поэтому и талия нужна свежая, а не годовой давности.
        assertNull(BodyChange.waistDown(list, 172))
        assertEquals(4.0, BodyChange.waistDown(list, 171)!!, 0.0)
        assertNull(BodyChange.waistDown(listOf(day(0, BodySite.WAIST to 96.0), day(300, BodySite.WAIST to 92.0)), 300))
        assertEquals(mapOf(BodySite.WAIST to 88.0, BodySite.ARM to 36.0), list.latest())
    }

    @Test
    fun `вывод связывает ленту и вес`() {
        fun say(waist: Double, arm: Double, vararg w: Pair<Long, Double>) = BodyChange.conclusion(
            listOf(day(100, BodySite.WAIST to 90.0, BodySite.ARM to 36.0), day(142, BodySite.WAIST to waist, BodySite.ARM to arm)), weigh(*w), 142,
        )!!
        val steady = arrayOf(98L to 80.0, 101L to 80.2, 140L to 80.1, 142L to 80.0)
        val down = arrayOf(98L to 80.0, 101L to 80.0, 140L to 77.0, 142L to 77.0)
        val crash = arrayOf(98L to 80.0, 101L to 80.0, 140L to 72.0, 142L to 72.0)
        val up = arrayOf(98L to 80.0, 101L to 80.0, 140L to 82.0, 142L to 82.0)
        assertEquals("Талия меньше на 4\u00A0см за\u00A06\u00A0недель.", say(86.0, 36.0))
        assertTrue(say(86.0, 36.0, *steady).startsWith("Вес прежний, а талия меньше на 4"))
        assertTrue(say(86.0, 36.0, *down).startsWith("Уходят и вес, и талия"))
        assertTrue(say(86.0, 34.0, *crash).contains("слишком быстро"))
        assertTrue(say(86.0, 36.0, *up).startsWith("Вес прибавился, а талия"))
        assertTrue(say(94.0, 36.0, *steady).contains("при том же весе"))
        assertTrue(say(94.0, 37.0, *up).startsWith("Больше стали и рука, и талия"))
        assertTrue(say(94.0, 36.0, *up).startsWith("Прибавились и вес, и талия"))
        assertTrue(say(94.0, 36.0, *down).startsWith("Вес ушёл, а талия больше"))
        assertEquals("Рука больше на 1\u00A0см за\u00A06\u00A0недель, талия прежняя. Похоже, растут мышцы.", say(90.5, 37.0))
        assertTrue(say(90.5, 36.2).startsWith("Заметных изменений"))
        assertTrue(say(89.0, 36.0, *down).startsWith("Вес снизился. Талия меняется медленнее"))
        assertNull(BodyChange.conclusion(emptyList(), emptyList(), 142))
        // Быстрое похудение не хвалим, даже если меряют одну талию, а слишком лёгкого человека — никогда.
        val only = listOf(day(100, BodySite.WAIST to 90.0), day(142, BodySite.WAIST to 86.0))
        assertTrue(BodyChange.conclusion(only, weigh(*crash), 142)!!.contains("Это быстро"))
        assertTrue(BodyChange.conclusion(only, weigh(*down), 142, keepWeight = true)!!.endsWith("Сейчас это не на пользу."))
        // У руки свой срок, а не срок талии.
        val rare = listOf(0L, 14L, 28L, 42L).map { day(it, BodySite.WAIST to 90.0) } + day(56, BodySite.WAIST to 90.0, BodySite.ARM to 39.0)
        assertEquals(
            "Рука больше на 1\u00A0см за\u00A08\u00A0недель, талия прежняя. Похоже, растут мышцы.",
            BodyChange.conclusion(listOf(day(0, BodySite.WAIST to 90.0, BodySite.ARM to 38.0)) + rare.drop(1), emptyList(), 56),
        )
    }

    @Test
    fun `талия отменяет совет есть меньше`() {
        val slow = WeightTrend.verdict(Goal.FAT_LOSS, 80.0, 0.0)
        assertTrue("Уберите" in WeightTrend.advice(Goal.FAT_LOSS, slow))
        assertEquals("Вес держится, а талия меньше на 3,5\u00A0см. План работает, менять ничего не нужно.", WeightTrend.advice(Goal.FAT_LOSS, slow, 3.5))
        assertEquals("Вес держится, а талия меньше на 3,5\u00A0см", WeightTrend.note(Goal.FAT_LOSS, slow, 0.0, 3.5))
        val fast = WeightTrend.verdict(Goal.FAT_LOSS, 80.0, -1.5)
        assertEquals("слишком быстро — это другое", WeightTrend.advice(Goal.FAT_LOSS, fast), WeightTrend.advice(Goal.FAT_LOSS, fast, 5.0))
        val grow = WeightTrend.verdict(Goal.MUSCLE_GAIN, 80.0, 1.0)
        assertEquals(WeightTrend.advice(Goal.MUSCLE_GAIN, grow), WeightTrend.advice(Goal.MUSCLE_GAIN, grow, 5.0))
        NoDeficit.entries.forEach { why ->
            listOf(-1.0, 0.0, 1.0).forEach { assertFalse("берите" in WeightTrend.advice(why, WeightTrend.verdict(Goal.FITNESS, 55.0, it))) }
        }
        assertEquals("Вес держится", WeightTrend.note(NoDeficit.TEEN, slow, 0.0))
        // Темп и изменение за месяц спорят: ни «растёт», ни «падает».
        val up = WeightTrend.verdict(Goal.FAT_LOSS, 80.0, 0.15)
        assertEquals("Вес колеблется, а талия меньше на 3\u00A0см", WeightTrend.note(Goal.FAT_LOSS, up, -0.1, 3.0))
        assertEquals("Вес колеблется, темп пока неясен", WeightTrend.note(NoDeficit.LIGHT, WeightTrend.verdict(Goal.FITNESS, 55.0, -0.12), 0.2))
    }
}
