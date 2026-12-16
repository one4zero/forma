package com.trenapp.ui.screens.training

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ActiveProgram
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.data.repo.ProgramDayView
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.theme.Palette
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Вся программа на одном экране. Сверху закреплены вкладки дней: видно, какой день
 * сейчас на экране, и можно сразу перейти к нужному. Упражнения идут плитками с
 * картинкой в порядке выполнения; нажатие открывает правку.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProgramOverviewScreen(
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onReplace: (programExerciseId: Long, bodyPart: String) -> Unit,
    onAdd: (dayId: Long) -> Unit,
) {
    val container = appContainer()
    val program by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var sheetFor by remember { mutableStateOf<Long?>(null) }
    var renaming by remember { mutableStateOf<ProgramDayView?>(null) }
    val listState = rememberLazyListState()

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        val p = program ?: return@Column
        // Индекс первой строки каждого дня в списке: шапка и вкладки занимают 0 и 1.
        val dayStarts = remember(p) {
            var i = 2
            p.days.map { d -> i.also { i += 1 + (d.exercises.size + 1) / 2 + 1 } }
        }
        var tabsHeight by remember { mutableIntStateOf(0) }
        // Текущий день — тот, чья строка первой видна под вкладками.
        val currentDay by remember(dayStarts) {
            derivedStateOf {
                val top = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index >= 2 && it.offset + it.size > tabsHeight }
                    ?.index ?: 0
                dayStarts.indexOfLast { it <= top }.coerceAtLeast(0)
            }
        }

        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item { OverviewHeader(p) }
            stickyHeader {
                DayTabs(
                    days = p.days,
                    selected = currentDay,
                    onSelect = { i ->
                        scope.launch { listState.animateScrollToItem(dayStarts[i], -tabsHeight) }
                    },
                    modifier = Modifier.onSizeChanged { tabsHeight = it.height },
                )
            }
            p.days.forEachIndexed { dayIdx, d ->
                item(key = "day-${d.day.id}") {
                    DayHeader(d, dayIdx + 1, onRename = { renaming = d })
                }
                val rows = d.exercises.withIndex().chunked(2)
                items(rows.size, key = { r -> "row-${d.day.id}-${rows[r].first().value.item.id}" }) { r ->
                    Row(
                        Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rows[r].forEach { (i, pe) ->
                            ExerciseTile(
                                order = i + 1,
                                pe = pe,
                                frames = container.exerciseImages.frames(pe.exercise.id),
                                onClick = { sheetFor = pe.item.id },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rows[r].size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item(key = "add-${d.day.id}") {
                    TonalButton(
                        "Добавить упражнение",
                        { onAdd(d.day.id) },
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        icon = Icons.Rounded.Add,
                    )
                }
            }
            item {
                Spacer(Modifier.height(32.dp))
                VolumeCard(p, Modifier.padding(horizontal = 16.dp))
            }
        }
    }

    val current = sheetFor?.let { id -> program?.days?.flatMap { it.exercises }?.firstOrNull { it.item.id == id } }
    if (current != null) {
        PlannedExerciseSheet(
            current = current,
            onDismiss = { sheetFor = null },
            onOpenExercise = onOpenExercise,
            onReplace = onReplace,
        )
    }

    renaming?.let { d ->
        var text by remember(d.day.id) { mutableStateOf(d.day.name) }
        ConfirmDialog(
            title = "Название дня",
            text = "Например, «Верх тела» или «Понедельник».",
            confirm = "Сохранить",
            onConfirm = {
                scope.launch { container.programs.renameDay(d.day.id, text) }
                renaming = null
            },
            onDismiss = { renaming = null },
        ) {
            TextField(
                value = text,
                onValueChange = { text = it.take(40) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = Palette.Ivory),
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Palette.Card,
                    unfocusedContainerColor = Palette.Card,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Palette.Lime,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OverviewHeader(p: ActiveProgram) {
    val minutes = p.days.map { it.minutes }.filter { it > 0 }
    val sets = p.days.sumOf { d -> d.exercises.filter { it.exercise.bodyPart != BodyPart.CARDIO }.sumOf { it.item.sets } }
    val facts = buildList {
        if (minutes.isNotEmpty()) {
            val lo = minutes.min()
            val hi = minutes.max()
            add(if (lo == hi) "Тренировка около $lo минут" else "Тренировка $lo–$hi минут")
        }
        if (sets > 0) add("${setsWord(sets)} в неделю")
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
        Text(p.program.name, style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        if (facts.isNotEmpty()) {
            Text(facts.joinToString(", ") + ".", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
        }
        Text(p.program.description + ".", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Spacer(Modifier.height(8.dp))
        Text(
            "Нажмите на упражнение, чтобы поменять подходы, повторы и отдых, заменить или убрать его.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
    }
}

/** Вкладки дней. Закреплены над списком, текущий день светлый. */
@Composable
private fun DayTabs(days: List<ProgramDayView>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val rowState = rememberLazyListState()
    LaunchedEffect(selected) { rowState.animateScrollToItem(selected.coerceAtLeast(0)) }
    LazyRow(
        modifier.fillMaxWidth().background(Palette.Ground).padding(vertical = 8.dp),
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(days.size) { i ->
            FilterPill(days[i].day.name, selected = i == selected, onClick = { onSelect(i) })
        }
    }
}

@Composable
private fun DayHeader(d: ProgramDayView, number: Int, onRename: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text("День $number", style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            Text(d.day.name, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
            Spacer(Modifier.height(2.dp))
            Text(d.day.focus, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            Text(
                "${exercisesCount(d.exercises.size)}, ${aboutMinutes(d.minutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
            )
        }
        IconButton(onClick = onRename) {
            Icon(Icons.Rounded.Edit, contentDescription = "Переименовать ${d.day.name}", tint = Palette.TextSecondary)
        }
    }
}

/** Плитка упражнения: картинка начала движения, номер по порядку, объём и отдых. */
@Composable
private fun ExerciseTile(order: Int, pe: PlannedExercise, frames: List<String>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val i = pe.item
    val (volume, rest) = when (pe.exercise.trackType) {
        TrackType.CARDIO -> "${i.repsMin}–${i.repsMax} минут" to "кардио"
        TrackType.TIME -> "${i.sets} × ${i.repsMin}–${i.repsMax} сек" to (if (i.restSec > 0) "отдых ${restLabel(i.restSec)}" else "без отдыха")
        else -> "${i.sets} × ${i.repsMin}–${i.repsMax}" to (if (i.restSec > 0) "отдых ${restLabel(i.restSec)}" else "без отдыха")
    }
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Palette.Card, modifier = modifier) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Palette.CardHigh)) {
                if (frames.isEmpty()) {
                    Icon(
                        Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = Palette.CardHighest,
                        modifier = Modifier.align(Alignment.Center).size(40.dp),
                    )
                } else {
                    AsyncImage(
                        model = frames[0],
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                    )
                }
                Box(
                    Modifier.padding(8.dp).size(26.dp).clip(CircleShape).background(Palette.Ground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$order", style = MaterialTheme.typography.labelMedium, color = Palette.Ivory)
                }
            }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)) {
                Text(
                    pe.exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.Ivory,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(volume, style = MaterialTheme.typography.labelLarge, color = Palette.Ivory, maxLines = 1)
                Text(rest, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 1)
            }
        }
    }
}

/**
 * Подходы в неделю на мышцу: основная мышца упражнения считается целым подходом,
 * вспомогательная — половиной. Ориентир для роста мышц — 10–20 подходов.
 */
@Composable
private fun VolumeCard(p: ActiveProgram, modifier: Modifier = Modifier) {
    val volume = remember(p) { weeklyVolume(p) }
    if (volume.isEmpty()) return
    SoftCard(modifier) {
        Text("Подходы в неделю по мышцам", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Основная мышца упражнения — целый подход, вспомогательная — половина. " +
                "Для роста обычно хватает 10–20 подходов в неделю.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        val max = maxOf(20.0, volume.maxOf { it.second })
        volume.forEach { (muscle, sets) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(muscle.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.width(132.dp))
                Meter((sets / max).toFloat(), if (sets in 10.0..20.0) Palette.Ivory else Palette.TextHint, Modifier.weight(1f), height = 6.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    formatSets(sets),
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Ivory,
                    modifier = Modifier.width(40.dp),
                )
            }
        }
    }
}

internal fun weeklyVolume(p: ActiveProgram): List<Pair<Muscle, Double>> {
    val sets = HashMap<Muscle, Double>()
    p.days.flatMap { it.exercises }
        .filter { it.exercise.bodyPart != BodyPart.CARDIO }
        .forEach { pe ->
            val n = pe.item.sets.toDouble()
            pe.exercise.primary.forEach { sets[it] = (sets[it] ?: 0.0) + n }
            pe.exercise.secondary.forEach { sets[it] = (sets[it] ?: 0.0) + n / 2 }
        }
    return sets.filterKeys { it != Muscle.CARDIO }.toList().sortedByDescending { it.second }
}

/** «64 рабочих подхода». */
private fun setsWord(n: Int): String {
    val m10 = n % 10
    val m100 = n % 100
    val w = when {
        m100 in 11..14 -> "рабочих подходов"
        m10 == 1 -> "рабочий подход"
        m10 in 2..4 -> "рабочих подхода"
        else -> "рабочих подходов"
    }
    return "$n $w"
}

private fun formatSets(v: Double): String =
    if (v == v.roundToInt().toDouble()) "${v.roundToInt()}" else "%.1f".format(v).replace('.', ',')
