package com.trenapp.ui.screens.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.trenapp.domain.ProgramFit
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

/**
 * Данные профиля поменялись (цель, опыт, число тренировок, перерыв), а программа
 * собрана под старые. Предлагаем пересобрать; если человек решил оставить — больше не спрашиваем.
 */
@Composable
fun ProgramOutdatedCard(onRebuilt: () -> Unit, modifier: Modifier = Modifier) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val active by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val kept by container.profileStore.keptProgram.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val pr = profile ?: return
    val program = active?.program ?: return
    val k = kept ?: return
    val changes = ProgramFit.changes(program, pr)
    if (changes.isEmpty()) return
    val fingerprint = ProgramFit.fingerprint(program, pr)
    if (fingerprint == k) return

    SoftCard(modifier) {
        Text("Данные профиля изменились", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Программа собрана под прежние: ${changes.joinToString("; ")}. Пересобрать под новые данные? " +
                "История тренировок останется, ручные замены упражнений в программе сбросятся.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                "Пересобрать",
                {
                    busy = true
                    scope.launch {
                        container.programs.generate(pr)
                        busy = false
                        onRebuilt()
                    }
                },
                Modifier.weight(1f),
                enabled = !busy,
            )
            TonalButton(
                "Оставить",
                { scope.launch { container.profileStore.setKeptProgram(fingerprint) } },
                Modifier.weight(1f),
                enabled = !busy,
            )
        }
    }
}
