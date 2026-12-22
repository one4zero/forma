package com.trenapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import kotlin.random.Random

/** Сколько длится всплеск, мс. */
const val GOAL_BURST_MS = 1500

private class Drop(val x: Float, val delay: Float, val rise: Float, val drift: Float, val radius: Float)

/**
 * Норма дня достигнута: по шкале пробегает блик, и с неё срываются капли её цвета. Один раз и коротко.
 * Рисуется поверх соседей и места не занимает; если в телефоне выключены анимации, всплеска нет.
 * Шкала — нижний край элемента, к которому применён модификатор.
 *
 * @param playing true — проиграть
 */
@Composable
fun Modifier.goalBurst(playing: Boolean, color: Color, strength: Float = 1f): Modifier {
    val p = remember { Animatable(1f) }
    val drops = remember {
        val r = Random(7)
        List(18) { i -> Drop((i + r.nextFloat()) / 18f, r.nextFloat() * 0.25f, 0.6f + r.nextFloat() * 0.4f, r.nextFloat() - 0.5f, 1.6f + r.nextFloat() * 1.8f) }
    }
    LaunchedEffect(playing) {
        if (playing) {
            p.snapTo(0f)
            p.animateTo(1f, tween(GOAL_BURST_MS, easing = LinearEasing))
        }
    }
    return drawWithContent {
        drawContent()
        if (p.value < 1f) drawBurst(p.value, drops, color, strength)
    }
}

private fun ContentDrawScope.drawBurst(t: Float, drops: List<Drop>, color: Color, strength: Float) {
    val bar = minOf(size.height, 8.dp.toPx())
    val top = size.height - bar
    // Блик по шкале: первая треть.
    val sweep = (t / 0.4f).coerceAtMost(1f)
    if (sweep < 1f) {
        val w = size.width * 0.35f
        val x = -w + (size.width + w) * sweep
        val left = x.coerceAtLeast(0f)
        val right = (x + w).coerceAtMost(size.width)
        if (right > left) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Palette.Ivory.copy(alpha = 0.85f), Color.Transparent), startX = x, endX = x + w),
                topLeft = Offset(left, top),
                size = Size(right - left, bar),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
    // Капли: вверх, потом под своим весом вниз, к концу гаснут.
    val high = 46.dp.toPx() * strength
    drops.forEach { d ->
        val k = ((t - d.delay) / (1f - d.delay)).coerceIn(0f, 1f)
        if (k <= 0f || k >= 1f) return@forEach
        val y = top - high * d.rise * 4f * k * (1f - k * 0.92f)
        val x = size.width * d.x + d.drift * 26.dp.toPx() * k
        drawCircle(color.copy(alpha = (1f - k) * 0.95f + 0.05f), radius = d.radius.dp.toPx() * strength.coerceAtMost(1.3f), center = Offset(x, y))
    }
}
