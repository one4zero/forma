package com.trenapp.domain

import com.trenapp.i18n.t
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import kotlin.math.roundToInt

/** Разминка: общая перед тренировкой и подводящие подходы перед базовыми упражнениями. */
object Warmup {

    /** Шаги общей разминки: всего 10–12 минут, без усталости. */
    val general: List<String> get() = listOf(
        t("5–7 минут лёгкого кардио: дорожка, велосипед или эллипс. Темп такой, что можно говорить, к концу тело тёплое."),
        t("1–2 минуты на суставы: круги плечами и руками, наклоны, круги тазом, 10 приседаний без веса."),
        t("Перед первым базовым упражнением 2–3 подводящих подхода с растущим весом. Они показаны в упражнении."),
        t("Долгую растяжку с удержанием оставьте на после тренировки: до неё она снижает силу."),
    )

    val GYM_NOTE: String get() = t("10–12 минут, без усталости")
    val HOME_NOTE: String get() = t("4–6 минут, без прыжков")

    /** Дома: ни дорожки, ни подводящих весов. Вес небольшой, повторов много, и первые из них сами греют мышцу. */
    val atHome: List<String> get() = listOf(
        t("2–3 минуты без прыжков: шаг на месте с высоким коленом, шаги в стороны с подъёмом рук. К концу тело тёплое."),
        t("1–2 минуты на суставы: круги плечами и тазом, наклоны, 10 неглубоких приседаний."),
        t("8–10 лёгких повторов первого упражнения: перед отжиманиями от пола — от стола, перед выпадами — приседания."),
        t("Долгую растяжку с удержанием оставьте на после тренировки: до неё она снижает силу."),
    )

    fun steps(home: Boolean) = if (home) atHome else general

    fun note(home: Boolean) = if (home) HOME_NOTE else GYM_NOTE

    data class RampSet(val weight: Double, val reps: Int)

    /**
     * Подводящие подходы перед рабочим весом. Полная лесенка — для первого базового
     * упражнения на эти мышцы, дальше достаточно одного лёгкого подхода.
     */
    fun ramp(e: Exercise, workWeight: Double, firstForMuscles: Boolean): List<RampSet> {
        if (e.trackType != TrackType.WEIGHT_REPS || e.mechanic != Mechanic.COMPOUND) return emptyList()
        val step = when (e.equipment) {
            Equipment.BARBELL, Equipment.SMITH -> 5.0
            else -> e.weightStep.takeIf { it > 0 } ?: 2.5
        }
        val minWork = when (e.equipment) {
            Equipment.BARBELL, Equipment.SMITH -> 30.0
            Equipment.DUMBBELL, Equipment.KETTLEBELL -> 10.0
            else -> 20.0
        }
        if (workWeight < minWork) return emptyList()
        val plan = when {
            !firstForMuscles -> listOf(0.6 to 6)
            e.equipment == Equipment.BARBELL && workWeight >= 60 -> listOf(0.0 to 10, 0.5 to 8, 0.7 to 4, 0.85 to 2)
            e.equipment == Equipment.BARBELL -> listOf(0.0 to 10, 0.6 to 6)
            e.equipment == Equipment.DUMBBELL || e.equipment == Equipment.KETTLEBELL -> listOf(0.5 to 10)
            else -> listOf(0.5 to 10, 0.75 to 5)
        }
        val bar = if (e.equipment == Equipment.BARBELL) 20.0 else 0.0
        val sets = plan.map { (k, reps) ->
            val w = if (k == 0.0) bar else maxOf(bar, roundTo(workWeight * k, step))
            RampSet(w, reps)
        }.filter { it.weight > 0 && it.weight < workWeight }
        return sets.distinctBy { it.weight }
    }

    fun describe(sets: List<RampSet>): String =
        sets.joinToString(", ") { "${formatKg(it.weight)} × ${it.reps}" }

    private fun roundTo(v: Double, step: Double): Double = (v / step).roundToInt() * step
}
