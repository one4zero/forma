package com.trenapp.ui.screens.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.ScreenHeader
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.ExerciseCell
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ActiveProgram
import com.trenapp.data.repo.ProgramDayView
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ExerciseThumb
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Вкладка «Тренировки»: ближайший день программы сеткой рисунков и кнопка «Начать»,
 * ниже остальные дни, все упражнения и свободная тренировка.
 */
@Composable
fun TrainingScreen(
    onOpenDay: (Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenProgress: (String) -> Unit = {},
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    // null — ещё читается; пустой список — программы нет.
    val loaded by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val program = loaded?.firstOrNull()
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val stalls by container.plateau.stalls.collectAsStateWithLifecycle(initialValue = emptyList())
    val week by container.plateau.activeWeek.collectAsStateWithLifecycle(initialValue = null)
    val weekReason by container.plateau.weekSuggestion.collectAsStateWithLifecycle(initialValue = null)
    val returns by container.plateau.returns.collectAsStateWithLifecycle(initialValue = emptyList())
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val now = com.trenapp.ui.screens.fasting.rememberNow(60_000)
    val scope = rememberCoroutineScope()
    var rebuild by remember { mutableStateOf(false) }
    val fastNote = if (fast.isFastDay(now.toLocalDate().toEpochDay())) {
        fast.times(now.toLocalDate())?.let { t ->
            if (now.toLocalTime() < t.iftar.plusMinutes(150)) "Сегодня пост. " + com.trenapp.domain.FastingAdvice.workoutTiming(t) + "." else null
        } ?: "Сегодня пост: тренировка без отказа, веса держим, кардио спокойное."
    } else {
        null
    }

    if (loaded == null) return
    val p = program
    if (p == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 32.dp)) {
            ScreenHeader("Тренировки")
            BuildProgramCard(profile, onBuild = { days ->
                scope.launch {
                    container.programs.generate(profile, days)
                    onOpenOverview()
                }
            })
            Spacer(Modifier.height(24.dp))
            Hairline()
            ListRow(
                "Свободная тренировка",
                subtitle = "Добавляйте упражнения по ходу, подходы сохранятся в истории",
                onClick = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } },
            )
            Hairline()
            ListRow("Все упражнения", subtitle = "Рисунки и техника", onClick = onOpenLibrary)
        }
        return
    }

    val next = p.nextDay
    val running = unfinished
    val today = java.time.LocalDate.now()
    val since = remember(today) { today.minusDays(21).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val recent by remember(since) { container.workouts.finishedStartsSince(since) }.collectAsStateWithLifecycle(initialValue = null)
    val nextLabel = recent?.let { list ->
        val days = list.map { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        com.trenapp.domain.Schedule.label(com.trenapp.domain.Schedule.nextDate(days, p.program.daysPerWeek, today), today)
    }.orEmpty()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "day") {
            Column {
                Row(Modifier.padding(top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FigureText(next?.day?.name ?: p.program.name, Figure.large, Modifier.weight(1f))
                    if (next != null) {
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                if (running != null) "тренировка идёт" else nextLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                            )
                            Text(exercisesCount(next.exercises.size), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                        }
                    }
                }
                val notes = listOfNotNull(
                    if (p.reentryDaysLeft > 0) {
                        "Облегчённый режим ещё ${p.reentryDaysLeft} ${daysWord(p.reentryDaysLeft)}: по 2 рабочих подхода и запас 3–4 повтора."
                    } else {
                        null
                    },
                    fastNote,
                )
                notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 10.dp)) }
                if (next != null) DayGrid(next, container.exerciseImages, onOpenExercise) { onOpenDay(next.day.id) }
            }
        }
        item(key = "start") {
            if (running != null) {
                PillButton("Продолжить тренировку", { onOpenWorkout(running.id) }, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp))
            } else if (next != null) {
                PillButton(
                    "Начать тренировку",
                    { scope.launch { onOpenWorkout(container.workouts.startFromDay(next)) } },
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                    enabled = next.exercises.isNotEmpty(),
                )
            }
        }
        if (week != null || weekReason != null) {
            item(key = "week") {
                DeloadWeekCard(
                    active = week,
                    reason = weekReason,
                    onStart = { scope.launch { container.plateau.startWeek() } },
                    onSkip = { scope.launch { container.plateau.skipWeek() } },
                    onEnd = { s -> scope.launch { container.plateau.endWeek(s) } },
                )
            }
        }
        if (stalls.isNotEmpty() && week == null) {
            item(key = "stalls") {
                StallsCard(
                    stalls,
                    onApply = { s -> scope.launch { container.plateau.apply(s) } },
                    onHold = { s -> scope.launch { container.plateau.apply(s, com.trenapp.domain.StepKind.HOLD) } },
                    onOpen = onOpenProgress,
                )
            }
        }
        if (returns.isNotEmpty()) {
            item(key = "returns") {
                ReturnsCard(returns, onDecide = { r, revert -> scope.launch { container.plateau.finishReturn(r, revert) } })
            }
        }
        item {
            DaysCard(
                p,
                onOpenDay = onOpenDay,
                onOpenOverview = onOpenOverview,
            )
        }
        item(key = "more") {
            Column {
                Hairline()
                ListRow("Все упражнения", onClick = onOpenLibrary)
                Hairline()
                ListRow("Свободная тренировка", onClick = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } })
                Hairline()
                QuietLink("Пересобрать программу", { rebuild = true }, Modifier.offset(x = (-6).dp).padding(top = 8.dp), color = Palette.TextHint)
            }
        }
    }

    if (rebuild) {
        var days by remember { mutableIntStateOf(p.program.daysPerWeek) }
        ConfirmDialog(
            title = "Пересобрать программу?",
            text = "Текущая программа и ваши правки в ней заменятся новой. История тренировок останется.",
            confirm = "Пересобрать",
            onConfirm = {
                rebuild = false
                scope.launch {
                    container.programs.generate(profile, days)
                    onOpenOverview()
                }
            },
            onDismiss = { rebuild = false },
        ) {
            DaysPicker(days) { days = it }
            Spacer(Modifier.height(8.dp))
            Text(
                "Схема «${ProgramAdvisor.splitName(days)}»",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
        }
    }
}

@Composable
private fun BuildProgramCard(profile: UserProfile, onBuild: (Int) -> Unit) {
    var days by rememberSaveable(profile.daysPerWeek) { mutableIntStateOf(profile.daysPerWeek) }
    SoftCard {
        Text("Соберём программу под вашу цель", style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Text(
            "Цель «${profile.goal.short}», опыт «${profile.experience.title.lowercase()}». " +
                ProgramAdvisor.repScheme(profile.goal) + ".",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Text("Тренировок в неделю", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        Spacer(Modifier.height(12.dp))
        DaysPicker(days) { days = it }
        Spacer(Modifier.height(10.dp))
        Text(
            "Схема «${ProgramAdvisor.splitName(days)}»",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        PillButton("Собрать программу", { onBuild(days) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun DaysPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (2..6).forEach { d ->
            val isSel = d == selected
            Surface(
                onClick = { onSelect(d) },
                shape = ControlShape,
                color = if (isSel) Palette.Ivory else Palette.CardHighest,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "$d",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isSel) Palette.Ground else Palette.Ivory,
                    )
                }
            }
        }
    }
}

/** Упражнения дня сеткой 2 × 3. Если их больше шести, последняя клетка ведёт на весь день. */
@Composable
private fun DayGrid(day: ProgramDayView, images: com.trenapp.data.repo.ExerciseImages, onOpen: (String) -> Unit, onAll: () -> Unit) {
    val shown = if (day.exercises.size <= GRID) day.exercises else day.exercises.take(GRID - 1)
    val rest = day.exercises.size - shown.size
    Column(Modifier.fullBleed()) {
        Hairline()
        (0 until (shown.size + (if (rest > 0) 1 else 0) + 1) / 2).forEach { r ->
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                listOf(r * 2, r * 2 + 1).forEach { i ->
                    val e = shown.getOrNull(i)
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    when {
                        e != null -> ExerciseCell(
                            e.exercise.name, shortPlan(e), images.frames(e.exercise.id), i % 2 == 0, { onOpen(e.exercise.id) }, cell,
                        )
                        i == shown.size && rest > 0 -> Column(
                            cell.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAll).padding(start = 14.dp, end = PagePad),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("Ещё $rest", style = Figure.small, color = Palette.Ivory)
                            Text("весь день и правка", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                        else -> Spacer(cell)
                    }
                }
            }
        }
        // Нижняя черта клетки «Ещё»: у клеток с рисунком она своя.
        if (rest > 0) Hairline()
    }
}

private const val GRID = 6

/** «4 × 6–8»: без отдыха, его видно на самом упражнении. */
internal fun shortPlan(e: com.trenapp.data.repo.PlannedExercise): String = planLabel(e).substringBefore(",")

/** Все дни программы одним списком: название, мышцы, длительность. */
@Composable
private fun DaysCard(p: ActiveProgram, onOpenDay: (Long) -> Unit, onOpenOverview: () -> Unit) {
    SoftCard(padding = PaddingValues(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Дни программы", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            QuietLink("Вся программа", onOpenOverview, Modifier.offset(x = 6.dp))
        }
        p.days.forEachIndexed { i, d ->
            if (i > 0) Hairline()
            ListRow(
                title = d.day.name,
                subtitle = d.day.focus.ifBlank { null },
                trailing = if (d.day.dayIndex == p.nextDay?.day?.dayIndex) "следующий" else "${d.minutes} мин",
                onClick = { onOpenDay(d.day.id) },
            )
        }
    }
}
