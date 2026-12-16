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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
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
import com.trenapp.ui.components.FactPill
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

@Composable
fun ProgramTab(onOpenDay: (Long) -> Unit, onOpenWorkout: (Long) -> Unit, onOpenOverview: () -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val program by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var rebuild by remember { mutableStateOf(false) }

    val p = program
    if (p == null) {
        Column(Modifier.padding(horizontal = 16.dp)) {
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
            )
        }
        item { SectionTitle("Дни программы", Modifier.padding(start = 4.dp)) }
        items(p.days, key = { it.day.id }) { d ->
            DayCard(
                d,
                frames = { container.exerciseImages.frames(it) },
                isNext = d.day.dayIndex == p.nextDay?.day?.dayIndex,
                onClick = { onOpenDay(d.day.id) },
            )
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TonalButton("Пересобрать", { rebuild = true }, Modifier.weight(1f))
                TonalButton("Свободная тренировка", {
                    scope.launch { onOpenWorkout(container.workouts.startEmpty()) }
                }, Modifier.weight(1.4f))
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
) {
    val next = p.nextDay
    SoftCard {
        Text(p.program.name, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(p.program.description, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        if (p.reentryDaysLeft > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Облегчённый режим ещё ${p.reentryDaysLeft} ${daysWord(p.reentryDaysLeft)}: по 2 рабочих подхода и запас 3–4 повтора.",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Ivory,
            )
        }
        if (next != null) {
            Spacer(Modifier.height(20.dp))
            Text("Следующая тренировка", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            Text(next.day.name, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
            Text(
                "${exercisesCount(next.exercises.size)}, ${aboutMinutes(next.minutes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            if (unfinishedId != null) {
                PillButton("Продолжить тренировку", { onContinue(unfinishedId) }, Modifier.fillMaxWidth())
            } else {
                PillButton("Начать тренировку", { onStart(next) }, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        TonalButton("Посмотреть всю программу", onOpenOverview, Modifier.fillMaxWidth(), icon = Icons.Rounded.GridView)
    }
}

@Composable
private fun DayCard(d: ProgramDayView, frames: (String) -> List<String>, isNext: Boolean, onClick: () -> Unit) {
    SoftCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.day.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            if (isNext) FactPill("Следующая")
        }
        Spacer(Modifier.height(4.dp))
        Text(d.day.focus, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        if (d.exercises.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            ExerciseThumbStrip(d.exercises.map { frames(it.exercise.id) })
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "${exercisesCount(d.exercises.size)}, ${aboutMinutes(d.minutes)}",
            style = MaterialTheme.typography.labelMedium,
            color = Palette.TextSecondary,
        )
    }
}

