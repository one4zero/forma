package com.trenapp.domain

import com.trenapp.i18n.I18n
import com.trenapp.i18n.k
import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Accent
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.WorkoutExercise
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Когда следующая тренировка: по графику «N дней в неделю» и последним тренировкам. */
object Schedule {
    private val ru get() = I18n.locale
    private val dateFormat get() = DateTimeFormatter.ofPattern("d MMMM", ru)

    /** [finished] — дни завершённых тренировок; две за день считаются двумя, как в «3 из 4 тренировок». */
    fun nextDate(finished: List<LocalDate>, daysPerWeek: Int, today: LocalDate): LocalDate {
        val days = finished.distinct().sortedDescending()
        val last = days.firstOrNull() ?: return today
        val gap = when {
            daysPerWeek <= 2 -> 3L
            daysPerWeek == 3 -> 2L
            else -> 1L
        }
        var next = last.plusDays(gap)
        // При 4–5 тренировках в неделю не больше двух дней подряд.
        if (gap == 1L && daysPerWeek < 6 && days.getOrNull(1) == last.minusDays(1)) next = last.plusDays(2)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (finished.count { it >= weekStart } >= daysPerWeek) next = maxOf(next, weekStart.plusWeeks(1))
        return maxOf(next, today)
    }

    /** «сегодня», «завтра», «в среду», «во вторник, 23 декабря». */
    fun label(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today, date)
        return when {
            diff <= 0L -> t("сегодня")
            diff == 1L -> t("завтра")
            diff == 2L -> t("послезавтра")
            diff < 7L -> weekday(date.dayOfWeek)
            else -> "${weekday(date.dayOfWeek)}, ${date.format(dateFormat)}"
        }
    }

    /** «вчера», «3 дня назад», «12 декабря». */
    fun ago(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(date, today)
        return when {
            diff <= 0L -> t("сегодня")
            diff == 1L -> t("вчера")
            diff < 7L -> t("{0} {1} назад", diff, plural(diff.toInt(), "день", "дня", "дней"))
            else -> date.format(dateFormat)
        }
    }

    private fun weekday(d: DayOfWeek): String = when (d) {
        DayOfWeek.MONDAY -> t("в понедельник")
        DayOfWeek.TUESDAY -> t("во вторник")
        DayOfWeek.WEDNESDAY -> t("в среду")
        DayOfWeek.THURSDAY -> t("в четверг")
        DayOfWeek.FRIDAY -> t("в пятницу")
        DayOfWeek.SATURDAY -> t("в субботу")
        DayOfWeek.SUNDAY -> t("в воскресенье")
    }
}

/** Сколько примерно ещё заниматься: план по оставшимся подходам, поправленный на свой темп. */
object WorkoutEstimate {
    private const val TRANSITION_MS = 60_000L

    /** @param sided подход делают на каждую сторону по очереди */
    fun setMs(track: TrackType, set: WorkoutSetEntity, repsMin: Int, sided: Boolean = false): Long = when (track) {
        TrackType.TIME, TrackType.CARDIO -> (if (set.durationSec > 0) set.durationSec else repsMin).toLong() * 1000
        else -> ((if (set.reps > 0) set.reps else repsMin) * 4_000L).coerceIn(25_000L, 60_000L)
    } * if (sided) 2 else 1

    private fun cycleMs(we: WorkoutExercise, set: WorkoutSetEntity): Long {
        val rest = if (we.exercise.trackType == TrackType.CARDIO) 0L else we.restSec * 1000L
        return setMs(we.exercise.trackType, set, we.repsMin, we.exercise.id in HomeKit.sided) + rest
    }

    /**
     * @param activeElapsedMs сколько тренировка идёт без пауз
     * @param sinceLastDoneMs сколько прошло после последнего отмеченного подхода (или с начала, если отметок нет)
     * @param runningSetId подход на время, у которого сейчас идёт секундомер: время после отметки уходит на него
     */
    fun remainingMs(
        exercises: List<WorkoutExercise>,
        activeElapsedMs: Long,
        sinceLastDoneMs: Long = 0L,
        runningSetId: Long? = null,
    ): Long {
        var plannedDone = 0L
        var plannedLeft = 0L
        var doneSets = 0
        var current: Long? = null
        exercises.forEach { we ->
            val started = we.sets.any { it.isDone }
            if (!started && we.sets.isNotEmpty()) plannedLeft += TRANSITION_MS
            we.sets.forEach { s ->
                if (s.isDone) {
                    plannedDone += cycleMs(we, s)
                    doneSets++
                } else {
                    val c = cycleMs(we, s)
                    plannedLeft += c
                    if (s.id == runningSetId) current = c
                    if (current == null && runningSetId == null) current = c
                }
            }
        }
        if (plannedLeft == 0L) return 0L
        // Темп считаем по моменту последней отметки: пока идёт кардио или отдых, отметок нет,
        // и время после неё не должно «замедлять» темп, иначе остаток растёт на глазах.
        val since = sinceLastDoneMs.coerceIn(0L, activeElapsedMs)
        val atLastDone = activeElapsedMs - since
        val pace = if (doneSets >= 3 && plannedDone > 0) {
            (atLastDone.toDouble() / plannedDone).coerceIn(0.7, 1.6)
        } else {
            1.0
        }
        val left = (plannedLeft * pace).toLong()
        // Время после отметки уже идёт на следующий подход: вычитаем его, но не больше, чем этот подход занимает.
        val spent = since.coerceAtMost(((current ?: 0L) * pace).toLong())
        return (left - spent).coerceAtLeast(0L)
    }
}

/** Программа собрана под старые данные профиля: что именно поменялось. */
object ProgramFit {
    /** Место, под которое собрана программа. До 1.7.0 его не записывали, а все программы были для зала. */
    fun placeOf(program: ProgramEntity): TrainPlace = TrainPlace.entries.firstOrNull { it.name == program.place } ?: TrainPlace.GYM

    fun gearText(gear: Set<HomeGear>): String =
        if (gear.isEmpty()) t("без снаряжения") else HomeGear.entries.filter { it in gear }.joinToString(", ") { it.title.low() }

    fun gearKey(gear: Set<HomeGear>): String = HomeGear.entries.filter { it in gear }.joinToString(",") { it.name }

    fun accentOf(program: ProgramEntity): Accent = Accent.entries.firstOrNull { it.name == program.accent } ?: Accent.EVEN

    fun gearOf(program: ProgramEntity) = HomeGear.entries.filter { it.name in program.gear.split(",") }.toSet()

    /**
     * Место могло потеряться, если программу правил телефон со старой версией. Домашнюю тогда узнаём так: в профиле дом,
     * и всё в ней можно сделать тем, что там отмечено.
     */
    fun placeLost(program: ProgramEntity, profile: UserProfile, exercises: Collection<String>): Boolean =
        program.place.isEmpty() && profile.place == TrainPlace.HOME && exercises.isNotEmpty() && exercises.all { HomeKit.has(it, profile.gear) }

    /**
     * Где и с чем занимаются по этой программе. В профиле место уже могли сменить, а программу оставить прежней:
     * упражнения и веса в ней от этого не поменялись.
     */
    fun setupOf(program: ProgramEntity, profile: UserProfile, exercises: Collection<String>): Setup =
        if (placeOf(program) == profile.place || placeLost(program, profile, exercises)) {
            Setup.of(profile)
        } else {
            Setup(placeOf(program), gearOf(program), accentOf(program))
        }

    /** @param exercises что в программе: см. [placeLost] */
    fun changes(program: ProgramEntity, profile: UserProfile, exercises: Collection<String> = emptyList()): List<String> = buildList {
        if (!placeLost(program, profile, exercises)) {
            val place = placeOf(program)
            if (place != profile.place) {
                add(t("место: {0} → {1}", place.title.low(), profile.place.title.low()))
            } else if (place == TrainPlace.HOME && gearOf(program) != profile.gear) {
                add(t("снаряжение: {0} → {1}", gearText(gearOf(program)), gearText(profile.gear)))
            }
            val accent = accentOf(program)
            if (accent != profile.accent) add(t("акцент: {0} → {1}", accent.title, profile.accent.title))
        }
        val goal = Goal.entries.firstOrNull { it.name == program.goal }
        if (goal != null && goal != profile.goal) add(t("цель: «{0}» → «{1}»", goal.short, profile.goal.short))
        val level = Experience.entries.firstOrNull { it.name == program.level }
        if (level != null && level != profile.experience) add(t("опыт: {0} → {1}", level.title.low(), profile.experience.title.low()))
        if (program.daysPerWeek != profile.daysPerWeek) {
            add(t("{0} → {1} {2} в неделю", program.daysPerWeek, profile.daysPerWeek, plural(profile.daysPerWeek, "тренировка", "тренировки", "тренировок")))
        }
        if (program.reentryWeeks == 0 && profile.trainingBreak != TrainingBreak.NONE) add(t("отмечен перерыв в тренировках"))
    }

    fun fingerprint(program: ProgramEntity, profile: UserProfile): String =
        "${program.id}:${profile.goal}:${profile.experience}:${profile.daysPerWeek}:${profile.trainingBreak}" +
            // У тех, кто ничего из этого не выбирал, прежний ответ «оставить» остаётся в силе.
            if (Setup.of(profile) == Setup()) "" else ":${profile.place}:${gearKey(profile.gear)}:${profile.accent}"
}

/** Что записывать в кардио кроме минут. */
enum class CardioField(private val ruUnit: String, val decimal: Boolean) {
    SPEED(k("км/ч"), true),
    INCLINE(k("наклон, %"), true),
    LEVEL(k("уровень"), false),
    DISTANCE(k("км"), true),
    ;

    val unit: String get() = tr(ruUnit)
}

object CardioFields {
    fun of(exerciseId: String): List<CardioField> = when (exerciseId) {
        "stationary_bike", "rowing_machine" -> listOf(CardioField.LEVEL, CardioField.DISTANCE)
        "elliptical" -> listOf(CardioField.LEVEL, CardioField.INCLINE)
        "brisk_walk" -> listOf(CardioField.SPEED, CardioField.DISTANCE)
        else -> listOf(CardioField.SPEED, CardioField.INCLINE)
    }

    fun value(set: WorkoutSetEntity, f: CardioField): Double = when (f) {
        CardioField.SPEED -> set.speedKmh
        CardioField.INCLINE -> set.incline
        CardioField.LEVEL -> set.level
        CardioField.DISTANCE -> set.distanceM / 1000.0
    }

    fun with(set: WorkoutSetEntity, f: CardioField, v: Double): WorkoutSetEntity = when (f) {
        CardioField.SPEED -> set.copy(speedKmh = v)
        CardioField.INCLINE -> set.copy(incline = v)
        CardioField.LEVEL -> set.copy(level = v)
        CardioField.DISTANCE -> set.copy(distanceM = v * 1000.0)
    }

    /** «пульс 128, макс. 151»; пусто, если пульса нет. */
    fun pulse(set: WorkoutSetEntity): String =
        if (set.hrAvg != null && set.hrMax != null) t("пульс {0}, макс. {1}", set.hrAvg, set.hrMax) else ""

    /** «5,5 км/ч, наклон 10%, пульс 128, макс. 151». Пустые значения пропускаются. */
    fun describe(set: WorkoutSetEntity, fields: List<CardioField>): String = (params(set, fields) + pulse(set)).filter { it.isNotEmpty() }.joinToString(", ")

    private fun params(set: WorkoutSetEntity, fields: List<CardioField>): List<String> = fields.mapNotNull { f ->
        val v = value(set, f)
        if (v <= 0) {
            null
        } else {
            when (f) {
                CardioField.SPEED -> t("{0} км/ч", formatKg(v))
                CardioField.INCLINE -> t("наклон {0}%", formatKg(v))
                CardioField.LEVEL -> t("уровень {0}", formatKg(v))
                CardioField.DISTANCE -> t("{0} км", formatKg(v))
            }
        }
    }
}
