package com.trenapp.ui.badge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import com.trenapp.domain.BadgeLayerPose
import com.trenapp.domain.BadgePose
import com.trenapp.ui.components.thinFace
import com.trenapp.ui.components.thinPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Живой металл и эмаль: рисует значок шейдером assets/badges/badge.agsl. Только из потока экрана.
 * Один на всё приложение: каждый рисунок забирает снимок чисел, поэтому шейдер можно сразу настраивать на следующий слой.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class BadgeShader private constructor(text: String) {
    private val shader = RuntimeShader(text)
    private val paint = Paint()

    /**
     * @param side сторона квадрата на холсте, в точках
     * @param lock 1 — ещё не получен: эмаль не залита, металл сырой
     * @param engraving гравировка на обороте по имени слоя; у остальных слоёв оборот гладкий
     */
    fun draw(c: Canvas, art: BadgeArt, pose: BadgePose, side: Float, lock: Float, engraving: Map<String, BitmapShader> = emptyMap()) {
        val back = pose.back
        shader.setFloatUniform("uRes", side, side)
        shader.setFloatUniform("uMap", art.size.toFloat())
        shader.setFloatUniform("uView", pose.zoom, CAMERA, 1000 / (side * pose.zoom), 1000f / art.size)
        shader.setFloatUniform("uPose", rad(pose.yaw), rad(pose.pitch), rad(pose.tiltX), rad(pose.tiltY))
        val a = pose.glint * PI / 180
        shader.setFloatUniform("uGlint", (cos(a) * cos(HIGH)).toFloat(), (sin(a) * cos(HIGH)).toFloat(), sin(HIGH).toFloat(), pose.glintPower)
        for (l in if (back) art.layers.asReversed() else art.layers) {
            val m = pose.layers[l.name] ?: still
            shader.setFloatUniform("uMove", rad(m.rot + l.rot), m.dx, m.dy, l.z + m.lift)
            shader.setFloatUniform("uBody", l.pivot[0], l.pivot[1], l.thick, l.dome)
            shader.setFloatUniform("uMetal", l.metal)
            shader.setFloatUniform("uGroove", l.burst[0], l.burst[1], l.groove, l.reed)
            shader.setFloatUniform("uFx", lock, (m.glow ?: l.glow) * (1 - lock), m.fill, m.wave)
            shader.setFloatUniform("uShade", if (back) -l.shade[0] else l.shade[0], l.shade[1], l.shade[2], l.shade[3])
            // На обороте вместо цвета эмали — гравировка.
            shader.setInputBuffer("uA", if (back) engraving[l.name] ?: blank else l.map(0, l.enamel))
            shader.setInputBuffer("uB", l.map(1, l.normal))
            shader.setInputBuffer("uC", l.map(2, l.edge))
            paint.shader = shader
            paint.alpha = (255 * pose.alpha).toInt()
            c.drawRect(0f, 0f, side, side, paint)
        }
    }

    private fun BadgeLayer.map(i: Int, b: Bitmap): BitmapShader = shaders[i] ?: linear(b).also { shaders[i] = it }

    companion object {
        private const val CAMERA = 5.2f
        /** Высота бегущего блика над плоскостью значка. */
        private const val HIGH = 34 * PI / 180
        private val still = BadgeLayerPose()
        private val blank: BitmapShader = linear(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) })

        @Volatile private var made: BadgeShader? = null
        private var failed = false

        /** null — телефон шейдер не принял: останутся готовые картинки. */
        suspend fun get(context: Context): BadgeShader? = made ?: if (failed) null else withContext(Dispatchers.Default) {
            runCatching { BadgeShader(context.assets.open("badges/badge.agsl").bufferedReader().use { it.readText() }) }
                .onFailure { failed = true }
                .getOrNull()
                ?.also { made = it }
        }

        private fun rad(deg: Float) = (deg * PI / 180).toFloat()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun linear(b: Bitmap): BitmapShader =
    BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }

/** Гравировка на обороте: дата получения там, где её задумал рисунок. С изнанки лево и право меняются местами. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun engraving(context: Context, art: BadgeArt, text: String): Map<String, BitmapShader> = art.layers.mapNotNull { l ->
    val at = l.back ?: return@mapNotNull null
    val n = art.size
    val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp).apply { drawColor(Color.BLACK) }
    val p = thinPaint(thinFace(context), 100f, 600, align = Paint.Align.CENTER).apply { color = Color.WHITE }
    p.textSize = 100f * at[2] * n / p.measureText(text)
    val m = p.fontMetrics
    c.translate(n / 2f - at[0] * n / 2, n / 2f - at[1] * n / 2)
    c.rotate(at[3])
    c.drawText(text, 0f, -(m.ascent + m.descent) / 2, p)
    l.name to linear(bmp)
}.toMap()
