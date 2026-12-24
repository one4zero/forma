package com.trenapp.ui.screens.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

/**
 * Правка упражнения в программе: подходы, повторы, отдых, замена, порядок, удаление.
 * Изменения сохраняются сразу, отдельной кнопки «Сохранить» нет.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedExerciseSheet(
    current: PlannedExercise,
    onDismiss: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onReplace: (programExerciseId: Long, bodyPart: String) -> Unit,
) {
    var confirmRemove by remember { mutableStateOf(false) }
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val item = current.item
    val track = current.exercise.trackType
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Palette.CardHigh,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        // Интерфейс всегда тёмный: системные полосы окна шторки не должны брать светлую тему телефона.
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = false,
            isAppearanceLightNavigationBars = false,
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true,
            shouldDismissOnClickOutside = true,
        ),
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Text(current.exercise.name, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Text(planLabel(current), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            Spacer(Modifier.height(12.dp))

            if (track != TrackType.CARDIO) {
                StepperRow("Подходов", "${item.sets}",
                    onMinus = { scope.launch { container.programs.setSets(item.id, item.sets - 1) } },
                    onPlus = { scope.launch { container.programs.setSets(item.id, item.sets + 1) } },
                )
            }
            val unit = when (track) {
                TrackType.CARDIO -> "минут"
                TrackType.TIME -> "секунд"
                else -> "повторов"
            }
            val step = if (track == TrackType.TIME) 5 else 1
            StepperRow("От, $unit", "${item.repsMin}",
                onMinus = { scope.launch { container.programs.setReps(item.id, item.repsMin - step, item.repsMax) } },
                onPlus = { scope.launch { container.programs.setReps(item.id, item.repsMin + step, maxOf(item.repsMax, item.repsMin + step)) } },
            )
            StepperRow("До, $unit", "${item.repsMax}",
                onMinus = { scope.launch { container.programs.setReps(item.id, minOf(item.repsMin, item.repsMax - step), item.repsMax - step) } },
                onPlus = { scope.launch { container.programs.setReps(item.id, item.repsMin, item.repsMax + step) } },
            )
            if (track != TrackType.CARDIO) {
                StepperRow("Отдых", restLabel(item.restSec),
                    onMinus = { scope.launch { container.programs.setRest(item.id, item.restSec - 15) } },
                    onPlus = { scope.launch { container.programs.setRest(item.id, item.restSec + 15) } },
                )
            }

            Spacer(Modifier.height(12.dp))
            SheetAction(Icons.AutoMirrored.Rounded.MenuBook, "Техника выполнения") {
                onDismiss()
                onOpenExercise(current.exercise.id)
            }
            SheetAction(Icons.Rounded.SwapHoriz, "Заменить упражнение") {
                onDismiss()
                onReplace(item.id, current.exercise.bodyPart.name)
            }
            SheetAction(Icons.Rounded.ArrowUpward, "Переместить выше") {
                scope.launch { container.programs.move(item.id, up = true) }
            }
            SheetAction(Icons.Rounded.ArrowDownward, "Переместить ниже") {
                scope.launch { container.programs.move(item.id, up = false) }
            }
            SheetAction(Icons.Rounded.DeleteOutline, "Убрать из дня") { confirmRemove = true }
        }
    }
    if (confirmRemove) {
        com.trenapp.ui.components.ConfirmDialog(
            title = "Убрать упражнение из дня?",
            text = "«${current.exercise.name}» пропадёт из этого дня программы. История тренировок останется.",
            confirm = "Убрать",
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

@Composable
private fun SheetAction(icon: ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palette.CardHigh, shape = RoundedCornerShape(16.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            Icon(icon, contentDescription = null, tint = if (danger) Palette.Danger else Palette.TextSecondary)
            Spacer(Modifier.width(16.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (danger) Palette.Danger else Palette.Ivory)
        }
    }
}
