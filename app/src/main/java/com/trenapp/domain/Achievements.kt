package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.DayWater
import com.trenapp.data.db.ExerciseSetRow
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise

enum class AchievementGroup(val title: String) {
    WORKOUTS("Тренировки"),
    STREAK("Постоянство"),
    STRENGTH("Сила"),
    BODY("Тело"),
    FOOD("Питание"),
    FAST("Пост"),
}

/**
 * @param text что нужно сделать
 * @param progress «37 из 50»
 * @param day когда получено
 * @param badge какой значок: у силовых для женщин на нём другое число
 */
data class Achievement(
    val id: String,
    val group: AchievementGroup,
    val title: String,
    val text: String,
    val value: Double,
    val target: Double,
    val progress: String,
    val day: Long? = null,
    val badge: String = id,
    /** Уже получено раньше: новая норма белка или воды его не отнимает. */
    val kept: Boolean = false,
) {
    val unlocked: Boolean get() = kept || value >= target - 1e-9
    val fraction: Float get() = if (unlocked) 1f else (value / target).toFloat().coerceIn(0f, 1f)
}

/** Всё, по чему считаются достижения. Дни — epochDay. */
class AchievementData(
    /** Дни завершённых тренировок, от старых к новым. */
    val workouts: List<Long>,
    val streak: WeekStreak,
    val sets: List<ExerciseSetRow>,
    val exercises: Map<String, Exercise>,
    val food: List<DayKcal>,
    val water: List<DayWater>,
    /** Дни, когда записан вес. */
    val weighIns: List<Long>,
    val profile: UserProfile,
    val targets: NutritionTargets,
    val fast: FastSettings,
    val dayOf: (Long) -> Long,
    /** Взвешивания: день и вес, от старых к новым. Сила сравнивается с весом тела в тот день, когда её показали. */
    val weights: List<Pair<Long, Double>> = emptyList(),
    /** Достижения, о которых уже сказали. */
    val seen: Set<String> = emptySet(),
) {
    fun weightAt(day: Long): Double =
        (weights.lastOrNull { it.first <= day } ?: weights.firstOrNull())?.second?.takeIf { it > 0 } ?: profile.weightKg
}

/** Достижения считаются по записям: разойтись с историей им негде. */
object Achievements {

    fun all(d: AchievementData): List<Achievement> = buildList {
        fun count(id: String, g: AchievementGroup, title: String, text: String, value: Int, target: Int, day: Long? = null, kept: Boolean = false) =
            add(Achievement(id, g, title, text, value.toDouble(), target.toDouble(), "${minOf(value, target)} из $target", day, kept = kept))

        val n = d.workouts.size
        fun nth(k: Int) = d.workouts.getOrNull(k - 1)
        val w = AchievementGroup.WORKOUTS
        count("w1", w, "Первая тренировка", "Начало положено", n, 1, nth(1))
        count("w10", w, "10 тренировок", "Зал становится привычкой", n, 10, nth(10))
        count("w50", w, "50 тренировок", "Полсотни раз выбрали зал", n, 50, nth(50))
        count("w100", w, "100 тренировок", "Первая сотня", n, 100, nth(100))
        count("w250", w, "250 тренировок", "Год или два настоящей работы", n, 250, nth(250))

        val s = AchievementGroup.STREAK
        fun weeks(k: Int) = d.streak.days.getOrNull(k - 1)
        count("s4", s, "4 недели по плану", "Месяц подряд без пропусков", d.streak.best, 4, weeks(4))
        count("s12", s, "12 недель по плану", "Целый квартал", d.streak.best, 12, weeks(12))
        count("s26", s, "26 недель по плану", "Полгода подряд", d.streak.best, 26, weeks(26))

        val sets = d.sets.sortedBy { it.startedAt }
        /** День первого подхода, с которого условие выполнено. */
        fun firstDay(test: (ExerciseSetRow) -> Boolean) = sets.firstOrNull(test)?.let { d.dayOf(it.startedAt) }
        /** День, когда сумма впервые дошла до [need]. */
        fun sumDay(need: Double, value: (ExerciseSetRow) -> Double): Long? {
            var sum = 0.0
            return firstDay { sum += value(it); sum >= need - 1e-9 }
        }

        val st = AchievementGroup.STRENGTH
        val male = d.profile.sex == Sex.MALE
        val byExercise = sets.groupBy({ it.set.exerciseId }, { it.set.weight to it.set.reps })
        fun ratio(id: String, exercise: String, name: String, need: Double) {
            val today = need * d.profile.weightKg
            fun e1rm(r: ExerciseSetRow) = StrengthLevels.bestE1rm(listOf(r.set.weight to r.set.reps))
            val done = sets.firstOrNull { it.set.exerciseId == exercise && e1rm(it) >= minOf(today, need * d.weightAt(d.dayOf(it.startedAt))) - 1e-9 }
            val now = done?.let(::e1rm) ?: StrengthLevels.bestE1rm(byExercise[exercise].orEmpty())
            val target = if (done == null) today else minOf(today, need * d.weightAt(d.dayOf(done.startedAt)))
            val times = formatKg(need)
            add(
                Achievement(
                    id, st, if (need == 1.0) "$name: свой вес" else "$name: $times веса тела",
                    "По расчётному максимуму, то есть на один раз", now, target,
                    "${formatKg(kotlin.math.floor(minOf(now, target)))} из ${formatKg(kotlin.math.ceil(target))} кг",
                    done?.let { d.dayOf(it.startedAt) },
                    if (male) id else "${id}_f",
                ),
            )
        }
        ratio("bench", "barbell_bench_press", "Жим лёжа", if (male) 1.0 else 0.5)
        ratio("squat", "barbell_back_squat", "Присед", if (male) 1.5 else 1.0)
        ratio("dead", "deadlift", "Становая", if (male) 2.0 else 1.25)
        count(
            "pull10", st, "10 подтягиваний", "За один подход", byExercise[StrengthLevels.PULL_UP]?.maxOfOrNull { it.second } ?: 0, 10,
            firstDay { it.set.exerciseId == StrengthLevels.PULL_UP && it.set.reps >= 10 },
        )
        val advanced = firstDay { r ->
            val weight = minOf(d.profile.weightKg, d.weightAt(d.dayOf(r.startedAt)))
            val level = d.exercises[r.set.exerciseId]
                ?.let { StrengthLevels.standing(it, listOf(r.set.weight to r.set.reps), weight, d.profile.sex)?.level }
            level != null && level >= StrengthLevel.ADVANCED
        }
        count("adv", st, "Продвинутый уровень", "Хотя бы в одном упражнении", if (advanced == null) 0 else 1, 1, advanced)
        val tons = sets.sumOf { it.set.weight * it.set.reps } / 1000
        listOf(100, 500).forEach { t ->
            add(
                Achievement(
                    "t$t", st, "$t тонн", "Поднято за всё время", tons, t.toDouble(), "${minOf(tons.toInt(), t)} из $t т",
                    sumDay(t * 1000.0) { it.set.weight * it.set.reps },
                ),
            )
        }

        val b = AchievementGroup.BODY
        fun muscles(rows: List<ExerciseSetRow>) = MuscleWeek.load(rows, d.exercises).count { it.value > 0 }
        val weeks = sets.groupBy { mondayOf(d.dayOf(it.startedAt)) }.values
        val widest = weeks.maxOfOrNull(::muscles) ?: 0
        val whole = weeks.firstOrNull { muscles(it) >= WHOLE_BODY }?.let { week ->
            week.map { d.dayOf(it.startedAt) }.distinct().first { day -> muscles(week.filter { d.dayOf(it.startedAt) <= day }) >= WHOLE_BODY }
        }
        count("body", b, "Всё тело за неделю", "Нагрузка на $WHOLE_BODY мышц из ${MuscleWeek.shown.size} за одну неделю", widest, WHOLE_BODY, whole)
        fun cardio(r: ExerciseSetRow) = if (d.exercises[r.set.exerciseId]?.trackType == TrackType.CARDIO) r.set.durationSec else 0
        count("cardio", b, "10 часов кардио", "За всё время", sets.sumOf(::cardio) / 3600, 10, sumDay(36_000.0) { cardio(it).toDouble() })
        count("weigh", b, "30 взвешиваний", "По ним и виден настоящий темп", d.weighIns.size, 30, d.weighIns.sorted().getOrNull(29))

        val f = AchievementGroup.FOOD
        val protein = d.food.filter { it.protein >= d.targets.protein }.map { it.epochDay }
        val water = d.water.filter { it.ml >= d.targets.waterMl }.map { it.epochDay }
        val written = d.food.map { it.epochDay }.sorted()
        count("p7", f, "Неделя с белком", "Норма белка 7 дней подряд", longestRun(protein), 7, runDay(protein, 7), kept = "p7" in d.seen)
        count("wt7", f, "Неделя с водой", "Норма воды 7 дней подряд", longestRun(water), 7, runDay(water, 7), kept = "wt7" in d.seen)
        count("d30", f, "30 дней дневника", "Дни, когда записана еда", written.size, 30, written.getOrNull(29))
        count("d100", f, "100 дней дневника", "Дни, когда записана еда", written.size, 100, written.getOrNull(99))

        val fasted = sets.filter { it.sessionFasting }.map { it.set.sessionId }.distinct().size
        if (d.fast.anyFasting || fasted > 0) {
            val g = AchievementGroup.FAST
            count("f1", g, "Тренировка в пост", "Спокойно и без рекордов", fasted, 1, firstDay { it.sessionFasting })
            val months = d.fast.periods.filter { it.end - it.start >= 27 }.map { p -> d.workouts.filter { it in p } }
            count("ram", g, "Рамадан в строю", "8 тренировок за месяц поста", months.maxOfOrNull { it.size } ?: 0, 8, months.mapNotNull { it.getOrNull(7) }.minOrNull())
        }
    }

    /** Самая длинная цепочка дней подряд. */
    fun longestRun(days: List<Long>): Int = runs(days).maxOfOrNull { it.second } ?: 0

    /** День, когда цепочка впервые дошла до [n] дней. */
    private fun runDay(days: List<Long>, n: Int): Long? = runs(days).firstOrNull { it.second >= n }?.first

    /** Каждый день и какой он по счёту в своей цепочке. */
    private fun runs(days: List<Long>): List<Pair<Long, Int>> = days.distinct().sorted().fold(ArrayList()) { list, day ->
        val last = list.lastOrNull()
        list.apply { add(day to if (last?.first == day - 1) last.second + 1 else 1) }
    }

    /** Приводящие и отводящие мало кто нагружает каждую неделю: без двух из всех — уже всё тело. */
    private const val WHOLE_BODY = 17
}
