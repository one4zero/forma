package com.trenapp.ui.screens.exercises

import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.PagePad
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.trenapp.domain.HomeKit
import com.trenapp.domain.Similar
import com.trenapp.domain.rangeText
import com.trenapp.ui.components.DrawingRow
import com.trenapp.ui.components.ExerciseFrames
import com.trenapp.ui.components.FactPill
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onOpenProgress: (String) -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    /** Выбрать замену этому упражнению в программе. */
    onReplacePlanned: (programExerciseId: Long, exerciseId: String) -> Unit,
    /** Выбрать замену этому упражнению только в идущей тренировке. */
    onReplaceInWorkout: (sessionId: Long, order: Int, exerciseId: String) -> Unit,
) {
    val container = appContainer()
    val now = rememberTrainingNow()
    val setup by container.programs.conditions.collectAsStateWithLifecycle(initialValue = null)
    val all by container.exercises.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf(false) }
    var similarOpen by remember { mutableStateOf<Exercise?>(null) }
    val flow = remember(exerciseId) { container.exercises.exercise(exerciseId) }
    val exercise by flow.collectAsStateWithLifecycle(initialValue = null)
    val history by remember(exerciseId) { container.plateau.history(exerciseId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val frames = remember(exerciseId) { container.exerciseImages.frames(exerciseId) }

    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
            }
        }
        val e = exercise ?: return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = PagePad),
        ) {
            Text(
                e.name,
                style = MaterialTheme.typography.headlineLarge,
                color = Palette.Ivory,
            )
            Spacer(Modifier.height(12.dp))
            Facts(e)
            val places = now?.places(e.id).orEmpty()
            if (now != null && (now.canAdd || places.isNotEmpty())) {
                FlowRow(
                    Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (places.isNotEmpty()) {
                        HeaderButton(t("Заменить"), {
                            // Место одно: спрашивать, где менять, не о чем.
                            val only = places.singleOrNull()
                            if (only != null) only.open(e.id, onReplacePlanned, onReplaceInWorkout) else replacing = true
                        }, icon = Icons.Rounded.SwapHoriz)
                    }
                    if (now.canAdd) HeaderButton(now.addLabel, { adding = true }, icon = Icons.Rounded.Add)
                }
            }
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SoftCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 2.dp)) {
                    val last = history.last()
                    com.trenapp.ui.components.ListRow(
                        title = t("Ваш прогресс"),
                        subtitle = t("{0} {1}, последняя: ", history.size, plural(history.size, "тренировка", "тренировки", "тренировок")) +
                            when (e.trackType) {
                                com.trenapp.data.model.TrackType.CARDIO -> t("{0} мин", (last.sets.sumOf { it.durationSec } + 30) / 60)
                                com.trenapp.data.model.TrackType.TIME -> last.sets.joinToString(", ") { t("{0} сек", it.durationSec) }
                                else -> com.trenapp.domain.Progression.describe(last.sets, e.trackType == com.trenapp.data.model.TrackType.BODYWEIGHT_REPS)
                            },
                        onClick = { onOpenProgress(e.id) },
                    )
                }
            }
            Block(Modifier.padding(top = 12.dp - onSheet(12.dp)), top = 20.dp, bottom = 12.dp) { ExerciseFrames(frames) }
            if (e.cautions.isNotEmpty()) {
                Cautions(e.cautions)
                Spacer(Modifier.height(onSheet(12.dp)))
            }
            Muscles(e)
            Steps(e.steps)
            if (e.tips.isNotEmpty()) {
                SectionTitle(t("Как сделать лучше"), Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(8.dp))
                NoteCard(e.tips, Palette.TextSecondary)
            }
            if (e.mistakes.isNotEmpty()) {
                SectionTitle(t("Частые ошибки"), Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(8.dp))
                NoteCard(e.mistakes, Palette.Danger)
            }
            val similar = remember(e, all, setup) { setup?.let { Similar.of(e, HomeKit.swaps(e, all, it)) }.orEmpty() }
            if (similar.isNotEmpty()) {
                SectionTitle(t("Похожие упражнения"), Modifier.padding(top = 8.dp))
                Text(
                    t("Нагружают те же мышцы или почти те же"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
                )
                Block(Modifier.padding(top = 12.dp - onSheet(12.dp)), cardTop = 4.dp, cardBottom = 4.dp) {
                    similar.forEachIndexed { i, s ->
                        DrawingRow(
                            frames = container.exerciseImages.frames(s.exercise.id),
                            title = s.exercise.name,
                            note = similarNote(s),
                            line = i > 0,
                            label = t("Что сделать с упражнением"),
                            onClick = { similarOpen = s.exercise },
                        )
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
        if (now != null) {
            if (adding) AddExerciseSheet(e, null, now, { adding = false }, onOpenExercise, onOpenWorkout)
            if (replacing) ReplaceWhereSheet(e, now, { replacing = false }) { it.open(e.id, onReplacePlanned, onReplaceInWorkout) }
            similarOpen?.let { s -> AddExerciseSheet(s, e, now, { similarOpen = null }, onOpenExercise, onOpenWorkout) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(e: Exercise) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FactPill(repsLabel(e))
        FactPill(e.equipment.title)
        FactPill(if (e.bodyPart == BodyPart.CARDIO) t("Кардио") else e.mechanic.title)
        if (e.highImpact) FactPill(t("С прыжками"))
    }
}

/** Кому упражнение не подходит и чем заменить. */
@Composable
private fun Cautions(items: List<String>) {
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Palette.Fat, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(t("Осторожно"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        }
        items.forEach { c ->
            Spacer(Modifier.height(10.dp))
            Text(c, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
    }
}

private fun repsLabel(e: Exercise): String = when (e.trackType) {
    TrackType.TIME -> t("{0} секунд", rangeText(e.repsMin, e.repsMax)) + if (e.bodyPart == BodyPart.CARDIO) t(" работы") else ""
    TrackType.CARDIO -> t("{0} минут", rangeText(e.repsMin, e.repsMax))
    else -> t("{0} повторов", rangeText(e.repsMin, e.repsMax))
}

@Composable
private fun Muscles(e: Exercise) {
    SoftCard {
        Text(t("Что работает"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(12.dp))
        MuscleLine(t("Основные"), e.primary.joinToString(", ") { it.title.low() }, Palette.Ivory)
        if (e.secondary.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            MuscleLine(t("Помогают"), e.secondary.joinToString(", ") { it.title.low() }, Palette.TextSecondary)
        }
    }
}

@Composable
private fun MuscleLine(label: String, value: String, color: Color) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.width(96.dp))
        Text(value.cap(), style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Steps(steps: List<String>) {
    SectionTitle(t("Техника"), Modifier.padding(top = 8.dp))
    Spacer(Modifier.height(8.dp))
    SoftCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            steps.forEachIndexed { i, s ->
                Row {
                    Text("${i + 1}", style = MaterialTheme.typography.titleLarge, color = Palette.TextHint, modifier = Modifier.width(18.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(s, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f).padding(top = 2.dp))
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
