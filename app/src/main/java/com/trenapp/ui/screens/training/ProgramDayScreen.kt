package com.trenapp.ui.screens.training

import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.melt
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.TrackType
import com.trenapp.domain.rangeText
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.DrawingRow
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.components.cardRow
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

fun planLabel(e: PlannedExercise): String =
    planLabel(e.exercise.trackType, e.item.sets, e.item.repsMin, e.item.repsMax, e.item.restSec)

/** «3 × 8–12, отдых 2 мин», «3 × 30–60 секунд», «20 минут». */
fun planLabel(track: TrackType, sets: Int, min: Int, max: Int, restSec: Int): String = when (track) {
    TrackType.CARDIO -> "${rangeText(min, max)} ${plural(max, "минута", "минуты", "минут")}"
    TrackType.TIME -> "$sets × ${rangeText(min, max)} ${plural(max, "секунда", "секунды", "секунд")}"
    else -> "$sets × ${rangeText(min, max)}" + if (restSec > 0) t(", отдых {0}", restLabel(restSec)) else ""
}

fun restLabel(sec: Int): String = when {
    sec % 60 == 0 -> t("{0} мин", sec / 60)
    sec < 60 -> t("{0} сек", sec)
    else -> "${sec / 60}:${"%02d".format(sec % 60)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramDayScreen(
    dayId: Long,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onReplace: (programExerciseId: Long, exerciseId: String) -> Unit,
    onAdd: (dayId: Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
) {
    val container = appContainer()
    val day by remember(dayId) { container.programs.day(dayId) }.collectAsStateWithLifecycle(initialValue = null)
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var sheetFor by remember { mutableStateOf<PlannedExercise?>(null) }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        com.trenapp.ui.components.BackBar(onBack)
        val d = day ?: return@Column
        LazyColumn(
            Modifier.weight(1f).melt(),
            contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 24.dp),
        ) {
            item {
                Column(Modifier.padding(bottom = 16.dp)) {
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
            itemsIndexed(d.exercises, key = { _, it -> it.item.id }) { i, pe ->
                DrawingRow(container.exerciseImages.frames(pe.exercise.id), pe.exercise.name, planLabel(pe), Modifier.cardRow(i == 0, i == d.exercises.lastIndex), line = i > 0, onClick = { sheetFor = pe })
            }
            item {
                Spacer(Modifier.height(onSheet(12.dp)))
                TonalButton(t("Добавить упражнение"), { onAdd(dayId) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            }
        }
        Box(Modifier.padding(horizontal = PagePad, vertical = 12.dp)) {
            val running = unfinished
            if (running != null) {
                PillButton(t("Продолжить идущую тренировку"), { onOpenWorkout(running.id) }, Modifier.fillMaxWidth())
            } else {
                PillButton(
                    t("Начать эту тренировку"),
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
