package com.trenapp.data.repo

import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.PlateauDao
import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.db.ProgramDao
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.ProgramExerciseEntity
import com.trenapp.data.db.WorkoutDao
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ExerciseRepository.Companion.toModel
import com.trenapp.domain.ExerciseSession
import com.trenapp.domain.ExerciseStatus
import com.trenapp.domain.HomeKit
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.Past
import com.trenapp.domain.Plateau
import com.trenapp.domain.PlateauAdvice
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.Progression
import com.trenapp.domain.Reach
import com.trenapp.domain.Setup
import com.trenapp.domain.StepKind
import com.trenapp.domain.SwapBack
import com.trenapp.domain.Trend
import com.trenapp.domain.rangeBefore
import com.trenapp.domain.rowIds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Упражнение с его состоянием и тем, что предложить при застое. */
data class ExerciseInsight(
    val exercise: Exercise,
    val status: ExerciseStatus,
    val sessions: List<ExerciseSession>,
    /** Упражнение из активной программы: шаги «диапазон» и «замена» меняют его там. */
    val programItem: ProgramExerciseEntity?,
    /** Цель с дефицитом калорий: удержание силы — уже хороший результат. */
    val deficit: Boolean,
    val advice: PlateauAdvice?,
    /** Тренировки, по которым судили: только те, что прошли там же, где идёт программа. */
    val counted: List<ExerciseSession> = sessions,
) {
    val stalled: Boolean get() = status.trend == Trend.STALLED || status.trend == Trend.DECLINING
}

/** Подсказки программы: застой, лёгкая неделя (идёт или пора начать) и возврат к прежнему варианту. */
class PlateauNotices(
    val stalls: List<ExerciseInsight>,
    val week: PlateauStepEntity?,
    /** Почему пора лёгкая неделя для всей программы; null — не пора. */
    val weekReason: String?,
    val returns: List<ReturnItem>,
)

/** Возврат после блока в другом диапазоне или после замены упражнения. */
data class ReturnItem(val step: PlateauStepEntity, val exercise: Exercise?, val back: Exercise?)

/**
 * Застой и разгрузки: состояние каждого упражнения, шаги лестницы и лёгкая неделя для всей программы.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlateauRepository(
    private val workoutDao: WorkoutDao,
    private val dao: PlateauDao,
    private val programDao: ProgramDao,
    private val exerciseDao: ExerciseDao,
    private val programs: ProgramRepository,
    private val store: ProfileStore,
) {
    val steps: Flow<List<PlateauStepEntity>> = dao.observeAll()

    private val exercisesById: Flow<Map<String, Exercise>> =
        exerciseDao.observeAllIncludingArchived().map { list -> list.associate { it.id to it.toModel() } }.flowOn(Dispatchers.Default)

    private val programItems: Flow<List<ProgramExerciseEntity>> = programDao.observeActive().flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else programDao.observeProgramExercises(p.id)
    }

    /** Действующая программа с пунктами. */
    private class Plan(val program: ProgramEntity?, val items: List<ProgramExerciseEntity>) {
        fun setup(profile: UserProfile): Setup =
            program?.let { ProgramFit.setupOf(it, profile, items.map { i -> i.exerciseId }) } ?: Setup.of(profile)
    }

    private val plan: Flow<Plan> = combine(programDao.observeActive(), programItems) { p, items -> Plan(p, items) }

    /** Все упражнения с тренировками за 16 недель: от застоя к росту. */
    val insights: Flow<List<ExerciseInsight>> = combine(
        workoutDao.observeSetsSince(System.currentTimeMillis() - 16 * Plateau.WEEK),
        steps,
        exercisesById,
        plan,
        store.profile,
    ) { rows, steps, byId, plan, profile ->
        val items = plan.items
        val setup = plan.setup(profile)
        val lifted = rows.filter { it.set.weight > 0 && it.set.reps >= 5 }.map { it.set.exerciseId }.toSet()
        val pullUps = rows.filter { it.set.exerciseId == "pull_up" }.maxOfOrNull { it.set.reps }
        val able = byId.values.filter { !Reach.tooMuch(it, profile, pullUps, lifted) }
        val now = System.currentTimeMillis()
        val goal = NutritionCalculator.safeGoal(profile)
        val deficit = Plateau.inDeficit(goal)
        val inProgram = items.map { it.exerciseId }.toSet()
        rows.groupBy { it.set.exerciseId }.mapNotNull { (id, list) ->
            val e = byId[id] ?: return@mapNotNull null
            if (e.trackType == TrackType.CARDIO || e.isInterval) return@mapNotNull null
            val sessions = ExerciseSession.group(list)
            val item = items.firstOrNull { it.exerciseId == id }
            // Судим по тренировкам там же, где идёт программа: дома и в зале веса разные.
            val mine = Past.of(e, sessions, setup).sessions
            val status = Plateau.status(
                e.trackType, mine, Plateau.since(id, steps), Plateau.threshold(goal), now,
                ceiling = item?.repsMax ?: e.repsMax,
                home = setup.home,
            )
            val advice = if (status.trend == Trend.STALLED || status.trend == Trend.DECLINING) {
                advise(e, mine, status, item, steps, able, inProgram, now, setup)
            } else {
                null
            }
            ExerciseInsight(e, status, sessions, item, deficit, advice, mine)
        }.sortedWith(
            compareBy<ExerciseInsight> {
                when (it.status.trend) {
                    Trend.DECLINING -> 0
                    Trend.STALLED -> 1
                    Trend.RISING -> 2
                    Trend.HOLDING -> 3
                    Trend.NEW -> 4
                }
            }.thenByDescending { it.sessions.lastOrNull()?.startedAt ?: 0L },
        )
    }.flowOn(Dispatchers.Default)

    /** Застой в упражнениях: сначала те, что в программе. */
    val stalls: Flow<List<ExerciseInsight>> = insights.map(::stalled)

    private fun stalled(list: List<ExerciseInsight>) = list.filter { it.stalled }.sortedByDescending { it.programItem != null }

    val activeWeek: Flow<PlateauStepEntity?> = steps.map { Plateau.activeWeek(it) }

    /** Блоки в другом диапазоне и замены, срок которых вышел. */
    val returns: Flow<List<ReturnItem>> = combine(steps, exercisesById, programItems) { steps, byId, items ->
        Plateau.dueReturns(steps, items).map { s ->
            when (s.kind) {
                StepKind.VARIANT.name -> ReturnItem(s, byId[s.toValue], byId[SwapBack.parse(s.fromValue).exerciseId])
                else -> ReturnItem(s, byId[s.exerciseId], null)
            }
        }
    }

    /** Все подсказки одним снимком: анализ силы для них считается один раз. */
    val notices: Flow<PlateauNotices> = combine(
        insights,
        steps,
        workoutDao.observeFinishedStartsSince(System.currentTimeMillis() - 20 * Plateau.WEEK),
        programDao.observeActive(),
        returns,
    ) { insights, steps, starts, program, returns ->
        val week = Plateau.activeWeek(steps)
        val reason = when {
            program == null || week != null -> null
            // Пока идёт возвращение после перерыва, нагрузка и так снижена.
            reentryDaysLeft(program) > 0 -> null
            else -> Plateau.weekDue(insights.count { it.stalled && it.programItem != null }, starts, steps)
        }
        PlateauNotices(stalled(insights), week, reason, returns)
    }.flowOn(Dispatchers.Default)

    /** История одного упражнения, от старых тренировок к новым. */
    fun history(exerciseId: String): Flow<List<ExerciseSession>> =
        workoutDao.observeExerciseSets(exerciseId).map { ExerciseSession.group(it) }

    fun insight(exerciseId: String): Flow<ExerciseInsight?> = insights.map { list -> list.firstOrNull { it.exercise.id == exerciseId } }

    private fun advise(
        e: Exercise,
        sessions: List<ExerciseSession>,
        status: ExerciseStatus,
        item: ProgramExerciseEntity?,
        steps: List<PlateauStepEntity>,
        all: List<Exercise>,
        inProgram: Set<String>,
        now: Long,
        setup: Setup,
    ): PlateauAdvice {
        val variant = Plateau.variantFor(e, HomeKit.swaps(e, all, setup).filter { !it.isCustom || it.id == e.id }, inProgram)
        val step = e.weightStep.takeIf { it > 0 } ?: 2.5
        val mine = steps.filter { it.exerciseId == e.id || it.kind == StepKind.WEEK.name }
        val last = sessions.lastOrNull { it.regular }?.let { Plateau.performance(e.trackType, it.sets) }
        val kind = Plateau.nextStep(
            e, mine, item != null, variant, now,
            anyWeight = !setup.home && (last == null || last.top > 0),
        )
        return when (kind) {
            StepKind.RANGE -> {
                val (min, max) = Plateau.altRange(item?.repsMin ?: e.repsMin, item?.repsMax ?: e.repsMax, e.mechanic)
                PlateauAdvice(kind, min to max, Plateau.weightForRange(last?.e1rm ?: status.best?.e1rm ?: 0.0, min, step))
            }
            StepKind.VARIANT -> PlateauAdvice(kind, variant = variant, rangeTried = Plateau.rangeTried(mine, now))
            else -> PlateauAdvice(StepKind.DELOAD, weight = last?.let { l -> Plateau.deloadWeight(l.top, step).takeIf { it >= l.top * Progression.LIGHTER } })
        }
    }

    /** Это упражнение во всех днях программы: в сплите оно может стоять дважды. */
    private suspend fun rows(exerciseId: String): List<ProgramExerciseEntity> =
        programDao.getActive()?.let { p -> programDao.getProgramExercises(p.id).filter { it.exerciseId == exerciseId } }.orEmpty()

    private fun ProgramExerciseEntity.range() = "$repsMin-$repsMax"

    /** Двойное нажатие не должно завести второй такой же шаг: он остался бы открытым и облегчил бы ещё одну тренировку. */
    private val applying = Mutex()

    /** Применить шаг лестницы к упражнению. */
    suspend fun apply(insight: ExerciseInsight, kind: StepKind = insight.advice?.kind ?: StepKind.DELOAD): Unit = applying.withLock {
        val now = System.currentTimeMillis()
        val e = insight.exercise
        val item = insight.programItem
        when (kind) {
            StepKind.RANGE -> {
                val pe = item ?: return
                val range = insight.advice?.range ?: return
                // Те же повторы в другой день тоже меняем. Свой диапазон, выбранный там нарочно, не трогаем.
                val changed = rows(e.id).filter { it.range() == pe.range() }
                if (changed.isEmpty()) return
                changed.forEach { programs.setReps(it.id, range.first, range.second) }
                dao.insert(
                    PlateauStepEntity(
                        exerciseId = e.id, kind = kind.name, appliedAt = now, untilAt = now + 5 * Plateau.WEEK,
                        programExerciseId = pe.id, fromValue = pe.range() + "|" + changed.joinToString(",") { it.id.toString() },
                        toValue = "${range.first}-${range.second}",
                        weight = insight.advice.weight,
                    ),
                )
            }
            StepKind.VARIANT -> {
                val pe = item ?: return
                val v = insight.advice?.variant ?: return
                val rows = rows(e.id).ifEmpty { return }
                // Если ещё идёт блок в другом диапазоне, запоминаем повторы до него: вернуть надо их. Сам блок на этом закончен.
                // Блок из прошлой программы, забытый старой версией, сюда не относится: его пунктов уже нет.
                val block = dao.getAll().lastOrNull { s ->
                    s.kind == StepKind.RANGE.name && s.exerciseId == e.id && s.closedAt == null && rows.any { it.id in s.rowIds }
                }
                val before = block?.rangeBefore?.split("-")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }
                val back = SwapBack(
                    e.id,
                    rows.map { r ->
                        val old = before?.takeIf { r.id in block.rowIds && r.range() == block.toValue } ?: listOf(r.repsMin, r.repsMax)
                        SwapBack.Plan(r.id, old[0], old[1], r.restSec)
                    },
                )
                val profile = store.profile.first()
                rows.forEach { programs.replaceExercise(it.id, v.id, profile) }
                block?.let { dao.update(it.copy(closedAt = now)) }
                dao.insert(
                    PlateauStepEntity(
                        exerciseId = e.id, kind = kind.name, appliedAt = now, untilAt = now + 6 * Plateau.WEEK,
                        programExerciseId = pe.id, fromValue = back.encode(), toValue = v.id,
                    ),
                )
            }
            StepKind.HOLD -> dao.insert(PlateauStepEntity(exerciseId = e.id, kind = kind.name, appliedAt = now, closedAt = now))
            else -> {
                if (Plateau.pendingDeload(e.id, dao.getAll()) != null) return
                dao.insert(PlateauStepEntity(exerciseId = e.id, kind = StepKind.DELOAD.name, appliedAt = now))
            }
        }
    }

    /** Лёгкая неделя для всей программы: 7 дней веса −10 % и меньше подходов. */
    suspend fun startWeek(): Unit = applying.withLock {
        if (Plateau.activeWeek(dao.getAll()) != null) return
        val now = System.currentTimeMillis()
        dao.insert(PlateauStepEntity(kind = StepKind.WEEK.name, appliedAt = now, untilAt = now + 7 * Plateau.DAY))
    }

    suspend fun endWeek(step: PlateauStepEntity) = dao.update(step.copy(closedAt = System.currentTimeMillis()))

    /** «Не сейчас»: две недели не напоминать. */
    suspend fun skipWeek() {
        val now = System.currentTimeMillis()
        dao.insert(PlateauStepEntity(kind = StepKind.WEEK_SKIP.name, appliedAt = now, closedAt = now))
    }

    /** Вернуть прежний диапазон или упражнение ([revert]) либо оставить как есть. */
    suspend fun finishReturn(item: ReturnItem, revert: Boolean) {
        val s = item.step
        if (revert) {
            when (s.kind) {
                StepKind.RANGE.name -> {
                    val old = s.rangeBefore.split("-").mapNotNull { it.toIntOrNull() }
                    // Упражнение с тех пор заменили — у нового свой диапазон. Повторы в другом дне правили руками — их и оставляем.
                    if (old.size == 2) {
                        rows(s.exerciseId.orEmpty()).filter { it.id == s.programExerciseId || (it.id in s.rowIds && it.range() == s.toValue) }
                            .forEach { programs.setReps(it.id, old[0], old[1]) }
                    }
                }
                StepKind.VARIANT.name -> {
                    val back = SwapBack.parse(s.fromValue)
                    val profile = store.profile.first()
                    rows(s.toValue).forEach { pe ->
                        val plan = back.plans.firstOrNull { it.itemId == pe.id }
                        // Новое упражнение добавили в этот день сами: оно к замене не относится.
                        if (plan == null && pe.id != s.programExerciseId) return@forEach
                        programs.replaceExercise(pe.id, back.exerciseId, profile)
                        if (plan != null) {
                            programs.setReps(pe.id, plan.repsMin, plan.repsMax)
                            programs.setRest(pe.id, plan.restSec)
                        }
                    }
                }
            }
        }
        dao.update(s.copy(closedAt = System.currentTimeMillis()))
    }

    /** Отменить назначенную, но ещё не сделанную разгрузку. Её не было, поэтому и следа не остаётся. */
    suspend fun cancel(step: PlateauStepEntity) = dao.delete(step)
}
