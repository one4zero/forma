package com.trenapp.ui

import com.trenapp.data.model.Goal
import com.trenapp.domain.PaceVerdict
import com.trenapp.domain.WeighIn
import com.trenapp.domain.WeightTrend
import com.trenapp.ui.components.evenStrokes
import com.trenapp.ui.screens.progress.topBetween
import com.trenapp.ui.screens.progress.weightLevels
import com.trenapp.ui.screens.workout.splitHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmLookTest {

    @Test
    fun recentWeighInsStartWhereTheChangeIsCounted() {
        val p = listOf(WeighIn(0, 90.0), WeighIn(40, 88.0), WeighIn(55, 87.0), WeighIn(70, 86.0), WeighIn(90, 85.0))
        assertEquals(listOf(40L, 55L, 70L), WeightTrend.recent(p, 70).map { it.epochDay })
        // Записи из будущего не в счёт.
        assertEquals(listOf(70L, 90L), WeightTrend.recent(p, 95).map { it.epochDay })
        // Перерыв больше месяца: сравниваем с предыдущим взвешиванием.
        assertEquals(listOf(0L, 40L), WeightTrend.recent(p, 40).map { it.epochDay })
        assertEquals(1, WeightTrend.recent(p, 0).size)
        assertEquals(0, WeightTrend.recent(emptyList(), 0).size)
    }

    @Test
    fun smallWeightChangeDoesNotLookLikeACliff() {
        val flat = weightLevels(listOf(WeighIn(0, 82.0), WeighIn(1, 81.8)))
        assertTrue(flat[0] - flat[1] < 0.2f)
        assertEquals(0.5f, (flat[0] + flat[1]) / 2, 0.01f)
        assertEquals(listOf(1f, 0.5f, 0f), weightLevels(listOf(WeighIn(0, 90.0), WeighIn(5, 88.0), WeighIn(9, 86.0))))
        assertEquals(listOf(0.5f, 0.5f), weightLevels(listOf(WeighIn(0, 80.0), WeighIn(5, 80.0))))
    }

    @Test
    fun captionStandsAboveTheHighestPointUnderIt() {
        val xs = listOf(10f, 50f, 100f)
        val ys = listOf(40f, 5f, 60f)
        assertEquals(5f, topBetween(xs, ys, 0f, 60f), 0.01f)
        assertEquals(40f, topBetween(xs, ys, 0f, 10f), 0.01f)
        // Между точками высота берётся с самой линии.
        assertEquals(22.5f, topBetween(xs, ys, 0f, 30f), 0.01f)
        assertEquals(60f, topBetween(xs, ys, 100f, 140f), 0.01f)
    }

    @Test
    fun paceNoteMatchesDirection() {
        fun note(goal: Goal, pace: Double, change: Double) = WeightTrend.note(goal, WeightTrend.verdict(goal, 80.0, pace), change)
        assertEquals("Для рельефа темп подходит", note(Goal.RECOMP, -0.2, -0.8))
        assertEquals("Вес растёт, а цель похудеть", note(Goal.FAT_LOSS, 0.3, 1.2))
        assertEquals("Медленнее, чем нужно для похудения", note(Goal.FAT_LOSS, -0.1, -0.4))
        assertEquals("Вес падает, а цель набрать массу", note(Goal.MUSCLE_GAIN, -0.2, -0.8))
        assertEquals("Медленнее, чем нужно для массы", note(Goal.MUSCLE_GAIN, 0.06, 0.3))
        // Изменение и темп по знаку разошлись или почти нулевые: не спорим со строкой выше.
        assertEquals("Вес держится, а цель похудеть", note(Goal.FAT_LOSS, 0.02, 0.0))
        assertEquals("Вес держится, а цель похудеть", note(Goal.FAT_LOSS, 0.12, 0.04))
        assertEquals("Вес держится, а цель набрать массу", note(Goal.MUSCLE_GAIN, -0.01, 0.2))
        assertEquals("Вес колеблется, темп пока неясен", note(Goal.FAT_LOSS, 0.05, -0.6))
        assertEquals("Вес колеблется, темп пока неясен", note(Goal.FAT_LOSS, -0.6, 0.3))
        Goal.entries.forEach { g ->
            PaceVerdict.Status.entries.forEach { s ->
                listOf(-0.3, 0.0, 0.3).forEach { v -> assertTrue(WeightTrend.note(g, PaceVerdict(v, -1.0..1.0, s), v * 4).length in 5..42) }
            }
        }
    }

    @Test
    fun hintSplitsIntoPastAndAdvice() {
        assertEquals("В прошлый раз: 92,5 кг × 6, 6, 6" to "Тот же вес, попробуйте на повтор больше", splitHint("В прошлый раз: 92,5 кг × 6, 6, 6. Тот же вес, попробуйте на повтор больше"))
        assertEquals("До разгрузки: 60 кг × 8, 8" to "Начните с 55 кг", splitHint("До разгрузки: 60 кг × 8, 8. Начните с 55 кг"))
        assertEquals("В прошлый раз 20 мин, 6 км/ч" to null, splitHint("В прошлый раз 20 мин, 6 км/ч"))
        assertEquals("В прошлый раз 20 мин, 5,5 км/ч, пульс 128, макс. 151" to null, splitHint("В прошлый раз 20 мин, 5,5 км/ч, пульс 128, макс. 151"))
        assertEquals("В прошлый раз: 10, 10, 10 повт." to "Верх диапазона взят: добавьте отягощение", splitHint("В прошлый раз: 10, 10, 10 повт. Верх диапазона взят: добавьте отягощение"))
        assertEquals("В прошлый раз 55 сек" to "Цель 60 сек", splitHint("В прошлый раз 55 сек\nЦель 60 сек"))
        assertEquals(null to "Первый раз: ориентир 20 кг. Если легко, прибавьте", splitHint("Первый раз: ориентир 20 кг. Если легко, прибавьте"))
    }

    @Test
    fun thinStrokesAreEvenedOutAndRedIsLeftAlone() {
        val w = 5
        fun row(a: Int, rgb: Int) = IntArray(w * 3) { if (it / w == 1) (a shl 24) or rgb else 0 }
        // Бледная светлая линия поднимается до 130, но не больше чем в 2,2 раза.
        val pale = row(80, 0xF5EFE6).also { evenStrokes(it, w, 3) }
        assertEquals(130, pale[w + 2] ushr 24)
        assertEquals(0xF5EFE6, pale[w + 2] and 0xFFFFFF)
        assertEquals(88, row(40, 0xF5EFE6).also { evenStrokes(it, w, 3) }[w + 2] ushr 24)
        // Плотная линия и красная мышца остаются как есть.
        assertEquals(200, row(200, 0xF5EFE6).also { evenStrokes(it, w, 3) }[w + 2] ushr 24)
        assertEquals(80, row(80, 0xDE2E26).also { evenStrokes(it, w, 3) }[w + 2] ushr 24)
        evenStrokes(IntArray(w * 3), w, 3)
    }
}
