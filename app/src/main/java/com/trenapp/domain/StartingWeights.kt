package com.trenapp.domain

import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import kotlin.math.floor

/**
 * Ориентир рабочего веса для первой тренировки, когда истории ещё нет.
 * Доли от веса тела — для мужчины со средним опытом на 8–10 повторов с запасом 2–3 повтора.
 * Для гантелей — вес одной гантели. В тренажёрах и блоках веса у разных моделей
 * несравнимы, поэтому для них ориентира нет.
 */
object StartingWeights {
    private val ratio = mapOf(
        "barbell_bench_press" to 0.6,
        "incline_barbell_press" to 0.5,
        "close_grip_bench_press" to 0.5,
        "dumbbell_bench_press" to 0.22,
        "incline_dumbbell_press" to 0.18,
        "dumbbell_fly" to 0.08,
        "deadlift" to 0.9,
        "barbell_row" to 0.5,
        "dumbbell_row" to 0.25,
        "dumbbell_shrug" to 0.3,
        "barbell_back_squat" to 0.7,
        "front_squat" to 0.55,
        "goblet_squat" to 0.2,
        "romanian_deadlift" to 0.6,
        "dumbbell_romanian_deadlift" to 0.2,
        "bulgarian_split_squat" to 0.1,
        "walking_lunge" to 0.1,
        "hip_thrust" to 0.8,
        "overhead_press" to 0.35,
        "seated_dumbbell_press" to 0.15,
        "lateral_raise" to 0.06,
        "rear_delt_fly" to 0.05,
        "barbell_curl" to 0.25,
        "dumbbell_curl" to 0.1,
        "hammer_curl" to 0.11,
        "preacher_curl" to 0.2,
        "incline_dumbbell_curl" to 0.08,
        "overhead_dumbbell_extension" to 0.15,
        "skull_crusher" to 0.2,
    )

    private val lowerBody = setOf(
        "deadlift", "barbell_back_squat", "front_squat", "goblet_squat", "romanian_deadlift", "dumbbell_romanian_deadlift",
        "bulgarian_split_squat", "walking_lunge", "hip_thrust",
    )

    fun estimate(e: Exercise, profile: UserProfile, repsMin: Int, repsMax: Int): Double? {
        val kg = guess(e, profile, repsMin, repsMax) ?: return null
        val step = e.weightStep.takeIf { it > 0 } ?: 2.5
        val minimum = minimum(e.equipment)
        // Даже пустой гриф тяжеловат: ориентира «по вашему весу» нет, человек подберёт вес сам.
        if (kg < minimum * BAR) return null
        // Округляем вниз: начинать легче безопаснее.
        return (floor(kg / step) * step).coerceAtLeast(minimum)
    }

    /** Пустой гриф заметно тяжелее ориентира: 8–10 чистых повторов с ним не выйдет. Нет ориентира — нет и мнения. */
    fun barTooHeavy(e: Exercise, profile: UserProfile): Boolean {
        val bar = minimum(e.equipment)
        return bar > 1 && (guess(e, profile, 8, 10) ?: return false) < bar * BAR
    }

    private const val BAR = 0.8

    private fun guess(e: Exercise, profile: UserProfile, repsMin: Int, repsMax: Int): Double? {
        val r = ratio[e.id] ?: return null
        var kg = profile.weightKg * r
        kg *= when (profile.experience) {
            Experience.BEGINNER -> 0.6
            Experience.INTERMEDIATE -> 1.0
            Experience.ADVANCED -> 1.25
        }
        if (profile.sex == Sex.FEMALE) kg *= if (e.id in lowerBody) 0.75 else 0.55
        kg *= when (profile.trainingBreak) {
            TrainingBreak.NONE -> 1.0
            TrainingBreak.SHORT -> 0.85
            TrainingBreak.LONG -> 0.75
        }
        // Доли заданы для 8–10 повторов: на тяжёлые подходы чуть больше, на многоповторные меньше.
        kg *= when {
            repsMax <= 6 -> 1.1
            repsMin >= 12 -> 0.85
            else -> 1.0
        }
        return kg
    }

    /** Легче снаряда не бывает: пустой гриф. */
    fun minimum(equipment: Equipment): Double = when (equipment) {
        Equipment.BARBELL -> 20.0
        Equipment.EZ_BAR -> 10.0
        else -> 1.0
    }

    /** Гантели и гири: вес одного снаряда. */
    fun perHand(e: Exercise): Boolean = e.equipment == Equipment.DUMBBELL || e.equipment == Equipment.KETTLEBELL
}
