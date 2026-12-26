package com.trenapp

import com.trenapp.i18n.I18n
import android.app.Application
import android.content.res.Configuration
import android.os.SystemClock
import android.provider.Settings
import com.trenapp.data.backup.BackupManager
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.repo.ExerciseImages
import com.trenapp.data.repo.BodyRepository
import com.trenapp.data.repo.ExerciseRepository
import com.trenapp.data.repo.NutritionRepository
import com.trenapp.data.repo.ProgramRepository
import com.trenapp.data.repo.WorkoutRepository
import com.trenapp.domain.RestTimer
import com.trenapp.domain.Signals
import com.trenapp.domain.TimerMemory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Простая ручная сборка зависимостей: одна база и одно хранилище настроек на приложение. */
class AppContainer(app: Application, scope: CoroutineScope) {
    val database: AppDatabase = AppDatabase.create(app)
    val profileStore = ProfileStore(app)
    val exerciseImages = ExerciseImages(app)
    val exercises = ExerciseRepository(app, database.exerciseDao(), profileStore)
    /** Встроенные упражнения загружены: из них собирают программу. */
    val exercisesSeeded: Job = scope.launch { exercises.seedIfNeeded() }
    val programs = ProgramRepository(database.programDao(), database.exerciseDao(), profileStore, database.plateauDao()) { exercisesSeeded.join() }
    val workouts = WorkoutRepository(database, database.workoutDao(), database.programDao(), database.exerciseDao(), programs, profileStore, database.plateauDao())
    val plateau = com.trenapp.data.repo.PlateauRepository(
        database.workoutDao(), database.plateauDao(), database.programDao(), database.exerciseDao(), programs, profileStore,
    )
    val nutrition = NutritionRepository(app, database, database.foodDao(), database.diaryDao(), profileStore)
    val body = BodyRepository(database.bodyMetricDao(), database.bodyMeasureDao(), profileStore)
    val motivation = com.trenapp.data.repo.MotivationRepository(
        database.workoutDao(), database.diaryDao(), database.bodyMetricDao(), database.plateauDao(), database.programDao(),
        database.exerciseDao(), profileStore,
    )

    /** Встроенные продукты загружены: записи из аккаунта могут на них ссылаться. */
    val foodSeeded: Job = scope.launch { nutrition.seedIfNeeded() }
    val account = com.trenapp.data.sync.AccountSync(app, database, profileStore, foodSeeded, scope)
    val signals = Signals(app)
    val restTimer = RestTimer(signals, scope).also { signals.timer = it }
    val backup = BackupManager(app, database, scope)
    val export = com.trenapp.data.backup.CsvExport(app, database)
    val aiExport = com.trenapp.data.backup.AiExport(app, database, profileStore)
    val heartRate = com.trenapp.domain.HeartRateMonitor(app, scope)
    val healthPulse = com.trenapp.domain.HealthPulse(app)
    val pulse = com.trenapp.domain.PulseRecorder(heartRate, healthPulse, database.workoutDao())

    /** Живёт, пока живёт приложение: для работы, которая не должна обрываться с экраном. */
    val appScope: CoroutineScope = scope

    /** Таймеры прошлого запуска прочитаны: до этого момента будильнику и кнопкам уведомления рано. */
    val timersReady: Job

    init {
        restTimer.recorder = { setId, sec -> workouts.recordRest(setId, sec) }
        timersReady = scope.launch {
            // Сбой чтения не должен оставить без сигнала: тогда просто начинаем с пустых таймеров.
            try {
                if (workouts.unfinished.first() != null) {
                    profileStore.timers()?.let(TimerMemory::decode)?.at(boot(app), clockOffset())?.let { restTimer.restore(it.rest, it.watch) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        scope.launch {
            timersReady.join()
            combine(restTimer.state, restTimer.stopwatch) { r, w -> r to w }.distinctUntilChanged().collect { (r, w) ->
                profileStore.setTimers(if (r == null && w == null) null else TimerMemory(r, w, boot(app), clockOffset()).encode())
            }
        }
        scope.launch { profileStore.bindPhone() }
        scope.launch { profileStore.dateMinor() }
        scope.launch {
            profileStore.signals.collect { (sound, vibration) ->
                signals.soundOn = sound
                signals.vibrationOn = vibration
            }
        }
        scope.launch { motivation.trackPlan() }
        // Датчик пульса подключён, пока идёт тренировка или открыта его проверка в профиле.
        scope.launch {
            combine(workouts.unfinished, profileStore.hrDevice, heartRate.testing) { s, d, test ->
                if ((s != null || test) && d.first.isNotEmpty()) d else null
            }.distinctUntilChanged().collect { d ->
                if (d != null) heartRate.connect(d.first, d.second) else heartRate.disconnect()
            }
        }
    }
}

private fun clockOffset(): Long = System.currentTimeMillis() - SystemClock.elapsedRealtime()

private fun boot(app: Application): Int = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)

class TrenApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        com.trenapp.i18n.I18n.load(this)
        com.trenapp.ui.theme.Look.load(this)
        container = AppContainer(this, appScope)
        appScope.launch {
            container.exercisesSeeded.join()
            if (BuildConfig.ACHIEVEMENTS) container.motivation.baselineAchievements()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        com.trenapp.i18n.I18n.load(this, newConfig)
        com.trenapp.ui.theme.Look.follow(newConfig)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            com.trenapp.ui.badge.BadgeStore.trim()
            com.trenapp.ui.components.BodyPictures.trim()
        }
    }
}
