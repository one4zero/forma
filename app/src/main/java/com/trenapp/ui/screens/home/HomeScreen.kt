package com.trenapp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.QuietLink
import androidx.compose.ui.draw.clip
import com.trenapp.domain.Schedule
import com.trenapp.ui.setsCount
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProfileAdvice
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.components.DayMark
import com.trenapp.ui.components.MiniMacro
import com.trenapp.ui.components.TipsCard
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.WeekStrip
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)
private val dayLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun HomeScreen(
    onOpenTraining: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenDay: (Long) -> Unit,
    onOpenResult: (Long) -> Unit,
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val program by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val targets = NutritionCalculator.targets(profile)
    val advice = ProfileAdvice.forProfile(profile, targets, reentryDaysLeft = program?.reentryDaysLeft)
    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()
    val totals by remember(todayEpoch) { container.nutrition.totals(todayEpoch) }
        .collectAsStateWithLifecycle(initialValue = com.trenapp.data.db.DayTotals())
    val water by remember(todayEpoch) { container.nutrition.water(todayEpoch) }.collectAsStateWithLifecycle(initialValue = 0)
    val meals by remember(todayEpoch) { container.nutrition.meals(todayEpoch) }.collectAsStateWithLifecycle(initialValue = emptyList())
    // Одна подсказка «что дальше»: сколько оставить на следующий приём пищи.
    val nextMeal = if (meals.isEmpty()) null else com.trenapp.domain.NutritionCoach.nextMeal(
        targets,
        meals.groupBy { m -> com.trenapp.data.model.MealType.entries.firstOrNull { it.name == m.mealType } ?: com.trenapp.data.model.MealType.SNACK }
            .mapValues { (_, list) -> com.trenapp.domain.MealIntake(list.sumOf { it.kcal }, list.sumOf { it.protein }) },
        java.time.LocalTime.now(),
    )
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStartMs = remember(monday) { monday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val starts by remember(weekStartMs) { container.workouts.finishedStartsSince(weekStartMs) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val doneDays = starts.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().dayOfWeek }.toSet()
    val recentFrom = remember(todayEpoch) { today.minusDays(21).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val recent by remember(recentFrom) { container.workouts.finishedStartsSince(recentFrom) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val last by container.workouts.lastFinished.collectAsStateWithLifecycle(initialValue = null)
    val week = dayLabels.mapIndexed { i, label ->
        val dow = DayOfWeek.of(i + 1)
        DayMark(label, isToday = today.dayOfWeek == dow, isDone = dow in doneDays)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(start = 4.dp, top = 8.dp)) {
                Text(
                    if (profile.name.isNotBlank()) "Привет, ${profile.name}" else "Привет",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.Ivory,
                )
                Text(
                    today.format(dateFormat).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
        }

        item { com.trenapp.ui.screens.training.ProgramOutdatedCard(onRebuilt = onOpenOverview) }

        item {
            val running = unfinished
            val p = program
            val next = p?.nextDay
            when {
                running != null -> SoftCard(onClick = { onOpenWorkout(running.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (running.pausedAt != null) "Тренировка на паузе" else "Тренировка идёт",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextSecondary,
                            )
                            Text(running.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                        }
                        Spacer(Modifier.width(12.dp))
                        PillButton("Продолжить", { onOpenWorkout(running.id) }, compact = true)
                    }
                }
                p != null && next != null -> {
                    val days = recent.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
                    val nextDate = Schedule.nextDate(days, p.program.daysPerWeek, today)
                    SoftCard(onClick = { onOpenDay(next.day.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Следующая тренировка ${Schedule.label(nextDate, today)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                                Text(next.day.name, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                                Text(
                                    "${exercisesCount(next.exercises.size)}, ${aboutMinutes(next.minutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            PillButton("Начать", {
                                scope.launch { onOpenWorkout(container.workouts.startFromDay(next)) }
                            }, compact = true)
                        }
                        if (p.reentryDaysLeft > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Облегчённый режим: по 2 рабочих подхода и запас 3–4 повтора.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.Ivory,
                            )
                        }
                    }
                }
                else -> SoftCard {
                    Text("Программа ещё не собрана", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Для цели «${profile.goal.short}» подойдёт схема " +
                            "«${ProgramAdvisor.splitName(profile.daysPerWeek)}», ${profile.daysPerWeek} " +
                            "${daysWord(profile.daysPerWeek)} в неделю. Упражнения и подходы подберутся под ваш опыт, " +
                            "потом их можно поменять.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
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

        item {
            // Неделя и последняя тренировка — одна карточка.
            SoftCard(padding = PaddingValues(start = 16.dp, end = 12.dp, top = 14.dp, bottom = if (last != null) 4.dp else 14.dp)) {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(end = 4.dp)) {
                    Text("Эта неделя", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    Text(
                        "${starts.size} из ${program?.program?.daysPerWeek ?: profile.daysPerWeek} тренировок",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(end = 4.dp)) { WeekStrip(week) }
                last?.let { l ->
                    val date = Instant.ofEpochMilli(l.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    val minutes = (((l.finishedAt ?: l.startedAt) - l.startedAt - l.pausedMs).coerceAtLeast(0) / 60_000).toInt()
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = Palette.Divider)
                    ListRow(
                        title = "Последняя: ${l.title}",
                        subtitle = "${Schedule.ago(date, today).replaceFirstChar { it.uppercase() }}, $minutes мин, ${setsCount(l.sets)}",
                        onClick = { onOpenResult(l.id) },
                        modifier = Modifier.padding(start = 0.dp),
                    )
                }
            }
        }

        item {
            SoftCard(onClick = onOpenNutrition) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Питание", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    val left = targets.kcal - totals.kcal.roundToInt()
                    Text(
                        if (left >= 0) "осталось $left ккал" else "сверх нормы ${-left} ккал",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Meter(ratio(totals.kcal, targets.kcal), if (totals.kcal > targets.kcal * 1.1) Palette.Danger else Palette.Ivory, height = 6.dp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniMacro("Белок", "${totals.protein.roundToInt()}/${targets.protein}", ratio(totals.protein, targets.protein), Palette.Protein, Modifier.weight(1f), stacked = true)
                    MiniMacro("Жиры", "${totals.fat.roundToInt()}/${targets.fat}", ratio(totals.fat, targets.fat), Palette.Fat, Modifier.weight(1f), stacked = true)
                    MiniMacro("Углеводы", "${totals.carbs.roundToInt()}/${targets.carbs}", ratio(totals.carbs, targets.carbs), Palette.Carbs, Modifier.weight(1f), stacked = true)
                    MiniMacro("Вода, л", "${formatL(water)}/${formatL(targets.waterMl)}", ratio(water.toDouble(), targets.waterMl), Palette.Water, Modifier.weight(1f), stacked = true)
                }
            }
        }
        if (nextMeal != null) {
            item { TipsCard(null, listOf(nextMeal.toTip())) }
        }

        if (advice.isNotEmpty()) {
            item { SectionTitle("Советы", Modifier.padding(start = 4.dp)) }
            item {
                var all by rememberSaveable { mutableStateOf(false) }
                Column {
                    TipsCard(null, (if (all) advice else advice.take(2)).map { it.toTip() })
                    if (advice.size > 2) {
                        QuietLink(if (all) "Свернуть" else "Ещё ${advice.size - 2}", { all = !all }, Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

private fun ratio(value: Double, target: Int): Float = if (target > 0) (value / target).toFloat() else 0f

private fun formatL(ml: Int): String = "%.1f".format(ru, ml / 1000.0)
