package com.trenapp.ui.screens.training

import androidx.compose.foundation.layout.navigationBarsPadding
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trenapp.data.model.BodyPart
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseImages
import com.trenapp.data.repo.ExerciseRepository
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ExerciseThumb
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.ScreenHeader
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class ExerciseListViewModel(repo: ExerciseRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val bodyPart = MutableStateFlow<BodyPart?>(null)

    val items = combine(repo.exercises, query, bodyPart) { list, q, part ->
        val needle = q.trim().lowercase()
        list.filter { e ->
            (part == null || e.bodyPart == part) &&
                (needle.isEmpty() || e.name.lowercase().contains(needle) ||
                    e.primary.any { it.title.lowercase().contains(needle) })
        }.sortedWith(compareBy({ it.bodyPart.ordinal }, { it.mechanic.ordinal }, { it.name }))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** Все упражнения с поиском: открывается со вкладки «Тренировки». */
@Composable
fun LibraryScreen(onBack: () -> Unit, onOpenExercise: (String) -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        BackBar(onBack)
        Text(
            "Все упражнения",
            style = MaterialTheme.typography.headlineLarge,
            color = Palette.Ivory,
            modifier = Modifier.padding(start = PagePad, end = PagePad, bottom = 14.dp),
        )
        ExerciseLibrary(onSelect = onOpenExercise)
    }
}

@Composable
fun ExerciseLibrary(onSelect: (String) -> Unit, initialPart: BodyPart? = null) {
    val container = appContainer()
    val vm: ExerciseListViewModel = viewModel { ExerciseListViewModel(container.exercises).also { it.bodyPart.value = initialPart } }
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val part by vm.bodyPart.collectAsStateWithLifecycle()
    val grouped = part == null && query.isBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = PagePad),
                placeholder = { Text("Найти упражнение или мышцу", color = Palette.TextHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.query.value = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск", tint = Palette.TextSecondary)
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
        item {
            val pillsState = rememberLazyListState(initialFirstVisibleItemIndex = part?.ordinal ?: 0)
            LazyRow(
                state = pillsState,
                contentPadding = PaddingValues(horizontal = PagePad, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterPill("Все", part == null, { vm.bodyPart.value = null }) }
                items(BodyPart.entries) { bp ->
                    FilterPill(bp.title, part == bp, { vm.bodyPart.value = if (part == bp) null else bp })
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Text(
                    "Ничего не нашлось. Попробуйте другое слово или сбросьте фильтр.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(horizontal = PagePad, vertical = 24.dp),
                )
            }
        }
        if (grouped) {
            items.groupBy { it.bodyPart }.forEach { (bp, list) ->
                item(key = "h_${bp.name}") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, top = 24.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(bp.title, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
                        Text("${list.size}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    }
                }
                items(list, key = { it.id }) { e -> ExerciseRow(e, container.exerciseImages) { onSelect(e.id) } }
            }
        } else {
            items(items, key = { it.id }) { e -> ExerciseRow(e, container.exerciseImages) { onSelect(e.id) } }
        }
    }
}

@Composable
private fun ExerciseRow(e: Exercise, images: ExerciseImages, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palette.Ground, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = PagePad, vertical = 8.dp).heightIn(min = 62.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(images.frames(e.id))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    (listOf(e.equipment.title) + e.primary.map { it.title.lowercase() }).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Palette.TextHint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
