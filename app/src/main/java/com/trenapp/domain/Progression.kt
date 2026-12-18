package com.trenapp.domain

import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import kotlin.math.roundToInt

/** Что предложить на сегодня: вес и повторы для каждого подхода плюс короткое объяснение. */
data class Suggestion(
    val weight: Double?,
    val reps: List<Int>,
    val message: String,
)

/**
 * Двойная прогрессия. Работаем в диапазоне повторов (например 8–12):
 * пока не во всех подходах сделан верх диапазона, вес тот же и цель — на повтор больше.
 * Как только верх достигнут во всех подходах, вес растёт на шаг упражнения,
 * а повторы возвращаются к низу диапазона.
 */
object Progression {

    fun suggest(
        exercise: Exercise,
        sets: Int,
        repsMin: Int,
        repsMax: Int,
        last: List<WorkoutSetEntity>,
        reentry: Boolean,
        /** Ориентир по весу тела и опыту для первого раза ([StartingWeights]). */
        start: Double? = null,
    ): Suggestion {
        val count = sets.coerceAtLeast(1)
        if (exercise.trackType == TrackType.CARDIO) {
            val lastSet = last.maxByOrNull { it.durationSec }
            val lastMin = lastSet?.let { (it.durationSec + 30) / 60 }
            val params = lastSet?.let { CardioFields.describe(it, CardioFields.of(exercise.id)) }.orEmpty()
            return Suggestion(
                weight = null,
                reps = List(count) { lastMin ?: repsMin },
                message = when {
                    lastMin == null -> "Спокойный темп, можно говорить"
                    params.isNotEmpty() -> "В прошлый раз $lastMin мин, $params"
                    else -> "В прошлый раз $lastMin мин"
                },
            )
        }
        if (exercise.trackType == TrackType.TIME) {
            val best = last.maxOfOrNull { it.durationSec }
            val target = when {
                best == null -> repsMin
                best >= repsMax -> repsMax
                else -> (best + 5).coerceAtMost(repsMax)
            }
            return Suggestion(
                weight = null,
                reps = List(count) { target },
                message = if (best == null) "Держите ровную линию тела" else "В прошлый раз $best сек, цель $target сек",
            )
        }

        if (last.isEmpty() && start != null) {
            val hand = if (StartingWeights.perHand(exercise)) " в каждой руке" else ""
            return Suggestion(
                weight = start,
                reps = List(count) { repsMin },
                message = "Первый раз: ориентир ${formatKg(start)} кг$hand по вашему весу и опыту. " +
                    if (reentry) {
                        "После перерыва оставляйте 3–4 повтора в запасе"
                    } else {
                        "Если в запасе больше 3 повторов, прибавьте; если меньше 1, сбавьте"
                    },
            )
        }
        if (last.isEmpty() && exercise.trackType == TrackType.BODYWEIGHT_REPS) {
            return Suggestion(
                weight = null,
                reps = List(count) { repsMin },
                message = if (reentry) {
                    "Первый раз после перерыва: без отягощения, остановитесь за 3–4 повтора до отказа"
                } else {
                    "Первый раз: без отягощения, остановитесь за 1–2 повтора до отказа. Запишите, сколько получилось"
                },
            )
        }
        if (last.isEmpty()) {
            return Suggestion(
                weight = null,
                reps = List(count) { repsMin },
                message = if (reentry) {
                    "Первый раз после перерыва: возьмите вес, с которым остаётся 3–4 повтора в запасе"
                } else {
                    "Первый раз: подберите вес, с которым остаётся 2–3 повтора в запасе"
                },
            )
        }

        val bodyweight = exercise.trackType == TrackType.BODYWEIGHT_REPS
        val top = last.maxOf { it.weight }
        val summary = ("В прошлый раз: " + describe(last, bodyweight)).removeSuffix(".")
        if (!bodyweight && top == 0.0) {
            // Вес не записали: прибавлять не от чего, иначе подсказка предложит 2,5 кг на штангу.
            return Suggestion(
                weight = null,
                reps = List(count) { repsMin },
                message = "$summary. Вес не был записан: укажите его, тогда появятся подсказки",
            )
        }
        val atTop = last.filter { it.weight == top }
        val lastReps = atTop.map { it.reps }
        val allAtMax = lastReps.size >= minOf(count, last.size) && lastReps.all { it >= repsMax }
        val mostlyBelowMin = lastReps.count { it < repsMin } * 2 > lastReps.size
        // После перерыва вес тоже растёт, если верх диапазона взят: так он и возвращается
        // постепенно. Меньше подходов и запас повторов задаются отдельно.
        val reserve = if (reentry) ", без отказа" else ""

        return when {
            allAtMax -> {
                if (bodyweight && top == 0.0) {
                    Suggestion(
                        weight = 0.0,
                        reps = List(count) { repsMax },
                        message = "$summary. Верх диапазона взят: добавьте отягощение 2,5 кг или замедлите опускание",
                    )
                } else {
                    val step = exercise.weightStep.takeIf { it > 0 } ?: 2.5
                    val next = top + step
                    Suggestion(
                        weight = next,
                        reps = List(count) { repsMin },
                        message = "$summary. Прибавьте вес: ${formatKg(next)} кг на $repsMin+ повторов$reserve",
                    )
                }
            }
            mostlyBelowMin -> {
                val step = exercise.weightStep.takeIf { it > 0 } ?: 2.5
                val avg = lastReps.average()
                val down = when {
                    top <= 0 || !lastReps.all { it < repsMin } -> top
                    // Сильно не добрали — вес явно не тот: минус 10%.
                    avg < repsMin - 3 -> minOf(top - step, roundTo(top * 0.9, step)).coerceAtLeast(0.0)
                    // Чуть не добрали после прибавки — шаг назад, к весу, который получался.
                    else -> (top - step).coerceAtLeast(0.0)
                }
                Suggestion(
                    weight = down,
                    reps = List(count) { repsMin },
                    message = if (down < top) {
                        "$summary. Вес был тяжеловат: ${formatKg(down)} кг и чистая техника"
                    } else {
                        "$summary. Оставьте вес и доберите повторы до $repsMin"
                    },
                )
            }
            else -> Suggestion(
                weight = top,
                reps = List(count) { i -> ((lastReps.getOrNull(i) ?: lastReps.last()) + 1).coerceIn(repsMin, repsMax) },
                message = if (reentry) {
                    "$summary. Тот же вес, на повтор больше, без отказа"
                } else {
                    "$summary. Тот же вес, попробуйте на повтор больше"
                },
            )
        }
    }

    fun describe(sets: List<WorkoutSetEntity>, bodyweight: Boolean): String {
        if (sets.isEmpty()) return ""
        val sameWeight = sets.all { it.weight == sets.first().weight }
        return if (sameWeight) {
            val w = sets.first().weight
            val reps = sets.joinToString(", ") { it.reps.toString() }
            if (w == 0.0) "$reps повт." else "${formatKg(w)} кг × $reps"
        } else {
            sets.joinToString(", ") { "${formatKg(it.weight)}×${it.reps}" }
        }
    }

    private fun roundTo(value: Double, step: Double): Double {
        if (step <= 0) return value
        return (value / step).roundToInt() * step
    }
}

fun formatKg(w: Double): String {
    val rounded = (w * 100).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().replace('.', ',')
}
