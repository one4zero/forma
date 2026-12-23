package com.trenapp.domain

import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise

enum class StrengthLevel(val title: String) {
    BEGINNER("Новичок"),
    NOVICE("Любитель"),
    INTERMEDIATE("Средний"),
    ADVANCED("Продвинутый"),
    ELITE("Элита"),
}

/**
 * Уровень силы в упражнении.
 * @param value сейчас: расчётный максимум в кг или повторы
 * @param level null — до «Новичка» ещё чуть-чуть
 * @param next сколько нужно для следующего уровня; null — выше некуда
 * @param from откуда считать шкалу до следующего уровня
 */
data class StrengthStanding(
    val value: Double,
    val level: StrengthLevel?,
    val nextLevel: StrengthLevel?,
    val next: Double?,
    val from: Double,
    val reps: Boolean,
) {
    val fraction: Float get() = if (next == null || next <= from) 1f else ((value - from) / (next - from)).toFloat().coerceIn(0f, 1f)
}

/**
 * Уровни по отношению расчётного максимума к весу тела. Нормативы — таблицы strengthlevel.com
 * «Bodyweight Ratio» (декабрь 2026); для гантелей — вес одной. Подтягивания — по повторам.
 */
object StrengthLevels {
    private class Norm(val male: List<Double>, val female: List<Double>)

    private fun norm(vararg v: Double) = Norm(v.take(5), v.drop(5))

    private val ratios = mapOf(
        "barbell_bench_press" to norm(0.5, 1.0, 1.25, 1.5, 2.0, 0.3, 0.5, 0.75, 1.1, 1.45),
        "incline_barbell_press" to norm(0.5, 0.75, 1.0, 1.5, 1.75, 0.25, 0.4, 0.65, 0.95, 1.25),
        "dumbbell_bench_press" to norm(0.2, 0.35, 0.5, 0.7, 0.9, 0.1, 0.2, 0.3, 0.45, 0.6),
        "incline_dumbbell_press" to norm(0.25, 0.35, 0.5, 0.65, 0.85, 0.1, 0.2, 0.3, 0.45, 0.55),
        "barbell_back_squat" to norm(0.75, 1.25, 1.75, 2.25, 2.75, 0.5, 0.75, 1.25, 1.75, 2.25),
        "front_squat" to norm(0.75, 1.0, 1.25, 1.75, 2.25, 0.5, 0.75, 1.0, 1.25, 1.5),
        "deadlift" to norm(1.0, 1.5, 2.0, 2.5, 3.25, 0.75, 1.0, 1.5, 2.0, 2.5),
        "romanian_deadlift" to norm(0.75, 1.0, 1.5, 2.0, 2.75, 0.5, 0.75, 1.0, 1.5, 2.0),
        "hip_thrust" to norm(0.5, 1.25, 1.75, 2.75, 3.75, 0.5, 1.0, 1.75, 2.5, 3.25),
        "barbell_row" to norm(0.5, 0.75, 1.0, 1.5, 1.75, 0.3, 0.45, 0.7, 0.95, 1.25),
        "dumbbell_row" to norm(0.2, 0.35, 0.55, 0.75, 1.0, 0.15, 0.25, 0.35, 0.45, 0.6),
        "overhead_press" to norm(0.35, 0.55, 0.8, 1.05, 1.35, 0.2, 0.35, 0.5, 0.7, 0.95),
        "seated_dumbbell_press" to norm(0.15, 0.25, 0.4, 0.55, 0.7, 0.1, 0.15, 0.25, 0.35, 0.45),
        "barbell_curl" to norm(0.25, 0.4, 0.6, 0.8, 1.05, 0.1, 0.25, 0.4, 0.55, 0.75),
        "dumbbell_curl" to norm(0.1, 0.15, 0.3, 0.4, 0.55, 0.05, 0.1, 0.2, 0.3, 0.4),
    )

    // У женщин «Новичок» и «Любитель» — меньше одного повтора: одно подтягивание — уже «Любитель».
    private val pullUps = norm(1.0, 7.0, 13.0, 21.0, 30.0, 1.0, 1.0, 6.0, 12.0, 19.0)

    /** Подходы длиннее не берём: по 20 повторам максимум не посчитать. */
    private const val MAX_REPS = 15

    fun has(exerciseId: String): Boolean = exerciseId == PULL_UP || exerciseId in ratios

    /** Лучший расчётный максимум по подходам «вес × повторы»; 0 — подходящих нет. */
    fun bestE1rm(sets: List<Pair<Double, Int>>): Double =
        sets.filter { it.second in 1..MAX_REPS }.maxOfOrNull { Plateau.e1rm(it.first, it.second) } ?: 0.0

    /** @param sets сделанные подходы: вес и повторы */
    fun standing(e: Exercise, sets: List<Pair<Double, Int>>, weightKg: Double, sex: Sex): StrengthStanding? {
        if (sets.isEmpty() || weightKg <= 0) return null
        if (e.id == PULL_UP) {
            val best = sets.maxOf { it.second }.toDouble()
            return if (best < 1) null else stand(best, (if (sex == Sex.MALE) pullUps.male else pullUps.female), reps = true)
        }
        val norm = ratios[e.id]?.takeIf { e.trackType == TrackType.WEIGHT_REPS } ?: return null
        val best = bestE1rm(sets)
        if (best <= 0) return null
        return stand(best, (if (sex == Sex.MALE) norm.male else norm.female).map { it * weightKg }, reps = false)
    }

    private fun stand(value: Double, steps: List<Double>, reps: Boolean): StrengthStanding {
        val i = steps.indexOfLast { value >= it - 1e-9 }
        return StrengthStanding(
            value = value,
            level = StrengthLevel.entries.getOrNull(i),
            nextLevel = StrengthLevel.entries.getOrNull(i + 1),
            next = steps.getOrNull(i + 1),
            from = if (i < 0) 0.0 else steps[i],
            reps = reps,
        )
    }

    const val PULL_UP = "pull_up"
}
