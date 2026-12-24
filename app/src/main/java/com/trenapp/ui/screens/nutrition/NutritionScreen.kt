package com.trenapp.ui.screens.nutrition

import com.trenapp.ui.components.HeadLine
import com.trenapp.ui.components.capped
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.FactLine
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.FigureText
import androidx.compose.material.icons.rounded.Add
import com.trenapp.ui.theme.Figure
import com.trenapp.domain.FoodKind
import com.trenapp.domain.FoodArt
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.trenapp.R
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.screens.workout.intakeTiming
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import com.trenapp.ui.components.QuietLink
import com.trenapp.domain.MealPlan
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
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
import com.trenapp.domain.DayGoal
import com.trenapp.domain.DayGoals
import com.trenapp.domain.NutritionCalculator
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.GOAL_BURST_MS
import com.trenapp.ui.components.goalBurst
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
    onOpenAdvice: (MealType?) -> Unit,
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
    // Приём, чьё время сейчас (в пост — сухур, ифтар или поздний ужин). В другие дни — первый незаписанный.
    val current: MealType? = if (day == today) plan.current(clock.toLocalTime()) else null
    val logMeal = current
        ?: (if (day == today) null else plan.shares.keys.firstOrNull { m -> meals.none { it.mealType == m.name } })
        ?: MealType.SNACK
    var openMeal by rememberSaveable(day) { mutableStateOf<String?>(null) }
    var macros by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val addTo: (MealType) -> Unit = { meal -> if (meal == MealType.SUPPLEMENTS) supplementsSheet = true else onAddFood(meal, day) }
    val edit: (MealEntryEntity) -> Unit = { e -> if (e.mealType == MealType.SUPPLEMENTS.name) supplementEditing = e else editing = e }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp),
    ) {
        item(key = "day") {
            Row(Modifier.padding(top = 6.dp).offset(x = (-14).dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { day -= 1 }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий день", tint = Palette.Ivory)
                }
                Text(shortDay(day, today), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, maxLines = 1)
                IconButton(onClick = { if (day < today) day += 1 }, enabled = day < today) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующий день",
                        tint = if (day < today) Palette.Ivory else Palette.CardHighest,
                    )
                }
                Spacer(Modifier.weight(1f))
                QuietLink("Другой день", { picking = true }, Modifier.offset(x = 20.dp))
            }
        }
        if (fastDay) {
            item(key = "fast") {
                com.trenapp.ui.screens.fasting.FastLine(
                    com.trenapp.ui.screens.fasting.fastState(fast, LocalDate.ofEpochDay(day), clock),
                    onOpenFasting,
                    Modifier.padding(top = 4.dp),
                )
            }
        }
        item(key = "sum") {
            val fresh = if (day == today) burst else emptySet()
            val showMacros = macros || DayGoal.FIBER in burst
            Slab(Modifier.padding(top = 8.dp, bottom = 14.dp), bottom = 10.dp) {
                val left = t.kcal - totals.kcal.roundToInt()
                LeftAndLog(left, plan.accusative[logMeal] ?: "перекус", { addTo(logMeal) }, Modifier.goalBurst(DayGoal.KCAL in fresh, Palette.Ivory, 1.4f))
                HeadLine(
                    if (left >= 0) "ккал осталось" else "ккал сверх нормы",
                    "съедено ${totals.kcal.roundToInt()} из ${t.kcal}",
                    MaterialTheme.typography.titleSmall,
                    Modifier.padding(top = 4.dp),
                )
                NormLine("Белок", "${totals.protein.roundToInt()}", "из ${t.protein} г", DayGoal.PROTEIN in fresh, Modifier.padding(top = 16.dp))
                FactLine(
                    "Вода", fmt1(water / 1000.0), "из ${fmt1(t.waterMl / 1000.0)} л",
                    Modifier.goalBurst(DayGoal.WATER in fresh, Palette.Water, 1.5f).wideClick(label = "Добавить воду") { waterSheet = true }.padding(vertical = 7.dp),
                    valueColor = if (water > 0) Palette.Ivory else Palette.TextSecondary,
                ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = Palette.TextSecondary) }
                Column(Modifier.animateContentSize()) {
                    if (showMacros) {
                        Column(Modifier.padding(top = 2.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            NormLine("Жиры", "${totals.fat.roundToInt()}", "из ${t.fat} г")
                            NormLine("Углеводы", "${totals.carbs.roundToInt()}", "из ${t.carbs} г")
                            NormLine("Клетчатка", "${totals.fiber.roundToInt()}", "из ${t.fiber} г", DayGoal.FIBER in burst && day == today)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().wideClick(label = if (showMacros) "Свернуть" else "Развернуть") { macros = !macros }.heightIn(min = 46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (showMacros) "Свернуть" else "Жиры, углеводы, клетчатка",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight(500),
                            color = Palette.Ivory,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (showMacros) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Palette.TextHint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        items(diaryMeals(plan, meals), key = { it.name }) { meal ->
            MealRow(
                meal = meal,
                entries = meals.filter { it.mealType == meal.name },
                day = day,
                plan = plan,
                open = openMeal == meal.name,
                line = meal != MealType.entries.first(),
                // Подсказка стоит только у приёма, который сейчас впереди и ещё пуст.
                onAdvice = if (meal == current) ({ onOpenAdvice(meal) }) else null,
                onToggle = { openMeal = if (openMeal == meal.name) null else meal.name },
                onAdd = { addTo(meal) },
                onEdit = edit,
            )
        }
        item(key = "more") {
            Column {
                Hairline()
                com.trenapp.ui.screens.profile.SwitchRow("Пост в этот день", null, fastDay) { on ->
                    if (on) scope.launch { container.profileStore.setFastDay(day, true) } else unfast = true
                }
                Hairline()
                // У пустого ближайшего приёма своя ссылка; когда он уже начат, советы открываются отсюда.
                if (day == today && (current == null || meals.any { it.mealType == current.name })) {
                    ListRow("Что съесть", onClick = { onOpenAdvice(current) })
                    Hairline()
                }
                ListRow("Календарь питания", onClick = onOpenFoodCalendar)
                Hairline()
            }
        }
    }

    if (picking) DayPicker(day, today, onPick = { day = it; picking = false }, onDismiss = { picking = false })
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

/** «Сегодня», «Вчера», «21 декабря». */
private fun shortDay(epochDay: Long, today: Long): String = when (epochDay) {
    today -> "Сегодня"
    today - 1 -> "Вчера"
    else -> LocalDate.ofEpochDay(epochDay).format(dayFormat)
}

/**
 * Остаток калорий и рядом кнопка записи. Когда полное «Записать поздний ужин» рядом с числом
 * не помещается, на кнопке остаётся «Записать»: перенос оторвал бы число от подписи под ним.
 */
@Composable
private fun LeftAndLog(left: Int, meal: String, onLog: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val number = "${kotlin.math.abs(left)}"
    val figure = Figure.huge.capped()
    val button = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gaps = with(LocalDensity.current) { 52.dp.roundToPx() }
        val fits = measurer.measure(number, figure).size.width + measurer.measure("Записать $meal", button).size.width + gaps <= constraints.maxWidth
        Row(verticalAlignment = Alignment.CenterVertically) {
            FigureText(number, Figure.huge, Modifier.weight(1f).padding(end = 14.dp), if (left < 0) Palette.Danger else Palette.Big)
            PillButton(if (fits) "Записать $meal" else "Записать", onLog, compact = true)
        }
    }
}

/** Норма дня строкой; когда она только что набрана, под ней играет всплеск. */
@Composable
private fun NormLine(label: String, value: String, of: String, burst: Boolean = false, modifier: Modifier = Modifier) =
    FactLine(label, value, of, modifier.goalBurst(burst, Palette.Ivory, 1.4f).padding(vertical = 5.dp))

/** Любой прошедший день дневника. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(day: Long, today: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val dayMs = 86_400_000L
    // Календарь всегда по-русски и с понедельника, даже если язык телефона другой.
    val state = remember {
        androidx.compose.material3.DatePickerState(
            locale = Locale.forLanguageTag("ru"),
            initialSelectedDateMillis = day * dayMs,
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= today * dayMs
            },
        )
    }
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { state.selectedDateMillis?.let { onPick(it / dayMs) } ?: onDismiss() }) {
                Text("Открыть", color = Palette.Lime)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Отмена", color = Palette.TextSecondary) } },
        colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Palette.CardHigh),
    ) {
        androidx.compose.material3.DatePicker(
            state = state,
            showModeToggle = false,
            title = null,
            headline = {
                Text(
                    state.selectedDateMillis?.let { LocalDate.ofEpochDay(it / dayMs).format(dayFormat) } ?: "Выберите день",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.Ivory,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 12.dp),
                )
            },
        )
    }
}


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
        Column(Modifier.padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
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
                shape = ControlShape,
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
    Surface(onClick = onClick, shape = ControlShape, color = Palette.CardHighest) {
        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.Ivory)
        }
    }
}

/** Приёмы этого дня. В пост обед есть, только если в него что-то записали. */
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

/**
 * Приём пищи строкой: рисунок еды, что съедено и калории. Нажатие раскрывает записи, у пустого — сразу
 * открывает поиск продукта.
 */
@Composable
private fun MealRow(
    meal: MealType,
    entries: List<MealEntryEntity>,
    day: Long,
    plan: MealPlan,
    open: Boolean,
    line: Boolean,
    onAdvice: (() -> Unit)?,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (MealEntryEntity) -> Unit,
) {
    val title = diaryTitle(meal, plan)
    val empty = entries.isEmpty()
    val expanded = open && !empty
    val kcal = entries.sumOf { it.kcal }
    val picture = when {
        meal == MealType.SUPPLEMENTS -> R.drawable.food_jar
        empty -> R.drawable.food_empty
        else -> FoodArt.ofMeal(entries.map { it.name to it.kcal }).drawable()
    }
    Column(Modifier.animateContentSize()) {
        if (line) Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .wideClick(label = if (empty) "Добавить: ${title.lowercase()}" else if (expanded) "Свернуть" else "Развернуть") { if (empty) onAdd() else onToggle() }
                .heightIn(min = 76.dp)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (empty) Palette.TextSecondary else Palette.Ivory)
                Text(
                    if (empty) "Ещё не записан" + (if (meal == MealType.SUPPLEMENTS) "о" else "") else FoodArt.caption(entries.map { it.name }),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (empty) Palette.TextHint else Palette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (empty && onAdvice != null) {
                QuietLink("Что съесть", onAdvice, Modifier.offset(x = 6.dp), color = Palette.Lime)
            } else {
                Image(painterResource(picture), contentDescription = null, modifier = Modifier.size(width = 58.dp, height = 43.dp))
                // Числа и плюсы стоят одним столбцом, поэтому рисунки не сдвигаются от строки к строке.
                Box(
                    Modifier.padding(start = 10.dp).widthIn(min = 56.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    when {
                        empty -> Icon(Icons.Rounded.Add, contentDescription = null, tint = Palette.TextSecondary)
                        meal == MealType.SUPPLEMENTS && kcal < 1 -> Unit
                        else -> Text("${kcal.roundToInt()}", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    }
                }
            }
        }
        if (expanded) {
            Column(Modifier.padding(bottom = 12.dp)) {
                if (meal != MealType.SUPPLEMENTS) {
                    Text(mealSummary(entries), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
                }
                DiaryEntries(meal, entries, day, onEdit)
                QuietLink("Добавить продукт".takeIf { meal != MealType.SUPPLEMENTS } ?: "Добавить приём", onAdd, Modifier.offset(x = (-6).dp), color = Palette.Lime)
            }
        }
    }
}

private fun FoodKind.drawable(): Int = when (this) {
    FoodKind.BOWL -> R.drawable.food_bowl
    FoodKind.GRAIN -> R.drawable.food_grain
    FoodKind.SOUP -> R.drawable.food_soup
    FoodKind.PLATE -> R.drawable.food_plate
    FoodKind.FISH -> R.drawable.food_fish
    FoodKind.EGG -> R.drawable.food_egg
    FoodKind.FRUIT -> R.drawable.food_fruit
    FoodKind.VEG -> R.drawable.food_veg
    FoodKind.SALAD -> R.drawable.food_salad
    FoodKind.BREAD -> R.drawable.food_bread
    FoodKind.DAIRY -> R.drawable.food_dairy
    FoodKind.PASTA -> R.drawable.food_pasta
    FoodKind.SWEET -> R.drawable.food_sweet
    FoodKind.DRINK -> R.drawable.food_drink
    FoodKind.NUTS -> R.drawable.food_nuts
    FoodKind.JAR -> R.drawable.food_jar
}

/** Записи приёма пищи: название, время и количество, справа калории. */
@Composable
private fun DiaryEntries(meal: MealType, entries: List<MealEntryEntity>, day: Long, onEdit: (MealEntryEntity) -> Unit) {
    val spans = if (meal == MealType.SUPPLEMENTS) com.trenapp.ui.screens.workout.rememberSessionSpans(day) else emptyList()
    entries.forEach { e ->
        Row(
            Modifier
                .fillMaxWidth()
                .wideClick(label = "Изменить запись") { onEdit(e) }
                .heightIn(min = 48.dp)
                .padding(vertical = 5.dp),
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
        shape = ControlShape,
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
