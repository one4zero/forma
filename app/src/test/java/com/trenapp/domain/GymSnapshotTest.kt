package com.trenapp.domain

import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import org.junit.Assert.assertEquals
import org.junit.Test

/** Программы для зала без акцента: слепок снят до появления тренировок дома, и меняться они не должны. */
class GymSnapshotTest {
    private fun dump(): String = buildString {
        for (goal in Goal.entries) for (exp in Experience.entries) for (days in 2..6) for (low in listOf(false, true)) {
            val limits = ConditioningLimits(intervalsAllowed = exp != Experience.BEGINNER, lowImpactOnly = low)
            val p = ProgramGenerator.generate(goal, exp, days, Catalog.all, limits)
            append("$goal $exp $days $low | ${p.name} | ${p.description}\n")
            p.days.forEach { d ->
                append("  ${d.name} | ${d.focus} | ${d.items.joinToString(" ") { "${it.exerciseId}:${it.sets}x${it.repsMin}-${it.repsMax}/${it.restSec}" }}\n")
            }
        }
    }

    @Test
    fun `gym programs stay exactly as they were`() {
        val file = Catalog.resource("gym_programs.txt")
        if (!file.exists()) file.writeText(dump())
        assertEquals(file.readText().replace("\r\n", "\n"), dump())
    }
}
