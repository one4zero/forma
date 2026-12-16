package com.trenapp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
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
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.DayMark
import com.trenapp.ui.components.CalorieRing
import com.trenapp.ui.components.ExerciseThumbStrip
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
            Column(Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)) {
                Text(
                    if (profile.name.isNotBlank()) "Привет, ${profile.name}" else "Привет",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Palette.Ivory,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    today.format(dateFormat).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyMedium,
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
                running != null -> SoftCard {
                    Text(if (running.pausedAt != null) "Тренировка на паузе" else "Тренировка идёт", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                    Text(running.title, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Spacer(Modifier.height(14.dp))
                    PillButton("Продолжить тренировку", { onOpenWorkout(running.id) }, Modifier.fillMaxWidth())
                }
                p != null && next != null -> {
                    val days = recent.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
                    val nextDate = Schedule.nextDate(days, p.program.daysPerWeek, today)
                    SoftCard(onClick = { onOpenDay(next.day.id) }, padding = PaddingValues(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Следующая тренировка ${Schedule.label(nextDate, today)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                                Text(next.day.name, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                                Text(
                                    "${exercisesCount(next.exercises.size)}, ${aboutMinutes(next.minutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(Palette.Lime),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Посмотреть тренировку и начать",
                                    tint = Palette.OnLime,
                                )
                            }
                        }
                        if (next.exercises.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            ExerciseThumbStrip(next.exercises.map { container.exerciseImages.frames(it.exercise.id) }, size = 40.dp)
                        }
                        if (p.reentryDaysLeft > 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Облегчённый режим: по 2 рабочих подхода и запас 3–4 повтора.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.Ivory,
                            )
                        }
                    }
                }
                else -> SoftCard {
                    Text("Программа ещё не собрана", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Для цели «${profile.goal.short}» подойдёт схема " +
                            "«${ProgramAdvisor.splitName(profile.daysPerWeek)}», ${profile.daysPerWeek} " +
                            "${daysWord(profile.daysPerWeek)} в неделю. Упражнения и подходы подберутся под ваш опыт, " +
                            "потом их можно поменять.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    PillButton(
                        "Собрать программу",
                        {
                            scope.launch {
                                container.programs.generate(profile)
                                onOpenOverview()
                            }
                        },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        last?.let { l ->
            item {
                val date = Instant.ofEpochMilli(l.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                val minutes = (((l.finishedAt ?: l.startedAt) - l.startedAt - l.pausedMs).coerceAtLeast(0) / 60_000).toInt()
                Surface(onClick = { onOpenResult(l.id) }, color = Palette.Card, shape = RoundedCornerShape(20.dp)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Последняя: ${l.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Palette.Ivory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${Schedule.ago(date, today).replaceFirstChar { it.uppercase() }}, $minutes мин, ${setsCount(l.sets)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextSecondary,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Palette.TextHint)
                    }
                }
            }
        }

        item {
            SoftCard {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Эта неделя", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    Text(
                        "${starts.size} из ${program?.program?.daysPerWeek ?: profile.daysPerWeek} тренировок",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                WeekStrip(week)
            }
        }

        item {
            SoftCard(onClick = onOpenNutrition) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Питание", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    Text("${totals.kcal.roundToInt()} из ${targets.kcal} ккал", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CalorieRing(totals.kcal.roundToInt(), targets.kcal)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        MiniMacro("Белок", "${totals.protein.roundToInt()} / ${targets.protein} г", ratio(totals.protein, targets.protein), Palette.Protein)
                        MiniMacro("Жиры", "${totals.fat.roundToInt()} / ${targets.fat} г", ratio(totals.fat, targets.fat), Palette.Fat)
                        MiniMacro("Углеводы", "${totals.carbs.roundToInt()} / ${targets.carbs} г", ratio(totals.carbs, targets.carbs), Palette.Carbs)
                        MiniMacro("Вода", "${formatL(water)} / ${formatL(targets.waterMl)} л", ratio(water.toDouble(), targets.waterMl), Palette.Water)
                    }
                }
            }
        }
        if (nextMeal != null) {
            item { TipsCard(null, listOf(nextMeal.toTip())) }
        }

        item { SectionTitle("Советы для вас", Modifier.padding(start = 4.dp)) }
        item { TipsCard(null, advice.map { it.toTip() }) }
    }
}

private fun ratio(value: Double, target: Int): Float = if (target > 0) (value / target).toFloat() else 0f

private fun formatL(ml: Int): String = "%.1f".format(ru, ml / 1000.0)
