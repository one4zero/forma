package com.trenapp.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ExerciseThumb
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

fun planLabel(e: PlannedExercise): String {
    val i = e.item
    return when (e.exercise.trackType) {
        TrackType.CARDIO -> "${i.repsMin}–${i.repsMax} минут"
        TrackType.TIME -> "${i.sets} × ${i.repsMin}–${i.repsMax} секунд"
        else -> "${i.sets} × ${i.repsMin}–${i.repsMax}" + if (i.restSec > 0) ", отдых ${restLabel(i.restSec)}" else ""
    }
}

fun restLabel(sec: Int): String = when {
    sec % 60 == 0 -> "${sec / 60} мин"
    sec < 60 -> "$sec сек"
    else -> "${sec / 60}:${"%02d".format(sec % 60)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramDayScreen(
    dayId: Long,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onReplace: (programExerciseId: Long, bodyPart: String) -> Unit,
    onAdd: (dayId: Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
) {
    val container = appContainer()
    val day by remember(dayId) { container.programs.day(dayId) }.collectAsStateWithLifecycle(initialValue = null)
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var sheetFor by remember { mutableStateOf<PlannedExercise?>(null) }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        val d = day ?: return@Column
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item {
                Column(Modifier.padding(start = 4.dp, bottom = 16.dp)) {
                    Text(d.day.name, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(d.day.focus, style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
                    Text(
                        "${exercisesCount(d.exercises.size)}, ${aboutMinutes(d.minutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                    )
                }
            }
            itemsIndexed(d.exercises, key = { _, it -> it.item.id }) { _, pe ->
                PlannedRow(pe, container.exerciseImages.frames(pe.exercise.id)) { sheetFor = pe }
            }
            item {
                Spacer(Modifier.height(12.dp))
                TonalButton("Добавить упражнение", { onAdd(dayId) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            val running = unfinished
            if (running != null) {
                PillButton("Продолжить идущую тренировку", { onOpenWorkout(running.id) }, Modifier.fillMaxWidth())
            } else {
                PillButton(
                    "Начать эту тренировку",
                    { scope.launch { onOpenWorkout(container.workouts.startFromDay(d)) } },
                    Modifier.fillMaxWidth(),
                    enabled = d.exercises.isNotEmpty(),
                )
            }
        }
    }

    val target = sheetFor
    if (target != null) {
        val current = day?.exercises?.firstOrNull { it.item.id == target.item.id } ?: target
        PlannedExerciseSheet(
            current = current,
            onDismiss = { sheetFor = null },
            onOpenExercise = onOpenExercise,
            onReplace = onReplace,
        )
    }
}

@Composable
internal fun PlannedRow(
    pe: PlannedExercise,
    frames: List<String>,
    color: androidx.compose.ui.graphics.Color = Palette.Ground,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = color, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(frames)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(pe.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(planLabel(pe), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
    }
}
