package com.trenapp.ui.components

import com.trenapp.i18n.low
import com.trenapp.i18n.t
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trenapp.domain.BodySite
import com.trenapp.domain.MeasureLayout
import com.trenapp.domain.SiteMark
import com.trenapp.domain.formatKg
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Подпись места: число, если его мерили, и название. */
private class SiteLabel(val mark: SiteMark, val value: TextLayoutResult?, val name: TextLayoutResult) {
    val height get() = (value?.size?.height ?: 0) + name.size.height
    /** Середина той строки, к которой подходит линия. */
    val middle get() = (value ?: name).size.height / 2f
    val reach get() = (value ?: name).size.width
}

/** Серая фигура без раскраски; null, пока не готова. */
@Composable
fun rememberMeasurePicture(): ImageBitmap? {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null) {
        value = orNull {
            val body = BodyPictures.load(context)
            withContext(Dispatchers.Default) { body.front.painted(emptyMap()).asImageBitmap() }
        }
    }
    return picture
}

/**
 * Фигура с лентой на каждом месте и числами вокруг. Линия от числа уходит за руку и приходит к ленте: поверх тела лежат
 * только сами ленты. Места, которые ещё не мерили, бледнее и без числа.
 *
 * @param shown страницу видно: тогда ленты и ложатся на фигуру
 */
@Composable
fun MeasureFigure(picture: ImageBitmap?, values: Map<BodySite, Double>, shown: Boolean, modifier: Modifier = Modifier, height: Dp = 340.dp) {
    val play = rememberTape(shown && picture != null)
    val measurer = rememberTextMeasurer()
    val number = MaterialTheme.typography.titleSmall.capped(1.3f)
    val name = MaterialTheme.typography.bodySmall.capped(1.3f)
    val labels = remember(values, number, name, measurer) {
        MeasureLayout.marks.map { m ->
            val v = values[m.site]
            SiteLabel(m, v?.let { measurer.measure(formatKg(it), number, maxLines = 1) }, measurer.measure(m.site.title, name, maxLines = 1))
        }
    }
    val said = if (values.isEmpty()) t("Замеров пока нет") else t("Замеры в сантиметрах: ") + values.entries.joinToString(", ") { (s, v) -> "${s.title.low()} ${formatKg(v)}" }
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = said }) {
        val t = play.value
        val wide = size.height * MeasureLayout.WIDTH / MeasureLayout.HEIGHT
        val left = (size.width - wide) / 2
        val k = size.height / MeasureLayout.HEIGHT
        val placed = listOf(true, false).flatMap { side ->
            val own = labels.filter { it.mark.left == side }
            val tallest = own.maxOf { it.height }.toFloat()
            // Все подписи одной высоты: тогда они стоят ровным шагом, даже если число есть не у каждой.
            val tops = MeasureLayout.tops(own.map { it.mark.y * k - it.middle }, tallest, 4.dp.toPx(), size.height)
            own.mapIndexed { i, l -> l to (tops?.get(i) ?: (l.mark.y * k - l.middle)) }
        }
        placed.forEach { (l, top) -> leader(l, top, left, k, t) }
        picture?.let { body(it, left, 0f, wide) }
        if (picture != null) labels.forEach { tape(it.mark, left, k, t, strong = it.value != null) }
        placed.forEach { (l, top) ->
            fun x(text: TextLayoutResult) = if (l.mark.left) 0f else size.width - text.size.width
            l.value?.let { drawText(it, color = Palette.Ivory, topLeft = Offset(x(it), top)) }
            drawText(l.name, color = Palette.TextSecondary, topLeft = Offset(x(l.name), top + (l.value?.size?.height ?: 0)))
        }
    }
}

/** Сколько ленты уже легло. Один раз за вход на страницу, а не при каждой прокрутке к фигуре. */
@Composable
private fun rememberTape(start: Boolean): Animatable<Float, AnimationVector1D> {
    val context = LocalContext.current
    var played by rememberSaveable { mutableStateOf(!animationsOn(context)) }
    val play = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(start) {
        if (!start || played) return@LaunchedEffect
        play.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        played = true
    }
    return play
}

/**
 * Фигура в правой части карточки, срезанная снизу её чертой, и лента на талии.
 * @param measured талию мерили; нет — лента бледная; null — ленты нет
 * @param from с какой доли ширины начинается фигура
 */
@Composable
fun WaistPortrait(picture: ImageBitmap?, measured: Boolean?, shown: Boolean, from: Float, modifier: Modifier = Modifier) {
    val play = rememberTape(shown && picture != null)
    val waist = remember { MeasureLayout.marks.first { it.site == BodySite.WAIST } }
    Canvas(modifier) {
        // Руки заходят в поле карточки: так фигура крупнее.
        val edge = size.width + 12.dp.toPx()
        val room = edge - size.width * from
        // На широком экране по ширине вошли бы одни плечи: до бёдер фигура видна всегда.
        val k = minOf(room / MeasureLayout.WIDTH, size.height / LEAST_SHOWN)
        val wide = k * MeasureLayout.WIDTH
        val left = edge - (room + wide) / 2
        // Высокому столбцу текста фигуры по пояс мало: тогда она стоит на черте целиком.
        val top = (size.height - MeasureLayout.HEIGHT * k).coerceAtLeast(0f)
        clipRect(right = edge) {
            translate(top = top) {
                picture?.let { body(it, left, 0f, wide, filter = if (Look.dark) null else Lighter) }
                if (picture != null && measured != null) tape(waist, left, k, play.value, strong = measured)
            }
        }
    }
}

/** До какой высоты кадра фигура видна, даже если карточка низкая и широкая. */
private const val LEAST_SHOWN = 960f

/** На белой карточке почти чёрная фигура перетягивала бы взгляд с чисел: там она светлее. */
private val Lighter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.35f, 0f, 0f, 0f, 58f,
            0f, 1.35f, 0f, 0f, 58f,
            0f, 0f, 1.35f, 0f, 58f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Линия от подписи к краю ленты. Рисуется под фигурой. */
private fun DrawScope.leader(l: SiteLabel, top: Float, left: Float, k: Float, t: Float) {
    val y = top + l.middle
    val gap = 7.dp.toPx()
    val start = if (l.mark.left) l.reach + gap else size.width - l.reach - gap
    val end = Offset(left + (if (l.mark.left) l.mark.from else l.mark.to) * k, l.mark.y * k)
    val path = Path().apply {
        moveTo(start, y)
        if (kotlin.math.abs(y - end.y) > 1f) lineTo(start + (end.x - start) * 0.3f, y)
        lineTo(end.x, end.y)
    }
    drawPath(path, Palette.TextHint.copy(alpha = (if (l.value != null) 0.6f else 0.35f) * t), style = Stroke(1.dp.toPx()))
}

/** Лента на теле: чуть провисает спереди, поэтому видно, что она идёт вокруг. [t] — сколько её уже легло. */
private fun DrawScope.tape(m: SiteMark, left: Float, k: Float, t: Float, strong: Boolean) {
    if (t <= 0f) return
    val y = m.y * k
    val a = left + (if (m.left) m.from else m.to) * k
    val b = left + (if (m.left) m.to else m.from) * k
    val sag = (kotlin.math.abs(b - a) * 0.1f).coerceIn(2.dp.toPx(), 5.dp.toPx())
    val whole = Path().apply { moveTo(a, y); quadraticTo((a + b) / 2, y + sag * 2, b, y) }
    val part = Path()
    PathMeasure().apply { setPath(whole, false) }.let { it.getSegment(0f, it.length * t, part, true) }
    if (strong) drawPath(part, Color.Black.copy(alpha = 0.35f), style = Stroke(4.dp.toPx(), cap = StrokeCap.Butt))
    drawPath(part, Color.White.copy(alpha = if (strong) 0.92f else 0.38f), style = Stroke((if (strong) 1.8f else 1.2f).dp.toPx(), cap = StrokeCap.Butt))
}
