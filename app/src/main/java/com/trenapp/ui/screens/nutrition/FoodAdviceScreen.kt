package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.TipsCard
import com.trenapp.domain.CoachHint
import com.trenapp.domain.CoachKind
import com.trenapp.domain.MealIntake
import com.trenapp.domain.NutritionCoach
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.DayTotals
import com.trenapp.data.model.MealType
import com.trenapp.domain.FoodAdvice
import com.trenapp.domain.FoodAdvisor
import com.trenapp.domain.FoodPick
import com.trenapp.domain.FoodRole
import com.trenapp.domain.MealIdea
import com.trenapp.domain.NutritionCalculator
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Look
import com.trenapp.ui.components.rail
import com.trenapp.ui.theme.Palette
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** «на ужин»; в пост — «на ифтар». */
fun MealType.forWhat(plan: com.trenapp.domain.MealPlan): String =
    if (plan.fasting && this in plan.accusative) t("на {0}~~приём пищи", plan.accusative.getValue(this)) else forWhat()

/** «на ужин» */
fun MealType.forWhat(): String = when (this) {
    MealType.BREAKFAST -> t("на завтрак")
    MealType.LUNCH -> t("на обед")
    MealType.DINNER -> t("на ужин")
    MealType.SNACK, MealType.FAST_SNACK -> t("на перекус")
    MealType.SUPPLEMENTS -> t("из спортпита")
}

/** «в ужин»; в пост — «в ифтар». */
fun MealType.into(plan: com.trenapp.domain.MealPlan): String =
    if (plan.fasting && this in plan.accusative) t("в {0}~~приём пищи", plan.accusative.getValue(this)) else into()

/** «в ужин» */
fun MealType.into(): String = when (this) {
    MealType.BREAKFAST -> t("в завтрак")
    MealType.LUNCH -> t("в обед")
    MealType.DINNER -> t("в ужин")
    MealType.SNACK, MealType.FAST_SNACK -> t("в перекус")
    MealType.SUPPLEMENTS -> t("в спортпит")
}

/**
 * Советы на сегодня по уже съеденному. Пересчитываются сами, когда в дневник что-то добавляют.
 * @param meal для какого приёма; null — следующий по времени
 */
@Composable
private fun rememberFoodAdvice(meal: MealType?, clock: java.time.LocalDateTime): FoodAdvice? {
    val container = appContainer()
    val repo = container.nutrition
    val today = clock.toLocalDate().toEpochDay()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val totals by remember(today) { repo.totals(today) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val meals by remember(today) { repo.meals(today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val foods by repo.allFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    val uses by remember(today) { repo.foodUse(today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val plan = rememberMealPlan(today)
    val t = profile?.let(NutritionCalculator::targets)
    // Раздел стоит рядом с дневником и считается вместе с ним: перебор всех продуктов не должен задерживать экран.
    val advice by produceState<FoodAdvice?>(null, t, totals, meals, foods, uses, meal, plan, plan.current(clock.toLocalTime())) {
        if (t == null || foods.isEmpty()) return@produceState
        value = withContext(Dispatchers.Default) { FoodAdvisor.advise(
            targets = t,
            left = FoodAdvisor.remaining(t, totals.kcal, totals.protein, totals.fat, totals.carbs),
            foods = foods,
            uses = uses.associate { it.foodId to it.times },
            eaten = meals.groupBy { plan.slot(it.mealType) }.mapValues { (_, list) ->
                FoodAdvisor.Eaten(list.sumOf { it.kcal }, list.sumOf { it.protein }, list.sumOf { it.fat }, list.sumOf { it.carbs })
            },
            eatenFoodIds = meals.mapNotNull { it.foodId }.toSet(),
            now = clock.toLocalTime(),
            meal = meal,
            plan = plan,
        ) }
    }
    return advice
}

/** С такой калорийности день считаем записанным целиком. */
private const val FULL_DAY_KCAL = 800

/** Подсказки дня: чем учесть вчерашний день, не отстают ли вода и клетчатка. */
@Composable
private fun rememberDayHints(clock: java.time.LocalDateTime): List<CoachHint> {
    val container = appContainer()
    val repo = container.nutrition
    val today = clock.toLocalDate().toEpochDay()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val meals by remember(today) { repo.meals(today) }.collectAsStateWithLifecycle(initialValue = null)
    val water by remember(today) { repo.water(today) }.collectAsStateWithLifecycle(initialValue = null)
    val yesterday by remember(today) { repo.kcalByDay(today - 1, today - 1) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val plan = rememberMealPlan(today)
    val p = profile ?: return emptyList()
    val eaten = meals ?: return emptyList()
    return NutritionCoach.hints(
        targets = NutritionCalculator.targets(p),
        goal = p.goal,
        meals = eaten.groupBy { plan.slot(it.mealType) }
            .mapValues { (_, list) -> MealIntake(list.sumOf { it.kcal }, list.sumOf { it.protein }) },
        // Меньше этого — еду вчера записали не всю, а не голодали: судить о дефиците нельзя.
        yesterday = yesterday.firstOrNull()?.takeIf { it.kcal >= FULL_DAY_KCAL }?.let { MealIntake(it.kcal, it.protein) },
        waterMl = water ?: return emptyList(),
        now = clock.toLocalTime(),
        fiber = eaten.sumOf { it.fiber },
        plan = plan,
    ).filter { it.kind != CoachKind.MEAL }
}

/** Раздел «Что съесть»: остаток на сегодня, готовые тарелки, продукты по отдельности и подсказки дня. */
@Composable
internal fun FoodAdvicePage() {
    val clock = com.trenapp.ui.screens.fasting.rememberNow()
    // Приём, выбранный руками; null — следующий по времени. Назавтра выбор начинается заново.
    var chosen by rememberSaveable(clock.toLocalDate().toEpochDay()) { mutableStateOf<MealType?>(null) }
    val dayHints = rememberDayHints(clock)
    val todayPlan = rememberMealPlan(clock.toLocalDate().toEpochDay())
    // Сегодня могли включить пост: приём, которого в этом дне нет, заменяет ближайший.
    val advice = rememberFoodAdvice(chosen?.let { todayPlan.slot(it.name) }?.takeIf { it in todayPlan.meals }, clock)
    val container = appContainer()
    val repo = container.nutrition
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<FoodPick?>(null) }
    var added by remember { mutableStateOf<String?>(null) }
    // Какую тарелку только что записали. Пока кнопка говорит «Добавлено», второе нажатие не запишет ещё одну.
    // После записи раздел сам переходит к следующему приёму, поэтому помним и приём: чужая кнопка не должна сказать «Добавлено».
    var plate by remember { mutableStateOf<Pair<MealType, Int>?>(null) }
    LaunchedEffect(plate) {
        if (plate != null) {
            delay(2_500)
            plate = null
        }
    }
    LaunchedEffect(added) {
        if (added != null) {
            delay(5_000)
            added = null
        }
    }

    val gap = 12.dp - onSheet(12.dp)
    if (advice != null) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PagePad, end = PagePad, top = onSheet(14.dp), bottom = listEnd()),
            // У карточек просвет свой, подписям между ними он нужен отдельно.
            verticalArrangement = Arrangement.spacedBy(onSheet(12.dp)),
        ) {
            item {
                Text(
                    t("По тому, что уже записано сегодня. Сначала то, что вы обычно едите."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(bottom = gap),
                )
            }
            item { RemainingCard(advice) }
            item {
                SegmentedPills(
                    options = todayPlan.meals.map { todayPlan.title(it) },
                    selected = todayPlan.meals.indexOf(advice.meal).coerceAtLeast(0),
                    onSelect = { chosen = todayPlan.meals[it] },
                    modifier = Modifier.rail().padding(bottom = gap),
                    container = Palette.Rail,
                )
            }
            added?.let { msg ->
                item(key = "added") {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(bottom = gap))
                }
            }
            if (advice.ideas.isNotEmpty()) {
                item {
                    Text(
                        t("Тарелка {0}: до {1} ккал", advice.meal.forWhat(todayPlan), advice.mealKcal),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Ivory,
                        modifier = Modifier.padding(top = 8.dp, bottom = gap),
                    )
                }
                items(advice.ideas.size) { i ->
                    IdeaCard(
                        idea = advice.ideas[i],
                        title = t("Вариант {0}", i + 1),
                        onPick = { picked = it },
                        added = plate == advice.meal to i,
                        enabled = plate == null,
                        onAddAll = {
                            val idea = advice.ideas[i]
                            plate = advice.meal to i
                            scope.launch {
                                repo.addPlate(LocalDate.now().toEpochDay(), idea)
                                added = t("Добавлено {0}: {1} {2}. Советы пересчитаны.", idea.meal.into(todayPlan), idea.items.size, productsWord(idea.items.size)).cap()
                            }
                        },
                    )
                }
            }
            advice.singles.forEach { (role, picks) ->
                item(key = "t$role") {
                    Text(
                        role.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Ivory,
                        modifier = Modifier.padding(top = 8.dp, bottom = gap),
                    )
                }
                item(key = "l$role") {
                    SoftCard(padding = PaddingValues(vertical = 8.dp)) {
                        picks.forEach { PickRow(it, showMacro = role, onClick = { picked = it }) }
                    }
                }
            }
            item {
                Text(
                    t("Нажмите на продукт, чтобы поменять порцию и добавить его {0}. Это ориентир: " +
                        "любую еду можно заменить похожей по белку и калориям.", advice.meal.into(todayPlan)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            if (dayHints.isNotEmpty()) {
                item(key = "hints") { TipsCard(t("Подсказки на сегодня"), dayHints.map { it.toTip() }) }
            }
            item {
                Text(
                    t("Калорийность и клетчатка продуктов в базе — средние значения на 100 г. Если есть упаковка, " +
                        "точнее поправить продукт по её этикетке."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
    picked?.let { pick ->
        AddPickDialog(pick, advice?.meal ?: MealType.SNACK, scope) { picked = null }
    }
}

@Composable
private fun RemainingCard(a: FoodAdvice) {
    val r = a.remaining
    SoftCard {
        Text(
            if (r.kcal >= 0) t("Осталось на сегодня") else t("Норма на сегодня набрана"),
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ivory,
        )
        Spacer(Modifier.height(12.dp))
        Row {
            LeftValue(r.kcal, t("ккал"), Palette.Ivory, Modifier.weight(1.2f))
            LeftValue(r.protein, t("белок, г"), Palette.ProteinBar, Modifier.weight(1f))
            LeftValue(r.fat, t("жиры, г"), Palette.FatBar, Modifier.weight(1f))
            LeftValue(r.carbs, t("углев., г"), Palette.CarbsBar, Modifier.weight(1f))
        }
        if (a.notes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            a.notes.forEach { note ->
                Text(note, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun LeftValue(v: Double, label: String, color: Color, modifier: Modifier) {
    // Половину округляем вниз: в дневнике остаток — норма минус округлённое съеденное, числа должны совпасть.
    val n = kotlin.math.ceil(v - 0.5).toInt()
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                if (n >= 0) "$n" else "+${abs(n)}",
                style = MaterialTheme.typography.headlineSmall,
                color = if (n >= 0) Palette.Ivory else Palette.Danger,
                maxLines = 1,
            )
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

@Composable
private fun IdeaCard(idea: MealIdea, title: String, added: Boolean, enabled: Boolean, onPick: (FoodPick) -> Unit, onAddAll: () -> Unit) {
    SoftCard(padding = PaddingValues(top = 14.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(
                t("{0} ккал, Б {1}, Ж {2}, У {3}", idea.kcal.roundToInt(), idea.protein.roundToInt(), idea.fat.roundToInt(), idea.carbs.roundToInt()),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        idea.items.forEach { PickRow(it, onClick = { onPick(it) }) }
        Spacer(Modifier.height(10.dp))
        val into = idea.meal.into(rememberMealPlan(LocalDate.now().toEpochDay()))
        TonalButton(
            (if (added) t("Добавлено {0}", into) else t("Добавить {0}", into)).cap(),
            { if (enabled) onAddAll() },
            Modifier.fillMaxWidth(),
            icon = if (added) Icons.Rounded.Check else Icons.Rounded.Add,
        )
    }
}

/** Продукт и порция; справа калории, а в списках по ролям — что он даёт главного. */
@Composable
private fun PickRow(p: FoodPick, showMacro: FoodRole? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = ControlShape) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(p.food.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val amount = if (p.pieces.isNotBlank()) t("{0}, {1} г", p.pieces, fmt1(p.grams)) else t("{0} г", fmt1(p.grams))
                val gives = when (showMacro) {
                    FoodRole.PROTEIN -> t(", белок {0} г", p.protein.roundToInt())
                    FoodRole.CARB -> t(", углеводы {0} г", p.carbs.roundToInt())
                    FoodRole.FAT -> t(", жиры {0} г", p.fat.roundToInt())
                    else -> ""
                }
                Text(amount + gives, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Text(t("{0} ккал", p.kcal.roundToInt()), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
    }
}

/** Добавить один продукт из совета: порцию можно поменять, время и КБЖУ — поправить. */
@Composable
private fun AddPickDialog(pick: FoodPick, meal: MealType, scope: kotlinx.coroutines.CoroutineScope, onDone: () -> Unit) {
    // Запись идёт в области экрана: окно закрывается сразу, его собственная область отменилась бы.
    val repo = appContainer().nutrition
    val today = LocalDate.now().toEpochDay()
    AmountDialog(
        food = pick.food,
        day = today,
        initialGrams = pick.grams,
        confirm = t("Добавить {0}", meal.into(rememberMealPlan(LocalDate.now().toEpochDay()))).cap(),
        onDismiss = onDone,
        onConfirm = { r ->
            onDone()
            scope.launch {
                if (r.saveToFood && r.values != null) repo.saveFoodValues(pick.food.id, r.values)
                repo.addEntry(
                    today, meal, pick.food, r.grams,
                    portion = portionLabel(r.grams, pick.food.ruServingName, pick.food.servingGrams),
                    values = r.values,
                    at = r.at,
                )
            }
        },
    )
}

private fun productsWord(n: Int) = plural(n, "продукт", "продукта", "продуктов")
