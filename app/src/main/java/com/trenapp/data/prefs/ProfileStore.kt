package com.trenapp.data.prefs

import com.trenapp.domain.City
import com.trenapp.domain.FajrMethod
import com.trenapp.domain.FastPeriod
import com.trenapp.domain.FastSettings
import com.trenapp.domain.FastWeekPlan
import java.time.DayOfWeek
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.trenapp.data.model.ActivityLevel
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Accent
import com.trenapp.data.model.Goal
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.model.TrainingBreak
import com.trenapp.domain.BodyAssessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.Period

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
    val place: TrainPlace = TrainPlace.GYM,
    /** Что есть дома. В зале не действует, но помнится. */
    val gear: Set<HomeGear> = emptySet(),
    val accent: Accent = Accent.EVEN,
    /**
     * Самая поздняя возможная дата рождения (epoch day), 0 — не нужна. Ставится тем, кто при вводе был младше 18: по одному
     * году рождения семнадцатилетний стал бы взрослым 1 января, а от этого зависят дефицит калорий, оценка тела и добавки.
     */
    val bornBy: Int = 0,
) {
    val age: Int get() = ageOn(LocalDate.now())

    fun ageOn(day: LocalDate): Int {
        val born = LocalDate.ofEpochDay(bornBy.toLong())
        // Год поменяли в старой версии, где даты нет: тогда верим году.
        return (if (bornBy != 0 && born.year == birthYear) Period.between(born, day).years else day.year - birthYear).coerceIn(10, 100)
    }
}

// Повреждённый файл настроек не должен ронять приложение при каждом запуске: вместо этого снова откроется
// анкета, а тренировки и дневник лежат в базе и останутся.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class ProfileStore(private val context: Context) {

    private object Keys {
        val name = stringPreferencesKey("name")
        val sex = stringPreferencesKey("sex")
        val birthYear = intPreferencesKey("birth_year")
        val bornBy = intPreferencesKey("born_by")
        val height = intPreferencesKey("height_cm")
        val weight = doublePreferencesKey("weight_kg")
        val goal = stringPreferencesKey("goal")
        val experience = stringPreferencesKey("experience")
        val trainingBreak = stringPreferencesKey("training_break")
        val days = intPreferencesKey("days_per_week")
        val activity = stringPreferencesKey("activity")
        val restTimer = intPreferencesKey("rest_timer_sec")
        val onboarded = booleanPreferencesKey("onboarded")
        val place = stringPreferencesKey("train_place")
        val gear = stringSetPreferencesKey("home_gear")
        val accent = stringPreferencesKey("train_accent")
        val exerciseSeedVersion = intPreferencesKey("exercise_seed_version")
        val foodSeedVersion = intPreferencesKey("food_seed_version")
        val sound = booleanPreferencesKey("signal_sound")
        val vibration = booleanPreferencesKey("signal_vibration")
        val askedNotifications = booleanPreferencesKey("asked_notifications")
        val explainedSignals = booleanPreferencesKey("explained_signals")
        val keptProgram = stringPreferencesKey("kept_program_for")
        val capsule = booleanPreferencesKey("capsule_on")
        val liveIcon = booleanPreferencesKey("live_icon_on")
        val shareHidden = stringSetPreferencesKey("share_hidden")
        val signalsMarked = stringSetPreferencesKey("signals_marked")
        val hrDevice = stringPreferencesKey("hr_device")
        val hrDeviceName = stringPreferencesKey("hr_device_name")
        val fastCity = stringPreferencesKey("fast_city")
        val fastLat = doublePreferencesKey("fast_lat")
        val fastLon = doublePreferencesKey("fast_lon")
        val fastMethod = stringPreferencesKey("fast_method")
        val fastSuhoorOffset = intPreferencesKey("fast_suhoor_offset")
        val fastIftarOffset = intPreferencesKey("fast_iftar_offset")
        val fastWeekdays = stringSetPreferencesKey("fast_weekdays")
        val fastWeekPlans = stringSetPreferencesKey("fast_week_plans")
        val fastPeriods = stringSetPreferencesKey("fast_periods")
        val fastOn = stringSetPreferencesKey("fast_days_on")
        val fastOff = stringSetPreferencesKey("fast_days_off")
        val hiddenTips = stringSetPreferencesKey("hidden_tips")
        val goalsReached = stringSetPreferencesKey("goals_reached")
        val monthGoal = stringPreferencesKey("month_goal")
        val monthGoalCheered = stringPreferencesKey("month_goal_cheered")
        val planHistory = stringSetPreferencesKey("plan_history")
        val achievementsSeen = stringSetPreferencesKey("achievements_seen")
        val phone = stringPreferencesKey("phone")
        val timers = stringPreferencesKey("timers")
    }

    /**
     * Что едет в аккаунт: профиль, пост, цель месяца, план по неделям. Звук, датчик пульса, разрешения и таймеры
     * относятся к этому телефону и остаются на нём.
     */
    private val shared: Map<String, Preferences.Key<*>> = with(Keys) {
        listOf(
            name, sex, birthYear, bornBy, height, weight, goal, experience, trainingBreak, days, activity, restTimer, onboarded, place, gear, accent,
            fastCity, fastLat, fastLon, fastMethod, fastSuhoorOffset, fastIftarOffset, fastWeekdays, fastWeekPlans, fastPeriods, fastOn, fastOff,
            hiddenTips, monthGoal, planHistory,
        ).associateBy { it.name }
    }
    private val sharedInts = with(Keys) { setOf(birthYear, bornBy, height, days, restTimer, fastSuhoorOffset, fastIftarOffset) }
    private val sharedDoubles = with(Keys) { setOf(weight, fastLat, fastLon) }
    private val sharedSets = with(Keys) { setOf(fastWeekdays, fastWeekPlans, fastPeriods, fastOn, fastOff, hiddenTips, planHistory, gear) }

    val synced: Flow<Map<String, Any>> = context.dataStore.data.map { p ->
        p.asMap().entries.filter { it.key.name in shared || it.key.name.startsWith(DOSE) }.associate { it.key.name to it.value }
    }.distinctUntilChanged()

    /** Меняется, когда приложение начинает понимать новые настройки. */
    val syncedKeys: String get() = shared.keys.sorted().hashCode().toString()

    /** Знакомая ли это настройка и того ли она вида: значение не того вида уронило бы приложение при чтении. */
    fun isSynced(key: String, value: Any?): Boolean {
        val k = shared[key]
        return when {
            k == null -> key.startsWith(DOSE) && (value == null || value is String)
            value == null -> true
            k == Keys.onboarded -> value is Boolean
            k in sharedInts -> value is Int
            k in sharedDoubles -> value is Double
            k in sharedSets -> value is Set<*>
            else -> value is String
        }
    }

    /** @param values null — убрать настройку */
    suspend fun setSynced(values: Map<String, Any?>) {
        context.dataStore.edit { p ->
            values.filter { (k, v) -> isSynced(k, v) }.forEach { (name, v) ->
                val key = shared[name] ?: stringPreferencesKey(name)
                @Suppress("UNCHECKED_CAST")
                if (v == null) p.remove(key) else p[key as Preferences.Key<Any>] = v
            }
        }
    }

    /** Советы на главной, которые прочитали и скрыли (ключ — [com.trenapp.ui.components.tipKey]). */
    val hiddenTips: Flow<Set<String>> = context.dataStore.data.map { it[Keys.hiddenTips].orEmpty() }

    suspend fun hideTip(key: String) {
        context.dataStore.edit { it[Keys.hiddenTips] = it[Keys.hiddenTips].orEmpty() + key }
    }

    suspend fun showHiddenTips() {
        context.dataStore.edit { it.remove(Keys.hiddenTips) }
    }

    /** Нормы дня, достижение которых уже отмечено всплеском: он бывает один раз, а не при каждом открытии. */
    suspend fun goalsReached(epochDay: Long): Set<String> =
        context.dataStore.data.first()[Keys.goalsReached].orEmpty().filter { it.startsWith("$epochDay:") }.map { it.substringAfter(':') }.toSet()

    /** Хранится только один день: прошлые больше не нужны. */
    suspend fun setGoalsReached(epochDay: Long, goals: Set<String>) {
        context.dataStore.edit { it[Keys.goalsReached] = goals.map { g -> "$epochDay:$g" }.toSet() }
    }

    /** Цель месяца; null — не поставлена. */
    val monthGoal: Flow<com.trenapp.domain.MonthGoal?> = context.dataStore.data.map { com.trenapp.domain.MonthGoal.decode(it[Keys.monthGoal]) }

    suspend fun setMonthGoal(goal: com.trenapp.domain.MonthGoal?) {
        context.dataStore.edit { p -> if (goal == null) p.remove(Keys.monthGoal) else p[Keys.monthGoal] = goal.encode() }
    }

    /** Возвращает true один раз на каждую достигнутую цель каждого месяца ([key]). */
    suspend fun cheerMonthGoal(key: String): Boolean {
        var fresh = false
        context.dataStore.edit { p ->
            fresh = p[Keys.monthGoalCheered] != key
            p[Keys.monthGoalCheered] = key
        }
        return fresh
    }

    /** План тренировок в неделю: с какого понедельника какой. */
    val planHistory: Flow<Map<Long, Int>> = context.dataStore.data.map { p -> decodePlan(p[Keys.planHistory]) }

    private fun decodePlan(raw: Set<String>?): Map<Long, Int> = raw.orEmpty().mapNotNull { s ->
        val day = s.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        s.substringAfter(':').toIntOrNull()?.let { day to it }
    }.toMap()

    /** @param done сколько тренировок уже было на этой неделе: выполненную неделю новый план не отменяет */
    suspend fun recordPlan(monday: Long, plan: Int, done: Int) {
        context.dataStore.edit { p ->
            val now = decodePlan(p[Keys.planHistory])
            val next = com.trenapp.domain.WeekStreaks.record(now, monday, plan, done)
            if (next != now) p[Keys.planHistory] = next.map { "${it.key}:${it.value}" }.toSet()
        }
    }

    /** Достижения, о которых уже сказали; null — ещё ни разу не считали. */
    suspend fun achievementsSeen(): Set<String>? = context.dataStore.data.first()[Keys.achievementsSeen]

    suspend fun setAchievementsSeen(ids: Set<String>) {
        context.dataStore.edit { it[Keys.achievementsSeen] = ids }
    }

    /** Пост: дни и как считать время сухура и ифтара. */
    val fastSettings: Flow<FastSettings> = context.dataStore.data.map { p ->
        val name = p[Keys.fastCity]
        val lat = p[Keys.fastLat]
        val lon = p[Keys.fastLon]
        FastSettings(
            city = if (name != null && lat != null && lon != null) City(name, lat, lon) else null,
            method = enumOr(p[Keys.fastMethod], FajrMethod.DUM_RF),
            suhoorOffsetMin = p[Keys.fastSuhoorOffset] ?: 0,
            iftarOffsetMin = p[Keys.fastIftarOffset] ?: 0,
            weekdays = weekdaysOf(p),
            weekPlans = weekPlansOf(p),
            periods = p[Keys.fastPeriods].orEmpty().mapNotNull(FastPeriod::decode).sortedBy { it.start },
            daysOn = p[Keys.fastOn].orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            daysOff = p[Keys.fastOff].orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
        )
    }

    suspend fun setFastCity(city: City?) {
        context.dataStore.edit {
            if (city == null) {
                it.remove(Keys.fastCity)
                it.remove(Keys.fastLat)
                it.remove(Keys.fastLon)
            } else {
                it[Keys.fastCity] = city.ru
                // Метод не выбирали: берём тот, по которому считают в этих местах. Дальше город его не меняет.
                if (it[Keys.fastMethod] == null) it[Keys.fastMethod] = FajrMethod.near(city).name
                it[Keys.fastLat] = city.lat
                it[Keys.fastLon] = city.lon
            }
        }
    }

    suspend fun setFastMethod(method: FajrMethod) {
        context.dataStore.edit { it[Keys.fastMethod] = method.name }
    }

    suspend fun setFastOffsets(suhoor: Int, iftar: Int) {
        context.dataStore.edit {
            it[Keys.fastSuhoorOffset] = suhoor
            it[Keys.fastIftarOffset] = iftar
        }
    }

    private fun weekdaysOf(p: Preferences): Set<DayOfWeek> =
        p[Keys.fastWeekdays].orEmpty().mapNotNull { it.toIntOrNull()?.takeIf { d -> d in 1..7 }?.let(DayOfWeek::of) }.toSet()

    /** До 1.3.6 дни недели хранились без даты и действовали на все дни сразу: прошлое оставляем как было. */
    private fun weekPlansOf(p: Preferences): List<FastWeekPlan> =
        p[Keys.fastWeekPlans]?.mapNotNull(FastWeekPlan::decode)?.sortedBy { it.from }
            ?: weekdaysOf(p).takeIf { it.isNotEmpty() }?.let { listOf(FastWeekPlan(0, it)) }.orEmpty()

    /** Новое расписание действует с сегодняшнего дня, прошлые дни не меняются. */
    suspend fun setFastWeekdays(days: Set<DayOfWeek>) {
        context.dataStore.edit {
            it[Keys.fastWeekPlans] = FastWeekPlan.change(weekPlansOf(it), days, java.time.LocalDate.now().toEpochDay()).map(FastWeekPlan::encode).toSet()
            it[Keys.fastWeekdays] = days.map { d -> d.value.toString() }.toSet()
        }
    }

    suspend fun addFastPeriod(period: FastPeriod) {
        context.dataStore.edit { it[Keys.fastPeriods] = it[Keys.fastPeriods].orEmpty() + period.encode() }
    }

    suspend fun removeFastPeriod(period: FastPeriod) {
        context.dataStore.edit { p ->
            p[Keys.fastPeriods] = p[Keys.fastPeriods].orEmpty().filterNot { FastPeriod.decode(it) == period }.toSet()
        }
    }

    /** Отметить день постом или снять отметку, даже если день входит в расписание. */
    suspend fun setFastDay(epochDay: Long, fasting: Boolean) {
        val d = epochDay.toString()
        context.dataStore.edit { p ->
            val on = p[Keys.fastOn].orEmpty()
            val off = p[Keys.fastOff].orEmpty()
            if (fasting) {
                p[Keys.fastOn] = on + d
                p[Keys.fastOff] = off - d
            } else {
                p[Keys.fastOn] = on - d
                p[Keys.fastOff] = off + d
            }
        }
    }

    /** Что не показывать на картинках, которыми делятся. Помним выбор: скрывают обычно раз и навсегда. */
    val shareHidden: Flow<Set<String>> = context.dataStore.data.map { it[Keys.shareHidden].orEmpty() }.distinctUntilChanged()

    suspend fun setShareHidden(part: String, hide: Boolean) {
        context.dataStore.edit { p ->
            val now = p[Keys.shareHidden].orEmpty()
            p[Keys.shareHidden] = if (hide) now + part else now - part
        }
    }

    /** Капсула с таймером у камеры, пока приложение свёрнуто. */
    val capsuleOn: Flow<Boolean> = context.dataStore.data.map { it[Keys.capsule] ?: true }

    suspend fun setCapsule(on: Boolean) {
        context.dataStore.edit { it[Keys.capsule] = on }
    }

    /** Значок приложения в строке состояния, пока идёт тренировка. Без него уведомление остаётся только в шторке. */
    val liveIconOn: Flow<Boolean> = context.dataStore.data.map { it[Keys.liveIcon] ?: true }

    suspend fun setLiveIcon(on: Boolean) {
        context.dataStore.edit { it[Keys.liveIcon] = on }
    }

    /** Настройки, которые приложение проверить не может (автозапуск, экран блокировки): человек отметил их сам. */
    val signalsMarked: Flow<Set<String>> = context.dataStore.data.map { it[Keys.signalsMarked].orEmpty() }

    suspend fun setSignalMarked(key: String, marked: Boolean) {
        context.dataStore.edit {
            val now = it[Keys.signalsMarked].orEmpty()
            it[Keys.signalsMarked] = if (marked) now + key else now - key
        }
    }

    /**
     * Отметки «уже разрешил» относятся к одному телефону. Данные переехали на другой (копия Google, перенос
     * или файл) — разрешений там ещё нет, поэтому отметки снимаются и приложение объяснит всё заново.
     * То же после удаления и новой установки на том же телефоне: разрешения система забыла.
     */
    suspend fun bindPhone() {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}"
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val phone = "$model ${info.firstInstallTime}"
        if (context.dataStore.data.first()[Keys.phone] == phone) return
        // До 1.3.6 записывали только модель. Обновление поверх — установка та же, отметки остаются.
        val updated = info.lastUpdateTime != info.firstInstallTime
        context.dataStore.edit {
            val before = it[Keys.phone]
            if (before != null && !(before == model && updated)) {
                it.remove(Keys.signalsMarked)
                it.remove(Keys.explainedSignals)
                it.remove(Keys.askedNotifications)
                it.remove(Keys.timers)
            }
            it[Keys.phone] = phone
        }
    }

    /** Отдых и секундомер идущей тренировки: переживают выгрузку приложения ([com.trenapp.domain.TimerMemory]). */
    suspend fun timers(): String? = context.dataStore.data.first()[Keys.timers]

    suspend fun setTimers(value: String?) {
        context.dataStore.edit { if (value == null) it.remove(Keys.timers) else it[Keys.timers] = value }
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

    val profile: Flow<UserProfile> = context.dataStore.data.map(::read)

    private fun read(p: Preferences): UserProfile {
        val d = UserProfile()
        return UserProfile(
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
            place = enumOr(p[Keys.place], d.place),
            gear = HomeGear.entries.filter { it.name in p[Keys.gear].orEmpty() }.toSet(),
            accent = enumOr(p[Keys.accent], d.accent),
            bornBy = p[Keys.bornBy] ?: d.bornBy,
        )
    }

    private fun write(p: MutablePreferences, profile: UserProfile) {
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
        // Пока не выбирали, ключей нет. Иначе телефон, который обновили позже, при любой правке профиля записал бы
        // «зал» свежим временем, и обмен затёр бы «дом», выбранный на другом.
        val now = read(p)
        if (profile.place != now.place) p[Keys.place] = profile.place.name
        if (profile.accent != now.accent) p[Keys.accent] = profile.accent.name
        if (profile.bornBy != now.bornBy) p[Keys.bornBy] = profile.bornBy
        if (profile.gear != now.gear) {
            // Снаряжение, о котором знает только более новая версия, остаётся.
            val foreign = p[Keys.gear].orEmpty() - HomeGear.entries.map { it.name }.toSet()
            p[Keys.gear] = foreign + profile.gear.map { it.name }
        }
    }

    /** Анкету заполнили до 1.8.1, где даты ещё не было: ставим её, пока человеку нет 18. */
    suspend fun dateMinor() {
        context.dataStore.edit { p ->
            val u = read(p)
            if (u.onboarded && u.bornBy == 0 && u.age < BodyAssessor.ADULT) p[Keys.bornBy] = LocalDate.now().minusYears(u.age.toLong()).toEpochDay().toInt()
        }
    }

    /** Только вес: остальное в профиле могли в это время поменять, а до анкеты его и вовсе нет. */
    suspend fun setWeight(kg: Double) {
        context.dataStore.edit { if (it[Keys.onboarded] == true && it[Keys.weight] != kg) it[Keys.weight] = kg }
    }

    /** Меняет профиль, какой он есть в эту секунду. @return каким он был и каким стал */
    suspend fun update(change: (UserProfile) -> UserProfile): Pair<UserProfile, UserProfile> {
        var result: Pair<UserProfile, UserProfile>? = null
        context.dataStore.edit { p ->
            val now = read(p)
            val next = change(now)
            write(p, next)
            result = now to next
        }
        return result!!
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
        context.dataStore.data.first()[stringPreferencesKey(DOSE + key)]

    suspend fun setLastDose(key: String, value: String) {
        context.dataStore.edit { it[stringPreferencesKey(DOSE + key)] = value }
    }

    suspend fun foodSeedVersion(): Int =
        context.dataStore.data.first()[Keys.foodSeedVersion] ?: 0

    suspend fun setFoodSeedVersion(version: Int) {
        context.dataStore.edit { it[Keys.foodSeedVersion] = version }
    }

    private companion object {
        const val DOSE = "dose_"
    }
}

private inline fun <reified T : Enum<T>> enumOr(value: String?, default: T): T =
    value?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default
