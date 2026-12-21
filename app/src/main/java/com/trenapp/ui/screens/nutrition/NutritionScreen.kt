package com.trenapp.ui.screens.nutrition

import androidx.compose.foundation.clickable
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
import com.trenapp.domain.MealIntake
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.NutritionCoach
import com.trenapp.domain.NutritionTargets
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.theme.Palette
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

@Composable
fun NutritionScreen(
    onAddFood: (MealType, Long) -> Unit,
    onOpenWaterCalendar: () -> Unit,
    onOpenFoodCalendar: () -> Unit,
    onOpenSupplementCalendar: () -> Unit,
    onOpenAdvice: () -> Unit,
) {
    val container = appContainer()
    val repo = container.nutrition
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val t = NutritionCalculator.targets(profile)
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val today = LocalDate.now().toEpochDay()
    val meals by remember(day) { repo.meals(day) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val totals by remember(day) { repo.totals(day) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val water by remember(day) { repo.water(day) }.collectAsStateWithLifecycle(initialValue = 0)
    val drinkWater by remember(day) { repo.drinkWater(day) }.collectAsStateWithLifecycle(initialValue = 0)
    val yesterdayTotals by remember(day) { repo.totals(day - 1) }.collectAsStateWithLifecycle(initialValue = DayTotals())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<MealEntryEntity?>(null) }
    var deleting by remember { mutableStateOf<MealEntryEntity?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Питание", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(dayTitle(day), style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
                }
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
        }
        item { SummaryCard(totals, t, water, drinkWater) }
        item {
            DiaryCard(
                meals = meals,
                day = day,
                today = today,
                onAdd = { meal -> onAddFood(meal, day) },
                onEdit = { editing = it },
            )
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
            )
            item {
                NextMealCard(
                    hint = hints.firstOrNull { it.kind == CoachKind.MEAL },
                    others = hints.filter { it.kind != CoachKind.MEAL },
                    onOpenAll = onOpenAdvice,
                )
            }
        }
        item {
            WaterCard(
                water = water,
                onAdd = { ml -> scope.launch { repo.addWater(day, ml) } },
                onUndo = { scope.launch { repo.undoWater(day) } },
                onOpenCalendar = onOpenWaterCalendar,
            )
        }
        item {
            com.trenapp.ui.screens.workout.DaySupplementsCard(
                day = day,
                entries = meals.filter { it.mealType == MealType.SUPPLEMENTS.name },
                onOther = onAddFood,
                onOpenCalendar = onOpenSupplementCalendar,
                onEditPortion = { editing = it },
            )
        }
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
            onSave = { grams, portion, values, saveToFood, at ->
                editing = null
                scope.launch {
                    val id = e.foodId
                    if (saveToFood && values != null && id != null) repo.saveFoodValues(id, values)
                    repo.updateEntry(e.id, grams, portion, values, at)
                }
            },
            onDelete = {
                editing = null
                deleting = e
            },
        )
    }
}

@Composable
private fun SummaryCard(t: DayTotals, targets: NutritionTargets, water: Int, drinkWater: Int) {
    val kcal = targets.kcal
    val eaten = t.kcal.roundToInt()
    val left = kcal - eaten
    SoftCard {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${kotlin.math.abs(left)}",
                style = MaterialTheme.typography.displayMedium,
                color = if (left < 0) Palette.Danger else Palette.Ivory,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (left >= 0) "ккал осталось" else "ккал сверх нормы",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Text("Съедено $eaten из $kcal ккал", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Spacer(Modifier.height(12.dp))
        Meter(eaten / kcal.toFloat(), if (left < 0) Palette.Danger else Palette.Ivory, height = 10.dp)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MacroCell("Белок", t.protein, targets.protein, Palette.Protein, Modifier.weight(1f))
            MacroCell("Жиры", t.fat, targets.fat, Palette.Fat, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MacroCell("Углеводы", t.carbs, targets.carbs, Palette.Carbs, Modifier.weight(1f))
            MacroCell("Клетчатка", t.fiber, targets.fiber, Palette.Fiber, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        MacroCell(
            "Вода",
            water / 1000.0,
            0,
            Palette.Water,
            valueText = "${fmt1(water / 1000.0)} из ${fmt1(targets.waterMl / 1000.0)} л",
            fraction = water / targets.waterMl.toFloat(),
        )
        if (drinkWater > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Из них ${drinkWater} мл из напитков в дневнике",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
            )
        }
    }
}

/** Компактная строка нормы: название, «съедено из нормы» и тонкая шкала под ними. */
@Composable
private fun MacroCell(
    label: String,
    value: Double,
    target: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    valueText: String = "${value.roundToInt()} / $target г",
    fraction: Float = if (target > 0) (value / target).toFloat() else 0f,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f), maxLines = 1)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Meter(fraction, color)
    }
}

/** Частые объёмы: стакан, банка, бутылки. Остальное — через «Другой объём». */
private val WaterVolumes = listOf(150, 250, 330, 500, 750, 1000)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaterCard(
    water: Int,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    var custom by remember { mutableStateOf(false) }
    // «Отменить» видно только несколько секунд после добавления: для случайного нажатия.
    var undoVisible by remember { mutableStateOf(false) }
    var addedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(addedAt) {
        if (addedAt > 0) {
            undoVisible = true
            kotlinx.coroutines.delay(8_000)
            undoVisible = false
        }
    }
    val add: (Int) -> Unit = { ml ->
        onAdd(ml)
        addedAt = System.currentTimeMillis()
    }
    SoftCard(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Выпить воды", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenCalendar) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = "Календарь воды", tint = Palette.Ivory)
            }
        }
        FlowRow(
            Modifier.padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WaterVolumes.forEach { ml ->
                VolumeChip(if (ml >= 1000) "+${ml / 1000} л" else "+$ml") { add(ml) }
            }
            VolumeChip("Другой объём") { custom = true }
            if (water > 0 && undoVisible) {
                Surface(onClick = { undoVisible = false; onUndo() }, shape = CircleShape, color = Palette.CardHighest, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Отменить последнюю запись воды", tint = Palette.Ivory)
                    }
                }
            }
        }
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
                    add(ml)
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
                    focusedContainerColor = Palette.Card,
                    unfocusedContainerColor = Palette.Card,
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

/** Дневник дня: все приёмы пищи одной карточкой. Пустой приём — одна строка с «+». */
@Composable
private fun DiaryCard(
    meals: List<MealEntryEntity>,
    day: Long,
    today: Long,
    onAdd: (MealType) -> Unit,
    onEdit: (MealEntryEntity) -> Unit,
) {
    // Ручные «свернуть / развернуть» на этот день; без них работает правило из mealCollapsedByDefault.
    var manual by rememberSaveable(day) { mutableStateOf(mapOf<String, Boolean>()) }
    val now = java.time.LocalTime.now()
    val types = MealType.entries.filter { it != MealType.SUPPLEMENTS }
    val filled = types.filter { t -> meals.any { it.mealType == t.name } }.toSet()
    SoftCard(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        types.forEachIndexed { i, meal ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(end = 12.dp))
            val entries = meals.filter { it.mealType == meal.name }
            val collapsed = entries.isNotEmpty() &&
                (manual[meal.name] ?: mealCollapsedByDefault(meal, day, today, now, filled))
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
                            Text(meal.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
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
                    if (entries.isNotEmpty()) {
                        Text(
                            "${entries.sumOf { it.kcal }.roundToInt()} ккал",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                        )
                    }
                    IconButton(onClick = { onAdd(meal) }) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Добавить: ${meal.title.lowercase()}", tint = Palette.Ivory)
                    }
                }
                if (collapsed) {
                    // Сводка свёрнутого приёма на всю ширину, под заголовком.
                    Text(
                        mealSummary(entries),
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
                                val amount = if (e.portion.isNotBlank()) "${e.portion}, ${fmt1(e.grams)} г" else "${fmt1(e.grams)} г"
                                Text(
                                    e.eatenAt()?.let { "${it.clock()}, $amount" } ?: amount,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                            Text("${e.kcal.roundToInt()}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                        }
                    }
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
): Boolean {
    if (day < today) return true
    if (day > today) return false
    val order = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)
    val idx = order.indexOf(meal)
    if (idx < 0) return now >= NutritionCoach.mealEnds.getValue(MealType.DINNER) // перекус
    if (now >= NutritionCoach.mealEnds.getValue(meal)) return true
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
