package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.plural
import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import com.trenapp.ui.components.OneLine
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.FigureText
import androidx.compose.material.icons.rounded.Add
import com.trenapp.ui.theme.Figure
import com.trenapp.domain.FoodKind
import com.trenapp.domain.DaySources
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.fullBleed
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.graphics.Color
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
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.cardRow
import com.trenapp.ui.theme.Look
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dayFormat get() = DateTimeFormatter.ofPattern("d MMMM", I18n.locale)

fun dayTitle(epochDay: Long): String {
    val d = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (d) {
        today -> t("Сегодня, {0}", d.format(dayFormat))
        today.minusDays(1) -> t("Вчера, {0}", d.format(dayFormat))
        else -> d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", I18n.locale)).cap()
    }
}

/** Число с одной цифрой после запятой, без «,0». */
fun fmt1(v: Double): String {
    val r = (v * 10).roundToInt() / 10.0
    return if (r % 1.0 == 0.0) r.toInt().toString() else r.toString().replace('.', I18n.comma)
}

/** Расписание еды на день: в день поста — сухур, ифтар и поздний ужин. */
@Composable
fun rememberMealPlan(day: Long): MealPlan {
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    return remember(fast, day) {
        if (fast.isFastDay(day)) MealPlan.fasting(fast.times(LocalDate.ofEpochDay(day))) else MealPlan.NORMAL
    }
}

/** «Питание» из четырёх разделов: дневник, что съесть под остаток нормы, витамины с минералами и все продукты. */
@Composable
fun NutritionScreen(
    /** 0 — дневник, 1 — что съесть, 2 — нутриенты, 3 — продукты. */
    section: Int,
    onSection: (Int) -> Unit,
    onAddFood: (MealType, Long) -> Unit,
    onOpenFasting: () -> Unit,
    /** День, выбранный в календаре; после показа сообщаем через [onDayShown]. */
    openDay: Long?,
    onDayShown: () -> Unit,
) {
    val clock = com.trenapp.ui.screens.fasting.rememberNow()
    val today = clock.toLocalDate().toEpochDay()
    // День один на «Дневник» и «Нутриенты»: посмотрели вчера в одном — вчера и в другом.
    var day by rememberSaveable { mutableLongStateOf(today) }
    // Наступил новый день, а открыт был «сегодня»: переходим на новый, иначе завтрак запишется во вчера.
    var knownToday by rememberSaveable { mutableLongStateOf(today) }
    if (knownToday != today) {
        if (day == knownToday) day = today
        knownToday = today
    }
    com.trenapp.ui.components.SectionPages(listOf(t("Дневник"), t("Что съесть"), t("Нутриенты"), t("Продукты")), section, onSection) { page ->
        when (page) {
            0 -> Diary(day, { day = it }, clock, onAddFood, onOpenFasting, openDay, onDayShown)
            1 -> FoodAdvicePage()
            2 -> NutrientsPage(day, today) { day = it }
            else -> FoodsPage(day, today)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Diary(
    day: Long,
    onDay: (Long) -> Unit,
    clock: java.time.LocalDateTime,
    onAddFood: (MealType, Long) -> Unit,
    onOpenFasting: () -> Unit,
    openDay: Long?,
    onDayShown: () -> Unit,
) {
    val container = appContainer()
    val repo = container.nutrition
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val t = NutritionCalculator.targets(profile)
    val today = clock.toLocalDate().toEpochDay()
    val list = rememberLazyListState()
    LaunchedEffect(openDay) {
        if (openDay != null) {
            onDay(openDay.coerceAtMost(today))
            // Дата стоит первой строкой: без прокрутки наверх не видно, чей это дневник.
            list.scrollToItem(0)
            onDayShown()
        }
    }
    // null: ещё читается. Список рисуем уже с записями, иначе раскрытый приём теряет место прокрутки.
    val loadedMeals by remember(day) { repo.meals(day) }.collectAsStateWithLifecycle(initialValue = null)
    val meals = loadedMeals.orEmpty()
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
    var picking by rememberSaveable { mutableStateOf(false) }
    var supplementsSheet by remember { mutableStateOf(false) }
    // Какое число дня раскрыто: имя [Nutrient] или KCAL.
    var sources by remember { mutableStateOf<String?>(null) }
    var supplementEditing by remember { mutableStateOf<MealEntryEntity?>(null) }
    val burst = rememberGoalBurst(today)
    // Приём, чьё время сейчас (в пост — сухур, ифтар или поздний ужин): его плюс выделен.
    val current: MealType? = if (day == today) plan.current(clock.toLocalTime()) else null
    var openMeal by rememberSaveable(day) { mutableStateOf<String?>(null) }
    var macros by rememberSaveable { mutableStateOf(false) }
    val addTo: (MealType) -> Unit = { meal -> if (meal == MealType.SUPPLEMENTS) supplementsSheet = true else onAddFood(meal, day) }
    val edit: (MealEntryEntity) -> Unit = { e -> if (e.mealType == MealType.SUPPLEMENTS.name) supplementEditing = e else editing = e }

    if (picking) DayPicker(day, today, t.kcal, onDay, { picking = false })
    if (loadedMeals != null) LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd()),
    ) {
        item(key = "day") {
            DateRow(shortDay(day, today), day < today, { picking = true }, { onDay(day + it) })
        }
        if (fastDay) {
            item(key = "fast") {
                Block(top = 4.dp, cardTop = 6.dp, cardBottom = 6.dp) {
                    com.trenapp.ui.screens.fasting.FastLine(
                        com.trenapp.ui.screens.fasting.fastState(fast, LocalDate.ofEpochDay(day), clock),
                        onOpenFasting,
                    )
                }
            }
        }
        item(key = "sum") {
            val fresh = if (day == today) burst else emptySet()
            val showMacros = macros || DayGoal.FIBER in burst
            Slab(if (Look.flat) Modifier.padding(top = 8.dp, bottom = 14.dp) else Modifier, bottom = 10.dp) {
                val left = t.kcal - totals.kcal.roundToInt()
                LeftAndWater(left, { waterSheet = true }, Modifier.goalBurst(DayGoal.KCAL in fresh, Palette.Ivory, 1.4f))
                Column(Modifier.wideClick(label = t("Откуда пришло")) { sources = "KCAL" }.padding(top = 4.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (left >= 0) t("ккал осталось") else t("ккал сверх нормы"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight(500),
                                color = Palette.Ivory,
                                modifier = Modifier.padding(end = 12.dp).alignByBaseline(),
                            )
                            Text(
                                t("съедено {0} из {1}", totals.kcal.roundToInt(), t.kcal),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextHint,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        OpenArrow()
                    }
                    QuietLine(totals.kcal.toFloat() / t.kcal.coerceAtLeast(1), KcalLine, Modifier.padding(top = 12.dp))
                }
                NormRow(
                    Nutrient.PROTEIN, whole(totals.protein), t.protein.toDouble(), t("г"), { sources = Nutrient.PROTEIN.name },
                    Modifier.goalBurst(DayGoal.PROTEIN in fresh, Palette.Ivory, 1.4f),
                )
                NormRow(
                    Nutrient.WATER, tenth(water / 1000.0), tenth(t.waterMl / 1000.0), t("л"), { sources = Nutrient.WATER.name },
                    Modifier.goalBurst(DayGoal.WATER in fresh, Palette.Water, 1.5f),
                )
                Column(Modifier.animateContentSize()) {
                    if (showMacros) {
                        Column(Modifier.padding(bottom = 6.dp)) {
                            NormRow(Nutrient.FAT, whole(totals.fat), t.fat.toDouble(), t("г"), { sources = Nutrient.FAT.name })
                            NormRow(Nutrient.CARBS, whole(totals.carbs), t.carbs.toDouble(), t("г"), { sources = Nutrient.CARBS.name })
                            NormRow(
                                Nutrient.FIBER, whole(totals.fiber), t.fiber.toDouble(), t("г"), { sources = Nutrient.FIBER.name },
                                Modifier.goalBurst(DayGoal.FIBER in burst && day == today, Palette.Ivory, 1.4f),
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().wideClick(label = if (showMacros) t("Свернуть") else t("Развернуть")) { macros = !macros }.heightIn(min = 46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (showMacros) t("Свернуть") else t("Жиры, углеводы, клетчатка"),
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
        val rows = diaryMeals(plan, meals)
        itemsIndexed(rows, key = { _, it -> it.name }) { i, meal ->
            MealRow(
                place = if (Look.flat) null else (i == 0) to (i == rows.lastIndex),
                meal = meal,
                entries = meals.filter { plan.slot(it.mealType) == meal },
                day = day,
                plan = plan,
                open = openMeal == meal.name,
                now = meal == current,
                onToggle = { openMeal = if (openMeal == meal.name) null else meal.name },
                onAdd = { addTo(meal) },
                onEdit = edit,
            )
        }
        item(key = "more") {
            Block(top = 6.dp, cardTop = 2.dp, cardBottom = 2.dp) {
                com.trenapp.ui.screens.profile.SwitchRow(t("Пост в этот день"), null, fastDay) { on ->
                    if (on) scope.launch { container.profileStore.setFastDay(day, true) } else unfast = true
                }
                if (Look.flat) Hairline()
            }
        }
    }

    // Читаем заранее: лист не вырос бы вслед за строкой «Убрать», которая появилась уже после открытия.
    val lastWater by remember(day) { repo.lastWater(day) }.collectAsStateWithLifecycle(initialValue = null)
    if (waterSheet) {
        WaterSheet(
            water = water,
            target = t.waterMl,
            drinkWater = drinkWater,
            onAdd = { ml -> scope.launch { repo.addWater(day, ml) } },
            last = lastWater,
            onUndo = { id -> scope.launch { repo.removeWater(id) } },
            onDismiss = { waterSheet = false },
        )
    }
    sources?.let { key ->
        val meal: (MealEntryEntity) -> String = { diaryTitle(plan.slot(it.mealType), plan).low() }
        val close = { sources = null }
        val n = Nutrient.entries.firstOrNull { it.name == key }
        when (n) {
            null -> SourcesSheet(
                t("Калории"), t("Съедено {0} из {1}", totals.kcal.roundToInt(), t.kcal), t("ккал"),
                DaySources.of(meals, meal) { it.kcal }, NothingEaten, close,
            )
            Nutrient.WATER -> SourcesSheet(
                n.title, t("Выпито {0} из {1} л", fmt1(water / 1000.0), fmt1(t.waterMl / 1000.0)), t("мл"),
                DaySources.water(meals, water - drinkWater, meal), t("В этот день воды ещё нет. Добавьте её кнопкой «Записать воду»."), close,
            )
            else -> {
                val (have, target) = when (n) {
                    Nutrient.PROTEIN -> totals.protein to t.protein
                    Nutrient.FAT -> totals.fat to t.fat
                    Nutrient.CARBS -> totals.carbs to t.carbs
                    else -> totals.fiber to t.fiber
                }
                SourcesSheet(
                    n.title, t("Съедено {0} из {1} г", have.roundToInt(), target), t("г"),
                    DaySources.of(meals, meal) {
                        when (n) {
                            Nutrient.PROTEIN -> it.protein
                            Nutrient.FAT -> it.fat
                            Nutrient.CARBS -> it.carbs
                            else -> it.fiber
                        }
                    },
                    if (meals.isEmpty()) NothingEaten else t("В записанной еде этого нет."), close,
                )
            }
        }
    }
    if (supplementsSheet) {
        com.trenapp.ui.screens.workout.SupplementsSheet(
            day = day,
            onOther = onAddFood,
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
            title = t("Снять пост в этот день?"),
            text = t("Приёмы пищи снова станут завтраком, обедом и ужином. Записи в дневнике останутся."),
            confirm = t("Снять"),
            onConfirm = {
                unfast = false
                scope.launch { container.profileStore.setFastDay(day, false) }
            },
            onDismiss = { unfast = false },
        )
    }

    deleting?.let { d ->
        ConfirmDialog(
            title = t("Удалить запись?"),
            text = t("{0}, {1} г пропадёт из дневника.", d.name, fmt1(d.grams)),
            confirm = t("Удалить"),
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
internal fun shortDay(epochDay: Long, today: Long): String = when (epochDay) {
    today -> t("Сегодня")
    today - 1 -> t("Вчера")
    else -> LocalDate.ofEpochDay(epochDay).format(dayFormat)
}

private val NothingEaten: String get() = t("В этот день еда ещё не записана.")

/** Остаток калорий и рядом кнопка воды. Еду записывают плюсом в плашке приёма, второй кнопки для неё нет. */
@Composable
private fun LeftAndWater(left: Int, onWater: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FigureText("${kotlin.math.abs(left)}", Figure.calm, Modifier.weight(1f).padding(end = 14.dp), if (left < 0) Palette.Danger else Palette.Big)
        Surface(
            onClick = onWater,
            shape = ControlShape,
            color = if (Look.dark) Palette.CardHighest else Palette.Fill,
            contentColor = if (Look.dark) Palette.TextSecondary else Palette.OnFill,
            modifier = Modifier.heightIn(min = 38.dp),
        ) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text(t("Записать воду"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight(500), maxLines = 1, softWrap = false)
            }
        }
    }
}

private fun whole(v: Double): Double = v.roundToInt().toDouble()

private fun tenth(v: Double): Double = (v * 10).roundToInt() / 10.0

/** Частые объёмы: стакан, банка, бутылки. Остальное — через «Другой объём». */
private val WaterVolumes = listOf(150, 250, 330, 500, 750, 1000)

/** Вода снизу экрана: другие объёмы, свой объём, календарь и «убрать последнюю запись». */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun WaterSheet(
    water: Int,
    target: Int,
    drinkWater: Int,
    /** Последняя вода, записанная кнопкой; null — вся вода дня из напитков. */
    last: com.trenapp.data.db.WaterEntryEntity?,
    onAdd: (Int) -> Unit,
    onUndo: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var custom by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf(false) }
    OnCard {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            Column(Modifier.padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
                Text(t("Вода"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Text(
                    t("{0} из {1} л", fmt1(water / 1000.0), fmt1(target / 1000.0)) +
                        if (drinkWater > 0) t(", из них {0} мл из напитков", drinkWater) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WaterVolumes.forEach { ml ->
                        VolumeChip(if (ml >= 1000) t("+{0} л", ml / 1000) else t("+{0} мл", ml)) {
                            onAdd(ml)
                            onDismiss()
                        }
                    }
                    VolumeChip(t("Другой объём")) { custom = true }
                }
                if (last != null) {
                    Spacer(Modifier.height(6.dp))
                    QuietLink(t("Убрать последнюю запись"), { undo = true }, Modifier.offset(x = (-6).dp))
                }
            }
        }
    }
    if (undo && last != null) {
        ConfirmDialog(
            title = t("Убрать последнюю запись воды?"),
            text = t("Из дня пропадёт запись на {0} мл.", last.ml),
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                undo = false
                onUndo(last.id)
                onDismiss()
            },
            onDismiss = { undo = false },
        )
    }
    if (custom) {
        var text by remember { mutableStateOf("") }
        val ml = text.toIntOrNull()?.takeIf { it in 10..3000 }
        ConfirmDialog(
            title = t("Сколько выпили"),
            text = t("От 10 до 3000 мл за раз."),
            confirm = t("Добавить"),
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
                placeholder = { Text(t("Например, 400"), color = Palette.TextHint) },
                suffix = { Text(t("мл"), color = Palette.TextSecondary) },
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

/** Приёмы этого дня и спортпит. В пост обед есть, только если в него что-то записали. */
internal fun diaryMeals(plan: MealPlan, meals: List<MealEntryEntity>): List<MealType> {
    val used = meals.map { plan.slot(it.mealType) }.toSet()
    return MealType.entries.filter { it in plan.meals || it == MealType.SUPPLEMENTS || it in used }
}

internal fun diaryTitle(meal: MealType, plan: MealPlan): String = if (meal == MealType.SUPPLEMENTS) t("Спортпит") else plan.title(meal)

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

/** Сдвигает начало строки за поле страницы: у стрелки свои пустые края, и без сдвига она стояла бы правее текста. */
internal fun Modifier.bleedStart(by: Dp): Modifier = layout { measurable, constraints ->
    val e = by.roundToPx()
    val p = measurable.measure(constraints.offset(horizontal = e))
    layout((p.width - e).coerceAtLeast(0), p.height) { p.place(-e, 0) }
}

/** На сколько плашка приёма выходит за поля страницы: тогда текст на ней стоит на одной линии со всем экраном. */
private val MealInset = 12.dp

/**
 * Приём пищи отдельной плашкой: рисунок еды, что съедено, калории и стрелка. Нажатие раскрывает записи
 * внутри той же плашки, у пустого — сразу открывает поиск продукта.
 */
@Composable
private fun MealRow(
    /** Первая ли и последняя ли строка на общей карточке; null — у приёма своя плашка. */
    place: Pair<Boolean, Boolean>?,
    meal: MealType,
    entries: List<MealEntryEntity>,
    day: Long,
    plan: MealPlan,
    open: Boolean,
    /** Сейчас время этого приёма. */
    now: Boolean,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (MealEntryEntity) -> Unit,
) {
    val title = diaryTitle(meal, plan)
    val empty = entries.isEmpty()
    // Креатин, омега-3 и витамин D пьют каждый день: пропуск видно, не открывая плашку.
    val due = if (meal == MealType.SUPPLEMENTS && day == LocalDate.now().toEpochDay()) {
        com.trenapp.domain.SupplementGuide.dueText(com.trenapp.ui.screens.workout.rememberDueSupplements())
    } else {
        null
    }
    val expanded = open && !empty
    val kcal = entries.sumOf { it.kcal }
    val picture = when {
        meal == MealType.SUPPLEMENTS -> R.drawable.food_jar
        empty -> R.drawable.food_empty
        else -> FoodArt.ofMeal(entries.map { it.ruName to it.kcal }).drawable()
    }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Column(
        if (place != null) {
            // Просвет до краёв карточки берёт на себя сама строка: подсветка нажатия доходит до них.
            Modifier.cardRow(place.first, place.second).fullBleed(MealInset).fillMaxWidth().clip(ControlShape).animateContentSize()
        } else {
            Modifier
                .padding(bottom = 8.dp)
                .fullBleed(MealInset)
                .fillMaxWidth()
                .clip(ControlShape)
                .background(Palette.Slab)
                .animateContentSize()
        },
    ) {
        if (place != null && !place.first) Hairline(Modifier.padding(horizontal = MealInset))
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = if (empty) t("Добавить: {0}", title.low()) else if (expanded) t("Свернуть") else t("Развернуть"),
                    role = Role.Button,
                ) { if (empty) onAdd() else onToggle() }
                .semantics { if (!empty) stateDescription = if (expanded) t("Развёрнуто") else t("Свёрнуто") }
                .heightIn(min = 70.dp)
                .padding(horizontal = MealInset, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(
                    listOfNotNull(FoodArt.caption(entries.map { it.name }).takeIf { !empty }, due).joinToString(". ").ifEmpty {
                        if (meal == MealType.SUPPLEMENTS) t("Ещё не записано") else t("Ещё не записан")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (empty && due == null) Palette.TextHint else Palette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Image(painterResource(picture), contentDescription = null, modifier = Modifier.size(width = 58.dp, height = 43.dp))
            // Числа и стрелки стоят своими столбцами, поэтому рисунки не сдвигаются от плашки к плашке.
            Box(
                Modifier.padding(start = 8.dp).widthIn(min = 46.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (!empty && (meal != MealType.SUPPLEMENTS || kcal >= 1)) {
                    Text("${kcal.roundToInt()}", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                }
            }
            Icon(
                if (empty) Icons.Rounded.Add else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (empty && now) Palette.Lime else Palette.TextSecondary,
                modifier = Modifier.padding(start = 8.dp).size(24.dp).rotate(turn),
            )
        }
        if (expanded) OnCard(!Look.flat) {
            Column(Modifier.padding(start = MealInset, end = MealInset, bottom = 12.dp)) {
                if (meal != MealType.SUPPLEMENTS) {
                    Text(mealSummary(entries), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
                }
                DiaryEntries(meal, entries, day, onEdit)
                HeaderButton(
                    if (meal == MealType.SUPPLEMENTS) t("Добавить приём") else t("Добавить продукт"),
                    onAdd,
                    Modifier.padding(top = 8.dp),
                    icon = Icons.Rounded.Add,
                )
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
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .wideClick(label = t("Изменить запись")) { onEdit(e) }
                .heightIn(min = 48.dp)
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Спортпит: когда принимали относительно тренировки, а не граммы порошка с водой.
                val amount = when {
                    meal == MealType.SUPPLEMENTS -> e.intakeTiming(spans).title
                    e.portion.isNotBlank() -> t("{0}, {1} г", e.portion, fmt1(e.grams))
                    else -> t("{0} г", fmt1(e.grams))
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
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Palette.TextHint,
                modifier = Modifier.padding(start = 8.dp).size(20.dp),
            )
        }
    }
}

/** «3 продукта: белок 45, жиры 20, углеводы 80 г». */
internal fun mealSummary(entries: List<MealEntryEntity>): String {
    val n = entries.size
    val word = plural(n, "продукт", "продукта", "продуктов")
    return t("{0} {1}: белок {2}, жиры {3}, " +
        "углеводы {4} г", n, word, entries.sumOf { it.protein }.roundToInt(), entries.sumOf { it.fat }.roundToInt(), entries.sumOf { it.carbs }.roundToInt())
}

@Composable
fun GramsField(value: String, onChange: (String) -> Unit) {
    androidx.compose.material3.TextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
        singleLine = true,
        suffix = { Text(t("г"), color = Palette.TextSecondary) },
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
