package com.trenapp.ui.screens.progress

import kotlin.math.roundToInt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import com.trenapp.ui.exercisesCount
import com.trenapp.data.repo.ExerciseInsight
import com.trenapp.data.model.TrackType
import com.trenapp.domain.StrengthLevels
import com.trenapp.domain.Trend
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.ExerciseThumb
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.components.PagePad
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ScreenHeader
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.minutesCount
import com.trenapp.ui.plural
import com.trenapp.ui.screens.workout.formatDate
import com.trenapp.ui.screens.workout.formatVolume
import com.trenapp.ui.setsCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Сколько тренировок истории показано сразу и шаги «показать ещё». */
private const val FIRST_PAGE = 10
private val STEPS = listOf(10, 20, 50, 100)

/** Кнопки «Ещё N»: шаги меньше остатка и последняя — ровно на остаток. */
internal fun moreSteps(remaining: Int): List<Int> {
    if (remaining <= 0) return emptyList()
    val below = STEPS.filter { it < remaining }
    return below + remaining.coerceAtMost(STEPS.last()).takeIf { it !in below }.let { listOfNotNull(it) }
}

/**
 * «Прогресс»: вес на линейке, где растёт сила, и строки, которые открывают подробности на своих экранах.
 */
@Composable
fun ProgressScreen(
    onOpenExercise: (String) -> Unit,
    onOpenStrength: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenMuscles: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenReport: () -> Unit,
) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val insights by container.plateau.insights.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = null)
    val count by container.workouts.finishedCount.collectAsStateWithLifecycle(initialValue = null)
    var logOpen by remember { mutableStateOf(false) }
    val p = profile
    val w = weights
    val lifts = insights
    val total = count
    // Список сразу целиком: иначе, вернувшись с другого экрана, он не нашёл бы прежнее место и встал бы выше.
    if (p == null || w == null || lifts == null || total == null) return
    val today = java.time.LocalDate.now().toEpochDay()
    val current = w.lastOrNull { it.weight != null }?.weight ?: p.weightKg
    val strength = lifts.filter { it.status.trend != Trend.NEW }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp),
    ) {
        item(key = "weight") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FigureText(formatKg(current), Figure.huge, Modifier.padding(top = 26.dp))
                Text(
                    "кг" + (weightChange(w, today)?.let { ", $it" } ?: if (w.isEmpty()) ", из анкеты" else ""),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.TextSecondary,
                )
                WeightRuler(current, Modifier.fullBleed().padding(top = 18.dp))
                PillButton("Записать вес", { logOpen = true }, Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 26.dp))
            }
        }
        if (strength.isNotEmpty()) {
            item(key = "strength") {
                val rising = strength.filter { it.status.trend == Trend.RISING }
                val top = (rising.sortedByDescending { strengthGain(it)?.share ?: 0.0 } + strength.filter { it !in rising }).take(3)
                Column {
                    Row(Modifier.padding(bottom = 12.dp)) {
                        Text(
                            if (rising.isEmpty()) "Сила" else "Сила растёт",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Palette.Ivory,
                            modifier = Modifier.weight(1f).alignByBaseline(),
                        )
                        Text(
                            if (rising.isEmpty()) exercisesCount(strength.size) else "${exercisesCount(rising.size)} из ${strength.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    top.forEach { x -> LiftRow(x, null) { onOpenExercise(x.exercise.id) } }
                    if (strength.size > top.size) {
                        Hairline()
                        ListRow("Сила по всем упражнениям", trailing = "${strength.size}", onClick = onOpenStrength)
                    }
                }
            }
        }
        item(key = "rows") {
            Column {
                Hairline()
                ListRow("График веса", onClick = onOpenWeight)
                Hairline()
                ListRow("Мышцы за неделю", onClick = onOpenMuscles)
                Hairline()
                com.trenapp.ui.screens.motivation.MotivationRows(onOpenAchievements, onOpenReport)
                Hairline()
                ListRow("Календарь", onClick = onOpenCalendar)
                Hairline()
                ListRow("История тренировок", trailing = if (total > 0) "$total" else null, onClick = onOpenHistory)
                Hairline()
            }
        }
    }
    if (logOpen) {
        LogWeightDialog(
            initial = current,
            onSave = { kg, day ->
                logOpen = false
                scope.launch { container.body.logWeight(kg, day) }
            },
            onDismiss = { logOpen = false },
        )
    }
}

/** Линейка с делением 100 г: красная черта стоит на нынешнем весе. */
@Composable
private fun WeightRuler(kg: Double, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.bodyMedium.copy(color = Palette.Ivory)
    val height = with(LocalDensity.current) { 72.dp + label.lineHeight.toDp() }
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = "Вес ${formatKg(kg)} килограмма на линейке" },
    ) {
        val step = 8.9.dp.toPx()
        val now = (kg * 10).roundToInt()
        val half = (size.width / 2 / step).toInt() + 1
        val top = 14.dp.toPx()
        for (i in now - half..now + half) {
            if (i < 0) continue
            val x = size.width / 2 + ((i - kg * 10) * step).toFloat()
            val (h, w, c) = when {
                i % 10 == 0 -> Triple(50.dp, 3.dp, Palette.Ivory)
                i % 5 == 0 -> Triple(35.dp, 1.5.dp, Palette.TextHint)
                else -> Triple(22.dp, 1.5.dp, Palette.TextHint)
            }
            drawRect(c, Offset(x - w.toPx() / 2, top), Size(w.toPx(), h.toPx()))
            if (i % 10 == 0) {
                val t = measurer.measure("${i / 10}", label)
                drawText(t, topLeft = Offset(x - t.size.width / 2f, 70.dp.toPx()))
            }
        }
        drawRect(Palette.Mark, Offset(size.width / 2 - 2.5.dp.toPx(), 0f), Size(5.dp.toPx(), 64.dp.toPx() + 6.dp.toPx()))
    }
}

/** На сколько вырос рабочий вес (или повторы, секунды) примерно за два месяца. */
internal class Gain(val text: String, val share: Double)

private fun top(x: ExerciseInsight, s: com.trenapp.domain.ExerciseSession): Double = when (x.exercise.trackType) {
    TrackType.WEIGHT_REPS -> s.sets.maxOfOrNull { it.weight } ?: 0.0
    TrackType.TIME -> s.sets.maxOfOrNull { it.durationSec }?.toDouble() ?: 0.0
    else -> s.sets.maxOfOrNull { it.reps }?.toDouble() ?: 0.0
}

internal fun strengthGain(x: ExerciseInsight): Gain? {
    val sessions = x.sessions.filter { it.regular }.sortedBy { it.startedAt }
    val last = sessions.lastOrNull() ?: return null
    val day = 86_400_000L
    val first = sessions.first { it.startedAt >= last.startedAt - 62 * day }
    val was = top(x, first)
    val diff = top(x, last) - was
    if (diff <= 0) return null
    val days = ((last.startedAt - first.startedAt) / day).toInt().coerceAtLeast(1)
    val span = when {
        days >= 53 -> "два месяца"
        days >= 14 -> (days / 7).let { "$it ${com.trenapp.ui.plural(it, "неделю", "недели", "недель")}" }
        else -> "$days ${com.trenapp.ui.plural(days, "день", "дня", "дней")}"
    }
    val unit = when (x.exercise.trackType) {
        TrackType.WEIGHT_REPS -> ""
        TrackType.TIME -> " сек"
        else -> " " + com.trenapp.ui.plural(diff.toInt(), "повтор", "повтора", "повторов")
    }
    return Gain("плюс ${formatKg(diff)}$unit за $span", if (was > 0) diff / was else 1.0)
}

/** Упражнение: рисунок, что изменилось и крупно рабочий вес последней тренировки. */
@Composable
private fun LiftRow(x: ExerciseInsight, level: String?, onClick: () -> Unit) {
    val now = x.sessions.filter { it.regular }.maxByOrNull { it.startedAt }?.let { top(x, it) } ?: 0.0
    val unit = when (x.exercise.trackType) {
        TrackType.WEIGHT_REPS -> "кг"
        TrackType.TIME -> "сек"
        else -> "раз"
    }
    val note = when (x.status.trend) {
        Trend.RISING -> strengthGain(x)?.text ?: "растёт"
        Trend.HOLDING -> "держится"
        Trend.STALLED -> "без роста ${x.status.without} ${com.trenapp.domain.ruPlural(x.status.without, "тренировку", "тренировки", "тренировок")}"
        Trend.DECLINING -> "снижается"
        Trend.NEW -> "мало данных"
    }
    Column {
        Hairline()
        Row(
            Modifier.fillMaxWidth().wideClick(onClick = onClick).padding(vertical = 10.dp).heightIn(min = 66.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(appContainer().exerciseImages.frames(x.exercise.id), width = 78.dp, height = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(x.exercise.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                if (level != null) Text(level, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
            if (now > 0) {
                Spacer(Modifier.width(10.dp))
                Text("${formatKg(now)} $unit", style = Figure.small, color = Palette.Ivory, maxLines = 1)
            }
        }
    }
}

/** Сила по всем упражнениям: что растёт, что держится, где встало. */
@Composable
fun StrengthScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val container = appContainer()
    val insights by container.plateau.insights.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        BackBar(onBack)
        val p = profile ?: return@Column
        val items = insights?.filter { it.status.trend != Trend.NEW } ?: return@Column
        LazyColumn(contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp)) {
            item {
                Text("Сила", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                Text(
                    "Растёт в ${items.count { it.status.trend == Trend.RISING }} из ${items.size}. Справа вес последней тренировки.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
            }
            items(items, key = { it.exercise.id }) { x ->
                val level = StrengthLevels.standing(x.exercise, x.sessions.flatMap { s -> s.sets.map { it.weight to it.reps } }, p.weightKg, p.sex)?.level?.title
                LiftRow(x, level?.let { "Уровень: ${it.lowercase()}" }) { onOpen(x.exercise.id) }
            }
        }
    }
}

/** Все завершённые тренировки, частями по 10–100. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpenSession: (Long) -> Unit) {
    val container = appContainer()
    var limit by rememberSaveable { mutableIntStateOf(FIRST_PAGE) }
    val history by remember(limit) { container.workouts.historyPage(limit) }.collectAsStateWithLifecycle(initialValue = null)
    val count by container.workouts.finishedCount.collectAsStateWithLifecycle(initialValue = null)
    // Пока грузится следующая часть, прежняя остаётся на месте: список не прыгает.
    var shown by remember { mutableStateOf<List<SessionSummary>?>(null) }
    LaunchedEffect(history) { history?.let { shown = it } }
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        BackBar(onBack)
        val list = shown ?: return@Column
        val total = count ?: return@Column
        LazyColumn(contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp)) {
            item {
                Text("История тренировок", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                Text(
                    if (total == 0) {
                        "Здесь появятся завершённые тренировки: дата, длительность, подходы и общий поднятый вес."
                    } else {
                        "Показано ${list.size} из $total"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
            }
            items(list, key = { it.id }) { s ->
                Hairline()
                SessionRow(s) { onOpenSession(s.id) }
            }
            if (total > 0) {
                item(key = "more") {
                    val remaining = (total - list.size).coerceAtLeast(0)
                    Hairline()
                    if (remaining > 0 || list.size > FIRST_PAGE) {
                        FlowRow(
                            Modifier.padding(top = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            moreSteps(remaining).forEach { step -> TonalButton("Ещё $step", { limit = list.size + step }, compact = true) }
                            if (list.size > FIRST_PAGE) QuietLink("Свернуть", { limit = FIRST_PAGE })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: SessionSummary, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    ListRow(
        title = s.title,
        subtitle = "${minutesCount(minutes)}, ${setsCount(s.sets)}" + if (s.volume > 0) ", ${formatVolume(s.volume)}" else "",
        trailing = formatDate(s.startedAt).substringBefore(","),
        onClick = onClick,
    )
}
