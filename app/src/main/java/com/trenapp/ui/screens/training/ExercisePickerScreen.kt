package com.trenapp.ui.screens.training

import com.trenapp.i18n.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.HomeKit
import com.trenapp.domain.Similar
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.screens.exercises.TrainingNow
import com.trenapp.ui.screens.exercises.rememberTrainingNow
import com.trenapp.ui.theme.Palette

/**
 * Выбор упражнения для замены или добавления. При замене первыми стоят похожие на [insteadOf],
 * а список ниже открыт на той же группе мышц.
 */
@Composable
internal fun ExercisePickerScreen(
    title: String,
    note: String?,
    insteadOf: String?,
    /** Что уже стоит там, где меняем: второй раз это не предлагаем. */
    present: (TrainingNow) -> Set<String>,
    onBack: () -> Unit,
    /** Меняем в самой тренировке: место у неё своё, у программы может быть другое. */
    inWorkout: Boolean = false,
    onPick: (String) -> Unit,
) {
    val container = appContainer()
    val now = rememberTrainingNow()
    val conditions by container.programs.conditions.collectAsStateWithLifecycle(initialValue = null)
    val all by container.exercises.exercises.collectAsStateWithLifecycle(initialValue = null)
    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        BackBar(onBack)
        val list = all ?: return@Column
        val taken = now?.let(present) ?: return@Column
        val old = remember(list, insteadOf) { list.firstOrNull { it.id == insteadOf } }
        val setup = now?.workout?.setup?.takeIf { inWorkout } ?: conditions ?: return@Column
        val similar = remember(list, old, taken, setup) {
            old?.let { e -> Similar.of(e, HomeKit.swaps(e, list, setup).filter { it.id !in taken }) }.orEmpty()
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            color = Palette.Ivory,
            modifier = Modifier.padding(start = PagePad, end = PagePad, bottom = if (note == null && old == null) 16.dp else 4.dp),
        )
        val lines = listOfNotNull(old?.let { t("Вместо «{0}»", it.name) }, note)
        if (lines.isNotEmpty()) {
            Text(
                lines.joinToString(". "),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(start = PagePad, end = PagePad, bottom = 4.dp),
            )
        }
        // Нажали на то же самое упражнение: менять нечего.
        ExerciseLibrary(onSelect = { if (it != insteadOf) onPick(it) }, initialPart = old?.bodyPart, similar = similar)
    }
}
