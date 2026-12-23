package com.trenapp

import android.app.Application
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Простая ручная сборка зависимостей: одна база и одно хранилище настроек на приложение. */
class AppContainer(app: Application, scope: CoroutineScope) {
    val database: AppDatabase = AppDatabase.create(app)
    val profileStore = ProfileStore(app)
    val exerciseImages = ExerciseImages(app)
    val exercises = ExerciseRepository(app, database.exerciseDao(), profileStore)
    val programs = ProgramRepository(database.programDao(), database.exerciseDao(), profileStore)
    val workouts = WorkoutRepository(database.workoutDao(), database.programDao(), database.exerciseDao(), programs, profileStore, database.plateauDao())
    val plateau = com.trenapp.data.repo.PlateauRepository(
        database.workoutDao(), database.plateauDao(), database.programDao(), database.exerciseDao(), programs, profileStore,
    )
    val body = BodyRepository(database.bodyMetricDao(), profileStore)
    val motivation = com.trenapp.data.repo.MotivationRepository(
        database.workoutDao(), database.diaryDao(), database.bodyMetricDao(), database.plateauDao(), database.programDao(),
        database.exerciseDao(), profileStore,
    )
    val signals = Signals(app)
    val restTimer = RestTimer(signals, scope)
    val nutrition = NutritionRepository(app, database.foodDao(), database.diaryDao(), profileStore)
    val backup = BackupManager(app, database)
    val export = com.trenapp.data.backup.CsvExport(app, database)
    val aiExport = com.trenapp.data.backup.AiExport(app, database, profileStore)
    val heartRate = com.trenapp.domain.HeartRateMonitor(app, scope)
    val healthPulse = com.trenapp.domain.HealthPulse(app)
    val pulse = com.trenapp.domain.PulseRecorder(heartRate, healthPulse, database.workoutDao())

    /** Живёт, пока живёт приложение: для работы, которая не должна обрываться с экраном. */
    val appScope: CoroutineScope = scope

    init {
        restTimer.recorder = { setId, sec -> workouts.recordRest(setId, sec) }
        scope.launch {
            profileStore.signals.collect { (sound, vibration) ->
                signals.soundOn = sound
                signals.vibrationOn = vibration
            }
        }
        scope.launch { motivation.trackPlan() }
        // Датчик пульса подключён, пока идёт тренировка или открыта его проверка в профиле.
        scope.launch {
            kotlinx.coroutines.flow.combine(workouts.unfinished, profileStore.hrDevice, heartRate.testing) { s, d, test ->
                if ((s != null || test) && d.first.isNotEmpty()) d else null
            }.distinctUntilChanged().collect { d ->
                if (d != null) heartRate.connect(d.first, d.second) else heartRate.disconnect()
            }
        }
    }
}

class TrenApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope)
        appScope.launch {
            container.exercises.seedIfNeeded()
            container.motivation.baselineAchievements()
        }
        appScope.launch { container.nutrition.seedIfNeeded() }
    }
}
