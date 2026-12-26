package com.trenapp.domain

import com.trenapp.data.db.SessionStamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * День недели для столбиков на «Главной».
 * @param minutes сколько длились тренировки дня без пауз; null — тренировки не было
 * @param planned сколько займёт ближайшая тренировка по плану, если она в этот день
 */
data class WeekDay(val date: LocalDate, val minutes: Int?, val planned: Int? = null)

/** Семь дней с [monday]. [sessions] — завершённые тренировки, [next] — день ближайшей по плану. */
fun weekLoad(
    sessions: List<SessionStamp>,
    monday: LocalDate,
    next: LocalDate?,
    nextMinutes: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): List<WeekDay> {
    val byDay = sessions.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
    return (0L..6L).map { i ->
        val date = monday.plusDays(i)
        val minutes = byDay[date]?.sumOf { it.activeMinutes() }
        WeekDay(date, minutes, nextMinutes.takeIf { minutes == null && date == next })
    }
}

/** Длительность без пауз в целых минутах, как в итогах тренировки. Ноль над столбиком выглядел бы ошибкой, поэтому не меньше одной. */
private fun SessionStamp.activeMinutes(): Int = (((finishedAt ?: startedAt) - startedAt - pausedMs).coerceAtLeast(0) / 60_000).toInt().coerceAtLeast(1)
