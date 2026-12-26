package com.trenapp.data.repo

import com.trenapp.i18n.k
import com.trenapp.domain.DeloadKind
import com.trenapp.domain.Effort
import com.trenapp.domain.ExerciseSession
import com.trenapp.domain.Past
import com.trenapp.domain.Plateau
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.rowIds
import com.trenapp.domain.ProgressionContext
import com.trenapp.domain.StepKind
import kotlin.math.ceil
import androidx.room.withTransaction
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.ProgramDao
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.db.WorkoutDao
import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ExerciseRepository.Companion.toModel
import com.trenapp.domain.Progression
import com.trenapp.domain.HomeKit
import com.trenapp.domain.ProgramGenerator
import com.trenapp.domain.Setup
import com.trenapp.domain.StartingWeights
import com.trenapp.domain.Suggestion
import com.trenapp.domain.WorkoutEnd
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Упражнение внутри идущей тренировки. */
data class WorkoutExercise(
    val exercise: Exercise,
    val order: Int,
    val sets: List<WorkoutSetEntity>,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
    /** Нажали «Завершить упражнение». */
    val closed: Boolean = false,
) {
    /** Все подходы отмечены (или лишние убраны кнопкой «Завершить упражнение»). */
    val isComplete: Boolean get() = sets.isNotEmpty() && sets.all { it.isDone }

    /** Сделано и завершено кнопкой: до неё можно добавить ещё подход, поэтому само оно не сворачивается. */
    val isFinished: Boolean get() = closed && isComplete
    val doneSets: Int get() = sets.count { it.isDone }

    /** Когда отметили первый подход; null — ещё не начинали. */
    val startedAt: Long? get() = sets.mapNotNull { if (it.isDone) it.completedAt else null }.minOrNull()
}

data class ActiveWorkout(
    val session: WorkoutSessionEntity,
    val exercises: List<WorkoutExercise>,
    /** Где и с чем занимаются. */
    val setup: Setup = Setup(),
) {
    val doneSets: Int get() = exercises.sumOf { e -> e.sets.count { it.isDone } }
    val totalSets: Int get() = exercises.sumOf { it.sets.size }
    val doneExercises: Int get() = exercises.count { it.isFinished }

    /** Все упражнения завершены: осталось завершить саму тренировку. */
    val allFinished: Boolean get() = exercises.isNotEmpty() && exercises.all { it.isFinished }
    val isPaused: Boolean get() = session.pausedAt != null

    /** На чём остановились: начатое упражнение, иначе первое несделанное; null — сделаны все. */
    val current: WorkoutExercise? get() = exercises.filter { !it.isFinished }.let { left -> left.firstOrNull { e -> e.sets.any { it.isDone } } ?: left.firstOrNull() }

    /** Какое по счёту это упражнение за тренировку: считаем начатые раньше него, а не место в списке. */
    fun ordinal(we: WorkoutExercise): Int {
        val start = we.startedAt ?: Long.MAX_VALUE
        return exercises.count { it.order != we.order && (it.startedAt ?: Long.MAX_VALUE) < start } + 1
    }

    /** Поднято за отмеченные подходы, кг. */
    val volume: Double get() = exercises.sumOf { e -> e.sets.sumOf { if (it.isDone) it.weight * it.reps else 0.0 } }

    /** Сколько идёт тренировка без пауз, мс. [now] — системное время. */
    fun activeMs(now: Long): Long {
        val pausedNow = session.pausedAt?.let { now - it } ?: 0L
        return (now - session.startedAt - session.pausedMs - pausedNow).coerceAtLeast(0)
    }
}

data class ExerciseResult(
    val exercise: Exercise,
    val sets: List<WorkoutSetEntity>,
    val isRecord: Boolean,
)

data class WorkoutResult(
    val session: WorkoutSessionEntity,
    val exercises: List<ExerciseResult>,
    /** Поднято в прошлой такой же тренировке, кг; null — сравнить не с чем или нечестно. */
    val volumeBefore: Double? = null,
    /** Занимались дома. */
    val home: Boolean = false,
) {
    /** Длительность без пауз. */
    val durationMin: Int
        get() = (((session.finishedAt ?: session.startedAt) - session.startedAt - session.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    val pausedMin: Int get() = (session.pausedMs / 60_000).toInt()

    /** Средний записанный отдых между подходами, секунды; null — не записан. После последнего подхода отдыха уже нет. */
    val avgRestSec: Int?
        get() {
            val sets = exercises.flatMap { it.sets }
            val last = sets.maxByOrNull { it.completedAt ?: 0L }
            return sets.filter { it !== last && it.restSec > 0 }.map { it.restSec }.takeIf { it.isNotEmpty() }?.average()?.toInt()
        }
    val sets: Int get() = exercises.sumOf { it.sets.size }
    val volume: Double get() = exercises.sumOf { e -> e.sets.sumOf { it.weight * it.reps } }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutRepository(
    private val db: AppDatabase,
    private val dao: WorkoutDao,
    private val programDao: ProgramDao,
    private val exerciseDao: ExerciseDao,
    private val programs: ProgramRepository,
    private val store: com.trenapp.data.prefs.ProfileStore,
    private val plateauDao: com.trenapp.data.db.PlateauDao,
) {
    private val exercisesById: Flow<Map<String, Exercise>> =
        exerciseDao.observeAllIncludingArchived().map { list -> list.associate { it.id to it.toModel() } }

    val unfinished: Flow<WorkoutSessionEntity?> = dao.observeUnfinished()

    /** Идущая тренировка со всеми подходами. */
    val running: Flow<ActiveWorkout?> = unfinished.map { it?.id }.distinctUntilChanged().flatMapLatest { id -> if (id == null) flowOf(null) else observe(id) }

    val history: Flow<List<SessionSummary>> = dao.observeHistory()

    val lastFinished: Flow<SessionSummary?> = dao.observeHistory(1).map { it.firstOrNull() }

    /** Первые [limit] тренировок истории, от новых к старым. */
    fun historyPage(limit: Int): Flow<List<SessionSummary>> = dao.observeHistory(limit)

    val finishedCount: Flow<Int> = dao.observeFinishedCount()

    fun finishedStartsSince(from: Long): Flow<List<Long>> = dao.observeFinishedStartsSince(from)

    fun sessionsBetween(from: Long, to: Long): Flow<List<com.trenapp.data.db.SessionStamp>> = dao.observeSessionsBetween(from, to)

    fun finishedBetween(from: Long, to: Long): Flow<List<com.trenapp.data.db.SessionStamp>> =
        dao.observeFinishedBetween(from, to)

    fun observe(sessionId: Long): Flow<ActiveWorkout?> =
        dao.observeSession(sessionId).flatMapLatest { session ->
            if (session == null) {
                flowOf(null)
            } else {
                val planFlow: Flow<Map<String, Triple<Int, Int, Int>>> = session.programDayId?.let { dayId ->
                    programDao.observeDayExercises(dayId).map { list ->
                        list.associate { it.exerciseId to Triple(it.repsMin, it.repsMax, it.restSec) }
                    }
                } ?: flowOf(emptyMap())
                val condFlow = store.profile.map { it to conditions(session, it).setup }
                combine(dao.observeSets(sessionId), exercisesById, planFlow, condFlow) { sets, byId, plan, (profile, setup) ->
                    val grouped = sets.groupBy { it.exerciseOrder }.toSortedMap()
                    ActiveWorkout(
                        session,
                        grouped.mapNotNull { (order, list) ->
                            val e = byId[list.first().exerciseId] ?: return@mapNotNull null
                            // Упражнение не из программы: тот же план, по которому ему подобрали вес.
                            val p = plan[e.id] ?: ProgramGenerator.plan(e, profile, setup).let { Triple(it.repsMin, it.repsMax, it.restSec) }
                            WorkoutExercise(
                                exercise = e,
                                order = order,
                                sets = list.sortedBy { it.setIndex },
                                repsMin = p.first,
                                repsMax = p.second,
                                // Свободная тренировка: отдых из настроек. У интервалов он часть самого упражнения.
                                restSec = if (session.programDayId == null && e.trackType != TrackType.CARDIO && !e.isInterval) profile.restTimerSec else p.third,
                                closed = order in session.closedOrders,
                            )
                        },
                        setup,
                    )
                }
            }
        }

    /** Где, с чем и по какой программе занимаются: от этого зависят веса, повторы и замены. */
    private class Conditions(val setup: Setup, /** Пункты действующей программы. */ val items: Set<Long>)

    private suspend fun conditions(session: WorkoutSessionEntity, profile: UserProfile): Conditions {
        val active = programDao.getActive()
        val items = active?.let { programDao.getProgramExercises(it.id) }.orEmpty()
        val own = active?.takeIf { it.id == session.programId }?.let { a -> ProgramFit.setupOf(a, profile, items.map { it.exerciseId }) }
        // Свободная тренировка, или программу сменили посреди неё: место — где начали, снаряжение — из профиля.
        val setup = own?.takeIf { it.home == session.home } ?: Setup.of(profile.copy(place = if (session.home) TrainPlace.HOME else TrainPlace.GYM))
        return Conditions(setup, items.map { it.id }.toSet())
    }

    /** Сейчас часы поста: тренировка пойдёт в облегчённом режиме. */
    private suspend fun fastingNow(): Boolean = store.fastSettings.first().fastingAt(java.time.LocalDateTime.now())

    /** Разгрузка для упражнения сегодня: лёгкая неделя или назначенная разгрузка именно его. */
    private fun deloadFor(e: Exercise, steps: List<com.trenapp.data.db.PlateauStepEntity>): DeloadKind? = when {
        e.trackType == TrackType.CARDIO -> null
        Plateau.activeWeek(steps) != null -> DeloadKind.WEEK
        Plateau.pendingDeload(e.id, steps) != null -> DeloadKind.EXERCISE
        else -> null
    }

    /** Начинать тренировку можно по одной: два быстрых нажатия не создадут две. */
    private val starting = Mutex()

    /** Сколько простояли на паузе после последнего отмеченного подхода, мс: это время — не работа и не отдых. */
    val pausedSinceMark = MutableStateFlow(0L)

    /** Тренировка ещё идёт: не завершена и не удалена. */
    suspend fun isRunning(sessionId: Long): Boolean = dao.getSession(sessionId)?.let { it.finishedAt == null } ?: false

    /** Начинает тренировку по дню программы. Если какая-то тренировка уже идёт, возвращает её. */
    suspend fun startFromDay(day: ProgramDayView): Long = starting.withLock {
        // Одной транзакцией: прерванный старт не оставит пустую тренировку без подходов.
        db.withTransaction { create(day) }
    }

    private suspend fun create(day: ProgramDayView): Long {
        dao.getUnfinished()?.let { return it.id }
        val program = programDao.getActive()
        val reentry = program != null && reentryDaysLeft(program) > 0
        val fasting = fastingNow()
        val profile = store.profile.first()
        val place = program?.takeIf { it.id == day.day.programId }
            ?.let { p -> ProgramFit.setupOf(p, profile, programDao.getProgramExercises(p.id).map { it.exerciseId }) } ?: Setup.of(profile)
        val session = WorkoutSessionEntity(
            programId = day.day.programId,
            programDayId = day.day.id,
            ruTitle = day.day.ruName,
            startedAt = System.currentTimeMillis(),
            fasting = fasting,
            home = place.home,
            dumbbells = place.home && !place.noDumbbells,
        )
        val sessionId = dao.insertSession(session)
        val where = conditions(session, profile)
        val steps = plateauDao.getAll()
        val rows = day.exercises.flatMapIndexed { order, pe ->
            val e = pe.exercise
            val deload = deloadFor(e, steps)
            var sets = if (reentry && e.trackType != TrackType.CARDIO) minOf(pe.item.sets, 2) else pe.item.sets
            // Лёгкая неделя: подходов меньше, примерно на 40 %.
            if (deload == DeloadKind.WEEK) sets = minOf(sets, maxOf(2, ceil(pe.item.sets * 0.6).toInt()))
            val suggestion = suggestionFor(e, sets, pe.item.repsMin, pe.item.repsMax, sessionId, reentry, profile, where, fasting, deload, steps)
            // Лёгкая неделя засчитывает и разгрузку, назначенную раньше: второй раз подряд она не нужна.
            if (deload != null) Plateau.pendingDeload(e.id, steps)?.let { plateauDao.update(it.copy(sessionId = sessionId)) }
            buildRows(sessionId, e, order, sets, suggestion, dao.lastSetsFor(e.id, sessionId).lastOrNull(), deload != null)
        }
        dao.insertSets(rows)
        return sessionId
    }

    /** Тренировка без программы: упражнения добавляются по ходу. */
    suspend fun startEmpty(): Long = starting.withLock {
        dao.getUnfinished()?.let { return it.id }
        val place = Setup.of(store.profile.first())
        dao.insertSession(
            WorkoutSessionEntity(
                ruTitle = k("Свободная тренировка"), startedAt = System.currentTimeMillis(), fasting = fastingNow(),
                home = place.home, dumbbells = place.home && !place.noDumbbells,
            ),
        )
    }

    suspend fun addExercise(sessionId: Long, exerciseId: String, profile: UserProfile) {
        val e = exerciseDao.get(exerciseId)?.toModel() ?: return
        val session = dao.getSession(sessionId) ?: return
        val where = conditions(session, profile)
        val plan = ProgramGenerator.plan(e, profile, where.setup)
        val order = (dao.getSets(sessionId).maxOfOrNull { it.exerciseOrder } ?: -1) + 1
        val fasting = session.fasting
        val steps = plateauDao.getAll()
        val deload = deloadFor(e, steps)
        val suggestion = suggestionFor(e, plan.sets, plan.repsMin, plan.repsMax, sessionId, reentry = false, profile, where, fasting, deload, steps)
        if (deload != null) Plateau.pendingDeload(e.id, steps)?.let { plateauDao.update(it.copy(sessionId = sessionId)) }
        dao.insertSets(buildRows(sessionId, e, order, plan.sets, suggestion, dao.lastSetsFor(e.id, sessionId).lastOrNull(), deload != null))
    }

    /**
     * Заменяет упражнение только в этой тренировке, программа не меняется. Новое встаёт на то же место и с тем же
     * числом подходов. Уже отмеченные подходы прежнего остаются: оно уходит в «Сделано» строкой выше,
     * а новому достаются только несделанные.
     */
    suspend fun replaceExercise(sessionId: Long, order: Int, newExerciseId: String, profile: UserProfile) = db.withTransaction {
        val session = dao.getSession(sessionId) ?: return@withTransaction
        if (session.finishedAt != null) return@withTransaction
        val all = dao.getSets(sessionId)
        val mine = all.filter { it.exerciseOrder == order }
        val old = mine.firstOrNull()?.let { exerciseDao.get(it.exerciseId)?.toModel() } ?: return@withTransaction
        val e = exerciseDao.get(newExerciseId)?.toModel() ?: return@withTransaction
        if (e.id == old.id) return@withTransaction
        val (done, undone) = mine.partition { it.isDone }
        undone.forEach { dao.deleteSet(it.id) }
        var closed = session.closedOrders - order
        if (done.isNotEmpty()) {
            // Номер остаётся новому упражнению: на него смотрят экран и таймер отдыха. Прежнее сдвигаем на строку выше.
            if (all.any { it.exerciseOrder == order - 1 }) {
                dao.shiftOrdersBefore(sessionId, order)
                closed = closed.map { if (it < order) it - 1 else it }.toSet()
            }
            done.forEach { dao.updateSet(it.copy(exerciseOrder = order - 1)) }
            closed = closed + (order - 1)
        }
        dao.setClosedExercises(sessionId, closed.sorted().joinToString(","))

        val where = conditions(session, profile)
        val plan = ProgramGenerator.plan(e, profile, where.setup)
        // Кардио и интервалы считаются иначе, чем силовые: число подходов берём из плана.
        val sets = when {
            e.trackType == TrackType.CARDIO || e.isInterval || old.isInterval || old.trackType == TrackType.CARDIO -> plan.sets
            else -> undone.size.coerceAtLeast(1)
        }
        val program = programDao.getActive()
        val reentry = program != null && program.id == session.programId && reentryDaysLeft(program) > 0
        val steps = plateauDao.getAll()
        val deload = deloadFor(e, steps)
        val suggestion = suggestionFor(e, sets, plan.repsMin, plan.repsMax, sessionId, reentry, profile, where, session.fasting, deload, steps)
        if (deload != null) Plateau.pendingDeload(e.id, steps)?.let { plateauDao.update(it.copy(sessionId = sessionId)) }
        dao.insertSets(buildRows(sessionId, e, order, sets, suggestion, dao.lastSetsFor(e.id, sessionId).lastOrNull(), deload != null))
    }

    /** Подсказки для каждого упражнения тренировки: что было в прошлый раз и что делать сегодня. */
    suspend fun hints(workout: ActiveWorkout): Map<Int, String> {
        val program = programDao.getActive()
        val reentry = program != null && program.id == workout.session.programId && reentryDaysLeft(program) > 0
        val profile = store.profile.first()
        val steps = plateauDao.getAll()
        val week = Plateau.activeWeek(steps, workout.session.startedAt + 1) != null
        val where = conditions(workout.session, profile)
        val here = workout.exercises.map { it.exercise.id }.toSet()
        return workout.exercises.associate { we ->
            val deload = if (we.sets.any { it.deload }) (if (week) DeloadKind.WEEK else DeloadKind.EXERCISE) else null
            we.order to suggestionFor(
                we.exercise, we.sets.size, we.repsMin, we.repsMax, workout.session.id, reentry, profile, where,
                workout.session.fasting, deload, steps, here,
            ).message
        }
    }

    private suspend fun suggestionFor(
        e: Exercise,
        sets: Int,
        repsMin: Int,
        repsMax: Int,
        sessionId: Long,
        reentry: Boolean,
        profile: UserProfile,
        where: Conditions,
        fasting: Boolean = false,
        deload: DeloadKind? = null,
        steps: List<com.trenapp.data.db.PlateauStepEntity> = emptyList(),
        /** Что ещё в этой тренировке. */
        here: Set<String> = emptySet(),
    ): Suggestion {
        val setup = where.setup
        val noWeight = setup.noWeight(e)
        // С запасом: за полгода дома тренировки из зала не должны выпасть из виду.
        val past = Past.of(e, ExerciseSession.group(dao.recentExerciseSets(e.id, sessionId, 120)), setup)
        val recent = past.sessions
        // Разгрузки в прогрессию не идут: считаем от последней обычной тренировки.
        val regular = recent.filter { !it.deload }
        // Кардио в пост короче нарочно: его минуты на обычный день не переносим.
        val last = regular.lastOrNull { e.trackType != TrackType.CARDIO || fasting || !it.fasting } ?: regular.lastOrNull()
        // Новый диапазон отложенной программы к этой не относится.
        val own = steps.filter { s -> s.closedAt != null || s.rowIds.isEmpty() || s.rowIds.any { it in where.items } }
        val start = Plateau.rangeStart(e, own, last, repsMin, repsMax)
        val ctx = ProgressionContext(
            effort = last?.effort,
            previous = regular.getOrNull(regular.size - 2)?.sets.orEmpty(),
            afterDeload = recent.lastOrNull()?.deload == true,
            lastFasting = last?.fasting == true,
            fastingNow = fasting,
            deload = deload,
            gapDays = recent.lastOrNull()?.let { ((System.currentTimeMillis() - it.startedAt) / Plateau.DAY).toInt() } ?: 0,
            rangeStart = start?.weight,
            rangeBack = start?.back == true,
            noWeight = noWeight,
            carried = past.carried,
            home = setup.home,
            harder = if (setup.home) HomeKit.harder(e.id, exercisesById.first().values.toList(), setup, here)?.name else null,
        )
        return Progression.suggest(
            e, sets, repsMin, repsMax, last?.sets.orEmpty(), reentry,
            start = if (e.trackType == TrackType.WEIGHT_REPS && !noWeight) StartingWeights.estimate(e, profile, repsMin, repsMax) else null,
            ctx = ctx,
        )
    }

    /** «Как прошло» упражнение; null — снять отметку. */
    suspend fun setEffort(sessionId: Long, order: Int, effort: Effort?) = dao.setEffort(sessionId, order, effort?.rpe)

    private fun buildRows(
        sessionId: Long,
        e: Exercise,
        order: Int,
        sets: Int,
        s: Suggestion,
        last: WorkoutSetEntity?,
        deload: Boolean = false,
    ): List<WorkoutSetEntity> =
        (0 until sets).map { i ->
            val target = s.reps.getOrElse(i) { s.reps.lastOrNull() ?: e.repsMin }
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = e.id,
                exerciseOrder = order,
                setIndex = i,
                weight = s.weight ?: 0.0,
                reps = if (e.trackType == TrackType.WEIGHT_REPS || e.trackType == TrackType.BODYWEIGHT_REPS) target else 0,
                durationSec = when (e.trackType) {
                    TrackType.TIME -> target
                    TrackType.CARDIO -> target * 60
                    else -> 0
                },
                // Кардио: скорость, наклон и уровень как в прошлый раз.
                speedKmh = if (e.trackType == TrackType.CARDIO) last?.speedKmh ?: 0.0 else 0.0,
                incline = if (e.trackType == TrackType.CARDIO) last?.incline ?: 0.0 else 0.0,
                level = if (e.trackType == TrackType.CARDIO) last?.level ?: 0.0 else 0.0,
                deload = deload,
            )
        }

    /** Правки подходов идут строго по очереди: иначе быстрый набор «125» мог бы записаться как «12». */
    private val editing = Mutex()

    /**
     * Меняет подход, начиная с того, что сейчас в базе, а не на экране: набранное раньше и отметка не затираются.
     * Поменяли вес — следующие неотмеченные подходы с тем же весом меняются вместе с ним.
     */
    suspend fun editSet(setId: Long, change: (WorkoutSetEntity) -> WorkoutSetEntity) = editing.withLock {
        db.withTransaction {
            val old = dao.getSet(setId) ?: return@withTransaction
            val new = change(old)
            if (new == old) return@withTransaction
            dao.updateSet(new)
            if (new.weight != old.weight && !old.isDone) {
                dao.getSets(old.sessionId)
                    .filter { it.exerciseOrder == old.exerciseOrder && it.setIndex > old.setIndex && !it.isDone && it.weight == old.weight }
                    .forEach { dao.updateSet(it.copy(weight = new.weight)) }
            }
        }
    }

    /** Меняет только отметку: вес или повторы, набранные за миг до неё, не затираются. */
    suspend fun toggleDone(set: WorkoutSetEntity): Boolean {
        val done = !set.isDone
        if (done) pausedSinceMark.value = 0
        dao.setDone(set.id, done, if (done) System.currentTimeMillis() else null)
        if (!done) setClosed(set.sessionId, set.exerciseOrder, false)
        return done
    }

    suspend fun addSet(sessionId: Long, exercise: WorkoutExercise) {
        setClosed(sessionId, exercise.order, false)
        val last = exercise.sets.lastOrNull()
        dao.insertSet(
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exercise.exercise.id,
                exerciseOrder = exercise.order,
                setIndex = (last?.setIndex ?: -1) + 1,
                weight = last?.weight ?: 0.0,
                reps = last?.reps ?: exercise.repsMin,
                durationSec = last?.durationSec ?: 0,
                speedKmh = last?.speedKmh ?: 0.0,
                incline = last?.incline ?: 0.0,
                level = last?.level ?: 0.0,
                deload = last?.deload ?: false,
            ),
        )
    }

    private suspend fun setClosed(sessionId: Long, order: Int, closed: Boolean) {
        val now = dao.getSession(sessionId)?.closedOrders ?: return
        val next = if (closed) now + order else now - order
        if (next != now) dao.setClosedExercises(sessionId, next.sorted().joinToString(","))
    }

    /** «Завершить упражнение»: неотмеченные подходы убираются, упражнение уходит в «Сделано». */
    suspend fun finishExercise(sessionId: Long, order: Int) {
        val sets = dao.getSets(sessionId).filter { it.exerciseOrder == order }
        if (sets.none { it.isDone }) return
        sets.filter { !it.isDone }.forEach { dao.deleteSet(it.id) }
        setClosed(sessionId, order, true)
    }

    suspend fun recordRest(setId: Long, seconds: Int) = dao.setRest(setId, seconds)

    suspend fun pause(sessionId: Long) {
        val s = dao.getSession(sessionId) ?: return
        if (s.pausedAt == null) dao.updateSession(s.copy(pausedAt = System.currentTimeMillis()))
    }

    suspend fun resume(sessionId: Long) {
        val s = dao.getSession(sessionId) ?: return
        val at = s.pausedAt ?: return
        val pause = (System.currentTimeMillis() - at).coerceAtLeast(0)
        pausedSinceMark.value += pause
        dao.updateSession(s.copy(pausedAt = null, pausedMs = s.pausedMs + pause))
    }

    suspend fun setWarmupDone(sessionId: Long, done: Boolean) {
        val s = dao.getSession(sessionId) ?: return
        dao.updateSession(s.copy(warmupDone = done))
    }

    suspend fun setCooldownDone(sessionId: Long, done: Boolean) {
        val s = dao.getSession(sessionId) ?: return
        dao.updateSession(s.copy(cooldownDone = done))
    }

    /** Свои слова о тренировке: их пишут, когда делятся картинкой. */
    suspend fun setNote(sessionId: Long, note: String) = dao.setNote(sessionId, note.trim())

    suspend fun removeSet(setId: Long) = dao.deleteSet(setId)

    suspend fun removeExercise(sessionId: Long, order: Int) {
        dao.getSets(sessionId).filter { it.exerciseOrder == order }.forEach { dao.deleteSet(it.id) }
        // Этот номер может достаться новому упражнению.
        setClosed(sessionId, order, false)
    }

    /**
     * Завершает тренировку: незаполненные подходы удаляются. Если не сделано ни одного
     * подхода, тренировка не сохраняется и возвращается null.
     */
    suspend fun finish(sessionId: Long): Long? = withContext(NonCancellable) { db.withTransaction { complete(sessionId) } }

    private suspend fun complete(sessionId: Long): Long? {
        val session = dao.getSession(sessionId) ?: return null
        // Уже завершена (второе нажатие): время конца и следующий день программы не сдвигаем.
        if (session.finishedAt != null) return sessionId
        dao.deleteUndoneSets(sessionId)
        val sets = dao.getSets(sessionId)
        if (sets.isEmpty()) {
            plateauDao.releaseSession(sessionId)
            dao.deleteSession(sessionId)
            return null
        }
        val now = System.currentTimeMillis()
        val paused = session.pausedMs + (session.pausedAt?.let { (now - it).coerceAtLeast(0) } ?: 0L)
        val (end, pause) = WorkoutEnd.of(session.startedAt, sets.mapNotNull { it.completedAt }.maxOrNull(), paused, now)
        dao.updateSession(session.copy(finishedAt = end, pausedAt = null, pausedMs = pause))
        session.programDayId?.let { programs.markDayDone(it) }
        // Разгрузка сделана. Если до упражнения не дошли, она остаётся на следующий раз.
        plateauDao.closeForSession(sessionId, now)
        plateauDao.releaseSession(sessionId)
        return sessionId
    }

    suspend fun discard(sessionId: Long) {
        // Назначенная разгрузка остаётся на следующую тренировку.
        plateauDao.releaseSession(sessionId)
        dao.deleteSession(sessionId)
    }

    /**
     * Убирает тренировку из истории вместе с подходами. Если она была последней по программе, её день снова следующий:
     * человек его как бы ещё не делал.
     */
    suspend fun delete(sessionId: Long) = withContext(NonCancellable) {
        db.withTransaction {
            val gone = dao.getSession(sessionId) ?: return@withTransaction
            plateauDao.reopenDeload(sessionId, gone.startedAt)
            discard(sessionId)
            val day = gone.programDayId ?: return@withTransaction
            val last = gone.programId?.let { dao.lastFinished(it) }
            val wasLast = last == null || (last.startedAt < gone.startedAt && last.programDayId != day)
            if (gone.finishedAt != null && wasLast) programs.unmarkDayDone(day)
        }
    }

    suspend fun result(sessionId: Long): WorkoutResult? {
        val session = dao.getSession(sessionId) ?: return null
        val sets = dao.getSets(sessionId).filter { it.isDone }
        val ids = sets.map { it.exerciseId }.distinct()
        val byId = exerciseDao.getByIds(ids).associate { it.id to it.toModel() }
        val groups = sets.groupBy { it.exerciseOrder }.toSortedMap().values.mapNotNull { list ->
            val e = byId[list.first().exerciseId] ?: return@mapNotNull null
            val best = list.maxOf { it.weight }
            val before = dao.bestWeightBefore(e.id, session.startedAt)
            val record = e.trackType == TrackType.WEIGHT_REPS && before != null && before > 0 && best > before
            ExerciseResult(e, list, record)
        }
        val dayId = session.programDayId
        val before = if (dayId == null || sets.any { it.deload }) null else dao.previousSame(dayId, session.title, session.fasting, session.startedAt)
        return WorkoutResult(
            session, groups, before?.takeIf { comparable(it.id, dayId, ids) }?.volume?.takeIf { it > 0 },
            home = session.home,
        )
    }

    /** «Верх А» есть и дома, и в зале. Дни с одним названием сравниваем, только если в них хотя бы половина упражнений общая. */
    private suspend fun comparable(before: Long, dayId: Long?, ids: List<String>): Boolean =
        dao.getSession(before)?.programDayId == dayId || dao.getSets(before).filter { it.isDone }.map { it.exerciseId }.toSet().let { was -> ids.count { it in was } * 2 >= ids.size }
}
