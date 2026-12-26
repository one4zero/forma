package com.trenapp.domain

import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ActiveWorkout
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.WorkoutExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTextTest {
    private fun ex(id: String, name: String) = Exercise(
        id, name, BodyPart.CHEST, listOf(Muscle.CHEST), emptyList(), Equipment.BARBELL, Mechanic.COMPOUND, Level.BEGINNER,
        TrackType.WEIGHT_REPS, 8, 12, 2.5, emptyList(), emptyList(), emptyList(), isCustom = false,
    )

    private fun sets(order: Int, done: Int, total: Int, base: Long) = (0 until total).map { i ->
        WorkoutSetEntity(id = base + i, sessionId = 1, exerciseId = "e$order", exerciseOrder = order, setIndex = i, isDone = i < done)
    }

    private val wall = 1_700_000_000_000L
    private val elapsed = 5_000_000L

    private fun workout(paused: Boolean = false) = ActiveWorkout(
        WorkoutSessionEntity(
            id = 1, ruTitle = "Верх А", startedAt = wall - 30 * 60_000L, pausedMs = 60_000L,
            pausedAt = if (paused) wall - 10_000L else null,
        ),
        listOf(
            WorkoutExercise(ex("e0", "Жим лёжа"), 0, sets(0, 2, 4, 100), 8, 12, 120),
            WorkoutExercise(ex("e1", "Тяга штанги"), 1, sets(1, 0, 3, 200), 8, 12, 90),
        ),
    )

    @Test
    fun `rest counts down to its end on the wall clock`() {
        val rest = RestState(endsAt = elapsed + 45_000, totalMs = 120_000, startedAt = elapsed - 75_000, setId = 101, exerciseOrder = 0, exerciseName = "Жим лёжа")
        val c = LiveText.content(workout(), rest, null, elapsed, wall)
        assertEquals("Отдых", c.title)
        assertEquals("Дальше: Жим лёжа, подход 3 из 4", c.text)
        assertEquals(wall + 45_000, c.chronoAt)
        assertTrue(c.countDown)
        assertTrue(c.resting)
        assertNull(c.chip) // в чипе идёт обратный отсчёт
        assertEquals(2, c.done)
        assertEquals(7, c.total)
    }

    @Test
    fun `finished rest asks to continue and counts up`() {
        val rest = RestState(endsAt = elapsed - 5_000, totalMs = 120_000, startedAt = elapsed - 125_000, setId = 101, exerciseOrder = 0, exerciseName = "Жим лёжа")
        val c = LiveText.content(workout(), rest, null, elapsed, wall)
        assertEquals("Отдых закончился", c.title)
        assertEquals("Пора: Жим лёжа, подход 3 из 4", c.text)
        assertEquals("Пора", c.chip)
        assertFalse(c.countDown)
        assertFalse(c.resting)
        assertTrue(c.restOver)
    }

    @Test
    fun `without rest it shows workout time without pauses and the next set`() {
        val c = LiveText.content(workout(), null, null, elapsed, wall)
        assertEquals("Верх А", c.title)
        assertEquals("Подходов 2 из 7. Дальше: Жим лёжа, подход 3 из 4", c.text)
        assertEquals(wall - 30 * 60_000L + 60_000L, c.chronoAt)
        assertFalse(c.countDown)
    }

    @Test
    fun `paused workout has no timer and a short chip`() {
        val c = LiveText.content(workout(paused = true), null, null, elapsed, wall)
        assertNull(c.chronoAt)
        assertEquals("Пауза", c.chip)
        assertTrue(c.title.endsWith("пауза"))
    }

    @Test
    fun `timed set shows a stopwatch from its start`() {
        val watch = StopwatchState(setId = 200, targetSec = 60, startedAt = elapsed - 20_000, accumulatedMs = 5_000)
        val c = LiveText.content(workout(), null, watch, elapsed, wall)
        assertEquals("Подход на время", c.title)
        assertEquals("Тяга штанги, цель 60 с", c.text)
        assertEquals(wall - 25_000, c.chronoAt)
        // Кардио: минуты, а не «1800 с».
        val run = LiveText.content(workout(), null, watch.copy(targetSec = 1800), elapsed, wall)
        assertEquals("Тяга штанги, цель 30:00", run.text)
    }

    @Test
    fun `every notification has its own id`() {
        // Одинаковый номер затирает: так тихое уведомление тренировки съедало сигнал «Отдых закончился».
        val ids = listOf(WorkoutLive.ID, WorkoutLive.ID_QUIET, Signals.REST_ID, Signals.TARGET_ID)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `exercise stays open until it is finished by hand`() {
        val ready = WorkoutExercise(ex("e0", "Жим лёжа"), 0, sets(0, 2, 2, 100), 8, 12, 120)
        assertTrue(ready.isComplete)
        assertFalse(ready.isFinished)
        assertTrue(ready.copy(closed = true).isFinished)
        // Завершили, а потом добавили подход: снова в работе.
        assertFalse(ready.copy(closed = true, sets = sets(0, 2, 3, 100)).isFinished)
        val session = WorkoutSessionEntity(id = 1, ruTitle = "Верх А", startedAt = wall, closedExercises = "0,3")
        assertEquals(setOf(0, 3), session.closedOrders)
        assertEquals(emptySet<Int>(), session.copy(closedExercises = "").closedOrders)
        assertFalse(ActiveWorkout(session, listOf(ready)).allFinished)
        assertTrue(ActiveWorkout(session, listOf(ready.copy(closed = true))).allFinished)
    }

    @Test
    fun `all sets done asks to finish the workout`() {
        val w = workout().copy(exercises = listOf(WorkoutExercise(ex("e0", "Жим лёжа"), 0, sets(0, 2, 2, 100), 8, 12, 120)))
        assertEquals("Всё сделано: завершите тренировку", LiveText.content(w, null, null, elapsed, wall).title)
        assertEquals("Верх А", LiveText.content(w.copy(exercises = emptyList()), null, null, elapsed, wall).title)
    }
}
