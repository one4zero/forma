package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.model.MealType
import java.time.LocalTime
import kotlin.math.floor
import kotlin.math.roundToInt

/** Что продукт даёт в тарелке. */
enum class FoodRole(private val ruTitle: String) {
    PROTEIN(k("Добрать белок")),
    CARB(k("Углеводы для энергии")),
    VEG(k("Овощи и фрукты")),
    FAT(k("Полезные жиры")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Сколько осталось съесть сегодня до нормы. Отрицательное — уже перебор. */
data class Remaining(val kcal: Double, val protein: Double, val fat: Double, val carbs: Double)

/** Продукт в совете: сколько граммов и что это даст. */
data class FoodPick(
    val food: FoodEntity,
    val role: FoodRole,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
) {
    /** «2 шт» для штучных продуктов, иначе пусто. */
    val pieces: String
        get() {
            val sg = food.servingGrams
            if (sg <= 0 || !FoodAdvisor.isPieceUnit(food.ruServingName)) return ""
            val n = grams / sg
            return if (kotlin.math.abs(n - n.roundToInt()) < 0.01) tr("${n.roundToInt()} ${FoodAdvisor.unitOf(food.ruServingName)}") else ""
        }
}

/** Тарелка на приём пищи: белок, гарнир, овощи и, если остались жиры, что-то жирное. */
data class MealIdea(val meal: MealType, val items: List<FoodPick>) {
    val kcal: Double get() = items.sumOf { it.kcal }
    val protein: Double get() = items.sumOf { it.protein }
    val fat: Double get() = items.sumOf { it.fat }
    val carbs: Double get() = items.sumOf { it.carbs }
}

data class FoodAdvice(
    val remaining: Remaining,
    /** Для какого приёма пищи советы. */
    val meal: MealType,
    /** Сколько калорий оставить на этот приём. */
    val mealKcal: Int,
    /** Короткие выводы: чего не хватает сильнее всего, что ограничить. */
    val notes: List<String>,
    /** Готовые тарелки, лучшая первой. Пусто, если норма уже набрана. */
    val ideas: List<MealIdea>,
    /** Отдельные продукты по ролям: что можно добавить по одному. */
    val singles: Map<FoodRole, List<FoodPick>>,
)

/**
 * Советует, что съесть дальше, исходя из уже съеденного за день: сколько калорий, белков,
 * жиров и углеводов осталось до нормы. Сначала предлагает продукты, которые человек
 * уже ест, затем обычные продукты из базы. Сладкое, соусы, фастфуд и напитки не советует.
 */
object FoodAdvisor {

    /**
     * Роль продукта из встроенной базы и его порция. Продукты одной группы — разные
     * формы одного и того же (гречка сухая и варёная): в совет попадает та, что человек
     * записывает чаще, или первая.
     */
    private data class Spec(val group: String, val role: FoodRole, val minG: Double, val maxG: Double, val breakfast: Boolean = false)

    private val specs: Map<String, Spec> = buildMap {
        fun add(keys: List<String>, s: Spec) = keys.forEach { put(it, s) }
        // Белок
        add(listOf("chicken_breast_boiled", "chicken_breast_raw", "chicken_breast_grilled"), Spec("chicken", FoodRole.PROTEIN, 100.0, 250.0))
        add(listOf("turkey_breast_raw"), Spec("turkey", FoodRole.PROTEIN, 100.0, 250.0))
        add(listOf("beef_lean_raw"), Spec("beef", FoodRole.PROTEIN, 100.0, 220.0))
        add(listOf("cod_raw", "pollock_raw", "hake_raw"), Spec("whitefish", FoodRole.PROTEIN, 120.0, 300.0))
        add(listOf("tuna_canned"), Spec("tuna", FoodRole.PROTEIN, 65.0, 185.0))
        add(listOf("shrimp_boiled"), Spec("shrimp", FoodRole.PROTEIN, 100.0, 250.0))
        add(listOf("salmon_raw", "mackerel_raw"), Spec("salmon", FoodRole.PROTEIN, 100.0, 200.0))
        add(listOf("egg"), Spec("egg", FoodRole.PROTEIN, 55.0, 220.0, breakfast = true))
        add(listOf("cottage_5", "cottage_0", "cottage_9"), Spec("cottage", FoodRole.PROTEIN, 100.0, 250.0, breakfast = true))
        add(listOf("greek_yogurt_2"), Spec("yogurt", FoodRole.PROTEIN, 140.0, 300.0, breakfast = true))
        add(listOf("whey_water", "whey", "whey_milk"), Spec("shake", FoodRole.PROTEIN, 30.0, 280.0, breakfast = true))
        // Углеводы
        add(listOf("buckwheat_dry", "buckwheat_boiled"), Spec("buckwheat", FoodRole.CARB, 40.0, 100.0))
        add(listOf("rice_dry", "rice_boiled"), Spec("rice", FoodRole.CARB, 40.0, 100.0))
        add(listOf("oats_dry", "oatmeal_water"), Spec("oats", FoodRole.CARB, 40.0, 90.0, breakfast = true))
        add(listOf("pasta_dry", "pasta_boiled"), Spec("pasta", FoodRole.CARB, 50.0, 100.0))
        add(listOf("bulgur_dry"), Spec("bulgur", FoodRole.CARB, 40.0, 100.0))
        add(listOf("potato_boiled", "potato_raw"), Spec("potato", FoodRole.CARB, 150.0, 350.0))
        add(listOf("bread_whole", "bread_rye"), Spec("bread", FoodRole.CARB, 30.0, 90.0, breakfast = true))
        add(listOf("lentils_dry"), Spec("lentils", FoodRole.CARB, 40.0, 90.0))
        // Овощи и фрукты
        add(listOf("cucumber"), Spec("cucumber", FoodRole.VEG, 120.0, 240.0))
        add(listOf("tomato"), Spec("tomato", FoodRole.VEG, 120.0, 240.0))
        add(listOf("veg_mix_frozen"), Spec("vegmix", FoodRole.VEG, 150.0, 250.0))
        add(listOf("broccoli"), Spec("broccoli", FoodRole.VEG, 150.0, 250.0))
        add(listOf("cabbage"), Spec("cabbage", FoodRole.VEG, 150.0, 250.0))
        add(listOf("bell_pepper"), Spec("pepper", FoodRole.VEG, 150.0, 300.0))
        add(listOf("zucchini"), Spec("zucchini", FoodRole.VEG, 150.0, 250.0))
        add(listOf("carrot"), Spec("carrot", FoodRole.VEG, 80.0, 160.0))
        add(listOf("apple"), Spec("apple", FoodRole.VEG, 180.0, 180.0, breakfast = true))
        add(listOf("banana"), Spec("banana", FoodRole.VEG, 120.0, 120.0, breakfast = true))
        add(listOf("orange", "tangerine"), Spec("citrus", FoodRole.VEG, 140.0, 180.0, breakfast = true))
        add(listOf("berries_frozen", "blueberries"), Spec("berries", FoodRole.VEG, 100.0, 200.0, breakfast = true))
        // Жиры: к обеду и ужину — масло в салат, к завтраку — орехи
        add(listOf("olive_oil"), Spec("oil", FoodRole.FAT, 5.0, 13.0))
        add(listOf("almonds", "walnuts", "cashew", "peanuts"), Spec("nuts", FoodRole.FAT, 15.0, 30.0, breakfast = true))
        add(listOf("avocado"), Spec("avocado", FoodRole.FAT, 70.0, 140.0))
        add(listOf("peanut_butter"), Spec("pbutter", FoodRole.FAT, 16.0, 32.0, breakfast = true))
        add(listOf("cheese_hard"), Spec("cheese", FoodRole.FAT, 20.0, 40.0, breakfast = true))
    }

    private val cookedKeys = setOf("buckwheat_boiled", "rice_boiled", "oatmeal_water", "pasta_boiled")

    /** Порядок групп в списке — от самых обычных к редким: при прочих равных обычное выше. */
    private val groupRank: Map<String, Double> by lazy {
        val groups = specs.values.map { it.group }.distinct()
        groups.withIndex().associate { (i, g) -> g to 0.25 * (1 - i.toDouble() / groups.size) }
    }

    /** Группы, которые советуем только тем, кто их уже записывал: протеин есть не у всех. */
    private val onlyFamiliar = setOf("shake")

    private data class Candidate(val food: FoodEntity, val spec: Spec, val times: Int)

    fun remaining(t: NutritionTargets, kcal: Double, protein: Double, fat: Double, carbs: Double) =
        Remaining(t.kcal - kcal, t.protein - protein, t.fat - fat, t.carbs - carbs)

    /** Сколько записано в приёме пищи. */
    data class Eaten(val kcal: Double = 0.0, val protein: Double = 0.0, val fat: Double = 0.0, val carbs: Double = 0.0)

    /**
     * @param foods все продукты базы
     * @param uses сколько раз за последние недели записывали каждый продукт (по id)
     * @param eaten сколько уже записано в каждом приёме пищи сегодня
     * @param eatenFoodIds что уже ели сегодня: повторы чуть реже
     * @param meal для какого приёма; null — следующий по времени
     */
    fun advise(
        targets: NutritionTargets,
        left: Remaining,
        foods: List<FoodEntity>,
        uses: Map<Long, Int>,
        eaten: Map<MealType, Eaten>,
        eatenFoodIds: Set<Long>,
        now: LocalTime,
        meal: MealType? = null,
        plan: MealPlan = MealPlan.NORMAL,
    ): FoodAdvice {
        val kcalByMeal = eaten.mapValues { it.value.kcal }
        val upcoming = NutritionCoach.upcoming(targets.kcal, kcalByMeal, now, plan)
        val target = meal ?: upcoming.firstOrNull() ?: MealType.SNACK
        val need = if (target !in plan.shares) {
            val kcal = minOf(left.kcal.coerceAtLeast(0.0), maxOf(250.0, targets.kcal * 0.15), 600.0)
            val k = if (left.kcal > 0) kcal / left.kcal else 0.0
            Remaining(kcal, left.protein.coerceAtLeast(0.0) * maxOf(k, 0.5), left.fat.coerceAtLeast(0.0) * k, left.carbs.coerceAtLeast(0.0) * k)
        } else {
            // Остаток делится между этим приёмом и другими, что ещё впереди.
            val meals = (upcoming + target).distinct()
            fun part(left: Double, get: (Eaten) -> Double) =
                NutritionCoach.share(target, meals, left, eaten.mapValues { get(it.value) }, plan)
            Remaining(
                kcal = part(left.kcal) { it.kcal },
                protein = part(left.protein) { it.protein }.coerceAtLeast(minOf(left.protein.coerceAtLeast(0.0), 20.0)),
                fat = part(left.fat) { it.fat },
                carbs = part(left.carbs) { it.carbs },
            )
        }
        val budget = need.kcal
        val candidates = candidates(foods, uses)
        val breakfastish = target == MealType.BREAKFAST || target == MealType.SNACK || target == MealType.FAST_SNACK

        val notes = notes(targets, left)
        val ideas = if (budget >= 120) plates(target, need, left, candidates, eatenFoodIds, breakfastish) else emptyList()
        val singles = FoodRole.entries.associateWith { role ->
            singles(role, need, left, candidates, eatenFoodIds, breakfastish)
        }.filterValues { it.isNotEmpty() }
        return FoodAdvice(left, target, budget.roundToInt(), notes, ideas, singles)
    }

    private fun candidates(foods: List<FoodEntity>, uses: Map<Long, Int>): List<Candidate> {
        val known = foods.mapNotNull { f ->
            val key = f.seedKey ?: return@mapNotNull null
            val base = specs[key] ?: return@mapNotNull null
            // Порции круп указаны сухими: варёные весят примерно в 2,5 раза больше.
            val spec = if (key in cookedKeys) base.copy(minG = base.minG * 2.5, maxG = base.maxG * 2.5) else base
            Candidate(f, spec, uses[f.id] ?: 0)
        }
        // Из каждой группы одна форма: привычная или первая по списку.
        val order = specs.keys.withIndex().associate { it.value to it.index }
        val perGroup = known.groupBy { it.spec.group }.mapNotNull { (group, list) ->
            val best = list.maxWithOrNull(compareBy<Candidate> { it.times }.thenBy { -(order[it.food.seedKey] ?: 99) })
                ?: return@mapNotNull null
            if (group in onlyFamiliar && list.none { it.times > 0 }) null else best
        }
        // Свои продукты человека — только те, что он ест: роль по составу.
        val own = foods.filter { it.isCustom && !it.isRecipe && (uses[it.id] ?: 0) > 0 && it.waterPer100 <= 0 && it.kcal > 0 }
            .mapNotNull { f ->
                val role = roleByMacros(f) ?: return@mapNotNull null
                val (min, max) = when (role) {
                    FoodRole.PROTEIN -> 80.0 to 250.0
                    FoodRole.CARB -> 40.0 to 250.0
                    FoodRole.VEG -> 100.0 to 250.0
                    FoodRole.FAT -> 10.0 to 30.0
                }
                Candidate(f, Spec("own${f.id}", role, min, max, breakfast = true), uses[f.id] ?: 0)
            }
        return perGroup + own
    }

    /** Роль своего продукта по доле калорий из белка, жиров и углеводов. */
    fun roleByMacros(f: FoodEntity): FoodRole? {
        if (f.kcal <= 0) return null
        val p = f.protein * 4 / f.kcal
        val fat = f.fat * 9 / f.kcal
        val c = f.carbs * 4 / f.kcal
        return when {
            p >= 0.4 -> FoodRole.PROTEIN
            fat >= 0.6 -> FoodRole.FAT
            f.kcal <= 60 && c >= 0.5 -> FoodRole.VEG
            c >= 0.6 && fat < 0.25 -> FoodRole.CARB
            else -> null
        }
    }

    private fun notes(t: NutritionTargets, left: Remaining): List<String> = buildList {
        if (left.kcal <= 50) {
            add(
                if (left.protein > 15) {
                    t("Калории на сегодня набраны, а белка не хватает {0} г. Если голодно, подойдёт нежирный белок: творог, рыба, яичные белки.", left.protein.roundToInt())
                } else {
                    t("Норма на сегодня набрана. Если голодны, поешьте ещё: подойдут овощи и белок.")
                },
            )
            return@buildList
        }
        val proteinShare = left.protein.coerceAtLeast(0.0) * 4 / left.kcal
        when {
            left.protein > 15 && proteinShare > 0.45 ->
                add(t("Белка не хватает сильнее всего: {0} г. Упор на нежирное мясо, рыбу, творог.", left.protein.roundToInt()))
            left.protein > 15 -> add(t("Белка осталось добрать {0} г.", left.protein.roundToInt()))
            else -> add(t("Белок почти добран, можно есть по вкусу в пределах калорий."))
        }
        if (left.fat < 8) {
            add(t("Жиров на сегодня почти не осталось: без масла, орехов и жирного сыра, мясо и рыба нежирные."))
        } else if (left.fat > t.fat * 0.6 && left.kcal < t.kcal * 0.6) {
            add(t("Жиров съедено мало: можно добавить орехи, авокадо или ложку масла в салат."))
        }
        if (left.carbs < 20) {
            add(t("Углеводы на сегодня набраны: вместо гарнира — овощи."))
        }
    }

    private fun plates(
        meal: MealType,
        need: Remaining,
        left: Remaining,
        all: List<Candidate>,
        eatenToday: Set<Long>,
        breakfastish: Boolean,
    ): List<MealIdea> {
        val proteins = rank(all.filter { it.spec.role == FoodRole.PROTEIN }, eatenToday, breakfastish) { c ->
            val pick = portion(c, proteinGrams(c, need.protein))
            // Белок закрывает потребность и не съедает лишние жиры и калории.
            val cover = (pick.protein / need.protein.coerceAtLeast(10.0)).coerceAtMost(1.0) * 2
            val fatOver = (pick.fat - need.fat - 5).coerceAtLeast(0.0) / 10
            val kcalOver = (pick.kcal - need.kcal * 0.65).coerceAtLeast(0.0) / need.kcal.coerceAtLeast(100.0) * 2
            cover - fatOver - kcalOver
        }
        val carbs = rank(all.filter { it.spec.role == FoodRole.CARB }, eatenToday, breakfastish) { 0.0 }
        val veg = rank(all.filter { it.spec.role == FoodRole.VEG && (breakfastish || it.spec.group !in fruitGroups) }, eatenToday, breakfastish) { 0.0 }
        val fats = rank(all.filter { it.spec.role == FoodRole.FAT }, eatenToday, breakfastish) { 0.0 }

        val ideas = mutableListOf<MealIdea>()
        val usedCarbs = mutableSetOf<String>()
        for (p in proteins.take(6)) {
            if (ideas.size >= 3) break
            val items = mutableListOf<FoodPick>()
            // Белок не должен один съесть всю тарелку: если так, берём меньше, но не меньше обычной порции.
            var proteinPick = portion(p, proteinGrams(p, need.protein))
            if (proteinPick.kcal > need.kcal * 0.75) {
                val g = snapDown(p, need.kcal * 0.75 / p.food.kcal.coerceAtLeast(1.0) * 100)
                proteinPick = portion(p, if (g >= p.spec.minG * 0.99) g else snap(p, p.spec.minG))
                if (proteinPick.kcal > need.kcal * 1.1) continue
            }
            items += proteinPick
            var kcalLeft = need.kcal - proteinPick.kcal
            var fatLeft = need.fat - proteinPick.fat
            var carbsLeft = need.carbs - proteinPick.carbs

            // Овощи к каждой тарелке, в разных тарелках разные.
            if (need.kcal >= 200 && veg.isNotEmpty()) {
                val v = veg[ideas.size % veg.size]
                val pick = portion(v, snap(v, v.spec.minG))
                if (pick.kcal <= kcalLeft.coerceAtLeast(60.0)) {
                    items += pick
                    kcalLeft -= pick.kcal
                    carbsLeft -= pick.carbs
                    fatLeft -= pick.fat
                }
            }
            // Гарнир: по оставшимся калориям, но не больше оставшихся углеводов.
            val carbChoice = carbs.firstOrNull { it.spec.group !in usedCarbs } ?: carbs.firstOrNull()
            if (carbChoice != null && kcalLeft >= 70 && carbsLeft >= 15) {
                val reserve = if (fatLeft > 12) 60.0 else 0.0
                val byKcal = (kcalLeft - reserve) / carbChoice.food.kcal.coerceAtLeast(1.0) * 100
                val byCarbs = (carbsLeft + 10) / carbChoice.food.carbs.coerceAtLeast(1.0) * 100
                val g = snapDown(carbChoice, minOf(byKcal, byCarbs))
                if (g >= carbChoice.spec.minG * 0.99) {
                    val pick = portion(carbChoice, g)
                    items += pick
                    kcalLeft -= pick.kcal
                    fatLeft -= pick.fat
                    usedCarbs += carbChoice.spec.group
                }
            }
            // Остались жиры и калории: немного орехов, масла в салат или авокадо.
            if (fatLeft > 12 && kcalLeft > 60) {
                fats.firstOrNull { f -> breakfastish || f.spec.group != "pbutter" }?.let { f ->
                    val g = snapDown(f, minOf(fatLeft / f.food.fat.coerceAtLeast(1.0) * 100, kcalLeft / f.food.kcal.coerceAtLeast(1.0) * 100))
                    if (g >= f.spec.minG * 0.99) items += portion(f, g)
                }
            }
            ideas += MealIdea(meal, items)
        }
        return ideas
    }

    private val fruitGroups = setOf("apple", "banana", "citrus", "berries")

    private fun singles(
        role: FoodRole,
        need: Remaining,
        left: Remaining,
        all: List<Candidate>,
        eatenToday: Set<Long>,
        breakfastish: Boolean,
    ): List<FoodPick> {
        val relevant = when (role) {
            FoodRole.PROTEIN -> left.protein > 10
            FoodRole.CARB -> left.carbs > 25 && left.kcal > 150
            FoodRole.VEG -> true
            FoodRole.FAT -> left.fat > 10 && left.kcal > 120
        }
        if (!relevant) return emptyList()
        val list = all.filter { it.spec.role == role }
        val ranked = rank(list, eatenToday, breakfastish) { c ->
            when (role) {
                // Больше белка на калорию — выше; жирные варианты ниже, если жиров не осталось.
                FoodRole.PROTEIN -> c.food.protein * 4 / c.food.kcal.coerceAtLeast(1.0) * 2 -
                    if (left.fat < 10) c.food.fat / 10 else 0.0
                else -> 0.0
            }
        }
        return ranked.take(5).map { c ->
            val grams = when (role) {
                FoodRole.PROTEIN -> proteinGrams(c, minOf(left.protein, 30.0).coerceAtLeast(15.0))
                FoodRole.CARB -> snapDown(c, minOf(c.spec.maxG, (left.carbs.coerceAtMost(need.carbs.coerceAtLeast(40.0)) / c.food.carbs.coerceAtLeast(1.0) * 100)).coerceAtLeast(c.spec.minG))
                else -> c.spec.minG
            }
            // Штука больше, чем осталось углеводов: «0 шт» не советуем.
            c to grams
        }.filter { it.second > 0 }.map { (c, grams) -> portion(c, grams) }.filter { pick ->
            // Калории уже набраны: только нежирный белок и овощи.
            left.kcal > 50 || role == FoodRole.VEG || (role == FoodRole.PROTEIN && pick.fat <= 5)
        }
    }

    /** Порядок: привычное, подходящее ко времени, не съеденное сегодня, плюс оценка [score]. */
    private fun rank(list: List<Candidate>, eatenToday: Set<Long>, breakfastish: Boolean, score: (Candidate) -> Double): List<Candidate> =
        list.sortedByDescending { c ->
            score(c) +
                (groupRank[c.spec.group] ?: 0.25) +
                minOf(c.times, 6) / 6.0 * 0.8 +
                (if (breakfastish && c.spec.breakfast) 0.5 else 0.0) +
                (if (!breakfastish && c.spec.group in setOf("yogurt", "shake", "oats", "pbutter")) -0.6 else 0.0) -
                (if (c.food.id in eatenToday) 0.3 else 0.0)
        }

    /** Сколько граммов даст [protein] г белка, в пределах обычной порции. */
    private fun proteinGrams(c: Candidate, protein: Double): Double {
        val raw = protein / c.food.protein.coerceAtLeast(1.0) * 100
        return snap(c, raw.coerceIn(c.spec.minG, c.spec.maxG))
    }

    private fun portion(c: Candidate, grams: Double): FoodPick {
        val k = grams / 100.0
        return FoodPick(c.food, c.spec.role, grams, c.food.kcal * k, c.food.protein * k, c.food.fat * k, c.food.carbs * k)
    }

    /** Округление порции: штуками для штучного, иначе до 10 г (масло и орехи — до 5 г). */
    private fun snap(c: Candidate, grams: Double): Double {
        val sg = c.food.servingGrams
        if (sg > 0 && isPieceUnit(c.food.ruServingName)) {
            return (grams / sg).roundToInt().coerceAtLeast(1) * sg
        }
        val step = if (c.spec.maxG <= 40) 5.0 else 10.0
        return ((grams / step).roundToInt() * step).coerceAtLeast(step)
    }

    /** Округление вниз: чтобы не выйти за калории. */
    private fun snapDown(c: Candidate, grams: Double): Double {
        val g = grams.coerceAtMost(c.spec.maxG)
        val sg = c.food.servingGrams
        if (sg > 0 && isPieceUnit(c.food.ruServingName)) {
            return floor(g / sg + 0.001).coerceAtLeast(0.0) * sg
        }
        val step = if (c.spec.maxG <= 40) 5.0 else 10.0
        return floor(g / step + 0.001) * step
    }

    private val PIECES = listOf(k("{0} шт"), k("{0} кусок"), k("{0} банка")).map { it.removePrefix("{0} ") }

    /** Единица из русского названия порции, каким оно лежит в базе. */
    fun unitOf(servingName: String): String = servingName.trim().removePrefix("1 ").trim()

    /** Порция считается штуками: «1 шт», «1 кусок». Пачки и стаканы — граммами. */
    fun isPieceUnit(servingName: String): Boolean = unitOf(servingName) in PIECES

}
