package com.trenapp.ui.components

import com.trenapp.i18n.t
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import android.graphics.Bitmap
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette

private val FrameModes get() = listOf(t("Движение"), t("Начало"), t("Конец"))

private fun animationsEnabled(scale: Float) = scale > 0f

/**
 * Две картинки упражнения: начало и конец движения. Обе лежат друг на друге
 * в одном масштабе, поэтому при смене кадра фигура не прыгает. В режиме
 * «Движение» кадры плавно сменяют друг друга. Если в системе отключены
 * анимации, остаётся первый кадр.
 */
@Composable
fun ExerciseFrames(frames: List<String>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val systemAnimScale = remember(context) {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }
    var mode by rememberSaveable { mutableIntStateOf(if (animationsEnabled(systemAnimScale)) 0 else 1) }

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
            contentAlignment = Alignment.Center,
        ) {
            when (frames.size) {
                0 -> ImagePlaceholder()
                1 -> FrameImage(frames[0])
                else -> {
                    val loop = rememberInfiniteTransition(label = "frames")
                    val autoAlpha by loop.animateFloat(
                        initialValue = 0f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(
                            animation = keyframes {
                                durationMillis = 2600
                                0f at 0
                                0f at 900 using FastOutSlowInEasing
                                1f at 1300
                                1f at 2200 using FastOutSlowInEasing
                                0f at 2600
                            },
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "frameAlpha",
                    )
                    val fixedAlpha by animateFloatAsState(if (mode == 2) 1f else 0f, tween(300), label = "fixed")
                    // Фон у кадров прозрачный: первый кадр должен гаснуть, иначе он просвечивает под вторым.
                    val second = if (mode == 0) autoAlpha else fixedAlpha
                    FrameImage(frames[0], Modifier.alpha(1f - second))
                    FrameImage(frames[1], Modifier.alpha(second))
                }
            }
        }
        if (frames.size >= 2) {
            Spacer(Modifier.height(12.dp))
            SegmentedPills(FrameModes, mode, { mode = it })
        }
    }
}

@Composable
private fun FrameImage(model: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = inkFilter(),
        modifier = modifier.fillMaxSize(),
    )
}

@Composable
private fun ImagePlaceholder() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = Palette.CardHighest, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(t("Картинка появится позже"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint)
    }
}

/**
 * Обрезает прозрачные поля: рисунки хранятся в общем масштабе 4:3, а в списке нужен сам рисунок.
 * Для списка ([width] и [height] в точках экрана) рисунок ещё и уменьшается до своего места, а его
 * линии выравниваются по яркости: тоньше точки они полупрозрачны и тонут рядом с текстом.
 */
private class TrimTransparent(private val width: Int = 0, private val height: Int = 0) : Transformation() {
    override val cacheKey = "trim-transparent-$width-$height"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        val px = IntArray(w * h)
        input.getPixels(px, 0, w, 0, 0, w, h)
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((px[y * w + x] ushr 24) > 20) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                y1 = y
            }
        }
        if (x1 < x0 || y1 < y0) return input
        val cut = Bitmap.createBitmap(input, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
        if (width <= 0 || height <= 0) return cut
        val scale = minOf(width / cut.width.toFloat(), height / cut.height.toFloat())
        val sw = (cut.width * scale).roundToInt().coerceAtLeast(1)
        val sh = (cut.height * scale).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(cut, sw, sh, true)
        val out = IntArray(sw * sh)
        small.getPixels(out, 0, sw, 0, 0, sw, sh)
        evenStrokes(out, sw, sh)
        return Bitmap.createBitmap(out, sw, sh, Bitmap.Config.ARGB_8888)
    }
}

/** Рисунки сделаны белыми линиями по тёмному. На светлом листе линии становятся тёмными, а красные мышцы остаются красными. */
private fun inkFilter(): ColorFilter? = if (Look.dark) null else dayInk

private val dayInk = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.1135f, -0.4884f, -0.4884f, 0f, 0f,
            0.1865f, -0.0091f, -0.0091f, 0f, 0f,
            0.1378f, 0.0311f, 0.0311f, 0f, 0f,
            // Плотность линий подобрана под тёмный фон: на светлом они вышли бы вдвое бледнее.
            0f, 0f, 0f, 1.4f, 0f,
        ),
    ),
)

/** Плотность линии, к которой подтягиваются мелкие рисунки: около 5:1 к фону. */
private const val STROKE_ALPHA = 130f

/**
 * Поднимает непрозрачность светлых линий, если у рисунка они в среднем слабее [STROKE_ALPHA].
 * Красные мышцы не трогает: у основной и вспомогательной должна остаться разница.
 */
internal fun evenStrokes(px: IntArray, w: Int, h: Int) {
    fun alpha(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) px[y * w + x] ushr 24 else 0
    fun light(p: Int) = ((p shr 16) and 0xFF) - ((p shr 8) and 0xFF) <= 40
    val counts = IntArray(256)
    var total = 0
    for (y in 0 until h) for (x in 0 until w) {
        val a = alpha(x, y)
        if (a <= 20 || !light(px[y * w + x])) continue
        // Середина линии: ярче соседей по строке или по столбцу.
        val ridge = (a > alpha(x - 1, y) && a >= alpha(x + 1, y)) || (a > alpha(x, y - 1) && a >= alpha(x, y + 1))
        if (ridge) { counts[a]++; total++ }
    }
    if (total == 0) return
    var seen = 0
    val median = counts.indices.first { seen += counts[it]; seen * 2 >= total }
    val gain = (STROKE_ALPHA / median).coerceIn(1f, 2.2f)
    if (gain == 1f) return
    for (i in px.indices) {
        val a = px[i] ushr 24
        if (a == 0 || !light(px[i])) continue
        px[i] = ((a * gain).roundToInt().coerceAtMost(255) shl 24) or (px[i] and 0xFFFFFF)
    }
}

/**
 * Рисунок упражнения без подложки и без пустых полей, вписан в отведённое место.
 * Показывает конец движения: на нём видно, какая мышца работает.
 */
@Composable
fun ExerciseDrawing(
    frames: List<String>,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    /** Место рисунка в списке; null — рисунок крупный. */
    fit: DpSize? = null,
) {
    val context = LocalContext.current
    val frame = frames.lastOrNull()
    if (frame == null) {
        Box(modifier, contentAlignment = alignment) {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = Palette.CardHighest, modifier = Modifier.size(28.dp))
        }
        return
    }
    val density = LocalDensity.current.density
    val request = remember(frame, fit, density) {
        ImageRequest.Builder(context)
            .data(frame)
            .size(if (fit == null) 1080 else 480, if (fit == null) 810 else 360)
            .transformations(if (fit == null) TrimTransparent() else TrimTransparent((fit.width.value * density).roundToInt(), (fit.height.value * density).roundToInt()))
            .build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Fit, alignment = alignment, colorFilter = inkFilter(), modifier = modifier)
}

/** Рисунок в строке списка. */
@Composable
fun ExerciseThumb(
    frames: List<String>,
    modifier: Modifier = Modifier,
    width: Dp = 72.dp,
    height: Dp = 54.dp,
    alignment: Alignment = Alignment.Center,
) {
    ExerciseDrawing(frames, modifier.size(width, height), alignment, DpSize(width, height))
}

/**
 * Строка упражнения: название и подробность слева, рисунок справа, за ним значение, если оно есть.
 * Названия стоят на одной линии с заголовком экрана: взгляд идёт вниз и не прыгает через картинки.
 */
@Composable
fun DrawingRow(
    frames: List<String>,
    title: String,
    note: String?,
    modifier: Modifier = Modifier,
    line: Boolean = true,
    label: String? = null,
    onClick: () -> Unit,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(modifier) {
        if (line) Hairline()
        Row(
            Modifier.fillMaxWidth().wideClick(label = label, onClick = onClick).heightIn(min = 76.dp).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.Ivory,
                )
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.width(if (trailing == null) 16.dp else 10.dp))
            ExerciseThumb(
                frames,
                width = if (trailing == null) 72.dp else 66.dp,
                alignment = if (trailing == null) Alignment.CenterEnd else Alignment.Center,
            )
            trailing?.invoke(this)
        }
    }
}

/** «125 кг» справа от рисунка: число заметно, единица тихая. Место под него одно и то же во всех строках. */
@Composable
fun ValueUnit(value: String, unit: String, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            append(value)
            withStyle(MaterialTheme.typography.bodySmall.toSpanStyle().copy(color = Palette.TextSecondary)) { append(" $unit") }
        },
        style = MaterialTheme.typography.titleLarge,
        color = Palette.Ivory,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier.padding(start = 10.dp).widthIn(min = 66.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)),
    )
}
