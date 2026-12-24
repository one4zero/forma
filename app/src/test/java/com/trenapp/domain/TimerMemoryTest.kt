package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerMemoryTest {
    private val rest = RestState(endsAt = 500_000, totalMs = 120_000, startedAt = 380_000, setId = 7, exerciseOrder = 2, exerciseName = "Жим; лёжа")
    private val watch = StopwatchState(setId = 9, targetSec = 1800, startedAt = 100_000, accumulatedMs = 5_000, paused = false)

    @Test
    fun `таймеры читаются такими же, какими записаны`() {
        val m = TimerMemory(rest, watch, boot = 3, offset = 1_000_000)
        assertEquals(m, TimerMemory.decode(m.encode()))
        val paused = TimerMemory(rest.copy(frozenLeftMs = -40), null, 3, 5)
        assertEquals(paused, TimerMemory.decode(paused.encode()))
    }

    @Test
    fun `после перезагрузки время пересчитывается по часам телефона`() {
        val m = TimerMemory(rest, watch, boot = 3, offset = 1_000_000)
        assertEquals(m, m.at(3, 999_000))
        // Телефон перезагрузили: elapsedRealtime начался заново, поэтому разница с часами выросла.
        val moved = m.at(4, 1_450_000)
        assertEquals(50_000L, moved.rest?.endsAt)
        assertEquals(-70_000L, moved.rest?.startedAt)
        assertEquals(-350_000L, moved.watch?.startedAt)
    }

    @Test
    fun `чужая или старая запись не роняет`() {
        listOf("", "мусор", "1\u001F2", "2\u001F0\u001F0\u001F\u001F", "1\u001F0\u001F0\u001F1;2\u001F").forEach { assertNull(TimerMemory.decode(it)) }
    }

    @Test
    fun `конец забытой тренировки это последний подход`() {
        val min = 60_000L
        // Обычная: конец сейчас.
        assertEquals(70 * min to 5 * min, WorkoutEnd.of(0, 65 * min, 5 * min, 70 * min))
        // Забыли на сутки.
        assertEquals(65 * min to 5 * min, WorkoutEnd.of(0, 65 * min, 5 * min, 1500 * min))
        // Поставили на паузу после последнего подхода и вернулись через три часа.
        assertEquals(250 * min to 180 * min, WorkoutEnd.of(0, 65 * min, 180 * min, 250 * min))
        assertEquals(500 * min to 0L, WorkoutEnd.of(0, null, 0, 500 * min))
    }

    @Test
    fun `пульс за часть кардио итогом не считается`() {
        val to = 30 * 60_000L
        val all = (0..30).map { it * 60_000L to 130 }
        assertTrue(HrMath.covers(all, 0, to))
        assertFalse(HrMath.covers(all.take(16), 0, to))
        assertFalse(HrMath.covers(all.takeLast(5), 0, to))
        assertFalse(HrMath.covers(emptyList(), 0, to))
        // Короткое кардио: запас не больше пятой части.
        assertTrue(HrMath.covers(listOf(10_000L to 100, 60_000L to 110, 115_000L to 120), 0, 120_000))
        assertFalse(HrMath.covers(listOf(50_000L to 100, 60_000L to 110, 115_000L to 120), 0, 120_000))
    }
}
