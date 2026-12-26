package com.trenapp.ui.screens.home

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.ui.components.HeadLine
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.font.FontWeight
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.FactLine
import com.trenapp.ui.components.FitTitle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.Setup
import com.trenapp.domain.Schedule
import com.trenapp.domain.formatKg
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ExerciseDrawing
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.WeekBars
import com.trenapp.ui.hoursMinutes
import com.trenapp.domain.weekLoad
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.nutrition.fmt1
import com.trenapp.ui.screens.progress.weightChange
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val ru get() = I18n.locale
private val dateFormat get() = DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)

/**
 * Главная — сводка дня: какая тренировка впереди, что с едой, водой и весом, как идёт неделя.
 * Каждый блок открывает свой раздел. Начать тренировку отсюда нельзя: это делают на вкладке «Тренировки».
 */
@Composable
fun HomeScreen(
    onOpenTraining: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenFasting: () -> Unit = {},
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    // null — ещё читается; пустой список — программы нет.
    val loaded by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val program = loaded?.firstOrNull()
    // Идущая тренировка вместе с упражнениями: на карточке стоит то, на котором остановились.
    val loadedRunning by remember { container.workouts.running.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val running = loadedRunning?.firstOrNull()
    val unfinished = running?.session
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
    val weekEndMs = remember(monday) { monday.plusWeeks(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val loadedWeek by remember(weekStartMs) { container.workouts.finishedBetween(weekStartMs, weekEndMs) }
        .collectAsStateWithLifecycle(initialValue = null)
    val recentFrom = remember(todayEpoch) { today.minusDays(21).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val loadedRecent by remember(recentFrom) { container.workouts.finishedStartsSince(recentFrom) }
        .collectAsStateWithLifecycle(initialValue = null)
    val streak by container.motivation.streak.collectAsStateWithLifecycle(initialValue = null)
    val loadedGoal by remember(todayEpoch) { container.motivation.goal(todayEpoch).map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)

    // Рисуем, когда база ответила: иначе первый кадр короче настоящего, блоки прыгают и теряется место прокрутки.
    val sessions = loadedWeek ?: return
    val recent = loadedRecent ?: return
    val monthGoal = (loadedGoal ?: return).firstOrNull()
    if (loaded == null || loadedRunning == null) return
    val nextDate = program?.let { p ->
        Schedule.nextDate(recent.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }, p.program.daysPerWeek, today)
    }
    // Идущая тренировка занимает свой день, даже если по плану он был другой.
    val plannedDay = unfinished?.let { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() } ?: nextDate
    val week = remember(sessions, monday, plannedDay, program) { weekLoad(sessions, monday, plannedDay, program?.nextDay?.minutes ?: 0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd(24.dp)),
    ) {
        item {
            Text(
                today.format(dateFormat).cap(),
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
            val next = program?.nextDay
            when {
                running != null -> TrainingBlock(
                    label = if (running.isPaused) t("Тренировка на паузе") else t("Тренировка идёт"),
                    title = running.session.title,
                    detail = running.current?.let { t("{0}\n{1} из {2} подходов", it.exercise.name, running.doneSets, running.totalSets) }
                        ?: t("Все упражнения сделаны").takeIf { running.allFinished },
                    frames = (running.current ?: running.exercises.lastOrNull())?.let { container.exerciseImages.frames(it.exercise.id) },
                    onClick = { onOpenWorkout(running.session.id) },
                ) { PillButton(t("Продолжить"), { onOpenWorkout(running.session.id) }, compact = true) }
                program != null && next != null && nextDate != null -> {
                    TrainingBlock(
                        label = if (nextDate == today) t("Сегодня тренировка") else t("Следующая тренировка {0}", Schedule.label(nextDate, today)),
                        title = next.day.name,
                        detail = "${exercisesCount(next.exercises.size)},\n${aboutMinutes(next.minutes)}",
                        frames = next.exercises.firstOrNull()?.let { container.exerciseImages.frames(it.exercise.id) },
                        onClick = onOpenTraining,
                    )
                }
                else -> SoftCard(padding = PaddingValues(top = 16.dp, bottom = 20.dp)) {
                    Text(t("Программы ещё нет"), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t("Для цели «{0}» подойдёт схема «{1}», " +
                            "{2} {3} в неделю.", profile.goal.short, tr(ProgramAdvisor.splitName(profile.daysPerWeek, Setup.of(profile))), profile.daysPerWeek, daysWord(profile.daysPerWeek)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    PillButton(
                        t("Собрать программу"),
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
            Slab(top = 12.dp, bottom = 14.dp) {
                Column(Modifier.wideClick(label = t("Открыть питание"), onClick = onOpenNutrition).padding(vertical = 10.dp)) {
                    HeadLine(
                        if (left >= 0) t("Осталось съесть") else t("Сверх нормы"),
                        t("съедено {0} из {1}", totals.kcal.roundToInt(), targets.kcal),
                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(500)),
                    )
                    Row(Modifier.padding(top = 2.dp, bottom = 8.dp)) {
                        FigureText(
                            "${abs(left)}",
                            Figure.medium.copy(fontWeight = FontWeight(600)),
                            Modifier.weight(1f, fill = false).alignByBaseline(),
                            if (totals.kcal > targets.kcal * 1.1) Palette.Danger else Palette.Big,
                        )
                        Text(
                            t("ккал"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            modifier = Modifier.alignByBaseline().padding(start = 6.dp),
                        )
                    }
                    Meter(ratio(totals.kcal, targets.kcal), Palette.Fill, animated = true, track = Palette.Track)
                    FactLine(
                        t("Белок"), "${totals.protein.roundToInt()}", t("из {0} г", targets.protein),
                        Modifier.padding(top = 14.dp),
                        ratio(totals.protein, targets.protein), Palette.ProteinBar,
                    )
                    FactLine(
                        t("Вода"), fmt1(water / 1000.0), t("из {0} л", fmt1(targets.waterMl / 1000.0)),
                        Modifier.padding(top = 12.dp),
                        ratio(water.toDouble(), targets.waterMl), Palette.WaterBar,
                    )
                }
                FactLine(
                    t("Вес"),
                    formatKg(kg),
                    t("кг, ") + (weightChange(weights, todayEpoch) ?: if (weights.isEmpty()) t("из анкеты") else t("пока одно взвешивание")),
                    Modifier.wideClick(label = t("Открыть прогресс"), onClick = onOpenProgress).padding(vertical = 6.dp),
                )
            }
        }

        item(key = "week") {
            Block(cardBottom = 14.dp) { Column(Modifier.wideClick(label = t("Открыть календарь"), onClick = onOpenCalendar).padding(top = if (Look.flat) 30.dp else 0.dp)) {
                val plan = program?.program?.daysPerWeek ?: profile.daysPerWeek
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeadLine(
                        t("Эта неделя"),
                        if (sessions.size > plan) t("{0} при плане {1}", sessions.size, plan) else t("{0} из {1} тренировок", sessions.size, plan),
                        MaterialTheme.typography.titleLarge,
                        Modifier.weight(1f),
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Palette.TextHint,
                        modifier = Modifier.padding(start = 4.dp).size(20.dp),
                    )
                }
                val total = week.sumOf { it.minutes ?: 0 }
                FigureText(
                    hoursMinutes(total),
                    Figure.field.copy(fontWeight = FontWeight(600)),
                    Modifier.padding(top = 4.dp, bottom = 10.dp),
                    if (total > 0) Palette.Big else Palette.TextHint,
                )
                WeekBars(week, today)
                streak?.let { com.trenapp.ui.screens.motivation.streakText(it, today) }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 12.dp))
                }
                monthGoal?.let { com.trenapp.ui.screens.motivation.GoalLine(it, Modifier.padding(top = 20.dp)) }
                Spacer(Modifier.height(if (Look.flat) 18.dp else 2.dp))
            } }
        }
        val weekStep = deloadWeek
        if (weekStep != null || stalls.isNotEmpty()) {
            item(key = "plateau") {
                Block(cardTop = 4.dp, cardBottom = 4.dp) {
                if (Look.flat) Hairline()
                ListRow(
                    title = if (weekStep != null) {
                        t("Лёгкая неделя до {0}", com.trenapp.ui.screens.training.dayMonth((weekStep.untilAt ?: 0) - 1))
                    } else {
                        t("Прогресс встал: {0}", stalls.first().exercise.name) + if (stalls.size > 1) t(" и ещё {0}", stalls.size - 1) else ""
                    },
                    subtitle = if (weekStep != null) t("Веса на 10 % ниже и подходов меньше") else t("Что попробовать, на вкладке «Тренировки»"),
                    onClick = onOpenTraining,
                )
                }
            }
        }
    }
}

/** Ближайшая тренировка: название крупно, рядом рисунок первого упражнения стоит на полосе под ним. */
@Composable
private fun TrainingBlock(
    label: String,
    title: String,
    detail: String?,
    frames: List<String>?,
    onClick: () -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    val flat = Look.flat
    Block(cardBottom = 12.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth().wideClick(onClick = onClick).padding(top = if (flat) 16.dp else 0.dp, bottom = if (flat) 26.dp else 6.dp)) {
            // Названию оставляем место под длинное слово, рисунок занимает остальное и стоит по середине блока.
            val art = (maxWidth - 182.dp).coerceIn(120.dp, 160.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    FitTitle(title, Figure.large, Modifier.fillMaxWidth().padding(top = 4.dp), maxLines = 2, color = Palette.Big)
                    if (detail != null) {
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (action != null) {
                        Spacer(Modifier.height(14.dp))
                        action()
                    }
                }
                if (frames != null) {
                    Spacer(Modifier.width(12.dp))
                    ExerciseDrawing(frames, Modifier.size(width = art, height = 128.dp), alignment = Alignment.CenterEnd)
                }
            }
        }
    }
}

private fun ratio(value: Double, target: Int): Float = if (target > 0) (value / target).toFloat() else 0f
