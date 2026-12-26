package com.trenapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ответ строк и ссылок на нажатие: их содержимое на миг бледнеет. Обычная подсветка Android закрашивает прямоугольник,
 * и на карточке он торчал серым квадратом с обрезанными углами. У кнопок со своей заливкой осталась обычная: она
 * повторяет их форму.
 */
object PressFade : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FadeNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 7
}

private class FadeNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val held = Animatable(0f)
    private var focused by mutableIntStateOf(0)
    private val layer = Paint()

    override fun onAttach() {
        // Узел могли использовать раньше: след прошлого нажатия не нужен.
        focused = 0
        coroutineScope.launch {
            held.snapTo(0f)
            var last: Job? = null
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> {
                        last?.cancel()
                        last = launch { held.animateTo(1f, tween(70)) }
                    }
                    // Короткое касание тоже должно быть видно: сначала бледнеем до конца.
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val before = last
                        last = launch {
                            before?.join()
                            held.animateTo(0f, tween(220))
                        }
                    }
                    is FocusInteraction.Focus -> focused++
                    is FocusInteraction.Unfocus -> focused--
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val h = held.value
        if (h == 0f) {
            drawContent()
        } else {
            layer.alpha = 1f - FADE * h
            // Рисунок строки может выходить за её край: слой берём с запасом.
            val more = 32.dp.toPx()
            drawIntoCanvas { c ->
                c.saveLayer(Rect(-more, -more, size.width + more, size.height + more), layer)
                drawContent()
                c.restore()
            }
        }
        // Клавиатура или пульт: где стоит выбор, должно быть видно.
        if (focused > 0) drawRoundRect(Palette.Ivory, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}

private const val FADE = 0.55f
