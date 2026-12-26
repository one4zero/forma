package com.trenapp.domain

import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import org.json.JSONObject
import java.io.File

/** Настоящий каталог приложения для проверок. */
object Catalog {
    val json: JSONObject by lazy {
        JSONObject(listOf("src/main/assets/data/exercises.json", "app/src/main/assets/data/exercises.json").map(::File).first { it.exists() }.readText())
    }

    val all: List<Exercise> by lazy {
        val items = json.getJSONArray("exercises")
        (0 until items.length()).map { items.getJSONObject(it) }.map { o ->
            fun arr(name: String) = o.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val reps = o.getJSONArray("reps")
            Exercise(
                id = o.getString("id"), name = o.getString("name"), bodyPart = BodyPart.valueOf(o.getString("bodyPart")),
                primary = arr("primary").map { Muscle.valueOf(it) }, secondary = arr("secondary").map { Muscle.valueOf(it) },
                equipment = Equipment.valueOf(o.getString("equipment")), mechanic = Mechanic.valueOf(o.getString("mechanic")),
                level = Level.valueOf(o.optString("level", "BEGINNER")), trackType = TrackType.valueOf(o.optString("track", "WEIGHT_REPS")),
                repsMin = reps.getInt(0), repsMax = reps.getInt(1), weightStep = o.optDouble("step", 2.5),
                steps = arr("steps"), tips = arr("tips"), mistakes = arr("mistakes"), isCustom = false,
                cautions = arr("cautions"), highImpact = o.optBoolean("highImpact", false),
            )
        }
    }

    val byId: Map<String, Exercise> by lazy { all.associateBy { it.id } }

    fun resource(name: String): File = listOf("src/test/resources/$name", "app/src/test/resources/$name").map(::File).let { l -> l.firstOrNull { it.exists() } ?: l.first { it.parentFile!!.exists() } }
}
