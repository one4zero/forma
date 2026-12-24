package com.trenapp.ui.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.os.Handler
import android.os.Looper
import com.trenapp.data.model.Muscle
import com.trenapp.domain.BodyModel
import com.trenapp.domain.BodyPainter
import com.trenapp.domain.BodySide
import com.trenapp.ui.components.muscleTones
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CompletableFuture
import java.util.zip.GZIPInputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Живая фигура: половина тела и её отражение; свет и цвет считает шейдер. Как сделаны данные — tools/body/README.md.
 * Чтение с диска начинается сразу, в фоне: к появлению экрана почти всё готово.
 *
 * @param onReady данные загружены, фигуру можно показывать; вызывается в главном потоке
 */
class BodyScene(private val context: Context, strength: Map<Muscle, Float>, private val onReady: () -> Unit) : GlScene {
    /**
     * @param yaw поворот в градусах: 0 — лицом, 180 — спиной; рост угла уводит обращённую к нам сторону влево
     * @param scan 0 — ещё не тренировался, 1 — все мышцы проступили; между ними сверху вниз идёт кольцо света
     */
    data class Pose(val yaw: Float, val scan: Float)

    @Volatile var pose = Pose(0f, 0f)
    /** Какую долю высоты поля занимает фигура от макушки до пяток. */
    @Volatile var fit = 0.9f

    /** Между какими строками стоит фигура на снимке из [seen]. */
    val rows: IntRange get() = ((SEEN_HEIGHT * (1 - fit) / 2).roundToInt()).let { it..SEEN_HEIGHT - 1 - it }

    private val tones = BodyPainter.tones(strength, muscleTones)
    private var reading: CompletableFuture<Parts>? = CompletableFuture.supplyAsync(::read)
    @Volatile private var visible: Array<FloatArray> = emptyArray()

    // Дальше — только поток OpenGL.
    private var body = 0
    private var finder = 0
    private var vertices = 0
    private var indices = 0
    private var maps = IntArray(0)
    private var shot = IntArray(3)
    private var scale = FloatArray(3)
    private var offset = FloatArray(3)

    private class Parts(val mesh: ByteBuffer, val vertexCount: Int, val indexCount: Int, val scale: FloatArray, val offset: FloatArray, val maps: List<Layer>, val visible: Array<FloatArray>, val vertex: String, val fragment: String)
    /** Карта развёртки и под каким именем её ждёт шейдер. */
    private class Layer(val uniform: String, val width: Int, val height: Int, val pixels: ByteBuffer, val bytesPerPixel: Int)

    private fun read(): Parts {
        fun text(name: String) = context.assets.open("$DIR/$name").bufferedReader().use { it.readText() }
        fun raw(name: String) = context.assets.open("$DIR/$name").use { GZIPInputStream(it, 1 shl 16).readBytes() }
        val info = JSONObject(text("body.json"))
        val atlas = info.getJSONObject("atlas")
        val w = atlas.getInt("width")
        val h = atlas.getInt("height")
        val ids = CompletableFuture.supplyAsync { Layer("uIds", w, h, direct(raw("ids.bin")), 1) }
        val normal = CompletableFuture.supplyAsync { picture("uNormalMap", "normal.webp") }
        val detail = CompletableFuture.supplyAsync { picture("uDetail", "detail.webp") }
        val mesh = ByteBuffer.wrap(raw("mesh.bin")).order(ByteOrder.LITTLE_ENDIAN)
        check(mesh.getInt(0) == MAGIC && mesh.getInt(4) == 1) { "не та сетка" }
        val table = info.getJSONArray("visible")
        return Parts(
            mesh, mesh.getInt(8), mesh.getInt(12),
            FloatArray(3) { mesh.getFloat(16 + it * 4) }, FloatArray(3) { mesh.getFloat(28 + it * 4) },
            listOf(normal.join(), detail.join(), ids.join()),
            Array(table.length()) { i -> table.getJSONArray(i).let { row -> FloatArray(row.length()) { row.getDouble(it).toFloat() } } },
            text("body.vert"), text("body.frag"),
        )
    }

    private fun picture(uniform: String, name: String): Layer {
        val options = BitmapFactory.Options().apply {
            inPremultiplied = false // каналы — это направление и свет, а не цвет
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = context.assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, options) } ?: error("нет карты $name")
        val bytes = ByteBuffer.allocateDirect(bmp.byteCount).order(ByteOrder.nativeOrder())
        bmp.copyPixelsToBuffer(bytes)
        bytes.rewind()
        return Layer(uniform, bmp.width, bmp.height, bytes, 4).also { bmp.recycle() }
    }

    override fun create() {
        val p = (reading ?: CompletableFuture.supplyAsync(::read)).join()
        reading = null
        visible = p.visible
        scale = p.scale
        offset = p.offset
        indices = p.indexCount
        body = program(p.vertex, p.fragment)
        finder = program(p.vertex, FINDER)

        val names = IntArray(2)
        GLES30.glGenBuffers(2, names, 0)
        val size = p.vertexCount * STRIDE
        val array = IntArray(1).also { GLES30.glGenVertexArrays(1, it, 0) }
        vertices = array[0]
        GLES30.glBindVertexArray(vertices)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, names[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, size, direct(p.mesh, HEADER, size), GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, names[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices * 2, direct(p.mesh, HEADER + size, indices * 2), GLES30.GL_STATIC_DRAW)
        fun attribute(place: Int, n: Int, type: Int, at: Int) {
            GLES30.glEnableVertexAttribArray(place)
            GLES30.glVertexAttribPointer(place, n, type, true, STRIDE, at)
        }
        attribute(POSITION, 3, GLES30.GL_SHORT, 0)
        attribute(SKIN, 2, GLES30.GL_UNSIGNED_BYTE, 6)
        attribute(NORMAL, 3, GLES30.GL_BYTE, 8)
        attribute(UV, 2, GLES30.GL_UNSIGNED_SHORT, 12)
        GLES30.glBindVertexArray(0)

        maps = IntArray(p.maps.size).also { GLES30.glGenTextures(it.size, it, 0) }
        p.maps.forEachIndexed { i, m ->
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + i)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, maps[i])
            GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
            val number = m.bytesPerPixel == 1
            if (number) GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R8UI, m.width, m.height, 0, GLES30.GL_RED_INTEGER, GLES30.GL_UNSIGNED_BYTE, m.pixels)
            else GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, m.width, m.height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, m.pixels)
            if (!number) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, if (number) GLES30.GL_NEAREST else GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, if (number) GLES30.GL_NEAREST else GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }
        for (program in intArrayOf(body, finder)) {
            GLES30.glUseProgram(program)
            p.maps.forEachIndexed { i, m -> GLES30.glUniform1i(at(program, m.uniform), i) }
        }
        shot = IntArray(3)
        check(GLES30.glGetError() == GLES30.GL_NO_ERROR) { "OpenGL не принял данные фигуры" }
        Handler(Looper.getMainLooper()).post(onReady)
    }

    override fun draw(width: Int, height: Int) {
        val (yaw, scan) = pose
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glUseProgram(body)
        GLES30.glUniform4fv(at(body, "uTone"), tones.size / 4, tones, 0)
        GLES30.glUniform1f(at(body, "uReveal"), TOP - scan * (TOP - BOTTOM))
        GLES30.glUniform1f(at(body, "uRing"), (scan / 0.06f).coerceIn(0f, 1f) * ((1 - scan) / 0.08f).coerceIn(0f, 1f))
        halves(body, yaw, width, height)
    }

    /** Что видно под этим углом: где на снимке тело и какие мышцы. По нему расставляются подписи. */
    fun seen(yaw: Float): BodySide {
        if (shot[0] == 0) openShot()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shot[0])
        GLES30.glUseProgram(finder)
        halves(finder, yaw, SEEN_WIDTH, SEEN_HEIGHT)
        val n = SEEN_WIDTH * SEEN_HEIGHT
        val pixels = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder())
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, 0, SEEN_WIDTH, SEEN_HEIGHT, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        val skin = IntArray(n)
        val ids = ByteArray(n)
        for (y in 0 until SEEN_HEIGHT) for (x in 0 until SEEN_WIDTH) {
            // OpenGL отдаёт строки снизу вверх.
            val from = ((SEEN_HEIGHT - 1 - y) * SEEN_WIDTH + x) * 4
            val i = y * SEEN_WIDTH + x
            ids[i] = pixels.get(from)
            skin[i] = (pixels.get(from + 3).toInt() and 255) shl 24
        }
        return BodySide(SEEN_WIDTH, SEEN_HEIGHT, skin, skin, ids)
    }

    /**
     * Какой стороной встать: где видно больше работы. Вполоборота тело объёмнее, поэтому при равном счёте лучше так.
     * @param weights доля нагрузки каждой мышцы
     */
    fun bestYaw(weights: Map<Muscle, Float>): Float {
        val table = visible
        if (table.isEmpty()) return 0f
        val step = 360f / table.size
        return table.indices.maxBy { i ->
            val yaw = i * step
            val turned = minOf(yaw, 360 - yaw).let { minOf(it, 180 - it) }
            val shape = when {
                turned > 60 -> 0.8f
                abs(turned - 30) < 8 -> 1.08f
                else -> 1f
            }
            // Свет слева: этим боком к зрителю тело рисуется рельефнее.
            val side = if (yaw in 1f..179f) 1.01f else 1f
            weights.entries.sumOf { (m, w) -> (w * table[i][BodyModel.ORDER.indexOf(m)]).toDouble() } * shape * side
        }.let { i -> (i * step).let { if (it > 180) it - 360 else it } }
    }

    private fun halves(program: Int, yaw: Float, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClearDepthf(1f)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUniform3fv(at(program, "uPosScale"), 1, scale, 0)
        GLES30.glUniform3fv(at(program, "uPosShift"), 1, offset, 0)
        GLES30.glUniform1f(at(program, "uYaw"), (yaw * PI / 180).toFloat())
        GLES30.glUniform4f(at(program, "uCam"), DISTANCE, 2 * fit / TALL, TALL / 2, width.toFloat() / height)
        maps.forEachIndexed { i, t ->
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + i)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t)
        }
        GLES30.glBindVertexArray(vertices)
        for (mirror in intArrayOf(1, -1)) {
            GLES30.glUniform1f(at(program, "uMirror"), mirror.toFloat())
            // У отражения треугольники обходятся в другую сторону.
            GLES30.glFrontFace(if (mirror > 0) GLES30.GL_CCW else GLES30.GL_CW)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, indices, GLES30.GL_UNSIGNED_SHORT, 0)
        }
        GLES30.glBindVertexArray(0)
    }

    private fun openShot() {
        GLES30.glGenFramebuffers(1, shot, 0)
        GLES30.glGenRenderbuffers(2, shot, 1)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shot[0])
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, shot[1])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_RGBA8, SEEN_WIDTH, SEEN_HEIGHT)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, shot[1])
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, shot[2])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, SEEN_WIDTH, SEEN_HEIGHT)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, shot[2])
        val state = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        check(state == GLES30.GL_FRAMEBUFFER_COMPLETE) { "снимок фигуры: $state" }
    }

    private fun at(program: Int, name: String): Int = GLES30.glGetUniformLocation(program, name)

    private fun program(vertex: String, fragment: String): Int {
        val p = GLES30.glCreateProgram()
        val made = listOf(GLES30.GL_VERTEX_SHADER to vertex, GLES30.GL_FRAGMENT_SHADER to fragment).map { (type, text) ->
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, text)
            GLES30.glCompileShader(s)
            val ok = IntArray(1).also { GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, it, 0) }
            check(ok[0] != 0) { "шейдер фигуры: ${GLES30.glGetShaderInfoLog(s)}" }
            GLES30.glAttachShader(p, s)
            s
        }
        GLES30.glLinkProgram(p)
        made.forEach(GLES30::glDeleteShader)
        val ok = IntArray(1).also { GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, it, 0) }
        check(ok[0] != 0) { "программа фигуры: ${GLES30.glGetProgramInfoLog(p)}" }
        return p
    }

    companion object {
        /** Запас поля сверху и снизу, dp: ближние к зрителю стопы опускаются ниже пяток. */
        const val MARGIN = 14

        private const val DIR = "body/live"
        private const val MAGIC = 0x44334246
        private const val HEADER = 40
        private const val STRIDE = 16
        // Места атрибутов записаны в body.vert: сетка описана один раз для обеих программ.
        private const val POSITION = 0
        private const val SKIN = 1
        private const val NORMAL = 2
        private const val UV = 3
        /** Рост фигуры и расстояние до камеры, м. */
        private const val TALL = 1.76f
        private const val DISTANCE = 6f
        /** Откуда и докуда идёт кольцо света: чуть выше макушки и ниже стоп. */
        private const val TOP = 1.84f
        private const val BOTTOM = -0.1f
        private const val SEEN_WIDTH = 512
        private const val SEEN_HEIGHT = 800

        /** Вместо цвета пишет номер мышцы; у сухожилия, где краски почти нет, — ноль. */
        private const val FINDER = """#version 300 es
precision highp float;
precision highp usampler2D;
uniform usampler2D uIds;
uniform sampler2D uDetail;
in vec2 vUv;
out vec4 color;
void main() {
    ivec2 size = textureSize(uIds, 0);
    float id = float(texelFetch(uIds, clamp(ivec2(vUv * vec2(size)), ivec2(0), size - 1), 0).r);
    color = vec4(texture(uDetail, vUv).b > 0.7 ? id / 255.0 : 0.0, 0.0, 0.0, 1.0);
}
"""

        private fun direct(b: ByteArray): ByteBuffer = ByteBuffer.allocateDirect(b.size).order(ByteOrder.nativeOrder()).put(b).apply { rewind() }

        private fun direct(b: ByteBuffer, from: Int, size: Int): ByteBuffer {
            val part = b.duplicate().apply { position(from); limit(from + size) }
            return ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).put(part).apply { rewind() }
        }
    }
}
