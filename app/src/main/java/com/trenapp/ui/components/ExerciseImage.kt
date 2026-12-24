package com.trenapp.ui.components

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import com.trenapp.ui.theme.Palette

private val FrameModes = listOf("Движение", "Начало", "Конец")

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
        modifier = modifier.fillMaxSize(),
    )
}

@Composable
private fun ImagePlaceholder() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = Palette.CardHighest, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("Картинка появится позже", style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint)
    }
}

/** Обрезает прозрачные поля: рисунки хранятся в общем масштабе 4:3, а в списке нужен сам рисунок. */
private object TrimTransparent : Transformation() {
    override val cacheKey = "trim-transparent"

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
        return Bitmap.createBitmap(input, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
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
    large: Boolean = false,
) {
    val context = LocalContext.current
    val frame = frames.lastOrNull()
    if (frame == null) {
        Box(modifier, contentAlignment = alignment) {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = Palette.CardHighest, modifier = Modifier.size(28.dp))
        }
        return
    }
    val request = remember(frame, large) {
        ImageRequest.Builder(context)
            .data(frame)
            .size(if (large) 1080 else 480, if (large) 810 else 360)
            .transformations(TrimTransparent)
            .build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Fit, alignment = alignment, modifier = modifier)
}

/** Рисунок в строке списка. */
@Composable
fun ExerciseThumb(frames: List<String>, modifier: Modifier = Modifier, width: Dp = 72.dp, height: Dp = 58.dp) {
    ExerciseDrawing(frames, modifier.size(width, height))
}

/**
 * Клетка с рисунком, названием и планом: программа дня — сетка по две клетки, разделённых чертой.
 * Без картинки [frames] клетка показывает только текст («Ещё 2 упражнения»).
 */
@Composable
fun ExerciseCell(
    title: String,
    detail: String,
    frames: List<String>?,
    left: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .drawBehind {
                val s = 1.dp.toPx()
                drawLine(Palette.Divider, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
                if (left) drawLine(Palette.Divider, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = if (left) PagePad else 14.dp, end = if (left) 12.dp else PagePad, top = 14.dp, bottom = 12.dp),
    ) {
        if (frames != null) {
            ExerciseDrawing(frames, Modifier.fillMaxWidth().height(96.dp))
            Spacer(Modifier.height(10.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}
