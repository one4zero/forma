package com.trenapp.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment

/**
 * Движения интерфейса: быстрые, чтобы не ждать, и одинаковые везде. Скорость и отключение анимаций
 * в настройках телефона действуют на них сами.
 */
object Motion {
    const val FAST = 180
    private const val OUT = 120

    /** Отметка выбора: срывается с места быстро и мягко тормозит у нового. */
    fun <T> glide() = tween<T>(420, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))

    private fun <T> ease(ms: Int = FAST) = tween<T>(ms, easing = FastOutSlowInEasing)

    /** Блок раскрывается вниз и складывается обратно. */
    val open: EnterTransition = expandVertically(ease(), Alignment.Top) + fadeIn(ease())
    val close: ExitTransition = shrinkVertically(ease(), Alignment.Top) + fadeOut(tween(OUT))

    /** Полоса у нижнего края выезжает снизу. */
    val riseIn: EnterTransition = slideInVertically(ease()) { it } + fadeIn(ease())
    val sinkOut: ExitTransition = slideOutVertically(ease()) { it } + fadeOut(tween(OUT))

    /** Вкладки меняются на месте. */
    val tabIn: EnterTransition = fadeIn(tween(FAST))
    val tabOut: ExitTransition = fadeOut(tween(OUT))

    /** Экран глубже чуть подъезжает справа, назад уходит туда же. */
    val deeperIn: EnterTransition = slideInHorizontally(ease(220)) { it / 8 } + fadeIn(tween(FAST))
    val deeperOut: ExitTransition = slideOutHorizontally(ease(220)) { -it / 16 } + fadeOut(tween(OUT))
    val backIn: EnterTransition = slideInHorizontally(ease(220)) { -it / 16 } + fadeIn(tween(FAST))
    val backOut: ExitTransition = slideOutHorizontally(ease(220)) { it / 8 } + fadeOut(tween(OUT))
}
