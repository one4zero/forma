package com.trenapp.ui.screens.nutrition

import androidx.compose.material3.HorizontalDivider
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.TipsCard
import com.trenapp.ui.components.TipRow
import com.trenapp.domain.CoachHint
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.trenapp.data.prefs.UserProfile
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
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/** «на ужин»; в пост — «на ифтар». */
fun MealType.forWhat(plan: com.trenapp.domain.MealPlan): String =
    if (plan.fasting && this in plan.titles) "на " + plan.accusative.getValue(this) else forWhat()

/** «на ужин» */
fun MealType.forWhat(): String = when (this) {
    MealType.BREAKFAST -> "на завтрак"
    MealType.LUNCH -> "на обед"
    MealType.DINNER -> "на ужин"
    MealType.SNACK -> "на перекус"
    MealType.SUPPLEMENTS -> "из спортпита"
}

/** «в ужин»; в пост — «в ифтар». */
fun MealType.into(plan: com.trenapp.domain.MealPlan): String =
    if (plan.fasting && this in plan.titles) "в " + plan.accusative.getValue(this) else into()

/** «в ужин» */
fun MealType.into(): String = when (this) {
    MealType.BREAKFAST -> "в завтрак"
    MealType.LUNCH -> "в обед"
    MealType.DINNER -> "в ужин"
    MealType.SNACK -> "в перекус"
    MealType.SUPPLEMENTS -> "в спортпит"
}

private val AdviceMeals = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)

/**
 * Советы на сегодня по уже съеденному. Пересчитываются сами, когда в дневник что-то добавляют.
 * @param meal для какого приёма; null — следующий по времени
 */
@Composable
fun rememberFoodAdvice(meal: MealType?): FoodAdvice? {
    val container = appContainer()
    val repo = container.nutrition
    val today = LocalDate.now().toEpochDay()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val totals by remember(today) { repo.totals(today) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val meals by remember(today) { repo.meals(today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val foods by repo.allFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    val uses by remember(today) { repo.foodUse(today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val plan = rememberMealPlan(today)
    val p = profile ?: return null
    if (foods.isEmpty()) return null
    val t = NutritionCalculator.targets(p)
    return remember(t, totals, meals, foods, uses, meal, plan) {
        FoodAdvisor.advise(
            targets = t,
            left = FoodAdvisor.remaining(t, totals.kcal, totals.protein, totals.fat, totals.carbs),
            foods = foods,
            uses = uses.associate { it.foodId to it.times },
            eaten = meals.groupBy { it.mealType }.mapNotNull { (type, list) ->
                val m = MealType.entries.firstOrNull { it.name == type } ?: return@mapNotNull null
                m to FoodAdvisor.Eaten(list.sumOf { it.kcal }, list.sumOf { it.protein }, list.sumOf { it.fat }, list.sumOf { it.carbs })
            }.toMap(),
            eatenFoodIds = meals.mapNotNull { it.foodId }.toSet(),
            now = LocalTime.now(),
            meal = meal,
            plan = plan,
        )
    }
}

/**
 * Карточка в «Питании»: сколько оставить на следующий приём пищи, готовая тарелка под это
 * и остальные подсказки дня одной карточкой.
 * @param hint подсказка про следующий приём пищи; null — после ужина или день без плана
 * @param others подсказки про вчера, воду и клетчатку
 * @param meal для какого приёма собрать тарелку; null — следующий по времени
 */
@Composable
fun NextMealCard(hint: CoachHint?, others: List<CoachHint>, onOpenAll: () -> Unit, meal: MealType? = null) {
    val advice = rememberFoodAdvice(meal)
    val todayPlan = rememberMealPlan(LocalDate.now().toEpochDay())
    val repo = appContainer().nutrition
    val scope = rememberCoroutineScope()
    var variant by rememberSaveable(meal) { mutableIntStateOf(0) }
    var added by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<FoodPick?>(null) }
    LaunchedEffect(added) {
        if (added != null) {
            delay(5_000)
            added = null
        }
    }
    val idea = advice?.ideas?.getOrNull(variant % advice.ideas.size.coerceAtLeast(1))
    if (hint == null && idea == null && others.isEmpty()) return
    SoftCard(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp, end = 4.dp)) {
                Text(
                    hint?.title ?: advice?.let { "Что съесть ${it.meal.forWhat(todayPlan)}" } ?: "Подсказки на сегодня",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Ivory,
                )
                hint?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(it.text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            if (idea != null && advice.ideas.size > 1) {
                IconButton(onClick = { variant++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Другой вариант тарелки", tint = Palette.Ivory)
                }
            }
        }
        Column(Modifier.padding(end = 12.dp)) {
            if (idea != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Например: ${idea.kcal.roundToInt()} ккал, белок ${idea.protein.roundToInt()} г",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.TextSecondary,
                )
                idea.items.forEach { PickRow(it, onClick = { picked = it }) }
                val short = advice.mealKcal - idea.kcal.roundToInt()
                if (short > 150) {
                    Text(
                        "Ещё около ${(short / 10) * 10} ккал можно добрать перекусом.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextHint,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // При крупном шрифте «Другие варианты» уходит на следующую строку, а не сжимает кнопку.
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TonalButton(
                        "Добавить ${advice.meal.into(todayPlan)}",
                        {
                            val meal = advice.meal
                            scope.launch {
                                idea.items.forEach { repo.addEntry(LocalDate.now().toEpochDay(), meal, it.food, it.grams, portion = it.pieces) }
                                added = "Добавлено ${meal.into(todayPlan)}: ${idea.items.size} ${productsWord(idea.items.size)}"
                            }
                        },
                        icon = Icons.Rounded.Add,
                    )
                    com.trenapp.ui.components.QuietLink("Другие варианты", onOpenAll)
                }
                added?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.Ivory, modifier = Modifier.padding(top = 4.dp))
                }
            } else if (advice != null) {
                TextButton(onClick = onOpenAll, contentPadding = PaddingValues(0.dp)) {
                    Text("Что можно съесть", style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                }
            }
        }
        if (others.isNotEmpty()) {
            Column(Modifier.padding(end = 12.dp)) {
                HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(vertical = 6.dp))
            }
            others.forEach { TipRow(it.toTip(), Modifier.padding(end = 12.dp)) }
        }
    }
    picked?.let { pick ->
        advice?.let { AddPickDialog(pick, it.meal, scope) { picked = null } }
    }
}

/** Раздел «Что съесть»: остаток на сегодня, готовые тарелки и продукты по отдельности. */
@Composable
fun FoodAdviceScreen(onBack: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<MealType?>(null) }
    val advice = rememberFoodAdvice(chosen)
    val todayPlan = rememberMealPlan(LocalDate.now().toEpochDay())
    val container = appContainer()
    val repo = container.nutrition
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val today = LocalDate.now().toEpochDay()
    val week by remember(today) { repo.kcalByDay(today - 7, today - 1) }.collectAsStateWithLifecycle(initialValue = emptyList())
    // Белок в среднем по дням, когда еду записывали полностью (от 800 ккал), если таких дней хотя бы 3.
    val avgProtein = week.filter { it.kcal >= 800 }.takeIf { it.size >= 3 }?.map { it.protein }?.average()
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<FoodPick?>(null) }
    var added by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(added) {
        if (added != null) {
            delay(5_000)
            added = null
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        if (advice == null) return@Column
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                    Text("Что съесть", style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory)
                    Text(
                        "По тому, что уже записано сегодня. Сначала то, что вы обычно едите.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                }
            }
            item { RemainingCard(advice) }
            item {
                SegmentedPills(
                    options = AdviceMeals.map { todayPlan.title(it) },
                    selected = AdviceMeals.indexOf(advice.meal).coerceAtLeast(0),
                    onSelect = { chosen = AdviceMeals[it] },
                    container = Palette.Card,
                )
            }
            added?.let { msg ->
                item(key = "added") {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(start = 4.dp))
                }
            }
            if (advice.ideas.isNotEmpty()) {
                item {
                    Text(
                        "Тарелка ${advice.meal.forWhat(todayPlan)}: до ${advice.mealKcal} ккал",
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Ivory,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
                items(advice.ideas.size) { i ->
                    IdeaCard(
                        idea = advice.ideas[i],
                        title = "Вариант ${i + 1}",
                        onPick = { picked = it },
                        onAddAll = {
                            val idea = advice.ideas[i]
                            scope.launch {
                                idea.items.forEach {
                                    repo.addEntry(LocalDate.now().toEpochDay(), idea.meal, it.food, it.grams, portion = it.pieces)
                                }
                                added = "Добавлено ${idea.meal.into(todayPlan)}: ${idea.items.size} ${productsWord(idea.items.size)}. Советы пересчитаны."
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
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
                item(key = "l$role") {
                    SoftCard(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        picks.forEach { PickRow(it, showMacro = role, onClick = { picked = it }) }
                    }
                }
            }
            item {
                Text(
                    "Нажмите на продукт, чтобы поменять порцию и добавить его ${advice.meal.into(todayPlan)}. Это ориентир: " +
                        "любую еду можно заменить похожей по белку и калориям.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
            item {
                profile?.let { p ->
                    TipsCard(
                        "Добавки: что работает",
                        com.trenapp.domain.SupplementAdvice.tips(p, NutritionCalculator.targets(p).protein, avgProtein).map { it.toTip() },
                    )
                }
            }
            item {
                Text(
                    "Калорийность и клетчатка продуктов в базе — средние значения на 100 г. Если есть упаковка, " +
                        "точнее поправить продукт по её этикетке.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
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
            if (r.kcal >= 0) "Осталось на сегодня" else "Норма на сегодня набрана",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ivory,
        )
        Spacer(Modifier.height(12.dp))
        Row {
            LeftValue(r.kcal, "ккал", Palette.Ivory, Modifier.weight(1.2f))
            LeftValue(r.protein, "белок, г", Palette.Protein, Modifier.weight(1f))
            LeftValue(r.fat, "жиры, г", Palette.Fat, Modifier.weight(1f))
            LeftValue(r.carbs, "углев., г", Palette.Carbs, Modifier.weight(1f))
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
    val n = v.roundToInt()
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
        Text(if (n >= 0) label else "$label сверх", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

@Composable
private fun IdeaCard(idea: MealIdea, title: String, onPick: (FoodPick) -> Unit, onAddAll: () -> Unit) {
    SoftCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(
                "${idea.kcal.roundToInt()} ккал, Б ${idea.protein.roundToInt()}, Ж ${idea.fat.roundToInt()}, У ${idea.carbs.roundToInt()}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        idea.items.forEach { PickRow(it, onClick = { onPick(it) }) }
        Spacer(Modifier.height(10.dp))
        TonalButton("Добавить ${idea.meal.into(rememberMealPlan(LocalDate.now().toEpochDay()))}", onAddAll, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
    }
}

/** Продукт и порция; справа калории, а в списках по ролям — что он даёт главного. */
@Composable
private fun PickRow(p: FoodPick, showMacro: FoodRole? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(p.food.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val amount = if (p.pieces.isNotBlank()) "${p.pieces}, ${fmt1(p.grams)} г" else "${fmt1(p.grams)} г"
                val gives = when (showMacro) {
                    FoodRole.PROTEIN -> ", белок ${p.protein.roundToInt()} г"
                    FoodRole.CARB -> ", углеводы ${p.carbs.roundToInt()} г"
                    FoodRole.FAT -> ", жиры ${p.fat.roundToInt()} г"
                    else -> ""
                }
                Text(amount + gives, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Text("${p.kcal.roundToInt()} ккал", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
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
        confirm = "Добавить ${meal.into(rememberMealPlan(LocalDate.now().toEpochDay()))}",
        onDismiss = onDone,
        onConfirm = { r ->
            onDone()
            scope.launch {
                if (r.saveToFood && r.values != null) repo.saveFoodValues(pick.food.id, r.values)
                repo.addEntry(
                    today, meal, pick.food, r.grams,
                    portion = portionLabel(r.grams, pick.food.servingName, pick.food.servingGrams),
                    values = r.values,
                    at = r.at,
                )
            }
        },
    )
}

private fun productsWord(n: Int) = com.trenapp.ui.plural(n, "продукт", "продукта", "продуктов")
