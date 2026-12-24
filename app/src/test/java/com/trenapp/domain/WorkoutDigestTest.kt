package com.trenapp.domain

import com.trenapp.data.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class WorkoutDigestTest {

    @Test
    fun `shares are whole and always add up to 100`() {
        val upper = WorkoutDigest(
            mapOf(
                Muscle.CHEST to 7.0, Muscle.FRONT_DELTS to 5.0, Muscle.TRICEPS to 3.5, Muscle.LATS to 7.0, Muscle.BICEPS to 6.5,
                Muscle.UPPER_BACK to 5.0, Muscle.REAR_DELTS to 3.5, Muscle.SIDE_DELTS to 3.0, Muscle.TRAPS to 1.5, Muscle.FOREARMS to 1.5,
            ),
        )
        assertEquals(100, upper.percents.sumOf { it.second })
        assertEquals(listOf(Muscle.CHEST to 16, Muscle.LATS to 16, Muscle.BICEPS to 15), upper.percents.take(3))
        assertEquals(1f, upper.strength.getValue(Muscle.LATS), 0f)
        assertEquals(0.5f, upper.strength.getValue(Muscle.TRICEPS), 1e-6f)
        // Любое число равных мышц: остаток раздаётся по единице, а не теряется.
        for (n in 1..MuscleWeek.shown.size) {
            val d = WorkoutDigest(MuscleWeek.shown.take(n).associateWith { 0.5 })
            assertEquals("мышц: $n", 100, d.percents.sumOf { it.second })
            assertTrue(d.percents.maxOf { it.second } - d.percents.minOf { it.second } <= 1)
        }
    }

    @Test
    fun `cardio and untouched muscles are left out`() {
        val d = WorkoutDigest(mapOf(Muscle.CARDIO to 3.0, Muscle.ABS to 2.0, Muscle.QUADS to 0.0))
        assertEquals(listOf(Muscle.ABS to 100), d.percents)
        assertTrue(WorkoutDigest(mapOf(Muscle.CARDIO to 3.0)).isEmpty)
        assertTrue(WorkoutDigest(emptyMap()).percents.isEmpty())
    }

    private fun ids(name: String): ByteArray = GZIPInputStream(File("src/main/assets/body/$name.ids").inputStream()).use { it.readBytes() }

    @Test
    fun `every muscle can be seen on the model`() {
        assertEquals("в карте номеров все мышцы", MuscleWeek.shown.toSet(), BodyModel.ORDER.toSet())
        val area = IntArray(32)
        for (name in listOf("front", "back")) {
            val ids = ids(name)
            assertEquals("размер карты $name", 600 * 1600, ids.size)
            ids.forEach { area[it.toInt() and 31]++ }
        }
        assertEquals("лишние номера", 0, area.drop(BodyModel.ORDER.size + 1).sum())
        BodyModel.ORDER.forEachIndexed { i, m -> assertTrue("$m почти не видно: ${area[i + 1]}", area[i + 1] > 2500) }
    }

    private val full = 7 shl 5

    /** Цифра — номер мышцы, точка — кожа. Свет везде одинаковый. */
    private fun side(vararg rows: String): BodySide {
        val ids = rows.joinToString("").map { (if (it == '.') 0 else full or (it - '0')).toByte() }.toByteArray()
        return BodySide(rows[0].length, rows.size, IntArray(ids.size) { 0xFF_C0_00_00.toInt() }, IntArray(ids.size) { 0x00_D0_FF_00 }, ids)
    }

    @Test
    fun `tap finds the nearest muscle within reach`() {
        val s = side("1....", ".....", "....2")
        assertEquals(Muscle.CHEST, s.muscleAt(0, 0))
        assertNull(s.muscleAt(1, 1))
        assertEquals(Muscle.CHEST, s.muscleAt(1, 1, reach = 2))
        assertEquals(Muscle.FRONT_DELTS, s.muscleAt(3, 2, reach = 1))
        assertNull(s.muscleAt(2, 1, reach = 1))
    }

    @Test
    fun `split figure takes the front on the left and the back on the right`() {
        val s = BodyModel.split(side("1111", "1111"), side("2222", "2222"), gap = 0)
        assertEquals(listOf(1, 1, 2, 2, 1, 1, 2, 2), s.ids.indices.map(s::idAt))
        val g = BodyModel.split(side("111111"), side("222222"), gap = 2)
        assertEquals("просвет поровну с двух сторон", listOf(1, 1, 0, 0, 2, 2), g.ids.indices.map(g::idAt))
        assertEquals("и прозрачный", 0, g.skin[2])
    }

    private val tones = listOf(0xF4C3BA, 0xDB5A4F, 0xA3191C)
    private fun red(c: Int) = c shr 16 and 255
    private fun green(c: Int) = c shr 8 and 255

    @Test
    fun `worked muscle is red and the harder it worked the darker it is`() {
        val s = side(*Array(12) { "111111222222" })
        val at = { x: Int -> 5 * 12 + x }
        val px = BodyPainter.paint(s, mapOf(Muscle.CHEST to 1f), tones)
        assertTrue("красная", red(px[at(2)]) > green(px[at(2)]) * 2)
        assertTrue("не работала — цвета кожи", red(px[at(10)]) < green(px[at(10)]) * 2)
        val weak = BodyPainter.paint(s, mapOf(Muscle.CHEST to 0.2f), tones)
        assertTrue("слабая светлее", green(weak[at(2)]) > green(px[at(2)]))
    }

    @Test
    fun `muscle fades into the tendon and the selected one gets an outline`() {
        val s = side(*Array(16) { "1111111111111111" })
        val solid = BodyPainter.paint(s, mapOf(Muscle.CHEST to 1f), tones)
        for (i in s.ids.indices) s.ids[i] = (3 shl 5 or 1).toByte()
        val thin = BodyPainter.paint(s, mapOf(Muscle.CHEST to 1f), tones)
        val mid = 8 * 16 + 8
        assertTrue("наполовину кожа", green(thin[mid]) > green(solid[mid]))

        val two = side(*Array(16) { "1111111122222222" })
        val white = 0xF5EFE6
        val plain = BodyPainter.paint(two, mapOf(Muscle.CHEST to 1f), tones)
        val picked = BodyPainter.paint(two, mapOf(Muscle.CHEST to 1f), tones, Muscle.CHEST, white)
        assertTrue("по границе светлая линия", green(picked[8 * 16 + 7]) > green(plain[8 * 16 + 7]) + 60)
        assertEquals("вдали от границы ничего не изменилось", plain[8 * 16 + 15], picked[8 * 16 + 15])
    }
}
