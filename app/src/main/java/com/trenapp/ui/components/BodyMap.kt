package com.trenapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.trenapp.data.model.Muscle
import com.trenapp.domain.BodyFigure
import com.trenapp.domain.MuscleWeek
import com.trenapp.ui.theme.Palette

/** Готовые пути фигуры: разбираются один раз. */
class BodyPaths {
    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()
    val silhouette = parse(BodyFigure.SILHOUETTE)
    val front = BodyFigure.front.map { it.first to parse(it.second) }
    val back = BodyFigure.back.map { it.first to parse(it.second) }
}

/** Цвет мышцы: серая без нагрузки, дальше от светло-розовой к тёмно-красной при полном недельном объёме. */
fun muscleColor(sets: Double): androidx.compose.ui.graphics.Color {
    if (sets <= 0) return Palette.MuscleRest
    val f = MuscleWeek.fill(sets)
    return if (f < 0.5f) lerp(Palette.MuscleLight, Palette.MuscleMid, f * 2) else lerp(Palette.MuscleMid, Palette.MuscleFull, f * 2 - 1)
}

/** Между видом спереди и сзади. */
private const val GAP = 14f
private const val FIELD = BodyFigure.WIDTH * 2 + GAP

/**
 * Карта мышц: вид спереди и сзади. Чем больше подходов получила мышца, тем она темнее и краснее.
 * @param onPick нажали на мышцу; null — мимо
 */
@Composable
fun BodyMap(load: Map<Muscle, Double>, selected: Muscle?, onPick: (Muscle?) -> Unit, modifier: Modifier = Modifier) {
    val paths = remember { BodyPaths() }
    val worked = load.count { it.value > 0 }
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(FIELD / BodyFigure.HEIGHT)
            .semantics { contentDescription = "Карта мышц: нагрузку получили $worked из ${MuscleWeek.shown.size}" }
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val k = size.width / FIELD
                    val back = o.x / k > BodyFigure.WIDTH + GAP / 2
                    val x = o.x / k - if (back) BodyFigure.WIDTH + GAP else 0f
                    // Половина фигуры одна: левую сторону отражаем на правую.
                    val half = if (x < 50f) 100f - x else x
                    onPick((if (back) paths.back else paths.front).firstOrNull { it.second.holds(half, o.y / k) }?.first)
                }
            },
    ) {
        val k = size.width / FIELD
        figure(paths.silhouette, paths.front, load, selected, 0f, k)
        figure(paths.silhouette, paths.back, load, selected, BodyFigure.WIDTH + GAP, k)
    }
}

private fun Path.holds(x: Float, y: Float): Boolean {
    // Region работает в целых: увеличиваем, чтобы мелкие мышцы не потеряли форму.
    val big = android.graphics.Path(asAndroidPath()).apply { transform(android.graphics.Matrix().apply { setScale(10f, 10f) }) }
    val clip = android.graphics.Region(0, 0, 1000, 2300)
    return android.graphics.Region().apply { setPath(big, clip) }.contains((x * 10).toInt(), (y * 10).toInt())
}

private fun DrawScope.figure(body: Path, parts: List<Pair<Muscle, Path>>, load: Map<Muscle, Double>, selected: Muscle?, dx: Float, k: Float) {
    listOf(false, true).forEach { mirror ->
        withTransform({
            scale(k, k, androidx.compose.ui.geometry.Offset.Zero)
            translate(dx, 0f)
            if (mirror) scale(-1f, 1f, androidx.compose.ui.geometry.Offset(50f, 0f))
        }) {
            drawPath(body, Palette.CardHigh)
            parts.forEach { (m, p) ->
                drawPath(p, muscleColor(load[m] ?: 0.0))
                if (m == selected) drawPath(p, Palette.Ivory, style = Stroke(1.2f))
            }
        }
    }
}
