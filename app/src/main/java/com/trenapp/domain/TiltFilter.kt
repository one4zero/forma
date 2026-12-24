package com.trenapp.domain

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Превращает показания датчика тяжести в плавный наклон от −1 до 1 по двум осям.
 * Точка отсчёта медленно догоняет положение телефона: стоя, сидя и лёжа блик одинаково живой.
 */
class TiltFilter(private val range: Float = (20 * PI / 180).toFloat()) {
    private var baseX = 0f
    private var baseY = 0f
    private var x = 0f
    private var y = 0f
    private var started = false

    /** @return наклон вправо и наклон верхним краем от себя */
    fun next(gx: Float, gy: Float, gz: Float): Pair<Float, Float> {
        val g = sqrt(gx * gx + gy * gy + gz * gz)
        if (g < 1f) return x to y // свободное падение: направления нет
        val roll = -asin((gx / g).coerceIn(-1f, 1f))
        val pitch = atan2(gz, gy)
        if (!started) {
            started = true
            baseX = roll
            baseY = pitch
        }
        baseX += turn(roll - baseX) * BASE
        baseY += turn(pitch - baseY) * BASE
        x += ((turn(roll - baseX) / range).coerceIn(-1f, 1f) - x) * SMOOTH
        y += ((turn(pitch - baseY) / range).coerceIn(-1f, 1f) - y) * SMOOTH
        return x to y
    }

    /** Кратчайший поворот: 359° — это −1°. */
    private fun turn(a: Float): Float {
        var v = a
        while (v > PI) v -= (2 * PI).toFloat()
        while (v < -PI) v += (2 * PI).toFloat()
        return v
    }

    private companion object {
        /** Показания идут примерно раз в 60 мс: точка отсчёта догоняет за 3–4 секунды, блик — за 0,2. */
        const val BASE = 0.02f
        const val SMOOTH = 0.25f
    }
}
