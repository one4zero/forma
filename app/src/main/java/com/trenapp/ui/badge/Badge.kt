package com.trenapp.ui.badge

import com.trenapp.i18n.t
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.trenapp.domain.BadgeMotion
import com.trenapp.domain.BadgePose
import com.trenapp.ui.components.animationsOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.roundToInt

/** На сколько градусов уходит свет при полном наклоне телефона. */
private const val LIGHT = 17f

/** Наклон телефона превращается в наклон света; сам значок поворачивается чуть-чуть, на долю [follow]. */
fun BadgePose.tilted(tilt: Offset, follow: Float = 0f): BadgePose = copy(
    tiltX = tiltX + tilt.x * LIGHT,
    tiltY = tiltY + tilt.y * LIGHT,
    yaw = yaw + tilt.x * LIGHT * follow,
    pitch = pitch + tilt.y * LIGHT * follow,
)

/**
 * Эмалевый значок достижения. Сначала готовая картинка, затем, если телефон умеет, живой металл.
 *
 * @param small карты вдвое меньше: для значков в ладонь шириной
 * @param date дата получения, её видно на обороте
 * @param pose читается только при рисовании, поэтому движение не пересобирает экран
 */
@Composable
fun Badge(id: String, locked: Boolean, size: Dp, modifier: Modifier = Modifier, small: Boolean = true, date: String? = null, pose: () -> BadgePose = { rest }) {
    val context = LocalContext.current
    val still by produceState<Bitmap?>(null, id, locked) { value = withContext(Dispatchers.IO) { BadgeStore.still(context, id, locked) } }
    val live by produceState<Live?>(null, id, small, date) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !animationsOn(context)) return@produceState
        // Первый кадр шейдера телефон собирает десятки миллисекунд: ждём, пока экран доедет.
        if (small) delay(SETTLE)
        value = runCatching {
            val shader = BadgeShader.get(context) ?: return@runCatching null
            val art = BadgeStore.load(context, id, small)
            Live(shader, art, if (date == null) emptyMap() else withContext(Dispatchers.Default) { engraving(context, art, date) })
        }.getOrNull()
    }
    Canvas(modifier.size(size)) {
        val now = pose()
        val l = live
        if (l != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawIntoCanvas { l.shader.draw(it.nativeCanvas, l.art, now, this.size.minDimension, if (locked) 1f else 0f, l.engraving) }
        } else {
            val image = still?.asImageBitmap() ?: return@Canvas
            // Без шейдера оборота нет: картинка просто сужается, когда значок поворачивается ребром.
            val thin = abs(cos(now.yaw * PI / 180)).toFloat().coerceAtLeast(0.04f)
            scale(now.zoom * thin, now.zoom) {
                drawImage(image, dstOffset = IntOffset.Zero, dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()), alpha = now.alpha, filterQuality = FilterQuality.Medium)
            }
        }
    }
}

private val rest = BadgePose()
private const val SETTLE = 350L

private class Live(val shader: BadgeShader, val art: BadgeArt, val engraving: Map<String, BitmapShader>)

/**
 * Получение: значок вкатывается с оборотом, останавливается, делает своё движение, и по кромке пробегает свет.
 * @param wait пауза перед началом, мс: несколько значков идут друг за другом
 * @param play false — ещё рано, например значок не на экране
 */
@Composable
fun BadgeReveal(id: String, size: Dp, tilt: State<Offset>, modifier: Modifier = Modifier, wait: Int = 0, play: Boolean = true) {
    val context = LocalContext.current
    var done by rememberSaveable { mutableStateOf(!animationsOn(context)) }
    val time = remember { Animatable(if (done) BadgeMotion.REVEAL else 0f) }
    LaunchedEffect(play) {
        if (!play || done) return@LaunchedEffect
        time.animateTo(BadgeMotion.REVEAL, tween((BadgeMotion.REVEAL * 1000).toInt(), wait, LinearEasing))
        done = true
    }
    Badge(id, locked = false, size, modifier, small = false) {
        val t = time.value
        if (t >= BadgeMotion.REVEAL) rest.tilted(tilt.value) else BadgeMotion.reveal(id, t).tilted(tilt.value)
    }
}

/**
 * Большой значок: крутится пальцем и останавливается лицом или оборотом. На обороте — дата.
 */
@Composable
fun BadgeTurn(id: String, title: String, locked: Boolean, date: String?, size: Dp, tilt: State<Offset>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var side by rememberSaveable { mutableStateOf(0f) }
    val context = LocalContext.current
    // Появляется вполоборота и поворачивается лицом: сразу видно, что его можно крутить.
    val yaw = remember { Animatable(if (animationsOn(context) && side == 0f) -75f else side, Float.VectorConverter) }
    val density = LocalDensity.current.density
    suspend fun settle(target: Float, velocity: Float) {
        yaw.animateTo(target, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow), velocity)
        // Полные обороты не копим: 540° и 180° — одно и то же.
        side = ((target % 360f) + 360f) % 360f
        yaw.snapTo(side)
    }
    LaunchedEffect(Unit) { if (yaw.value != side) settle(side, 0f) }
    val drag = rememberDraggableState { dx -> scope.launch { yaw.snapTo(yaw.value + dx / density * TURN) } }
    Badge(
        id, locked, size,
        modifier
            .semantics {
                contentDescription = t("Значок «{0}»", title) + if (cos(side * PI / 180) < 0 && date != null) t(", оборот: {0}", date) else ""
                customActions = listOf(CustomAccessibilityAction(t("Перевернуть")) { scope.launch { settle(side + 180f, 0f) }; true })
            }
            .draggable(drag, Orientation.Horizontal, onDragStopped = { v ->
                val speed = v / density * TURN
                settle((((yaw.value + speed * 0.22f) / 180f).roundToInt() * 180f), speed)
            }),
        small = false,
        date = date,
    ) { rest.copy(yaw = yaw.value).tilted(tilt.value, follow = 0.22f) }
}

/** Градусов поворота на dp движения пальца. */
private const val TURN = 0.75f
