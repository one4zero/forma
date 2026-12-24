package com.trenapp.domain

import com.trenapp.data.model.Muscle
import kotlin.math.abs
import kotlin.math.pow

/**
 * Одна сторона модели тела, посчитанная заранее (tools/body). В каждой точке лежит свет, а не цвет:
 * красит приложение, поэтому картинка одна на все тренировки и недели.
 */
class BodySide(
    val width: Int,
    val height: Int,
    /** Кожа, ARGB: A — край фигуры, R — свет, B — контровой свет. */
    val skin: IntArray,
    /** Мышцы под ней, ARGB: R — свет, G — затенение в складках, B — блик, A — светлая кромка. */
    val muscle: IntArray,
    /** Младшие 5 бит — номер мышцы в [BodyModel.ORDER] плюс один (0 — не мышца), старшие 3 — плотность: к сухожилию она сходит на нет. */
    val ids: ByteArray,
) {
    init {
        val n = width * height
        require(skin.size == n && muscle.size == n && ids.size == n) { "карты разного размера" }
    }

    fun idAt(i: Int): Int = ids[i].toInt() and 31

    /** Мышца в точке, а если промахнулись — ближайшая не дальше [reach] точек. */
    fun muscleAt(x: Int, y: Int, reach: Int = 0): Muscle? {
        var best = Int.MAX_VALUE
        var found = 0
        for (yy in maxOf(0, y - reach)..minOf(height - 1, y + reach)) {
            for (xx in maxOf(0, x - reach)..minOf(width - 1, x + reach)) {
                val id = idAt(yy * width + xx)
                val d = (xx - x) * (xx - x) + (yy - y) * (yy - y)
                if (id > 0 && d < best && d <= reach * reach) {
                    best = d
                    found = id
                }
            }
        }
        return if (found > 0) BodyModel.ORDER[found - 1] else null
    }
}

object BodyModel {
    /** Порядок номеров на картах. Менять только вместе с картами. */
    val ORDER = listOf(
        Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.BICEPS, Muscle.TRICEPS,
        Muscle.FOREARMS, Muscle.ABS, Muscle.OBLIQUES, Muscle.TRAPS, Muscle.UPPER_BACK, Muscle.LATS, Muscle.LOWER_BACK,
        Muscle.GLUTES, Muscle.ABDUCTORS, Muscle.QUADS, Muscle.ADDUCTORS, Muscle.HAMSTRINGS, Muscle.CALVES,
    )

    /** Фигура, у которой левая половина показана спереди, а правая — сзади; между ними просвет в [gap] точек. */
    fun split(front: BodySide, back: BodySide, gap: Int): BodySide {
        require(front.width == back.width && front.height == back.height) { "стороны разного размера" }
        val w = front.width
        val middle = w / 2
        val n = w * front.height
        val skin = IntArray(n)
        val muscle = IntArray(n)
        val ids = ByteArray(n)
        for (y in 0 until front.height) {
            for (x in 0 until w) {
                val twice = abs(x * 2 + 1 - middle * 2)
                if (twice < gap) continue
                val i = y * w + x
                val from = if (x < middle) front else back
                skin[i] = from.skin[i]
                muscle[i] = from.muscle[i]
                ids[i] = from.ids[i]
            }
        }
        return BodySide(w, front.height, skin, muscle, ids)
    }
}

/**
 * Красит модель: не работавшее тело — гладкий тёмный манекен, работавшие мышцы — живые, цветом по нагрузке.
 * Считает в линейном свете. Формулы те же, что в tools/body/flat/paint.py: там их и подбирают.
 */
object BodyPainter {
    private const val GAMMA = 2.2
    private const val GAIN = 1.12f
    /** Верх шкалы карт: свет мышцы и контровой свет записаны не до единицы. */
    private const val LIGHT_TOP = 1.5
    private const val RIM_TOP = 0.15

    private fun lin(c: Int) = FloatArray(3) { ((c shr (16 - it * 8) and 255) / 255.0).pow(GAMMA).toFloat() }
    private fun byteTable(f: (Double) -> Double) = FloatArray(256) { f(it / 255.0).toFloat() }

    private val toSrgb = ByteArray(4097) { ((it / 4096.0).pow(1 / GAMMA) * 255 + 0.5).toInt().toByte() }
    private val skinDark = lin(0x1A1613)
    private val skinLight = lin(0x4D443A)
    private val rimTone = lin(0x8F7F70)
    private val glossTone = lin(0xFFE6DE)
    private val edgeTone = lin(0xE9A79B)

    private val rim = byteTable { it * it * RIM_TOP }
    private val light = byteTable { (it * LIGHT_TOP).pow(1.18) * GAIN }
    private val shadeR = byteTable { it.pow(0.82) }
    private val shadeG = byteTable { it.pow(1.16) }
    private val shadeB = byteTable { it.pow(1.12) }
    private val glossWide = byteTable { it * it * 0.016 }
    private val glossTight = byteTable { it.pow(8) }
    private val edge = byteTable { it * it * 0.045 }

    /**
     * @param strength насколько нагружена мышца, 0..1; кого здесь нет, тот не работал
     * @param tones цвет мышцы (RGB) при нагрузке 0, 0,5 и 1
     * @param selected обвести эту мышцу цветом [outline]
     */
    fun paint(side: BodySide, strength: Map<Muscle, Float>, tones: List<Int>, selected: Muscle? = null, outline: Int = 0): IntArray {
        val stops = tones.map(::lin)
        val n = BodyModel.ORDER.size + 1
        val hotId = BooleanArray(n)
        val red = FloatArray(n)
        // Тень уходит в тёплый тёмно-красный, а не в чёрный: чем темнее место, тем насыщеннее цвет.
        val green = Array(n) { FloatArray(0) }
        val blue = Array(n) { FloatArray(0) }
        val tight = FloatArray(n)
        for (id in 1 until n) {
            val s = strength[BodyModel.ORDER[id - 1]]?.takeIf { it > 0 }?.coerceAtMost(1f) ?: continue
            val c = tone(stops, s)
            hotId[id] = true
            red[id] = c[0]
            tight[id] = 0.022f + 0.075f * s
            val more = 0.55 + 0.35 * (1 - 2 * s).coerceAtLeast(0f)
            fun table(k: Int) = FloatArray(256) { i ->
                val lit = i / 255.0 * LIGHT_TOP
                val r0 = maxOf(c[0], 1e-4f).toDouble()
                (r0 * (c[k] / r0).pow(1 + more * (1.05 - lit).coerceIn(0.0, 1.0))).toFloat()
            }
            green[id] = table(1)
            blue[id] = table(2)
        }

        val w = side.width
        val h = side.height
        val size = w * h
        // Где работавшая мышца: 255 — вся точка, к сухожилию меньше.
        val hot = ByteArray(size) { i ->
            val b = side.ids[i].toInt()
            if (hotId[b and 31]) ((b shr 5 and 7) * 255 / 7).toByte() else 0
        }
        val soft = hot.copyOf().also { blur(it, w, h, 1, 1) }
        val ring = selected?.let { ring(side, BodyModel.ORDER.indexOf(it) + 1) }

        val out = IntArray(size)
        for (i in 0 until size) {
            val s = side.skin[i]
            val a = s ushr 24
            if (a == 0) continue
            val l = (s shr 16 and 255) / 255f
            val rm = rim[s and 255]
            var r = 0f
            var g = 0f
            var b = 0f
            val part = (soft[i].toInt() and 255) / 255f
            if (part < 1f) {
                fun skin(k: Int) = skinDark[k] + (skinLight[k] - skinDark[k]) * l + rm * rimTone[k]
                r = skin(0)
                g = skin(1)
                b = skin(2)
            }
            if (part > 0f) {
                val id = side.idAt(i).takeIf { hotId[it] } ?: neighbour(side, hotId, i, w, h)
                if (id > 0) {
                    val m = side.muscle[i]
                    val li = m shr 16 and 255
                    val ao = m shr 8 and 255
                    val gloss = m and 255
                    val lit = li * ao / 255
                    val shadow = (1f - li / 255f * LIGHT_TOP.toFloat() * 1.6f).coerceAtLeast(0f)
                    val shine = (glossTight[gloss] * tight[id] + glossWide[gloss]) * (ao / 255f)
                    val e = edge[m ushr 24]
                    val lt = light[li]
                    val cr = red[id] * lt * shadeR[ao] * (1f + 0.06f * shadow) + shine * glossTone[0] + e * edgeTone[0]
                    val cg = green[id][lit] * lt * shadeG[ao] * (1f - 0.18f * shadow) + shine * glossTone[1] + e * edgeTone[1]
                    val cb = blue[id][lit] * lt * shadeB[ao] * (1f - 0.14f * shadow) + shine * glossTone[2] + e * edgeTone[2]
                    r += (cr - r) * part
                    g += (cg - g) * part
                    b += (cb - b) * part
                }
            }
            var color = (srgb(r) shl 16) or (srgb(g) shl 8) or srgb(b)
            if (ring != null && ring[i].toInt() != 0) color = mix(color, outline, ring[i].toInt() and 255)
            out[i] = (a shl 24) or color
        }
        return out
    }

    /** Цвета мышц в линейном свете для живой фигуры: по порядку номеров, четвёртое число — нагрузка, −1 — не работала. */
    fun tones(strength: Map<Muscle, Float>, tones: List<Int>): FloatArray {
        val stops = tones.map(::lin)
        val out = FloatArray((BodyModel.ORDER.size + 1) * 4)
        for (id in 0..BodyModel.ORDER.size) {
            val s = if (id == 0) null else strength[BodyModel.ORDER[id - 1]]?.takeIf { it > 0 }?.coerceAtMost(1f)
            if (s != null) tone(stops, s).copyInto(out, id * 4)
            out[id * 4 + 3] = s ?: -1f
        }
        return out
    }

    /** Светлая мышца приглушена: иначе едва нагруженная бросается в глаза сильнее главной. */
    private fun tone(stops: List<FloatArray>, s: Float): FloatArray {
        val dim = 0.6f + 0.4f * minOf(1f, s / 0.6f)
        val (from, to, f) = if (s < 0.5f) Triple(stops[0], stops[1], s * 2) else Triple(stops[1], stops[2], s * 2 - 1)
        return FloatArray(3) { (from[it] + (to[it] - from[it]) * f) * dim }
    }

    private fun srgb(v: Float): Int = toSrgb[(v * 4096f).toInt().coerceIn(0, 4096)].toInt() and 255

    private fun mix(a: Int, b: Int, t: Int): Int {
        fun c(s: Int) = ((a shr s and 255) * (255 - t) + (b shr s and 255) * t) / 255
        return (c(16) shl 16) or (c(8) shl 8) or c(0)
    }

    /** На мягком краю цвет берётся у соседней работавшей мышцы. */
    private fun neighbour(s: BodySide, hot: BooleanArray, i: Int, w: Int, h: Int): Int {
        val x = i % w
        val y = i / w
        for (yy in maxOf(0, y - 1)..minOf(h - 1, y + 1)) for (xx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
            val id = s.idAt(yy * w + xx)
            if (hot[id]) return id
        }
        return 0
    }

    /** Ровная обводка по краю мышцы: там, где размытая маска проходит через середину. */
    private fun ring(s: BodySide, id: Int): ByteArray {
        val m = ByteArray(s.ids.size) { if (s.idAt(it) == id) -1 else 0 }
        blur(m, s.width, s.height, 2, 2)
        for (i in m.indices) {
            val v = (m[i].toInt() and 255) / 255f
            if (v == 0f || v == 1f) m[i] = 0 else m[i] = (((1f - abs(v - 0.5f) * 2f - 0.3f) * 3f).coerceIn(0f, 1f) * 255).toInt().toByte()
        }
        return m
    }

    /** Размытие по квадрату со стороной 2[radius]+1, [times] раз подряд: три раза почти не отличить от гауссова. */
    private fun blur(a: ByteArray, w: Int, h: Int, radius: Int, times: Int) {
        val line = IntArray(maxOf(w, h))
        val side = radius * 2 + 1
        fun pass(start: Int, step: Int, count: Int) {
            var any = 0
            for (k in 0 until count) {
                line[k] = a[start + k * step].toInt() and 255
                any = any or line[k]
            }
            if (any == 0) return
            var sum = 0
            for (k in 0 until minOf(radius, count)) sum += line[k]
            for (k in 0 until count) {
                if (k + radius < count) sum += line[k + radius]
                if (k - radius - 1 >= 0) sum -= line[k - radius - 1]
                a[start + k * step] = ((sum + side / 2) / side).toByte()
            }
        }
        repeat(times) {
            for (y in 0 until h) pass(y * w, 1, w)
            for (x in 0 until w) pass(x, w, h)
        }
    }
}
