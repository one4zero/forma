package com.trenapp.data.repo

import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.ProgramDao
import com.trenapp.data.db.ProgramDayEntity
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.ProgramExerciseEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ExerciseRepository.Companion.toModel
import com.trenapp.domain.PlannedItem
import com.trenapp.domain.ConditioningLimits
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.ProgramGenerator
import com.trenapp.domain.Reach
import com.trenapp.domain.Setup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

data class PlannedExercise(val item: ProgramExerciseEntity, val exercise: Exercise)

data class ProgramDayView(
    val day: ProgramDayEntity,
    val exercises: List<PlannedExercise>,
    /** Домашняя: разминка короче. */
    val home: Boolean = false,
) {
    val minutes: Int
        get() = ProgramGenerator.estimateMinutes(
            exercises.map { PlannedItem(it.exercise.id, it.item.sets, it.item.repsMin, it.item.repsMax, it.item.restSec) },
            exercises.filter { it.exercise.trackType == TrackType.CARDIO }.map { it.exercise.id }.toSet(),
            exercises.filter { it.exercise.trackType == TrackType.TIME }.map { it.exercise.id }.toSet(),
            home,
        )
}

data class ActiveProgram(val program: ProgramEntity, val days: List<ProgramDayView>) {
    val exerciseIds: Set<String> get() = days.flatMap { d -> d.exercises.map { it.exercise.id } }.toSet()

    val nextDay: ProgramDayView?
        get() = if (days.isEmpty()) null else days[program.nextDayIndex.mod(days.size)]

    /** Сколько дней ещё идёт облегчённый режим после перерыва; 0 — режим закончился. */
    val reentryDaysLeft: Int
        get() = reentryDaysLeft(program)
}

fun reentryDaysLeft(program: ProgramEntity, now: Long = System.currentTimeMillis()): Int {
    val start = program.startedAt ?: return 0
    if (program.reentryWeeks <= 0) return 0
    val end = start + TimeUnit.DAYS.toMillis(program.reentryWeeks * 7L)
    if (now >= end) return 0
    return ((end - now) / TimeUnit.DAYS.toMillis(1)).toInt() + 1
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProgramRepository(
    private val dao: ProgramDao,
    private val exerciseDao: ExerciseDao,
    private val store: ProfileStore,
    private val plateauDao: com.trenapp.data.db.PlateauDao,
    /** Дождаться встроенных упражнений: сразу после обновления новых в базе ещё нет, и дни вышли бы пустыми. */
    private val exercisesReady: suspend () -> Unit,
) {
    private val exercisesById: Flow<Map<String, Exercise>> =
        exerciseDao.observeAllIncludingArchived().map { list -> list.associate { it.id to it.toModel() } }.flowOn(Dispatchers.Default)

    val active: Flow<ActiveProgram?> = dao.observeActive().flatMapLatest { program ->
        if (program == null) {
            flowOf(null)
        } else {
            combine(dao.observeDays(program.id), dao.observeProgramExercises(program.id), exercisesById) { days, items, byId ->
                ActiveProgram(
                    program,
                    days.map { d ->
                        ProgramDayView(
                            d,
                            items.filter { it.dayId == d.id }.mapNotNull { pe -> byId[pe.exerciseId]?.let { PlannedExercise(pe, it) } },
                            home = ProgramFit.placeOf(program) == TrainPlace.HOME,
                        )
                    },
                )
            }
        }
    }

    /** Чем пользоваться при подборе замен, см. [ProgramFit.setupOf]. */
    val conditions: Flow<Setup> = combine(active, store.profile) { a, p ->
        a?.let { ProgramFit.setupOf(it.program, p, it.exerciseIds) } ?: Setup.of(p)
    }.distinctUntilChanged()

    fun day(dayId: Long): Flow<ProgramDayView?> =
        combine(dao.observeDay(dayId), dao.observeDayExercises(dayId), exercisesById, dao.observeActive()) { day, items, byId, active ->
            day?.let { d ->
                ProgramDayView(
                    d, items.mapNotNull { pe -> byId[pe.exerciseId]?.let { PlannedExercise(pe, it) } },
                    home = active != null && active.id == d.programId && ProgramFit.placeOf(active) == TrainPlace.HOME,
                )
            }
        }

    /** Отложенная программа для другого места, с правками человека. */
    val saved: Flow<ProgramEntity?> = combine(dao.observeActive(), dao.observeInactive()) { active, others ->
        active?.let { a -> others.firstOrNull { ProgramFit.placeOf(it) != ProgramFit.placeOf(a) } }
    }

    /**
     * Возвращает [saved]: действующая ложится на её место.
     * @param gear что отметили рядом с кнопкой; null — ничего не меняли
     */
    suspend fun bringBack(saved: ProgramEntity, gear: Set<HomeGear>? = null) {
        val now = System.currentTimeMillis()
        // Отметка о перерыве живёт в профиле, пока он не закончился: облегчённый режим переходит вместе с человеком.
        val weeks = store.profile.first().trainingBreak.reentryWeeks
        if (!dao.bringBack(saved.id, now, weeks, reentryStart(dao.getActive(), weeks, now).takeIf { weeks > 0 })) return
        // Профиль встаёт под неё, иначе карточка сразу предложила бы её пересобрать. Кроме снаряжения: что есть дома,
        // человек знает лучше программы, собранной раньше.
        store.update { it.copy(place = ProgramFit.placeOf(saved), gear = gear ?: it.gear, accent = ProgramFit.accentOf(saved), daysPerWeek = saved.daysPerWeek) }
    }

    /** Если облегчённый режим уже идёт, он продолжается, а не начинается заново. */
    private fun reentryStart(previous: ProgramEntity?, weeks: Int, now: Long): Long =
        previous?.startedAt?.takeIf { weeks > 0 && reentryDaysLeft(previous, now) > 0 } ?: now

    /**
     * Домашнюю программу правил телефон со старой версией, и место из неё пропало: ставим его обратно, иначе она сошла бы
     * за программу для зала и заняла место настоящей.
     */
    suspend fun restorePlace() {
        val program = dao.getActive() ?: return
        val profile = store.profile.first()
        if (!ProgramFit.placeLost(program, profile, exerciseIds(program))) return
        dao.restorePlace(
            program.copy(place = TrainPlace.HOME.name, gear = ProgramFit.gearKey(profile.gear), accent = profile.accent.name),
            dumbbells = HomeGear.DUMBBELLS in profile.gear,
        )
    }

    private suspend fun exerciseIds(program: ProgramEntity) = dao.getProgramExercises(program.id).map { it.exerciseId }

    /** Условия, под которые подбирать упражнения и веса: у действующей программы свои, без неё — из профиля. */
    suspend fun setup(profile: UserProfile): Setup =
        dao.getActive()?.let { ProgramFit.setupOf(it, profile, exerciseIds(it)) } ?: Setup.of(profile)

    /**
     * Собирает новую программу под профиль и делает её активной. Старая для этого же места удаляется, для другого
     * откладывается: неделя дома не должна стоить человеку его программы для зала. История тренировок остаётся.
     *
     * @param profile каким он станет: место, снаряжение, акцент и число дней выбирают прямо при сборке
     */
    suspend fun generate(profile: UserProfile): Long {
        exercisesReady()
        // Программу без отметки о месте, собранную из одних домашних упражнений, при первом переезде домой считаем залом:
        // человеку обещано, что она не пропадёт. Отложенная для зала уже есть — тогда это потерявшая место домашняя.
        if (profile.place == TrainPlace.GYM || dao.getInactive().isNotEmpty()) restorePlace()
        val available = exerciseDao.getAll().map { it.toModel() }
        val setup = Setup.of(profile)
        val pullUps = dao.bestReps("pull_up")
        val lifted = dao.lifted().toSet()
        val daysPerWeek = profile.daysPerWeek
        val generated = ProgramGenerator.generate(
            profile.goal,
            profile.experience,
            daysPerWeek,
            available,
            ConditioningLimits.of(profile),
            setup,
        ) { Reach.tooMuch(it, profile, pullUps, lifted) }
        val now = System.currentTimeMillis()
        // Облегчённый режим после перерыва не должен начинаться заново при каждой пересборке:
        // если он ещё идёт, новая программа его продолжает. Прошедший перерыв снимает [finishReentry],
        // поэтому отметка в профиле здесь всегда новая.
        val previous = dao.getActive()
        val reentryWeeks = profile.trainingBreak.reentryWeeks
        val startedAt = reentryStart(previous, reentryWeeks, now)
        // Что выбрали при сборке, это и есть новые данные профиля.
        store.update { it.copy(daysPerWeek = daysPerWeek, place = profile.place, gear = profile.gear, accent = profile.accent) }
        val program = ProgramEntity(
            ruName = generated.name,
            ruDescription = generated.description,
            goal = profile.goal.name,
            level = profile.experience.name,
            daysPerWeek = daysPerWeek,
            reentryWeeks = reentryWeeks,
            createdAt = now,
            startedAt = startedAt,
            place = setup.place.name,
            gear = ProgramFit.gearKey(setup.gear),
            accent = setup.accent.name,
        )
        val days = generated.days.mapIndexed { i, d ->
            ProgramDayEntity(programId = 0, dayIndex = i, ruName = d.name, ruFocus = d.focus) to
                d.items.mapIndexed { order, it ->
                    ProgramExerciseEntity(
                        dayId = 0,
                        exerciseId = it.exerciseId,
                        orderIndex = order,
                        sets = it.sets,
                        repsMin = it.repsMin,
                        repsMax = it.repsMax,
                        restSec = it.restSec,
                    )
                }
        }
        val id = dao.replaceActive(program, days)
        // Откладываем ту, по которой занимались до этой минуты. Другая могла остаться от входа в аккаунт на новом телефоне.
        val others = dao.getInactive().filter { ProgramFit.placeOf(it) != setup.place }
        // Домашняя, вернувшаяся со старого телефона без места, настоящую программу для зала не вытесняет.
        val keep = previous?.takeIf { ProgramFit.placeOf(it) != setup.place }
            ?: others.firstOrNull { !ProgramFit.placeLost(it, profile, exerciseIds(it)) } ?: others.firstOrNull()
        dao.deleteInactive(keep = keep?.id ?: 0)
        plateauDao.closeBlocks(now)
        return id
    }

    /**
     * Облегчённый режим закончился: отметка о перерыве своё отработала. Снимаем её сразу, чтобы она не занижала
     * стартовые веса дальше и чтобы следующий перерыв, отмеченный в профиле, снова включил режим.
     */
    suspend fun finishReentry() {
        val program = dao.getActive() ?: return
        if (program.reentryWeeks <= 0 || reentryDaysLeft(program) > 0) return
        val profile = store.profile.first()
        // Сначала профиль: если прервёт на середине, в следующий раз доделаем.
        if (profile.trainingBreak != TrainingBreak.NONE) store.update { it.copy(trainingBreak = TrainingBreak.NONE) }
        dao.updateProgram(program.copy(reentryWeeks = 0))
    }

    /** @return false — этого места в программе уже нет: её успели сменить, здесь или на другом телефоне */
    suspend fun replaceExercise(programExerciseId: Long, newExerciseId: String, profile: UserProfile): Boolean {
        val pe = dao.getProgramExercise(programExerciseId) ?: return false
        val e = exerciseDao.get(newExerciseId)?.toModel() ?: return false
        val old = exerciseDao.get(pe.exerciseId)?.toModel()
        val plan = ProgramGenerator.plan(e, profile, setup(profile))
        dao.updateProgramExercise(
            pe.copy(
                exerciseId = e.id,
                repsMin = plan.repsMin,
                repsMax = plan.repsMax,
                restSec = plan.restSec,
                // Кардио — один подход. Число подходов, выбранное вручную, сохраняем,
                // но если меняем кардио или интервалы на силовое (и наоборот), берём число из плана.
                sets = when {
                    e.trackType == TrackType.CARDIO -> 1
                    e.isInterval || old?.isInterval == true || old?.trackType == TrackType.CARDIO -> plan.sets
                    else -> pe.sets
                },
            ),
        )
        return true
    }

    /** @return false — дня уже нет: программу успели сменить, здесь или на другом телефоне */
    suspend fun addExercise(dayId: Long, exerciseId: String, profile: UserProfile): Boolean {
        val e = exerciseDao.get(exerciseId)?.toModel() ?: return false
        val plan = ProgramGenerator.plan(e, profile, setup(profile))
        return dao.addToDay(
            ProgramExerciseEntity(
                dayId = dayId,
                exerciseId = e.id,
                orderIndex = 0,
                sets = plan.sets,
                repsMin = plan.repsMin,
                repsMax = plan.repsMax,
                restSec = plan.restSec,
            ),
        )
    }

    suspend fun removeExercise(programExerciseId: Long) {
        dao.deleteProgramExerciseById(programExerciseId)
    }

    suspend fun setSets(programExerciseId: Long, sets: Int) {
        dao.getProgramExercise(programExerciseId)?.let { dao.updateProgramExercise(it.copy(sets = sets.coerceIn(1, 8))) }
    }

    /** Диапазон повторов (для кардио — минуты, для планки — секунды). Нижняя граница не выше верхней. */
    suspend fun setReps(programExerciseId: Long, min: Int, max: Int) {
        val pe = dao.getProgramExercise(programExerciseId) ?: return
        val lo = min.coerceIn(1, 300)
        val hi = max.coerceIn(lo, 300)
        dao.updateProgramExercise(pe.copy(repsMin = lo, repsMax = hi))
    }

    suspend fun setRest(programExerciseId: Long, sec: Int) {
        dao.getProgramExercise(programExerciseId)?.let { dao.updateProgramExercise(it.copy(restSec = sec.coerceIn(0, 600))) }
    }

    suspend fun renameDay(dayId: Long, name: String) {
        val d = dao.getDay(dayId) ?: return
        val clean = name.trim()
        // Название не меняли: пусть остаётся русским в базе и переводится, а не застывает на языке экрана.
        if (clean.isNotEmpty() && clean != d.name) dao.updateDay(d.copy(ruName = clean.take(40)))
    }

    suspend fun move(programExerciseId: Long, up: Boolean) {
        val pe = dao.getProgramExercise(programExerciseId) ?: return
        val list = dao.getDayExercises(pe.dayId)
        val i = list.indexOfFirst { it.id == pe.id }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in list.indices) return
        val other = list[j]
        dao.updateProgramExercise(pe.copy(orderIndex = other.orderIndex))
        dao.updateProgramExercise(other.copy(orderIndex = pe.orderIndex))
    }

    /** После тренировки следующим становится день после выполненного. */
    suspend fun markDayDone(dayId: Long) {
        val day = dao.getDay(dayId) ?: return
        val program = programOf(day) ?: return
        val count = dao.getDays(program.id).size.coerceAtLeast(1)
        dao.updateProgram(program.copy(nextDayIndex = (day.dayIndex + 1) % count))
    }

    /** Программу могли отложить посреди тренировки: её день всё равно сделан, и вернётся она уже со следующего. */
    private suspend fun programOf(day: ProgramDayEntity): ProgramEntity? =
        (listOfNotNull(dao.getActive()) + dao.getInactive()).firstOrNull { it.id == day.programId }

    /**
     * Обратное [markDayDone]. Если следующий день уже выбрали другой, его не трогаем. Отложенную программу тоже: на
     * другом телефоне её могли тем временем вернуть, и эта правка, более поздняя, отменила бы возврат.
     */
    suspend fun unmarkDayDone(dayId: Long) {
        val day = dao.getDay(dayId) ?: return
        val program = dao.getActive()?.takeIf { it.id == day.programId } ?: return
        val count = dao.getDays(program.id).size.coerceAtLeast(1)
        if (program.nextDayIndex != (day.dayIndex + 1) % count) return
        dao.updateProgram(program.copy(nextDayIndex = day.dayIndex))
    }

    suspend fun setNextDay(dayIndex: Int) {
        val program = dao.getActive() ?: return
        dao.updateProgram(program.copy(nextDayIndex = dayIndex))
    }
}
