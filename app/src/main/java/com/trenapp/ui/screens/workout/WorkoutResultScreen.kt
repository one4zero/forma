package com.trenapp.ui.screens.workout

import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import com.trenapp.domain.Cooldown
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ExerciseResult
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.Progression
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.ValueLabel
import com.trenapp.ui.plural
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("ru"))

fun formatDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormat)

fun formatVolume(kg: Double): String {
    val v = kg.toLong()
    return if (v >= 10_000) {
        "%,d".format(Locale.forLanguageTag("ru"), v).replace(' ', ' ') + " кг"
    } else {
        "$v кг"
    }
}

/**
 * Итоги тренировки. justFinished = true — показывается сразу после завершения,
 * иначе это просмотр из истории.
 */
@Composable
fun WorkoutResultScreen(
    sessionId: Long,
    justFinished: Boolean,
    onDone: () -> Unit,
    onAddFood: (com.trenapp.data.model.MealType, Long) -> Unit,
    onOpenProgress: (String) -> Unit = {},
) {
    val container = appContainer()
    var result by remember { mutableStateOf<WorkoutResult?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(sessionId) { result = container.workouts.result(sessionId) }
    var fresh by rememberSaveable { mutableStateOf(listOf<String>()) }
    var achievements by remember { mutableStateOf<List<com.trenapp.domain.Achievement>>(emptyList()) }
    LaunchedEffect(sessionId) {
        if (!justFinished) return@LaunchedEffect
        // Новые запоминаем: после поворота или возврата на экран карточка должна остаться.
        fresh = fresh + container.motivation.freshAchievements().map { it.id }
        achievements = container.motivation.achievements().filter { it.id in fresh }
    }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        val r = result ?: return@Column
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
                    Text(
                        if (justFinished) "Тренировка записана" else r.session.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Palette.Ivory,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (justFinished) "${r.session.title}, ${formatDate(r.session.startedAt)}" else formatDate(r.session.startedAt),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                    )
                }
            }
            item {
                SoftCard {
                    Row {
                        ValueLabel("${r.durationMin}", plural(r.durationMin, "минута", "минуты", "минут"), Modifier.weight(1f))
                        ValueLabel("${r.sets}", plural(r.sets, "подход", "подхода", "подходов"), Modifier.weight(1f))
                        ValueLabel(formatVolume(r.volume), "поднято всего", Modifier.weight(1.3f))
                    }
                    val extra = listOfNotNull(
                        r.avgRestSec?.let { "отдых между подходами в среднем ${com.trenapp.ui.screens.training.restLabel(it)}" },
                        r.pausedMin.takeIf { it > 0 }?.let { "пауза $it мин, в длительность не входит" },
                    )
                    if (extra.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            extra.joinToString("; ").replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                    }
                }
            }
            if (achievements.isNotEmpty()) {
                item(key = "fresh") { com.trenapp.ui.screens.motivation.FreshAchievementsCard(achievements) }
            }
            if (justFinished) {
                item {
                    CooldownCard(
                        load = Cooldown.load(r.exercises.map { Triple(it.exercise.primary, it.exercise.secondary, it.sets.size) }),
                        done = r.session.cooldownDone,
                        expandWhen = true,
                        onDone = {
                            result = r.copy(session = r.session.copy(cooldownDone = true))
                            scope.launch { container.workouts.setCooldownDone(sessionId, true) }
                        },
                    )
                }
            }
            item {
                WorkoutSupplementsCard(
                    session = r.session,
                    defaultTiming = com.trenapp.domain.IntakeTiming.AFTER,
                    onOther = onAddFood,
                )
            }
            val records = r.exercises.filter { it.isRecord }
            if (records.isNotEmpty()) {
                item {
                    SoftCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Palette.Ivory, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (records.size == 1) "Новый рекорд" else "Новые рекорды: ${records.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Palette.Ivory,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        records.forEach { rec ->
                            Text(
                                "${rec.exercise.name}: ${formatKg(rec.sets.maxOf { it.weight })} кг",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                            )
                        }
                    }
                }
            }
            if (justFinished && r.exercises.any { it.exercise.trackType != TrackType.CARDIO && it.sets.none { s -> s.rpe != null } }) {
                item {
                    Text(
                        "Отметьте, как прошли упражнения: от этого зависит, сколько прибавить в следующий раз.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            items(r.exercises) { ex ->
                ResultRow(
                    ex,
                    onOpen = { onOpenProgress(ex.exercise.id) },
                    onEffort = { eff ->
                        val order = ex.sets.firstOrNull()?.exerciseOrder ?: return@ResultRow
                        result = r.copy(
                            exercises = r.exercises.map { x ->
                                if (x === ex) x.copy(sets = x.sets.map { it.copy(rpe = eff?.rpe) }) else x
                            },
                        )
                        scope.launch { container.workouts.setEffort(sessionId, order, eff) }
                    },
                )
            }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PillButton(if (justFinished) "Готово" else "Назад", onDone, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ResultRow(e: ExerciseResult, onOpen: () -> Unit, onEffort: (com.trenapp.domain.Effort?) -> Unit) {
    val text = when (e.exercise.trackType) {
        TrackType.CARDIO -> e.sets.joinToString(", ") {
            val params = com.trenapp.domain.CardioFields.describe(it, com.trenapp.domain.CardioFields.of(e.exercise.id))
            "${(it.durationSec + 30) / 60} мин" + if (params.isNotEmpty()) ", $params" else ""
        }
        TrackType.TIME -> e.sets.joinToString(", ") { "${it.durationSec} сек" }
        TrackType.BODYWEIGHT_REPS -> Progression.describe(e.sets, bodyweight = true)
        TrackType.WEIGHT_REPS -> Progression.describe(e.sets, bodyweight = false)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
            if (e.exercise.trackType != TrackType.CARDIO) {
                EffortFaces(com.trenapp.domain.Effort.of(e.sets.mapNotNull { it.rpe }.maxOrNull()), onEffort, Modifier.padding(start = 4.dp))
            }
        }
    }
}
