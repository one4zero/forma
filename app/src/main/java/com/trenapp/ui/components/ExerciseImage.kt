package com.trenapp.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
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
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(28.dp))
                .background(Palette.Card),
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
        modifier = modifier.fillMaxSize().padding(12.dp),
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

/** Превью для списка: первый кадр в том же масштабе, что и в карточке. */
@Composable
fun ExerciseThumb(frames: List<String>, modifier: Modifier = Modifier, size: Dp = 56.dp, background: Color = Palette.Card) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (frames.isEmpty()) {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = Palette.CardHighest, modifier = Modifier.size(size * 0.45f))
        } else {
            AsyncImage(
                model = frames[0],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Превью упражнений по порядку. Если не помещаются, последний квадрат показывает, сколько ещё. */
@Composable
fun ExerciseThumbStrip(
    frames: List<List<String>>,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    max: Int = 5,
    background: Color = Palette.CardHigh,
) {
    val shown = if (frames.size <= max) frames else frames.take(max - 1)
    val rest = frames.size - shown.size
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.forEach { f -> ExerciseThumb(f, size = size, background = background) }
        if (rest > 0) {
            Box(
                Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(background),
                contentAlignment = Alignment.Center,
            ) {
                Text("+$rest", style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
            }
        }
    }
}
