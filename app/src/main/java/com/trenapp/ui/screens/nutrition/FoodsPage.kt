package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.percent
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.i18n.uncap
import com.trenapp.i18n.uncapDate
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.model.MealType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.NutritionRepository
import com.trenapp.data.repo.searchKey
import com.trenapp.domain.MicroText
import com.trenapp.domain.Nutrients
import com.trenapp.domain.Supplement
import com.trenapp.domain.WordSearch
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.HeadLine
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * «Продукты»: вся база и свои, по группам. Нажатие открывает состав, оттуда продукт записывают в дневник или правят.
 * @param day день, открытый в «Дневнике»: записывают в него
 */
@Composable
internal fun FoodsPage(day: Long, today: Long) {
    val container = appContainer()
    val context = LocalContext.current
    val repo = container.nutrition
    val scope = rememberCoroutineScope()
    val loaded by repo.allFoods.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    var meal by remember { mutableStateOf(MealType.SNACK) }
    // День, на котором открыли окно: после полуночи запись не должна уехать на новый.
    val entryDay = remember(picked?.id) { day }
    val plan = rememberMealPlan(entryDay)
    var editing by remember { mutableStateOf<FoodEntity?>(null) }
    // null — окно закрыто; 0 — вручную, 1 — по JSON.
    var creating by remember { mutableStateOf<Int?>(null) }
    // Пустой список не удержал бы место прокрутки, поэтому рисуем уже с продуктами.
    val foods = loaded ?: return
    val me = profile ?: return

    val groups = remember(foods) { foods.groupBy { it.ruCategory }.toList().sortedBy { (c, _) -> categoryPlace(c) } }
    // Последний продукт группы могли убрать: тогда снова видно всё.
    val group = category?.takeIf { c -> groups.any { it.first == c } }
    val needle = searchKey(query.trim())
    val found = remember(foods, needle, group) {
        (if (needle.isEmpty()) foods else WordSearch.find(foods, needle, { it.name }, { it.category })).filter { group == null || it.ruCategory == group }
    }
    val pills = rememberLazyListState()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd())) {
        item(key = "search") {
            FoodSearchField(
                query, { query = it },
                Modifier.fullBleed(if (Look.flat) 0.dp else PagePad - CardGap).padding(top = if (Look.flat) 14.dp else 0.dp),
            )
        }
        item(key = "groups") {
            LazyRow(
                Modifier.fullBleed(),
                state = pills,
                contentPadding = PaddingValues(horizontal = PagePad, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterPill(t("Все"), group == null, { category = null }) }
                items(groups, key = { it.first }) { (c, _) -> FilterPill(tr(c), group == c, { category = if (group == c) null else c }) }
            }
        }
        item(key = "own") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TonalButton(t("Свой продукт"), { creating = 0 }, icon = Icons.Rounded.Add, compact = true)
                TonalButton(t("Из JSON"), { creating = 1 }, icon = Icons.Rounded.DataObject, compact = true)
            }
            Spacer(Modifier.height(8.dp))
        }
        when {
            found.isEmpty() -> item(key = "none") {
                Text(
                    t("Ничего не нашлось. Попробуйте одно слово из названия или создайте свой продукт по этикетке."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            needle.isNotEmpty() -> {
                item(key = "found") { GroupTitle(t("Найдено: {0}", found.size)) }
                foodRows("f", found) { opened = it.id }
            }
            else -> groups.filter { group == null || it.first == group }.forEach { (c, list) ->
                item(key = "c$c") { GroupTitle(tr(c)) }
                foodRows("a", list) { opened = it.id }
            }
        }
    }

    opened?.let { id -> foods.firstOrNull { it.id == id } }?.let { f ->
        FoodSheet(
            f, me,
            onDismiss = { opened = null },
            onLog = {
                meal = when {
                    // Только так приём попадёт в календарь добавок.
                    isSupplement(f) -> MealType.SUPPLEMENTS
                    day == today -> plan.current(LocalTime.now()) ?: MealType.SNACK
                    else -> MealType.SNACK
                }
                picked = f
            },
            onEdit = { editing = f },
        )
    }
    picked?.let { f ->
        AmountDialog(
            food = f,
            day = entryDay,
            onDismiss = { picked = null },
            note = listOfNotNull(
                t("Запишется в «Спортпит».").takeIf { meal == MealType.SUPPLEMENTS },
                t("Запись за другой день: {0}.", dayTitle(entryDay).uncapDate()).takeIf { entryDay != today },
            ).joinToString(" ").ifEmpty { null },
            meal = if (meal == MealType.SUPPLEMENTS) null else ({ MealRow(meal, plan) { meal = it } }),
            onConfirm = { r ->
                picked = null
                val to = meal
                scope.launch {
                    if (r.saveToFood && r.values != null) repo.saveFoodValues(f.id, r.values)
                    repo.addEntry(entryDay, to, f, r.grams, portion = portionLabel(r.grams, f.ruServingName, f.servingGrams), values = r.values, at = r.at)
                    // Дневник на соседней вкладке: без ответа непонятно, записалось ли.
                    Toast.makeText(context, t("Записано: {0}, {1} г", if (to == MealType.SUPPLEMENTS) t("спортпит") else plan.title(to).low(), fmt1(r.grams)), Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
    creating?.let { mode ->
        FoodFormDialog(
            initial = null,
            initialName = query.trim().cap(),
            initialMode = mode,
            mealTitle = null,
            onDismiss = { creating = null },
            onSave = { d ->
                creating = null
                scope.launch { opened = repo.save(d.copy(micros = emptyMap()), emptyList()) }
            },
            onImport = { drafts ->
                creating = null
                scope.launch {
                    val ids = drafts.map { repo.save(it, foods) }
                    // Прежний поиск спрятал бы новые продукты.
                    query = ""
                    if (ids.size == 1) opened = ids.single() else category = NutritionRepository.CUSTOM_CATEGORY
                }
            },
        )
    }
    editing?.let { f -> FoodEditDialog(f) { editing = null } }
}

private fun isSupplement(f: FoodEntity): Boolean = (if (f.seedKey != null) Supplement.forSeedKey(f.seedKey) else Supplement.detect(f.ruName)) != null

private fun categoryPlace(category: String): Int = NutritionRepository.CATEGORY_ORDER.indexOf(category).let { if (it < 0) 99 else it }

/** Состав продукта на 100 г: калории, БЖУ и витамины долей дневной нормы. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodSheet(f: FoodEntity, p: UserProfile, onDismiss: () -> Unit, onLog: () -> Unit, onEdit: () -> Unit) {
    val micros = remember(f.micros, p) {
        MicroText.read(f.micros).filterValues { it > 0 }.map { (m, v) -> Triple(m, v, (v * 100 / m.norm(p)).roundToInt()) }.sortedByDescending { it.third }
    }
    val (rich, rest) = micros.partition { it.third >= NOTABLE }
    var all by remember { mutableStateOf(false) }
    AppSheet(
        onDismiss,
        bottom = { close ->
            PillButton(t("Записать в дневник"), { close(onLog) }, Modifier.fillMaxWidth())
        },
    ) { close ->
        Text(f.name, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(
            t("На 100 г") + if (f.servingGrams > 0 && f.servingName.isNotBlank()) t(", {0} — {1} г", f.servingName, fmt1(f.servingGrams)) else "",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Row(Modifier.padding(top = 12.dp)) {
            FigureText("${f.kcal.roundToInt()}", Figure.calm, Modifier.weight(1f, fill = false).alignByBaseline())
            Text(t("ккал"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.alignByBaseline().padding(start = 6.dp))
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOfNotNull(
                f.protein to t("белки"), f.fat to t("жиры"), f.carbs to t("углеводы"),
                (f.fiber to t("клетчатка")).takeIf { f.fiber > 0 },
            ).forEach { (v, label) ->
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(t("{0} г", fmt1(v)), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
        HeadLine(t("Витамины и минералы"), if (rich.isEmpty()) "" else t("доля нормы на день"), MaterialTheme.typography.titleMedium, Modifier.padding(top = 22.dp))
        // Одну строку ради «Ещё 1» не прячем.
        val fold = rich.size > SHOWN + 1
        (if (fold && !all) rich.take(SHOWN) else rich).forEach { (m, v, share) ->
            Column(Modifier.padding(top = 10.dp).semantics(mergeDescendants = true) {}) {
                HeadLine(m.title, "${m.amountOf(v)}, ${percent(share)}", MaterialTheme.typography.bodyMedium)
                QuietLine(share / 100f, KcalLine, Modifier.padding(top = 5.dp))
            }
        }
        if (fold && !all) QuietLink(t("Ещё {0}", rich.size - SHOWN), { all = true }, Modifier.padding(top = 4.dp).offset(x = (-6).dp))
        val note = when {
            f.micros.isBlank() -> t("У этого продукта не указаны. Их можно добавить вместе с продуктом через «Из JSON».")
            rich.isEmpty() -> t("Каждого меньше {0} % дневной нормы.", NOTABLE)
            rest.isEmpty() || fold && !all -> null
            else -> t("Меньше {0} %: {1}.", NOTABLE, Nutrients.names(rest.map { it.first }).uncap())
        }
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 10.dp))
        QuietLink(t("Изменить продукт"), { close(onEdit) }, Modifier.padding(top = 8.dp).offset(x = (-6).dp))
    }
}

/** Меньшая доля нормы в 100 г отдельной строки не стоит. */
private const val NOTABLE = 5

/** Сколько витаминов видно сразу. */
private const val SHOWN = 6
