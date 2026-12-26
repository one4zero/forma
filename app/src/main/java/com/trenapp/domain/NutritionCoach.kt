package com.trenapp.domain

import com.trenapp.i18n.t
import com.trenapp.data.model.Goal
import com.trenapp.data.model.MealType
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Расписание приёмов пищи на день: обычное или в пост. В пост завтрак становится сухуром,
 * ужин — ифтаром, перекус — поздним ужином; обед не планируется, а между ифтаром и поздним ужином
 * можно записать перекус ([MealType.FAST_SNACK]).
 */
data class MealPlan(
    val shares: Map<MealType, Double>,
    val ends: Map<MealType, LocalTime>,
    val accusative: Map<MealType, String>,
    val titles: Map<MealType, String> = emptyMap(),
    val fast: FastTimes? = null,
    val fasting: Boolean = false,
) {
    fun title(m: MealType): String = titles[m] ?: m.title

    /** Приёмы, в которые пишут еду в этот день, по порядку дня. */
    val meals: List<MealType> = if (fasting) {
        listOf(MealType.BREAKFAST, MealType.DINNER, MealType.FAST_SNACK, MealType.SNACK)
    } else {
        listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)
    }

    /**
     * В каком приёме этого дня стоит запись с именем приёма из базы. Когда пост с дня сняли, перекус
     * после ифтара становится обычным перекусом.
     */
    fun slot(stored: String): MealType {
        val m = MealType.entries.firstOrNull { it.name == stored } ?: return MealType.SNACK
        return if (m == MealType.FAST_SNACK && !fasting) MealType.SNACK else m
    }

    /** Приём пищи, чьё время сейчас: до конца сухура — сухур, потом ифтар. null — время всех приёмов вышло. */
    fun current(now: LocalTime): MealType? =
        MealType.entries.firstOrNull { m -> m in shares && ends[m]?.let { now < it } == true }

    companion object {
        val NORMAL: MealPlan get() = MealPlan(
            shares = mapOf(MealType.BREAKFAST to 0.25, MealType.LUNCH to 0.40, MealType.DINNER to 0.35),
            ends = mapOf(
                MealType.BREAKFAST to LocalTime.of(11, 0),
                MealType.LUNCH to LocalTime.of(16, 0),
                MealType.DINNER to LocalTime.of(22, 0),
            ),
            accusative = mapOf(MealType.BREAKFAST to t("завтрак"), MealType.LUNCH to t("обед"), MealType.DINNER to t("ужин")),
        )

        /** День поста; [t] — время сухура и ифтара, null — город не выбран. */
        fun fasting(t: FastTimes?): MealPlan {
            val suhoorEnd = t?.suhoorEnd ?: LocalTime.of(5, 0)
            val iftar = t?.iftar ?: LocalTime.of(18, 0)
            val iftarEnd = if (iftar.isAfter(LocalTime.of(21, 30))) LocalTime.of(23, 59) else iftar.plusHours(2)
            return MealPlan(
                shares = mapOf(MealType.BREAKFAST to 0.35, MealType.DINNER to 0.45, MealType.SNACK to 0.20),
                ends = mapOf(
                    MealType.BREAKFAST to suhoorEnd,
                    MealType.DINNER to iftarEnd,
                    MealType.SNACK to LocalTime.of(23, 59),
                ),
                accusative = mapOf(
                    MealType.BREAKFAST to t("сухур"),
                    MealType.DINNER to t("ифтар"),
                    MealType.FAST_SNACK to t("перекус"),
                    MealType.SNACK to t("поздний ужин"),
                ),
                titles = mapOf(MealType.BREAKFAST to t("Сухур"), MealType.DINNER to t("Ифтар"), MealType.SNACK to t("Поздний ужин")),
                fast = t,
                fasting = true,
            )
        }
    }
}

/** Съедено за приём пищи. */
data class MealIntake(val kcal: Double, val protein: Double)

enum class CoachKind { MEAL, YESTERDAY, WATER, FIBER }

data class CoachHint(val title: String, val text: String, val kind: CoachKind = CoachKind.MEAL)

/**
 * Подсказки по питанию на сегодня: сколько оставить на следующий приём пищи с учётом
 * уже съеденного, что учесть после вчерашнего дня и не отстаёт ли вода.
 * Правило для вчерашнего перебора: не голодать, а уложиться в норму, максимум минус 200 ккал.
 */
object NutritionCoach {

    /** Доля дневной нормы на каждый приём пищи. Перекус не планируется, но учитывается в съеденном. */
    val shares = MealPlan.NORMAL.shares

    /**
     * Приём пищи съеден, если в нём набрано больше половины плана. Огурец, записанный в обед,
     * обед не закрывает: он остаётся впереди, и записанное вычитается из его доли.
     */
    fun isDone(meal: MealType, eatenKcal: Double, targetKcal: Int, plan: MealPlan = MealPlan.NORMAL): Boolean =
        eatenKcal >= targetKcal * (plan.shares[meal] ?: 0.0) * 0.6

    /** Основные приёмы пищи, которые ещё впереди: не съедены и их время не прошло. */
    fun upcoming(targetKcal: Int, eaten: Map<MealType, Double>, now: LocalTime, plan: MealPlan = MealPlan.NORMAL): List<MealType> =
        plan.shares.keys.filter { m -> !isDone(m, eaten[m] ?: 0.0, targetKcal, plan) && now < plan.ends.getValue(m) }

    /**
     * Сколько оставить на приём [meal] из остатка [left]: остаток вместе с уже записанным
     * в приёмах [meals] делится по их долям, затем вычитается записанное в самом [meal].
     */
    fun share(
        meal: MealType,
        meals: Collection<MealType>,
        left: Double,
        eaten: Map<MealType, Double>,
        plan: MealPlan = MealPlan.NORMAL,
    ): Double {
        val sum = meals.sumOf { plan.shares[it] ?: 0.0 }
        if (sum <= 0) return left.coerceAtLeast(0.0)
        val pool = left.coerceAtLeast(0.0) + meals.sumOf { eaten[it] ?: 0.0 }
        return (pool * (plan.shares[meal] ?: 0.0) / sum - (eaten[meal] ?: 0.0)).coerceAtLeast(0.0)
    }

    /** До какого времени приём пищи ещё «впереди». */
    val mealEnds = MealPlan.NORMAL.ends

    private val PROTEIN_FOODS: String get() = t("курица, рыба, творог, яйца или греческий йогурт")

    fun hints(
        targets: NutritionTargets,
        goal: Goal,
        meals: Map<MealType, MealIntake>,
        yesterday: MealIntake?,
        waterMl: Int,
        now: LocalTime,
        fiber: Double? = null,
        plan: MealPlan = MealPlan.NORMAL,
    ): List<CoachHint> = buildList {
        nextMeal(targets, meals, now, plan)?.let { add(it) }
        val breakfastDone = isDone(MealType.BREAKFAST, meals[MealType.BREAKFAST]?.kcal ?: 0.0, targets.kcal, plan)
        yesterday?.let { y -> yesterdayHint(targets, goal, y, now, breakfastDone, plan)?.let { add(it) } }
        if (plan.fasting) {
            fastWaterHint(targets.waterMl, waterMl, now, plan.fast)?.let { add(it) }
        } else {
            waterHint(targets.waterMl, waterMl, now)?.let { add(it) }
        }
        fiber?.let { f -> fiberHint(targets.fiber, f, now, plan)?.let { add(it) } }
    }

    /**
     * Вода в пост: пить можно только с ифтара до сухура, поэтому норма делится на эти часы.
     * В часы поста подсказки нет.
     */
    fun fastWaterHint(target: Int, water: Int, now: LocalTime, fast: FastTimes?): CoachHint? {
        val t = fast ?: return null
        // До сухура счётчик нового дня ещё пустой, а выпитое с ифтара записано во вчера: «осталось всё» было бы неправдой.
        if (now < t.suhoorEnd || t.isFastingHours(now)) return null
        val left = target - water
        val plan = FastingAdvice.waterPlan(left, now, t.suhoorEnd) ?: return null
        return CoachHint(t("Воды пока {0} из {1} мл", water, target), "$plan.", kind = CoachKind.WATER)
    }

    /**
     * Клетчатки мало к вечеру: меньше половины нормы после 17:00. Утром и днём не тревожим:
     * большая часть овощей обычно приходится на обед и ужин.
     */
    fun fiberHint(target: Int, fiber: Double, now: LocalTime, plan: MealPlan = MealPlan.NORMAL): CoachHint? {
        val from = if (plan.fasting) plan.fast?.iftar ?: LocalTime.of(18, 0) else LocalTime.of(17, 0)
        if (now < from || now >= LocalTime.of(22, 30)) return null
        if (fiber >= target * 0.5) return null
        return CoachHint(
            t("Клетчатки пока {0} из {1} г", fiber.roundToInt(), target),
            (if (plan.fasting) t("Добавьте к ифтару") else t("Добавьте к ужину")) +
                t(" овощи (капуста, брокколи, морковь), ягоды или гречку. Хватит и 300 г овощей."),
            kind = CoachKind.FIBER,
        )
    }

    fun nextMeal(
        targets: NutritionTargets,
        meals: Map<MealType, MealIntake>,
        now: LocalTime,
        plan: MealPlan = MealPlan.NORMAL,
    ): CoachHint? {
        val accusative = plan.accusative
        val mealEnds = plan.ends
        val eatenKcal = meals.values.sumOf { it.kcal }
        val eatenProtein = meals.values.sumOf { it.protein }
        val leftKcal = (targets.kcal - eatenKcal).roundToInt()
        val leftProtein = (targets.protein - eatenProtein).roundToInt()

        val kcalByMeal = meals.mapValues { it.value.kcal }
        val proteinByMeal = meals.mapValues { it.value.protein }
        val upcoming = upcoming(targets.kcal, kcalByMeal, now, plan)

        // Какой из уже съеденных приёмов заметно больше плана: объясняем, почему дальше легче.
        val overMeal = plan.shares.keys.mapNotNull { m ->
            val eaten = meals[m]?.kcal ?: return@mapNotNull null
            val planned = targets.kcal * plan.shares.getValue(m)
            val over = eaten - planned
            if (over > planned * 0.25 && over > 150) Triple(m, eaten.roundToInt(), over.roundToInt()) else null
        }.maxByOrNull { it.third }
        val overNote = overMeal?.let { (m, eaten, over) ->
            t("{0} вышел на {1} ккал, это на {2} больше плана, поэтому дальше чуть легче. ", plan.title(m), eaten, over)
        }.orEmpty()

        if (leftKcal <= 0) {
            return CoachHint(
                if (leftKcal < -50) t("Норма на сегодня уже съедена, плюс {0} ккал", -leftKcal) else t("Норма на сегодня съедена"),
                overNote + t("Если захочется есть, выбирайте овощи и белок: {0}. " +
                    "Завтра просто держитесь нормы, урезать её не нужно.", PROTEIN_FOODS),
            )
        }
        if (upcoming.isEmpty()) {
            if (now >= mealEnds.getValue(MealType.DINNER)) return null
            // В часы поста перекусов не советуем.
            if (plan.fast?.isFastingHours(now) == true) return null
            return CoachHint(
                t("Осталось {0} ккал на сегодня", leftKcal),
                overNote + if (leftProtein > 15) {
                    t("Белка не хватает {0} г: подойдёт перекус, например {1}.", leftProtein, PROTEIN_FOODS)
                } else {
                    t("Белок почти добран. Можно лёгкий перекус или оставить как есть.")
                },
            )
        }
        val next = upcoming.first()
        val kcal = round10(share(next, upcoming, leftKcal.toDouble(), kcalByMeal, plan))
        val protein = share(next, upcoming, leftProtein.toDouble(), proteinByMeal, plan).roundToInt()
        val rest = if (upcoming.size > 1) {
            val others = upcoming.drop(1).joinToString(t(" и ")) { accusative.getValue(it) }
            t(" Остальное — на {0}.", others)
        } else {
            t(" Так к вечеру выйдет ровно норма.")
        }
        return CoachHint(
            t("На {0} — около {1} ккал", accusative.getValue(next), kcal),
            overNote + (if (protein > 0) t("В том числе {0} г белка. ", protein) else "") + rest.trim(),
        )
    }

    /**
     * @param now сейчас; null — без привязки ко времени (утренний совет)
     * @param breakfastDone завтрак уже съеден: совет «начните с завтрака» больше не к месту
     */
    fun yesterdayHint(
        targets: NutritionTargets,
        goal: Goal,
        y: MealIntake,
        now: LocalTime? = null,
        breakfastDone: Boolean = false,
        plan: MealPlan = MealPlan.NORMAL,
    ): CoachHint? {
        if (y.kcal <= 0) return null
        val delta = (y.kcal - targets.kcal).roundToInt()
        val lowProtein = y.protein < targets.protein * 0.8
        return when {
            delta > targets.kcal * 0.10 -> CoachHint(
                t("Вчера плюс {0} ккал", delta),
                t("Голодать сегодня не нужно: уложитесь в норму, можно на 100–200 ккал меньше. " +
                    "Один перебор результат не портит, вредят только регулярные."),
                kind = CoachKind.YESTERDAY,
            )
            -delta > targets.kcal * 0.20 -> CoachHint(
                t("Вчера минус {0} ккал", abs(delta)),
                if (goal == Goal.MUSCLE_GAIN || goal == Goal.STRENGTH) {
                    t("Для набора это слишком мало: мышцам не из чего расти. Сегодня доешьте норму полностью.")
                } else {
                    t("Слишком большой дефицит мешает мышцам и сну, а потом тянет сорваться. Сегодня ешьте по норме.")
                },
                kind = CoachKind.YESTERDAY,
            )
            lowProtein -> CoachHint(
                t("Вчера белка {0} из {1} г", y.protein.roundToInt(), targets.protein),
                if (breakfastDone || (now != null && now >= plan.ends.getValue(MealType.BREAKFAST))) {
                    t("Сегодня держите порцию белка в каждом приёме пищи: {0}.", PROTEIN_FOODS)
                } else if (plan.fasting) {
                    t("На сухур возьмите белок: яйца, творог или греческий йогурт. Он дольше держит сытость в пост.")
                } else {
                    t("Сегодня начните с белка на завтрак: яйца, творог или греческий йогурт. Так норму добрать проще.")
                },
                kind = CoachKind.YESTERDAY,
            )
            else -> null
        }
    }

    fun waterHint(target: Int, water: Int, now: LocalTime): CoachHint? {
        if (now < LocalTime.of(13, 0) || now >= LocalTime.of(22, 0)) return null
        // Ожидаемая доля к этому часу: равномерно с 8 до 22.
        val expected = ((now.hour + now.minute / 60.0 - 8) / 14.0).coerceIn(0.0, 1.0)
        if (water >= target * expected * 0.6) return null
        val left = (target - water).coerceAtLeast(0)
        val hoursLeft = (22 - now.hour).coerceAtLeast(1)
        val pace = round10(left.toDouble() / hoursLeft)
        return CoachHint(
            t("Воды пока {0} из {1} мл", water, target),
            if (pace <= MAX_PACE) {
                t("До вечера ещё около {0} мл: примерно {1} мл в час.", left, pace)
            } else {
                t("Пейте по стакану раз в полчаса. Догонять всю норму за вечер не нужно.")
            },
            kind = CoachKind.WATER,
        )
    }

    /** Больше воды в час не советуем, мл. */
    private const val MAX_PACE = 500

    private fun round10(v: Double): Int = (v / 10).roundToInt() * 10
    private fun round10(v: Int): Int = round10(v.toDouble())
}
