package com.trenapp.domain

import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import kotlin.math.roundToInt

/** «8–12», а если границы совпали — просто «5». */
fun rangeText(min: Int, max: Int): String = if (min == max) "$min" else "$min–$max"

/** Что предложить на сегодня: вес и повторы для каждого подхода плюс короткое объяснение. */
data class Suggestion(
    val weight: Double?,
    val reps: List<Int>,
    val message: String,
)

/** Обстоятельства, которые меняют обычную прогрессию. */
data class ProgressionContext(
    /** Как прошло упражнение в прошлый раз. */
    val effort: Effort? = null,
    /** Подходы тренировки перед прошлой: чтобы «тяжело» не держало вес бесконечно. */
    val previous: List<WorkoutSetEntity> = emptyList(),
    /** Последней была разгрузка: прогрессия идёт от тренировки до неё. */
    val afterDeload: Boolean = false,
    /** Прошлая обычная тренировка была в пост. */
    val lastFasting: Boolean = false,
    /** Сегодня тренировка в пост. */
    val fastingNow: Boolean = false,
    /** Сегодня разгрузка: одного упражнения или вся лёгкая неделя. */
    val deload: DeloadKind? = null,
    /** Первая тренировка в новом диапазоне повторов: стартовый вес. */
    val rangeStart: Double? = null,
    /** Диапазон не новый, а вернулись к прежнему. */
    val rangeBack: Boolean = false,
    /** Сколько дней прошло с прошлого раза: после долгого перерыва начинаем легче. */
    val gapDays: Int = 0,
    /** Дома без гантелей: упражнение, которое обычно делают с ними, идёт со своим весом. */
    val noWeight: Boolean = false,
    /** Прошлый вес из других условий: гантели или пояс из зала, а не рюкзак. См. [Past]. */
    val carried: Boolean = false,
    /** Упражнение на ступень сложнее, если оно есть чем сделать. */
    val harder: String? = null,
    /** Дома вес тяжелее может и не найтись. */
    val home: Boolean = false,
)

enum class DeloadKind { EXERCISE, WEEK }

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
        ctx: ProgressionContext = ProgressionContext(),
    ): Suggestion {
        val count = sets.coerceAtLeast(1)
        if (exercise.trackType == TrackType.CARDIO) {
            val lastSet = last.maxByOrNull { it.durationSec }
            val lastMin = lastSet?.let { (it.durationSec + 30) / 60 }
            val params = lastSet?.let { CardioFields.describe(it, CardioFields.of(exercise.id)) }.orEmpty()
            if (ctx.fastingNow) {
                // В пост без воды долгое кардио обезвоживает: спокойно и коротко.
                val minutes = minOf(lastMin ?: repsMin, FAST_CARDIO_MIN)
                return Suggestion(null, List(count) { minutes }, "Пост: спокойный темп, не дольше $FAST_CARDIO_MIN минут")
            }
            return Suggestion(
                weight = null,
                // Время в программе подняли: прошлые минуты его не перебивают.
                reps = List(count) { maxOf(lastMin ?: 0, repsMin) },
                message = when {
                    lastMin == null -> "Спокойный темп, можно говорить"
                    params.isNotEmpty() -> "В прошлый раз $lastMin мин, $params"
                    else -> "В прошлый раз $lastMin мин"
                },
            )
        }
        if (exercise.trackType == TrackType.TIME) {
            val best = last.maxOfOrNull { it.durationSec }
            val after = afterBreak(ctx.gapDays)
            val target = when {
                best == null -> repsMin
                after != null -> (best * after / 5).toInt() * 5
                ctx.fastingNow || ctx.deload != null -> best.coerceAtMost(repsMax)
                best >= repsMax -> repsMax
                ctx.effort == Effort.HARD -> best
                else -> (best + 5).coerceAtMost(repsMax)
            }
            return Suggestion(
                weight = null,
                reps = List(count) { target },
                message = when {
                    best == null -> "Держите ровную линию тела"
                    ctx.fastingNow -> "Пост: держим $target сек, без отказа"
                    after != null -> "Последний раз ${gapText(ctx.gapDays)}, было $best сек: начните с $target сек, без отказа"
                    else -> "В прошлый раз $best сек, цель $target сек"
                },
            )
        }

        val bodyweight = exercise.trackType == TrackType.BODYWEIGHT_REPS || (ctx.noWeight && last.all { it.weight == 0.0 })
        if (last.isEmpty() && start != null && !bodyweight) {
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
        if (last.isEmpty() && bodyweight) {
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

        val top = last.maxOf { it.weight }
        val step = exercise.weightStep.takeIf { it > 0 } ?: 2.5
        val bar = barWeight(exercise, top)
        // Ниже одного шага облегчать некуда: 0 кг на блоке — это уже не упражнение. Без отягощения ноль — обычное дело.
        val floor = if (bodyweight) 0.0 else maxOf(bar, minOf(step, top))
        val summary = ((if (ctx.afterDeload) "До разгрузки: " else "В прошлый раз: ") + describe(last, bodyweight)).removeSuffix(".")

        if (ctx.carried && top > 0 && (ctx.noWeight || exercise.trackType == TrackType.BODYWEIGHT_REPS)) {
            val easy = afterBreak(ctx.gapDays) != null || ctx.deload != null || ctx.fastingNow
            val goal = if (easy) repsMin else repsMax
            return Suggestion(0.0, List(count) { goal }, "$summary. Сегодня без веса: ${if (easy) "$goal повторов, без отказа" else "до $goal повторов, с запасом в 1–2"}")
        }
        afterBreak(ctx.gapDays)?.takeIf { top > 0 || bodyweight }?.let { part ->
            val w = if (top > 0) maxOf(Plateau.floorTo(top * part, step), floor) else top
            val reps = if (top > 0) repsMin else (last.map { it.reps }.average() * part).toInt().coerceAtLeast(1)
            val ago = gapText(ctx.gapDays)
            return Suggestion(
                w, List(count) { reps },
                if (top > 0) {
                    "Последний раз $ago, было ${formatKg(top)} кг. Начните с ${formatKg(w)} кг, без отказа: вес вернётся быстро"
                } else {
                    "Последний раз $ago. Начните с $reps повторов, без отказа"
                },
            )
        }
        ctx.rangeStart?.takeIf { it > 0 }?.let { w ->
            return Suggestion(w, List(count) { repsMin }, "${if (ctx.rangeBack) "Снова" else "Новый диапазон"} ${rangeText(repsMin, repsMax)}: начните с ${formatKg(w)} кг")
        }
        ctx.deload?.let { kind ->
            val title = if (kind == DeloadKind.WEEK) "Лёгкая неделя" else "Разгрузка"
            if (top <= 0) {
                val reps = (last.map { it.reps }.average().toInt() - 3).coerceAtLeast(repsMin.coerceAtMost(5))
                return Suggestion(top, List(count) { reps }, "$title: $reps повторов, на 3 меньше обычного, без отказа")
            }
            val w = maxOf(Plateau.deloadWeight(top, step), floor)
            // Лёгкие гантели: на шаг меньше — это уже минус треть. Тогда вес прежний, а повторов меньше.
            if (w >= top || (!bodyweight && w < top * LIGHTER)) {
                val reps = (repsMin - 2).coerceAtLeast(3)
                return Suggestion(top, List(count) { reps }, "$title: ${formatKg(top)} кг на $reps повторов, без отказа")
            }
            return Suggestion(w, List(count) { repsMin }, "$title: ${formatKg(w)} кг вместо ${formatKg(top)}, без отказа. Потом снова ${formatKg(top)} кг")
        }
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
        val sameReps = List(count) { i -> (lastReps.getOrNull(i) ?: lastReps.last()).coerceIn(repsMin, repsMax) }

        // Пост: сил и воды меньше, прибавлять не время. Держим вес и повторы с запасом.
        if (ctx.fastingNow && !mostlyBelowMin) {
            return Suggestion(top, sameReps, "$summary. Пост: держим ${if (top > 0) formatKg(top) + " кг" else "результат"}, 2–3 повтора в запасе")
        }
        // Недобор в пост — не повод снижать вес.
        if (ctx.lastFasting && mostlyBelowMin) {
            return Suggestion(top, List(count) { repsMin }, "$summary. Это было в пост: вес оставляем, доберите до $repsMin повторов")
        }
        val heldBefore = ctx.previous.isNotEmpty() && ctx.previous.maxOf { it.weight } == top &&
            ctx.previous.filter { it.weight == top }.all { it.reps >= repsMax }
        when (ctx.effort) {
            Effort.EASY -> if (allAtMax && top > 0 && !bodyweight) {
                // Через ступень — только когда это не больше десятой части: с гантелей 6 кг сразу на 10 не перейти.
                val far = 2 * step <= top * 0.1 + 1e-9
                val next = if (far) top + 2 * step else top + step
                return Suggestion(next, List(count) { repsMin }, "$summary. Было легко: ${if (far) "сразу " else ""}${formatKg(next)} кг на $repsMin+ повторов$reserve")
            } else if (!allAtMax && !mostlyBelowMin) {
                val reps = List(count) { i -> ((lastReps.getOrNull(i) ?: lastReps.last()) + 2).coerceIn(repsMin, repsMax) }
                return Suggestion(top, reps, "$summary. Было легко: на 2 повтора больше")
            }
            Effort.HARD -> if (allAtMax && !heldBefore) {
                return Suggestion(top, List(count) { repsMax }, "$summary. Верх взят, но было тяжело: закрепите ${if (top > 0) formatKg(top) + " кг" else "результат"} ещё раз")
            } else if (!allAtMax && !mostlyBelowMin) {
                return Suggestion(top, sameReps, "$summary. Было тяжело: повторите результат чисто, без отказа")
            }
            else -> Unit
        }

        return when {
            allAtMax -> {
                if (bodyweight && (top == 0.0 || exercise.equipment == Equipment.BAND)) {
                    Suggestion(
                        weight = top,
                        reps = List(count) { repsMax },
                        message = "$summary. " + when {
                            exercise.equipment == Equipment.BAND -> "Верх диапазона взят: возьмите резинку туже или короче"
                            // Два раза подряд: верх не случайный, ступень пройдена.
                            ctx.harder != null && ctx.effort == Effort.EASY -> "Было легко: пора заменить на «${ctx.harder}»"
                            ctx.harder != null && heldBefore -> "Верх взят дважды: пора заменить на «${ctx.harder}»"
                            ctx.harder != null -> "Верх диапазона взят: повторите так же ещё раз, потом возьмите «${ctx.harder}»"
                            ctx.noWeight -> "Верх диапазона взят: наденьте рюкзак с водой или замедлите опускание"
                            exercise.weightStep > 0 -> "Верх диапазона взят: добавьте отягощение ${formatKg(step)} кг или замедлите опускание"
                            else -> "Верх диапазона взят: опускайтесь 3 секунды и держите паузу внизу"
                        },
                    )
                } else {
                    val next = top + step
                    Suggestion(
                        weight = next,
                        reps = List(count) { repsMin },
                        message = "$summary. Прибавьте вес: ${formatKg(next)} кг на $repsMin+ повторов$reserve" +
                            if (ctx.home) ". Тяжелее нет — опускайте 3 секунды" else "",
                    )
                }
            }
            mostlyBelowMin -> {
                val avg = lastReps.average()
                val down = when {
                    top <= 0 || !lastReps.all { it < repsMin } -> top
                    // Сильно не добрали — вес явно не тот: минус 10%.
                    avg < repsMin - 3 -> minOf(top - step, roundTo(top * 0.9, step)).coerceAtLeast(0.0)
                    // Чуть не добрали после прибавки — шаг назад, к весу, который получался.
                    else -> (top - step).coerceAtLeast(0.0)
                }.coerceAtLeast(minOf(floor, top))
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

    /** Какую часть прежнего брать после перерыва; null — перерыва не было. */
    private fun afterBreak(days: Int): Double? = when {
        days >= 180 -> 0.75
        days >= BREAK_DAYS -> 0.85
        else -> null
    }

    private fun gapText(days: Int): String {
        val months = (days / 30).coerceAtLeast(2)
        return "${if (months > 12) "больше года" else "$months ${ruPlural(months, "месяц", "месяца", "месяцев")}"} назад"
    }

    /** Легче пустого грифа штангу не сделать. Кто пишет только блины (вес меньше грифа), того не трогаем. */
    private fun barWeight(e: Exercise, top: Double): Double =
        StartingWeights.minimum(e.equipment).takeIf { it >= 10 && top >= it } ?: 0.0

    /** С такого перерыва прежний вес уже не предлагаем. */
    private const val BREAK_DAYS = 60

    /** Разгрузка весом имеет смысл, пока снимает не больше пятой части. */
    const val LIGHTER = 0.8

    /** Кардио в пост: не дольше, минут. */
    const val FAST_CARDIO_MIN = 20

    private fun roundTo(value: Double, step: Double): Double {
        if (step <= 0) return value
        return (value / step).roundToInt() * step
    }
}

fun formatKg(w: Double): String {
    val rounded = (w * 100).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().replace('.', ',')
}
