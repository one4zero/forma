package com.trenapp.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.Advice
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProfileAdvice
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.Schedule
import com.trenapp.domain.formatKg
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.DayMark
import com.trenapp.ui.components.ExerciseDrawing
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TipsCard
import com.trenapp.ui.components.WeekStrip
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.tipKey
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.nutrition.fmt1
import com.trenapp.ui.screens.progress.weightChange
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val ru = Locale.forLanguageTag("ru")
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)
private val dayLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

/**
 * Главная — сводка дня: какая тренировка впереди, что с едой, водой и весом, как идёт неделя.
 * Каждый блок открывает свой раздел. Начать тренировку отсюда нельзя: это делают на вкладке «Тренировки».
 */
@Composable
fun HomeScreen(
    onOpenTraining: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenFasting: () -> Unit = {},
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    // null — ещё читается; пустой список — программы нет.
    val loaded by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val program = loaded?.firstOrNull()
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val targets = NutritionCalculator.targets(profile)
    val clock = com.trenapp.ui.screens.fasting.rememberNow()
    val today = clock.toLocalDate()
    val todayEpoch = today.toEpochDay()
    val totals by remember(todayEpoch) { container.nutrition.totals(todayEpoch) }
        .collectAsStateWithLifecycle(initialValue = com.trenapp.data.db.DayTotals())
    val water by remember(todayEpoch) { container.nutrition.water(todayEpoch) }.collectAsStateWithLifecycle(initialValue = 0)
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = emptyList())
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val deloadWeek by container.plateau.activeWeek.collectAsStateWithLifecycle(initialValue = null)
    val stalls by container.plateau.stalls.collectAsStateWithLifecycle(initialValue = emptyList())
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStartMs = remember(monday) { monday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val starts by remember(weekStartMs) { container.workouts.finishedStartsSince(weekStartMs) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val doneDays = starts.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().dayOfWeek }.toSet()
    val recentFrom = remember(todayEpoch) { today.minusDays(21).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val recent by remember(recentFrom) { container.workouts.finishedStartsSince(recentFrom) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val streak by container.motivation.streak.collectAsStateWithLifecycle(initialValue = null)
    val monthGoal by remember(todayEpoch) { container.motivation.goal(todayEpoch) }.collectAsStateWithLifecycle(initialValue = null)
    val week = dayLabels.mapIndexed { i, label ->
        val dow = DayOfWeek.of(i + 1)
        DayMark(label, isToday = today.dayOfWeek == dow, isDone = dow in doneDays)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 24.dp),
    ) {
        item {
            Text(
                today.format(dateFormat).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Ivory,
                modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
            )
        }
        item { com.trenapp.ui.screens.training.ProgramOutdatedCard(onRebuilt = onOpenOverview, modifier = Modifier.padding(bottom = 16.dp)) }
        if (fast.isFastDay(todayEpoch)) {
            item(key = "fast") {
                SoftCard(padding = PaddingValues(vertical = 8.dp)) {
                    com.trenapp.ui.screens.fasting.FastLine(
                        com.trenapp.ui.screens.fasting.fastState(fast, today, clock),
                        onClick = if (fast.city == null) onOpenFasting else onOpenNutrition,
                    )
                }
            }
        }
        item(key = "training") {
            val running = unfinished
            val next = program?.nextDay
            when {
                running != null -> TrainingBlock(
                    label = if (running.pausedAt != null) "Тренировка на паузе" else "Тренировка идёт",
                    title = running.title,
                    detail = null,
                    frames = null,
                    onClick = { onOpenWorkout(running.id) },
                ) { PillButton("Продолжить", { onOpenWorkout(running.id) }, compact = true) }
                program != null && next != null -> {
                    val days = recent.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
                    val nextDate = Schedule.nextDate(days, program.program.daysPerWeek, today)
                    TrainingBlock(
                        label = if (nextDate == today) "Сегодня тренировка" else "Следующая тренировка ${Schedule.label(nextDate, today)}",
                        title = next.day.name,
                        detail = "${exercisesCount(next.exercises.size)},\n${aboutMinutes(next.minutes)}",
                        frames = next.exercises.firstOrNull()?.let { container.exerciseImages.frames(it.exercise.id) },
                        onClick = onOpenTraining,
                    )
                }
                loaded == null -> Spacer(Modifier.height(170.dp))
                else -> SoftCard(padding = PaddingValues(top = 16.dp, bottom = 20.dp)) {
                    Text("Программы ещё нет", style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Для цели «${profile.goal.short}» подойдёт схема «${ProgramAdvisor.splitName(profile.daysPerWeek)}», " +
                            "${profile.daysPerWeek} ${daysWord(profile.daysPerWeek)} в неделю.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    PillButton(
                        "Собрать программу",
                        {
                            scope.launch {
                                container.programs.generate(profile)
                                onOpenOverview()
                            }
                        },
                        compact = true,
                    )
                }
            }
        }

        item(key = "facts") {
            val left = targets.kcal - totals.kcal.roundToInt()
            val kg = weights.lastOrNull { it.weight != null }?.weight ?: profile.weightKg
            Column(Modifier.fullBleed()) {
                Hairline()
                FactRow {
                    FactCell(
                        if (left >= 0) "Осталось съесть" else "Сверх нормы", "${abs(left)}", "ккал",
                        "съедено ${totals.kcal.roundToInt()} из ${targets.kcal}",
                        ratio(totals.kcal, targets.kcal), true, onOpenNutrition, Modifier.weight(1f),
                        color = if (totals.kcal > targets.kcal * 1.1) Palette.Danger else Palette.Ivory,
                    )
                    FactCell(
                        "Белок", "${totals.protein.roundToInt()}", "г", "из ${targets.protein} г",
                        ratio(totals.protein, targets.protein), false, onOpenNutrition, Modifier.weight(1f),
                    )
                }
                Hairline()
                FactRow {
                    FactCell(
                        "Вода", fmt1(water / 1000.0), "л", "из ${fmt1(targets.waterMl / 1000.0)} л",
                        ratio(water.toDouble(), targets.waterMl), true, onOpenNutrition, Modifier.weight(1f),
                    )
                    FactCell(
                        "Вес", formatKg(kg), "кг", weightChange(weights, todayEpoch) ?: if (weights.isEmpty()) "из анкеты" else "нужно второе взвешивание",
                        null, false, onOpenProgress, Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "week") {
            SoftCard(onClick = onOpenProgress, padding = PaddingValues(top = 16.dp, bottom = 18.dp), modifier = Modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Эта неделя", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    Text(
                        "${starts.size} из ${program?.program?.daysPerWeek ?: profile.daysPerWeek} тренировок",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(14.dp))
                WeekStrip(week)
                streak?.let { com.trenapp.ui.screens.motivation.streakText(it, today) }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 14.dp))
                }
                monthGoal?.let {
                    Spacer(Modifier.height(14.dp))
                    com.trenapp.ui.screens.motivation.GoalLine(it)
                }
            }
        }
        val weekStep = deloadWeek
        if (weekStep != null || stalls.isNotEmpty()) {
            item(key = "plateau") {
                Hairline()
                ListRow(
                    title = if (weekStep != null) {
                        "Лёгкая неделя до ${com.trenapp.ui.screens.training.dayMonth((weekStep.untilAt ?: 0) - 1)}"
                    } else {
                        "Прогресс встал: ${stalls.first().exercise.name}" + if (stalls.size > 1) " и ещё ${stalls.size - 1}" else ""
                    },
                    subtitle = if (weekStep != null) "Веса на 10 % ниже и подходов меньше" else "Что попробовать, на вкладке «Тренировки»",
                    onClick = onOpenTraining,
                )
            }
        }
        item(key = "advice") { AdviceRow(ProfileAdvice.forProfile(profile, targets, reentryDaysLeft = program?.reentryDaysLeft)) }
    }
}

/** Ближайшая тренировка: название крупно, справа рисунок первого упражнения. */
@Composable
private fun TrainingBlock(
    label: String,
    title: String,
    detail: String?,
    frames: List<String>?,
    onClick: () -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    SoftCard(onClick = onClick, padding = PaddingValues(top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                FigureText(title, Figure.large, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp))
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                if (action != null) {
                    Spacer(Modifier.height(4.dp))
                    action()
                }
            }
            if (frames != null) {
                Spacer(Modifier.width(12.dp))
                ExerciseDrawing(frames, Modifier.size(width = 126.dp, height = 148.dp), alignment = Alignment.CenterEnd, large = true)
            }
        }
    }
}

/** Две клетки в ряд, между ними черта. */
@Composable
private fun FactRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(Palette.Divider, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.dp.toPx())
        },
        content = content,
    )
}

/** Одна цифра дня: подпись, число с единицей, сколько от нормы. */
@Composable
private fun FactCell(
    label: String,
    value: String,
    unit: String,
    note: String,
    fraction: Float?,
    left: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Ivory,
) {
    Column(
        modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = if (left) PagePad else 18.dp, end = if (left) 16.dp else PagePad, top = 14.dp, bottom = 14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            FigureText(value, Figure.medium, Modifier.weight(1f, fill = false), color)
            Text(unit, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.padding(start = 5.dp, bottom = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (fraction != null) Meter(fraction, color, animated = true) else Spacer(Modifier.height(5.dp))
        Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
    }
}

/** Советы не висят на сводке: одна строка с их числом, сами советы открываются снизу экрана. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdviceRow(advice: List<Advice>) {
    val store = appContainer().profileStore
    val scope = rememberCoroutineScope()
    val hidden by store.hiddenTips.collectAsStateWithLifecycle(initialValue = null)
    val gone = hidden ?: return
    val shown = advice.filter { tipKey(it.title) !in gone }
    val hiddenCount = advice.size - shown.size
    var open by remember { mutableStateOf(false) }
    if (advice.isEmpty()) return
    Hairline()
    ListRow("Советы", trailing = if (shown.isEmpty()) "все прочитаны" else "${shown.size}", onClick = { open = true })
    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
                Text("Советы", style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                Spacer(Modifier.height(10.dp))
                if (shown.isEmpty()) {
                    Text("Все советы прочитаны и убраны.", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                } else {
                    TipsCard(null, shown.map { it.toTip() }, onHide = { tip -> scope.launch { store.hideTip(tipKey(tip.title)) } })
                }
                if (hiddenCount > 0) QuietLink("Вернуть убранные: $hiddenCount", { scope.launch { store.showHiddenTips() } }, color = Palette.TextHint)
            }
        }
    }
}

private fun ratio(value: Double, target: Int): Float = if (target > 0) (value / target).toFloat() else 0f
