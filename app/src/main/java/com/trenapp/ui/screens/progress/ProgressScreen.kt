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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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

/** Сколько тренировок истории показано сразу и шаги «показать ещё». */
private const val FIRST_PAGE = 10
private val STEPS = listOf(10, 20, 50, 100)

/** Кнопки «Ещё N»: шаги меньше остатка и последняя — ровно на остаток. */
internal fun moreSteps(remaining: Int): List<Int> {
    if (remaining <= 0) return emptyList()
    val below = STEPS.filter { it < remaining }
    return below + remaining.coerceAtMost(STEPS.last()).takeIf { it !in below }.let { listOfNotNull(it) }
}

@Composable
fun ProgressScreen(onOpenSession: (Long) -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = emptyList())
    var limit by rememberSaveable { mutableIntStateOf(FIRST_PAGE) }
    val history by remember(limit) { container.workouts.historyPage(limit) }.collectAsStateWithLifecycle(initialValue = null)
    val total by container.workouts.finishedCount.collectAsStateWithLifecycle(initialValue = 0)
    val shown = history.orEmpty()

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
                trailing = if (total > 0) "$total" else null,
            )
        }
        if (total == 0) {
            item {
                Text(
                    "Здесь появятся завершённые тренировки: дата, длительность, подходы и общий поднятый вес.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else if (shown.isNotEmpty()) {
            item(key = "history") {
                SoftCard(padding = PaddingValues(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
                    shown.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
                        SessionRow(s) { onOpenSession(s.id) }
                    }
                }
            }
            item(key = "more") {
                val remaining = (total - shown.size).coerceAtLeast(0)
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        "Показано ${shown.size} из $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextHint,
                    )
                    if (remaining > 0 || shown.size > FIRST_PAGE) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            moreSteps(remaining).forEach { step ->
                                TonalButton("Ещё $step", { limit = shown.size + step }, compact = true)
                            }
                            if (shown.size > FIRST_PAGE) {
                                Spacer(Modifier.weight(1f))
                                QuietLink("Свернуть", { limit = FIRST_PAGE })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: SessionSummary, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    ListRow(
        title = s.title,
        subtitle = "${minutesCount(minutes)}, ${setsCount(s.sets)}" + if (s.volume > 0) ", ${formatVolume(s.volume)}" else "",
        trailing = formatDate(s.startedAt).substringBefore(","),
        onClick = onClick,
    )
}
