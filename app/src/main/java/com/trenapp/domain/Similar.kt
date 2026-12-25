package com.trenapp.domain

import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Muscle
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.isInterval

/** Похожее упражнение. [sameMuscles] — основные мышцы те же самые, а не только часть. */
data class SimilarExercise(val exercise: Exercise, val score: Double, val sameMuscles: Boolean)

/**
 * Чем заменить упражнение: сравниваем, какие мышцы работают. Основные весят полностью, помогающие — третью
 * часть. Далёкие варианты не показываем: лучше пустой список, чем замена «лишь бы что-то».
 */
object Similar {
    private const val HELPER = 0.3
    private const val OTHER_MECHANIC = 0.8
    private const val JUMPS = 0.75
    private const val CLOSE = 0.45

    /** Главные мышцы те же самые: отличаются только помощники, порог мягче. */
    private const val CLOSE_SAME = 0.35

    fun of(e: Exercise, all: List<Exercise>, limit: Int = 6): List<SimilarExercise> =
        all.asSequence()
            .filter { it.id != e.id }
            .map { SimilarExercise(it, score(e, it), it.primary.toSet() == e.primary.toSet()) }
            .filter { it.score >= if (it.sameMuscles) CLOSE_SAME else CLOSE }
            .sortedWith(
                compareByDescending<SimilarExercise> { it.score }
                    // Тренажёр занят — нужнее то же движение с другим снаряжением.
                    .thenByDescending { it.exercise.equipment != e.equipment }
                    .thenBy { it.exercise.level.ordinal }
                    .thenBy { it.exercise.name },
            )
            .take(limit)
            .toList()

    /** 0 — ничего общего, 1 — работают те же мышцы тем же типом движения. */
    fun score(a: Exercise, b: Exercise): Double {
        // Кардио с силовым и интервалы с ровной ходьбой друг друга не заменяют.
        if ((a.bodyPart == BodyPart.CARDIO) != (b.bodyPart == BodyPart.CARDIO) || a.isInterval != b.isInterval) return 0.0
        if (a.primary.none { it in b.primary }) return 0.0
        val x = load(a)
        val y = load(b)
        val muscles = x.keys + y.keys
        val common = muscles.sumOf { minOf(x[it] ?: 0.0, y[it] ?: 0.0) }
        val total = muscles.sumOf { maxOf(x[it] ?: 0.0, y[it] ?: 0.0) }
        var s = common / total
        if (a.mechanic != b.mechanic) s *= OTHER_MECHANIC
        // Без прыжков было — с прыжками предлагаем в последнюю очередь.
        if (b.highImpact && !a.highImpact) s *= JUMPS
        return s
    }

    private fun load(e: Exercise): Map<Muscle, Double> =
        e.secondary.associateWith { HELPER } + e.primary.associateWith { 1.0 }
}
