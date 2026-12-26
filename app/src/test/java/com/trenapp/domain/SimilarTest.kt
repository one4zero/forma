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
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SimilarTest {
    private fun JSONArray?.muscles() = if (this == null) emptyList() else (0 until length()).map { Muscle.valueOf(getString(it)) }

    /** Настоящий каталог приложения: проверяем то, что увидит человек. */
    private val all: List<Exercise> = run {
        val file = listOf("src/main/assets/data/exercises.json", "app/src/main/assets/data/exercises.json").map(::File).first { it.exists() }
        val items = JSONObject(file.readText()).getJSONArray("exercises")
        (0 until items.length()).map { items.getJSONObject(it) }.map { o ->
            Exercise(
                o.getString("id"), o.getString("name"), BodyPart.valueOf(o.getString("bodyPart")),
                o.getJSONArray("primary").muscles(), o.optJSONArray("secondary").muscles(),
                Equipment.valueOf(o.getString("equipment")), Mechanic.valueOf(o.getString("mechanic")),
                Level.valueOf(o.optString("level", "BEGINNER")), TrackType.valueOf(o.optString("track", "WEIGHT_REPS")),
                8, 12, 2.5, emptyList(), emptyList(), emptyList(), isCustom = false, highImpact = o.optBoolean("highImpact", false),
            )
        }
    }

    private fun ids(id: String) = all.first { it.id == id }.let { e -> Similar.of(e, HomeKit.swaps(e, all, Setup())).map { it.exercise.id } }

    @Test
    fun `bench press is replaced by other presses first`() {
        val list = ids("barbell_bench_press")
        assertEquals(setOf("dumbbell_bench_press", "machine_chest_press"), list.take(2).toSet())
        assertTrue("push_up" in list)
        assertFalse("overhead_press" in list)
    }

    @Test
    fun `the same machine twin and squat family are found`() {
        assertEquals("seated_calf_raise", ids("standing_calf_raise").first())
        assertTrue("leg_press" in ids("barbell_back_squat"))
        assertTrue("lat_pulldown" in ids("pull_up"))
        // Главная мышца та же, хотя движение другое.
        assertTrue("lat_pulldown" in ids("straight_arm_pulldown"))
    }

    @Test
    fun `nothing is invented when there is no close match`() {
        assertEquals(emptyList<String>(), ids("hip_adduction"))
        assertEquals(emptyList<String>(), ids("dumbbell_shrug"))
    }

    @Test
    fun `cardio is offered only cardio of the same kind`() {
        assertEquals(setOf("treadmill_incline_walk", "rowing_machine", "elliptical"), ids("stationary_bike").toSet())
        assertTrue(ids("burpee").none { it == "elliptical" })
        all.filter { it.bodyPart != BodyPart.CARDIO }.forEach { e ->
            assertTrue(e.id, Similar.of(e, all).none { it.exercise.bodyPart == BodyPart.CARDIO || it.exercise.id == e.id })
        }
    }

    private fun we(order: Int, vararg doneAt: Long?) = WorkoutExercise(
        all[order], order,
        doneAt.mapIndexed { i, at ->
            WorkoutSetEntity(id = order * 10L + i, sessionId = 1, exerciseId = all[order].id, exerciseOrder = order, setIndex = i, isDone = at != null, completedAt = at)
        },
        8, 12, 90,
    )

    @Test
    fun `the exercise number follows the order they were started in, not the place in the list`() {
        // Сделали 1-е и 7-е, теперь выбрали 6-е: для человека оно третье.
        val w = ActiveWorkout(
            WorkoutSessionEntity(id = 1, ruTitle = "День", startedAt = 0),
            listOf(we(0, 100, 200), we(1, null), we(2, null), we(3, null), we(4, null), we(5, null, null), we(6, 300), we(7, null)),
        )
        assertEquals(3, w.ordinal(w.exercises[5]))
        // Вернулись к начатому раньше: номер у него прежний.
        assertEquals(1, w.ordinal(w.exercises[0]))
        assertEquals(2, w.ordinal(w.exercises[6]))
    }
}
