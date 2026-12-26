package com.trenapp.ui.components

import com.trenapp.i18n.t
import android.content.Context
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.trenapp.domain.BodyGuide
import com.trenapp.domain.DigestPlan
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.appContainer
import com.trenapp.ui.gl.BodyScene
import com.trenapp.ui.gl.GlStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Градусов поворота на dp движения пальца: поверхность тела идёт за пальцем, поэтому знак обратный. */
private const val TURN = -0.7f
/** Подсказку «можно повернуть» прячет первый же поворот. */
const val TURN_TIP = "figure_turn"
/** На столько градусов можно сдвинуть фигуру, прежде чем подписи начнут гаснуть и когда погаснут совсем. */
private const val HOLD = 4f
private const val GONE = 16f

/**
 * Поворот живой фигуры и всё, что от него зависит: сцена рисует по [yaw], подписи переезжают к тем мышцам,
 * которые видно с этой стороны. Углы в градусах: 0 — лицом, 180 — спиной.
 */
@Stable
class FigureTurn(private val digest: WorkoutDigest, private val scope: CoroutineScope, start: Float?) {
    val yaw = Animatable(start ?: 0f)
    /** Ход появления: кольцо света идёт сверху вниз, за ним проступают мышцы. */
    val scan = Animatable(if (start != null) 1f else 0f)
    val labels = Animatable(0f)
    /** Тело проступает из темноты, а не выскакивает, когда сцена собралась. */
    val body = Animatable(0f)
    var plan by mutableStateOf<DigestPlan?>(null)
        private set
    private var planYaw by mutableFloatStateOf(0f)
    private var moving: Job? = null

    /** Уже показали: после поворота экрана вступления не будет. */
    val settled: Boolean get() = scan.value >= 1f

    /** Насколько видны подписи под этим углом: чуть повёрнутая фигура их не теряет. */
    fun visibility(): Float = 1f - ((abs(yaw.value - planYaw) - HOLD) / (GONE - HOLD)).coerceIn(0f, 1f)

    /** Вступление: тело поворачивается спиной и встаёт той стороной, где видно больше работы. */
    fun enter(best: Float, animated: Boolean, plan: suspend (Float) -> DigestPlan?) {
        scope.launch { if (animated) body.animateTo(1f, tween(260)) else body.snapTo(1f) }
        moving = scope.launch {
            if (settled || !animated) {
                if (!settled) yaw.snapTo(best)
                scan.snapTo(1f)
                show(plan, animated = false)
                return@launch
            }
            val ready = scope.launch { place(best, plan) }
            yaw.snapTo(best - INTRO_TURN)
            launch { scan.animateTo(1f, tween(INTRO_MS, easing = CubicBezierEasing(0.45f, 0.05f, 0.55f, 0.95f))) }
            yaw.animateTo(best, tween(INTRO_MS + 200, easing = CubicBezierEasing(0.3f, 0f, 0.15f, 1f)))
            ready.join()
            labels.animateTo(1f, tween(700, easing = LinearEasing))
        }
    }

    /** Палец взял фигуру. Если шло вступление, мышцы проступают сразу: ждать конца не заставляем. */
    fun grab() {
        moving?.cancel()
        scope.launch { if (!settled) scan.snapTo(1f) }
    }

    fun drag(degrees: Float) {
        scope.launch { yaw.snapTo(yaw.value + degrees) }
    }

    fun release(speed: Float, plan: suspend (Float) -> DigestPlan?) {
        moving = scope.launch {
            yaw.animateDecay(speed.coerceIn(-MAX_SPEED, MAX_SPEED), exponentialDecay(frictionMultiplier = 1.1f))
            show(plan, animated = true)
        }
    }

    fun turnBy(degrees: Float, animated: Boolean, plan: suspend (Float) -> DigestPlan?) {
        moving?.cancel()
        moving = scope.launch {
            if (animated) yaw.animateTo(yaw.value + degrees, tween(500)) else yaw.snapTo(yaw.value + degrees)
            show(plan, animated)
        }
    }

    private suspend fun show(plan: suspend (Float) -> DigestPlan?, animated: Boolean) {
        if (this.plan != null && abs(yaw.value - planYaw) <= HOLD) {
            labels.animateTo(1f, tween(200))
            return
        }
        if (animated) delay(120)
        labels.snapTo(0f)
        place(yaw.value, plan)
        if (animated) labels.animateTo(1f, tween(620, easing = LinearEasing)) else labels.snapTo(1f)
    }

    private suspend fun place(angle: Float, plan: suspend (Float) -> DigestPlan?) {
        val next = plan(angle)
        this.plan = next
        planYaw = angle
    }

    private companion object {
        const val INTRO_MS = 1900
        const val INTRO_TURN = 200f
        const val MAX_SPEED = 900f
    }
}

/** Телефон потянет живую фигуру; если сцена всё же не запустится, останется плоская. */
fun canShowLive(context: Context): Boolean {
    val manager = context.getSystemService(android.app.ActivityManager::class.java) ?: return false
    return !manager.isLowRamDevice && manager.deviceConfigurationInfo.reqGlEsVersion >= 0x30000
}

/**
 * Живая фигура дайджеста: её можно повернуть пальцем, вокруг стоят проценты тех мышц, которые видно.
 * В покое ничего не рисуется; память сцены уходит вместе с экраном.
 *
 * @param onFail сцену показать нельзя: вызывающий ставит плоскую фигуру
 */
@Composable
fun LiveFigure(digest: WorkoutDigest, width: Dp, height: Dp, onFail: () -> Unit, onPlan: (DigestPlan?) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val art = rememberDigestArt()
    val scope = rememberCoroutineScope()
    val fail by rememberUpdatedState(onFail)
    val tellPlan by rememberUpdatedState(onPlan)
    val animated = remember { animationsOn(context) }
    var saved by rememberSaveable { mutableStateOf<Float?>(null) }
    val turn = remember(digest) { FigureTurn(digest, scope, saved) }
    var ready by remember { mutableStateOf(false) }
    val scene = remember(digest) { BodyScene(context.applicationContext, digest.strength) { ready = true } }
    scene.fit = height / (height + BodyScene.MARGIN.dp * 2)
    val stage = remember(scene) { GlStage(scene) { fail() } }
    DisposableEffect(stage) { onDispose { stage.close() } }

    val plan: suspend (Float) -> DigestPlan? = { angle ->
        stage.ask { scene.seen(angle) }?.let { seen ->
            withContext(Dispatchers.Default) { runCatching { art.plan(digest, BodyGuide(seen, scene.rows), width.value, height.value) }.getOrNull() }
        }
    }
    LaunchedEffect(ready, turn) { if (ready) turn.enter(scene.bestYaw(digest.percents.associate { (m, p) -> m to p / 100f }), animated, plan) }
    LaunchedEffect(turn) {
        snapshotFlow { turn.yaw.value to turn.scan.value }.collect { (yaw, scan) ->
            scene.pose = BodyScene.Pose(yaw, scan)
            stage.invalidate()
        }
    }
    LaunchedEffect(turn) { snapshotFlow { turn.settled && !turn.yaw.isRunning }.collectLatest { if (it) saved = turn.yaw.value } }
    LaunchedEffect(turn) { snapshotFlow { turn.plan }.collect { tellPlan(it) } }

    val store = appContainer().profileStore
    val drag = rememberDraggableState { dx -> turn.drag(dx / density * TURN) }
    Box(
        modifier
            .size(width, height)
            .draggable(drag, Orientation.Horizontal, onDragStarted = { turn.grab(); store.hideTip(TURN_TIP) }, onDragStopped = { v -> turn.release(v / density * TURN, plan) })
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(t("Повернуть влево")) { turn.turnBy(45f, animated, plan); true },
                    CustomAccessibilityAction(t("Повернуть вправо")) { turn.turnBy(-45f, animated, plan); true },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            { TextureView(it).apply { isOpaque = false; surfaceTextureListener = stage } },
            // Стопы ближе к зрителю и опускаются ниже пяток: сцене нужен запас сверху и снизу.
            Modifier.size(width, height).requiredHeight(height + BodyScene.MARGIN.dp * 2).graphicsLayer { alpha = turn.body.value },
        )
        Canvas(Modifier.size(width, height).graphicsLayer { alpha = turn.visibility() }) {
            val p = turn.plan ?: return@Canvas
            drawIntoCanvas { art.labels(it.nativeCanvas, p, width.value, height.value, turn.labels.value) }
        }
    }
}
