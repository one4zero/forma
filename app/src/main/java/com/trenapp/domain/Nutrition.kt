package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import kotlin.math.roundToInt

data class NutritionTargets(
    val bmr: Int,
    val maintenance: Int,
    val kcal: Int,
    val protein: Int,
    val fat: Int,
    val carbs: Int,
    val waterMl: Int,
    /** Клетчатка, г: 14 г на каждые 1000 ккал, но не меньше 25 и не больше 38 г. */
    val fiber: Int = 25,
)

/**
 * Норма калорий и БЖУ.
 * Базовый обмен считается по формуле Миффлина — Сан Жеора, до 18 лет по уравнению Henry (2005) для 10–18 лет:
 * Миффлин выведен на взрослых и растущему человеку занижает норму. К коэффициенту бытовой
 * активности добавляется 0,04 за каждую тренировку в неделю. Затем применяется
 * поправка на цель.
 */
object NutritionCalculator {

    fun bmr(sex: Sex, weightKg: Double, heightCm: Int, age: Int): Double {
        if (age < BodyAssessor.ADULT) {
            val m = heightCm / 100.0
            return if (sex == Sex.MALE) 15.6 * weightKg + 266 * m + 299 else 9.4 * weightKg + 249 * m + 462
        }
        val base = 10 * weightKg + 6.25 * heightCm - 5 * age
        return if (sex == Sex.MALE) base + 5 else base - 161
    }

    fun targets(p: UserProfile): NutritionTargets {
        val goal = safeGoal(p)
        val bmr = bmr(p.sex, p.weightKg, p.heightCm, p.age)
        val factor = p.activity.factor + 0.04 * p.daysPerWeek
        val maintenance = bmr * factor
        val heightM = p.heightCm / 100.0
        val bmi = Bmi.of(p.weightKg, p.heightCm)
        // Ниже базового обмена норму не опускаем: это уже слишком жёсткий дефицит.
        val kcal = (maintenance * goalMultiplier(goal, bmi)).coerceAtLeast(bmr)

        // Белок и жиры считаем от веса, но при ИМТ выше 27 — от веса, соответствующего ИМТ 27:
        // лишний жир не требует белка. Граница плавная, без скачка нормы.
        val refWeight = if (bmi > 27) 27 * heightM * heightM else p.weightKg

        val protein = refWeight * proteinPerKg(goal)
        var fat = refWeight * if (goal == Goal.FAT_LOSS || goal == Goal.RECOMP) 0.8 else 0.9
        var carbs = (kcal - protein * 4 - fat * 9) / 4
        if (carbs < MIN_CARBS) {
            // Мало калорий на углеводы: сначала уменьшаем жиры, но не ниже 0,6 г на кг.
            fat = ((kcal - protein * 4 - MIN_CARBS * 4) / 9).coerceAtLeast(refWeight * 0.6)
            carbs = ((kcal - protein * 4 - fat * 9) / 4).coerceAtLeast(MIN_CARBS)
        }

        return NutritionTargets(
            bmr = bmr.roundToInt(),
            maintenance = round10(maintenance),
            kcal = round10(kcal),
            protein = protein.roundToInt(),
            fat = fat.roundToInt(),
            carbs = carbs.roundToInt(),
            waterMl = (((p.weightKg * 33) / 50).roundToInt() * 50).coerceAtMost(MAX_WATER),
            fiber = fiberFor(kcal),
        )
    }

    /** Почему норма считается без дефицита, хотя цель — худеть; null — цель считаем как есть. */
    fun noDeficit(p: UserProfile): NoDeficit? = if (p.goal == Goal.FAT_LOSS || p.goal == Goal.RECOMP) fragile(p) else null

    /** Почему этому человеку худеть не на пользу, какой бы ни была цель. */
    fun fragile(p: UserProfile): NoDeficit? {
        val bmi = Bmi.shown(p.weightKg, p.heightCm)
        return when {
            p.age < BodyAssessor.ADULT -> NoDeficit.TEEN
            bmi < Bmi.LOW -> NoDeficit.LIGHT
            p.age >= BodyAssessor.OLDER && bmi < BodyAssessor.OLDER_LEAN -> NoDeficit.OLDER
            else -> null
        }
    }

    /** Почему по темпу веса [v] нельзя советовать есть меньше; null — советуем по цели. */
    fun keepWeight(p: UserProfile, v: PaceVerdict): NoDeficit? =
        noDeficit(p) ?: if (v.status == PaceVerdict.Status.ABOVE) fragile(p) else null

    /** Цель для калорий: растущему и слишком лёгкому человеку дефицит вреден, для них норма держит вес. */
    fun safeGoal(p: UserProfile): Goal = if (noDeficit(p) == null) p.goal else Goal.FITNESS

    /**
     * Поправка на цель. Для рельефа дефицит зависит от ИМТ: при лишнем весе жира есть что
     * убирать, и дефицит больше; у худощавых он минимальный, иначе мышцам не из чего расти.
     */
    fun goalMultiplier(goal: Goal, bmi: Double = 24.0): Double = when (goal) {
        Goal.MUSCLE_GAIN -> 1.10
        Goal.RECOMP -> when {
            bmi >= 27 -> 0.85
            bmi < 22 -> 0.95
            else -> 0.90
        }
        Goal.FAT_LOSS -> 0.80
        Goal.STRENGTH -> 1.05
        Goal.FITNESS -> 1.0
    }

    private fun proteinPerKg(goal: Goal): Double = when (goal) {
        Goal.MUSCLE_GAIN -> 1.8
        Goal.RECOMP -> 2.2
        Goal.FAT_LOSS -> 2.2
        Goal.STRENGTH -> 1.8
        Goal.FITNESS -> 1.6
    }

    /**
     * Клетчатка: 14 г на 1000 ккал (рекомендация Института медицины США), в пределах 25–38 г.
     * Нижняя граница совпадает с минимумом ВОЗ.
     */
    fun fiberFor(kcal: Double): Int = (kcal / 1000 * 14).roundToInt().coerceIn(25, 38)

    private const val MIN_CARBS = 50.0

    /** Воду считаем по весу, но при большом весе столько пить уже не нужно, мл. */
    private const val MAX_WATER = 4000

    private fun round10(v: Double): Int = (v / 10).roundToInt() * 10
}
