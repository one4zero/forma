package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.i18n.tr
import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import com.trenapp.data.db.SessionSummary
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** За какой срок считать средние в календаре. [days] null — срок задаётся иначе. */
enum class StatPeriod(private val ruTitle: String, val days: Long?) {
    WEEK(k("Неделя"), 7),
    MONTH(k("Месяц"), 30),
    QUARTER(k("3 месяца"), 90),
    ALL(k("Всё время"), null),
    CUSTOM(k("Свой период"), null),
    ;

    val title: String get() = tr(ruTitle)
}

/** Дни с [from] по [to] включительно (epochDay). */
data class DayRange(val from: Long, val to: Long) {
    val days: Long get() = to - from + 1
    operator fun contains(day: Long) = day in from..to
}

/** Среднее за день по дням с записями. */
data class FoodAverages(
    val days: Int,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double,
    val inNorm: Int,
    val fast: FastSplit?,
)

/** Дни поста и обычные дни порознь; есть, только если в периоде были и те и другие. */
data class FastSplit(val fastDays: Int, val fastAvg: Double, val otherAvg: Double)

data class WaterAverages(val days: Int, val ml: Double, val reached: Int, val fast: FastSplit?)

/** @param minutes null — длительность неизвестна: все тренировки периода забыли вовремя завершить */
data class TrainingAverages(val count: Int, val perWeek: Double, val minutes: Double?, val sets: Double, val volume: Double)

data class IntakeAverage(val title: String, val days: Int, val perWeek: Double)

/**
 * Средние показатели за период. Еда и вода считаются по законченным дням с записями: сегодняшний
 * день ещё идёт, а день без записей — это «не записал», а не «не ел».
 */
object PeriodStats {

    /** Отклонение от нормы калорий, которое ещё считается «в норме». */
    const val KCAL_TOLERANCE = 0.10

    /**
     * @param withToday считать ли сегодняшний день: тренировки и добавки — да, еду и воду — нет
     * @return null — свой период не выбран или в нём нет ни одного подходящего дня
     */
    fun range(period: StatPeriod, today: Long, custom: DayRange?, withToday: Boolean): DayRange? {
        val last = if (withToday) today else today - 1
        return when (period) {
            StatPeriod.CUSTOM -> custom?.let { DayRange(it.from, minOf(it.to, last)) }?.takeIf { it.from <= it.to }
            StatPeriod.ALL -> DayRange(0, last)
            else -> DayRange(last - (period.days ?: 1) + 1, last)
        }
    }

    fun food(rows: List<DayKcal>, range: DayRange, target: Int, isFast: (Long) -> Boolean): FoodAverages? {
        val days = rows.filter { it.epochDay in range }
        if (days.isEmpty()) return null
        return FoodAverages(
            days = days.size,
            kcal = days.map { it.kcal }.average(),
            protein = days.map { it.protein }.average(),
            fat = days.map { it.fat }.average(),
            carbs = days.map { it.carbs }.average(),
            fiber = days.map { it.fiber }.average(),
            inNorm = days.count { abs(it.kcal - target) <= target * KCAL_TOLERANCE },
            fast = split(days.map { it.epochDay to it.kcal }, isFast),
        )
    }

    fun water(rows: List<DayWater>, range: DayRange, target: Int, isFast: (Long) -> Boolean): WaterAverages? {
        val days = rows.filter { it.epochDay in range && it.ml > 0 }
        if (days.isEmpty()) return null
        return WaterAverages(
            days = days.size,
            ml = days.map { it.ml }.average(),
            reached = days.count { it.ml >= target },
            fast = split(days.map { it.epochDay to it.ml.toDouble() }, isFast),
        )
    }

    private fun split(days: List<Pair<Long, Double>>, isFast: (Long) -> Boolean): FastSplit? {
        val (fast, other) = days.partition { isFast(it.first) }
        if (fast.isEmpty() || other.isEmpty()) return null
        return FastSplit(fast.size, fast.map { it.second }.average(), other.map { it.second }.average())
    }

    /** @param all все завершённые тренировки: по первой видно, с какого дня вообще считать «в неделю» */
    fun training(all: List<SessionSummary>, range: DayRange, zone: ZoneId = ZoneId.systemDefault()): TrainingAverages? {
        fun day(s: SessionSummary) = Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate().toEpochDay()
        val list = all.filter { day(it) in range }
        if (list.isEmpty()) return null
        return TrainingAverages(
            count = list.size,
            perWeek = perWeek(list.size, range, all.minOf(::day)),
            // Тренировку забыли завершить до утра: её длительность ничего не говорит и испортила бы среднее.
            minutes = list.map { ((it.finishedAt ?: it.startedAt) - it.startedAt - it.pausedMs).coerceAtLeast(0) }
                .filter { it <= IntakeLink.MAX_OPEN_MS }.takeIf { it.isNotEmpty() }?.map { it / 60_000.0 }?.average(),
            sets = list.map { it.sets }.average(),
            volume = list.map { it.volume }.average(),
        )
    }

    /** @param intakes день приёма, вид добавки и её название */
    fun supplements(intakes: List<Triple<Long, String, String>>, range: DayRange): List<IntakeAverage> =
        intakes.filter { it.first in range }.groupBy { it.second }.map { (_, list) ->
            val days = list.map { it.first }.distinct()
            IntakeAverage(list.last().third, days.size, perWeek(days.size, range, days.min()))
        }.sortedWith(compareByDescending<IntakeAverage> { it.days }.thenBy { it.title })

    /**
     * Сколько раз в неделю. Считаем с первой записи, а не с начала периода: за «3 месяца» человек,
     * который ходит в зал третью неделю, не должен увидеть «0,9 в неделю». Срок короче недели — это неделя.
     */
    fun perWeek(count: Int, range: DayRange, firstDay: Long): Double {
        val span = (range.to - maxOf(range.from, firstDay) + 1).coerceAtLeast(7)
        return count * 7.0 / span
    }
}

/** Нормы дня, достижение которых отмечаем. */
enum class DayGoal { KCAL, PROTEIN, FIBER, WATER }

object DayGoals {
    /** Калории — попадание в норму, а не перебор; остальное — «не меньше нормы». */
    fun reached(t: NutritionTargets, kcal: Double, protein: Double, fiber: Double, waterMl: Int): Set<DayGoal> = buildSet {
        if (kcal >= t.kcal * 0.97 && kcal <= t.kcal * (1 + PeriodStats.KCAL_TOLERANCE)) add(DayGoal.KCAL)
        if (t.protein > 0 && protein >= t.protein) add(DayGoal.PROTEIN)
        if (t.fiber > 0 && fiber >= t.fiber) add(DayGoal.FIBER)
        if (t.waterMl > 0 && waterMl >= t.waterMl) add(DayGoal.WATER)
    }
}
