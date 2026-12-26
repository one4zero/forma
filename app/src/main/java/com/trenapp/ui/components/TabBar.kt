package com.trenapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlin.math.pow

class BarTab(val label: String, val icon: ImageVector)

/** Передний край отметки бежит вперёд, задний тянется за ним: поэтому она вытягивается. */
private val Rush: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 620f)
private val Lag: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 190f)

/**
 * Вкладки внизу экрана. Черта под выбранной при нажатии раздувается в подложку, перетекает к новой вкладке и там
 * снова сжимается в черту. Значок и подпись меняют цвет ровно там, где она проходит. В покое подложки нет.
 *
 * Панель нарисована дважды, обычной и выбранной; вторую видно только в пределах отметки.
 */
@Composable
fun TabBar(tabs: List<BarTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // На внутреннем экране выбранной вкладки нет: панель уезжает с той, что была.
    val last = remember { intArrayOf(0) }
    if (selected >= 0) last[0] = selected
    val move = updateTransition(last[0], label = "tab")
    val left = move.animateFloat({ if (targetState > initialState) Lag else Rush }, label = "left") { it.toFloat() }
    val right = move.animateFloat({ if (targetState > initialState) Rush else Lag }, label = "right") { it + 1f }
    // 0 — черта, 1 — подложка.
    val puff = remember { Animatable(0f) }
    val shown = remember { intArrayOf(last[0]) }
    LaunchedEffect(last[0]) {
        if (shown[0] == last[0]) return@LaunchedEffect
        shown[0] = last[0]
        puff.animateTo(1f, tween(120, easing = LinearOutSlowInEasing))
        puff.animateTo(0f, tween(270, delayMillis = 40, easing = FastOutSlowInEasing))
    }
    val cover = { i: Int -> (minOf(right.value, i + 1f) - maxOf(left.value, i.toFloat())).coerceIn(0f, 1f) }

    val flat = Look.flat
    // На белой карточке яркий лайм не прочитать, там выбранная вкладка чёрная.
    val on = if (flat || Look.dark) Palette.Lime else Palette.Ivory
    // Панель узкая: крупный шрифт растёт здесь меньше, а если длинная подпись не входит, мельче становятся все пять.
    val base = MaterialTheme.typography.labelSmall.capped(1.05f)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier.drawBehind {
            val cell = size.width / tabs.size
            val from = left.value.coerceIn(0f, tabs.size.toFloat()) * cell
            val to = right.value.coerceIn(0f, tabs.size.toFloat()) * cell
            drawMark(on, from, to, cell, puff.value, flat)
        },
    ) {
        val room = constraints.maxWidth / tabs.size - with(LocalDensity.current) { 8.dp.roundToPx() }
        val style = remember(tabs, base, room, measurer) {
            val widest = tabs.maxOf { measurer.measure(it.label, base.copy(fontWeight = FontWeight(ON)), maxLines = 1).size.width }
            if (widest > room) base.copy(fontSize = base.fontSize * (room / widest.toFloat())) else base
        }
        val zone: DrawScope.() -> Pair<Float, Float> = {
            val cell = size.width / tabs.size
            // Пока видна подложка, цвет меняется по её краю.
            val edge = if (flat) 0f else INSET.toPx() * puff.value
            left.value.coerceIn(0f, tabs.size.toFloat()) * cell + edge to right.value.coerceIn(0f, tabs.size.toFloat()) * cell - edge
        }
        Row(
            Modifier.fillMaxSize().selectableGroup().drawWithContent {
                val (from, to) = zone()
                clipRect(from, 0f, to, clipOp = ClipOp.Difference) { this@drawWithContent.drawContent() }
            },
        ) {
            tabs.forEachIndexed { i, tab ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val press = animateFloatAsState(if (pressed) 0.9f else 1f, tween(Motion.FAST), label = "press")
                TabCell(
                    tab, style, Palette.TextHint, 500, { press.value * grow(cover(i)) },
                    Modifier.selectable(selected == i, source, indication = null, role = Role.Tab) { if (selected != i) onSelect(i) },
                )
            }
        }
        Row(
            Modifier.fillMaxSize().clearAndSetSemantics { }.drawWithContent {
                val (from, to) = zone()
                clipRect(from, 0f, to) { this@drawWithContent.drawContent() }
            },
        ) {
            tabs.forEachIndexed { i, tab -> TabCell(tab, style, on, ON, { grow(cover(i)) }) }
        }
    }
}

/**
 * Отметка выбранной вкладки: одна фигура от черты ([puff] = 0) до подложки (1).
 * У края полосы черта лежит на самом краю, на скруглённой панели — под подписью. Чем больше фигура, тем она прозрачнее:
 * подпись под ней читается всё время.
 */
private fun DrawScope.drawMark(color: Color, from: Float, to: Float, cell: Float, puff: Float, flat: Boolean) {
    val line = 3.dp.toPx()
    // Панель скруглена, и подложка крайней вкладки не должна выйти за её угол.
    val inset = if (flat) 0f else INSET.toPx()
    val side = lerp(cell * if (flat) 0.24f else 0.36f, inset, puff)
    val top = lerp(if (flat) 0f else size.height - 4.dp.toPx() - line, inset, puff)
    val bottom = lerp(if (flat) line else size.height - 4.dp.toPx(), size.height - inset, puff)
    val radius = lerp(line / 2, (if (flat) 6.dp else 19.dp).toPx(), puff)
    val plate = if (Look.dark) 0.16f else 0.09f
    drawRoundRect(
        // Плотной фигура становится у самой черты, когда буквы уже не задевает.
        color.copy(alpha = plate + (1f - plate) * (1f - puff).pow(5)),
        Offset(from + side, top), Size((to - from - 2 * side).coerceAtLeast(line), bottom - top), CornerRadius(radius),
    )
}

/** Просвет между подложкой и краем панели. */
private val INSET = 5.dp

/** Насыщенность подписи выбранной вкладки. */
private const val ON = 650

/** Значок у отметки чуть крупнее. */
private fun grow(cover: Float) = 1f + 0.06f * cover

@Composable
private fun RowScope.TabCell(tab: BarTab, style: TextStyle, color: Color, weight: Int, scale: () -> Float, modifier: Modifier = Modifier) {
    Column(
        modifier.weight(1f).fillMaxHeight().graphicsLayer {
            scaleX = scale()
            scaleY = scaleX
        },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
        BasicText(tab.label, Modifier.padding(top = 2.dp), style = style.copy(fontWeight = FontWeight(weight)), color = { color }, maxLines = 1, softWrap = false)
    }
}
