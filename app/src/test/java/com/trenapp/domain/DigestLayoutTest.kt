package com.trenapp.domain

import com.trenapp.data.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.random.Random

class DigestLayoutTest {

    /** Настоящие карты номеров; край фигуры берём по ним же: света (WebP) в этих тестах не прочитать. */
    private val guide: BodyGuide by lazy {
        fun side(name: String): BodySide {
            val ids = GZIPInputStream(File("src/main/assets/body/$name.ids").inputStream()).use { it.readBytes() }
            return BodySide(600, 1600, IntArray(ids.size) { if (ids[it].toInt() and 31 > 0) -1 else 0 }, IntArray(ids.size), ids)
        }
        BodyGuide(BodyModel.split(side("front"), side("back"), 6))
    }

    private fun text(font: Float) = DigestText(
        number = 19 * font,
        name = 12.5f * font,
        numberWidth = { "$it".length * 10.5f * font + 13 * font },
        nameWidth = { it.length * 6.6f * font },
    )

    private fun load(vararg p: Pair<Muscle, Number>) = WorkoutDigest(p.associate { it.first to it.second.toDouble() })

    private fun check(d: WorkoutDigest, width: Float, height: Float, font: Float): DigestPlan {
        val plan = DigestLayout.plan(d, guide, width, height, text(font))
        val scale = height / (guide.bottom - guide.top + 1)
        val case = "${d.percents}, поле $width × $height, шрифт $font"
        assertEquals("проценты сходятся: $case", 100, plan.labels.sumOf { it.percent } + plan.restPercent)
        assertEquals("мышца названа один раз: $case", d.percents.size, (plan.labels.map { it.muscle } + plan.rest.map { it.first }).distinct().size)
        plan.labels.groupBy { it.left }.forEach { (left, side) ->
            assertTrue("не больше трёх: $case", side.size <= DigestLayout.MAX_SIDE)
            val half = if (left) 0 else 1
            side.sortedBy { it.top }.zipWithNext { a, b -> assertTrue("подписи не наезжают: $case", b.top >= a.bottom + 8) }
            side.forEach { l ->
                assertTrue("в пределах поля: $case", l.top >= 0 && l.bottom <= height)
                val end = l.line.last()
                val fromAxis = if (left) width / 2 - end.x else end.x - width / 2
                val m = guide.muscleAt(half, (fromAxis / scale).toInt(), (end.y / scale).toInt() + guide.top)
                assertEquals("линия кончается на своей мышце: $case", l.muscle, m)
                val reach = guide.reach(half, (l.top / scale).toInt() + guide.top, (l.bottom / scale).toInt() + guide.top) * scale
                assertTrue("текст не лежит на теле: $case", width / 2 - reach >= l.width)
                if (left && plan.rest.isNotEmpty()) assertTrue("не на строке «ещё»: $case", l.bottom <= plan.restTop)
            }
            for (a in side) for (b in side) if (a !== b) {
                for (p in a.line.zipWithNext()) for (q in b.line.zipWithNext()) {
                    assertTrue("линии не пересекаются: $case", !DigestLayout.cross(p.first, p.second, q.first, q.second))
                }
            }
        }
        return plan
    }

    @Test
    fun `upper body day names the main muscles on both sides`() {
        val d = load(
            Muscle.CHEST to 7, Muscle.FRONT_DELTS to 5, Muscle.TRICEPS to 3.5, Muscle.LATS to 7, Muscle.BICEPS to 6.5,
            Muscle.UPPER_BACK to 5, Muscle.REAR_DELTS to 3.4, Muscle.SIDE_DELTS to 3, Muscle.TRAPS to 1.5, Muscle.FOREARMS to 1.5,
        )
        val plan = check(d, 360f, 566f, 1f)
        assertEquals(setOf(Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.BICEPS), plan.labels.filter { it.left }.map { it.muscle }.toSet())
        assertEquals(setOf(Muscle.LATS, Muscle.UPPER_BACK, Muscle.TRICEPS), plan.labels.filter { !it.left }.map { it.muscle }.toSet())
        assertEquals(4, plan.rest.size)
    }

    @Test
    fun `single muscle and nearly equal muscles are fine`() {
        assertEquals(1, check(load(Muscle.CALVES to 5), 360f, 566f, 1f).labels.size)
        val all = check(WorkoutDigest(MuscleWeek.shown.associateWith { 1.0 }), 360f, 566f, 1f)
        assertTrue("подписано шесть из девятнадцати", all.labels.size in 4..6 && all.rest.size == MuscleWeek.shown.size - all.labels.size)
    }

    @Test
    fun `any workout fits on small screens and with large fonts`() {
        val r = Random(5)
        val sizes = listOf(Triple(360f, 566f, 1f), Triple(361f, 500f, 1.15f), Triple(328f, 460f, 1.3f), Triple(288f, 420f, 1.3f), Triple(361f, 520f, 1.5f))
        repeat(60) { i ->
            val muscles = MuscleWeek.shown.shuffled(r).take(1 + r.nextInt(12))
            val (w, h, font) = sizes[i % sizes.size]
            check(WorkoutDigest(muscles.associateWith { 1 + r.nextInt(12) / 2.0 }), w, h, font)
        }
    }
}
