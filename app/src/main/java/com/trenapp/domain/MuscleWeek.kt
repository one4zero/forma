package com.trenapp.domain

import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise

/** Сколько подходов получила каждая мышца: основной мышце подход целиком, вспомогательной — половина. */
object MuscleWeek {
    /** Подходов в неделю, с которых мышца закрашена полностью: нижняя граница объёма для роста. */
    const val FULL = 10.0

    /** Мышцы на карте: «сердце и выносливость» на фигуре не покажешь. */
    val shown: List<Muscle> = Muscle.entries.filter { it != Muscle.CARDIO }

    /** Кардио не считаем: час ходьбы — это не подход на икры. */
    fun load(rows: List<ExerciseSetRow>, byId: Map<String, Exercise>): Map<Muscle, Double> =
        Cooldown.load(
            rows.groupBy { it.set.exerciseId }.mapNotNull { (id, list) ->
                byId[id]?.takeIf { it.trackType != TrackType.CARDIO }?.let { Triple(it.primary, it.secondary, list.size) }
            },
        ).filterKeys { it != Muscle.CARDIO }

    /** 0 — не работала, 1 — закрашена полностью. */
    fun fill(sets: Double): Float = (sets / FULL).toFloat().coerceIn(0f, 1f)
}
