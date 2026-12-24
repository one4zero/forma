package com.trenapp.ui.screens.progress

import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.db.SessionStamp
import com.trenapp.domain.IntakeLink
import com.trenapp.domain.IntakeTiming
import com.trenapp.domain.SessionSpan
import com.trenapp.domain.Supplement
import com.trenapp.ui.components.StatTile
import com.trenapp.ui.plural
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Цвет дней с приёмом добавок в календаре. */
internal val SupplementColor = Palette.Carbs

/** Цвета времени приёма на графике «Как принимали». */
private fun timingColor(t: IntakeTiming): Color = when (t) {
    IntakeTiming.BEFORE -> Palette.Fat
    IntakeTiming.DURING -> Palette.Water
    IntakeTiming.AFTER -> Palette.Protein
    IntakeTiming.NONE -> Palette.TextHint
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

/** Приём добавки в календаре: что приняли и когда относительно тренировки. */
data class IntakeItem(
    val entry: MealEntryEntity,
    val key: String,
    val title: String,
    val timing: IntakeTiming,
) {
    val day: Long get() = entry.epochDay
}

/** Какая это добавка: известная — по виду, своя — по названию. */
fun MealEntryEntity.intakeKey(): String = supplement.ifBlank { "food:$name" }

fun MealEntryEntity.intakeTitle(): String = Supplement.byName(supplement)?.title ?: name

/** Добавка, которую принимали в этом месяце, и сколько раз. */
data class IntakeKind(val key: String, val title: String, val count: Int)

fun intakeKinds(items: List<IntakeItem>): List<IntakeKind> =
    items.groupBy { it.key }
        .map { (key, list) -> IntakeKind(key, list.first().title, list.size) }
        .sortedWith(compareByDescending<IntakeKind> { it.count }.thenBy { it.title })

/**
 * Приём относится к тренировке, если он «до», «во время» или «после» и записан рядом с ней
 * по времени или отмечен в тот же день.
 */
fun IntakeItem.isLinkedTo(s: SessionStamp, zone: ZoneId): Boolean {
    if (timing == IntakeTiming.NONE) return false
    val sessionDay = Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate().toEpochDay()
    return IntakeLink.belongsTo(entry.timing, entry.createdAt, entry.epochDay, SessionSpan(s.startedAt, s.finishedAt), sessionDay, zone)
}

/** Выбор добавки над календарём: «Все» и каждая принятая в этом месяце. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IntakeFilter(kinds: List<IntakeKind>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip("Все", selected == "") { onSelect("") }
        kinds.forEach { k -> FilterChip(k.title, selected == k.key) { onSelect(k.key) } }
    }
}

@Composable
internal fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = if (selected) Palette.Ivory else Palette.CardHighest,
        contentColor = if (selected) Palette.Ground else Palette.Ivory,
    ) {
        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/**
 * Итоги месяца: сколько дней принимали, сколько дней подряд сейчас,
 * сколько тренировок прошло с приёмом до или после.
 *
 * @param items приёмы выбранной добавки за месяц
 * @param streak дней подряд, если смотрим текущий месяц; иначе null
 */
@Composable
internal fun SupplementSummary(
    items: List<IntakeItem>,
    monthHasAny: Boolean,
    countTo: LocalDate,
    streak: Int?,
    linked: Int,
    sessions: Int,
    past: Boolean,
) {
    if (!monthHasAny) {
        Text(
            if (past) "В этом месяце добавки не отмечены." else "Отмечайте спортпит в разделе «Питание» или на тренировке, и здесь появятся дни приёма.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        return
    }
    val days = items.map { it.day }.toSet()
    // Считаем с первого приёма в месяце: если креатин начали 10-го, первые дни не в счёт.
    val from = items.minOfOrNull { it.day }
    val span = if (from == null) 0 else (countTo.toEpochDay() - from + 1).toInt().coerceAtLeast(days.size)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(if (span > 0) "${days.size} из $span" else "0", "дней с приёмом", Modifier.weight(1f))
        if (streak != null) {
            StatTile("$streak", plural(streak, "день", "дня", "дней") + " подряд", Modifier.weight(1f))
        } else {
            StatTile("${items.size}", plural(items.size, "приём", "приёма", "приёмов") + " за месяц", Modifier.weight(1f))
        }
        if (sessions > 0) {
            StatTile("$linked из $sessions", "тренировок с приёмом рядом", Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "«До тренировки» — за 3 часа до начала, «после» — в течение 3 часов после конца. " +
            "Время приёма можно поправить, нажав на запись в разделе «Питание».",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextHint,
    )
}

/** Подробности дня: тренировки и все приёмы с временем. */
@Composable
internal fun SupplementDayDetails(
    items: List<IntakeItem>,
    sessions: List<SessionStamp>,
    future: Boolean,
    zone: ZoneId,
    onOpenSession: (Long) -> Unit,
) {
    if (future) {
        Text("Этот день ещё впереди", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        return
    }
    sessions.forEach { s ->
        SessionLine(s) { onOpenSession(s.id) }
        Spacer(Modifier.height(4.dp))
    }
    if (items.isEmpty()) {
        Text("Добавки не отмечены", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        return
    }
    items.forEach { item ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(timingColor(item.timing)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.entry.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                val at = Instant.ofEpochMilli(item.entry.createdAt).atZone(zone)
                // Время записи показываем, только если запись сделана в тот же день.
                val time = at.toLocalTime().format(timeFormat).takeIf { at.toLocalDate().toEpochDay() == item.day }
                Text(
                    listOfNotNull(item.timing.title, time?.let { "отмечено в $it" }).joinToString(", ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
        }
    }
}

/** «Как принимали»: по каждой добавке полоса из частей «до», «во время», «после» и «без тренировки». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SupplementBreakdown(items: List<IntakeItem>, kinds: List<IntakeKind>) {
    kinds.forEach { k ->
        val list = items.filter { it.key == k.key }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(k.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(
                "${k.count} ${plural(k.count, "раз", "раза", "раз")}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IntakeTiming.entries.forEach { t ->
                val n = list.count { it.timing == t }
                if (n > 0) {
                    Box(Modifier.weight(n.toFloat()).height(8.dp).clip(CircleShape).background(timingColor(t)))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        IntakeTiming.entries.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(timingColor(t)))
                Spacer(Modifier.width(6.dp))
                Text(t.title, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
    }
}
