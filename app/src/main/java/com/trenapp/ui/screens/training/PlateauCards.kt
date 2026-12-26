package com.trenapp.ui.screens.training

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ExerciseInsight
import com.trenapp.data.repo.ReturnItem
import com.trenapp.domain.Progression
import com.trenapp.domain.StepKind
import com.trenapp.domain.Trend
import com.trenapp.domain.rangeBefore
import com.trenapp.domain.formatKg
import com.trenapp.domain.rangeText
import com.trenapp.domain.ruPlural
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Упражнения, где прогресс встал: что было и какой шаг попробовать. */
@Composable
fun StallsCard(
    stalls: List<ExerciseInsight>,
    onApply: (ExerciseInsight) -> Unit,
    onHold: (ExerciseInsight) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var all by remember { mutableStateOf(false) }
    val shown = if (all) stalls else stalls.take(2)
    SoftCard(modifier.animateContentSize(), padding = PaddingValues(top = 12.dp, bottom = 6.dp)) {
        Text("Прогресс встал", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        shown.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Palette.Divider)
            ListRow(
                title = s.exercise.name,
                subtitle = stallLine(s),
                onClick = { onOpen(s.exercise.id) },
            )
            Text(
                adviceText(s),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Ivory,
            )
            Row(Modifier.padding(top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TonalButton(actionLabel(s), { onApply(s) }, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink(if (s.deficit) "Понятно" else "Скрыть", { onHold(s) })
            }
        }
        if (stalls.size > 2) {
            QuietLink(if (all) "Свернуть" else "Ещё ${stalls.size - 2}", { all = !all })
        }
    }
}

/** «3 тренировки без роста: 60 кг × 10, 9, 8». */
fun stallLine(s: ExerciseInsight): String {
    val n = s.status.without
    val last = s.sessions.lastOrNull { it.regular }?.sets.orEmpty()
    val sets = if (last.isEmpty()) "" else ": " + Progression.describe(last, s.exercise.trackType == TrackType.BODYWEIGHT_REPS)
    return "$n ${ruPlural(n, "тренировка", "тренировки", "тренировок")} без роста$sets"
}

/** Что предлагаем и почему. */
fun adviceText(s: ExerciseInsight): String {
    val a = s.advice ?: return ""
    val lead = when {
        s.status.trend == Trend.DECLINING ->
            "Сила падает. Проверьте сон и белок; если вы в дефиците, он может быть слишком большим. "
        s.deficit -> "Вы в дефиците калорий: держать вес — уже успех, мышцы сохраняются. Чтобы сдвинуть, "
        else -> ""
    }
    val step = when (a.kind) {
        StepKind.RANGE -> {
            val r = a.range
            val w = a.weight?.takeIf { it > 0 }?.let { " с ${formatKg(it)} кг" }.orEmpty()
            "попробуйте 5 недель по ${r?.let { rangeText(it.first, it.second) }} повторов$w: разгрузка уже была, а другая нагрузка сдвигает силу."
        }
        StepKind.VARIANT ->
            "замените его на 6 недель на «${a.variant?.name}»: те же мышцы, новая нагрузка. " +
                // Без веса диапазон не меняем: там после разгрузки сразу замена.
                if (s.exercise.trackType == TrackType.WEIGHT_REPS) "Разгрузка и другой диапазон уже были." else "Разгрузка уже была."
        else -> {
            val last = s.status.last?.top ?: 0.0
            val w = a.weight?.takeIf { it > 0 && last > 0 }
            if (w != null) {
                "сделайте разгрузку: один раз ${formatKg(w)} кг вместо ${formatKg(last)}, потом снова ${formatKg(last)}. Обычно после неё вес идёт дальше."
            } else {
                "сделайте разгрузку: один раз полегче, без отказа. Обычно после неё результат идёт дальше."
            }
        }
    }
    return if (lead.isEmpty() || lead.endsWith(". ")) lead + step.replaceFirstChar { it.uppercase() } else lead + step
}

fun actionLabel(s: ExerciseInsight): String = when (s.advice?.kind) {
    StepKind.RANGE -> s.advice.range?.let { "${rangeText(it.first, it.second)} повторов" } ?: "Другой диапазон"
    StepKind.VARIANT -> "Заменить"
    else -> "Разгрузка"
}

/** Лёгкая неделя: предложение или уже идёт. */
@Composable
fun DeloadWeekCard(
    active: PlateauStepEntity?,
    reason: String?,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    onEnd: (PlateauStepEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmEnd by remember { mutableStateOf(false) }
    SoftCard(modifier) {
        if (active != null) {
            val until = active.untilAt?.let { dayMonth(it - 1) }.orEmpty()
            Text("Лёгкая неделя до $until", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Text(
                "Веса на 10 % ниже, подходов меньше, без отказа. Потом вернётесь к прежним весам и пойдёте дальше.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            QuietLink("Закончить раньше", { confirmEnd = true })
        } else if (reason != null) {
            Text("Пора лёгкая неделя", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Text(
                "$reason. Неделю веса на 10 % ниже и подходов меньше: усталость уходит, и после неё веса растут снова.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TonalButton("Начать", onStart, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink("Не сейчас", onSkip)
            }
        }
    }
    if (confirmEnd && active != null) {
        ConfirmDialog(
            title = "Закончить лёгкую неделю?",
            text = "Со следующей тренировки веса и подходы вернутся к обычным.",
            confirm = "Закончить",
            onConfirm = {
                confirmEnd = false
                onEnd(active)
            },
            onDismiss = { confirmEnd = false },
        )
    }
}

/** Блок в другом диапазоне или замена закончились: вернуть прежнее? */
@Composable
fun ReturnsCard(items: List<ReturnItem>, onDecide: (ReturnItem, Boolean) -> Unit, modifier: Modifier = Modifier) {
    SoftCard(modifier, padding = PaddingValues(top = 12.dp, bottom = 6.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(color = Palette.Divider)
                val s = r.step
                val (title, text, action) = if (s.kind == StepKind.RANGE.name) {
                    Triple(
                        "${r.exercise?.name ?: "Упражнение"}: блок ${s.toValue.replace('-', '–')} прошёл",
                        "Можно вернуть ${s.rangeBefore.replace('-', '–')} повторов: после тяжёлого блока вес в прежнем диапазоне обычно выше.",
                        "Вернуть ${s.rangeBefore.replace('-', '–')}",
                    )
                } else {
                    Triple(
                        "${r.exercise?.name ?: "Замена"}: 6 недель прошли",
                        "Можно вернуть «${r.back?.name ?: "прежнее упражнение"}»: после смены нагрузки оно обычно идёт дальше.",
                        "Вернуть",
                    )
                }
                Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 6.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TonalButton(action, { onDecide(r, true) }, compact = true)
                    Spacer(Modifier.weight(1f))
                    QuietLink("Оставить", { onDecide(r, false) })
                }
            }
        }
    }
}

private val dayMonthFmt = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

fun dayMonth(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dayMonthFmt)
