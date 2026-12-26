package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.cap
import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.QuietLink
import com.trenapp.domain.FoodJsonResult
import com.trenapp.domain.FoodJson
import com.trenapp.domain.FoodDraft
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.model.MealType
import com.trenapp.data.repo.NutritionRepository
import com.trenapp.data.repo.portion
import com.trenapp.data.repo.searchKey
import com.trenapp.domain.WordSearch
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.cardRow
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FoodSearchScreen(meal: MealType, openedDay: Long, onBack: () -> Unit, onAdded: () -> Unit) {
    // Поиск открыли вечером, а выбирают уже утром: запись нужна в новом дне, а не во вчерашнем.
    val today = com.trenapp.ui.screens.fasting.rememberNow().toLocalDate().toEpochDay()
    val forToday = rememberSaveable { openedDay == today }
    val day = if (forToday) today else openedDay
    val container = appContainer()
    val repo = container.nutrition
    val foods by repo.allFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    val recent by repo.recentFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    // null — окно закрыто; 0 — вручную, 1 — по JSON.
    var creating by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<FoodEntity?>(null) }
    // Количество набирали, а полночь прошла: запись остаётся в том дне, в котором окно открыли.
    val entryDay = remember(picked?.id, creating) { day }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val mealTitle = rememberMealPlan(day).title(meal)
    LaunchedEffect(day) {
        // Ничего не начали набирать — закрываем: приём пищи тоже выбирали вчера, «Ужин» утром ни к чему.
        if (day != openedDay && query.isBlank() && picked == null && creating == null && editing == null) onBack()
    }

    val needle = searchKey(query.trim())
    val filtered = remember(needle, foods) {
        if (needle.isEmpty()) emptyList() else WordSearch.find(foods, needle, { it.name }, { it.category })
    }
    val categories = foods.groupBy { it.ruCategory }
        .toList()
        .sortedBy { (cat, _) -> NutritionRepository.CATEGORY_ORDER.indexOf(cat).let { if (it < 0) 99 else it } }

    Column(Modifier.fillMaxSize().background(Palette.Ground).imePadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
        }
        Column(Modifier.padding(start = PagePad, end = PagePad, bottom = 12.dp)) {
            Text(mealTitle, style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory)
            Text(dayTitle(day), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
        FoodSearchField(query, { query = it }, Modifier.padding(horizontal = if (Look.flat) PagePad else CardGap))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = PagePad, end = PagePad, top = 12.dp, bottom = listEnd(24.dp))) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalButton(t("Свой продукт"), { creating = 0 }, icon = Icons.Rounded.Add, compact = true)
                    TonalButton(t("Из JSON"), { creating = 1 }, icon = Icons.Rounded.DataObject, compact = true)
                }
                notice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            if (needle.isNotEmpty()) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            t("Ничего не нашлось. Попробуйте одно слово из названия или создайте свой продукт по этикетке: понадобятся калории и БЖУ на 100 г."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
                if (filtered.isNotEmpty()) item { GroupTitle(t("Найдено")) }
                foodRows("f", filtered, { editing = it }) { picked = it }
            } else {
                if (recent.isNotEmpty()) {
                    item { GroupTitle(t("Недавние")) }
                    foodRows("r", recent, { editing = it }) { picked = it }
                }
                categories.forEach { (cat, list) ->
                    item(key = "c$cat") { GroupTitle(tr(cat)) }
                    foodRows("a", list, { editing = it }) { picked = it }
                }
            }
        }
    }

    val f = picked
    if (f != null) {
        AmountDialog(
            food = f,
            day = entryDay,
            onDismiss = { picked = null },
            onConfirm = { r ->
                picked = null
                scope.launch {
                    if (r.saveToFood && r.values != null) repo.saveFoodValues(f.id, r.values)
                    repo.addEntry(
                        entryDay, meal, f, r.grams,
                        portion = portionLabel(r.grams, f.ruServingName, f.servingGrams),
                        values = r.values,
                        at = r.at,
                    )
                    onAdded()
                }
            },
        )
    }
    creating?.let { mode ->
        FoodFormDialog(
            initial = null,
            initialName = query.trim().cap(),
            initialMode = mode,
            mealTitle = mealTitle,
            onDismiss = { creating = null },
            onSave = { d ->
                creating = null
                scope.launch {
                    val id = repo.createFood(d.name, d.kcal, d.protein, d.fat, d.carbs, if (d.pieceGrams != null) k("1 шт") else "", d.pieceGrams ?: 0.0, isDrink = d.drink, fiber = d.fiber)
                    picked = repo.food(id)
                }
            },
            onImport = { drafts ->
                creating = null
                scope.launch {
                    var logged = 0
                    var lastId = 0L
                    drafts.forEach { d ->
                        val id = repo.save(d, foods)
                        lastId = id
                        val grams = d.grams
                        val food = repo.food(id)
                        if (grams != null && food != null) {
                            repo.addEntry(entryDay, meal, food, grams, portion = portionLabel(grams, food.ruServingName, food.servingGrams))
                            logged++
                        }
                    }
                    when {
                        logged > 0 -> onAdded()
                        drafts.size == 1 -> picked = repo.food(lastId)
                        else -> notice = t("В «Мои продукты» добавлено: {0}. Без граммов в дневник они не записаны.", drafts.size)
                    }
                }
            },
        )
    }
    editing?.let { f ->
        FoodEditDialog(f) { editing = null }
    }
}

/** Поиск продукта: один вид в списке приёма пищи и на вкладке «Продукты». */
@Composable
internal fun FoodSearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(t("Найти продукт"), color = Palette.TextHint) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextSecondary) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = t("Очистить поиск"), tint = Palette.TextSecondary)
                }
            }
        },
        singleLine = true,
        shape = ControlShape,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.Card,
            unfocusedContainerColor = Palette.Card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Palette.Lime,
            focusedTextColor = Palette.Ivory,
            unfocusedTextColor = Palette.Ivory,
        ),
    )
}

@Composable
internal fun GroupTitle(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = if (Look.flat) 20.dp else 10.dp, bottom = if (Look.flat) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
        Text(t("на 100 г"), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

/** @param onEdit карандаш в строке; null — правят из окна продукта */
internal fun LazyListScope.foodRows(group: String, foods: List<FoodEntity>, onEdit: ((FoodEntity) -> Unit)? = null, onPick: (FoodEntity) -> Unit) {
    itemsIndexed(foods, key = { _, f -> "$group${f.id}" }) { i, f ->
        FoodRow(f, onEdit?.let { { it(f) } }, Modifier.cardRow(i == 0, i == foods.lastIndex)) { onPick(f) }
    }
}

/** Строка продукта: калории и БЖУ на 100 г. Карандаш справа — изменить сам продукт. */
@Composable
private fun FoodRow(f: FoodEntity, onEdit: (() -> Unit)?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, color = Color.Transparent, shape = ControlShape) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    t("{0} ккал, белки {1}, жиры {2}, углеводы {3}", f.kcal.roundToInt(), f.protein.roundToInt(), f.fat.roundToInt(), f.carbs.roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
            if (onEdit == null) OpenArrow() else IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = t("Изменить продукт: {0}", f.name), tint = Palette.TextHint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Свой продукт с тем же названием обновляется, а не дублируется. @return его номер */
internal suspend fun NutritionRepository.save(d: FoodDraft, foods: List<FoodEntity>): Long {
    val same = foods.firstOrNull { it.isCustom && it.name.equals(d.name, ignoreCase = true) }
        ?: return createFood(
            d.name, d.kcal, d.protein, d.fat, d.carbs, if (d.pieceGrams != null) k("1 шт") else "", d.pieceGrams ?: 0.0,
            isDrink = d.drink, fiber = d.fiber, micros = d.micros,
        )
    updateFood(same.id, d.name, d.kcal, d.protein, d.fat, d.carbs, d.fiber, d.pieceGrams ?: same.servingGrams.takeIf { it > 0 }, d.drink, d.micros)
    return same.id
}

/** Правка продукта или его удаление из списка. */
@Composable
internal fun FoodEditDialog(f: FoodEntity, onClose: () -> Unit) {
    val repo = appContainer().nutrition
    // Не область окна: оно закрывается сразу, и запись оборвалась бы вместе с ним.
    val scope = appContainer().appScope
    FoodFormDialog(
        initial = f,
        initialName = f.name,
        initialMode = 0,
        mealTitle = null,
        onDismiss = onClose,
        onSave = { d ->
            onClose()
            scope.launch { repo.updateFood(f.id, d.name, d.kcal, d.protein, d.fat, d.carbs, d.fiber, d.pieceGrams, d.drink) }
        },
        onRemove = {
            onClose()
            scope.launch { repo.archiveFood(f.id) }
        },
    )
}

/** 50 продуктам (больше за раз не берём) с витаминами хватает с запасом. */
internal const val MAX_JSON = 100_000

/**
 * Свой продукт или правка продукта. При создании есть переключатель «Вручную / JSON»:
 * JSON можно заполнить шаблоном, скопировать вместе с просьбой для ИИ и вставить ответ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodFormDialog(
    initial: FoodEntity?,
    initialName: String,
    initialMode: Int,
    /** Куда запишутся продукты с граммами из JSON; null — только в список. */
    mealTitle: String?,
    onDismiss: () -> Unit,
    onSave: (FoodDraft) -> Unit,
    onImport: ((List<FoodDraft>) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    fun show(v: Double) = if (v == 0.0) "" else fmt1(v)
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var name by remember { mutableStateOf(initialName) }
    var kcal by remember { mutableStateOf(initial?.let { fmt1(it.kcal) } ?: "") }
    var protein by remember { mutableStateOf(initial?.let { fmt1(it.protein) } ?: "") }
    var fat by remember { mutableStateOf(initial?.let { fmt1(it.fat) } ?: "") }
    var carbs by remember { mutableStateOf(initial?.let { fmt1(it.carbs) } ?: "") }
    var fiber by remember { mutableStateOf(initial?.let { show(it.fiber) } ?: "") }
    var piece by remember { mutableStateOf(initial?.let { show(it.servingGrams) } ?: "") }
    var drink by remember { mutableStateOf((initial?.waterPer100 ?: 0.0) > 0) }
    // Не сохраняется при сворачивании: длинная вставка не помещается в состояние экрана и роняла бы приложение.
    var json by remember { mutableStateOf("") }
    var tooLong by remember { mutableStateOf(false) }
    fun putJson(text: String) {
        tooLong = text.length > MAX_JSON
        if (!tooLong) json = text
    }
    var removing by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    fun num(s: String, max: Double = 100.0) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..max }
    val pieceGrams = num(piece, 2000.0)?.takeIf { it > 0 }
    val fiberValue = if (fiber.isBlank()) 0.0 else num(fiber)
    val energy = num(kcal, 1000.0)
    val valid = name.isNotBlank() && energy != null && num(protein) != null && num(fat) != null && num(carbs) != null &&
        fiberValue != null && (piece.isBlank() || pieceGrams != null)
    val parsed = remember(json) { if (json.isBlank()) null else FoodJson.parse(json) }
    val isJson = mode == 1 && onImport != null

    ConfirmDialog(
        title = if (initial != null) t("Изменить продукт") else t("Свой продукт"),
        text = when {
            isJson -> t("Значения на 100 г. ") + if (mealTitle == null) t("Продукты появятся в списке.") else t("Если указать grams, продукт сразу запишется в «{0}».", mealTitle)
            initial != null -> t("Значения на 100 г. Записи в дневнике не изменятся.")
            else -> t("Значения на 100 г, как на этикетке.")
        },
        confirm = when {
            isJson -> t("Добавить")
            initial != null -> t("Сохранить")
            else -> t("Создать")
        },
        onConfirm = {
            if (isJson) {
                (parsed as? FoodJsonResult.Ok)?.let { onImport?.invoke(it.foods) }
            } else if (valid) {
                onSave(FoodDraft(name.trim(), energy!!, num(protein)!!, num(fat)!!, num(carbs)!!, fiberValue!!, pieceGrams, drink))
            } else {
                tried = true
            }
        },
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tried && !valid && !isJson) {
                Text(
                    when {
                        name.isBlank() -> t("Напишите название.")
                        energy == null -> t("Калории: число от 0 до 1000.")
                        num(protein) == null || num(fat) == null || num(carbs) == null -> t("Белки, жиры и углеводы: от 0 до 100 г. Если чего-то нет, поставьте 0.")
                        fiberValue == null -> t("Клетчатка: от 0 до 100 г или пусто.")
                        else -> t("Вес штуки: до 2000 г или пусто.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Danger,
                )
            }
            if (onImport != null) {
                SegmentedPills(listOf(t("Вручную"), "JSON"), mode, { mode = it }, Modifier.padding(bottom = 4.dp))
            }
            if (isJson) {
                TextField(
                    value = json,
                    onValueChange = ::putJson,
                    // Не сам шаблон: он растягивал бы поле на весь экран и прятал под ним кнопки.
                    placeholder = { Text(t("Вставьте сюда ответ ИИ"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint) },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = Palette.Ivory),
                    minLines = 3,
                    maxLines = 5,
                    shape = ControlShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Palette.CardHigh,
                        unfocusedContainerColor = Palette.CardHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Palette.Lime,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(Modifier.offset(x = (-6).dp)) {
                    QuietLink(t("Шаблон"), { putJson(FoodJson.TEMPLATE) })
                    QuietLink(t("Копировать"), {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("KuwatUp", FoodJson.PROMPT))
                    })
                    QuietLink(t("Вставить"), {
                        context.getSystemService(ClipboardManager::class.java)?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)?.coerceToText(context)?.toString()
                            ?.let(::putJson)
                    })
                }
                if (tooLong) {
                    Text(t("Слишком длинный текст. Скопируйте только ответ ИИ."), style = MaterialTheme.typography.bodySmall, color = Palette.Fat)
                } else when (val r = parsed) {
                    is FoodJsonResult.Error -> Text(r.message, style = MaterialTheme.typography.bodySmall, color = Palette.Fat)
                    is FoodJsonResult.Ok -> {
                        val logged = r.foods.count { it.grams != null }
                        val rich = r.foods.count { it.micros.isNotEmpty() }
                        Text(
                            buildString {
                                append(r.foods.joinToString(", ") { it.name })
                                if (logged > 0 && mealTitle != null) append(t(". В «{0}» запишется: {1}", mealTitle, logged))
                                append(
                                    when (rich) {
                                        0 -> t(". Витаминов нет")
                                        r.foods.size -> t(". С витаминами")
                                        else -> t(". С витаминами: {0}", rich)
                                    },
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    null -> Text(
                        t("«Копировать» — шаблон с просьбой посчитать КБЖУ, витамины и минералы: отправьте его ИИ вместе с фото или списком еды и вставьте ответ. Можно сразу несколько продуктов."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
            } else {
                SmallField(t("Название"), name, { name = it }, KeyboardType.Text)
                SmallField(t("Калории, ккал"), kcal, { kcal = it.numeric() }, KeyboardType.Decimal)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallField(t("Белки"), protein, { protein = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
                    SmallField(t("Жиры"), fat, { fat = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
                    SmallField(t("Углев."), carbs, { carbs = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
                }
                SmallField(t("Клетчатка, г"), fiber, { fiber = it.numeric() }, KeyboardType.Decimal)
                SmallField(t("Вес 1 штуки, г"), piece, { piece = it.numeric() }, KeyboardType.Decimal)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Это напиток"), style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                        Text(t("Жидкость засчитается в воду"), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                    }
                    com.trenapp.ui.components.AppSwitch(drink, { drink = it })
                }
                Text(
                    t("Клетчатка и вес штуки — если есть на этикетке и если считаете штуками."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                )
                if (onRemove != null) {
                    QuietLink(t("Убрать из списка"), { removing = true }, Modifier.offset(x = (-6).dp))
                }
            }
        }
    }
    if (removing && onRemove != null) {
        ConfirmDialog(
            title = t("Убрать продукт из списка?"),
            text = t("«{0}» пропадёт из поиска. Записи в дневнике с ним останутся.", name.trim()),
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                removing = false
                onRemove()
            },
            onDismiss = { removing = false },
        )
    }
}
