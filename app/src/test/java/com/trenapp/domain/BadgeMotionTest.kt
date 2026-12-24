package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Движение значков подбирали глазами в tools/badges/src: здесь его перенос на Kotlin сверяется с отсчётами оттуда. */
class BadgeMotionTest {
    private val rows = javaClass.getResource("/badge_motion.csv")!!.readText().trim().lines().map { it.split(';') }

    @Test
    fun `кадры совпадают с задуманными`() {
        assertTrue(rows.isNotEmpty())
        for (r in rows) {
            val at = "${r[0]} t=${r[1]}"
            val pose = BadgeMotion.reveal(r[0], r[1].toFloat())
            val n = r[2].numbers()
            assertEquals("$at поворот", n[0], pose.yaw, .05f)
            assertEquals("$at наклон", n[1], pose.pitch, .01f)
            assertEquals("$at размер", n[2], pose.zoom, .001f)
            assertEquals("$at блик", n[3], pose.glintPower, .02f)
            assertEquals("$at блик x", n[4], cos(pose.glint * PI / 180).toFloat(), .002f)
            assertEquals("$at блик y", n[5], sin(pose.glint * PI / 180).toFloat(), .002f)
            for (part in r.drop(3)) {
                val (name, values) = part.split('=')
                val v = values.split(',')
                val l = pose.layers.getValue(name)
                assertEquals("$at $name поворот", v[0].toFloat(), l.rot, .02f)
                assertEquals("$at $name dx", v[1].toFloat(), l.dx, .0005f)
                assertEquals("$at $name dy", v[2].toFloat(), l.dy, .0005f)
                assertEquals("$at $name подъём", v[3].toFloat(), l.lift, .0005f)
                assertEquals("$at $name эмаль", v[4].toFloat(), l.fill, .0005f)
                assertEquals("$at $name волна", v[5].toFloat(), l.wave, .0005f)
                if (v[6].isEmpty()) assertEquals("$at $name свет", null, l.glow) else assertEquals("$at $name свет", v[6].toFloat(), l.glow!!, .0005f)
            }
        }
    }

    @Test
    fun `в конце значок стоит как в покое`() {
        for (id in rows.map { it[0] }.distinct()) {
            val pose = BadgeMotion.reveal(id, BadgeMotion.REVEAL + .4f)
            assertEquals(id, 0f, pose.yaw, .8f)
            assertEquals(id, 1f, pose.zoom, .005f)
            assertEquals(id, 1f, pose.alpha, 0f)
            assertEquals(id, 0f, pose.glintPower, 0f)
            for ((name, l) in pose.layers) {
                assertEquals("$id $name", 0f, l.rot, 1.2f)
                assertEquals("$id $name", 0f, l.dx, .002f)
                assertEquals("$id $name", 0f, l.dy, .002f)
                assertEquals("$id $name", 0f, l.lift, .002f)
                assertEquals("$id $name", 2f, l.fill, 0f)
                assertEquals("$id $name", 0f, l.wave, .001f)
            }
        }
    }

    @Test
    fun `оборот виден за ребром`() {
        assertFalse(BadgePose(yaw = 89f).back)
        assertTrue(BadgePose(yaw = 91f).back)
        assertTrue(BadgePose(yaw = 180f).back)
        assertFalse(BadgePose(yaw = 271f).back)
        assertFalse(BadgePose(yaw = 360f).back)
    }

    private fun String.numbers() = split(',').map { it.toFloat() }
}
