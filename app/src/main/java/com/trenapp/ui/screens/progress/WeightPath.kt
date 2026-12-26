package com.trenapp.ui.screens.progress

import com.trenapp.i18n.I18n
import com.trenapp.i18n.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.trenapp.domain.WeighIn
import com.trenapp.domain.formatKg
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.LocalOnCard
import com.trenapp.ui.components.CardPad
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayMonth get() = DateTimeFormatter.ofPattern("d MMMM", I18n.locale)

/** Меньше этого размаха линия почти ровная: иначе скачок на 200 г выглядел бы обрывом. */
private const val MIN_SPAN_KG = 1.5

/** Высота точки над нижним краем линии, от 0 до 1. Небольшой размах стоит посередине. */
internal fun weightLevels(points: List<WeighIn>): List<Float> {
    val lo = points.minOf { it.kg }
    val hi = points.maxOf { it.kg }
    val span = maxOf(hi - lo, MIN_SPAN_KG)
    val base = (lo + hi) / 2 - span / 2
    return points.map { ((it.kg - base) / span).toFloat().coerceIn(0f, 1f) }
}

/** Самое высокое место линии на отрезке от [x0] до [x1]: подпись встаёт над ним и линию не закрывает. */
internal fun topBetween(xs: List<Float>, ys: List<Float>, x0: Float, x1: Float): Float {
    fun at(x: Float): Float {
        if (x <= xs.first()) return ys.first()
        if (x >= xs.last()) return ys.last()
        val i = xs.indexOfFirst { it >= x }.coerceAtLeast(1)
        val t = if (xs[i] == xs[i - 1]) 1f else (x - xs[i - 1]) / (xs[i] - xs[i - 1])
        return ys[i - 1] + (ys[i] - ys[i - 1]) * t
    }
    return (listOf(at(x0), at(x1)) + xs.indices.filter { xs[it] in x0..x1 }.map { ys[it] }).min()
}

private fun dayWord(day: Long, today: Long): String = when (day) {
    today -> t("сегодня")
    today - 1 -> t("вчера")
    else -> LocalDate.ofEpochDay(day).format(dayMonth)
}

/**
 * Путь веса за месяц: линия взвешиваний служит верхним краем полосы, на которой стоят итог и кнопка.
 * Подписано только начало и конец, шкалы нет: точные значения на экране «Вес тела».
 */
@Composable
fun WeightPath(points: List<WeighIn>, today: Long, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodySmall.copy(color = Palette.TextSecondary)
    val levels = remember(points) { weightLevels(points) }
    val first = points.first()
    val last = points.last()
    val start = remember(first, today, style) { measurer.measure(t("{0} кг, {1}", formatKg(first.kg), dayWord(first.epochDay, today)), style, maxLines = 1) }
    val end = remember(last, today, style) { measurer.measure(dayWord(last.epochDay, today), style, maxLines = 1) }
    val caption = with(LocalDensity.current) { maxOf(start.size.height, end.size.height).toDp() }
    val rise = 52.dp
    val gap = 7.dp
    // На карточках линия идёт внутри карточки, и полосы под ней нет.
    val pad = if (LocalOnCard.current) CardPad else PagePad
    Canvas(
        modifier.fullBleed(pad).fillMaxWidth().height(caption + gap + rise + 14.dp).semantics {
            contentDescription = t("Вес с {0} до {1} кг. Открыть график", formatKg(first.kg), formatKg(last.kg))
        },
    ) {
        val left = pad.toPx()
        val r = 5.5.dp.toPx()
        val right = size.width - left - r
        val top = (caption + gap).toPx()
        val days = (last.epochDay - first.epochDay).coerceAtLeast(1).toFloat()
        val xs = points.map { left + (it.epochDay - first.epochDay) / days * (right - left) }
        val ys = levels.map { top + (1 - it) * rise.toPx() }

        val line = Path().apply { xs.indices.forEach { i -> if (i == 0) moveTo(xs[i], ys[i]) else lineTo(xs[i], ys[i]) } }
        val ground = Path().apply {
            moveTo(0f, ys.first())
            xs.indices.forEach { lineTo(xs[it], ys[it]) }
            lineTo(size.width, ys.last())
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        if (Look.flat) drawPath(ground, Palette.Slab)
        drawPath(line, Palette.Fill, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Palette.Ivory, r, Offset(xs.last(), ys.last()))

        val g = gap.toPx()
        val startEnd = left + start.size.width
        drawText(start, topLeft = Offset(left, topBetween(xs, ys, 0f, startEnd + g) - g - start.size.height))
        val endLeft = size.width - left - end.size.width
        // При очень крупном шрифте подписи встретились бы: остаётся начало, конец и так под рукой.
        if (endLeft > startEnd + 2 * g) {
            drawText(end, topLeft = Offset(endLeft, minOf(topBetween(xs, ys, endLeft - g, size.width), ys.last() - r / 2) - g - end.size.height))
        }
    }
}
