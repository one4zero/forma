package com.trenapp.domain

/** Где на фигуре лежит лента: высота и края в точках кадра [MeasureLayout.WIDTH] × [MeasureLayout.HEIGHT]. */
class SiteMark(val site: BodySite, /** Подпись слева от фигуры. */ val left: Boolean, val y: Int, val from: Int, val to: Int)

/** Подписи вокруг фигуры: каждая против своего места, но друг на друга не наезжают. */
object MeasureLayout {
    const val WIDTH = 600
    const val HEIGHT = 1600

    /** Места сняты с assets/body/front: поменяется модель — поменять и их (проверяет MeasureLayoutTest). */
    val marks = listOf(
        SiteMark(BodySite.CHEST, true, 440, 165, 435),
        SiteMark(BodySite.WAIST, true, 635, 190, 409),
        SiteMark(BodySite.THIGH, true, 930, 143, 296),
        SiteMark(BodySite.NECK, false, 230, 253, 346),
        SiteMark(BodySite.ARM, false, 480, 445, 522),
        SiteMark(BodySite.HIPS, false, 790, 147, 452),
        SiteMark(BodySite.CALF, false, 1290, 308, 425),
    )

    /**
     * Верх каждой подписи одной стороны.
     * @param want где подпись стояла бы ровно против своего места, сверху вниз
     * @param label высота подписи
     * @return null — все не помещаются
     */
    fun tops(want: List<Float>, label: Float, gap: Float, height: Float): List<Float>? {
        if (want.size * label + (want.size - 1) * gap > height) return null
        val out = want.toFloatArray()
        // Сверху вниз раздвигаем, снизу вверх возвращаем в поле.
        out.indices.forEach { i -> out[i] = maxOf(out[i], if (i == 0) 0f else out[i - 1] + label + gap) }
        out.indices.reversed().forEach { i -> out[i] = minOf(out[i], if (i == out.lastIndex) height - label else out[i + 1] - gap - label) }
        return out.toList()
    }
}
