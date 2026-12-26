package com.trenapp.ui.gl

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.util.Log
import android.view.TextureView
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** Что рисовать. Все вызовы идут в потоке OpenGL, контекст уже включён. */
interface GlScene {
    /** Контекст новый: собрать шейдеры, загрузить карты. Вызывается снова, если система отобрала контекст. */
    fun create()

    fun draw(width: Int, height: Int)
}

/**
 * Сцена OpenGL ES 3.0 в TextureView: свой поток, прозрачный фон, сглаженные края.
 * Рисует, только когда попросили через [invalidate]: в покое не тратит ни процессор, ни батарею.
 *
 * @param onFail сцену показать нельзя (нет OpenGL ES 3.0, сбой драйвера); вызывается один раз, в главном потоке
 */
class GlStage(private val scene: GlScene, private val onFail: () -> Unit) : TextureView.SurfaceTextureListener {
    private val thread = HandlerThread("forma-gl", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val gl = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    private val asked = AtomicBoolean(false)

    // Дальше — только поток OpenGL.
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var texture: SurfaceTexture? = null
    private var width = 0
    private var height = 0
    private var restarts = 0
    private var dead = false

    /** Нарисовать кадр. Несколько просьб подряд — один кадр, с самым свежим состоянием сцены. */
    fun invalidate() {
        if (asked.compareAndSet(false, true)) gl.post { asked.set(false); frame() }
    }

    /** Спросить сцену в её потоке, с включённым контекстом: например, что видно под этим углом. null — сцены уже нет. */
    suspend fun <T> ask(work: () -> T): T? = suspendCancellableCoroutine { answer ->
        val posted = gl.post {
            var result: T? = null
            if (!dead && surface != EGL14.EGL_NO_SURFACE) guard { result = work() }
            answer.resume(result)
        }
        if (!posted) answer.resume(null)
    }

    /** Больше не нужна: поток и память OpenGL освобождаются. */
    fun close() {
        gl.post {
            dead = true
            closeSurface()
            closeContext()
        }
        thread.quitSafely()
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        gl.post { guard { open(st, w, h); frame() } }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
        gl.post {
            width = w
            height = h
            frame()
        }
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        // Поток мог ещё рисовать: поверхность отпускает он сам, поэтому false.
        val posted = gl.post {
            closeSurface()
            st.release()
        }
        return !posted
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit

    private fun frame() {
        if (dead || surface == EGL14.EGL_NO_SURFACE || width <= 0 || height <= 0) return
        guard {
            scene.draw(width, height)
            if (!EGL14.eglSwapBuffers(display, surface)) {
                val error = EGL14.eglGetError()
                // Поверхность уже убрали — ждём новую. Потерян контекст — собираем всё заново, но не бесконечно.
                val gone = error == EGL14.EGL_BAD_SURFACE || error == EGL14.EGL_BAD_NATIVE_WINDOW
                if (error == EGL14.EGL_CONTEXT_LOST && restarts++ < 3) restart() else check(gone) { "eglSwapBuffers: $error" }
            }
        }
    }

    private fun restart() {
        val st = texture ?: return
        closeSurface()
        closeContext()
        open(st, width, height)
        invalidate()
    }

    private inline fun guard(work: () -> Unit) {
        try {
            work()
        } catch (e: RuntimeException) {
            fail(e)
        } catch (e: OutOfMemoryError) {
            fail(e)
        }
    }

    private fun fail(e: Throwable) {
        if (dead) return
        Log.w("KuwatUp", "3D не показать", e)
        dead = true
        closeSurface()
        closeContext()
        main.post(onFail)
    }

    private fun open(st: SurfaceTexture, w: Int, h: Int) {
        if (dead) return
        width = w
        height = h
        texture = st
        val fresh = context == EGL14.EGL_NO_CONTEXT
        if (fresh) openContext()
        closeSurface()
        surface = EGL14.eglCreateWindowSurface(display, config, st, intArrayOf(EGL14.EGL_NONE), 0)
        check(surface != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface: ${EGL14.eglGetError()}" }
        texture = st
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent: ${EGL14.eglGetError()}" }
        if (fresh) scene.create()
    }

    private fun openContext() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "нет дисплея EGL" }
        val v = IntArray(2)
        check(EGL14.eglInitialize(display, v, 0, v, 1)) { "eglInitialize: ${EGL14.eglGetError()}" }
        config = listOf(4, 2, 0).firstNotNullOfOrNull(::choose) ?: error("нет конфигурации OpenGL ES 3.0")
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext: ${EGL14.eglGetError()}" }
    }

    /** Ровно по 8 бит на канал с прозрачностью; [samples] — сглаживание краёв. */
    private fun choose(samples: Int): EGLConfig? {
        val want = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples,
            EGL14.EGL_NONE,
        )
        val found = arrayOfNulls<EGLConfig>(32)
        val n = IntArray(1)
        if (!EGL14.eglChooseConfig(display, want, 0, found, 0, found.size, n, 0)) return null
        fun size(c: EGLConfig, what: Int) = IntArray(1).also { EGL14.eglGetConfigAttrib(display, c, what, it, 0) }[0]
        return found.take(n[0]).filterNotNull().firstOrNull { size(it, EGL14.EGL_RED_SIZE) == 8 && size(it, EGL14.EGL_ALPHA_SIZE) == 8 }
    }

    private fun closeSurface() {
        if (surface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
        }
        surface = EGL14.EGL_NO_SURFACE
        texture = null
    }

    private fun closeContext() {
        if (context != EGL14.EGL_NO_CONTEXT) {
            // Память карт и сеток принадлежит контексту и уходит вместе с ним.
            EGL14.eglDestroyContext(display, context)
        }
        if (display != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglReleaseThread()
            EGL14.eglTerminate(display)
        }
        context = EGL14.EGL_NO_CONTEXT
        display = EGL14.EGL_NO_DISPLAY
        config = null
    }
}
