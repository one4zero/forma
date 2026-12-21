package com.trenapp.ui.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ExerciseFrames
import com.trenapp.ui.components.FactPill
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.theme.Palette

@Composable
fun ExerciseDetailScreen(exerciseId: String, onBack: () -> Unit, onOpenProgress: (String) -> Unit = {}) {
    val container = appContainer()
    val flow = remember(exerciseId) { container.exercises.exercise(exerciseId) }
    val exercise by flow.collectAsStateWithLifecycle(initialValue = null)
    val history by remember(exerciseId) { container.plateau.history(exerciseId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val frames = remember(exerciseId) { container.exerciseImages.frames(exerciseId) }

    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
            }
        }
        val e = exercise ?: return@Column
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Text(
                e.name,
                style = MaterialTheme.typography.headlineMedium,
                color = Palette.Ivory,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            Facts(e)
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SoftCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                    val last = history.last()
                    com.trenapp.ui.components.ListRow(
                        title = "Ваш прогресс",
                        subtitle = "${history.size} ${com.trenapp.domain.ruPlural(history.size, "тренировка", "тренировки", "тренировок")}, последняя: " +
                            when (e.trackType) {
                                com.trenapp.data.model.TrackType.CARDIO -> "${last.sets.sumOf { it.durationSec } / 60} мин"
                                com.trenapp.data.model.TrackType.TIME -> last.sets.joinToString(", ") { "${it.durationSec} сек" }
                                else -> com.trenapp.domain.Progression.describe(last.sets, e.trackType == com.trenapp.data.model.TrackType.BODYWEIGHT_REPS)
                            },
                        onClick = { onOpenProgress(e.id) },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            ExerciseFrames(frames)
            Spacer(Modifier.height(12.dp))
            if (e.cautions.isNotEmpty()) {
                Cautions(e.cautions)
                Spacer(Modifier.height(12.dp))
            }
            Muscles(e)
            Steps(e.steps)
            if (e.tips.isNotEmpty()) {
                SectionTitle("Как сделать лучше", Modifier.padding(start = 4.dp, top = 8.dp))
                Spacer(Modifier.height(8.dp))
                NoteCard(e.tips, Palette.TextSecondary)
            }
            if (e.mistakes.isNotEmpty()) {
                SectionTitle("Частые ошибки", Modifier.padding(start = 4.dp, top = 8.dp))
                Spacer(Modifier.height(8.dp))
                NoteCard(e.mistakes, Palette.Danger)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(e: Exercise) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FactPill(repsLabel(e))
        FactPill(e.equipment.title)
        FactPill(if (e.bodyPart == BodyPart.CARDIO) "Кардио" else e.mechanic.title)
        if (e.highImpact) FactPill("С прыжками")
    }
}

/** Кому упражнение не подходит и чем заменить. */
@Composable
private fun Cautions(items: List<String>) {
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Palette.Fat, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Осторожно", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        }
        items.forEach { c ->
            Spacer(Modifier.height(10.dp))
            Text(c, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
    }
}

private fun repsLabel(e: Exercise): String = when (e.trackType) {
    TrackType.TIME -> "${e.repsMin}–${e.repsMax} секунд" + if (e.bodyPart == BodyPart.CARDIO) " работы" else ""
    TrackType.CARDIO -> "${e.repsMin}–${e.repsMax} минут"
    else -> "${e.repsMin}–${e.repsMax} повторов"
}

@Composable
private fun Muscles(e: Exercise) {
    SoftCard {
        Text("Что работает", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(12.dp))
        MuscleLine("Основные", e.primary.joinToString(", ") { it.title.lowercase() }, Palette.Ivory)
        if (e.secondary.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            MuscleLine("Помогают", e.secondary.joinToString(", ") { it.title.lowercase() }, Palette.TextSecondary)
        }
    }
}

@Composable
private fun MuscleLine(label: String, value: String, color: Color) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.width(96.dp))
        Text(value.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Steps(steps: List<String>) {
    SectionTitle("Техника", Modifier.padding(start = 4.dp, top = 8.dp))
    Spacer(Modifier.height(8.dp))
    SoftCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            steps.forEachIndexed { i, s ->
                Row {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(Palette.CardHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Palette.Ivory)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(s, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f).padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun NoteCard(items: List<String>, dot: Color) {
    SoftCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { t ->
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dot),
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(t, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
