package com.trenapp.data.repo

import android.content.Context

/**
 * Картинки упражнений лежат в assets/exercises под именами {id}_1.webp (начало движения)
 * и {id}_2.webp (конец движения). Если картинок ещё нет, вернётся пустой список,
 * и интерфейс покажет заглушку.
 */
class ExerciseImages(context: Context) {
    private val available: Set<String> by lazy {
        context.assets.list(DIR)?.toSet().orEmpty()
    }

    fun frames(exerciseId: String): List<String> =
        listOf("${exerciseId}_1.webp", "${exerciseId}_2.webp")
            .filter { it in available }
            .map { "file:///android_asset/$DIR/$it" }

    private companion object {
        const val DIR = "exercises"
    }
}
