package com.trenapp.domain

import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise

/**
 * @param of «до …»
 * @param about сколько обычно занимаются и какую долю тренирующихся уровень обгоняет: так его описывает strengthlevel.com
 */
enum class StrengthLevel(val title: String, val of: String, val about: String) {
    BEGINNER("Новичок", "Новичка", "От месяца занятий, техника освоена. Сильнее 5\u00A0% тренирующихся."),
    NOVICE("Любитель", "Любителя", "Обычно от полугода регулярных занятий. Сильнее 20\u00A0% тренирующихся."),
    INTERMEDIATE("Средний", "Среднего", "Обычно от двух лет регулярных занятий. Сильнее половины тренирующихся."),
    ADVANCED("Продвинутый", "Продвинутого", "Обычно больше пяти лет занятий. Сильнее 80\u00A0% тренирующихся."),
    ELITE("Элита", "Элиты", "Годы подготовки к соревнованиям. Сильнее 95\u00A0% тренирующихся."),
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
enum class StrengthArea(val title: String, val inText: String, val exercises: List<String>, val single: Boolean = false) {
    LEGS("Ноги", "ноги", listOf("barbell_back_squat", "deadlift", "romanian_deadlift", "front_squat", "hip_thrust")),
    CHEST("Грудь", "грудь", listOf("barbell_bench_press", "dumbbell_bench_press", "incline_barbell_press", "incline_dumbbell_press"), single = true),
    BACK("Спина", "спина", listOf("barbell_row", StrengthLevels.PULL_UP, "dumbbell_row"), single = true),
    SHOULDERS("Плечи", "плечи", listOf("overhead_press", "seated_dumbbell_press")),
    ARMS("Руки", "руки", listOf("barbell_curl", "dumbbell_curl")),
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
 * Уровни по отношению расчётного максимума к весу тела. Нормативы — таблицы strengthlevel.com
 * «Bodyweight Ratio» (декабрь 2026); для гантелей — вес одной. Подтягивания — по повторам.
 */
object StrengthLevels {
    private class Norm(val male: List<Double>, val female: List<Double>)

    private fun norm(vararg v: Double) = Norm(v.take(5), v.drop(5))

    private val ratios = mapOf(
        "barbell_bench_press" to norm(0.5, 1.0, 1.25, 1.5, 2.0, 0.3, 0.5, 0.75, 1.1, 1.45),
        "incline_barbell_press" to norm(0.5, 0.75, 1.0, 1.5, 1.75, 0.25, 0.4, 0.65, 0.95, 1.25),
        "dumbbell_bench_press" to norm(0.2, 0.35, 0.5, 0.7, 0.9, 0.1, 0.2, 0.3, 0.45, 0.6),
        "incline_dumbbell_press" to norm(0.25, 0.35, 0.5, 0.65, 0.85, 0.1, 0.2, 0.3, 0.45, 0.55),
        "barbell_back_squat" to norm(0.75, 1.25, 1.75, 2.25, 2.75, 0.5, 0.75, 1.25, 1.75, 2.25),
        "front_squat" to norm(0.75, 1.0, 1.25, 1.75, 2.25, 0.5, 0.75, 1.0, 1.25, 1.5),
        "deadlift" to norm(1.0, 1.5, 2.0, 2.5, 3.25, 0.75, 1.0, 1.5, 2.0, 2.5),
        "romanian_deadlift" to norm(0.75, 1.0, 1.5, 2.0, 2.75, 0.5, 0.75, 1.0, 1.5, 2.0),
        "hip_thrust" to norm(0.5, 1.25, 1.75, 2.75, 3.75, 0.5, 1.0, 1.75, 2.5, 3.25),
        "barbell_row" to norm(0.5, 0.75, 1.0, 1.5, 1.75, 0.3, 0.45, 0.7, 0.95, 1.25),
        "dumbbell_row" to norm(0.2, 0.35, 0.55, 0.75, 1.0, 0.15, 0.25, 0.35, 0.45, 0.6),
        "overhead_press" to norm(0.35, 0.55, 0.8, 1.05, 1.35, 0.2, 0.35, 0.5, 0.7, 0.95),
        "seated_dumbbell_press" to norm(0.15, 0.25, 0.4, 0.55, 0.7, 0.1, 0.15, 0.25, 0.35, 0.45),
        "barbell_curl" to norm(0.25, 0.4, 0.6, 0.8, 1.05, 0.1, 0.25, 0.4, 0.55, 0.75),
        "dumbbell_curl" to norm(0.1, 0.15, 0.3, 0.4, 0.55, 0.05, 0.1, 0.2, 0.3, 0.4),
    )

    // У женщин «Новичок» и «Любитель» — меньше одного повтора: одно подтягивание — уже «Любитель».
    private val pullUps = norm(1.0, 7.0, 13.0, 21.0, 30.0, 1.0, 1.0, 6.0, 12.0, 19.0)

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
