package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.i18n.tr
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise

/**
 * @param of «до …»
 * @param about чему соответствует уровень: ступени посчитаны по первым соревнованиям в пауэрлифтинге, tools/strength.py
 */
enum class StrengthLevel(private val ruTitle: String, private val ruOf: String, private val ruAbout: String) {
    BEGINNER(k("Новичок"), k("Новичка"), k("Техника освоена, веса растут почти каждую неделю.")),
    NOVICE(k("Любитель"), k("Любителя"), k("Регулярные занятия уже дали заметную силу.")),
    INTERMEDIATE(k("Средний"), k("Среднего"), k("С таким результатом выходят на первые соревнования по пауэрлифтингу.")),
    ADVANCED(k("Продвинутый"), k("Продвинутого"), k("Как у половины тех, кто впервые вышел на соревнования по пауэрлифтингу.")),
    ELITE(k("Элита"), k("Элиты"), k("Лучше, чем у девяти из десяти на их первых соревнованиях.")),
    ;

    val title: String get() = tr(ruTitle)
    val of: String get() = tr(ruOf)
    val about: String get() = tr(ruAbout)
}

/**
 * Уровень силы в упражнении.
 * @param value сейчас: расчётный максимум в кг или повторы
 * @param level null — до «Новичка» ещё чуть-чуть
 * @param next сколько нужно для следующего уровня; null — выше некуда
 * @param from откуда считать шкалу до следующего уровня
 */
data class StrengthStanding(
    val value: Double,
    val level: StrengthLevel?,
    val nextLevel: StrengthLevel?,
    val next: Double?,
    val from: Double,
    val reps: Boolean,
) {
    val fraction: Float get() = if (next == null || next <= from) 1f else ((value - from) / (next - from)).toFloat().coerceIn(0f, 1f)

    /** Место на лестнице: 0 — самое начало, 1 — «Новичок», 5 — «Элита», между ними доля пути. */
    val score: Double get() = ((level?.ordinal ?: -1) + 1) + if (next == null) 0.0 else fraction.toDouble()
}

/** Группы движений, из которых складывается общий уровень: у каждой свои упражнения с нормативами. */
enum class StrengthArea(private val ruTitle: String, private val ruInText: String, val exercises: List<String>, val single: Boolean = false) {
    LEGS(k("Ноги"), k("ноги"), listOf("barbell_back_squat", "deadlift", "romanian_deadlift", "front_squat", "hip_thrust")),
    CHEST(k("Грудь"), k("грудь"), listOf("barbell_bench_press", "dumbbell_bench_press", "incline_barbell_press", "incline_dumbbell_press"), single = true),
    BACK(k("Спина"), k("спина"), listOf("barbell_row", StrengthLevels.PULL_UP, "dumbbell_row"), single = true),
    SHOULDERS(k("Плечи"), k("плечи"), listOf("overhead_press", "seated_dumbbell_press")),
    ARMS(k("Руки"), k("руки"), listOf("barbell_curl", "dumbbell_curl")),
    ;

    val title: String get() = tr(ruTitle)
    val inText: String get() = tr(ruInText)
}

/** Лучшее упражнение группы. */
data class AreaStrength(val area: StrengthArea, val exercise: Exercise, val standing: StrengthStanding)

/**
 * Общий уровень силы: в каждой группе берём лучшее упражнение, группы весят одинаково.
 * @param areas группы, по которым есть подходы, в порядке [StrengthArea]
 * @param standings все упражнения с нормативами, которые делали
 */
data class OverallStrength(val areas: List<AreaStrength>, val standings: Map<String, StrengthStanding>) {
    val missing: List<StrengthArea> get() = StrengthArea.entries - areas.map { it.area }.toSet()

    /** По одному жиму о силе всего тела не судят. */
    val known: Boolean get() = areas.size >= ENOUGH

    /** Как у [StrengthStanding.score]. */
    val score: Double get() = if (areas.isEmpty()) 0.0 else areas.sumOf { it.standing.score } / areas.size
    val level: StrengthLevel? get() = StrengthLevel.entries.getOrNull((score + 1e-9).toInt() - 1)
    val next: StrengthLevel? get() = StrengthLevel.entries.getOrNull((score + 1e-9).toInt())

    /** Чего добиваться дальше: самая слабая группа, если она заметно отстала. */
    val behind: AreaStrength? get() {
        val low = areas.minByOrNull { it.standing.score } ?: return null
        return low.takeIf { areas.size > 1 && areas.maxOf { it.standing.score } - low.standing.score >= 0.5 }
    }

    companion object {
        const val ENOUGH = 3

        /** @param lifts упражнения и их подходы: вес и повторы */
        fun of(lifts: List<Pair<Exercise, List<Pair<Double, Int>>>>, weightKg: Double, sex: Sex): OverallStrength {
            val all = lifts.mapNotNull { (e, sets) -> StrengthLevels.standing(e, sets, weightKg, sex)?.let { e to it } }
            val areas = StrengthArea.entries.mapNotNull { a ->
                all.filter { it.first.id in a.exercises }.maxByOrNull { it.second.score }?.let { AreaStrength(a, it.first, it.second) }
            }
            return OverallStrength(areas, all.associate { it.first.id to it.second })
        }
    }
}

/**
 * Уровни по отношению расчётного максимума к весу тела. Три главных движения посчитаны по открытой базе OpenPowerlifting
 * (общественное достояние): первые соревнования людей 18–39 лет без экипировки, с допинг-контролем. «Средний» — результат,
 * который превышают девять из десяти, «Продвинутый» — половина, «Элита» — один из десяти; «Новичок» и «Любитель» —
 * треть и 55 % «Продвинутого». Остальные упражнения — доля главного движения, та же, что в [StartingWeights];
 * у гантелей вес одной. Подтягивания — по повторам, круглыми ступенями.
 */
object StrengthLevels {
    private class Norm(val male: List<Double>, val female: List<Double>) {
        fun times(share: Double) = Norm(male.map { it * share }, female.map { it * share })
    }

    private fun norm(vararg v: Double) = Norm(v.take(5), v.drop(5))

    private val squat = norm(0.71, 1.18, 1.63, 2.14, 2.66, 0.52, 0.87, 1.11, 1.57, 2.05)
    private val bench = norm(0.49, 0.80, 1.10, 1.46, 1.83, 0.29, 0.47, 0.61, 0.86, 1.17)
    private val deadlift = norm(0.83, 1.37, 1.91, 2.50, 3.07, 0.63, 1.04, 1.37, 1.89, 2.43)

    private val ratios = mapOf(
        "barbell_back_squat" to squat,
        "front_squat" to squat.times(0.79),
        "hip_thrust" to squat.times(1.14),
        "deadlift" to deadlift,
        "romanian_deadlift" to deadlift.times(0.67),
        "barbell_bench_press" to bench,
        "incline_barbell_press" to bench.times(0.83),
        "dumbbell_bench_press" to bench.times(0.37),
        "incline_dumbbell_press" to bench.times(0.30),
        "barbell_row" to bench.times(0.83),
        "dumbbell_row" to bench.times(0.42),
        "overhead_press" to bench.times(0.58),
        "seated_dumbbell_press" to bench.times(0.25),
        "barbell_curl" to bench.times(0.42),
        "dumbbell_curl" to bench.times(0.17),
    )

    private val pullUps = norm(1.0, 5.0, 10.0, 15.0, 20.0, 1.0, 2.0, 4.0, 7.0, 10.0)

    /** Подходы длиннее не берём: по 20 повторам максимум не посчитать. */
    private const val MAX_REPS = 15

    fun has(exerciseId: String): Boolean = exerciseId == PULL_UP || exerciseId in ratios

    /** Что нужно для каждого из пяти уровней: килограммы на один раз, у подтягиваний повторы. */
    fun steps(exerciseId: String, weightKg: Double, sex: Sex): List<Double>? {
        val norm = if (exerciseId == PULL_UP) pullUps else ratios[exerciseId] ?: return null
        val own = if (sex == Sex.MALE) norm.male else norm.female
        return if (exerciseId == PULL_UP) own else own.map { it * weightKg }
    }

    /** Лучший расчётный максимум по подходам «вес × повторы»; 0 — подходящих нет. */
    fun bestE1rm(sets: List<Pair<Double, Int>>): Double =
        sets.filter { it.second in 1..MAX_REPS }.maxOfOrNull { Plateau.e1rm(it.first, it.second) } ?: 0.0

    /** @param sets сделанные подходы: вес и повторы */
    fun standing(e: Exercise, sets: List<Pair<Double, Int>>, weightKg: Double, sex: Sex): StrengthStanding? {
        if (sets.isEmpty() || weightKg <= 0) return null
        if (e.id == PULL_UP) {
            val best = sets.maxOf { it.second }.toDouble()
            return if (best < 1) null else stand(best, steps(e.id, weightKg, sex)!!, reps = true)
        }
        if (e.trackType != TrackType.WEIGHT_REPS) return null
        val steps = steps(e.id, weightKg, sex) ?: return null
        val best = bestE1rm(sets)
        return if (best <= 0) null else stand(best, steps, reps = false)
    }

    private fun stand(value: Double, steps: List<Double>, reps: Boolean): StrengthStanding {
        val i = steps.indexOfLast { value >= it - 1e-9 }
        return StrengthStanding(
            value = value,
            level = StrengthLevel.entries.getOrNull(i),
            nextLevel = StrengthLevel.entries.getOrNull(i + 1),
            next = steps.getOrNull(i + 1),
            from = if (i < 0) 0.0 else steps[i],
            reps = reps,
        )
    }

    const val PULL_UP = "pull_up"
}
