package com.trenapp.domain

import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.isInterval

/** Упражнение в плане дня до сохранения в базу. */
data class PlannedItem(
    val exerciseId: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
)

data class PlannedDay(val name: String, val focus: String, val items: List<PlannedItem>)

/**
 * Кому подходят интервалы в конце тренировки.
 * [intervalsAllowed] — нет: новичкам (сначала техника и база выносливости) и после перерыва.
 * [lowImpactOnly] — только без прыжков: при ИМТ от 30 и с 50 лет, чтобы беречь колени и стопы.
 */
data class ConditioningLimits(val intervalsAllowed: Boolean = true, val lowImpactOnly: Boolean = false) {
    companion object {
        fun of(p: UserProfile): ConditioningLimits {
            val h = p.heightCm / 100.0
            val bmi = if (h > 0) p.weightKg / (h * h) else 0.0
            return ConditioningLimits(
                intervalsAllowed = p.experience != Experience.BEGINNER && p.trainingBreak == TrainingBreak.NONE,
                lowImpactOnly = bmi >= 30.0 || p.age >= 50,
            )
        }
    }
}

data class GeneratedProgram(
    val name: String,
    val description: String,
    val days: List<PlannedDay>,
)

/**
 * Собирает программу из встроенной базы упражнений. Каждый день задан списком
 * «слотов» в порядке важности; в слоте перечислены подходящие упражнения,
 * берётся первое доступное. Новичкам достаются первые 5 слотов, среднему
 * уровню 6, опытным 7.
 */
object ProgramGenerator {

    private class Slot(vararg val ids: String, val beginner: List<String>? = null)

    /** Что нагружает день: от этого зависит, какие интервалы ставить в конец. */
    private enum class DayKind { UPPER, LOWER, FULL }

    private class DayTemplate(val name: String, val focus: String, val slots: List<Slot>, val kind: DayKind)

    private fun s(vararg ids: String) = Slot(*ids)
    private fun s(ids: List<String>, beginner: List<String>) = Slot(*ids.toTypedArray(), beginner = beginner)

    private val fullA = DayTemplate(
        "Всё тело А", "Ноги, грудь, спина, плечи",
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("goblet_squat", "leg_press")),
            s("barbell_bench_press", "dumbbell_bench_press", "machine_chest_press"),
            s("lat_pulldown", "pull_up"),
            s("seated_dumbbell_press"),
            s("lying_leg_curl", "seated_leg_curl"),
            s("triceps_pushdown"),
            s("plank"),
        ),
        DayKind.FULL,
    )
    private val fullB = DayTemplate(
        "Всё тело Б", "Задняя поверхность бедра, спина, грудь",
        listOf(
            s("romanian_deadlift"),
            s("incline_dumbbell_press", "incline_barbell_press"),
            s("seated_cable_row", "dumbbell_row"),
            s("leg_press", "hack_squat"),
            s("lateral_raise"),
            s("dumbbell_curl", "hammer_curl"),
            s("cable_crunch", "crunch"),
        ),
        DayKind.FULL,
    )
    private val fullC = DayTemplate(
        "Всё тело В", "Ноги, ягодицы, спина, грудь",
        listOf(
            s(listOf("hack_squat", "leg_press"), beginner = listOf("leg_press")),
            s("dumbbell_row", "chest_supported_row"),
            s("machine_chest_press", "dumbbell_bench_press"),
            s("hip_thrust"),
            s("face_pull"),
            s("hammer_curl"),
            s("hanging_leg_raise", "crunch"),
        ),
        DayKind.FULL,
    )

    private val upperA = DayTemplate(
        "Верх А", "Грудь, спина, плечи, руки",
        listOf(
            s("barbell_bench_press", "dumbbell_bench_press"),
            s(listOf("barbell_row", "chest_supported_row"), beginner = listOf("chest_supported_row", "seated_cable_row")),
            s("lat_pulldown"),
            s("seated_dumbbell_press"),
            s("lateral_raise"),
            s("barbell_curl", "dumbbell_curl"),
            s("triceps_pushdown"),
        ),
        DayKind.UPPER,
    )
    private val lowerA = DayTemplate(
        "Низ А", "Квадрицепс, задняя поверхность бедра, икры",
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("leg_press", "goblet_squat")),
            s("romanian_deadlift"),
            s(listOf("leg_press", "hack_squat"), beginner = listOf("goblet_squat")),
            s("lying_leg_curl", "seated_leg_curl"),
            s("standing_calf_raise"),
            s("hanging_leg_raise", "crunch"),
            s("leg_extension"),
        ),
        DayKind.LOWER,
    )
    private val upperB = DayTemplate(
        "Верх Б", "Спина, грудь, плечи, руки",
        listOf(
            s("incline_dumbbell_press", "incline_barbell_press"),
            s(listOf("pull_up", "lat_pulldown"), beginner = listOf("lat_pulldown")),
            s("seated_cable_row", "dumbbell_row"),
            s("machine_chest_press", "dumbbell_bench_press"),
            s("face_pull", "rear_delt_fly"),
            s("hammer_curl"),
            s("overhead_dumbbell_extension", "skull_crusher"),
        ),
        DayKind.UPPER,
    )
    private val lowerB = DayTemplate(
        "Низ Б", "Ягодицы, задняя поверхность бедра, квадрицепс",
        listOf(
            s("hip_thrust"),
            s("bulgarian_split_squat", "walking_lunge"),
            s("leg_extension"),
            s("seated_leg_curl", "lying_leg_curl"),
            s("seated_calf_raise", "standing_calf_raise"),
            s("plank"),
            s("hip_abduction"),
        ),
        DayKind.LOWER,
    )

    private val push = DayTemplate(
        "Толкай", "Грудь, плечи, трицепс",
        listOf(
            s("barbell_bench_press", "dumbbell_bench_press"),
            s("incline_dumbbell_press"),
            s(listOf("overhead_press", "seated_dumbbell_press"), beginner = listOf("seated_dumbbell_press")),
            s("lateral_raise"),
            s("cable_crossover", "pec_deck"),
            s("triceps_pushdown"),
            s("overhead_dumbbell_extension"),
        ),
        DayKind.UPPER,
    )
    private val pull = DayTemplate(
        "Тяни", "Спина, задняя дельта, бицепс",
        listOf(
            s(listOf("pull_up", "lat_pulldown"), beginner = listOf("lat_pulldown")),
            s(listOf("barbell_row", "chest_supported_row"), beginner = listOf("chest_supported_row")),
            s("seated_cable_row", "dumbbell_row"),
            s("face_pull"),
            s("barbell_curl", "dumbbell_curl"),
            s("rear_delt_fly", "reverse_pec_deck"),
            s("hammer_curl"),
        ),
        DayKind.UPPER,
    )
    private val legs = DayTemplate(
        "Ноги", "Квадрицепс, ягодицы, задняя поверхность бедра",
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("leg_press")),
            s("romanian_deadlift"),
            s("leg_press", "hack_squat"),
            s("lying_leg_curl", "seated_leg_curl"),
            s("standing_calf_raise"),
            s("leg_extension"),
            s("hanging_leg_raise", "crunch"),
        ),
        DayKind.LOWER,
    )
    private val pushB = DayTemplate(
        "Толкай Б", "Плечи, грудь, трицепс",
        listOf(
            s(listOf("overhead_press", "seated_dumbbell_press"), beginner = listOf("seated_dumbbell_press")),
            s("incline_barbell_press", "incline_dumbbell_press"),
            s("dumbbell_bench_press", "machine_chest_press"),
            s("cable_lateral_raise", "lateral_raise"),
            s("pec_deck", "dumbbell_fly"),
            s("skull_crusher", "overhead_dumbbell_extension"),
            s("chest_dips", "push_up"),
        ),
        DayKind.UPPER,
    )
    private val pullB = DayTemplate(
        "Тяни Б", "Спина, трапеции, бицепс",
        listOf(
            s(listOf("deadlift", "t_bar_row"), beginner = listOf("chest_supported_row")),
            s("lat_pulldown"),
            s("dumbbell_row", "seated_cable_row"),
            s("reverse_pec_deck", "rear_delt_fly"),
            s("incline_dumbbell_curl", "dumbbell_curl"),
            s("preacher_curl"),
            s("dumbbell_shrug"),
        ),
        DayKind.UPPER,
    )
    private val legsB = DayTemplate(
        "Ноги Б", "Ягодицы, квадрицепс, икры",
        listOf(
            s(listOf("front_squat", "hack_squat"), beginner = listOf("hack_squat", "leg_press")),
            s("hip_thrust"),
            s("bulgarian_split_squat", "walking_lunge"),
            s("seated_leg_curl", "lying_leg_curl"),
            s("seated_calf_raise"),
            s("cable_crunch", "plank"),
            s("hip_adduction"),
        ),
        DayKind.LOWER,
    )

    private fun templates(days: Int): List<DayTemplate> = when {
        days <= 2 -> listOf(fullA, fullB)
        days == 3 -> listOf(fullA, fullB, fullC)
        days == 4 -> listOf(upperA, lowerA, upperB, lowerB)
        days == 5 -> listOf(upperA, lowerA, push, pull, legs)
        else -> listOf(push, pull, legs, pushB, pullB, legsB)
    }

    fun generate(
        goal: Goal,
        experience: Experience,
        daysPerWeek: Int,
        available: List<Exercise>,
        limits: ConditioningLimits = ConditioningLimits(intervalsAllowed = experience != Experience.BEGINNER),
    ): GeneratedProgram {
        val byId = available.associateBy { it.id }
        val slotCount = when (experience) {
            Experience.BEGINNER -> 5
            Experience.INTERMEDIATE -> 6
            Experience.ADVANCED -> 7
        }
        val templates = templates(daysPerWeek)
        val finishers = if (limits.intervalsAllowed) finisherDays(goal, templates.size) else emptySet()
        var finisherCount = 0
        val days = templates.mapIndexed { index, t ->
            val used = mutableSetOf<String>()
            val items = t.slots.mapNotNull { slot ->
                val candidates = (if (experience == Experience.BEGINNER) slot.beginner else null) ?: slot.ids.toList()
                val pick = (candidates + slot.ids).firstOrNull { it in byId && it !in used }
                pick?.let { used += it; byId.getValue(it) }
            }.take(slotCount).mapIndexed { order, e -> plan(e, goal, experience, firstCompound = order == 0) }
            val finisher = if (index in finishers) {
                val options = finisherOptions(t.kind, limits.lowImpactOnly).filter { it in byId && it !in used }
                // Разные дни получают разные упражнения, чтобы интервалы не надоедали.
                options.getOrNull(finisherCount % options.size.coerceAtLeast(1))?.let { byId.getValue(it) }
            } else {
                null
            }
            val withCardio = when {
                finisher != null -> {
                    finisherCount++
                    items + finisherItem(finisher, goal, experience)
                }
                needsCardio(goal, index, daysPerWeek) -> {
                    val cardio = listOf("treadmill_incline_walk", "stationary_bike").firstOrNull { it in byId }
                    if (cardio != null) items + cardioItem(byId.getValue(cardio), goal) else items
                }
                else -> items
            }
            PlannedDay(t.name, t.focus, withCardio)
        }
        val splitName = ProgramAdvisor.splitName(daysPerWeek)
        val intervals = if (finisherCount > 0) {
            ". Интервалы в конце тренировки $finisherCount ${timesWord(finisherCount)} в неделю" +
                if (limits.lowImpactOnly) ", без прыжков" else ""
        } else {
            ""
        }
        return GeneratedProgram(
            name = "$splitName, ${daysPerWeek} ${daysWordShort(daysPerWeek)} в неделю",
            description = ProgramAdvisor.repScheme(goal) + intervals,
            days = days,
        )
    }

    /**
     * В какие дни ставить интервалы. Снижение веса — 2 дня вместо спокойного кардио,
     * рельеф — один из двух кардио-дней, форма — один короткий раз в неделю.
     * Масса и сила — без интервалов: они мешают восстановлению ног и прибавке весов.
     */
    private fun finisherDays(goal: Goal, days: Int): Set<Int> = when (goal) {
        Goal.FAT_LOSS -> when (days) {
            2 -> setOf(1)
            3 -> setOf(0, 2)
            4 -> setOf(0, 3)
            5 -> setOf(1, 3)
            else -> setOf(1, 5)
        }
        Goal.RECOMP -> setOf((0 until days).last { needsCardio(goal, it, days) })
        Goal.FITNESS -> setOf(days - 1)
        Goal.MUSCLE_GAIN, Goal.STRENGTH -> emptySet()
    }

    /**
     * После дня верха — интервалы на всё тело и ноги, после дня ног — на руки и корпус,
     * чтобы не добивать уставшие мышцы. Прыжковые варианты — только если [lowImpact] выключен.
     */
    private fun finisherOptions(kind: DayKind, lowImpact: Boolean): List<String> = when (kind) {
        DayKind.UPPER -> if (lowImpact) listOf("low_impact_burpee", "kettlebell_swing") else listOf("burpee", "kettlebell_swing", "jump_squat")
        DayKind.LOWER -> listOf("battle_rope", "mountain_climber")
        DayKind.FULL -> if (lowImpact) listOf("low_impact_burpee", "mountain_climber") else listOf("burpee", "mountain_climber")
    }

    /** Раунды «работа — отдых»: средний уровень 6 по 20–30 секунд с отдыхом 40, опытный 8 с отдыхом 30. */
    private fun finisherItem(e: Exercise, goal: Goal, experience: Experience) = PlannedItem(
        exerciseId = e.id,
        sets = when {
            goal == Goal.FITNESS -> 5
            experience == Experience.ADVANCED -> 8
            else -> 6
        },
        repsMin = e.repsMin,
        repsMax = e.repsMax,
        restSec = if (experience == Experience.ADVANCED) 30 else 40,
    )

    private fun timesWord(n: Int) = if (n % 10 in 2..4 && n % 100 !in 12..14) "раза" else "раз"

    /** Кардио после силовой: при снижении веса каждый день, при рельефе два раза в неделю. */
    private fun needsCardio(goal: Goal, dayIndex: Int, days: Int): Boolean = when (goal) {
        Goal.FAT_LOSS -> true
        Goal.RECOMP -> when {
            days <= 2 -> true
            days == 3 -> dayIndex != 1
            else -> dayIndex == 1 || dayIndex == 3
        }
        else -> false
    }

    private fun cardioItem(e: Exercise, goal: Goal) = PlannedItem(
        exerciseId = e.id,
        sets = 1,
        repsMin = if (goal == Goal.FAT_LOSS) 25 else 20,
        repsMax = if (goal == Goal.FAT_LOSS) 40 else 30,
        restSec = 0,
    )

    fun plan(e: Exercise, goal: Goal, experience: Experience, firstCompound: Boolean = false): PlannedItem {
        if (e.isInterval) return finisherItem(e, goal, experience)
        val compound = e.mechanic == Mechanic.COMPOUND
        val sets = when {
            e.trackType == TrackType.CARDIO -> 1
            experience == Experience.BEGINNER && !compound -> 2
            experience == Experience.ADVANCED && compound -> 4
            else -> 3
        }
        val (min, max) = when (e.trackType) {
            TrackType.WEIGHT_REPS -> when (goal) {
                Goal.STRENGTH -> when {
                    firstCompound && compound -> 4 to 6
                    compound -> 6 to 8
                    else -> 8 to 12
                }
                Goal.MUSCLE_GAIN, Goal.RECOMP -> if (compound) 6 to 10 else 10 to 15
                Goal.FAT_LOSS -> if (compound) 8 to 12 else 12 to 15
                Goal.FITNESS -> if (compound) 10 to 12 else 12 to 15
            }
            else -> e.repsMin to e.repsMax
        }
        val rest = when {
            e.trackType == TrackType.CARDIO -> 0
            goal == Goal.STRENGTH -> if (compound) 180 else 90
            goal == Goal.FAT_LOSS || goal == Goal.FITNESS -> if (compound) 90 else 60
            else -> if (compound) 120 else 75
        }
        return PlannedItem(e.id, sets, min, max, rest)
    }

    private fun daysWordShort(n: Int) = when {
        n % 10 == 1 && n % 100 != 11 -> "день"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "дня"
        else -> "дней"
    }

    /**
     * Примерная длительность дня в минутах: на подход 45 секунд работы плюс отдых
     * (у упражнений на время — заданные секунды), минута на смену снаряда,
     * кардио по нижней границе, 8 минут на разминку. Округляется вверх до 5 минут.
     */
    fun estimateMinutes(items: List<PlannedItem>, cardioIds: Set<String>, timedIds: Set<String> = emptySet()): Int {
        var sec = 8 * 60
        items.forEach { it ->
            sec += if (it.exerciseId in cardioIds) {
                it.repsMin * 60
            } else {
                val work = if (it.exerciseId in timedIds) it.repsMax else 45
                it.sets * work + (it.sets - 1).coerceAtLeast(0) * it.restSec + 60
            }
        }
        val min = (sec + 59) / 60
        return ((min + 4) / 5) * 5
    }
}
