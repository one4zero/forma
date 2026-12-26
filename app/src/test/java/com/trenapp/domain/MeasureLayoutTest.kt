package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class MeasureLayoutTest {
    private val ids by lazy { GZIPInputStream(File("src/main/assets/body/front.ids").inputStream()).use { it.readBytes() } }

    @Test
    fun `каждое место подписано один раз`() {
        assertEquals(BodySite.entries.toSet(), MeasureLayout.marks.map { it.site }.toSet())
        assertEquals(BodySite.entries.size, MeasureLayout.marks.size)
    }

    @Test
    fun `лента лежит на теле от края до края`() {
        fun body(x: Int, y: Int) = ids[y * MeasureLayout.WIDTH + x].toInt() and 31 > 0
        // На карте только мышцы: у шеи и передней стороны голени своего номера нет.
        MeasureLayout.marks.filter { it.site != BodySite.NECK && it.site != BodySite.CALF }.forEach { m ->
            val on = (m.from..m.to).count { body(it, m.y) }.toDouble() / (m.to - m.from + 1)
            assertTrue("${m.site}: на теле $on", on > 0.8)
        }
    }

    @Test
    fun `подписи не наезжают и стоят в поле`() {
        listOf(true, false).forEach { left ->
            val own = MeasureLayout.marks.filter { it.left == left }
            assertEquals("сверху вниз", own.map { it.y }.sorted(), own.map { it.y })
            for (label in 30..60 step 5) {
                val tops = MeasureLayout.tops(own.map { it.y * 340f / 1600 - 10 }, label.toFloat(), 4f, 340f)
                assertNotNull("$label", tops)
                tops!!.zipWithNext { a, b -> assertTrue("$label", b - a >= label + 4 - 0.01f) }
                assertTrue(tops.first() >= 0 && tops.last() + label <= 340.01f)
            }
        }
        assertNull(MeasureLayout.tops(listOf(0f, 100f, 200f, 300f), 90f, 4f, 340f))
        assertEquals(listOf(10f, 60f), MeasureLayout.tops(listOf(10f, 60f), 40f, 4f, 340f))
    }
}
