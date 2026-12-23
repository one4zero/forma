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
 * @param day когда получено, если это видно по истории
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
) {
    val unlocked: Boolean get() = value >= target - 1e-9
    val fraction: Float get() = (value / target).toFloat().coerceIn(0f, 1f)
}

/** Всё, по чему считаются достижения. Дни — epochDay. */
class AchievementData(
    /** Дни завершённых тренировок, от старых к новым. */
    val workouts: List<Long>,
    val bestStreak: Int,
    val sets: List<ExerciseSetRow>,
    val exercises: Map<String, Exercise>,
    val food: List<DayKcal>,
    val water: List<DayWater>,
    val weighIns: Int,
    val profile: UserProfile,
    val targets: NutritionTargets,
    val fast: FastSettings,
    val dayOf: (Long) -> Long,
)

/** Достижения считаются по записям, а не хранятся: пропасть или разойтись с историей им негде. */
object Achievements {

    fun all(d: AchievementData): List<Achievement> = buildList {
        fun count(id: String, g: AchievementGroup, title: String, text: String, value: Int, target: Int, day: Long? = null) =
            add(Achievement(id, g, title, text, value.toDouble(), target.toDouble(), "${minOf(value, target)} из $target", day))

        val n = d.workouts.size
        fun nth(k: Int) = d.workouts.getOrNull(k - 1)
        val w = AchievementGroup.WORKOUTS
        count("w1", w, "Первая тренировка", "Начало положено", n, 1, nth(1))
        count("w10", w, "10 тренировок", "Зал становится привычкой", n, 10, nth(10))
        count("w50", w, "50 тренировок", "Полсотни раз выбрали зал", n, 50, nth(50))
        count("w100", w, "100 тренировок", "Первая сотня", n, 100, nth(100))
        count("w250", w, "250 тренировок", "Год или два настоящей работы", n, 250, nth(250))

        val s = AchievementGroup.STREAK
        count("s4", s, "4 недели по плану", "Месяц подряд без пропусков", d.bestStreak, 4)
        count("s12", s, "12 недель по плану", "Целый квартал", d.bestStreak, 12)
        count("s26", s, "26 недель по плану", "Полгода подряд", d.bestStreak, 26)

        val st = AchievementGroup.STRENGTH
        val male = d.profile.sex == Sex.MALE
        val byExercise = d.sets.groupBy({ it.set.exerciseId }, { it.set.weight to it.set.reps })
        fun ratio(id: String, exercise: String, name: String, need: Double) {
            val target = need * d.profile.weightKg
            val now = StrengthLevels.bestE1rm(byExercise[exercise].orEmpty())
            val times = formatKg(need)
            add(
                Achievement(
                    id, st, if (need == 1.0) "$name: свой вес" else "$name: $times веса тела",
                    "По расчётному максимуму, то есть на один раз", now, target,
                    "${formatKg(kotlin.math.floor(minOf(now, target)))} из ${formatKg(kotlin.math.ceil(target))} кг",
                ),
            )
        }
        ratio("bench", "barbell_bench_press", "Жим лёжа", if (male) 1.0 else 0.5)
        ratio("squat", "barbell_back_squat", "Присед", if (male) 1.5 else 1.0)
        ratio("dead", "deadlift", "Становая", if (male) 2.0 else 1.25)
        count("pull10", st, "10 подтягиваний", "За один подход", byExercise[StrengthLevels.PULL_UP]?.maxOfOrNull { it.second } ?: 0, 10)
        val advanced = byExercise.count { (id, sets) ->
            val e = d.exercises[id] ?: return@count false
            val l = StrengthLevels.standing(e, sets, d.profile.weightKg, d.profile.sex)?.level
            l != null && l >= StrengthLevel.ADVANCED
        }
        count("adv", st, "Продвинутый уровень", "Хотя бы в одном упражнении", advanced, 1)
        val tons = d.sets.sumOf { it.set.weight * it.set.reps } / 1000
        listOf(100, 500).forEach { t ->
            add(Achievement("t$t", st, "$t тонн", "Поднято за всё время", tons, t.toDouble(), "${minOf(tons.toInt(), t)} из $t т"))
        }

        val b = AchievementGroup.BODY
        val widest = d.sets.groupBy { mondayOf(d.dayOf(it.startedAt)) }.values
            .maxOfOrNull { rows -> MuscleWeek.load(rows, d.exercises).count { it.value > 0 } } ?: 0
        count("body", b, "Всё тело за неделю", "Нагрузка на $WHOLE_BODY мышц из ${MuscleWeek.shown.size} за одну неделю", widest, WHOLE_BODY)
        val cardio = d.sets.filter { d.exercises[it.set.exerciseId]?.trackType == TrackType.CARDIO }.sumOf { it.set.durationSec } / 3600
        count("cardio", b, "10 часов кардио", "За всё время", cardio, 10)
        count("weigh", b, "30 взвешиваний", "По ним и виден настоящий темп", d.weighIns, 30)

        val f = AchievementGroup.FOOD
        count("p7", f, "Неделя с белком", "Норма белка 7 дней подряд", longestRun(d.food.filter { it.protein >= d.targets.protein }.map { it.epochDay }), 7)
        count("wt7", f, "Неделя с водой", "Норма воды 7 дней подряд", longestRun(d.water.filter { it.ml >= d.targets.waterMl }.map { it.epochDay }), 7)
        count("d30", f, "30 дней дневника", "Дни, когда записана еда", d.food.size, 30)
        count("d100", f, "100 дней дневника", "Дни, когда записана еда", d.food.size, 100)

        val fasted = d.sets.filter { it.sessionFasting }.map { it.set.sessionId }.distinct().size
        if (d.fast.anyFasting || fasted > 0) {
            val g = AchievementGroup.FAST
            count("f1", g, "Тренировка в пост", "Спокойно и без рекордов", fasted, 1)
            val ramadan = d.fast.periods.filter { it.end - it.start >= 27 }.maxOfOrNull { p -> d.workouts.count { it in p } } ?: 0
            count("ram", g, "Рамадан в строю", "8 тренировок за месяц поста", ramadan, 8)
        }
    }

    /** Самая длинная цепочка дней подряд. */
    fun longestRun(days: List<Long>): Int {
        var best = 0
        var run = 0
        var prev: Long? = null
        days.distinct().sorted().forEach { day ->
            run = if (prev != null && day == prev!! + 1) run + 1 else 1
            best = maxOf(best, run)
            prev = day
        }
        return best
    }

    /** Приводящие и отводящие мало кто нагружает каждую неделю: без двух из всех — уже всё тело. */
    private const val WHOLE_BODY = 17
}
