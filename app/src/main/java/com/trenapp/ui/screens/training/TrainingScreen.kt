package com.trenapp.ui.screens.training

import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trenapp.data.model.BodyPart
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseImages
import com.trenapp.data.repo.ExerciseRepository
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.DrawingRow
import androidx.compose.foundation.lazy.itemsIndexed
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.SectionTabs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalFocusManager
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Поиск и группа мышц лежат в [saved]: они остаются, даже если система выгрузила приложение. */
class ExerciseListViewModel(repo: ExerciseRepository, saved: SavedStateHandle, initialPart: BodyPart?) : ViewModel() {
    val query = saved.getMutableStateFlow("query", "")
    private val partName = saved.getMutableStateFlow("part", initialPart?.name)
    val bodyPart = partName.map(::partOf).stateIn(viewModelScope, SharingStarted.Eagerly, partOf(partName.value))

    fun pick(part: BodyPart?) {
        partName.value = part?.name
    }

    private fun partOf(name: String?) = BodyPart.entries.firstOrNull { it.name == name }

    /** null: ещё читается. */
    val items = combine(repo.exercises, query, bodyPart) { list, q, part ->
        val needle = q.trim().lowercase()
        list.filter { e ->
            (part == null || e.bodyPart == part) &&
                (needle.isEmpty() || e.name.lowercase().contains(needle) ||
                    e.primary.any { it.title.lowercase().contains(needle) })
        }.sortedWith(compareBy({ it.bodyPart.ordinal }, { it.mechanic.ordinal }, { it.name }))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Вкладка «Тренировки» из трёх разделов: своя программа, все упражнения с поиском и история тренировок. Переключаются
 * вкладкой или свайпом. Каждый помнит, где его оставили; «назад» возвращает к программе.
 */
@Composable
fun TrainingScreen(
    /** 0 — программа, 1 — все упражнения, 2 — история. */
    section: Int,
    onSection: (Int) -> Unit,
    onOpenDay: (Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenProgress: (String) -> Unit,
    onOpenSession: (Long) -> Unit,
) {
    // Раздел помнит [section] снаружи, поэтому здесь листание не сохраняем: второе место памяти спорило бы с первым.
    val pager = remember { PagerState(currentPage = section) { 3 } }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val settled by rememberUpdatedState(onSection)
    val open: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }
    BackHandler(pager.currentPage != 0) { open(0) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { settled(it) } }
    // Клавиатура поиска не должна остаться над программой.
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { focus.clearFocus() } }
    LaunchedEffect(section) { if (section != pager.settledPage && !pager.isScrollInProgress) pager.scrollToPage(section) }
    Column(Modifier.fillMaxSize()) {
        SectionTabs(listOf("Программа", "Упражнения", "История"), pager, open)
        // Соседний раздел готов заранее, иначе при первом свайпе он приезжал бы пустым.
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
            when (page) {
                0 -> ProgramPage(onOpenDay, onOpenWorkout, onOpenOverview, onOpenExercise, onOpenProgress)
                1 -> ExerciseLibrary(onSelect = onOpenExercise)
                else -> com.trenapp.ui.screens.progress.HistoryList(onOpenSession)
            }
        }
    }
}

@Composable
fun ExerciseLibrary(
    onSelect: (String) -> Unit,
    initialPart: BodyPart? = null,
    /** Что предложить первым, пока ничего не ищут: ближайшая замена. */
    similar: List<com.trenapp.domain.SimilarExercise> = emptyList(),
) {
    val container = appContainer()
    val vm: ExerciseListViewModel = viewModel { ExerciseListViewModel(container.exercises, createSavedStateHandle(), initialPart) }
    val loaded by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val part by vm.bodyPart.collectAsStateWithLifecycle()
    val grouped = part == null && query.isBlank()
    // Список рисуем уже с упражнениями: пустой не удержал бы место прокрутки и мигнул бы «Ничего не нашлось».
    val items = loaded ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, top = 14.dp),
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
        if (similar.isNotEmpty() && query.isBlank()) {
            item(key = "similar_title") { LibraryTitle("Похожие", "те же мышцы или почти те же") }
            itemsIndexed(similar, key = { _, s -> "similar_${s.exercise.id}" }) { i, s ->
                DrawingRow(
                    frames = container.exerciseImages.frames(s.exercise.id),
                    title = s.exercise.name,
                    note = com.trenapp.ui.screens.exercises.similarNote(s),
                    modifier = Modifier.padding(horizontal = PagePad),
                    line = i > 0,
                    onClick = { onSelect(s.exercise.id) },
                )
            }
            item(key = "all_title") { LibraryTitle("Все упражнения", null) }
        }
        item {
            val pillsState = rememberLazyListState(initialFirstVisibleItemIndex = part?.ordinal ?: 0)
            LazyRow(
                state = pillsState,
                contentPadding = PaddingValues(horizontal = PagePad, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterPill("Все", part == null, { vm.pick(null) }) }
                items(BodyPart.entries) { bp ->
                    FilterPill(bp.title, part == bp, { vm.pick(if (part == bp) null else bp) })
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
                itemsIndexed(list, key = { _, e -> e.id }) { i, e -> ExerciseRow(e, container.exerciseImages, i > 0) { onSelect(e.id) } }
            }
        } else {
            itemsIndexed(items, key = { _, e -> e.id }) { i, e -> ExerciseRow(e, container.exerciseImages, i > 0) { onSelect(e.id) } }
        }
    }
}

@Composable
private fun LibraryTitle(text: String, note: String?) {
    Column(Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, top = 22.dp, bottom = 4.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

@Composable
private fun ExerciseRow(e: Exercise, images: ExerciseImages, line: Boolean, onClick: () -> Unit) {
    DrawingRow(
        frames = images.frames(e.id),
        title = e.name,
        note = (listOf(e.equipment.title) + e.primary.map { it.title.lowercase() }).joinToString(", "),
        modifier = Modifier.padding(horizontal = PagePad),
        line = line,
        onClick = onClick,
    )
}
