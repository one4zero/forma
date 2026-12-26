package com.trenapp.domain

import com.trenapp.i18n.I18n
import com.trenapp.i18n.k
import com.trenapp.i18n.ruForm
import com.trenapp.i18n.tr
import com.trenapp.data.model.Accent
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Level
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
            val bmi = Bmi.of(p.weightKg, p.heightCm)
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
 * мест в порядке важности ([GymDays], [HomeDays]); на каждое место есть несколько упражнений,
 * берётся первое доступное. Новичкам достаются первые 5 мест, среднему
 * уровню 6, опытным 7. Акцент добавляет в день ещё одно упражнение.
 */
object ProgramGenerator {

    fun generate(
        goal: Goal,
        experience: Experience,
        daysPerWeek: Int,
        available: List<Exercise>,
        limits: ConditioningLimits = ConditioningLimits(intervalsAllowed = experience != Experience.BEGINNER),
        setup: Setup = Setup(),
        /** Пока не по силам, см. [Reach]. Берётся, только если на это место больше нечего поставить. */
        tooMuch: (Exercise) -> Boolean = { false },
    ): GeneratedProgram {
        val byId = available.filter { HomeKit.fits(it, setup) }.associateBy { it.id }
        val beginner = experience == Experience.BEGINNER
        val slotCount = when (experience) {
            Experience.BEGINNER -> 5
            Experience.INTERMEDIATE -> 6
            Experience.ADVANCED -> 7
        }
        val templates = if (setup.home) HomeDays.of(daysPerWeek, setup.accent) else GymDays.of(daysPerWeek, setup.accent, goal)
        // Дома под полом соседи: прыжков программа не ставит.
        val quiet = limits.lowImpactOnly || setup.home
        val finishers = if (limits.intervalsAllowed) finisherDays(goal, templates.size, setup.home) else emptySet()
        var finisherCount = 0
        val base = templates.map { t ->
            val used = mutableSetOf<String>()
            t.slots.mapNotNull { slot ->
                val own = (if (beginner) slot.beginner else null) ?: slot.ids.toList()
                // Дома новичку трудный вариант взамен простого не подходит: там он не легче, а другой.
                val free = (if (setup.home) own else own + slot.ids).filter { it in byId && it !in used }
                (free.firstOrNull { !tooMuch(byId.getValue(it)) } ?: free.firstOrNull())?.let { used += it; byId.getValue(it) }
            }.take(slotCount)
        }
        val week = if (setup.accent == Accent.EVEN) AccentWeek(base, base.map { null }) else {
            AccentPlan(setup.accent) { plan(it, goal, experience, setup = setup).sets }.apply(base, templates.map { t ->
                t.extra(setup.accent).mapNotNull(byId::get).filter { !tooMuch(it) && (!beginner || it.level == Level.BEGINNER) }
            }, templates.map { it.extra(setup.accent).isNotEmpty() })
        }
        val chosen = week.days
        val days = templates.mapIndexed { index, t ->
            val used = chosen[index].map { it.id }.toSet()
            val items = chosen[index].mapIndexed { order, e ->
                plan(e, goal, experience, firstCompound = order == 0, setup = setup).let { if (e.id == week.more[index]) it.copy(sets = it.sets + 1) else it }
            }
            val finisher = if (index in finishers) {
                val options = finisherOptions(t.kind, quiet).filter { it in byId && it !in used }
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
                    val cardio = (if (setup.home) listOf("brisk_walk") else listOf("treadmill_incline_walk", "stationary_bike")).firstOrNull { it in byId }
                    if (cardio != null) items + cardioItem(byId.getValue(cardio), goal) else items
                }
                else -> items
            }
            PlannedDay(t.name, t.focus, withCardio)
        }
        val splitName = ProgramAdvisor.splitName(daysPerWeek, setup)
        val intervals = if (finisherCount > 0) {
            ". " + I18n.fill(ruForm(finisherCount, k("Интервалы в конце тренировки {0} раз в неделю"), k("Интервалы в конце тренировки {0} раза в неделю"), k("Интервалы в конце тренировки {0} раз в неделю")), arrayOf(finisherCount)) +
                if (quiet) ", " + k("без прыжков") else ""
        } else {
            ""
        }
        return GeneratedProgram(
            // В базу текст идёт по-русски, целыми кусками: так его переводит tr().
            name = "$splitName, " + I18n.fill(ruForm(daysPerWeek, k("{0} день в неделю"), k("{0} дня в неделю"), k("{0} дней в неделю")), arrayOf(daysPerWeek)),
            description = ProgramAdvisor.repScheme(goal, setup) + intervals + ProgramAdvisor.accentText(setup.accent) + ProgramAdvisor.armsText(setup),
            days = days,
        )
    }

    /**
     * В какие дни ставить интервалы. Снижение веса — 2 дня вместо спокойного кардио,
     * рельеф — один из двух кардио-дней, форма — один короткий раз в неделю.
     * Масса и сила — без интервалов: они мешают восстановлению ног и прибавке весов.
     */
    private fun finisherDays(goal: Goal, days: Int, home: Boolean): Set<Int> = when (goal) {
        Goal.FAT_LOSS -> when (days) {
            2 -> setOf(1)
            3 -> setOf(0, 2)
            4 -> setOf(0, 3)
            // Дома дни идут через один, верх и низ: интервалы после них разные.
            5 -> if (home) setOf(0, 3) else setOf(1, 3)
            else -> if (home) setOf(0, 3) else setOf(1, 5)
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

    /** План одного упражнения под профиль: так же его подбирают, когда ставят руками. */
    fun plan(e: Exercise, p: UserProfile, setup: Setup): PlannedItem = plan(e, p.goal, p.experience, setup = setup)

    fun plan(e: Exercise, goal: Goal, experience: Experience, firstCompound: Boolean = false, setup: Setup = Setup()): PlannedItem {
        if (e.isInterval) return finisherItem(e, goal, experience)
        val compound = e.mechanic == Mechanic.COMPOUND
        val home = setup.home
        // На пять повторов без гантелей не нагрузиться: и ради силы работаем повторами.
        val light = setup.noDumbbells && (e.equipment == Equipment.DUMBBELL || e.equipment == Equipment.HOUSEHOLD)
        val sets = when {
            e.trackType == TrackType.CARDIO -> 1
            experience == Experience.BEGINNER && !compound -> 2
            // На каждую ногу отдельно: четыре таких подхода — это восемь.
            home && e.id in HomeKit.sided -> 3
            experience == Experience.ADVANCED && compound -> 4
            else -> 3
        }
        val (min, max) = when (e.trackType) {
            // Дома вес один и тот же подолгу: диапазон шире, чтобы было куда расти повторами.
            TrackType.WEIGHT_REPS -> if (home) when (if (light && goal == Goal.STRENGTH) Goal.MUSCLE_GAIN else goal) {
                Goal.STRENGTH -> when {
                    firstCompound && compound -> 5 to 8
                    compound -> 8 to 12
                    else -> 10 to 15
                }
                Goal.MUSCLE_GAIN, Goal.RECOMP -> if (compound) 8 to 20 else 12 to 25
                Goal.FAT_LOSS -> if (compound) 10 to 20 else 12 to 25
                Goal.FITNESS -> if (compound) 10 to 20 else 12 to 20
            } else when (goal) {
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
            home -> when {
                goal == Goal.STRENGTH -> if (compound) 150 else 75
                compound -> if (goal == Goal.FAT_LOSS || goal == Goal.FITNESS) 75 else 90
                else -> 60
            }
            goal == Goal.STRENGTH -> if (compound) 180 else 90
            goal == Goal.FAT_LOSS || goal == Goal.FITNESS -> if (compound) 90 else 60
            else -> if (compound) 120 else 75
        }
        return PlannedItem(e.id, sets, min, max, rest)
    }

    /**
     * Примерная длительность дня в минутах: на подход 45 секунд работы плюс отдых
     * (у упражнений на время — заданные секунды), минута на смену снаряда,
     * кардио по нижней границе, 8 минут на разминку (дома 5). Подход на каждую сторону вдвое дольше.
     * Округляется вверх до 5 минут.
     */
    fun estimateMinutes(items: List<PlannedItem>, cardioIds: Set<String>, timedIds: Set<String> = emptySet(), home: Boolean = false): Int {
        var sec = if (home) 5 * 60 else 8 * 60
        items.forEach { it ->
            sec += if (it.exerciseId in cardioIds) {
                it.repsMin * 60
            } else {
                val work = (if (it.exerciseId in timedIds) it.repsMax else 45) * if (it.exerciseId in HomeKit.sided) 2 else 1
                it.sets * work + (it.sets - 1).coerceAtLeast(0) * it.restSec + 60
            }
        }
        val min = (sec + 59) / 60
        return ((min + 4) / 5) * 5
    }
}
