package com.trenapp.domain

import kotlin.math.abs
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

    /** Взвешивания последнего месяца: по ним считают изменение и рисуют линию. Одно или ни одного, если сравнивать не с чем. */
    fun recent(points: List<WeighIn>, today: Long): List<WeighIn> {
        val all = points.filter { it.epochDay <= today }
        if (all.size < 2) return all
        val last = all.last()
        val from = all.firstOrNull { it.epochDay >= last.epochDay - 30 && it.epochDay < last.epochDay } ?: all[all.size - 2]
        return all.filter { it.epochDay >= from.epochDay }
    }

    /**
     * Одна строка под изменением веса [change]: подходит ли темп для цели. Темп считается по всем взвешиваниям,
     * а изменение по двум крайним, поэтому слова «растёт» и «падает» стоят, только когда они об одном.
     * @param waistDown на сколько сантиметров уменьшилась талия ([BodyChange.waistDown])
     */
    fun note(goal: Goal, v: PaceVerdict, change: Double, waistDown: Double? = null): String {
        val unclear = unclear(v, change)
        if (waistDown != null && tapeWins(goal, v)) return "${unclear ?: still(v)}, а талия меньше на ${formatKg(waistDown)}\u00A0см"
        val aimed = goal == Goal.FAT_LOSS || goal == Goal.MUSCLE_GAIN
        if (v.status == PaceVerdict.Status.ON_TRACK && !aimed) return pace(goal, v)
        return when (unclear) {
            null -> pace(goal, v)
            HOLDS -> when (goal) {
                Goal.FAT_LOSS -> "$HOLDS, а цель похудеть"
                Goal.MUSCLE_GAIN -> "$HOLDS, а цель набрать массу"
                else -> HOLDS
            }
            else -> "$unclear, темп пока неясен"
        }
    }

    /** Что сказать вместо «растёт» и «падает», когда темп и показанное изменение не об одном; null — они сходятся. */
    private fun unclear(v: PaceVerdict, change: Double): String? {
        val shown = Math.round(change * 10) / 10.0
        return when {
            shown == 0.0 || abs(v.kgPerWeek) < FLAT && abs(shown) < 0.3 -> HOLDS
            shown * v.kgPerWeek < 0 -> "Вес колеблется"
            else -> null
        }
    }

    private const val HOLDS = "Вес держится"

    /** Темп меньше этого, кг в неделю, не отличить от обычных колебаний веса. */
    private const val FLAT = 0.05

    private fun pace(goal: Goal, v: PaceVerdict): String = when (v.status) {
        PaceVerdict.Status.ON_TRACK -> when (goal) {
            Goal.FAT_LOSS -> "Для похудения темп подходит"
            Goal.RECOMP -> "Для рельефа темп подходит"
            Goal.MUSCLE_GAIN -> "Для набора массы темп подходит"
            Goal.STRENGTH -> "Для силы темп подходит"
            Goal.FITNESS -> "Вес держится, так и нужно"
        }
        PaceVerdict.Status.BELOW -> when (goal) {
            Goal.FAT_LOSS -> "Быстрее безопасного темпа"
            Goal.RECOMP -> "Быстрее, чем нужно для рельефа"
            Goal.MUSCLE_GAIN -> if (v.kgPerWeek < 0) "Вес падает, а цель набрать массу" else "Медленнее, чем нужно для массы"
            Goal.STRENGTH -> "Вес падает, для силы его лучше держать"
            Goal.FITNESS -> "Вес снижается"
        }
        PaceVerdict.Status.ABOVE -> when (goal) {
            Goal.FAT_LOSS -> if (v.kgPerWeek > 0) "Вес растёт, а цель похудеть" else "Медленнее, чем нужно для похудения"
            Goal.RECOMP -> "Вес растёт, для рельефа это лишнее"
            Goal.MUSCLE_GAIN -> "Быстрее, чем нужно для массы"
            Goal.STRENGTH -> "Вес растёт быстрее, чем нужно"
            Goal.FITNESS -> "Вес растёт"
        }
    }

    /** Весы зовут есть меньше, а талия уже уменьшается: права лента. */
    fun tapeWins(goal: Goal, v: PaceVerdict): Boolean =
        (goal == Goal.FAT_LOSS || goal == Goal.RECOMP) && v.status == PaceVerdict.Status.ABOVE

    private fun still(v: PaceVerdict): String = when {
        v.kgPerWeek >= FLAT -> "Вес растёт"
        v.kgPerWeek > -FLAT -> HOLDS
        else -> "Вес уходит медленно"
    }

    /** Совет тому, кому считаем норму без дефицита ([NutritionCalculator.noDeficit]). */
    fun advice(why: NoDeficit, v: PaceVerdict): String = when {
        v.status == PaceVerdict.Status.BELOW -> "Вес снижается, а сейчас это не на пользу. Добавьте 150–200 ккал."
        why == NoDeficit.TEEN -> "До 18 лет вес меняется вместе с ростом. Если он беспокоит, спросите врача."
        why == NoDeficit.OLDER -> if (v.status == PaceVerdict.Status.ABOVE) "Вес растёт. Небольшой запас после 65 лет полезен." else "Вес держится, так и нужно."
        v.status == PaceVerdict.Status.ABOVE -> "Вес растёт, сейчас это на пользу."
        else -> "Вес держится. Немного набрать было бы на пользу."
    }

    /** @param change как у [note] по цели */
    fun note(why: NoDeficit, v: PaceVerdict, change: Double): String {
        if (v.status == PaceVerdict.Status.ON_TRACK) return HOLDS
        unclear(v, change)?.let { return if (it == HOLDS) it else "$it, темп пока неясен" }
        return when {
            v.status == PaceVerdict.Status.BELOW -> "Вес снижается, сейчас это не на пользу"
            why == NoDeficit.LIGHT -> "Вес растёт, сейчас это на пользу"
            else -> "Вес растёт"
        }
    }

    /**
     * Что сделать, если темп не в коридоре. Для темпа в коридоре — короткое подтверждение.
     * @param waistDown на сколько сантиметров уменьшилась талия ([BodyChange.waistDown])
     */
    fun advice(goal: Goal, v: PaceVerdict, waistDown: Double? = null): String = if (waistDown != null && tapeWins(goal, v)) {
        "${still(v)}, а талия меньше на ${formatKg(waistDown)}\u00A0см. План работает, менять ничего не нужно."
    } else when (v.status) {
        PaceVerdict.Status.ON_TRACK -> "Темп подходит для цели, ничего менять не нужно."
        PaceVerdict.Status.BELOW -> when (goal) {
            Goal.FAT_LOSS -> "Быстрее безопасного темпа: вместе с жиром уходят мышцы. Добавьте 100–150 ккал."
            Goal.RECOMP -> "Вес уходит быстрее, чем нужно для рельефа. Добавьте 100–150 ккал."
            Goal.MUSCLE_GAIN -> (if (v.kgPerWeek <= -FLAT) "Вес падает, а цель набрать массу." else "Масса растёт медленнее цели.") + " Добавьте 150–200 ккал."
            Goal.STRENGTH -> "Вес падает, а для силы его лучше держать. Добавьте 150 ккал."
            Goal.FITNESS -> "Вес снижается. Если это не цель, добавьте 100 ккал."
        }
        PaceVerdict.Status.ABOVE -> when (goal) {
            Goal.FAT_LOSS -> (if (v.kgPerWeek >= FLAT) "Вес растёт, а цель похудеть." else "Вес уходит медленнее цели.") +
                " Уберите 100–150 ккал или добавьте 2–3 тысячи шагов."
            Goal.RECOMP -> "Вес растёт. Для рельефа уберите 100–150 ккал."
            Goal.MUSCLE_GAIN -> "Вес растёт быстрее цели, часть уходит в жир. Уберите 100–150 ккал."
            Goal.STRENGTH -> "Вес растёт быстро. Уберите 100 ккал."
            Goal.FITNESS -> "Вес растёт. Если это не цель, уберите 100 ккал."
        }
    }
}
