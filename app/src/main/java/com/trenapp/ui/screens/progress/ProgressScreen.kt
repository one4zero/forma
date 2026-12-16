package com.trenapp.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ScreenHeader
import com.trenapp.ui.components.SectionTitle
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.minutesCount
import com.trenapp.ui.plural
import com.trenapp.ui.screens.workout.formatDate
import com.trenapp.ui.screens.workout.formatVolume
import com.trenapp.ui.setsCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun ProgressScreen(onOpenSession: (Long) -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = emptyList())
    val history by container.workouts.history.collectAsStateWithLifecycle(initialValue = emptyList())

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader("Прогресс", Modifier.padding(start = 4.dp)) }
        item { WeightCard(profile, weights) }
        item { ActivityCalendar(initialMode = CalendarMode.TRAINING, onOpenSession = onOpenSession) }
        item {
            SectionTitle(
                "Тренировки",
                Modifier.padding(start = 4.dp),
                trailing = if (history.isNotEmpty()) "${history.size}" else null,
            )
        }
        if (history.isEmpty()) {
            item {
                Text(
                    "Здесь появятся завершённые тренировки: дата, длительность, подходы и общий поднятый вес.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        items(history, key = { it.id }) { s -> SessionRow(s) { onOpenSession(s.id) } }
    }
}

@Composable
private fun SessionRow(s: SessionSummary, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt) / 60_000).toInt()
    Surface(onClick = onClick, color = Palette.Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(s.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                Text(formatDate(s.startedAt).substringBefore(","), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${minutesCount(minutes)}, ${setsCount(s.sets)}" + if (s.volume > 0) ", ${formatVolume(s.volume)}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
        }
    }
}
