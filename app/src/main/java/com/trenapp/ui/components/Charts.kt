package com.trenapp.ui.components

import com.trenapp.ui.theme.AxisStyle
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.ui.theme.Palette
import kotlin.math.abs
import kotlin.math.max

/** Короткий итог: крупное значение и подпись под ним без подложки. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = Palette.Ivory) {
    Column(
        modifier
            .padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 2)
    }
}

/** Столбик графика. [value] null — данных нет, столбик не рисуется. */
data class Bar(val value: Float?, val color: Color, val label: String? = null)

private val axisStyle = AxisStyle

/**
 * Столбики от нуля с пунктирной линией цели (что она значит, пишем в заголовке: на графике подпись
 * налезала бы на столбики). Подписи под столбиками — только
 * у тех, где задан [Bar.label]. Нажатие на столбик сообщает его номер.
 */
@Composable
fun LevelBars(
    bars: List<Bar>,
    target: Float,
    modifier: Modifier = Modifier,
    height: Dp = 104.dp,
    selected: Int? = null,
    valueLabels: List<String?>? = null,
    /** Цвет, на котором стоит график: им прерывается линия цели под числом. */
    background: Color = Palette.Ground,
    onSelect: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val top = max(target * 1.25f, bars.maxOfOrNull { it.value ?: 0f } ?: 0f).coerceAtLeast(1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .then(tapToIndex(bars.size, onSelect)),
    ) {
        val labelH = 18.dp.toPx()
        val valueH = if (valueLabels != null) 16.dp.toPx() else 0f
        val chartH = size.height - labelH - valueH
        val slot = size.width / bars.size
        val barW = (slot * 0.62f).coerceAtMost(18.dp.toPx())
        val ty = valueH + chartH - target / top * chartH
        selected?.let { highlight(it, slot, size.height - labelH) }
        targetLine(ty)
        bars.forEachIndexed { i, b ->
            val x = i * slot + (slot - barW) / 2
            b.value?.let { v ->
                val h = (v / top * chartH).coerceAtLeast(if (v > 0f) 2.dp.toPx() else 0f)
                drawRoundRect(b.color, Offset(x, valueH + chartH - h), Size(barW, h), CornerRadius(0f))
                valueLabels?.getOrNull(i)?.let { t ->
                    val y = valueH + chartH - h - 16.dp.toPx()
                    // Число невысокого столбика попадает на линию цели: под ним она прерывается.
                    if (ty > y && ty < y + 16.dp.toPx()) {
                        drawRect(background, Offset(i * slot + slot / 2 - 7.dp.toPx(), ty - 1.dp.toPx()), Size(14.dp.toPx(), 2.dp.toPx()))
                    }
                    centeredText(measurer, t, i * slot + slot / 2, y, Palette.TextSecondary)
                }
            }
            b.label?.let { centeredText(measurer, it, i * slot + slot / 2, size.height - labelH + 2.dp.toPx()) }
        }
    }
}

/**
 * Отклонение от нормы по дням: вверх — больше нормы, вниз — меньше.
 * Норма — пунктирная линия посередине.
 */
@Composable
fun DeltaBars(
    bars: List<Bar>,
    normLabel: String,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    selected: Int? = null,
    onSelect: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val span = (bars.maxOfOrNull { abs(it.value ?: 0f) } ?: 0f).coerceAtLeast(300f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .then(tapToIndex(bars.size, onSelect)),
    ) {
        val labelH = 18.dp.toPx()
        val chartH = size.height - labelH
        val mid = chartH / 2
        val half = mid - 4.dp.toPx()
        val slot = size.width / bars.size
        val barW = (slot * 0.62f).coerceAtMost(18.dp.toPx())
        selected?.let { highlight(it, slot, chartH) }
        bars.forEachIndexed { i, b ->
            val x = i * slot + (slot - barW) / 2
            b.value?.let { v ->
                val h = (abs(v) / span * half).coerceAtLeast(2.dp.toPx())
                val y = if (v >= 0f) mid - h else mid
                drawRoundRect(b.color, Offset(x, y), Size(barW, h), CornerRadius(0f))
            }
            b.label?.let { centeredText(measurer, it, i * slot + slot / 2, size.height - labelH + 2.dp.toPx()) }
        }
        targetLine(mid)
        drawText(measurer, normLabel, Offset(0f, 0f), axisStyle)
    }
}

@Composable
private fun tapToIndex(count: Int, onSelect: ((Int) -> Unit)?): Modifier {
    // Обработчик берём свежий: месяц сменился, а число столбиков осталось прежним, и жест не перезапустился.
    val select by rememberUpdatedState(onSelect)
    if (onSelect == null || count == 0) return Modifier
    return Modifier.pointerInput(count) {
        detectTapGestures { p -> select?.invoke((p.x / (size.width / count.toFloat())).toInt().coerceIn(0, count - 1)) }
    }
}

private fun DrawScope.highlight(index: Int, slot: Float, h: Float) {
    drawRoundRect(
        Palette.CardHighest.copy(alpha = 0.6f),
        Offset(index * slot + slot * 0.08f, 0f),
        Size(slot * 0.84f, h),
        CornerRadius(0f),
    )
}

private fun DrawScope.targetLine(y: Float) {
    drawLine(
        Palette.TextSecondary.copy(alpha = 0.6f),
        Offset(0f, y),
        Offset(size.width, y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
    )
}

private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, cx: Float, y: Float, color: Color = Palette.TextHint) {
    val layout = measurer.measure(text, axisStyle.copy(color = color))
    val x = (cx - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
    drawText(layout, topLeft = Offset(x, y))
}

/**
 * Кольцо калорий: дуга — доля съеденного от нормы, в центре — сколько осталось.
 * Перебор рисуется вторым кругом поверх красным.
 */
@Composable
fun CalorieRing(eaten: Int, target: Int, modifier: Modifier = Modifier, size: Dp = 112.dp) {
    val left = target - eaten
    val fraction = if (target > 0) eaten / target.toFloat() else 0f
    Box(
        modifier
            .size(size)
            .semantics {
                contentDescription = if (left >= 0) "Съедено $eaten из $target ккал, осталось $left" else "Съедено $eaten из $target ккал, сверх нормы ${-left}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(Palette.CardHigh, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                Palette.Ivory,
                -90f,
                360f * fraction.coerceAtMost(1f),
                false,
                topLeft,
                arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (fraction > 1f) {
                drawArc(
                    Palette.Danger,
                    -90f,
                    360f * (fraction - 1f).coerceAtMost(1f),
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${abs(left)}",
                style = MaterialTheme.typography.headlineSmall,
                color = if (left < 0) Palette.Danger else Palette.Ivory,
            )
            Text(
                if (left >= 0) "осталось" else "сверх нормы",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextSecondary,
            )
        }
    }
}

/** Компактная строка макронутриента: название, «сколько из скольки», тонкая полоса. */
@Composable
fun MiniMacro(label: String, value: String, fraction: Float, color: Color, modifier: Modifier = Modifier, stacked: Boolean = false) {
    Column(modifier) {
        if (stacked) {
            // Узкая колонка: название над значением. При крупном шрифте надпись чуть уменьшается, а не обрезается.
            val small = MaterialTheme.typography.labelSmall
            val large = MaterialTheme.typography.labelLarge
            // Высота строки постоянная: уменьшенная надпись не сдвигает шкалу относительно соседних.
            val labelHeight = with(androidx.compose.ui.platform.LocalDensity.current) { small.lineHeight.toDp() }
            androidx.compose.foundation.text.BasicText(
                label,
                style = small.copy(color = Palette.TextSecondary),
                maxLines = 1,
                modifier = Modifier.height(labelHeight).wrapContentHeight(Alignment.Bottom),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = small.fontSize),
            )
            androidx.compose.foundation.text.BasicText(
                value,
                style = large.copy(color = Palette.Ivory),
                maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = large.fontSize),
            )
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                Text(value, style = MaterialTheme.typography.labelSmall, color = Palette.TextSecondary)
            }
        }
        Spacer(Modifier.height(5.dp))
        Meter(fraction, color, height = 4.dp, animated = stacked)
    }
}
