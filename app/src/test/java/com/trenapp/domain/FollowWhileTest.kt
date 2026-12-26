package com.trenapp.domain

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Служба тренировки обязана остановиться сразу, как тренировка завершена или отменена. */
class FollowWhileTest {
    @Test
    fun `ends as soon as the value is gone`() = runBlocking {
        val workout = MutableStateFlow<String?>("идёт")
        var started = 0
        val job = launch {
            // Шаг ждёт бесконечно, как ожидание забытой тренировки.
            val left: String? = workout.followWhile({ it != null }) { started++; awaitCancellation() }
            assertNull(left)
        }
        while (started == 0) yield()
        workout.value = null
        withTimeout(2_000) { job.join() }
        assertEquals(1, started)
    }

    @Test
    fun `a new value restarts the step and its result is returned`() = runBlocking {
        val workout = MutableStateFlow<String?>("разминка")
        val seen = mutableListOf<String?>()
        var left: String? = null
        val job = launch {
            left = workout.followWhile({ it != null }) { seen += it; if (it == "брошена") "id" else awaitCancellation() }
        }
        while (seen.isEmpty()) yield()
        workout.value = "брошена"
        withTimeout(2_000) { job.join() }
        assertEquals(listOf<String?>("разминка", "брошена"), seen)
        assertEquals("id", left)
    }

    @Test
    fun `nothing to follow ends at once`() = runBlocking {
        val left: String? = withTimeout(2_000) { MutableStateFlow<String?>(null).followWhile({ it != null }) { awaitCancellation() } }
        assertNull(left)
    }
}
