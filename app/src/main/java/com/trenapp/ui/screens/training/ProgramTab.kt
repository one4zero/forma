package com.trenapp.ui.screens.training

import com.trenapp.ui.components.FitTitle
import com.trenapp.ui.components.DrawingRow
import androidx.compose.foundation.layout.offset
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.Slab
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ActiveProgram
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Подсказки программы: застой, лёгкая неделя и возврат к прежнему варианту. */
private class Notices(
    val stalls: List<com.trenapp.data.repo.ExerciseInsight>,
    val week: com.trenapp.data.db.PlateauStepEntity?,
    val weekReason: String?,
    val returns: List<com.trenapp.data.repo.ReturnItem>,
)

/**
 * Раздел «Программа» на вкладке «Тренировки», тремя блоками: ближайший день списком упражнений, на полосе
 * все дни программы и под ней свободная тренировка. Кнопка «Начать» всегда под рукой, над вкладками.
 */
@Composable
internal fun ProgramPage(
    onOpenDay: (Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenProgress: (String) -> Unit,
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    // null — ещё читается; пустой список — программы нет.
    val loaded by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val program = loaded?.firstOrNull()
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    // Подсказки приходят вместе: появись они после списка, он потерял бы место, где его оставили.
    val loadedNotices by remember {
        combine(container.plateau.stalls, container.plateau.activeWeek, container.plateau.weekSuggestion, container.plateau.returns) { stalls, week, reason, returns ->
            Notices(stalls, week, reason, returns)
        }
    }.collectAsStateWithLifecycle(initialValue = null)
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
        }
        return
    }
    val notices = loadedNotices ?: return

    val next = p.nextDay
    val running = unfinished
    val today = java.time.LocalDate.now()
    val since = remember(today) { today.minusDays(21).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val recent by remember(since) { container.workouts.finishedStartsSince(since) }.collectAsStateWithLifecycle(initialValue = null)
    val nextLabel = recent?.let { list ->
        val days = list.map { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        com.trenapp.domain.Schedule.label(com.trenapp.domain.Schedule.nextDate(days, p.program.daysPerWeek, today), today)
    }.orEmpty()
    Column(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "day") {
            Column {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitTitle(
                        when {
                            running != null -> "Тренировка идёт"
                            next == null -> "Программа"
                            else -> nextLabel.replaceFirstChar { it.uppercase() }
                        },
                        MaterialTheme.typography.titleLarge,
                        Modifier.weight(1f),
                        maxLines = 3,
                    )
                    if (next != null) QuietLink("Весь день и правка", { onOpenDay(next.day.id) }, Modifier.offset(x = 6.dp), color = Palette.Ivory)
                }
                FigureText(next?.day?.name ?: p.program.name, Figure.large, Modifier.fillMaxWidth())
                if (next != null) {
                    Text(
                        "${exercisesCount(next.exercises.size)}, ${aboutMinutes(next.minutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                    )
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
                next?.exercises?.forEachIndexed { i, e ->
                    DrawingRow(
                        frames = container.exerciseImages.frames(e.exercise.id),
                        title = e.exercise.name,
                        note = shortPlan(e),
                        line = i > 0,
                        onClick = { onOpenExercise(e.exercise.id) },
                    )
                }
            }
        }
        if (notices.week != null || notices.weekReason != null) {
            item(key = "week") {
                DeloadWeekCard(
                    active = notices.week,
                    reason = notices.weekReason,
                    onStart = { scope.launch { container.plateau.startWeek() } },
                    onSkip = { scope.launch { container.plateau.skipWeek() } },
                    onEnd = { s -> scope.launch { container.plateau.endWeek(s) } },
                )
            }
        }
        if (notices.stalls.isNotEmpty() && notices.week == null) {
            item(key = "stalls") {
                StallsCard(
                    notices.stalls,
                    onApply = { s -> scope.launch { container.plateau.apply(s) } },
                    onHold = { s -> scope.launch { container.plateau.apply(s, com.trenapp.domain.StepKind.HOLD) } },
                    onOpen = onOpenProgress,
                )
            }
        }
        if (notices.returns.isNotEmpty()) {
            item(key = "returns") {
                ReturnsCard(notices.returns, onDecide = { r, revert -> scope.launch { container.plateau.finishReturn(r, revert) } })
            }
        }
        item(key = "days") {
            DaysCard(
                p,
                onOpenDay = onOpenDay,
                onOpenOverview = onOpenOverview,
                onRebuild = { rebuild = true },
            )
        }
        item(key = "free") {
            ListRow(
                "Свободная тренировка",
                subtitle = "Без программы, упражнения добавляете по ходу",
                onClick = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } },
            )
        }
    }
    if (running != null || next != null) {
        // Кнопка не уезжает вместе со списком: упражнений в дне может быть и десять.
        Column(Modifier.fillMaxWidth().background(Palette.NavBar).padding(start = PagePad, end = PagePad, top = 12.dp, bottom = 10.dp)) {
            if (running != null) {
                PillButton("Продолжить тренировку", { onOpenWorkout(running.id) }, Modifier.fillMaxWidth())
            } else if (next != null) {
                PillButton(
                    "Начать тренировку",
                    { scope.launch { onOpenWorkout(container.workouts.startFromDay(next)) } },
                    Modifier.fillMaxWidth(),
                    enabled = next.exercises.isNotEmpty(),
                )
            }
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

/** «4 × 6–8»: без отдыха, его видно на самом упражнении. */
internal fun shortPlan(e: com.trenapp.data.repo.PlannedExercise): String = planLabel(e).substringBefore(",")

/** Дни программы на своей полосе, отдельно от ближайшей тренировки: название, мышцы, длительность. */
@Composable
private fun DaysCard(p: ActiveProgram, onOpenDay: (Long) -> Unit, onOpenOverview: () -> Unit, onRebuild: () -> Unit) {
    Slab(Modifier.padding(top = 14.dp), top = 16.dp, bottom = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Дни программы", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            QuietLink("Вся программа", onOpenOverview, Modifier.offset(x = 6.dp), color = Palette.Ivory)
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
        Hairline()
        QuietLink("Пересобрать программу", onRebuild, Modifier.offset(x = (-6).dp).padding(top = 4.dp))
    }
}
