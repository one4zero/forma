package com.trenapp.ui.screens.nutrition

import com.trenapp.ui.screens.workout.intakeTiming
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.MiniMacro
import com.trenapp.ui.components.TonalButton
import androidx.compose.material.icons.rounded.MoreHoriz
import com.trenapp.domain.MealPlan
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.DayTotals
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.MealType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.eatenAt
import com.trenapp.domain.CoachKind
import com.trenapp.domain.DayGoal
import com.trenapp.domain.DayGoals
import com.trenapp.domain.MealIntake
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.NutritionCoach
import com.trenapp.domain.NutritionTargets
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.GOAL_BURST_MS
import com.trenapp.ui.components.goalBurst
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

fun dayTitle(epochDay: Long): String {
    val d = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (d) {
        today -> "Сегодня, ${d.format(dayFormat)}"
        today.minusDays(1) -> "Вчера, ${d.format(dayFormat)}"
        else -> d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"))).replaceFirstChar { it.uppercase() }
    }
}

/** Число с одной цифрой после запятой, без «,0». */
fun fmt1(v: Double): String {
    val r = (v * 10).roundToInt() / 10.0
    return if (r % 1.0 == 0.0) r.toInt().toString() else r.toString().replace('.', ',')
}

/** Расписание еды на день: в день поста — сухур, ифтар и поздний ужин. */
@Composable
fun rememberMealPlan(day: Long): MealPlan {
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    return remember(fast, day) {
        if (fast.isFastDay(day)) MealPlan.fasting(fast.times(LocalDate.ofEpochDay(day))) else MealPlan.NORMAL
    }
}

@Composable
fun NutritionScreen(
    onAddFood: (MealType, Long) -> Unit,
    onOpenWaterCalendar: () -> Unit,
    onOpenFoodCalendar: () -> Unit,
    onOpenSupplementCalendar: () -> Unit,
    onOpenAdvice: () -> Unit,
    onOpenFasting: () -> Unit = {},
) {
    val container = appContainer()
    val repo = container.nutrition
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val t = NutritionCalculator.targets(profile)
    val clock = com.trenapp.ui.screens.fasting.rememberNow()
    val today = clock.toLocalDate().toEpochDay()
    var day by rememberSaveable { mutableLongStateOf(today) }
    // Наступил новый день, а открыт был «сегодня»: переходим на новый, иначе завтрак запишется во вчера.
    var knownToday by rememberSaveable { mutableLongStateOf(today) }
    if (knownToday != today) {
        if (day == knownToday) day = today
        knownToday = today
    }
    val meals by remember(day) { repo.meals(day) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val totals by remember(day) { repo.totals(day) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val water by remember(day) { repo.water(day) }.collectAsStateWithLifecycle(initialValue = 0)
    val drinkWater by remember(day) { repo.drinkWater(day) }.collectAsStateWithLifecycle(initialValue = 0)
    val yesterdayTotals by remember(day) { repo.totals(day - 1) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<MealEntryEntity?>(null) }
    var deleting by remember { mutableStateOf<MealEntryEntity?>(null) }
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val fastDay = fast.isFastDay(day)
    val plan = rememberMealPlan(day)
    var unfast by remember { mutableStateOf(false) }
    var waterSheet by remember { mutableStateOf(false) }
    var supplementsSheet by remember { mutableStateOf(false) }
    var supplementEditing by remember { mutableStateOf<MealEntryEntity?>(null) }
    val burst = rememberGoalBurst(today)
    // Вкладка: пока её не выбрали, сегодня открыт приём, чьё время сейчас (в пост — сухур, ифтар или поздний ужин),
    // в другие дни — «Все».
    var pickedTab by rememberSaveable(day) { mutableStateOf<String?>(null) }
    val tabs = diaryTabs(plan, meals)
    val autoTab = if (day == today) plan.current(clock.toLocalTime()) else null
    val tab: MealType? = if (pickedTab == null) autoTab else tabs.firstOrNull { it?.name == pickedTab }
    val addTo: (MealType) -> Unit = { meal -> if (meal == MealType.SUPPLEMENTS) supplementsSheet = true else onAddFood(meal, day) }
    val edit: (MealEntryEntity) -> Unit = { e -> if (e.mealType == MealType.SUPPLEMENTS.name) supplementEditing = e else editing = e }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // Заголовок и переход по дням — одна строка, дата и «Пост» — вторая: кнопка поста стоит у дня, к которому относится.
            Column(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Питание", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    IconButton(onClick = onOpenFoodCalendar) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Календарь питания", tint = Palette.Ivory)
                    }
                    IconButton(onClick = { day -= 1 }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий день", tint = Palette.Ivory)
                    }
                    IconButton(onClick = { if (day < today) day += 1 }, enabled = day < today) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Следующий день",
                            tint = if (day < today) Palette.Ivory else Palette.CardHighest,
                        )
                    }
                }
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dayTitle(day), style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary, modifier = Modifier.weight(1f))
                    com.trenapp.ui.screens.fasting.FastDayPill(fastDay) {
                        if (fastDay) unfast = true else scope.launch { container.profileStore.setFastDay(day, true) }
                    }
                    Spacer(Modifier.width(4.dp))
                }
            }
        }
        item {
            SummaryCard(
                t = totals,
                targets = t,
                water = water,
                drinkWater = drinkWater,
                fast = if (fastDay) com.trenapp.ui.screens.fasting.fastState(fast, LocalDate.ofEpochDay(day), clock) else null,
                onOpenFasting = onOpenFasting,
                onMoreWater = { waterSheet = true },
                burst = if (day == today) burst else emptySet(),
            )
        }
        item {
            DiaryTabs(tabs, tab, plan) { pickedTab = it?.name ?: ALL_TAB }
        }
        item {
            if (tab == null) {
                DiaryCard(meals = meals, day = day, today = today, plan = plan, onAdd = addTo, onEdit = edit)
            } else {
                MealCard(tab, meals.filter { it.mealType == tab.name }, day, plan, onAdd = { addTo(tab) }, onEdit = edit)
            }
        }
        if (day == today) {
            val now = java.time.LocalTime.now()
            val byMeal = meals.groupBy { m -> MealType.entries.firstOrNull { it.name == m.mealType } ?: MealType.SNACK }
                .mapValues { (_, list) -> MealIntake(list.sumOf { it.kcal }, list.sumOf { it.protein }) }
            val hints = NutritionCoach.hints(
                targets = t,
                goal = profile.goal,
                meals = byMeal,
                yesterday = yesterdayTotals.takeIf { it.kcal > 0 }?.let { MealIntake(it.kcal, it.protein) },
                waterMl = water,
                now = now,
                fiber = totals.fiber,
                plan = plan,
            )
            // Открыта вкладка приёма, который ещё впереди: тарелка — для него, а не для ближайшего.
            val next = NutritionCoach.upcoming(t.kcal, byMeal.mapValues { it.value.kcal }, now, plan).firstOrNull()
            val adviceFor = tab?.takeIf { m -> m != next && m != MealType.SUPPLEMENTS && now < (plan.ends[m] ?: java.time.LocalTime.MAX) }
            item {
                NextMealCard(
                    meal = adviceFor,
                    hint = hints.firstOrNull { it.kind == CoachKind.MEAL }.takeIf { adviceFor == null },
                    others = hints.filter { it.kind != CoachKind.MEAL },
                    onOpenAll = onOpenAdvice,
                )
            }
        }
    }

    if (waterSheet) {
        WaterSheet(
            water = water,
            target = t.waterMl,
            drinkWater = drinkWater,
            onAdd = { ml -> scope.launch { repo.addWater(day, ml) } },
            onUndo = { scope.launch { repo.undoWater(day) } },
            onOpenCalendar = onOpenWaterCalendar,
            onDismiss = { waterSheet = false },
        )
    }
    if (supplementsSheet) {
        com.trenapp.ui.screens.workout.SupplementsSheet(
            day = day,
            onOther = onAddFood,
            onOpenCalendar = onOpenSupplementCalendar,
            onDismiss = { supplementsSheet = false },
        )
    }
    supplementEditing?.let { e ->
        com.trenapp.ui.screens.workout.SupplementEntryEditor(
            e = e,
            onEditPortion = { editing = it },
            onDismiss = { supplementEditing = null },
        )
    }

    if (unfast) {
        ConfirmDialog(
            title = "Снять пост в этот день?",
            text = "Приёмы пищи снова станут завтраком, обедом и ужином. Записи в дневнике останутся.",
            confirm = "Снять",
            onConfirm = {
                unfast = false
                scope.launch { container.profileStore.setFastDay(day, false) }
            },
            onDismiss = { unfast = false },
        )
    }

    deleting?.let { d ->
        ConfirmDialog(
            title = "Удалить запись?",
            text = "${d.name}, ${fmt1(d.grams)} г пропадёт из дневника.",
            confirm = "Удалить",
            destructive = true,
            onConfirm = {
                deleting = null
                scope.launch { repo.deleteEntry(d.id) }
            },
            onDismiss = { deleting = null },
        )
    }

    val e = editing
    if (e != null) {
        var food by remember(e.id) { mutableStateOf<com.trenapp.data.db.FoodEntity?>(null) }
        LaunchedEffect(e.id) { food = e.foodId?.let { repo.food(it) } }
        EntryEditDialog(
            e = e,
            food = food,
            onDismiss = { editing = null },
            onSave = { grams, portion, values, saveToFood, at, meal ->
                editing = null
                scope.launch {
                    val id = e.foodId
                    if (saveToFood && values != null && id != null) repo.saveFoodValues(id, values)
                    repo.updateEntry(e.id, grams, portion, values, at, meal)
                }
            },
            plan = plan,
            onDelete = {
                editing = null
                deleting = e
            },
        )
    }
}

/**
 * Сводка дня: сколько ккал осталось, четыре нормы в ряд и строка воды (объёмы — в меню).
 * В день поста сверху строка поста: сколько до ифтара или до конца сухура.
 */
@Composable
private fun SummaryCard(
    t: DayTotals,
    targets: NutritionTargets,
    water: Int,
    drinkWater: Int,
    fast: com.trenapp.ui.screens.fasting.FastState?,
    onOpenFasting: () -> Unit,
    onMoreWater: () -> Unit,
    /** Нормы, достигнутые только что: на их шкалах играет всплеск. */
    burst: Set<DayGoal> = emptySet(),
) {
    val kcal = targets.kcal
    val eaten = t.kcal.roundToInt()
    val left = kcal - eaten
    SoftCard(padding = PaddingValues(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)) {
        Column(Modifier.padding(end = 4.dp)) {
            if (fast != null) {
                com.trenapp.ui.screens.fasting.FastLine(fast, onOpenFasting)
                androidx.compose.material3.HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${kotlin.math.abs(left)}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (left < 0) Palette.Danger else Palette.Ivory,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (left >= 0) "ккал осталось" else "ккал сверх нормы",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(bottom = 5.dp).weight(1f),
                )
                Text(
                    "$eaten из $kcal",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Meter(
                eaten / kcal.toFloat(),
                if (left < 0) Palette.Danger else Palette.Ivory,
                Modifier.goalBurst(DayGoal.KCAL in burst, Palette.Ivory),
                height = 8.dp,
                animated = true,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiniMacro("Белок", "${t.protein.roundToInt()}/${targets.protein} г", ratio(t.protein, targets.protein), Palette.Protein, Modifier.weight(1f).goalBurst(DayGoal.PROTEIN in burst, Palette.Protein), stacked = true)
                MiniMacro("Жиры", "${t.fat.roundToInt()}/${targets.fat} г", ratio(t.fat, targets.fat), Palette.Fat, Modifier.weight(1f), stacked = true)
                MiniMacro("Углеводы", "${t.carbs.roundToInt()}/${targets.carbs} г", ratio(t.carbs, targets.carbs), Palette.Carbs, Modifier.weight(1f), stacked = true)
                MiniMacro("Клетчатка", "${t.fiber.roundToInt()}/${targets.fiber} г", ratio(t.fiber, targets.fiber), Palette.Fiber, Modifier.weight(1f).goalBurst(DayGoal.FIBER in burst, Palette.Fiber), stacked = true)
            }
            androidx.compose.material3.HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(top = 12.dp))
        }
        // Вода: одна строка; все объёмы, в том числе 250 мл, — в меню за тремя точками.
        val waterDone = water >= targets.waterMl
        Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            // Нажатие лежит отдельным слоем со своей обрезкой: иначе она срезала бы капли всплеска.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Добавить воду", onClick = onMoreWater),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Вода", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${fmt1(water / 1000.0)} из ${fmt1(targets.waterMl / 1000.0)} л",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = waterDone,
                            enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(0.45f, 400f)) + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.fadeOut(),
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Норма выпита",
                                tint = Palette.Water,
                                modifier = Modifier.padding(start = 6.dp).size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Meter(
                        water / targets.waterMl.toFloat(),
                        Palette.Water,
                        Modifier.goalBurst(DayGoal.WATER in burst, Palette.Water, strength = 1.5f),
                        height = 5.dp,
                        animated = true,
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onMoreWater) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "Добавить воду", tint = Palette.Ivory)
                }
            }
        }
        if (drinkWater > 0) {
            Text(
                "Из них $drinkWater мл из напитков в дневнике",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
    }
}

private fun ratio(value: Double, target: Int): Float = if (target > 0) (value / target).toFloat() else 0f

/** Частые объёмы: стакан, банка, бутылки. Остальное — через «Другой объём». */
private val WaterVolumes = listOf(150, 250, 330, 500, 750, 1000)

/** Вода снизу экрана: другие объёмы, свой объём, календарь и «убрать последнюю запись». */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun WaterSheet(
    water: Int,
    target: Int,
    drinkWater: Int,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onOpenCalendar: () -> Unit,
    onDismiss: () -> Unit,
) {
    var custom by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf(false) }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Card,
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, bottom = 16.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Вода", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    Text(
                        "${fmt1(water / 1000.0)} из ${fmt1(target / 1000.0)} л" +
                            if (drinkWater > 0) ", из них $drinkWater мл из напитков" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                IconButton(onClick = { onDismiss(); onOpenCalendar() }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "Календарь воды", tint = Palette.Ivory)
                }
            }
            Spacer(Modifier.height(14.dp))
            FlowRow(
                Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WaterVolumes.forEach { ml ->
                    VolumeChip(if (ml >= 1000) "+${ml / 1000} л" else "+$ml мл") {
                        onAdd(ml)
                        onDismiss()
                    }
                }
                VolumeChip("Другой объём") { custom = true }
            }
            if (water > 0) {
                Spacer(Modifier.height(6.dp))
                QuietLink("Убрать последнюю запись", { undo = true }, Modifier.offset(x = (-6).dp))
            }
        }
    }
    if (undo) {
        ConfirmDialog(
            title = "Убрать последнюю запись воды?",
            text = "Последний добавленный объём пропадёт из дня.",
            confirm = "Убрать",
            destructive = true,
            onConfirm = {
                undo = false
                onUndo()
                onDismiss()
            },
            onDismiss = { undo = false },
        )
    }
    if (custom) {
        var text by remember { mutableStateOf("") }
        val ml = text.toIntOrNull()?.takeIf { it in 10..3000 }
        ConfirmDialog(
            title = "Сколько выпили",
            text = "От 10 до 3000 мл за раз.",
            confirm = "Добавить",
            onConfirm = {
                if (ml != null) {
                    custom = false
                    onAdd(ml)
                    onDismiss()
                }
            },
            onDismiss = { custom = false },
        ) {
            androidx.compose.material3.TextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() }.take(4) },
                singleLine = true,
                placeholder = { Text("Например, 400", color = Palette.TextHint) },
                suffix = { Text("мл", color = Palette.TextSecondary) },
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = Palette.Ivory),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = Palette.CardHigh,
                    unfocusedContainerColor = Palette.CardHigh,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    cursorColor = Palette.Lime,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun VolumeChip(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Palette.CardHighest) {
        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.Ivory)
        }
    }
}

/** Вкладка «Все» в сохранённом состоянии. */
private const val ALL_TAB = "ALL"

/** Вкладки дневника: «Все» (null) и приёмы этого дня. В пост обед есть, только если в него что-то записали. */
internal fun diaryTabs(plan: MealPlan, meals: List<MealEntryEntity>): List<MealType?> = listOf(null) + diaryMeals(plan, meals)

internal fun diaryMeals(plan: MealPlan, meals: List<MealEntryEntity>): List<MealType> =
    MealType.entries.filter { t -> !(plan.fasting && t == MealType.LUNCH && meals.none { it.mealType == t.name }) }

private fun diaryTitle(meal: MealType, plan: MealPlan): String = if (meal == MealType.SUPPLEMENTS) "Спортпит" else plan.title(meal)

/**
 * Следит за нормами сегодняшнего дня и возвращает те, что достигнуты только что. Уже отмеченные помнит
 * хранилище: еду добавляют на другом экране, а повторять всплеск при каждом возвращении незачем.
 */
@Composable
private fun rememberGoalBurst(today: Long): Set<DayGoal> {
    val container = appContainer()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var burst by remember { mutableStateOf<Set<DayGoal>>(emptySet()) }
    LaunchedEffect(today) {
        val store = container.profileStore
        kotlinx.coroutines.flow.combine(store.profile, container.nutrition.totals(today), container.nutrition.water(today)) { p, t, w ->
            DayGoals.reached(NutritionCalculator.targets(p), t.kcal, t.protein, t.fiber, w)
        }.distinctUntilChanged().collect { reached ->
            val before = store.goalsReached(today)
            val names = reached.map { it.name }.toSet()
            if (names == before) return@collect
            store.setGoalsReached(today, names)
            val fresh = reached.filter { it.name !in before }.toSet()
            if (fresh.isEmpty()) return@collect
            // Меню воды или экран продукта сначала закрываются, иначе всплеска не видно.
            kotlinx.coroutines.delay(450)
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
            burst = fresh
            kotlinx.coroutines.delay(GOAL_BURST_MS + 200L)
            burst = emptySet()
        }
    }
    return burst
}

/** Вкладки дневника: «Все» закреплена слева, приёмы пищи прокручиваются вбок, выбранный всегда виден. */
@Composable
private fun DiaryTabs(tabs: List<MealType?>, selected: MealType?, plan: MealPlan, onSelect: (MealType?) -> Unit) {
    val meals = tabs.filterNotNull()
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val index = meals.indexOf(selected)
    LaunchedEffect(index) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
    Row(
        // Поле страницы справа — 16 dp: ряд выходит за него, чтобы не обрываться раньше края экрана.
        Modifier.layout { measurable, constraints ->
            val extra = 16.dp.roundToPx()
            val width = constraints.maxWidth + extra
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterPill("Все", selected == null, { onSelect(null) })
        Spacer(Modifier.width(8.dp))
        androidx.compose.foundation.lazy.LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 16.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(meals, key = { it.name }) { m -> FilterPill(diaryTitle(m, plan), m == selected, { onSelect(m) }) }
        }
    }
}

/** Один приём пищи на своей вкладке: всё записанное сразу раскрыто. */
@Composable
private fun MealCard(
    meal: MealType,
    entries: List<MealEntryEntity>,
    day: Long,
    plan: MealPlan,
    onAdd: () -> Unit,
    onEdit: (MealEntryEntity) -> Unit,
) {
    val title = diaryTitle(meal, plan)
    SoftCard(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
        Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                if (entries.isNotEmpty() && meal != MealType.SUPPLEMENTS) {
                    Text(mealSummary(entries), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            if (entries.sumOf { it.kcal } >= 1) {
                Text(
                    "${entries.sumOf { it.kcal }.roundToInt()} ккал",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Добавить: ${title.lowercase()}", tint = Palette.Ivory)
            }
        }
        if (entries.isEmpty()) {
            Text(
                "Пока ничего не записано",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.clickable(onClick = onAdd).fillMaxWidth().padding(end = 16.dp, bottom = 10.dp),
            )
        } else {
            Spacer(Modifier.height(6.dp))
            DiaryEntries(meal, entries, day, onEdit)
        }
    }
}

/** Записи приёма пищи: название, время и количество, справа калории. */
@Composable
private fun DiaryEntries(meal: MealType, entries: List<MealEntryEntity>, day: Long, onEdit: (MealEntryEntity) -> Unit) {
    val spans = if (meal == MealType.SUPPLEMENTS) com.trenapp.ui.screens.workout.rememberSessionSpans(day) else emptyList()
    entries.forEach { e ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onEdit(e) }
                .heightIn(min = 44.dp)
                .padding(end = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Спортпит: когда принимали относительно тренировки, а не граммы порошка с водой.
                val amount = when {
                    meal == MealType.SUPPLEMENTS -> e.intakeTiming(spans).title
                    e.portion.isNotBlank() -> "${e.portion}, ${fmt1(e.grams)} г"
                    else -> "${fmt1(e.grams)} г"
                }
                Text(
                    e.eatenAt()?.let { "${it.clock()}, $amount" } ?: amount,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
            if (meal != MealType.SUPPLEMENTS || e.kcal >= 1) {
                Text("${e.kcal.roundToInt()}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
        }
    }
}

/** Вкладка «Все»: приёмы пищи одной карточкой. Пустой приём — одна строка с «+». */
@Composable
private fun DiaryCard(
    meals: List<MealEntryEntity>,
    day: Long,
    today: Long,
    plan: MealPlan,
    onAdd: (MealType) -> Unit,
    onEdit: (MealEntryEntity) -> Unit,
) {
    // Ручные «свернуть / развернуть» на этот день; без них работает правило из mealCollapsedByDefault.
    var manual by rememberSaveable(day) { mutableStateOf(mapOf<String, Boolean>()) }
    val now = java.time.LocalTime.now()
    // Спортпит — последняя строка дневника.
    val types = diaryMeals(plan, meals)
    val filled = types.filter { t -> meals.any { it.mealType == t.name } }.toSet()
    SoftCard(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        types.forEachIndexed { i, meal ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(end = 12.dp))
            val entries = meals.filter { it.mealType == meal.name }
            val collapsed = entries.isNotEmpty() &&
                (manual[meal.name] ?: (meal == MealType.SUPPLEMENTS || mealCollapsedByDefault(meal, day, today, now, filled, plan)))
            val title = diaryTitle(meal, plan)
            Column(Modifier.animateContentSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .then(
                            if (entries.isNotEmpty()) {
                                Modifier.clickable(onClickLabel = if (collapsed) "Развернуть" else "Свернуть") {
                                    manual = manual + (meal.name to !collapsed)
                                }
                            } else {
                                Modifier
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                            if (entries.isNotEmpty()) {
                                Icon(
                                    if (collapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = Palette.TextHint,
                                    modifier = Modifier.padding(start = 2.dp).size(20.dp),
                                )
                            }
                        }
                    }
                    if (entries.isNotEmpty() && (meal != MealType.SUPPLEMENTS || entries.sumOf { it.kcal } >= 1)) {
                        Text(
                            "${entries.sumOf { it.kcal }.roundToInt()} ккал",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                        )
                    }
                    IconButton(onClick = { onAdd(meal) }) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Добавить: ${title.lowercase()}", tint = Palette.Ivory)
                    }
                }
                if (collapsed) {
                    // Сводка свёрнутого приёма на всю ширину, под заголовком.
                    Text(
                        if (meal == MealType.SUPPLEMENTS) entries.joinToString(", ") { it.name } else mealSummary(entries),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { manual = manual + (meal.name to false) }
                            .padding(end = 16.dp, bottom = 10.dp),
                    )
                }
                if (!collapsed) {
                    DiaryEntries(meal, entries, day, onEdit)
                    if (entries.isNotEmpty()) Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

/**
 * Свёрнут ли приём пищи, пока его не трогали руками: прошлые дни свёрнуты целиком, сегодня —
 * приём, время которого вышло или после которого уже ели следующий.
 */
internal fun mealCollapsedByDefault(
    meal: MealType,
    day: Long,
    today: Long,
    now: java.time.LocalTime,
    filled: Set<MealType>,
    plan: MealPlan = MealPlan.NORMAL,
): Boolean {
    if (day < today) return true
    if (day > today) return false
    val order = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)
    val idx = order.indexOf(meal)
    if (idx < 0) return now >= (plan.ends[MealType.SNACK] ?: plan.ends.getValue(MealType.DINNER)) // перекус
    if (now >= (plan.ends[meal] ?: return order.drop(idx + 1).any { it in filled })) return true
    return order.drop(idx + 1).any { it in filled }
}

/** «3 продукта: белок 45, жиры 20, углеводы 80 г». */
internal fun mealSummary(entries: List<MealEntryEntity>): String {
    val n = entries.size
    val word = com.trenapp.ui.plural(n, "продукт", "продукта", "продуктов")
    return "$n $word: белок ${entries.sumOf { it.protein }.roundToInt()}, жиры ${entries.sumOf { it.fat }.roundToInt()}, " +
        "углеводы ${entries.sumOf { it.carbs }.roundToInt()} г"
}

@Composable
fun GramsField(value: String, onChange: (String) -> Unit) {
    androidx.compose.material3.TextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
        singleLine = true,
        suffix = { Text("г", color = Palette.TextSecondary) },
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = Palette.Ivory),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.TextFieldDefaults.colors(
            focusedContainerColor = Palette.Card,
            unfocusedContainerColor = Palette.Card,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            cursorColor = Palette.Lime,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
