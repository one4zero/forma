package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import java.time.YearMonth

data class MonthRecord(val name: String, val weight: Double, val before: Double)

/** Итоги месяца для карточки, которой делятся. */
data class MonthReport(
    val month: YearMonth,
    val workouts: Int,
    val minutes: Long,
    val volume: Double,
    val sets: Int,
    val muscles: Map<Muscle, Double>,
    val records: List<MonthRecord>,
    val proteinDays: Int,
    val waterDays: Int,
    /** Первое и последнее взвешивание месяца; null — меньше двух. */
    val weight: Pair<Double, Double>?,
) {
    val isEmpty: Boolean get() = workouts == 0 && proteinDays == 0 && waterDays == 0
}

object MonthReports {
    /** @param sets подходы за всё время до конца месяца: рекорд — это больше, чем когда-либо раньше */
    fun build(
        month: YearMonth,
        sessions: List<SessionSummary>,
        sets: List<ExerciseSetRow>,
        exercises: Map<String, Exercise>,
        food: List<DayKcal>,
        water: List<DayWater>,
        weights: List<Pair<Long, Double>>,
        targets: NutritionTargets,
        dayOf: (Long) -> Long,
    ): MonthReport {
        val days = month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay()
        val mine = sessions.filter { dayOf(it.startedAt) in days }
        val (inMonth, rest) = sets.partition { dayOf(it.startedAt) in days }
        val earlier = rest.filter { dayOf(it.startedAt) < days.first }.groupBy { it.set.exerciseId }
        val records = inMonth.groupBy { it.set.exerciseId }.mapNotNull { (id, rows) ->
            val e = exercises[id]?.takeIf { it.trackType == TrackType.WEIGHT_REPS } ?: return@mapNotNull null
            val before = earlier[id]?.maxOf { it.set.weight }?.takeIf { it > 0 } ?: return@mapNotNull null
            val now = rows.maxOf { it.set.weight }
            if (now > before) MonthRecord(e.name, now, before) else null
        }.sortedByDescending { it.weight / it.before }
        val kg = weights.filter { it.first in days }.sortedBy { it.first }
        return MonthReport(
            month = month,
            workouts = mine.size,
            // Тренировку, которую забыли завершить, во время в зале не берём.
            minutes = mine.map { ((it.finishedAt ?: it.startedAt) - it.startedAt - it.pausedMs).coerceAtLeast(0) }
                .filter { it <= IntakeLink.MAX_OPEN_MS }.sum() / 60_000,
            volume = mine.sumOf { it.volume },
            sets = mine.sumOf { it.sets },
            muscles = MuscleWeek.load(inMonth, exercises),
            records = records,
            proteinDays = food.count { it.epochDay in days && it.protein >= targets.protein },
            waterDays = water.count { it.epochDay in days && it.ml >= targets.waterMl },
            weight = if (kg.size >= 2) kg.first().second to kg.last().second else null,
        )
    }
}
