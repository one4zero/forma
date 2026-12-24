package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class TiltFilterTest {

    /** Датчик тяжести у телефона, который держат под углом [pitch] и повернули вбок на [roll] градусов. */
    private fun TiltFilter.hold(pitch: Double, roll: Double, times: Int): Pair<Float, Float> {
        val p = pitch * PI / 180
        val r = roll * PI / 180
        var out = 0f to 0f
        repeat(times) { out = next((-9.81 * sin(r)).toFloat(), (9.81 * cos(r) * cos(p)).toFloat(), (9.81 * cos(r) * sin(p)).toFloat()) }
        return out
    }

    @Test
    fun `resting phone gives no tilt in any position`() {
        // Стоя, сидя, лёжа на спине и лёжа на боку: отсчёт от того, как держат.
        for ((pitch, roll) in listOf(80.0 to 0.0, 40.0 to 5.0, 130.0 to 0.0, 60.0 to 70.0)) {
            val (x, y) = TiltFilter().hold(pitch, roll, 5)
            assertEquals(0f, x, 1e-3f)
            assertEquals(0f, y, 1e-3f)
        }
    }

    @Test
    fun `tilt follows the hand and stays within one`() {
        val f = TiltFilter()
        f.hold(50.0, 0.0, 5)
        val (right, _) = f.hold(50.0, 15.0, 6)
        assertTrue("наклон вправо виден сразу: $right", right > 0.4f)
        val (more, _) = f.hold(50.0, 85.0, 20)
        assertTrue("не выходит за единицу: $more", more in 0.5f..1f)
    }

    @Test
    fun `new position becomes the resting one`() {
        val f = TiltFilter()
        f.hold(30.0, 0.0, 5)
        f.hold(55.0, 0.0, 6)
        val (x, y) = f.hold(55.0, 0.0, 300)
        assertTrue("за 18 секунд привык: $x $y", abs(x) < 0.02f && abs(y) < 0.02f)
    }

    @Test
    fun `free fall and a turn past the vertical do not jerk`() {
        val f = TiltFilter()
        val before = f.hold(175.0, 0.0, 30)
        assertEquals("без тяжести ничего не меняется", before, f.next(0f, 0f, 0f))
        val (_, y) = f.hold(-175.0, 0.0, 1)
        assertTrue("через 180° — это 10°, а не 350°: $y", y in 0f..0.3f)
    }
}
