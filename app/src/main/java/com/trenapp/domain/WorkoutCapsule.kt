package com.trenapp.domain

import com.trenapp.i18n.t
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.content.res.ResourcesCompat
import com.trenapp.MainActivity
import com.trenapp.R
import com.trenapp.data.repo.ActiveWorkout

/** Что показывает капсула у камеры. Отдельно от Android, чтобы проверять тестами. */
sealed interface CapsuleState {
    /** Отдых: обратный отсчёт до [endsAt] по [SystemClock.elapsedRealtime]. */
    data class Rest(val endsAt: Long, val totalMs: Long) : CapsuleState

    /** Подход на время: секундомер от [startedAt] (elapsedRealtime). */
    data class Stopwatch(val startedAt: Long) : CapsuleState

    /** Между подходами: сколько идёт тренировка, от [startedWall] по часам телефона. */
    data class Workout(val startedWall: Long) : CapsuleState

    data object Paused : CapsuleState
}

/** Текст и доля шкалы капсулы в данный момент. */
data class CapsuleFace(val text: String, val fraction: Float?, val accent: Boolean, val dim: Boolean)

object CapsuleText {
    fun state(w: ActiveWorkout, rest: RestState?, watch: StopwatchState?): CapsuleState = when {
        w.isPaused -> CapsuleState.Paused
        watch != null && !watch.paused -> CapsuleState.Stopwatch(watch.startedAt - watch.accumulatedMs)
        rest != null && rest.frozenLeftMs == null -> CapsuleState.Rest(rest.endsAt, rest.totalMs)
        else -> CapsuleState.Workout(w.session.startedAt + w.session.pausedMs)
    }

    fun face(s: CapsuleState, nowElapsed: Long, nowWall: Long): CapsuleFace = when (s) {
        is CapsuleState.Rest -> {
            val left = s.endsAt - nowElapsed
            if (left <= 0) {
                CapsuleFace(t("Пора"), null, accent = true, dim = false)
            } else {
                // Вверх до целой секунды: «0:01» видно до самого конца, а не «0:00».
                CapsuleFace(clock((left + 999) / 1000), (left / s.totalMs.toFloat()).coerceIn(0f, 1f), accent = false, dim = false)
            }
        }
        is CapsuleState.Stopwatch -> CapsuleFace(clock((nowElapsed - s.startedAt) / 1000), null, accent = false, dim = false)
        is CapsuleState.Workout -> CapsuleFace(clock((nowWall - s.startedWall) / 1000), null, accent = false, dim = true)
        CapsuleState.Paused -> CapsuleFace(t("Пауза"), null, accent = false, dim = true)
    }

    fun clock(totalSec: Long): String {
        val s = totalSec.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "$h:${"%02d".format(m)}:${"%02d".format(sec)}" else "$m:${"%02d".format(sec)}"
    }
}

/**
 * Капсула с таймером у камеры поверх других приложений, пока приложение свёрнуто. Замена Live Updates
 * там, где их нет: на vivo Origin Island закрыт для сторонних приложений, на Android до 16 значка
 * с таймером в строке состояния нет. Нужно разрешение «Поверх других окон».
 * На экране блокировки и AOD система такие окна не показывает: там остаётся уведомление.
 */
class WorkoutCapsule(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: CapsuleView? = null

    fun render(state: CapsuleState?, bpm: Int?) {
        if (state == null || !allowed(context)) {
            hide()
            return
        }
        val v = view ?: add() ?: return
        v.state = state
        v.bpm = bpm
        v.requestLayout()
        v.invalidate()
    }

    fun hide() {
        val v = view ?: return
        view = null
        try {
            wm?.removeView(v)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun add(): CapsuleView? {
        val manager = wm ?: return null
        val cutout = topCutout()
        // Отверстие камеры круглое: диаметр — ширина выреза, центр — на диаметр выше его нижнего края.
        val hole = cutout?.width() ?: 0
        val v = CapsuleView(context, hole)
        v.setOnClickListener {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
        val height = (hole + dp(10f).toInt()).coerceIn(dp(28f).toInt(), dp(38f).toInt())
        val screenW = context.resources.displayMetrics.widthPixels
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // Центр капсулы — на камере; без выреза — посередине у верхнего края.
            x = if (cutout != null) cutout.centerX() - screenW / 2 else 0
            y = if (cutout != null) (cutout.bottom - hole / 2 - height / 2).coerceAtLeast(0) else dp(6f).toInt()
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            title = "KuwatUp"
        }
        return try {
            manager.addView(v, lp)
            view = v
            v
        } catch (_: Exception) {
            null
        }
    }

    /** Вырез камеры у верхнего края в портретной ориентации; null — выреза нет или экран повёрнут. */
    private fun topCutout(): Rect? {
        val manager = wm ?: return null
        val rects = when {
            Build.VERSION.SDK_INT >= 30 -> manager.currentWindowMetrics.windowInsets.displayCutout?.boundingRects
            Build.VERSION.SDK_INT >= 29 -> @Suppress("DEPRECATION") manager.defaultDisplay.cutout?.boundingRects
            else -> null
        } ?: return null
        val screenW = context.resources.displayMetrics.widthPixels
        // Только небольшой вырез сверху (капля или отверстие), не «чёлка» во всю ширину.
        return rects.firstOrNull { it.top <= dp(8f) && it.width() < screenW / 3 && it.height() > 0 }
    }

    private fun dp(v: Float) = v * context.resources.displayMetrics.density

    companion object {
        fun allowed(context: Context): Boolean = Settings.canDrawOverlays(context)
    }
}

/** Сама капсула: чёрная, как вырез камеры, слева шкала отдыха или пульс, справа время. */
@SuppressLint("ViewConstructor")
private class CapsuleView(context: Context, private val holeWidth: Int) : View(context) {
    var state: CapsuleState? = null
    var bpm: Int? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val font: Typeface = ResourcesCompat.getFont(context, R.font.sofia_semi) ?: Typeface.DEFAULT
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(font, Typeface.BOLD)
        textSize = dp(14f)
        color = IVORY
    }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        color = 0xFF38414A.toInt()
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        strokeCap = Paint.Cap.ROUND
        color = LIME
    }
    private val heart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF8370.toInt() }
    private val rect = RectF()
    private val path = Path()

    private val tick = object : Runnable {
        override fun run() {
            if (width > 0 && wanted() != width) requestLayout()
            invalidate()
            postDelayed(this, 500)
        }
    }

    init {
        contentDescription = t("Таймер тренировки KuwatUp. Нажмите, чтобы открыть")
    }

    private fun face(): CapsuleFace? = state?.let { CapsuleText.face(it, SystemClock.elapsedRealtime(), System.currentTimeMillis()) }

    /** Место под время справа: по самому длинному виду строки, чтобы капсула не дёргалась каждую секунду. */
    private fun rightWidth(f: CapsuleFace?): Float {
        text.textSize = dp(14f)
        val sample = when {
            f == null -> "0:00"
            f.text.length > 5 -> "0:00:00"
            f.text.length == 5 -> "00:00"
            else -> "0:00"
        }
        return maxOf(text.measureText(sample), text.measureText(f?.text.orEmpty()))
    }

    private fun leftWidth(): Float {
        var w = dp(14f)
        bpm?.let {
            text.textSize = dp(13f)
            w += dp(6f) + dp(13f) + text.measureText("$it".padStart(3, '0'))
        }
        return w
    }

    private fun wanted(): Int {
        val f = face()
        val side = dp(10f) + maxOf(leftWidth(), rightWidth(f)) + dp(6f)
        return (side * 2 + maxOf(holeWidth.toFloat(), dp(6f))).toInt()
    }

    /** Ширина: слева шкала и пульс, справа время, посередине — камера. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(wanted(), MeasureSpec.getSize(heightMeasureSpec).takeIf { it > 0 } ?: dp(30f).toInt())
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val face = face() ?: return
        val h = height.toFloat()
        val w = width.toFloat()
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, h / 2, h / 2, bg)
        val cy = h / 2
        val pad = dp(10f)

        // Слева: кольцо отдыха или точка состояния, рядом пульс.
        var x = pad
        val r = dp(7f)
        if (face.fraction != null) {
            canvas.drawCircle(x + r, cy, r, track)
            rect.set(x, cy - r, x + 2 * r, cy + r)
            canvas.drawArc(rect, -90f, 360f * face.fraction, false, arc)
        } else {
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (face.accent) LIME else if (face.dim) 0xFF98A2AC.toInt() else IVORY }
            canvas.drawCircle(x + r, cy, dp(4f), dot)
        }
        x += 2 * r + dp(6f)
        bpm?.let { b ->
            drawHeart(canvas, x + dp(5f), cy, dp(10f))
            x += dp(13f)
            text.color = IVORY
            text.textSize = dp(13f)
            canvas.drawText("$b", x, cy + textOffset(), text)
        }

        // Справа: время или «Пора».
        text.textSize = dp(14f)
        text.color = when {
            face.accent -> LIME
            face.dim -> 0xFFC6CED6.toInt()
            else -> IVORY
        }
        val tw = text.measureText(face.text)
        canvas.drawText(face.text, w - pad - tw, cy + textOffset(), text)
    }

    private fun textOffset(): Float {
        val fm = text.fontMetrics
        return -(fm.ascent + fm.descent) / 2
    }

    private fun drawHeart(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        val s = size / 2
        path.reset()
        path.moveTo(cx, cy + s * 0.8f)
        path.cubicTo(cx - s * 1.2f, cy - s * 0.1f, cx - s * 0.6f, cy - s * 1.0f, cx, cy - s * 0.35f)
        path.cubicTo(cx + s * 0.6f, cy - s * 1.0f, cx + s * 1.2f, cy - s * 0.1f, cx, cy + s * 0.8f)
        path.close()
        canvas.drawPath(path, heart)
    }

    companion object {
        const val IVORY = 0xFFFFFFFF.toInt()
        const val LIME = 0xFFC5F82A.toInt()
    }
}
