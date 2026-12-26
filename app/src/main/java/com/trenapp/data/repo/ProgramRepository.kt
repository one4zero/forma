package com.trenapp.data.repo

import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.ProgramDao
import com.trenapp.data.db.ProgramDayEntity
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.ProgramExerciseEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ExerciseRepository.Companion.toModel
import com.trenapp.domain.PlannedItem
import com.trenapp.domain.ConditioningLimits
import com.trenapp.domain.ProgramGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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
) {
    val minutes: Int
        get() = ProgramGenerator.estimateMinutes(
            exercises.map { PlannedItem(it.exercise.id, it.item.sets, it.item.repsMin, it.item.repsMax, it.item.restSec) },
            exercises.filter { it.exercise.trackType == TrackType.CARDIO }.map { it.exercise.id }.toSet(),
            exercises.filter { it.exercise.trackType == TrackType.TIME }.map { it.exercise.id }.toSet(),
        )
}

data class ActiveProgram(val program: ProgramEntity, val days: List<ProgramDayView>) {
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
                        )
                    },
                )
            }
        }
    }

    fun day(dayId: Long): Flow<ProgramDayView?> =
        combine(dao.observeDay(dayId), dao.observeDayExercises(dayId), exercisesById) { day, items, byId ->
            day?.let { d -> ProgramDayView(d, items.mapNotNull { pe -> byId[pe.exerciseId]?.let { PlannedExercise(pe, it) } }) }
        }

    /** Собирает новую программу под профиль и делает её активной. Старая удаляется, история тренировок остаётся. */
    suspend fun generate(profile: UserProfile, daysPerWeek: Int = profile.daysPerWeek): Long {
        val available = exerciseDao.getAll().map { it.toModel() }
        val generated = ProgramGenerator.generate(
            profile.goal,
            profile.experience,
            daysPerWeek,
            available,
            ConditioningLimits.of(profile),
        )
        val now = System.currentTimeMillis()
        // Облегчённый режим после перерыва не должен начинаться заново при каждой пересборке:
        // если он ещё идёт, новая программа его продолжает. Прошедший перерыв снимает [finishReentry],
        // поэтому отметка в профиле здесь всегда новая.
        val previous = dao.getActive()
        val reentryWeeks = profile.trainingBreak.reentryWeeks
        val startedAt = previous?.startedAt?.takeIf { reentryWeeks > 0 && reentryDaysLeft(previous, now) > 0 } ?: now
        // Выбрали другое число тренировок в неделю: это и есть новые данные профиля.
        if (daysPerWeek != profile.daysPerWeek) store.update { it.copy(daysPerWeek = daysPerWeek) }
        val program = ProgramEntity(
            name = generated.name,
            description = generated.description,
            goal = profile.goal.name,
            level = profile.experience.name,
            daysPerWeek = daysPerWeek,
            reentryWeeks = reentryWeeks,
            createdAt = now,
            startedAt = startedAt,
        )
        val days = generated.days.mapIndexed { i, d ->
            ProgramDayEntity(programId = 0, dayIndex = i, name = d.name, focus = d.focus) to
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
        dao.deleteInactive()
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
        val plan = ProgramGenerator.plan(e, profile.goal, profile.experience)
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
        val plan = ProgramGenerator.plan(e, profile.goal, profile.experience)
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
        if (clean.isNotEmpty()) dao.updateDay(d.copy(name = clean.take(40)))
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
        val program = dao.getActive() ?: return
        if (program.id != day.programId) return
        val count = dao.getDays(program.id).size.coerceAtLeast(1)
        dao.updateProgram(program.copy(nextDayIndex = (day.dayIndex + 1) % count))
    }

    /** Обратное [markDayDone]. Если следующий день уже выбрали другой, его не трогаем. */
    suspend fun unmarkDayDone(dayId: Long) {
        val day = dao.getDay(dayId) ?: return
        val program = dao.getActive() ?: return
        val count = dao.getDays(program.id).size.coerceAtLeast(1)
        if (program.id != day.programId || program.nextDayIndex != (day.dayIndex + 1) % count) return
        dao.updateProgram(program.copy(nextDayIndex = day.dayIndex))
    }

    suspend fun setNextDay(dayIndex: Int) {
        val program = dao.getActive() ?: return
        dao.updateProgram(program.copy(nextDayIndex = dayIndex))
    }
}
