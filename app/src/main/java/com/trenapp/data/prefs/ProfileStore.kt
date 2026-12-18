package com.trenapp.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.trenapp.data.model.ActivityLevel
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainingBreak
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class UserProfile(
    val name: String = "",
    val sex: Sex = Sex.MALE,
    val birthYear: Int = LocalDate.now().year - 30,
    val heightCm: Int = 178,
    val weightKg: Double = 80.0,
    val goal: Goal = Goal.RECOMP,
    val experience: Experience = Experience.INTERMEDIATE,
    val trainingBreak: TrainingBreak = TrainingBreak.NONE,
    val daysPerWeek: Int = 4,
    val activity: ActivityLevel = ActivityLevel.SEDENTARY,
    val restTimerSec: Int = 120,
    val onboarded: Boolean = false,
) {
    val age: Int get() = (LocalDate.now().year - birthYear).coerceIn(10, 100)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class ProfileStore(private val context: Context) {

    private object Keys {
        val name = stringPreferencesKey("name")
        val sex = stringPreferencesKey("sex")
        val birthYear = intPreferencesKey("birth_year")
        val height = intPreferencesKey("height_cm")
        val weight = doublePreferencesKey("weight_kg")
        val goal = stringPreferencesKey("goal")
        val experience = stringPreferencesKey("experience")
        val trainingBreak = stringPreferencesKey("training_break")
        val days = intPreferencesKey("days_per_week")
        val activity = stringPreferencesKey("activity")
        val restTimer = intPreferencesKey("rest_timer_sec")
        val onboarded = booleanPreferencesKey("onboarded")
        val exerciseSeedVersion = intPreferencesKey("exercise_seed_version")
        val foodSeedVersion = intPreferencesKey("food_seed_version")
        val sound = booleanPreferencesKey("signal_sound")
        val vibration = booleanPreferencesKey("signal_vibration")
        val askedNotifications = booleanPreferencesKey("asked_notifications")
        val explainedSignals = booleanPreferencesKey("explained_signals")
        val keptProgram = stringPreferencesKey("kept_program_for")
        val capsule = booleanPreferencesKey("capsule_on")
        val signalsMarked = stringSetPreferencesKey("signals_marked")
        val hrDevice = stringPreferencesKey("hr_device")
        val hrDeviceName = stringPreferencesKey("hr_device_name")
    }

    /** Капсула с таймером у камеры, пока приложение свёрнуто. */
    val capsuleOn: Flow<Boolean> = context.dataStore.data.map { it[Keys.capsule] ?: true }

    suspend fun setCapsule(on: Boolean) {
        context.dataStore.edit { it[Keys.capsule] = on }
    }

    /** Настройки, которые приложение проверить не может (автозапуск, экран блокировки): человек отметил их сам. */
    val signalsMarked: Flow<Set<String>> = context.dataStore.data.map { it[Keys.signalsMarked].orEmpty() }

    suspend fun setSignalMarked(key: String, marked: Boolean) {
        context.dataStore.edit {
            val now = it[Keys.signalsMarked].orEmpty()
            it[Keys.signalsMarked] = if (marked) now + key else now - key
        }
    }

    /** Нагрудный датчик пульса: адрес Bluetooth и имя. Пустой адрес — датчик не выбран. */
    val hrDevice: Flow<Pair<String, String>> = context.dataStore.data.map { it[Keys.hrDevice].orEmpty() to it[Keys.hrDeviceName].orEmpty() }

    suspend fun setHrDevice(address: String, name: String) {
        context.dataStore.edit {
            it[Keys.hrDevice] = address
            it[Keys.hrDeviceName] = name
        }
    }

    /** Звук и вибрация в конце отдыха. */
    val signals: Flow<Pair<Boolean, Boolean>> = context.dataStore.data.map { p ->
        (p[Keys.sound] ?: true) to (p[Keys.vibration] ?: true)
    }

    suspend fun setSound(on: Boolean) {
        context.dataStore.edit { it[Keys.sound] = on }
    }

    suspend fun setVibration(on: Boolean) {
        context.dataStore.edit { it[Keys.vibration] = on }
    }

    suspend fun askedNotifications(): Boolean = context.dataStore.data.first()[Keys.askedNotifications] ?: false

    suspend fun setAskedNotifications() {
        context.dataStore.edit { it[Keys.askedNotifications] = true }
    }

    /** Окно «Сигналы на тренировке» уже показывали сами, без нажатия. */
    suspend fun explainedSignals(): Boolean = context.dataStore.data.first()[Keys.explainedSignals] ?: false

    suspend fun setExplainedSignals() {
        context.dataStore.edit { it[Keys.explainedSignals] = true }
    }

    /**
     * Человек решил оставить программу, хотя данные профиля поменялись.
     * Хранится отпечаток «программа + данные», чтобы не спрашивать снова о том же.
     */
    val keptProgram: Flow<String> = context.dataStore.data.map { it[Keys.keptProgram].orEmpty() }

    suspend fun setKeptProgram(fingerprint: String) {
        context.dataStore.edit { it[Keys.keptProgram] = fingerprint }
    }

    val profile: Flow<UserProfile> = context.dataStore.data.map { p ->
        val d = UserProfile()
        UserProfile(
            name = p[Keys.name] ?: d.name,
            sex = enumOr(p[Keys.sex], d.sex),
            birthYear = p[Keys.birthYear] ?: d.birthYear,
            heightCm = p[Keys.height] ?: d.heightCm,
            weightKg = p[Keys.weight] ?: d.weightKg,
            goal = enumOr(p[Keys.goal], d.goal),
            experience = enumOr(p[Keys.experience], d.experience),
            trainingBreak = enumOr(p[Keys.trainingBreak], d.trainingBreak),
            daysPerWeek = p[Keys.days] ?: d.daysPerWeek,
            activity = enumOr(p[Keys.activity], d.activity),
            restTimerSec = p[Keys.restTimer] ?: d.restTimerSec,
            onboarded = p[Keys.onboarded] ?: d.onboarded,
        )
    }

    suspend fun save(profile: UserProfile) {
        context.dataStore.edit { p ->
            p[Keys.name] = profile.name.trim()
            p[Keys.sex] = profile.sex.name
            p[Keys.birthYear] = profile.birthYear
            p[Keys.height] = profile.heightCm
            p[Keys.weight] = profile.weightKg
            p[Keys.goal] = profile.goal.name
            p[Keys.experience] = profile.experience.name
            p[Keys.trainingBreak] = profile.trainingBreak.name
            p[Keys.days] = profile.daysPerWeek
            p[Keys.activity] = profile.activity.name
            p[Keys.restTimer] = profile.restTimerSec
            p[Keys.onboarded] = profile.onboarded
        }
    }

    suspend fun setRestTimer(seconds: Int) {
        context.dataStore.edit { it[Keys.restTimer] = seconds }
    }

    suspend fun exerciseSeedVersion(): Int =
        context.dataStore.data.first()[Keys.exerciseSeedVersion] ?: 0

    suspend fun setExerciseSeedVersion(version: Int) {
        context.dataStore.edit { it[Keys.exerciseSeedVersion] = version }
    }

    /** Последняя выбранная порция добавки, чтобы в следующий раз не набирать заново. */
    suspend fun lastDose(key: String): String? =
        context.dataStore.data.first()[stringPreferencesKey("dose_$key")]

    suspend fun setLastDose(key: String, value: String) {
        context.dataStore.edit { it[stringPreferencesKey("dose_$key")] = value }
    }

    suspend fun foodSeedVersion(): Int =
        context.dataStore.data.first()[Keys.foodSeedVersion] ?: 0

    suspend fun setFoodSeedVersion(version: Int) {
        context.dataStore.edit { it[Keys.foodSeedVersion] = version }
    }
}

private inline fun <reified T : Enum<T>> enumOr(value: String?, default: T): T =
    value?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default
