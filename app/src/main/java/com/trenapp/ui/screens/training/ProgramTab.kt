package com.trenapp.ui.screens.training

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
import com.trenapp.ui.components.ExerciseThumbStrip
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

@Composable
fun ProgramTab(
    onOpenDay: (Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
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
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
            BuildProgramCard(profile, onBuild = { days ->
                scope.launch {
                    container.programs.generate(profile, days)
                    onOpenOverview()
                }
            })
            Spacer(Modifier.height(12.dp))
            FreeWorkoutCard(onStart = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } })
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ProgramHeader(
                p,
                unfinishedId = unfinished?.id,
                onStart = { day ->
                    scope.launch { onOpenWorkout(container.workouts.startFromDay(day)) }
                },
                onContinue = { id -> onOpenWorkout(id) },
                onOpenOverview = onOpenOverview,
                note = fastNote,
            )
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
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TonalButton("Свободная тренировка", {
                    scope.launch { onOpenWorkout(container.workouts.startEmpty()) }
                }, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink("Пересобрать", { rebuild = true })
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
        Text("Соберём программу под вашу цель", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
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
private fun FreeWorkoutCard(onStart: () -> Unit) {
    SoftCard {
        Text("Или без программы", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(6.dp))
        Text(
            "Свободная тренировка: добавляйте упражнения по ходу, подходы сохранятся в истории.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        TonalButton("Начать свободную тренировку", onStart)
    }
}

@Composable
fun DaysPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (2..6).forEach { d ->
            val isSel = d == selected
            Surface(
                onClick = { onSelect(d) },
                shape = RoundedCornerShape(16.dp),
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

@Composable
private fun ProgramHeader(
    p: ActiveProgram,
    unfinishedId: Long?,
    onStart: (ProgramDayView) -> Unit,
    onContinue: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    note: String? = null,
) {
    val next = p.nextDay
    val frames = appContainer().exerciseImages
    SoftCard {
        if (next != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (unfinishedId != null) "Тренировка идёт" else "Следующая тренировка",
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
                if (unfinishedId != null) {
                    PillButton("Продолжить", { onContinue(unfinishedId) }, compact = true)
                } else {
                    PillButton("Начать", { onStart(next) }, compact = true)
                }
            }
            if (next.exercises.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                ExerciseThumbStrip(next.exercises.map { frames.frames(it.exercise.id) }, size = 44.dp)
            }
        } else {
            Text(p.program.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        }
        if (p.reentryDaysLeft > 0) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Облегчённый режим ещё ${p.reentryDaysLeft} ${daysWord(p.reentryDaysLeft)}: по 2 рабочих подхода и запас 3–4 повтора.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Ivory,
            )
        }
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.Ivory)
        }
    }
}

/** Все дни программы одним списком: название, мышцы, длительность. */
@Composable
private fun DaysCard(p: ActiveProgram, onOpenDay: (Long) -> Unit, onOpenOverview: () -> Unit) {
    SoftCard(padding = PaddingValues(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.program.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            }
            QuietLink("Вся программа", onOpenOverview)
        }
        p.days.forEachIndexed { i, d ->
            if (i > 0) HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
            ListRow(
                title = d.day.name,
                subtitle = listOf(d.day.focus, "${exercisesCount(d.exercises.size)}, ${aboutMinutes(d.minutes)}")
                    .filter { it.isNotBlank() }.joinToString("\n"),
                badge = if (d.day.dayIndex == p.nextDay?.day?.dayIndex) "Следующая" else null,
                onClick = { onOpenDay(d.day.id) },
            )
        }
    }
}
