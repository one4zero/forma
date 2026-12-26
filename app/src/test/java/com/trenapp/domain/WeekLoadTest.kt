package com.trenapp.domain

import com.trenapp.data.db.SessionStamp
import com.trenapp.ui.hoursMinutes
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WeekLoadTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val monday = LocalDate.of(2026, 12, 21)

    private fun session(day: Int, hour: Int, minutes: Int, paused: Int = 0): SessionStamp {
        val start = LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()
        return SessionStamp(day * 100L + hour, "Верх А", start, start + minutes * 60_000L, paused * 60_000L)
    }

    @Test
    fun `минуты за день складываются и считаются без пауз`() {
        val week = weekLoad(listOf(session(21, 9, 58), session(23, 9, 70, paused = 8), session(23, 19, 20)), monday, null, 0, zone)
        assertEquals(listOf(58, null, 82, null, null, null, null), week.map { it.minutes })
        assertEquals(monday.plusDays(6), week.last().date)
        assertEquals(1, weekLoad(listOf(session(21, 9, 0)), monday, null, 0, zone)[0].minutes)
    }

    @Test
    fun `ближайшая тренировка видна только в свой день и пока её не сделали`() {
        val saturday = monday.plusDays(5)
        assertEquals(listOf(5), weekLoad(emptyList(), monday, saturday, 55, zone).mapIndexedNotNull { i, d -> i.takeIf { d.planned == 55 } })
        assertEquals(null, weekLoad(listOf(session(26, 9, 40)), monday, saturday, 55, zone)[5].planned)
        // Следующая тренировка уже на другой неделе.
        assertEquals(0, weekLoad(emptyList(), monday, monday.plusDays(7), 55, zone).count { it.planned != null })
    }

    @Test
    fun `часы и минуты словами`() {
        assertEquals(listOf("0 мин", "51 мин", "2 ч", "2 ч 51 мин"), listOf(0, 51, 120, 171).map(::hoursMinutes))
    }
}
