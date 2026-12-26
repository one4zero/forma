package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.i18n.tr
import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** Понедельник недели, в которую попадает день. */
fun mondayOf(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()

/**
 * Серия недель, в которые выполнен план тренировок.
 * @param current недель подряд сейчас; эта неделя входит, как только план выполнен
 * @param done сколько тренировок на этой неделе
 * @param days дни, когда серия впервые дошла до одной, двух, трёх… недель
 */
data class WeekStreak(val current: Int, val best: Int, val done: Int, val plan: Int, val days: List<Long> = emptyList()) {
    val weekMet: Boolean get() = done >= plan
    val left: Int get() = (plan - done).coerceAtLeast(0)
}

object WeekStreaks {
    /** Столько дней поста делают неделю щадящей. */
    const val FAST_DAYS = 3

    /**
     * Неделя без плана рвёт серию, но не текущая (она ещё идёт) и не щадящая ([gentle]: лёгкая неделя
     * или пост): такая просто пропускается.
     * @param days дни тренировок, по одному на каждую
     */
    fun compute(days: List<Long>, planFor: (monday: Long) -> Int, gentle: (monday: Long) -> Boolean, today: Long): WeekStreak {
        val now = mondayOf(today)
        val weeks = days.sorted().groupBy(::mondayOf)
        val plan = planFor(now).coerceAtLeast(1)
        val first = weeks.keys.minOrNull() ?: return WeekStreak(0, 0, 0, plan)
        var run = 0
        val reached = ArrayList<Long>()
        var week = first
        while (week <= now) {
            val need = planFor(week).coerceAtLeast(1)
            val trained = weeks[week].orEmpty()
            when {
                trained.size >= need -> run++
                week == now || gentle(week) -> Unit
                else -> run = 0
            }
            if (run > reached.size) reached += trained[need - 1]
            week += 7
        }
        return WeekStreak(run, reached.size, weeks[now].orEmpty().size, plan, reached)
    }

    /**
     * План на неделю по записям «понедельник → тренировок в неделю»: действует последняя запись до неё,
     * а до первой записи — первая. Поменял план сегодня — прошлые недели не пересчитываются.
     */
    fun planOf(history: Map<Long, Int>, monday: Long, fallback: Int): Int =
        history.filterKeys { it <= monday }.maxByOrNull { it.key }?.value ?: history.minByOrNull { it.key }?.value ?: fallback

    /**
     * Записать план с этой недели. Если она уже выполнена по прежнему, больший план начнётся
     * со следующей: иначе перестройка программы в субботу обрывала бы серию.
     */
    fun record(history: Map<Long, Int>, monday: Long, plan: Int, done: Int): Map<Long, Int> {
        if (history.maxByOrNull { it.key }?.value == plan) return history
        val past = history.filterKeys { it <= monday }
        val old = past.maxByOrNull { it.key }?.value
        return when {
            old == plan -> past
            old != null && plan > old && done >= old -> past + (monday + 7 to plan)
            else -> past + (monday to plan)
        }
    }
}

enum class GoalType(private val ruTitle: String, val max: Int, val start: Int) {
    WORKOUTS(k("Тренировки"), 31, 12),
    WATER(k("Норма воды"), 31, 20),
    PROTEIN(k("Норма белка"), 31, 20),
    KCAL(k("Калории в норме"), 31, 20),
    ;

    val title: String get() = tr(ruTitle)
}

/** Цель месяца: одна, действует каждый месяц, пока её не поменяют. */
data class MonthGoal(val type: GoalType, val target: Int) {
    fun encode() = "${type.name}:$target"

    companion object {
        fun decode(s: String?): MonthGoal? {
            val parts = s?.split(':') ?: return null
            val type = GoalType.entries.firstOrNull { it.name == parts[0] } ?: return null
            return parts.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { MonthGoal(type, it) }
        }
    }
}

data class GoalProgress(val goal: MonthGoal, val done: Int, val daysLeft: Int) {
    val reached: Boolean get() = done >= goal.target
    val fraction: Float get() = (done / goal.target.toFloat()).coerceIn(0f, 1f)

    /** «ещё 4, осталось 8 дней»; цель, до которой дней уже не хватает, не подгоняем. */
    val reachable: Boolean get() = goal.type == GoalType.WORKOUTS || goal.target - done <= daysLeft
}

object MonthGoals {
    /**
     * @param workouts дни тренировок месяца, по одному на каждую
     * Калории считаются по законченным дням: днём любой день ещё «меньше нормы». Последний день месяца —
     * исключение: завтра начнётся новый месяц, и засчитать его было бы уже некогда.
     */
    fun progress(goal: MonthGoal, today: Long, workouts: List<Long>, food: List<DayKcal>, water: List<DayWater>, t: NutritionTargets): GoalProgress {
        val month = YearMonth.from(LocalDate.ofEpochDay(today))
        val days = month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay()
        val done = when (goal.type) {
            GoalType.WORKOUTS -> workouts.count { it in days }
            GoalType.WATER -> water.count { it.epochDay in days && it.ml >= t.waterMl }
            GoalType.PROTEIN -> food.count { it.epochDay in days && it.protein >= t.protein }
            GoalType.KCAL -> food.count { it.epochDay in days && (it.epochDay < today || (today == days.last && it.epochDay == today)) && inNorm(it.kcal, t.kcal) }
        }
        // Сегодня уже в счёте — среди оставшихся дней его нет.
        val counted = goal.type == GoalType.KCAL && today == days.last && food.any { it.epochDay == today && inNorm(it.kcal, t.kcal) }
        return GoalProgress(goal, done, (days.last - today + 1).toInt() - if (counted) 1 else 0)
    }

    fun inNorm(kcal: Double, target: Int): Boolean = abs(kcal - target) <= target * PeriodStats.KCAL_TOLERANCE
}
