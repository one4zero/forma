package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseCapsuleTest {

    @Test
    fun parsesHeartRatePacket() {
        // Флаги 0: пульс одним байтом.
        assertEquals(72, HrMath.parse(byteArrayOf(0x00, 72)))
        // Бит 0: пульс двумя байтами, младший первым. 0x00B4 = 180.
        assertEquals(180, HrMath.parse(byteArrayOf(0x01, 0xB4.toByte(), 0x00)))
        // Байт 200 без знака, не −56.
        assertEquals(200, HrMath.parse(byteArrayOf(0x16, 0xC8.toByte(), 0x10, 0x02)))
        assertNull(HrMath.parse(byteArrayOf(0x00)))
        assertNull(HrMath.parse(byteArrayOf(0x01, 0x10)))
        // Датчик не на теле шлёт 0: не пульс.
        assertNull(HrMath.parse(byteArrayOf(0x00, 0x00)))
    }

    @Test
    fun summarizesOnlyInsideWindow() {
        val s = listOf(0L to 90, 1000L to 120, 2000L to 130, 3000L to 140, 4000L to 200, 9000L to 60)
        val sum = HrMath.summarize(s, 1000, 4000)!!
        assertEquals(130, sum.avg) // 120, 130, 140 по секунде каждый
        assertEquals(200, sum.max)
        assertNull(HrMath.summarize(s, 8000, 10000)) // один замер — мало
    }

    @Test
    fun sparseWatchSamplesWeighByTime() {
        // Часы пишут раз в минуту, а между — частые замеры: средний по времени, а не по количеству.
        val s = buildList {
            add(0L to 100)
            (1..59).forEach { add(60_000L + it * 1000L to 160) }
            add(120_000L to 160)
        }
        val sum = HrMath.summarize(s, 0, 120_000)!!
        assertTrue("средний ${sum.avg}", sum.avg in 125..135)
        assertEquals(160, sum.max)
    }

    @Test
    fun capsuleCountsDownAndSaysGo() {
        val rest = CapsuleState.Rest(endsAt = 100_000, totalMs = 90_000)
        val mid = CapsuleText.face(rest, nowElapsed = 55_000, nowWall = 0)
        assertEquals("0:45", mid.text)
        assertEquals(0.5f, mid.fraction!!, 0.01f)
        assertEquals("0:01", CapsuleText.face(rest, 99_500, 0).text)
        val over = CapsuleText.face(rest, 100_000, 0)
        assertEquals("Пора", over.text)
        assertTrue(over.accent)
    }

    @Test
    fun capsuleShowsWorkoutTimeAndPause() {
        assertEquals("1:02:05", CapsuleText.face(CapsuleState.Workout(startedWall = 0), 0, 3_725_000).text)
        assertEquals("2:00", CapsuleText.face(CapsuleState.Stopwatch(startedAt = 10_000), 130_000, 0).text)
        assertEquals("Пауза", CapsuleText.face(CapsuleState.Paused, 0, 0).text)
    }

    @Test
    fun cardioSummaryIncludesPulse() {
        val set = com.trenapp.data.db.WorkoutSetEntity(
            sessionId = 1, exerciseId = "treadmill_incline_walk", exerciseOrder = 0, setIndex = 0,
            durationSec = 1200, speedKmh = 5.5, incline = 10.0, isDone = true, hrAvg = 128, hrMax = 151,
        )
        assertEquals("5,5 км/ч, наклон 10%, пульс 128, макс. 151", CardioFields.describe(set, CardioFields.of(set.exerciseId)))
        assertEquals("5,5 км/ч, наклон 10%", CardioFields.describe(set.copy(hrAvg = null, hrMax = null), CardioFields.of(set.exerciseId)))
        assertEquals("пульс 128, макс. 151", CardioFields.describe(set.copy(speedKmh = 0.0, incline = 0.0), CardioFields.of(set.exerciseId)))
    }
}
