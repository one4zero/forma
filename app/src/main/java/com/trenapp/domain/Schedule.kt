package com.trenapp.domain

import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.TrackType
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
    private val ru = Locale.forLanguageTag("ru")
    private val dateFormat = DateTimeFormatter.ofPattern("d MMMM", ru)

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
            diff <= 0L -> "сегодня"
            diff == 1L -> "завтра"
            diff == 2L -> "послезавтра"
            diff < 7L -> weekday(date.dayOfWeek)
            else -> "${weekday(date.dayOfWeek)}, ${date.format(dateFormat)}"
        }
    }

    /** «вчера», «3 дня назад», «12 декабря». */
    fun ago(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(date, today)
        return when {
            diff <= 0L -> "сегодня"
            diff == 1L -> "вчера"
            diff < 7L -> "$diff ${ruPlural(diff.toInt(), "день", "дня", "дней")} назад"
            else -> date.format(dateFormat)
        }
    }

    private fun weekday(d: DayOfWeek): String = when (d) {
        DayOfWeek.MONDAY -> "в понедельник"
        DayOfWeek.TUESDAY -> "во вторник"
        DayOfWeek.WEDNESDAY -> "в среду"
        DayOfWeek.THURSDAY -> "в четверг"
        DayOfWeek.FRIDAY -> "в пятницу"
        DayOfWeek.SATURDAY -> "в субботу"
        DayOfWeek.SUNDAY -> "в воскресенье"
    }
}

fun ruPlural(n: Int, one: String, few: String, many: String): String {
    val n100 = n % 100
    val n10 = n % 10
    return when {
        n100 in 11..14 -> many
        n10 == 1 -> one
        n10 in 2..4 -> few
        else -> many
    }
}

/** Сколько примерно ещё заниматься: план по оставшимся подходам, поправленный на свой темп. */
object WorkoutEstimate {
    private const val TRANSITION_MS = 60_000L

    fun setMs(track: TrackType, set: WorkoutSetEntity, repsMin: Int): Long = when (track) {
        TrackType.TIME, TrackType.CARDIO -> (if (set.durationSec > 0) set.durationSec else repsMin).toLong() * 1000
        else -> ((if (set.reps > 0) set.reps else repsMin) * 4_000L).coerceIn(25_000L, 60_000L)
    }

    private fun cycleMs(we: WorkoutExercise, set: WorkoutSetEntity): Long {
        val rest = if (we.exercise.trackType == TrackType.CARDIO) 0L else we.restSec * 1000L
        return setMs(we.exercise.trackType, set, we.repsMin) + rest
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
    fun changes(program: ProgramEntity, profile: UserProfile): List<String> = buildList {
        val goal = Goal.entries.firstOrNull { it.name == program.goal }
        if (goal != null && goal != profile.goal) add("цель: «${goal.short}» → «${profile.goal.short}»")
        val level = Experience.entries.firstOrNull { it.name == program.level }
        if (level != null && level != profile.experience) add("опыт: ${level.title.lowercase()} → ${profile.experience.title.lowercase()}")
        if (program.daysPerWeek != profile.daysPerWeek) {
            add("${program.daysPerWeek} → ${profile.daysPerWeek} ${ruPlural(profile.daysPerWeek, "тренировка", "тренировки", "тренировок")} в неделю")
        }
        if (program.reentryWeeks == 0 && profile.trainingBreak != TrainingBreak.NONE) add("отмечен перерыв в тренировках")
    }

    fun fingerprint(program: ProgramEntity, profile: UserProfile): String =
        "${program.id}:${profile.goal}:${profile.experience}:${profile.daysPerWeek}:${profile.trainingBreak}"
}

/** Что записывать в кардио кроме минут. */
enum class CardioField(val unit: String, val decimal: Boolean) {
    SPEED("км/ч", true),
    INCLINE("наклон, %", true),
    LEVEL("уровень", false),
    DISTANCE("км", true),
}

object CardioFields {
    fun of(exerciseId: String): List<CardioField> = when (exerciseId) {
        "stationary_bike", "rowing_machine" -> listOf(CardioField.LEVEL, CardioField.DISTANCE)
        "elliptical" -> listOf(CardioField.LEVEL, CardioField.INCLINE)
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
        if (set.hrAvg != null && set.hrMax != null) "пульс ${set.hrAvg}, макс. ${set.hrMax}" else ""

    /** «5,5 км/ч, наклон 10%, пульс 128, макс. 151». Пустые значения пропускаются. */
    fun describe(set: WorkoutSetEntity, fields: List<CardioField>): String = (params(set, fields) + pulse(set)).filter { it.isNotEmpty() }.joinToString(", ")

    private fun params(set: WorkoutSetEntity, fields: List<CardioField>): List<String> = fields.mapNotNull { f ->
        val v = value(set, f)
        if (v <= 0) {
            null
        } else {
            when (f) {
                CardioField.SPEED -> "${formatKg(v)} км/ч"
                CardioField.INCLINE -> "наклон ${formatKg(v)}%"
                CardioField.LEVEL -> "уровень ${formatKg(v)}"
                CardioField.DISTANCE -> "${formatKg(v)} км"
            }
        }
    }
}
