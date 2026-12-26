package com.trenapp.ui.screens.training

import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.SheetAction
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

/**
 * Правка упражнения в программе: подходы, повторы, отдых, замена, порядок, удаление.
 * Изменения сохраняются сразу, отдельной кнопки «Сохранить» нет.
 */
@Composable
fun PlannedExerciseSheet(
    current: PlannedExercise,
    onDismiss: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onReplace: (programExerciseId: Long, exerciseId: String) -> Unit,
) {
    var confirmRemove by remember { mutableStateOf(false) }
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val item = current.item
    val track = current.exercise.trackType
    AppSheet(onDismiss) { close ->
        Text(current.exercise.name, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(planLabel(current), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Spacer(Modifier.height(12.dp))

        if (track != TrackType.CARDIO) {
            StepperRow(t("Подходов"), "${item.sets}",
                onMinus = { scope.launch { container.programs.setSets(item.id, item.sets - 1) } },
                onPlus = { scope.launch { container.programs.setSets(item.id, item.sets + 1) } },
            )
        }
        val unit = when (track) {
            TrackType.CARDIO -> t("минут")
            TrackType.TIME -> t("секунд")
            else -> t("повторов")
        }
        val step = if (track == TrackType.TIME) 5 else 1
        StepperRow(t("От, {0}", unit), "${item.repsMin}",
            onMinus = { scope.launch { container.programs.setReps(item.id, item.repsMin - step, item.repsMax) } },
            onPlus = { scope.launch { container.programs.setReps(item.id, item.repsMin + step, maxOf(item.repsMax, item.repsMin + step)) } },
        )
        StepperRow(t("До, {0}", unit), "${item.repsMax}",
            onMinus = { scope.launch { container.programs.setReps(item.id, minOf(item.repsMin, item.repsMax - step), item.repsMax - step) } },
            onPlus = { scope.launch { container.programs.setReps(item.id, item.repsMin, item.repsMax + step) } },
        )
        if (track != TrackType.CARDIO) {
            StepperRow(t("Отдых"), restLabel(item.restSec),
                onMinus = { scope.launch { container.programs.setRest(item.id, item.restSec - 15) } },
                onPlus = { scope.launch { container.programs.setRest(item.id, item.restSec + 15) } },
            )
        }

        Spacer(Modifier.height(12.dp))
        SheetAction(Icons.AutoMirrored.Rounded.MenuBook, t("Техника выполнения")) {
            close { onOpenExercise(current.exercise.id) }
        }
        SheetAction(Icons.Rounded.SwapHoriz, t("Заменить упражнение")) {
            close { onReplace(item.id, current.exercise.id) }
        }
        SheetAction(Icons.Rounded.ArrowUpward, t("Переместить выше")) {
            scope.launch { container.programs.move(item.id, up = true) }
        }
        SheetAction(Icons.Rounded.ArrowDownward, t("Переместить ниже")) {
            scope.launch { container.programs.move(item.id, up = false) }
        }
        SheetAction(Icons.Rounded.DeleteOutline, t("Убрать из дня")) { confirmRemove = true }
    }
    if (confirmRemove) {
        com.trenapp.ui.components.ConfirmDialog(
            title = t("Убрать упражнение из дня?"),
            text = t("«{0}» пропадёт из этого дня программы. История тренировок останется.", current.exercise.name),
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                confirmRemove = false
                onDismiss()
                // Не в области окна: оно уже закрывается.
                container.appScope.launch { container.programs.removeExercise(item.id) }
            },
            onDismiss = { confirmRemove = false },
        )
    }
}
