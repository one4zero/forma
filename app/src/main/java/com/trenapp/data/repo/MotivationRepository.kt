package com.trenapp.data.repo

import com.trenapp.data.db.BodyMetricDao
import com.trenapp.data.db.DiaryDao
import com.trenapp.data.db.ExerciseDao
import com.trenapp.data.db.PlateauDao
import com.trenapp.data.db.ProgramDao
import com.trenapp.data.db.WorkoutDao
import com.trenapp.data.model.Muscle
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.repo.ExerciseRepository.Companion.toModel
import com.trenapp.domain.Achievement
import com.trenapp.domain.AchievementData
import com.trenapp.domain.Achievements
import com.trenapp.domain.GoalProgress
import com.trenapp.domain.MonthGoals
import com.trenapp.domain.MonthReport
import com.trenapp.domain.MonthReports
import com.trenapp.domain.MuscleWeek
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.StepKind
import com.trenapp.domain.WeekStreak
import com.trenapp.domain.WeekStreaks
import com.trenapp.domain.mondayOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Серия недель, цель месяца, карта мышц, достижения и итоги месяца: всё считается по обычным записям. */
class MotivationRepository(
    private val workoutDao: WorkoutDao,
    private val diaryDao: DiaryDao,
    private val bodyDao: BodyMetricDao,
    private val plateauDao: PlateauDao,
    private val programDao: ProgramDao,
    private val exerciseDao: ExerciseDao,
    private val store: ProfileStore,
) {
    private fun dayOf(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    private fun today() = LocalDate.now().toEpochDay()
    private fun startOf(day: Long) = LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val exercises: Flow<Map<String, Exercise>> =
        exerciseDao.observeAllIncludingArchived().map { list -> list.associate { it.id to it.toModel() } }

    /** Тренировок в неделю: как в программе, а без неё — как в профиле. */
    private val plan: Flow<Int> = combine(programDao.observeActive(), store.profile) { p, profile -> p?.daysPerWeek ?: profile.daysPerWeek }
        .distinctUntilChanged()

    /** Запоминает план с этой недели, когда его меняют: прошлые недели серии остаются со своим. */
    suspend fun trackPlan() = plan.collect {
        val monday = mondayOf(today())
        store.recordPlan(monday, it, done = workoutDao.observeFinishedStartsSince(startOf(monday)).first().size)
    }

    val streak: Flow<WeekStreak> = combine(
        workoutDao.observeFinishedStartsSince(0), store.planHistory, plan, plateauDao.observeAll(), store.fastSettings,
    ) { starts, history, plan, steps, fast ->
        val light = steps.filter { it.kind == StepKind.WEEK.name }.map { dayOf(it.appliedAt)..dayOf(it.closedAt ?: it.untilAt ?: it.appliedAt) }
        WeekStreaks.compute(
            days = starts.map(::dayOf),
            planFor = { WeekStreaks.planOf(history, it, plan) },
            gentle = { monday ->
                val week = monday..monday + 6
                light.any { it.first <= week.last && it.last >= week.first } || week.count(fast::isFastDay) >= WeekStreaks.FAST_DAYS
            },
            today = today(),
        )
    }.flowOn(Dispatchers.Default)

    /** null — цель не поставлена. */
    fun goal(today: Long): Flow<GoalProgress?> {
        val month = YearMonth.from(LocalDate.ofEpochDay(today))
        val from = month.atDay(1).toEpochDay()
        return combine(
            store.monthGoal, store.profile, workoutDao.observeFinishedStartsSince(startOf(from)),
            diaryDao.observeKcalByDay(from, today), diaryDao.observeWaterByDay(from, today),
        ) { goal, profile, starts, food, water ->
            goal?.let { MonthGoals.progress(it, today, starts.map(::dayOf), food, water, NutritionCalculator.targets(profile)) }
        }
    }

    /** Подходы на мышцу за неделю с понедельника [monday]. */
    fun muscles(monday: Long): Flow<Map<Muscle, Double>> = combine(workoutDao.observeSetsSince(startOf(monday)), exercises) { rows, byId ->
        MuscleWeek.load(rows.filter { dayOf(it.startedAt) < monday + 7 }, byId)
    }.flowOn(Dispatchers.Default)

    suspend fun achievements(): List<Achievement> = withContext(Dispatchers.Default) {
        val profile = store.profile.first()
        val weights = bodyDao.observeWeights().first()
        Achievements.all(
            AchievementData(
                workouts = workoutDao.observeFinishedStartsSince(0).first().map(::dayOf).sorted(),
                streak = streak.first(),
                sets = workoutDao.observeSetsSince(0).first(),
                exercises = exercises.first(),
                food = diaryDao.observeKcalByDay(0, today()).first(),
                water = diaryDao.observeWaterByDay(0, today()).first(),
                weighIns = weights.map { it.epochDay },
                weights = weights.mapNotNull { m -> m.weight?.let { m.epochDay to it } },
                seen = store.achievementsSeen().orEmpty(),
                profile = profile,
                targets = NutritionCalculator.targets(profile),
                fast = store.fastSettings.first(),
                dayOf = ::dayOf,
            ),
        )
    }

    /**
     * Полученные с прошлого раза; сразу запоминает их как показанные. При первом запуске после обновления
     * ничего нового нет: всё, что человек заслужил раньше, он увидит в списке, а не горой поздравлений.
     * @param known уже показанные на этом экране: их возвращаем снова
     */
    suspend fun freshAchievements(known: Collection<String> = emptyList()): List<Achievement> {
        val unlocked = achievements().filter { it.unlocked }
        val seen = store.achievementsSeen()
        store.setAchievementsSeen(seen.orEmpty() + unlocked.map { it.id })
        return if (seen == null) emptyList() else unlocked.filter { it.id !in seen || it.id in known }
    }

    suspend fun baselineAchievements() {
        if (store.achievementsSeen() == null) freshAchievements()
    }

    suspend fun report(month: YearMonth): MonthReport = withContext(Dispatchers.Default) {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        val from = startOf(first)
        val to = startOf(last + 1)
        MonthReports.build(
            month = month,
            sessions = workoutDao.historyBetween(from, to),
            sets = workoutDao.setsBetween(from, to),
            before = workoutDao.bestWeightsBefore(from).associate { it.exerciseId to it.weight },
            exercises = exercises.first(),
            food = diaryDao.observeKcalByDay(first, last).first(),
            water = diaryDao.observeWaterByDay(first, last).first(),
            weights = bodyDao.observeWeights().first().mapNotNull { m -> m.weight?.let { m.epochDay to it } },
            targets = NutritionCalculator.targets(store.profile.first()),
            dayOf = ::dayOf,
        )
    }
}
