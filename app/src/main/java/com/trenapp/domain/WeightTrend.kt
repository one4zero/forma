package com.trenapp.domain

import com.trenapp.data.model.Goal

data class WeighIn(val epochDay: Long, val kg: Double)

/** Оценка темпа: [kgPerWeek] со знаком, [range] — подходящий для цели коридор, кг в неделю. */
data class PaceVerdict(val kgPerWeek: Double, val range: ClosedFloatingPointRange<Double>, val status: Status) {
    /** BELOW — вес меняется ниже коридора (падает быстрее или растёт медленнее), ABOVE — выше. */
    enum class Status { BELOW, ON_TRACK, ABOVE }
}

object WeightTrend {

    /**
     * Сглаженная линия: для каждого взвешивания — среднее за последние [windowDays] дней.
     * Вес скачет на 0,5–1 кг за сутки из-за воды и соли, среднее показывает настоящее движение.
     */
    fun smoothed(points: List<WeighIn>, windowDays: Int = 7): List<WeighIn> = points.map { p ->
        val window = points.filter { it.epochDay in (p.epochDay - windowDays + 1)..p.epochDay }
        WeighIn(p.epochDay, window.sumOf { it.kg } / window.size)
    }

    /** Наклон прямой по методу наименьших квадратов, кг в неделю. null — данных меньше чем за 7 дней. */
    fun kgPerWeek(points: List<WeighIn>): Double? {
        if (points.size < 3) return null
        val span = points.last().epochDay - points.first().epochDay
        if (span < 7) return null
        val xs = points.map { (it.epochDay - points.first().epochDay).toDouble() }
        val ys = points.map { it.kg }
        val mx = xs.average()
        val my = ys.average()
        val num = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
        val den = xs.sumOf { (it - mx) * (it - mx) }
        if (den == 0.0) return null
        return num / den * 7
    }

    /**
     * Коридор темпа под цель в процентах веса в неделю:
     * похудение −1…−0,5%, рельеф −0,4…+0,1%, масса +0,25…+0,5%, сила −0,1…+0,4%, форма ±0,2%.
     */
    fun range(goal: Goal, weightKg: Double): ClosedFloatingPointRange<Double> {
        val (lo, hi) = when (goal) {
            Goal.FAT_LOSS -> -1.0 to -0.5
            Goal.RECOMP -> -0.4 to 0.1
            Goal.MUSCLE_GAIN -> 0.25 to 0.5
            Goal.STRENGTH -> -0.1 to 0.4
            Goal.FITNESS -> -0.2 to 0.2
        }
        return (weightKg * lo / 100)..(weightKg * hi / 100)
    }

    fun verdict(goal: Goal, weightKg: Double, kgPerWeek: Double): PaceVerdict {
        val r = range(goal, weightKg)
        val status = when {
            kgPerWeek < r.start -> PaceVerdict.Status.BELOW
            kgPerWeek > r.endInclusive -> PaceVerdict.Status.ABOVE
            else -> PaceVerdict.Status.ON_TRACK
        }
        return PaceVerdict(kgPerWeek, r, status)
    }

    /** Что сделать, если темп не в коридоре. Для темпа в коридоре — короткое подтверждение. */
    fun advice(goal: Goal, status: PaceVerdict.Status): String = when (status) {
        PaceVerdict.Status.ON_TRACK -> "Темп подходит для цели, ничего менять не нужно."
        PaceVerdict.Status.BELOW -> when (goal) {
            Goal.FAT_LOSS -> "Быстрее безопасного темпа: вместе с жиром уходят мышцы. Добавьте 100–150 ккал."
            Goal.RECOMP -> "Вес уходит быстрее, чем нужно для рельефа. Добавьте 100–150 ккал."
            Goal.MUSCLE_GAIN -> "Масса растёт медленнее цели. Добавьте 150–200 ккал."
            Goal.STRENGTH -> "Вес падает, а для силы его лучше держать. Добавьте 150 ккал."
            Goal.FITNESS -> "Вес снижается. Если это не цель, добавьте 100 ккал."
        }
        PaceVerdict.Status.ABOVE -> when (goal) {
            Goal.FAT_LOSS -> "Вес уходит медленнее цели. Уберите 100–150 ккал или добавьте 2–3 тысячи шагов."
            Goal.RECOMP -> "Вес растёт. Для рельефа уберите 100–150 ккал."
            Goal.MUSCLE_GAIN -> "Вес растёт быстрее цели, часть уходит в жир. Уберите 100–150 ккал."
            Goal.STRENGTH -> "Вес растёт быстро. Уберите 100 ккал."
            Goal.FITNESS -> "Вес растёт. Если это не цель, уберите 100 ккал."
        }
    }
}
