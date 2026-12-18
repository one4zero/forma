package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.model.MealType
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val shares = mapOf(
        MealType.BREAKFAST to 0.25,
        MealType.LUNCH to 0.40,
        MealType.DINNER to 0.35,
    )

    /**
     * Приём пищи съеден, если в нём набрано больше половины плана. Огурец, записанный в обед,
     * обед не закрывает: он остаётся впереди, и записанное вычитается из его доли.
     */
    fun isDone(meal: MealType, eatenKcal: Double, targetKcal: Int): Boolean =
        eatenKcal >= targetKcal * (shares[meal] ?: 0.0) * 0.6

    /** Основные приёмы пищи, которые ещё впереди: не съедены и их время не прошло. */
    fun upcoming(targetKcal: Int, eaten: Map<MealType, Double>, now: LocalTime): List<MealType> =
        shares.keys.filter { m -> !isDone(m, eaten[m] ?: 0.0, targetKcal) && now < mealEnds.getValue(m) }

    /**
     * Сколько оставить на приём [meal] из остатка [left]: остаток вместе с уже записанным
     * в приёмах [meals] делится по их долям, затем вычитается записанное в самом [meal].
     */
    fun share(meal: MealType, meals: Collection<MealType>, left: Double, eaten: Map<MealType, Double>): Double {
        val sum = meals.sumOf { shares[it] ?: 0.0 }
        if (sum <= 0) return left.coerceAtLeast(0.0)
        val pool = left.coerceAtLeast(0.0) + meals.sumOf { eaten[it] ?: 0.0 }
        return (pool * (shares[meal] ?: 0.0) / sum - (eaten[meal] ?: 0.0)).coerceAtLeast(0.0)
    }

    /** До какого времени приём пищи ещё «впереди». */
    val mealEnds = mapOf(
        MealType.BREAKFAST to LocalTime.of(11, 0),
        MealType.LUNCH to LocalTime.of(16, 0),
        MealType.DINNER to LocalTime.of(22, 0),
    )

    private val accusative = mapOf(
        MealType.BREAKFAST to "завтрак",
        MealType.LUNCH to "обед",
        MealType.DINNER to "ужин",
    )

    private const val PROTEIN_FOODS = "курица, рыба, творог, яйца или греческий йогурт"

    fun hints(
        targets: NutritionTargets,
        goal: Goal,
        meals: Map<MealType, MealIntake>,
        yesterday: MealIntake?,
        waterMl: Int,
        now: LocalTime,
        fiber: Double? = null,
    ): List<CoachHint> = buildList {
        nextMeal(targets, meals, now)?.let { add(it) }
        val breakfastDone = isDone(MealType.BREAKFAST, meals[MealType.BREAKFAST]?.kcal ?: 0.0, targets.kcal)
        yesterday?.let { y -> yesterdayHint(targets, goal, y, now, breakfastDone)?.let { add(it) } }
        waterHint(targets.waterMl, waterMl, now)?.let { add(it) }
        fiber?.let { f -> fiberHint(targets.fiber, f, now)?.let { add(it) } }
    }

    /**
     * Клетчатки мало к вечеру: меньше половины нормы после 17:00. Утром и днём не тревожим:
     * большая часть овощей обычно приходится на обед и ужин.
     */
    fun fiberHint(target: Int, fiber: Double, now: LocalTime): CoachHint? {
        if (now < LocalTime.of(17, 0) || now >= LocalTime.of(22, 30)) return null
        if (fiber >= target * 0.5) return null
        return CoachHint(
            "Клетчатки пока ${fiber.roundToInt()} из $target г",
            "Добавьте к ужину овощи (капуста, брокколи, морковь), ягоды или гречку. Хватит и 300 г овощей.",
            kind = CoachKind.FIBER,
        )
    }

    fun nextMeal(targets: NutritionTargets, meals: Map<MealType, MealIntake>, now: LocalTime): CoachHint? {
        val eatenKcal = meals.values.sumOf { it.kcal }
        val eatenProtein = meals.values.sumOf { it.protein }
        val leftKcal = (targets.kcal - eatenKcal).roundToInt()
        val leftProtein = (targets.protein - eatenProtein).roundToInt()

        val kcalByMeal = meals.mapValues { it.value.kcal }
        val proteinByMeal = meals.mapValues { it.value.protein }
        val upcoming = upcoming(targets.kcal, kcalByMeal, now)

        // Какой из уже съеденных приёмов заметно больше плана: объясняем, почему дальше легче.
        val overMeal = shares.keys.mapNotNull { m ->
            val eaten = meals[m]?.kcal ?: return@mapNotNull null
            val plan = targets.kcal * shares.getValue(m)
            val over = eaten - plan
            if (over > plan * 0.25 && over > 150) Triple(m, eaten.roundToInt(), over.roundToInt()) else null
        }.maxByOrNull { it.third }
        val overNote = overMeal?.let { (m, eaten, over) ->
            "${m.title} вышел на $eaten ккал, это на $over больше плана, поэтому дальше чуть легче. "
        }.orEmpty()

        if (leftKcal <= 0) {
            return CoachHint(
                if (leftKcal < -50) "Норма на сегодня уже съедена, плюс ${-leftKcal} ккал" else "Норма на сегодня съедена",
                overNote + "Если захочется есть, выбирайте овощи и белок: $PROTEIN_FOODS. " +
                    "Завтра просто держитесь нормы, урезать её не нужно.",
            )
        }
        if (upcoming.isEmpty()) {
            if (now >= mealEnds.getValue(MealType.DINNER)) return null
            return CoachHint(
                "Осталось $leftKcal ккал на сегодня",
                overNote + if (leftProtein > 15) {
                    "Белка не хватает $leftProtein г: подойдёт перекус, например $PROTEIN_FOODS."
                } else {
                    "Белок почти добран. Можно лёгкий перекус или оставить как есть."
                },
            )
        }
        val next = upcoming.first()
        val kcal = round10(share(next, upcoming, leftKcal.toDouble(), kcalByMeal))
        val protein = share(next, upcoming, leftProtein.toDouble(), proteinByMeal).roundToInt()
        val rest = if (upcoming.size > 1) {
            val others = upcoming.drop(1).joinToString(" и ") { accusative.getValue(it) }
            " Остальное — на $others."
        } else {
            " Так к вечеру выйдет ровно норма."
        }
        return CoachHint(
            "На ${accusative.getValue(next)} — около $kcal ккал",
            overNote + (if (protein > 0) "В том числе $protein г белка. " else "") + rest.trim(),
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
    ): CoachHint? {
        if (y.kcal <= 0) return null
        val delta = (y.kcal - targets.kcal).roundToInt()
        val lowProtein = y.protein < targets.protein * 0.8
        return when {
            delta > targets.kcal * 0.10 -> CoachHint(
                "Вчера плюс $delta ккал",
                "Голодать сегодня не нужно: уложитесь в норму, можно на 100–200 ккал меньше. " +
                    "Один перебор результат не портит, вредят только регулярные.",
                kind = CoachKind.YESTERDAY,
            )
            -delta > targets.kcal * 0.20 -> CoachHint(
                "Вчера минус ${abs(delta)} ккал",
                if (goal == Goal.MUSCLE_GAIN || goal == Goal.STRENGTH) {
                    "Для набора это слишком мало: мышцам не из чего расти. Сегодня доешьте норму полностью."
                } else {
                    "Слишком большой дефицит мешает мышцам и сну, а потом тянет сорваться. Сегодня ешьте по норме."
                },
                kind = CoachKind.YESTERDAY,
            )
            lowProtein -> CoachHint(
                "Вчера белка ${y.protein.roundToInt()} из ${targets.protein} г",
                if (breakfastDone || (now != null && now >= mealEnds.getValue(MealType.BREAKFAST))) {
                    "Сегодня держите порцию белка в каждом приёме пищи: $PROTEIN_FOODS."
                } else {
                    "Сегодня начните с белка на завтрак: яйца, творог или греческий йогурт. Так норму добрать проще."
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
        return CoachHint(
            "Воды пока $water из $target мл",
            "До вечера ещё около $left мл: примерно ${round10(left.toDouble() / hoursLeft)} мл в час.",
            kind = CoachKind.WATER,
        )
    }

    private fun round10(v: Double): Int = (v / 10).roundToInt() * 10
    private fun round10(v: Int): Int = round10(v.toDouble())
}
