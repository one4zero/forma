package com.trenapp.data.db

import com.trenapp.i18n.tr
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ProgramEntity?>

    @Query("SELECT * FROM programs WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ProgramEntity?

    @Query("SELECT * FROM program_days WHERE programId = :programId ORDER BY dayIndex")
    fun observeDays(programId: Long): Flow<List<ProgramDayEntity>>

    @Query("SELECT * FROM program_days WHERE programId = :programId ORDER BY dayIndex")
    suspend fun getDays(programId: Long): List<ProgramDayEntity>

    @Query("SELECT * FROM program_days WHERE id = :dayId")
    fun observeDay(dayId: Long): Flow<ProgramDayEntity?>

    @Query("SELECT * FROM program_days WHERE id = :dayId")
    suspend fun getDay(dayId: Long): ProgramDayEntity?

    @Query(
        "SELECT pe.* FROM program_exercises pe JOIN program_days d ON d.id = pe.dayId " +
            "WHERE d.programId = :programId ORDER BY d.dayIndex, pe.orderIndex",
    )
    fun observeProgramExercises(programId: Long): Flow<List<ProgramExerciseEntity>>

    @Query(
        "SELECT pe.* FROM program_exercises pe JOIN program_days d ON d.id = pe.dayId " +
            "WHERE d.programId = :programId ORDER BY d.dayIndex, pe.orderIndex",
    )
    suspend fun getProgramExercises(programId: Long): List<ProgramExerciseEntity>

    @Query("SELECT * FROM program_exercises WHERE dayId = :dayId ORDER BY orderIndex")
    fun observeDayExercises(dayId: Long): Flow<List<ProgramExerciseEntity>>

    @Query("SELECT * FROM program_exercises WHERE dayId = :dayId ORDER BY orderIndex")
    suspend fun getDayExercises(dayId: Long): List<ProgramExerciseEntity>

    @Query("SELECT * FROM program_exercises WHERE id = :id")
    suspend fun getProgramExercise(id: Long): ProgramExerciseEntity?

    @Insert
    suspend fun insertProgram(p: ProgramEntity): Long

    @Insert
    suspend fun insertDay(d: ProgramDayEntity): Long

    @Insert
    suspend fun insertProgramExercise(e: ProgramExerciseEntity): Long

    @Update
    suspend fun updateProgram(p: ProgramEntity)

    @Update
    suspend fun updateProgramExercise(e: ProgramExerciseEntity)

    @Update
    suspend fun updateDay(d: ProgramDayEntity)

    @Query("DELETE FROM program_exercises WHERE id = :id")
    suspend fun deleteProgramExerciseById(id: Long)

    @Query("UPDATE programs SET isActive = 0 WHERE isActive = 1")
    suspend fun deactivateAll()

    /** Сначала те, по которым занимались: программа сразу после анкеты на новом телефоне новее настоящей, но ничего не стоит. */
    @Query(
        "SELECT * FROM programs p WHERE isActive = 0 ORDER BY " +
            "EXISTS (SELECT 1 FROM workout_sessions s WHERE s.programId = p.id AND s.finishedAt IS NOT NULL) DESC, createdAt DESC",
    )
    fun observeInactive(): Flow<List<ProgramEntity>>

    @Query(
        "SELECT * FROM programs p WHERE isActive = 0 ORDER BY " +
            "EXISTS (SELECT 1 FROM workout_sessions s WHERE s.programId = p.id AND s.finishedAt IS NOT NULL) DESC, createdAt DESC",
    )
    suspend fun getInactive(): List<ProgramEntity>

    /** @param keep какую оставить; 0 — никакую */
    @Query("DELETE FROM programs WHERE isActive = 0 AND id != :keep")
    suspend fun deleteInactive(keep: Long)

    /**
     * Возвращает отложенную программу. Время сборки становится нынешним: при обмене между телефонами остаётся та, что
     * позже, и возвращённая проигрывала бы только что отложенной.
     *
     * @param reentryWeeks облегчённый режим после перерыва, если он идёт или только что отмечен
     * @return false — программы уже нет
     */
    @Transaction
    suspend fun bringBack(id: Long, now: Long, reentryWeeks: Int, startedAt: Long?): Boolean {
        val saved = getInactive().firstOrNull { it.id == id } ?: return false
        deactivateAll()
        updateProgram(saved.copy(isActive = true, createdAt = now, reentryWeeks = reentryWeeks, startedAt = startedAt ?: saved.startedAt))
        return true
    }

    /** Место потерялось из-за старой версии на другом телефоне: ставим его и программе, и тренировкам по ней. */
    @Transaction
    suspend fun restorePlace(program: ProgramEntity, dumbbells: Boolean) {
        updateProgram(program)
        markHome(program.id, dumbbells)
    }

    @Query("UPDATE workout_sessions SET home = 1, dumbbells = :dumbbells WHERE programId = :programId AND home = 0")
    suspend fun markHome(programId: Long, dumbbells: Boolean)

    /** Лучший записанный подход, повторов; null — упражнение не делали. */
    @Query("SELECT MAX(reps) FROM workout_sets WHERE exerciseId = :exerciseId AND isDone = 1")
    suspend fun bestReps(exerciseId: String): Int?

    /** Что уже поднимали с весом хотя бы на пять повторов. */
    @Query("SELECT DISTINCT exerciseId FROM workout_sets WHERE isDone = 1 AND weight > 0 AND reps >= 5")
    suspend fun lifted(): List<String>

    /** Ставит упражнение последним в день. @return false — такого дня уже нет */
    @Transaction
    suspend fun addToDay(e: ProgramExerciseEntity): Boolean {
        if (getDay(e.dayId) == null) return false
        insertProgramExercise(e.copy(orderIndex = (getDayExercises(e.dayId).maxOfOrNull { it.orderIndex } ?: -1) + 1))
        return true
    }

    @Transaction
    suspend fun replaceActive(
        program: ProgramEntity,
        days: List<Pair<ProgramDayEntity, List<ProgramExerciseEntity>>>,
    ): Long {
        deactivateAll()
        val programId = insertProgram(program.copy(isActive = true))
        days.forEach { (day, items) ->
            val dayId = insertDay(day.copy(programId = programId))
            items.forEach { insertProgramExercise(it.copy(dayId = dayId)) }
        }
        return programId
    }
}

/** Сводка по завершённой тренировке для истории. */
data class SessionSummary(
    val id: Long,
    @ColumnInfo(name = "title") val ruTitle: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val sets: Int,
    val volume: Double,
    val pausedMs: Long = 0,
) {
    val title: String get() = tr(ruTitle)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeUnfinished(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getUnfinished(): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getSession(id: Long): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseOrder, setIndex")
    fun observeSets(sessionId: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseOrder, setIndex")
    suspend fun getSets(sessionId: Long): List<WorkoutSetEntity>

    /** Подходы этого упражнения из последней завершённой тренировки (кроме указанной). */
    @Query(
        "SELECT * FROM workout_sets WHERE exerciseId = :exerciseId AND isDone = 1 AND isWarmup = 0 AND sessionId = (" +
            "SELECT s.id FROM workout_sessions s JOIN workout_sets ws ON ws.sessionId = s.id " +
            "WHERE ws.exerciseId = :exerciseId AND ws.isDone = 1 AND s.finishedAt IS NOT NULL AND s.id != :excludeSession " +
            "ORDER BY s.startedAt DESC LIMIT 1) ORDER BY setIndex",
    )
    suspend fun lastSetsFor(exerciseId: String, excludeSession: Long): List<WorkoutSetEntity>

    /** Лучший вес в этом упражнении до указанной тренировки. */
    @Query(
        "SELECT MAX(ws.weight) FROM workout_sets ws JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.exerciseId = :exerciseId AND ws.isDone = 1 AND ws.isWarmup = 0 " +
            "AND s.finishedAt IS NOT NULL AND s.startedAt < :before",
    )
    suspend fun bestWeightBefore(exerciseId: String, before: Long): Double?

    @Query(
        "SELECT s.id, s.title, s.startedAt, s.finishedAt, s.pausedMs, " +
            "COUNT(ws.id) AS sets, COALESCE(SUM(ws.weight * ws.reps), 0) AS volume " +
            "FROM workout_sessions s LEFT JOIN workout_sets ws ON ws.sessionId = s.id AND ws.isDone = 1 " +
            "WHERE s.finishedAt IS NOT NULL GROUP BY s.id ORDER BY s.startedAt DESC",
    )
    fun observeHistory(): Flow<List<SessionSummary>>

    /** Завершённые тренировки с [from] и до [to]. */
    @Query(
        "SELECT s.id, s.title, s.startedAt, s.finishedAt, s.pausedMs, " +
            "COUNT(ws.id) AS sets, COALESCE(SUM(ws.weight * ws.reps), 0) AS volume " +
            "FROM workout_sessions s LEFT JOIN workout_sets ws ON ws.sessionId = s.id AND ws.isDone = 1 " +
            "WHERE s.finishedAt IS NOT NULL AND s.startedAt >= :from AND s.startedAt < :to GROUP BY s.id ORDER BY s.startedAt DESC",
    )
    suspend fun historyBetween(from: Long, to: Long): List<SessionSummary>

    /** Последние [limit] завершённых тренировок: история показывается порциями. */
    @Query(
        "SELECT s.id, s.title, s.startedAt, s.finishedAt, s.pausedMs, " +
            "COUNT(ws.id) AS sets, COALESCE(SUM(ws.weight * ws.reps), 0) AS volume " +
            // Сначала отбираем тренировки, потом считаем подходы: иначе ради одной строки читалась бы вся история.
            "FROM (SELECT * FROM workout_sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC LIMIT :limit) s " +
            "LEFT JOIN workout_sets ws ON ws.sessionId = s.id AND ws.isDone = 1 " +
            "GROUP BY s.id ORDER BY s.startedAt DESC",
    )
    fun observeHistory(limit: Int): Flow<List<SessionSummary>>

    /**
     * Прошлая такая же тренировка: тот же день программы (или с тем же названием) и тоже в пост или не в пост.
     * Лёгкие недели пропускаются: с ними объём сравнивать нечестно.
     */
    @Query(
        "SELECT s.id, s.title, s.startedAt, s.finishedAt, s.pausedMs, " +
            "COUNT(ws.id) AS sets, COALESCE(SUM(ws.weight * ws.reps), 0) AS volume " +
            "FROM workout_sessions s JOIN workout_sets ws ON ws.sessionId = s.id AND ws.isDone = 1 " +
            "WHERE s.finishedAt IS NOT NULL AND s.startedAt < :before AND s.programDayId IS NOT NULL " +
            "AND (s.programDayId = :dayId OR s.title = :title) AND s.fasting = :fasting " +
            "GROUP BY s.id HAVING MAX(ws.deload) = 0 ORDER BY (s.programDayId = :dayId) DESC, s.startedAt DESC LIMIT 1",
    )
    suspend fun previousSame(dayId: Long, title: String, fasting: Boolean, before: Long): SessionSummary?

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE finishedAt IS NOT NULL")
    fun observeFinishedCount(): Flow<Int>

    @Query("SELECT startedAt FROM workout_sessions WHERE finishedAt IS NOT NULL AND startedAt >= :from")
    fun observeFinishedStartsSince(from: Long): Flow<List<Long>>

    /** Все тренировки, начатые в период, включая идущую: чтобы связать с ними приём добавок. */
    @Query("SELECT id, title, startedAt, finishedAt, pausedMs FROM workout_sessions WHERE startedAt >= :from AND startedAt < :to ORDER BY startedAt")
    fun observeSessionsBetween(from: Long, to: Long): Flow<List<SessionStamp>>

    /** Завершённые тренировки за период: для календаря посещаемости. */
    @Query(
        "SELECT id, title, startedAt, finishedAt, pausedMs FROM workout_sessions " +
            "WHERE finishedAt IS NOT NULL AND startedAt >= :from AND startedAt < :to ORDER BY startedAt",
    )
    fun observeFinishedBetween(from: Long, to: Long): Flow<List<SessionStamp>>

    @Query("SELECT * FROM workout_sets WHERE id = :id")
    suspend fun getSet(id: Long): WorkoutSetEntity?

    @Insert
    suspend fun insertSession(s: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(s: WorkoutSessionEntity)

    @Query("UPDATE workout_sessions SET closedExercises = :orders WHERE id = :id")
    suspend fun setClosedExercises(id: Long, orders: String)

    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NOT NULL AND programId = :programId ORDER BY startedAt DESC LIMIT 1")
    suspend fun lastFinished(programId: Long): WorkoutSessionEntity?

    @Query("UPDATE workout_sessions SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    /** Освобождает место перед упражнением [order]: всё, что стоит раньше, поднимается на строку. */
    @Query("UPDATE workout_sets SET exerciseOrder = exerciseOrder - 1 WHERE sessionId = :sessionId AND exerciseOrder < :order")
    suspend fun shiftOrdersBefore(sessionId: Long, order: Int)

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Insert
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Insert
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("UPDATE workout_sets SET isDone = :done, completedAt = :at WHERE id = :setId")
    suspend fun setDone(setId: Long, done: Boolean, at: Long?)

    @Query("DELETE FROM workout_sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM workout_sets WHERE sessionId = :sessionId AND isDone = 0")
    suspend fun deleteUndoneSets(sessionId: Long)

    @Query("UPDATE workout_sets SET restSec = :seconds WHERE id = :setId")
    suspend fun setRest(setId: Long, seconds: Int)

    @Query("UPDATE workout_sets SET hrAvg = :avg, hrMax = :max WHERE id = :setId")
    suspend fun setHeartRate(setId: Long, avg: Int, max: Int)

    /** Сделанное кардио с [since] без записанного пульса. */
    @Query(
        "SELECT ws.* FROM workout_sets ws JOIN exercises e ON e.id = ws.exerciseId " +
            "WHERE e.trackType = 'CARDIO' AND ws.isDone = 1 AND ws.hrAvg IS NULL AND ws.completedAt >= :since",
    )
    suspend fun cardioWithoutPulse(since: Long): List<WorkoutSetEntity>

    /** Все отмеченные подходы завершённых тренировок: для выгрузки в таблицу. */
    @Query(
        "SELECT s.id AS sessionId, s.title, s.startedAt, s.finishedAt, s.pausedMs, ws.exerciseId, e.name AS exerciseName, " +
            "ws.exerciseOrder, ws.setIndex, ws.weight, ws.reps, ws.durationSec, ws.distanceM, ws.speedKmh, ws.incline, " +
            "ws.level, ws.restSec, ws.completedAt, ws.hrAvg, ws.hrMax, e.equipment, ws.rpe, ws.deload, s.fasting FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId LEFT JOIN exercises e ON e.id = ws.exerciseId " +
            "WHERE ws.isDone = 1 AND s.finishedAt IS NOT NULL ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    suspend fun exportRows(): List<ExportRow>

    /**
     * Рабочие подходы упражнения из последних [limit] завершённых тренировок (кроме [excludeSession]),
     * от старых к новым: для прогрессии и поиска застоя.
     */
    @Query(
        "SELECT ws.*, s.startedAt AS startedAt, s.fasting AS sessionFasting, s.home AS home, s.dumbbells AS dumbbells FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.exerciseId = :exerciseId AND ws.isDone = 1 AND ws.isWarmup = 0 AND s.finishedAt IS NOT NULL " +
            "AND s.id IN (SELECT s2.id FROM workout_sessions s2 JOIN workout_sets w2 ON w2.sessionId = s2.id " +
            "WHERE w2.exerciseId = :exerciseId AND w2.isDone = 1 AND s2.finishedAt IS NOT NULL AND s2.id != :excludeSession " +
            "GROUP BY s2.id ORDER BY s2.startedAt DESC LIMIT :limit) " +
            "ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    suspend fun recentExerciseSets(exerciseId: String, excludeSession: Long, limit: Int): List<ExerciseSetRow>

    /** Вся история упражнения: экран прогресса. */
    @Query(
        "SELECT ws.*, s.startedAt AS startedAt, s.fasting AS sessionFasting, s.home AS home, s.dumbbells AS dumbbells FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.exerciseId = :exerciseId AND ws.isDone = 1 AND ws.isWarmup = 0 AND s.finishedAt IS NOT NULL " +
            "ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    fun observeExerciseSets(exerciseId: String): Flow<List<ExerciseSetRow>>

    /** Рабочие подходы всех упражнений с [from]: застой и обзор силы. */
    @Query(
        "SELECT ws.*, s.startedAt AS startedAt, s.fasting AS sessionFasting, s.home AS home, s.dumbbells AS dumbbells FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.isDone = 1 AND ws.isWarmup = 0 AND s.finishedAt IS NOT NULL AND s.startedAt >= :from " +
            "ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    fun observeSetsSince(from: Long): Flow<List<ExerciseSetRow>>

    /** Рабочие подходы завершённых тренировок с [from] и до [to]. */
    @Query(
        "SELECT ws.*, s.startedAt AS startedAt, s.fasting AS sessionFasting, s.home AS home, s.dumbbells AS dumbbells FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.isDone = 1 AND ws.isWarmup = 0 AND s.finishedAt IS NOT NULL AND s.startedAt >= :from AND s.startedAt < :to " +
            "ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    suspend fun setsBetween(from: Long, to: Long): List<ExerciseSetRow>

    /** Лучший вес каждого упражнения в тренировках до [before]. */
    @Query(
        "SELECT ws.exerciseId AS exerciseId, MAX(ws.weight) AS weight FROM workout_sets ws " +
            "JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.isDone = 1 AND ws.isWarmup = 0 AND s.finishedAt IS NOT NULL AND s.startedAt < :before " +
            "GROUP BY ws.exerciseId",
    )
    suspend fun bestWeightsBefore(before: Long): List<BestWeight>

    /** «Как прошло» упражнение: ощущение пишется в rpe всех его сделанных подходов в тренировке. */
    @Query("UPDATE workout_sets SET rpe = :rpe WHERE sessionId = :sessionId AND exerciseOrder = :order AND isDone = 1")
    suspend fun setEffort(sessionId: Long, order: Int, rpe: Double?)

    /** Завершённые тренировки с [from]: для выгрузки данных. */
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NOT NULL AND startedAt >= :from ORDER BY startedAt")
    suspend fun finishedSince(from: Long): List<WorkoutSessionEntity>

    /** Сделанные подходы завершённых тренировок с [from]. */
    @Query(
        "SELECT ws.* FROM workout_sets ws JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.isDone = 1 AND s.finishedAt IS NOT NULL AND s.startedAt >= :from ORDER BY s.startedAt, ws.exerciseOrder, ws.setIndex",
    )
    suspend fun doneSetsSince(from: Long): List<WorkoutSetEntity>
}

/** Лучший вес упражнения за какое-то время. */
data class BestWeight(val exerciseId: String, val weight: Double)

/** Подход вместе с датой и условиями тренировки. */
data class ExerciseSetRow(
    @androidx.room.Embedded val set: WorkoutSetEntity,
    val startedAt: Long,
    val sessionFasting: Boolean,
    val home: Boolean = false,
    val dumbbells: Boolean = false,
)

@Dao
interface PlateauDao {
    @Query("SELECT * FROM plateau_steps ORDER BY appliedAt")
    fun observeAll(): Flow<List<PlateauStepEntity>>

    @Query("SELECT * FROM plateau_steps ORDER BY appliedAt")
    suspend fun getAll(): List<PlateauStepEntity>

    @Insert
    suspend fun insert(step: PlateauStepEntity): Long

    @Update
    suspend fun update(step: PlateauStepEntity)

    @Delete
    suspend fun delete(step: PlateauStepEntity)

    /**
     * Программу пересобрали: блоки в другом диапазоне и замены остались в прежней, возвращать нечего. У отложенной
     * программы пункты целы, и её блоки остаются открытыми до возвращения.
     */
    @Query(
        "UPDATE plateau_steps SET closedAt = :at WHERE closedAt IS NULL AND kind IN ('RANGE', 'VARIANT') " +
            "AND NOT EXISTS (SELECT 1 FROM program_exercises pe WHERE pe.id = plateau_steps.programExerciseId)",
    )
    suspend fun closeBlocks(at: Long)

    /** Разгрузка засчитана, только если упражнение в этой тренировке сделали. */
    @Query(
        "UPDATE plateau_steps SET closedAt = :at WHERE sessionId = :sessionId AND closedAt IS NULL AND EXISTS (" +
            "SELECT 1 FROM workout_sets ws WHERE ws.sessionId = :sessionId AND ws.exerciseId = plateau_steps.exerciseId AND ws.isDone = 1)",
    )
    suspend fun closeForSession(sessionId: Long, at: Long)

    @Query("UPDATE plateau_steps SET sessionId = NULL WHERE sessionId = :sessionId AND closedAt IS NULL")
    suspend fun releaseSession(sessionId: Long)

    /**
     * Тренировку с разгрузкой удалили: разгрузка снова впереди. Не возвращаем, если упражнение уже делали позже
     * ([startedAt] — начало удаляемой) или для него назначена новая.
     */
    @Query(
        "UPDATE plateau_steps SET closedAt = NULL, sessionId = NULL WHERE sessionId = :sessionId AND kind = 'DELOAD' AND closedAt IS NOT NULL " +
            "AND NOT EXISTS (SELECT 1 FROM workout_sets ws JOIN workout_sessions s ON s.id = ws.sessionId " +
            "WHERE ws.exerciseId = plateau_steps.exerciseId AND ws.isDone = 1 AND s.startedAt > :startedAt) " +
            "AND NOT EXISTS (SELECT 1 FROM plateau_steps p WHERE p.exerciseId = plateau_steps.exerciseId AND p.kind = 'DELOAD' AND p.closedAt IS NULL)",
    )
    suspend fun reopenDeload(sessionId: Long, startedAt: Long)
}

data class ExportRow(
    val sessionId: Long,
    @ColumnInfo(name = "title") val ruTitle: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val pausedMs: Long,
    val exerciseId: String,
    @ColumnInfo(name = "exerciseName") val ruExerciseName: String?,
    val exerciseOrder: Int,
    val setIndex: Int,
    val weight: Double,
    val reps: Int,
    val durationSec: Int,
    val distanceM: Double,
    val speedKmh: Double,
    val incline: Double,
    val level: Double,
    val restSec: Int,
    val completedAt: Long?,
    val hrAvg: Int?,
    val hrMax: Int?,
    val equipment: String?,
    val rpe: Double? = null,
    val deload: Boolean = false,
    val fasting: Boolean = false,
) {
    val title: String get() = tr(ruTitle)
    val exerciseName: String? get() = ruExerciseName?.let(::tr)
}

@Dao
interface BodyMetricDao {
    @Query("SELECT * FROM body_metrics WHERE weight IS NOT NULL ORDER BY epochDay")
    fun observeWeights(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics WHERE epochDay = :day")
    suspend fun get(day: Long): BodyMetricEntity?

    @Query("SELECT * FROM body_metrics WHERE epochDay >= :from ORDER BY epochDay")
    suspend fun since(from: Long): List<BodyMetricEntity>

    @Insert
    suspend fun insert(m: BodyMetricEntity): Long

    @Update
    suspend fun update(m: BodyMetricEntity)

    @Query("SELECT * FROM body_metrics WHERE weight IS NOT NULL ORDER BY epochDay DESC LIMIT 1")
    suspend fun latestWeight(): BodyMetricEntity?

    @Query("SELECT COUNT(*) FROM body_metrics WHERE weight IS NOT NULL")
    suspend fun weighIns(): Int

    @Query("DELETE FROM body_metrics WHERE epochDay = :day")
    suspend fun delete(day: Long)
}

@Dao
interface BodyMeasureDao {
    @Query("SELECT * FROM body_measures ORDER BY epochDay")
    fun observeAll(): Flow<List<BodyMeasureEntity>>

    @Query("SELECT * FROM body_measures WHERE epochDay = :day")
    suspend fun get(day: Long): BodyMeasureEntity?

    @Query("SELECT * FROM body_measures WHERE epochDay >= :from ORDER BY epochDay")
    suspend fun since(from: Long): List<BodyMeasureEntity>

    @Insert
    suspend fun insert(m: BodyMeasureEntity): Long

    @Update
    suspend fun update(m: BodyMeasureEntity)

    @Query("DELETE FROM body_measures WHERE epochDay = :day")
    suspend fun delete(day: Long)

    /** Одной операцией: в эту же таблицу пишет синхронизация. Пустая запись не хранится. */
    @Transaction
    suspend fun edit(day: Long, change: (BodyMeasureEntity) -> BodyMeasureEntity) {
        val old = get(day)
        val now = change(old ?: BodyMeasureEntity(epochDay = day))
        val empty = now == BodyMeasureEntity(id = now.id, epochDay = day)
        when {
            empty -> if (old != null) delete(day)
            old == null -> insert(now)
            now != old -> update(now)
        }
    }
}

@Dao
interface FoodDao {
    /** Свинину и пиво из встроенной базы убрали: в списке их нет, а записи в дневнике с ними остаются. */
    @Query("SELECT * FROM foods WHERE isArchived = 0 AND NOT ($GONE) ORDER BY name")
    fun observeAll(): Flow<List<FoodEntity>>

    @Query(
        "SELECT f.* FROM foods f JOIN (SELECT foodId, MAX(createdAt) AS lastAt FROM meal_entries " +
            "WHERE foodId IS NOT NULL GROUP BY foodId) m ON m.foodId = f.id " +
            "WHERE f.isArchived = 0 AND NOT ($GONE) ORDER BY m.lastAt DESC LIMIT 12",
    )
    fun observeRecent(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE seedKey = :key")
    suspend fun bySeedKey(key: String): FoodEntity?

    @Query("SELECT * FROM foods")
    suspend fun all(): List<FoodEntity>

    @Query("SELECT id, seedKey, name, category, micros FROM foods")
    fun observeMicros(): Flow<List<FoodMicros>>

    @Query("SELECT COUNT(*) FROM foods WHERE seedKey IS NOT NULL")
    suspend fun seededCount(): Int

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun get(id: Long): FoodEntity?

    @Insert
    suspend fun insert(f: FoodEntity): Long

    @Update
    suspend fun update(f: FoodEntity)

    companion object {
        /** По названию, а не только по ключу: переименованный продукт человек сделал своим. */
        const val GONE = "seedKey IS NOT NULL AND name IN ('Свиная вырезка, сырая', 'Пиво светлое')"
    }
}

data class FoodUse(val foodId: Long, val times: Int)

data class SessionStamp(
    val id: Long,
    @ColumnInfo(name = "title") val ruTitle: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val pausedMs: Long = 0,
) {
    val title: String get() = tr(ruTitle)
}

data class DayWater(val epochDay: Long, val ml: Int)

data class DayKcal(
    val epochDay: Long,
    val kcal: Double,
    val protein: Double,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val fiber: Double = 0.0,
)

/** Итог за день: калории и БЖУ. */
data class DayTotals(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val fiber: Double = 0.0,
)

@Dao
interface DiaryDao {
    @Query("SELECT * FROM meal_entries WHERE epochDay = :day ORDER BY createdAt")
    fun observeMeals(day: Long): Flow<List<MealEntryEntity>>

    /** Спортпит за дни периода: для календаря приёмов. */
    @Query("SELECT * FROM meal_entries WHERE mealType = 'SUPPLEMENTS' AND epochDay BETWEEN :from AND :to ORDER BY createdAt")
    fun observeSupplementsBetween(from: Long, to: Long): Flow<List<MealEntryEntity>>

    /**
     * Спортпит вокруг тренировки: записанный в окне времени или отмеченный в день
     * тренировки как «до», «во время» или «после».
     */
    @Query(
        "SELECT * FROM meal_entries WHERE mealType = 'SUPPLEMENTS' AND ((createdAt BETWEEN :fromMs AND :toMs) " +
            "OR (epochDay = :day AND timing IN ('BEFORE', 'DURING', 'AFTER'))) ORDER BY createdAt",
    )
    fun observeSupplementsAround(fromMs: Long, toMs: Long, day: Long): Flow<List<MealEntryEntity>>

    @Query("UPDATE meal_entries SET timing = :timing WHERE id = :id")
    suspend fun setTiming(id: Long, timing: String)

    @Query(
        "SELECT COALESCE(SUM(kcal), 0) AS kcal, COALESCE(SUM(protein), 0) AS protein, COALESCE(SUM(fat), 0) AS fat, " +
            "COALESCE(SUM(carbs), 0) AS carbs, COALESCE(SUM(fiber), 0) AS fiber FROM meal_entries WHERE epochDay = :day",
    )
    suspend fun totals(day: Long): DayTotals

    @Query(
        "SELECT COALESCE(SUM(kcal), 0) AS kcal, COALESCE(SUM(protein), 0) AS protein, COALESCE(SUM(fat), 0) AS fat, " +
            "COALESCE(SUM(carbs), 0) AS carbs, COALESCE(SUM(fiber), 0) AS fiber FROM meal_entries WHERE epochDay = :day",
    )
    fun observeTotals(day: Long): Flow<DayTotals>

    /** Записи без клетчатки получают её из продукта (записи до версии 0.5). Поправленные по этикетке записи считаются по продукту. */
    @Query(
        "UPDATE meal_entries SET fiber = ROUND(grams * (SELECT f.fiber FROM foods f WHERE f.id = meal_entries.foodId) / 100.0, 1) " +
            "WHERE fiber = 0 AND foodId IS NOT NULL AND mealType != 'SUPPLEMENTS' " +
            "AND (SELECT f.fiber FROM foods f WHERE f.id = meal_entries.foodId) > 0",
    )
    suspend fun backfillFiber()

    /**
     * Калории, БЖУ и клетчатка по дням периода. Дни без еды не попадают: если записан один креатин
     * или кофе без сахара, это не «съедено 3 ккал», а день, в который еду не записывали.
     */
    @Query(
        "SELECT epochDay, SUM(kcal) AS kcal, SUM(protein) AS protein, SUM(fat) AS fat, SUM(carbs) AS carbs, " +
            "SUM(fiber) AS fiber FROM meal_entries " +
            "WHERE epochDay BETWEEN :from AND :to GROUP BY epochDay " +
            "HAVING SUM(CASE WHEN mealType != 'SUPPLEMENTS' AND NOT (waterMl > 0 AND kcal < 10) THEN kcal ELSE 0 END) >= 1",
    )
    fun observeKcalByDay(from: Long, to: Long): Flow<List<DayKcal>>

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun getMeal(id: Long): MealEntryEntity?

    @Query("SELECT * FROM meal_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun observeMealsBetween(from: Long, to: Long): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    suspend fun mealsBetween(from: Long, to: Long): List<MealEntryEntity>

    @Query("SELECT * FROM water_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    suspend fun waterBetween(from: Long, to: Long): List<WaterEntryEntity>

    /** Какие продукты и сколько раз записывали с [fromDay]: советы начинаются с привычного. */
    @Query(
        "SELECT foodId, COUNT(*) AS times FROM meal_entries WHERE foodId IS NOT NULL AND epochDay >= :fromDay " +
            "GROUP BY foodId",
    )
    fun observeFoodUse(fromDay: Long): Flow<List<FoodUse>>

    @Query("UPDATE meal_entries SET createdAt = :at WHERE id = :id")
    suspend fun setCreatedAt(id: Long, at: Long)

    @Insert
    suspend fun insertMeals(list: List<MealEntryEntity>)

    @Insert
    suspend fun insertMeal(e: MealEntryEntity): Long

    @Update
    suspend fun updateMeal(e: MealEntryEntity)

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun deleteMeal(id: Long)

    /** Вода за день: отмеченная вручную плюс вода из напитков в дневнике. */
    @Query(
        "SELECT (SELECT COALESCE(SUM(ml), 0) FROM water_entries WHERE epochDay = :day) + " +
            "(SELECT CAST(COALESCE(ROUND(SUM(waterMl)), 0) AS INTEGER) FROM meal_entries WHERE epochDay = :day)",
    )
    fun observeWater(day: Long): Flow<Int>

    /** Только вода из напитков в дневнике. */
    @Query("SELECT CAST(COALESCE(ROUND(SUM(waterMl)), 0) AS INTEGER) FROM meal_entries WHERE epochDay = :day")
    fun observeDrinkWater(day: Long): Flow<Int>

    /** Сколько воды выпито в каждый день периода (дни без записей не попадают). */
    @Query(
        "SELECT epochDay, CAST(ROUND(SUM(ml)) AS INTEGER) AS ml FROM (" +
            "SELECT epochDay, ml FROM water_entries WHERE epochDay BETWEEN :from AND :to " +
            "UNION ALL SELECT epochDay, waterMl AS ml FROM meal_entries " +
            "WHERE epochDay BETWEEN :from AND :to AND waterMl > 0) GROUP BY epochDay",
    )
    fun observeWaterByDay(from: Long, to: Long): Flow<List<DayWater>>

    @Insert
    suspend fun insertWater(w: WaterEntryEntity): Long

    @Query("SELECT * FROM water_entries WHERE epochDay = :day ORDER BY createdAt DESC, id DESC LIMIT 1")
    fun observeLastWater(day: Long): Flow<WaterEntryEntity?>

    @Query("DELETE FROM water_entries WHERE id = :id")
    suspend fun deleteWater(id: Long)
}
