package com.trenapp.ui.screens.nutrition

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FoodSearchScreen(meal: MealType, day: Long, onBack: () -> Unit, onAdded: () -> Unit) {
    val container = appContainer()
    val repo = container.nutrition
    val foods by repo.allFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    val recent by repo.recentFoods.collectAsStateWithLifecycle(initialValue = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val needle = searchKey(query.trim())
    val filtered = if (needle.isEmpty()) emptyList() else foods.filter { searchKey(it.name).contains(needle) }
        .sortedBy { if (searchKey(it.name).startsWith(needle)) 0 else 1 }
    val categories = foods.groupBy { it.category }
        .toList()
        .sortedBy { (cat, _) -> NutritionRepository.CATEGORY_ORDER.indexOf(cat).let { if (it < 0) 99 else it } }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding().imePadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Text(rememberMealPlan(day).title(meal), style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory)
            Text(dayTitle(day), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Найти продукт", color = Palette.TextHint) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextSecondary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск", tint = Palette.TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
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
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)) {
            item {
                TonalButton("Создать свой продукт", { creating = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
                Spacer(Modifier.height(8.dp))
            }
            if (needle.isNotEmpty()) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            "Такого продукта нет в базе. Создайте его по этикетке: понадобятся калории и БЖУ на 100 г.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
                        )
                    }
                }
                items(filtered, key = { "f${it.id}" }) { FoodRow(it) { picked = it } }
            } else {
                if (recent.isNotEmpty()) {
                    item { GroupTitle("Недавние") }
                    items(recent, key = { "r${it.id}" }) { FoodRow(it) { picked = it } }
                }
                categories.forEach { (cat, list) ->
                    item(key = "c$cat") { GroupTitle(cat) }
                    items(list, key = { "a${it.id}" }) { FoodRow(it) { picked = it } }
                }
            }
        }
    }

    val f = picked
    if (f != null) {
        AmountDialog(
            food = f,
            day = day,
            onDismiss = { picked = null },
            onConfirm = { r ->
                picked = null
                scope.launch {
                    if (r.saveToFood && r.values != null) repo.saveFoodValues(f.id, r.values)
                    repo.addEntry(
                        day, meal, f, r.grams,
                        portion = portionLabel(r.grams, f.servingName, f.servingGrams),
                        values = r.values,
                        at = r.at,
                    )
                    onAdded()
                }
            },
        )
    }
    if (creating) {
        CreateFoodDialog(
            initialName = query.trim().replaceFirstChar { it.uppercase() },
            onDismiss = { creating = false },
            onCreate = { name, kcal, p, fat, c, fiber, drink, piece ->
                creating = false
                scope.launch {
                    val id = repo.createFood(name, kcal, p, fat, c, if (piece != null) "1 шт" else "", piece ?: 0.0, isDrink = drink, fiber = fiber)
                    picked = repo.food(id)
                }
            },
        )
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = Palette.Ivory,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun FoodRow(f: FoodEntity, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palette.Ground, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 8.dp)) {
            Text(f.name, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${f.kcal.roundToInt()} ккал на 100 г, белки ${fmt1(f.protein)}, жиры ${fmt1(f.fat)}, углеводы ${fmt1(f.carbs)}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CreateFoodDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, kcal: Double, protein: Double, fat: Double, carbs: Double, fiber: Double, drink: Boolean, pieceGrams: Double?) -> Unit,
) {
    var piece by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(initialName) }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    var drink by remember { mutableStateOf(false) }
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()
    val pieceGrams = num(piece)?.takeIf { it > 0 && it <= 2000 }
    val fiberValue = if (fiber.isBlank()) 0.0 else num(fiber)?.takeIf { it in 0.0..100.0 }
    val valid = name.isNotBlank() && num(kcal) != null && num(protein) != null && num(fat) != null && num(carbs) != null &&
        fiberValue != null && (piece.isBlank() || pieceGrams != null)
    ConfirmDialog(
        title = "Свой продукт",
        text = "Значения на 100 г, как на этикетке.",
        confirm = "Создать",
        onConfirm = { if (valid) onCreate(name, num(kcal)!!, num(protein)!!, num(fat)!!, num(carbs)!!, fiberValue!!, drink, pieceGrams) },
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallField("Название", name, { name = it }, KeyboardType.Text)
            SmallField("Калории, ккал", kcal, { kcal = it.numeric() }, KeyboardType.Decimal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallField("Белки", protein, { protein = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
                SmallField("Жиры", fat, { fat = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
                SmallField("Углев.", carbs, { carbs = it.numeric() }, KeyboardType.Decimal, Modifier.weight(1f))
            }
            SmallField("Клетчатка, г — если есть на этикетке", fiber, { fiber = it.numeric() }, KeyboardType.Decimal)
            SmallField("Вес 1 штуки, г — если считаете штуками", piece, { piece = it.numeric() }, KeyboardType.Decimal)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Это напиток", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                    Text("Жидкость засчитается в воду", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
                androidx.compose.material3.Switch(
                    checked = drink,
                    onCheckedChange = { drink = it },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = Palette.Ground,
                        checkedTrackColor = Palette.Ivory,
                        uncheckedThumbColor = Palette.TextSecondary,
                        uncheckedTrackColor = Palette.CardHighest,
                        uncheckedBorderColor = Palette.CardHighest,
                    ),
                )
            }
        }
    }
}
