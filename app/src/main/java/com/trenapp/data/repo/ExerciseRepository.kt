package com.trenapp.data.repo

import com.trenapp.i18n.tr
import android.content.Context
import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.ExerciseEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.ProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Exercise(
    val id: String,
    val name: String,
    val bodyPart: BodyPart,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val equipment: Equipment,
    val mechanic: Mechanic,
    val level: Level,
    val trackType: TrackType,
    val repsMin: Int,
    val repsMax: Int,
    val weightStep: Double,
    val steps: List<String>,
    val tips: List<String>,
    val mistakes: List<String>,
    val isCustom: Boolean,
    val cautions: List<String> = emptyList(),
    val highImpact: Boolean = false,
)

/** Кардио-интервалы: раунды «работа — отдых» по секундам. */
val Exercise.isInterval: Boolean get() = bodyPart == BodyPart.CARDIO && trackType == TrackType.TIME

class ExerciseRepository(
    private val context: Context,
    private val dao: ExerciseDao,
    private val store: ProfileStore,
) {
    val exercises: Flow<List<Exercise>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    fun exercise(id: String): Flow<Exercise?> = dao.observe(id).map { it?.toModel() }

    /**
     * Загружает встроенные упражнения из assets, если версия файла новее сохранённой
     * или таблица пустая (база была пересоздана). Свои упражнения пользователя не трогает.
     */
    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        val json = context.assets.open(SEED_PATH).bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val version = root.getInt("version")
        val items = root.getJSONArray("exercises")
        // Копия данных бывает без настроек: номер тогда новый, а упражнения в ней старые.
        if (store.exerciseSeedVersion() >= version && dao.builtInCount() >= items.length()) return@withContext
        val entities = (0 until items.length()).map { parse(items.getJSONObject(it)) }
        dao.upsertAll(entities)
        store.setExerciseSeedVersion(version)
    }

    private fun parse(o: JSONObject): ExerciseEntity {
        val reps = o.getJSONArray("reps")
        return ExerciseEntity(
            id = o.getString("id"),
            name = o.getString("name"),
            bodyPart = o.getString("bodyPart"),
            primaryMuscles = o.getJSONArray("primary").strings().joinToString(LIST_SEP),
            secondaryMuscles = o.optJSONArray("secondary")?.strings()?.joinToString(LIST_SEP).orEmpty(),
            equipment = o.getString("equipment"),
            mechanic = o.getString("mechanic"),
            level = o.optString("level", Level.BEGINNER.name),
            trackType = o.optString("track", TrackType.WEIGHT_REPS.name),
            repsMin = reps.getInt(0),
            repsMax = reps.getInt(1),
            weightStep = o.optDouble("step", 2.5),
            steps = o.getJSONArray("steps").strings().joinToString(TEXT_SEP),
            tips = o.optJSONArray("tips")?.strings()?.joinToString(TEXT_SEP).orEmpty(),
            mistakes = o.optJSONArray("mistakes")?.strings()?.joinToString(TEXT_SEP).orEmpty(),
            cautions = o.optJSONArray("cautions")?.strings()?.joinToString(TEXT_SEP).orEmpty(),
            highImpact = o.optBoolean("highImpact", false),
        )
    }

    companion object {
        const val SEED_PATH = "data/exercises.json"
        private const val LIST_SEP = ","
        private const val TEXT_SEP = "\n"

        private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

        private inline fun <reified T : Enum<T>> String.toEnumList(): List<T> =
            split(LIST_SEP).filter { it.isNotBlank() }.mapNotNull { v ->
                enumValues<T>().firstOrNull { it.name == v.trim() }
            }

        private inline fun <reified T : Enum<T>> String.toEnum(default: T): T =
            enumValues<T>().firstOrNull { it.name == this } ?: default

        private fun String.lines(): List<String> = split(TEXT_SEP).filter { it.isNotBlank() }

        fun ExerciseEntity.toModel() = Exercise(
            id = id,
            name = tr(name),
            bodyPart = bodyPart.toEnum(BodyPart.CHEST),
            primary = primaryMuscles.toEnumList(),
            secondary = secondaryMuscles.toEnumList(),
            equipment = equipment.toEnum(Equipment.BARBELL),
            mechanic = mechanic.toEnum(Mechanic.COMPOUND),
            level = level.toEnum(Level.BEGINNER),
            trackType = trackType.toEnum(TrackType.WEIGHT_REPS),
            repsMin = repsMin,
            repsMax = repsMax,
            weightStep = weightStep,
            steps = steps.lines().map(::tr),
            tips = tips.lines().map(::tr),
            mistakes = mistakes.lines().map(::tr),
            isCustom = isCustom,
            cautions = cautions.lines().map(::tr),
            highImpact = highImpact,
        )
    }
}
