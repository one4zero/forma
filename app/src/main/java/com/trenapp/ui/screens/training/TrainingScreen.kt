package com.trenapp.ui.screens.training

import com.trenapp.i18n.low
import com.trenapp.i18n.t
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
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseImages
import com.trenapp.data.repo.ExerciseRepository
import com.trenapp.data.repo.searchKey
import com.trenapp.domain.HomeKit
import com.trenapp.domain.Setup
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.DrawingRow
import androidx.compose.foundation.lazy.itemsIndexed
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SectionPages
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.cardRow
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Поиск и группа мышц лежат в [saved]: они остаются, даже если система выгрузила приложение. */
class ExerciseListViewModel(repo: ExerciseRepository, profile: Flow<UserProfile>, saved: SavedStateHandle, initialPart: BodyPart?) : ViewModel() {
    val query = saved.getMutableStateFlow("query", "")
    private val partName = saved.getMutableStateFlow("part", initialPart?.name)
    val bodyPart = partName.map(::partOf).stateIn(viewModelScope, SharingStarted.Eagerly, partOf(partName.value))

    fun pick(part: BodyPart?) {
        partName.value = part?.name
    }

    /** Дома список сужен до того, что есть чем сделать; это можно выключить. */
    private val wide = saved.getMutableStateFlow("wide", false)
    private val setup = profile.map(Setup::of).distinctUntilChanged()

    /** true — показано только для дома, false — всё; null — тренируются в зале, выбора нет. */
    val onlyHome = combine(setup, wide) { s, all -> if (s.home) !all else null }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePlace() {
        wide.value = !wide.value
    }

    private fun partOf(name: String?) = BodyPart.entries.firstOrNull { it.name == name }

    /** null: ещё читается. */
    val items = combine(repo.exercises, query, bodyPart, setup, wide) { list, q, part, setup, wide ->
        val needle = searchKey(q.trim())
        list.filter { e ->
            (part == null || e.bodyPart == part) && (wide || HomeKit.fits(e, setup)) &&
                (needle.isEmpty() || com.trenapp.domain.WordSearch.rank(needle, e.name) != null ||
                    e.primary.any { searchKey(it.title).contains(needle) })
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
    SectionPages(listOf(t("Программа"), t("Упражнения"), t("История")), section, onSection) { page ->
        when (page) {
            0 -> ProgramPage(onOpenDay, onOpenWorkout, onOpenOverview, onOpenExercise, onOpenProgress)
            1 -> ExerciseLibrary(onSelect = onOpenExercise)
            else -> com.trenapp.ui.screens.progress.HistoryList(onOpenSession)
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
    val vm: ExerciseListViewModel = viewModel { ExerciseListViewModel(container.exercises, container.profileStore.profile, createSavedStateHandle(), initialPart) }
    val loaded by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val part by vm.bodyPart.collectAsStateWithLifecycle()
    val onlyHome by vm.onlyHome.collectAsStateWithLifecycle()
    val grouped = part == null && query.isBlank()
    // Список рисуем уже с упражнениями: пустой не удержал бы место прокрутки и мигнул бы «Ничего не нашлось».
    val items = loaded ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = listEnd()),
    ) {
        item {
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier.fillMaxWidth().padding(start = if (Look.flat) PagePad else CardGap, end = if (Look.flat) PagePad else CardGap, top = if (Look.flat) 14.dp else 0.dp),
                placeholder = { Text(t("Найти упражнение или мышцу"), color = Palette.TextHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.query.value = "" }) {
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
        if (similar.isNotEmpty() && query.isBlank()) {
            item(key = "similar_title") { LibraryTitle(t("Похожие"), t("те же мышцы или почти те же")) }
            itemsIndexed(similar, key = { _, s -> "similar_${s.exercise.id}" }) { i, s ->
                DrawingRow(
                    frames = container.exerciseImages.frames(s.exercise.id),
                    title = s.exercise.name,
                    note = com.trenapp.ui.screens.exercises.similarNote(s),
                    modifier = Modifier.padding(horizontal = PagePad).cardRow(i == 0, i == similar.lastIndex),
                    line = i > 0,
                    onClick = { onSelect(s.exercise.id) },
                )
            }
            item(key = "all_title") { LibraryTitle(t("Все упражнения"), null) }
        }
        item {
            val pillsState = rememberLazyListState(initialFirstVisibleItemIndex = part?.ordinal ?: 0)
            LazyRow(
                state = pillsState,
                contentPadding = PaddingValues(horizontal = PagePad, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterPill(t("Все"), part == null, { vm.pick(null) }) }
                items(BodyPart.entries) { bp ->
                    FilterPill(bp.title, part == bp, { vm.pick(if (part == bp) null else bp) })
                }
            }
        }
        onlyHome?.let { only ->
            item(key = "place") {
                QuietLink(if (only) t("Показать и упражнения для зала") else t("Только то, что можно дома"), vm::togglePlace, Modifier.padding(start = PagePad - 6.dp))
            }
        }
        if (items.isEmpty()) {
            item {
                Text(
                    t("Ничего не нашлось. Попробуйте другое слово или сбросьте фильтр."),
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
                        Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, top = if (Look.flat) 24.dp else 12.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(bp.title, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
                        Text("${list.size}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    }
                }
                itemsIndexed(list, key = { _, e -> e.id }) { i, e -> ExerciseRow(e, container.exerciseImages, i > 0, i == list.lastIndex) { onSelect(e.id) } }
            }
        } else {
            itemsIndexed(items, key = { _, e -> e.id }) { i, e -> ExerciseRow(e, container.exerciseImages, i > 0, i == items.lastIndex) { onSelect(e.id) } }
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
private fun ExerciseRow(e: Exercise, images: ExerciseImages, line: Boolean, last: Boolean, onClick: () -> Unit) {
    DrawingRow(
        frames = images.frames(e.id),
        title = e.name,
        note = (listOf(e.equipment.title) + e.primary.map { it.title.low() }).joinToString(", "),
        modifier = Modifier.padding(horizontal = PagePad).cardRow(!line, last),
        line = line,
        onClick = onClick,
    )
}
