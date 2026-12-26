package com.trenapp.ui.screens.nutrition

import com.trenapp.ui.components.OnCard
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.trenapp.data.model.MealType
import com.trenapp.domain.MealPlan
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.repo.Per100
import com.trenapp.data.repo.atTime
import com.trenapp.data.repo.eatenAt
import com.trenapp.data.repo.per100
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

fun LocalTime.clock(): String = format(clockFormat)

/**
 * Строка «Во сколько: 13:05». По нажатию открывается ввод времени.
 * Пока время не указано (запись задним числом), показывает «не указано».
 */
@Composable
fun TimeRow(time: LocalTime?, onChange: (LocalTime) -> Unit, label: String = "Во сколько") {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
        Surface(onClick = { picking = true }, shape = ControlShape, color = Palette.CardHighest) {
            Row(
                Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.padding(end = 6.dp))
                Text(
                    time?.clock() ?: "не указано",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (time != null) Palette.Ivory else Palette.TextSecondary,
                )
            }
        }
    }
    if (picking) {
        TimeDialog(
            initial = time ?: LocalTime.now(),
            onDismiss = { picking = false },
            onPick = {
                picking = false
                onChange(it)
            },
        )
    }
}

/**
 * Строка «Приём пищи: Ужин». По нажатию — список приёмов этого дня, чтобы перенести запись,
 * например из ужина в обед. В пост это сухур, ифтар, перекус и поздний ужин.
 */
@Composable
fun MealRow(meal: MealType, plan: MealPlan, onChange: (MealType) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // Спортпит ведётся отдельно; обед в пост не планируется, но запись из него можно вернуть в план.
    val options = MealType.entries.filter { it in plan.meals || (it == meal && it != MealType.SUPPLEMENTS) }
    // При очень крупном шрифте выбор уходит под подпись, а не ломает её по слогам.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Приём пищи", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, modifier = Modifier.padding(end = 8.dp))
        Box {
            Surface(onClick = { open = true }, shape = ControlShape, color = Palette.CardHighest) {
                Row(
                    Modifier.heightIn(min = 40.dp).padding(start = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(plan.title(meal), style = MaterialTheme.typography.labelLarge, color = Palette.Ivory)
                    Icon(
                        Icons.Rounded.ExpandMore,
                        contentDescription = "Перенести в другой приём пищи",
                        tint = Palette.TextSecondary,
                        modifier = Modifier.padding(start = 2.dp).size(18.dp),
                    )
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Palette.CardHigh) {
                options.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(plan.title(m), color = Palette.Ivory) },
                        trailingIcon = if (m == meal) {
                            { Icon(Icons.Rounded.Check, contentDescription = "Сейчас здесь", tint = Palette.Ivory) }
                        } else null,
                        onClick = {
                            open = false
                            onChange(m)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    OnCard {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Palette.Card,
            shape = MaterialTheme.shapes.large,
            title = { Text("Во сколько", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
            text = {
                TimeInput(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        timeSelectorSelectedContainerColor = Palette.CardHighest,
                        timeSelectorUnselectedContainerColor = Palette.Card,
                        timeSelectorSelectedContentColor = Palette.Ivory,
                        timeSelectorUnselectedContentColor = Palette.Ivory,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) {
                    Text("Готово", style = MaterialTheme.typography.labelLarge, color = Palette.Lime)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                }
            },
        )
    }
}

/** «, клетчатка 2,4 г» — только если она есть. */
fun fiberNote(fiber: Double): String = if (fiber >= 0.05) ", клетчатка ${fmt1(fiber)} г" else ""

/** Черновик КБЖУ на 100 г: строки полей ввода и разбор в числа. */
@Stable
class MacroDraft(val initial: Per100) {
    var kcal by mutableStateOf(fmt1(initial.kcal))
    var protein by mutableStateOf(fmt1(initial.protein))
    var fat by mutableStateOf(fmt1(initial.fat))
    var carbs by mutableStateOf(fmt1(initial.carbs))
    var fiber by mutableStateOf(if (initial.fiber > 0) fmt1(initial.fiber) else "")

    private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it <= 1000 }

    /** Разобранные значения; null — где-то пусто или не число. */
    val value: Per100?
        get() {
            val k = num(kcal) ?: return null
            val p = num(protein)?.takeIf { it <= 100 } ?: return null
            val f = num(fat)?.takeIf { it <= 100 } ?: return null
            val c = num(carbs)?.takeIf { it <= 100 } ?: return null
            // Клетчатку пишут не на всех этикетках: пустое поле — ноль.
            val fi = if (fiber.isBlank()) 0.0 else num(fiber)?.takeIf { it <= 100 } ?: return null
            return Per100(k, p, f, c, fi)
        }

    val changed: Boolean
        get() = value?.let {
            abs(it.kcal - initial.kcal) > 0.05 || abs(it.protein - initial.protein) > 0.05 ||
                abs(it.fat - initial.fat) > 0.05 || abs(it.carbs - initial.carbs) > 0.05 ||
                abs(it.fiber - initial.fiber) > 0.05
        } ?: false
}

/**
 * Поля КБЖУ на 100 г. Если калории заметно расходятся с белками, жирами и углеводами,
 * подсказывает, сколько выходит по ним: частая ошибка при переписывании этикетки.
 */
@Composable
fun MacroEditor(
    draft: MacroDraft,
    canRemember: Boolean,
    rememberForFood: Boolean,
    onRememberChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("На 100 г, как на этикетке", style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
        SmallField("Калории, ккал", draft.kcal, { draft.kcal = it.numeric() }, KeyboardType.Decimal)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallField("Белки", draft.protein, { draft.protein = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
            SmallField("Жиры", draft.fat, { draft.fat = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
            SmallField("Углев.", draft.carbs, { draft.carbs = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallField("Клетчатка", draft.fiber, { draft.fiber = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
        val v = draft.value
        if (v == null) {
            Text(
                "Заполните калории, белки, жиры и углеводы числами. Клетчатку можно оставить пустой.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Danger,
            )
        } else if (draft.changed) {
            // Только для введённых значений: у овощей клетчатка и так даёт расхождение в базе.
            val byMacros = v.protein * 4 + v.fat * 9 + v.carbs * 4
            if (byMacros > 20 && abs(byMacros - v.kcal) > byMacros * 0.2) {
                Text(
                    "По белкам, жирам и углеводам выходит около ${byMacros.roundToInt()} ккал. Проверьте калории.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Fat,
                )
            }
        }
        if (canRemember) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Запомнить для продукта", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                    Text(
                        if (rememberForFood) "В следующий раз будут эти значения" else "Только для этой записи",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                Switch(checked = rememberForFood, onCheckedChange = onRememberChange, colors = switchColors())
            }
        }
    }
}

@Composable
fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Palette.Ground,
    checkedTrackColor = Palette.Ivory,
    uncheckedThumbColor = Palette.TextSecondary,
    uncheckedTrackColor = Palette.CardHighest,
    uncheckedBorderColor = Palette.CardHighest,
)

/** Тихая текстовая ссылка внутри окна: «Поправить КБЖУ», «Удалить запись». */
@Composable
fun DialogLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Palette.TextHint,
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 10.dp),
    )
}

/** Что собрали в окне добавления продукта. */
data class AmountResult(
    val grams: Double,
    /** КБЖУ на 100 г, если их поправили; null — как у продукта. */
    val values: Per100?,
    /** Сохранить поправленные КБЖУ в продукт. */
    val saveToFood: Boolean,
    /** Когда съели; null — сейчас. */
    val at: Long?,
)

/**
 * Сколько съели: штуки или граммы, во сколько, и при желании свои КБЖУ по этикетке.
 * @param initialGrams порция по умолчанию; null — одна штука или 100 г
 */
@Composable
fun AmountDialog(
    food: FoodEntity,
    day: Long,
    onDismiss: () -> Unit,
    onConfirm: (AmountResult) -> Unit,
    initialGrams: Double? = null,
    confirm: String = "Добавить",
    note: String? = null,
) {
    val start = initialGrams ?: if (food.servingGrams > 0) food.servingGrams else 100.0
    // Есть штуки — начинаем с одной штуки, граммы пересчитаются сами.
    var grams by remember(food.id) { mutableStateOf(fmt1(start)) }
    val today = LocalDate.now().toEpochDay()
    var time by remember(food.id) { mutableStateOf(if (day == today) LocalTime.now().withSecond(0).withNano(0) else null) }
    var timeTouched by remember(food.id) { mutableStateOf(false) }
    var editing by remember(food.id) { mutableStateOf(false) }
    val draft = remember(food.id) { MacroDraft(food.per100) }
    var saveToFood by remember(food.id) { mutableStateOf(true) }
    val g = grams.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 5000 }
    val values = if (editing) draft.value else food.per100
    val p = if (g != null && values != null) values.portion(g) else null
    ConfirmDialog(
        title = food.name,
        text = when {
            g == null -> "Введите вес порции в граммах"
            p == null -> "Проверьте калории и БЖУ"
            else -> "${p.kcal.roundToInt()} ккал: белки ${fmt1(p.protein)} г, жиры ${fmt1(p.fat)} г, углеводы ${fmt1(p.carbs)} г" +
                fiberNote(p.fiber) +
                (if (food.waterPer100 > 0) ". В воду за день: +${(food.waterPer100 * g / 100).roundToInt()} мл" else "")
        },
        confirm = confirm,
        onConfirm = {
            if (g != null && values != null) {
                val custom = editing && draft.changed
                onConfirm(
                    AmountResult(
                        grams = g,
                        values = if (custom) values else null,
                        saveToFood = custom && saveToFood,
                        at = time?.takeIf { timeTouched || day != today }?.let { atTime(day, it) },
                    ),
                )
            }
        },
        onDismiss = onDismiss,
    ) {
        Column {
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                Spacer(Modifier.height(12.dp))
            }
            if (food.servingGrams > 0 && food.servingName.isNotBlank()) {
                PiecesStepper(food.servingName, food.servingGrams, g) { grams = it }
                Spacer(Modifier.height(12.dp))
            }
            GramsField(grams) { grams = it }
            Spacer(Modifier.height(12.dp))
            if (food.waterPer100 > 0) {
                DrinkVolumes(g) { grams = it }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50.0, 100.0, 200.0).filter { it != food.servingGrams }.forEach { v ->
                        FilterPill("${v.toInt()} г", g == v, { grams = fmt1(v) })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TimeRow(time, onChange = { time = it; timeTouched = true })
            if (editing) {
                Spacer(Modifier.height(8.dp))
                MacroEditor(draft, canRemember = true, rememberForFood = saveToFood, onRememberChange = { saveToFood = it })
            } else {
                DialogLink("Поправить калории и БЖУ", { editing = true })
            }
        }
    }
}

/**
 * Правка записи дневника: вес или штуки, время, приём пищи, КБЖУ. Удаление спрятано в тихую
 * ссылку и спрашивает подтверждение отдельно. Без [plan] (запись спортпита) приём пищи не меняется.
 */
@Composable
fun EntryEditDialog(
    e: MealEntryEntity,
    food: FoodEntity?,
    onDismiss: () -> Unit,
    onSave: (grams: Double, portion: String, values: Per100?, saveToFood: Boolean, at: Long?, meal: MealType?) -> Unit,
    onDelete: () -> Unit,
    plan: MealPlan? = null,
) {
    val startMeal = (plan ?: MealPlan.NORMAL).slot(e.mealType)
    var meal by remember(e.id) { mutableStateOf(startMeal) }
    var grams by remember(e.id) { mutableStateOf(fmt1(e.grams)) }
    var time by remember(e.id) { mutableStateOf(e.eatenAt()) }
    var timeTouched by remember(e.id) { mutableStateOf(false) }
    var editing by remember(e.id) { mutableStateOf(false) }
    val initial = e.per100 ?: Per100(0.0, 0.0, 0.0, 0.0)
    val draft = remember(e.id) { MacroDraft(initial) }
    var saveToFood by remember(e.id) { mutableStateOf(false) }
    // Значения записи совпадают с продуктом: по умолчанию предлагаем поправить и продукт.
    LaunchedEffect(food?.id) {
        if (food != null) {
            val same = abs(food.kcal - initial.kcal) < 1 && abs(food.protein - initial.protein) < 0.5
            saveToFood = same
        }
    }
    val g = grams.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 5000 }
    val values = if (editing) draft.value else initial
    val p = if (g != null && values != null) values.portion(g) else null
    val f = food?.takeIf { it.servingGrams > 0 && it.servingName.isNotBlank() }
    ConfirmDialog(
        title = e.name,
        text = when {
            g == null -> "Введите вес порции"
            p == null -> "Проверьте калории и БЖУ"
            else -> "${p.kcal.roundToInt()} ккал: белки ${fmt1(p.protein)} г, жиры ${fmt1(p.fat)} г, углеводы ${fmt1(p.carbs)} г" +
                fiberNote(p.fiber)
        },
        confirm = "Сохранить",
        onConfirm = {
            if (g != null && values != null) {
                val custom = editing && draft.changed
                onSave(
                    g,
                    f?.let { portionLabel(g, it.servingName, it.servingGrams) }.orEmpty(),
                    if (custom) values else null,
                    custom && saveToFood && food != null,
                    if (timeTouched) time?.let { atTime(e.epochDay, it) } else null,
                    meal.takeIf { it != startMeal },
                )
            }
        },
        onDismiss = onDismiss,
    ) {
        Column {
            if (f != null) {
                PiecesStepper(f.servingName, f.servingGrams, g) { grams = it }
                Spacer(Modifier.height(12.dp))
            }
            GramsField(grams) { grams = it }
            if (food != null && food.waterPer100 > 0) {
                Spacer(Modifier.height(12.dp))
                DrinkVolumes(g) { grams = it }
            }
            Spacer(Modifier.height(8.dp))
            TimeRow(time, onChange = { time = it; timeTouched = true })
            val m = meal
            if (plan != null && m != MealType.SUPPLEMENTS) {
                MealRow(m, plan) { meal = it }
            }
            if (editing) {
                Spacer(Modifier.height(8.dp))
                MacroEditor(draft, canRemember = food != null, rememberForFood = saveToFood, onRememberChange = { saveToFood = it })
            }
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow {
                if (!editing) DialogLink("Поправить калории и БЖУ", { editing = true }, Modifier.padding(end = 12.dp))
                DialogLink("Удалить запись", onDelete)
            }
        }
    }
}

/** Быстрый объём напитка: стакан, банка, бутылка. Дневник хранит граммы, миллилитр напитка считаем за грамм. */
@Composable
private fun DrinkVolumes(grams: Double?, onGrams: (String) -> Unit) {
    // Поровну и с узкими полями: при крупном шрифте «500 мл» не рвётся на две строки.
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(250.0, 330.0, 500.0).forEach { v ->
            FilterPill("${v.toInt()} мл", grams == v, { onGrams(fmt1(v)) }, Modifier.weight(1f), inset = 8.dp)
        }
    }
}

internal fun String.numeric() = filter { it.isDigit() || it == ',' || it == '.' }.take(6)

@Composable
internal fun SmallField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    type: KeyboardType,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = type,
            capitalization = if (type == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        shape = ControlShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.CardHigh,
            unfocusedContainerColor = Palette.CardHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedLabelColor = Palette.TextSecondary,
            unfocusedLabelColor = Palette.TextSecondary,
            cursorColor = Palette.Lime,
            focusedTextColor = Palette.Ivory,
            unfocusedTextColor = Palette.Ivory,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
