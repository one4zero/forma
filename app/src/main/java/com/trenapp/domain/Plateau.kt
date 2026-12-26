package com.trenapp.domain

import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import kotlin.math.floor

/** Как прошло упражнение. Хранится в rpe подходов: 6 — легко, 8 — нормально, 9,5 — тяжело. */
enum class Effort(val title: String, val rpe: Double) {
    EASY("Легко", 6.0),
    OK("Нормально", 8.0),
    HARD("Тяжело", 9.5),
    ;

    companion object {
        fun of(rpe: Double?): Effort? = when {
            rpe == null -> null
            rpe < 7.0 -> EASY
            rpe < 9.0 -> OK
            else -> HARD
        }
    }
}

/** Одна тренировка с упражнением: рабочие подходы и условия. */
data class ExerciseSession(
    val sessionId: Long,
    val startedAt: Long,
    val sets: List<WorkoutSetEntity>,
    val fasting: Boolean,
) {
    /** Облегчённая тренировка (разгрузка): в прогрессию не идёт. */
    val deload: Boolean get() = sets.any { it.deload }
    val effort: Effort? get() = Effort.of(sets.mapNotNull { it.rpe }.maxOrNull())

    /** Обычная тренировка, по которой можно судить о силе. */
    val regular: Boolean get() = !deload && !fasting

    companion object {
        /** Строки из базы — в тренировки, от старых к новым. */
        fun group(rows: List<ExerciseSetRow>): List<ExerciseSession> =
            rows.groupBy { it.set.sessionId }.map { (id, list) ->
                ExerciseSession(id, list.first().startedAt, list.map { it.set }.sortedBy { it.setIndex }, list.first().sessionFasting)
            }.sortedBy { it.startedAt }
    }
}

/** Результат тренировки для сравнения: рабочий вес, повторы на нём и расчётный максимум. */
/**
 * @param sets сколько подходов сделано с рабочим весом
 * @param total сумма повторов (или секунд) в этих подходах
 */
data class Performance(val top: Double, val avgReps: Double, val e1rm: Double, val sets: Int = 0, val total: Int = 0)

enum class Trend { NEW, RISING, HOLDING, STALLED, DECLINING }

data class ExerciseStatus(
    val trend: Trend,
    /** Сколько последних обычных тренировок подряд без роста. */
    val without: Int,
    /** Обычных тренировок в окне. */
    val sessions: Int,
    val first: Performance?,
    val last: Performance?,
    val best: Performance?,
    /** Когда были [first] и [last]. */
    val firstAt: Long = 0,
    val lastAt: Long = 0,
    /** Упражнение на время держится на верху плана: расти по нему больше некуда. */
    val full: Boolean = false,
)

/** Шаги при застое: по нарастающей. HOLD — «понятно, держим»; WEEK — лёгкая неделя для всей программы. */
enum class StepKind { DELOAD, RANGE, VARIANT, HOLD, WEEK, WEEK_SKIP }

/** Что предложить при застое. */
data class PlateauAdvice(
    val kind: StepKind,
    /** Для RANGE: новый диапазон. */
    val range: Pair<Int, Int>? = null,
    /** Для RANGE: стартовый вес; для DELOAD: облегчённый вес. */
    val weight: Double? = null,
    /** Для VARIANT: на что заменить. */
    val variant: Exercise? = null,
)

/** С какого веса начать в диапазоне: [back] — вернулись к прежнему, а не попробовали новый. */
data class RangeStart(val weight: Double, val back: Boolean)

/**
 * Что вернуть после замены упражнения при застое: само упражнение и его план в каждом дне программы.
 * Хранится строкой «id|пункт:мин:макс:отдых|…»; у шагов, записанных раньше, только id.
 */
data class SwapBack(val exerciseId: String, val plans: List<Plan>) {
    data class Plan(val itemId: Long, val repsMin: Int, val repsMax: Int, val restSec: Int)

    fun encode(): String = (listOf(exerciseId) + plans.map { "${it.itemId}:${it.repsMin}:${it.repsMax}:${it.restSec}" }).joinToString("|")

    companion object {
        fun parse(s: String): SwapBack {
            val parts = s.split("|")
            val plans = parts.drop(1).mapNotNull { p ->
                val n = p.split(":").mapNotNull { it.toLongOrNull() }
                if (n.size == 4) Plan(n[0], n[1].toInt(), n[2].toInt(), n[3].toInt()) else null
            }
            return SwapBack(parts.first(), plans)
        }
    }
}

/** Повторы до блока: «8-12». После «|» в [PlateauStepEntity.fromValue] идут пункты программы, которые он поменял. */
val PlateauStepEntity.rangeBefore: String get() = fromValue.substringBefore('|')

/** Пункты программы, которые поменял шаг. У записанных раньше — только один. */
val PlateauStepEntity.rowIds: Set<Long>
    get() {
        val saved = when (kind) {
            StepKind.RANGE.name -> fromValue.substringAfter('|', "").split(",").mapNotNull { it.toLongOrNull() }
            StepKind.VARIANT.name -> SwapBack.parse(fromValue).plans.map { it.itemId }
            else -> emptyList()
        }
        return (saved + listOfNotNull(programExerciseId)).toSet()
    }

object Plateau {

    const val DAY = 86_400_000L
    const val WEEK = 7 * DAY

    /** Сравниваем с тренировками за последние 16 недель: давний рекорд до перерыва не делает застой вечным. */
    private const val WINDOW = 16 * WEEK

    /** Перерыв, после которого сравнение начинается заново. */
    private const val BREAK = 4 * WEEK

    /** Расчётный максимум на один повтор по формуле Эпли. */
    fun e1rm(weight: Double, reps: Int): Double = when {
        reps <= 0 || weight <= 0 -> 0.0
        reps == 1 -> weight
        else -> weight * (1 + reps / 30.0)
    }

    fun performance(track: TrackType, sets: List<WorkoutSetEntity>): Performance? {
        if (sets.isEmpty()) return null
        return when (track) {
            TrackType.CARDIO -> null
            TrackType.TIME -> {
                val best = sets.maxOf { it.durationSec }.toDouble()
                Performance(0.0, sets.map { it.durationSec }.average(), best, sets.size, sets.sumOf { it.durationSec })
            }
            else -> {
                val top = sets.maxOf { it.weight }
                val atTop = sets.filter { it.weight == top }
                val best = sets.maxOf { e1rm(it.weight, it.reps) }
                Performance(
                    top,
                    atTop.map { it.reps }.average(),
                    if (best > 0) best else sets.maxOf { it.reps }.toDouble(),
                    atTop.size,
                    atTop.sumOf { it.reps },
                )
            }
        }
    }

    /**
     * Рост: ни одна прежняя тренировка не была с тем же или бо́льшим весом и тем же или бо́льшим числом
     * повторов. Прибавка веса — рост, даже если повторов стало меньше; тот же вес с повтором больше — тоже.
     * Неполная тренировка (подходов с этим весом меньше, чем было, и повторов в сумме не больше) ростом
     * не считается: один подход на 10 после трёх по 10, 10, 9 — это не прогресс.
     */
    fun isProgress(p: Performance, before: List<Performance>): Boolean =
        before.none { b ->
            b.top >= p.top && (b.avgReps >= p.avgReps - 1e-9 || (p.sets < b.sets && b.total >= p.total))
        }

    /**
     * Состояние упражнения.
     * @param sessions тренировки от старых к новым; разгрузки и тренировки в пост не учитываются
     * @param since застой считается только по тренировкам после этого момента (последний шаг)
     * @param threshold сколько тренировок без роста считать застоем (в дефиците — больше)
     * @param ceiling верх плана в секундах для упражнений на время: кто его держит, тот не застрял
     */
    fun status(
        track: TrackType,
        sessions: List<ExerciseSession>,
        since: Long = 0,
        threshold: Int = 3,
        now: Long = System.currentTimeMillis(),
        ceiling: Int? = null,
    ): ExerciseStatus {
        val usual = sessions.filter { it.regular && it.startedAt >= now - WINDOW }
        // После перерыва силу сравниваем с тем, что было сразу после него, а не до.
        val restart = usual.indices.lastOrNull { it > 0 && usual[it].startedAt - usual[it - 1].startedAt > BREAK } ?: 0
        val regular = usual.drop(restart)
            .mapNotNull { s -> performance(track, s.sets)?.let { s to it } }
        if (regular.size < 2) {
            return ExerciseStatus(Trend.NEW, 0, regular.size, regular.firstOrNull()?.second, regular.lastOrNull()?.second, regular.maxByOrNull { it.second.e1rm }?.second)
        }
        val perf = regular.map { it.second }
        var without = 0
        for (i in perf.indices.reversed()) {
            if (i == 0) break
            if (isProgress(perf[i], perf.subList(0, i))) break
            without++
        }
        // Застой считается только по тренировкам после последнего шага: после разгрузки — заново.
        val counted = regular.takeLast(without).count { it.first.startedAt >= since }
        // Подтягивания с весом и без него: килограммы с повторами не сравнить.
        val same = perf.filter { (it.top > 0) == (perf.last().top > 0) }
        val best = same.maxBy { it.e1rm }
        // Падение: две последние тренировки заметно ниже лучшей.
        val declining = without >= 2 && same.takeLast(2).all { it.e1rm < best.e1rm * 0.95 }
        // Верх плана держится, и расти по этому плану уже некуда.
        val full = track == TrackType.TIME && ceiling != null && perf.last().e1rm >= ceiling
        val firstAt = regular.first().first.startedAt
        val lastAt = regular.last().first.startedAt
        val trend = when {
            full && without > 0 -> Trend.HOLDING
            counted >= threshold && declining -> Trend.DECLINING
            counted >= threshold -> Trend.STALLED
            without == 0 -> Trend.RISING
            else -> Trend.HOLDING
        }
        return ExerciseStatus(trend, without, perf.size, perf.first(), perf.last(), best, firstAt, lastAt, full)
    }

    /** Дефицит калорий по цели: держать силу в нём — уже хороший результат. */
    fun inDeficit(goal: Goal): Boolean = goal == Goal.FAT_LOSS || goal == Goal.RECOMP

    /** Сколько тренировок без роста считать застоем. */
    fun threshold(goal: Goal): Int = if (inDeficit(goal)) 4 else 3

    /** С какого момента считать застой заново: после последнего шага по этому упражнению или лёгкой недели. */
    fun since(exerciseId: String, steps: List<PlateauStepEntity>): Long =
        steps.filter { it.exerciseId == exerciseId || it.kind == StepKind.WEEK.name }
            .filter { it.kind != StepKind.WEEK_SKIP.name }
            .maxOfOrNull { it.appliedAt } ?: 0L

    /**
     * Следующий шаг лестницы: разгрузка → другой диапазон повторов → другой вариант упражнения.
     * Шаг, который уже пробовали недавно, пропускается.
     */
    fun nextStep(
        exercise: Exercise,
        steps: List<PlateauStepEntity>,
        inProgram: Boolean,
        variant: Exercise?,
        now: Long = System.currentTimeMillis(),
    ): StepKind {
        fun recent(kind: StepKind, weeks: Int) = steps.any {
            it.kind == kind.name && it.appliedAt >= now - weeks * WEEK &&
                (it.exerciseId == exercise.id || kind == StepKind.WEEK)
        }
        val deloadedRecently = recent(StepKind.DELOAD, 6) || recent(StepKind.WEEK, 6)
        val canRange = inProgram && exercise.trackType == TrackType.WEIGHT_REPS
        val canVariant = inProgram && variant != null
        return when {
            !deloadedRecently -> StepKind.DELOAD
            canRange && !recent(StepKind.RANGE, 12) -> StepKind.RANGE
            canVariant -> StepKind.VARIANT
            canRange -> StepKind.RANGE
            else -> StepKind.DELOAD
        }
    }

    /**
     * Другой диапазон на 5 недель: в базовом из 8–12 в 5–8 (тяжелее), из 5–8 в 8–12;
     * в изолирующем — больше повторов.
     */
    fun altRange(min: Int, max: Int, mechanic: Mechanic): Pair<Int, Int> = when {
        mechanic == Mechanic.COMPOUND && min >= 7 -> (min - 3).coerceAtLeast(4) to min
        max <= 8 -> 8 to 12
        else -> max to max + (max / 3).coerceAtLeast(3)
    }

    /** Вес под новый диапазон: из расчётного максимума, с запасом, вниз до шага. */
    fun weightForRange(e1rm: Double, min: Int, step: Double): Double {
        if (e1rm <= 0) return 0.0
        return floorTo(e1rm / (1 + (min + 1) / 30.0), step)
    }

    /**
     * Первая тренировка в другом диапазоне: прежний вес под него не годится. Нужна и после блока, когда
     * вернулись к прежним повторам: последний результат был в тяжёлом или лёгком диапазоне.
     * @param last последняя обычная тренировка с упражнением
     */
    fun rangeStart(e: Exercise, steps: List<PlateauStepEntity>, last: ExerciseSession?, repsMin: Int, repsMax: Int): RangeStart? {
        val plan = "$repsMin-$repsMax"
        val mine = steps.filter { it.kind == StepKind.RANGE.name && it.exerciseId == e.id }
        val open = mine.lastOrNull { it.closedAt == null && it.toValue == plan }
        if (open != null) {
            val weight = open.weight ?: return null
            return if (last == null || last.startedAt < open.appliedAt) RangeStart(weight, back = false) else null
        }
        if (last == null) return null
        mine.lastOrNull { it.closedAt != null && it.rangeBefore == plan && last.startedAt >= it.appliedAt && last.startedAt < it.closedAt } ?: return null
        val p = performance(e.trackType, last.sets) ?: return null
        val weight = weightForRange(p.e1rm, repsMin, e.weightStep.takeIf { it > 0 } ?: 2.5)
        return if (p.top > 0 && weight > 0) RangeStart(weight, back = true) else null
    }

    /** Облегчённый вес для разгрузки: минус 10 %, вниз до шага. */
    fun deloadWeight(top: Double, step: Double): Double {
        if (top <= 0) return 0.0
        val w = floorTo(top * 0.9, step)
        return if (w >= top) (top - step).coerceAtLeast(0.0) else w
    }

    fun floorTo(value: Double, step: Double): Double {
        val s = if (step > 0) step else 2.5
        return floor(value / s + 1e-9) * s
    }

    /**
     * Чем заменить при застое: те же главные мышцы и тот же тип движения, лучше с другим снаряжением —
     * так нагрузка меняется сильнее.
     */
    fun variantFor(exercise: Exercise, all: List<Exercise>, exclude: Set<String>): Exercise? {
        val muscle = exercise.primary.firstOrNull() ?: return null
        val pool = all.filter {
            it.id != exercise.id && it.id !in exclude && it.trackType == exercise.trackType &&
                it.primary.firstOrNull() == muscle && (!it.highImpact || exercise.highImpact)
        }
        return pool.sortedWith(
            compareByDescending<Exercise> { it.mechanic == exercise.mechanic }
                .thenByDescending { it.equipment != exercise.equipment }
                .thenBy { it.level.ordinal },
        ).firstOrNull()
    }

    /**
     * Лёгкая неделя для всей программы: если встали сразу три упражнения или 8 недель тренировок подряд
     * без лёгкой недели (и хотя бы 16 тренировок за это время).
     * @return причина или null
     */
    fun weekDue(
        stalled: Int,
        sessionStarts: List<Long>,
        steps: List<PlateauStepEntity>,
        now: Long = System.currentTimeMillis(),
    ): String? {
        val lastWeek = steps.filter { it.kind == StepKind.WEEK.name }.maxOfOrNull { it.appliedAt } ?: 0L
        val skipped = steps.filter { it.kind == StepKind.WEEK_SKIP.name }.maxOfOrNull { it.appliedAt } ?: 0L
        if (now - lastWeek < 4 * WEEK || now - skipped < 2 * WEEK) return null
        if (stalled >= 3) return "Встали сразу ${stalled} ${ruPlural(stalled, "упражнение", "упражнения", "упражнений")}"
        // Начало непрерывного блока тренировок: перерыв больше двух недель его обрывает.
        val starts = sessionStarts.filter { it > lastWeek }.sorted()
        if (starts.isEmpty()) return null
        var blockStart = starts.last()
        for (i in starts.indices.reversed()) {
            if (i > 0 && starts[i] - starts[i - 1] > 14 * DAY) break
            blockStart = starts[i]
        }
        val inBlock = starts.count { it >= blockStart }
        val weeks = ((now - blockStart) / WEEK).toInt()
        return if (weeks >= 8 && inBlock >= 16) "$weeks недель тренировок без лёгкой недели" else null
    }

    /** Лёгкая неделя идёт сейчас. */
    fun activeWeek(steps: List<PlateauStepEntity>, now: Long = System.currentTimeMillis()): PlateauStepEntity? =
        steps.lastOrNull { it.kind == StepKind.WEEK.name && it.closedAt == null && (it.untilAt ?: 0) > now }

    /** Разгрузка упражнения назначена и ещё не сделана. */
    fun pendingDeload(exerciseId: String, steps: List<PlateauStepEntity>): PlateauStepEntity? =
        steps.lastOrNull { it.kind == StepKind.DELOAD.name && it.exerciseId == exerciseId && it.closedAt == null }

    /**
     * Блок в другом диапазоне или замена, срок которых вышел: пора решить, возвращать ли.
     * @param items упражнения программы: если этого пункта уже нет или в нём другое упражнение, возвращать нечего
     */
    fun dueReturns(
        steps: List<PlateauStepEntity>,
        items: List<com.trenapp.data.db.ProgramExerciseEntity>,
        now: Long = System.currentTimeMillis(),
    ): List<PlateauStepEntity> = steps.filter { s ->
        val holds = when (s.kind) {
            StepKind.RANGE.name -> s.exerciseId
            StepKind.VARIANT.name -> s.toValue
            else -> return@filter false
        }
        s.closedAt == null && (s.untilAt ?: Long.MAX_VALUE) <= now && s.rowIds.let { ids -> items.any { it.id in ids && it.exerciseId == holds } }
    }
}
