package com.trenapp.domain

import com.trenapp.data.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownTest {

    @Test
    fun `растяжки идут от самых нагруженных мышц и не повторяются`() {
        val load = Cooldown.load(
            listOf(
                Triple(listOf(Muscle.QUADS, Muscle.GLUTES), listOf(Muscle.HAMSTRINGS), 4),
                Triple(listOf(Muscle.SIDE_DELTS), emptyList(), 3),
                Triple(listOf(Muscle.REAR_DELTS), emptyList(), 2),
            ),
        )
        val list = Cooldown.stretches(load)
        assertTrue(list[0].startsWith("Передняя поверхность бедра"))
        assertTrue(list[1].startsWith("Ягодицы"))
        // Средняя и задняя дельта растягиваются одним упражнением: в списке оно один раз.
        assertEquals(1, list.count { it.startsWith("Плечи") })
        assertEquals(list.size, list.distinct().size)
    }

    @Test
    fun `не больше пяти растяжек`() {
        val load = Muscle.entries.associateWith { 1.0 }
        assertEquals(Cooldown.MAX_STRETCHES, Cooldown.stretches(load).size)
    }

    @Test
    fun `после одного кардио — растяжка ног`() {
        val list = Cooldown.stretches(mapOf(Muscle.CARDIO to 3.0))
        assertEquals(3, list.size)
        assertTrue(list.any { it.startsWith("Икры") })
    }

    @Test
    fun `заминка начинается со спокойной ходьбы и кончается советом, как держать`() {
        val steps = Cooldown.steps(mapOf(Muscle.CHEST to 3.0))
        assertEquals(Cooldown.CALM, steps.first())
        assertEquals(Cooldown.HOLD, steps.last())
        assertTrue(steps[1].startsWith("Грудные"))
    }
}
