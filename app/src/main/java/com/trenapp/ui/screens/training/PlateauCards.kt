package com.trenapp.ui.screens.training

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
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
    SoftCard(modifier, padding = PaddingValues(top = 12.dp, bottom = 6.dp), animated = true) {
        Text(t("Прогресс встал"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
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
                QuietLink(if (s.deficit) t("Понятно") else t("Скрыть"), { onHold(s) })
            }
        }
        if (stalls.size > 2) {
            QuietLink(if (all) t("Свернуть") else t("Ещё {0}", stalls.size - 2), { all = !all })
        }
    }
}

/** «3 тренировки без роста: 60 кг × 10, 9, 8». */
fun stallLine(s: ExerciseInsight): String {
    val n = s.status.without
    val last = s.counted.lastOrNull { it.regular }?.sets.orEmpty()
    val sets = if (last.isEmpty()) "" else ": " + Progression.describe(last, s.exercise.trackType == TrackType.BODYWEIGHT_REPS)
    return t("{0} {1} без роста{2}", n, plural(n, "тренировка", "тренировки", "тренировок"), sets)
}

/** Что предлагаем и почему. */
fun adviceText(s: ExerciseInsight): String {
    val a = s.advice ?: return ""
    val lead = when {
        s.status.trend == Trend.DECLINING ->
            t("Сила падает. Проверьте сон и белок; если вы в дефиците, он может быть слишком большим. ")
        s.deficit -> t("Вы в дефиците калорий: держать вес — уже успех, мышцы сохраняются. Чтобы сдвинуть, ")
        else -> ""
    }
    val step = when (a.kind) {
        StepKind.RANGE -> {
            val r = a.range
            val w = a.weight?.takeIf { it > 0 }?.let { t(" с {0} кг", formatKg(it)) }.orEmpty()
            t("попробуйте 5 недель по {0} повторов{1}: разгрузка уже была, а другая нагрузка сдвигает силу.", r?.let { rangeText(it.first, it.second) }, w)
        }
        StepKind.VARIANT ->
            t("замените его на 6 недель на «{0}»: те же мышцы, новая нагрузка. ", a.variant?.name) +
                // Без веса и дома диапазон не меняем: там после разгрузки сразу замена.
                if (a.rangeTried) t("Разгрузка и другой диапазон уже были.") else t("Разгрузка уже была.")
        else -> {
            val last = s.status.last?.top ?: 0.0
            val w = a.weight?.takeIf { it > 0 && last > 0 }
            if (w != null) {
                t("сделайте разгрузку: один раз {0} кг вместо {1}, потом снова {1}. Обычно после неё вес идёт дальше.", formatKg(w), formatKg(last))
            } else {
                t("сделайте разгрузку: один раз полегче, без отказа. Обычно после неё результат идёт дальше.")
            }
        }
    }
    return if (lead.isEmpty() || lead.endsWith(". ")) lead + step.cap() else lead + step
}

fun actionLabel(s: ExerciseInsight): String = when (s.advice?.kind) {
    StepKind.RANGE -> s.advice.range?.let { t("{0} повторов", rangeText(it.first, it.second)) } ?: t("Другой диапазон")
    StepKind.VARIANT -> t("Заменить")
    else -> t("Разгрузка")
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
            Text(t("Лёгкая неделя до {0}", until), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Text(
                t("Веса на 10 % ниже, подходов меньше, без отказа. Потом вернётесь к прежним весам и пойдёте дальше."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            QuietLink(t("Закончить раньше"), { confirmEnd = true })
        } else if (reason != null) {
            Text(t("Пора лёгкая неделя"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Text(
                t("{0}. Неделю веса на 10 % ниже и подходов меньше: усталость уходит, и после неё веса растут снова.", reason),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TonalButton(t("Начать"), onStart, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink(t("Не сейчас"), onSkip)
            }
        }
    }
    if (confirmEnd && active != null) {
        ConfirmDialog(
            title = t("Закончить лёгкую неделю?"),
            text = t("Со следующей тренировки веса и подходы вернутся к обычным."),
            confirm = t("Закончить"),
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
                        t("{0}: блок {1} прошёл", r.exercise?.name ?: t("Упражнение"), s.toValue.replace('-', '–')),
                        t("Можно вернуть {0} повторов: после тяжёлого блока вес в прежнем диапазоне обычно выше.", s.rangeBefore.replace('-', '–')),
                        t("Вернуть {0}", s.rangeBefore.replace('-', '–')),
                    )
                } else {
                    Triple(
                        t("{0}: 6 недель прошли", r.exercise?.name ?: t("Замена")),
                        t("Можно вернуть «{0}»: после смены нагрузки оно обычно идёт дальше.", r.back?.name ?: t("прежнее упражнение")),
                        t("Вернуть"),
                    )
                }
                Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 6.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TonalButton(action, { onDecide(r, true) }, compact = true)
                    Spacer(Modifier.weight(1f))
                    QuietLink(t("Оставить"), { onDecide(r, false) })
                }
            }
        }
    }
}

private val dayMonthFmt get() = DateTimeFormatter.ofPattern("d MMMM", I18n.locale)

fun dayMonth(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dayMonthFmt)
