package com.trenapp.ui.screens.profile

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.trenapp.data.model.Sex
import com.trenapp.domain.BodyChange
import com.trenapp.domain.BodyMeasure
import com.trenapp.domain.BodySite
import com.trenapp.domain.MeasureInput
import com.trenapp.domain.formatKg
import com.trenapp.domain.latest
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.DayPills
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Motion
import com.trenapp.ui.components.NumberField
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.theme.AxisStyle
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

private val fullDate get() = DateTimeFormatter.ofPattern("d MMMM yyyy", I18n.locale)
private val shortDate get() = DateTimeFormatter.ofPattern("d MMM", I18n.locale)

/** Что набрано в шторке замеров: день и только те поля, которые трогали. У новых замеров и у правки старого дня формы свои. */
@Stable
internal class MeasureForm {
    var day: LocalDate by mutableStateOf(LocalDate.now())
    val typed = mutableStateMapOf<BodySite, String>()

    /** Новые замеры. Незаконченные остаются как были. */
    fun start(today: LocalDate) {
        if (typed.values.all { it.isBlank() }) {
            typed.clear()
            day = today
        }
    }

    /** Другой день. Стёртое поле значило «убрать число» только у прежнего дня. */
    fun move(to: LocalDate) {
        typed.filterValues { it.isBlank() }.keys.forEach { typed.remove(it) }
        day = to
    }

    fun edit(day: LocalDate) {
        typed.clear()
        this.day = day
    }
}

/** Замеры за день: заполняют сколько угодно мест, под полем видно, где держать ленту. Прошлое число стоит в поле подсказкой. */
@Composable
internal fun MeasureSheet(
    sex: Sex,
    measures: List<BodyMeasure>,
    form: MeasureForm,
    onSave: (LocalDate, Map<BodySite, Double?>) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val day = form.day.toEpochDay()
    val saved = measures.firstOrNull { it.day == day }?.cm.orEmpty()
    val before = remember(measures, day) { measures.filter { it.day < day }.latest() }
    var focused by remember { mutableStateOf<BodySite?>(null) }
    var checked by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }

    fun wrong(site: BodySite): Boolean = form.typed[site].let { !it.isNullOrBlank() && MeasureInput.parse(site, it) == null }
    val values = form.typed.mapValues { (site, text) -> if (text.isBlank()) null else MeasureInput.parse(site, text) }.filter { (site, v) -> v != saved[site] }
    val broken = BodySite.entries.any(::wrong)

    AppSheet(
        onDismiss,
        bottom = { close ->
            val save = {
                close {
                    onSave(form.day, values)
                    form.typed.clear()
                }
            }
            Column {
                // Само поле могло уйти под край: причина стоит у кнопки.
                if (checked && broken) {
                    Text(
                        t("Проверьте число: {0}", BodySite.entries.first(::wrong).title.low()),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Fat,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                PillButton(
                    t("Сохранить"),
                    {
                        checked = true
                        val odd = values.entries.firstOrNull { (site, v) -> v != null && MeasureInput.odd(v, before[site]) }
                        when {
                            broken -> Unit
                            odd != null -> asking = t("{0}: было {1}, теперь {2}\u00A0см.", odd.key.title, formatKg(before.getValue(odd.key)), formatKg(odd.value!!))
                            else -> save()
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = values.isNotEmpty() || broken,
                )
            }
            asking?.let { text ->
                ConfirmDialog(
                    title = t("Всё верно?"),
                    text = t("{0} За один раз столько меняется редко.", text),
                    confirm = t("Верно"),
                    dismiss = t("Исправить"),
                    onConfirm = { asking = null; save() },
                    onDismiss = { asking = null },
                )
            }
            if (deleting) {
                ConfirmDialog(
                    title = t("Удалить замеры?"),
                    text = t("Все замеры за {0}.", form.day.format(fullDate)),
                    confirm = t("Удалить"),
                    destructive = true,
                    onConfirm = {
                        deleting = false
                        close { onDelete(day); form.typed.clear() }
                    },
                    onDismiss = { deleting = false },
                )
            }
        },
    ) {
        Text(t("Замеры"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(
            t("Утром, до еды и не сразу после тренировки. Лента лежит плотно, но не вдавливается. Измерьте дважды и запишите среднее. Пустые поля пропускайте."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        DayPills(form.day, form::move, t("Дата замеров"), Modifier.padding(bottom = 10.dp))
        BodySite.entries.forEachIndexed { i, site ->
            Hairline()
            Column(Modifier.padding(vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(site.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    NumberField(
                        value = form.typed[site] ?: saved[site]?.let(::formatKg).orEmpty(),
                        onValueChange = { form.typed[site] = it },
                        unit = t("см"),
                        modifier = Modifier.width(104.dp).semantics { contentDescription = t("{0}, сантиметры", site.title) },
                        decimal = true,
                        container = Palette.CardHigh,
                        hint = before[site]?.let(::formatKg) ?: "–",
                        next = i < BodySite.entries.lastIndex,
                        onFocus = { on -> if (on) focused = site else if (focused == site) focused = null },
                    )
                }
                val error = wrong(site) && (checked || focused != site)
                AnimatedVisibility(error || site == (focused ?: BodySite.WAIST), enter = Motion.open, exit = Motion.close) {
                    Text(
                        if (error) t("Проверьте число: от {0} до {1}\u00A0см", formatKg(site.min), formatKg(site.max)) else site.how(sex),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (error) Palette.Fat else Palette.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (saved.isNotEmpty()) QuietLink(t("Удалить замеры за этот день"), { deleting = true }, Modifier.padding(top = 6.dp))
    }
}

/** Одно место: линия и все его замеры. Нажатие на замер открывает тот день для правки. */
@Composable
internal fun SiteSheet(site: BodySite, measures: List<BodyMeasure>, today: Long, onEdit: (Long) -> Unit, onDismiss: () -> Unit) {
    val points = remember(measures, site) { measures.mapNotNull { m -> m.cm[site]?.let { m.day to it } } }
    AppSheet(onDismiss) { close ->
        Text(site.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        points.lastOrNull()?.let { (day, _) ->
            Text(changeText(BodyChange.of(measures, site), day, today), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        if (points.size >= 2) SiteChart(site, points, Modifier.padding(top = 14.dp, bottom = 10.dp))
        points.indices.reversed().forEach { i ->
            val (day, cm) = points[i]
            if (i < points.lastIndex || points.size >= 2) Hairline()
            ListRow(
                title = t("{0}\u00A0см", formatKg(cm)),
                subtitle = if (day >= today - 1) measureDay(day, today).cap() else LocalDate.ofEpochDay(day).format(fullDate),
                trailing = points.getOrNull(i - 1)?.let { signedCm(Math.round((cm - it.second) * 10) / 10.0) },
                onClick = { close { onEdit(day) } },
            )
        }
    }
}

/** Тонкая линия без точек; подписаны три деления и крайние даты. */
@Composable
private fun SiteChart(site: BodySite, points: List<Pair<Long, Double>>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val axis = AxisStyle
    val lo = floor(points.minOf { it.second } - 0.5)
    val hi = ceil(points.maxOf { it.second } + 0.5)
    val first = points.first().first
    val span = (points.last().first - first).coerceAtLeast(1)
    val said = t("{0}: от {1} до {2} см", site.title, formatKg(points.first().second), formatKg(points.last().second))
    Canvas(modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = said }) {
        val marks = listOf(lo, (lo + hi) / 2, hi).map { it to measurer.measure(formatKg(it), axis) }
        val left = marks.maxOf { it.second.size.width } + 10.dp.toPx()
        val top = marks.last().second.size.height / 2f
        val bottom = size.height - marks.first().second.size.height - 6.dp.toPx()
        fun x(day: Long) = left + (day - first) / span.toFloat() * (size.width - left - 4.dp.toPx())
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        marks.forEach { (v, text) ->
            drawLine(Palette.Divider, Offset(left, y(v)), Offset(size.width, y(v)), 1.dp.toPx())
            drawText(text, topLeft = Offset(0f, y(v) - text.size.height / 2f))
        }
        val from = measurer.measure(LocalDate.ofEpochDay(first).format(shortDate), axis)
        val to = measurer.measure(LocalDate.ofEpochDay(points.last().first).format(shortDate), axis)
        drawText(from, topLeft = Offset(left, size.height - from.size.height))
        drawText(to, topLeft = Offset(size.width - to.size.width, size.height - to.size.height))
        val line = Path().apply { points.forEachIndexed { i, (day, v) -> if (i == 0) moveTo(x(day), y(v)) else lineTo(x(day), y(v)) } }
        drawPath(line, Palette.Ivory, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Palette.Ivory, 4.dp.toPx(), Offset(x(points.last().first), y(points.last().second)))
    }
}
