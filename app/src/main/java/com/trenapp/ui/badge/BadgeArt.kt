package com.trenapp.ui.badge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Слой эмалевого значка: постоянные числа для шейдера и три карты.
 * @param back где на обороте место под дату: центр x, y, ширина в долях карты, наклон; null — гравировки нет
 */
class BadgeLayer(
    val name: String,
    val metal: FloatArray,
    val thick: Float,
    val dome: Float,
    val pivot: FloatArray,
    val burst: FloatArray,
    val groove: Float,
    val reed: Float,
    val z: Float,
    val rot: Float,
    val glow: Float,
    val shade: FloatArray,
    val back: FloatArray?,
    /** Цвет эмали. */
    val enamel: Bitmap,
    /** Нормали и затенение. */
    val normal: Bitmap,
    /** Расстояния до краёв и гравировка. */
    val edge: Bitmap,
) {
    /** Те же три карты для шейдера. Живут вместе со слоем: общий список держал бы в памяти всё, что показывали. */
    internal val shaders = arrayOfNulls<BitmapShader>(3)
}

class BadgeArt(val id: String, val layers: List<BadgeLayer>, val size: Int) {
    val bytes: Int get() = layers.sumOf { it.enamel.byteCount + it.normal.byteCount + it.edge.byteCount }
}

/** Карты значков из assets/badges. Как они нарисованы — tools/badges/README.md. */
object BadgeStore {
    private const val DIR = "badges"
    private const val FULL = 512

    /** Вся витрина уменьшенных значков — около 38 МБ: при меньшем запасе они читались бы заново при каждой прокрутке. */
    private const val CACHE = 44 * 1024 * 1024

    @Volatile private var index: JSONObject? = null

    private val kept = object : LruCache<String, BadgeArt>(CACHE) {
        override fun sizeOf(key: String, value: BadgeArt) = value.bytes
    }

    /** Приложение свёрнуто, и телефону нужна память: прочитать карты заново недолго. */
    fun trim() = kept.evictAll()

    /** Готовая картинка: сразу, пока карты читаются, и насовсем — там, где живого металла не показать. */
    fun still(context: Context, id: String, locked: Boolean): Bitmap? =
        runCatching { context.assets.open("$DIR/$id/${if (locked) "closed" else "still"}.webp").use(BitmapFactory::decodeStream) }.getOrNull()

    /** @param small карты вдвое меньше: для сетки их хватает, а памяти уходит вчетверо меньше */
    suspend fun load(context: Context, id: String, small: Boolean): BadgeArt {
        val key = "$id $small"
        kept.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            val step = if (small) 2 else 1
            val all = index ?: JSONObject(context.assets.open("$DIR/badges.json").bufferedReader().use { it.readText() }).also { index = it }
            val list = all.getJSONObject(id).getJSONArray("layers")
            val layers = (0 until list.length()).map { i -> async { layer(context, id, list.getJSONObject(i), step) } }.awaitAll()
            BadgeArt(id, layers, FULL / step).also { kept.put(key, it) }
        }
    }

    private suspend fun layer(context: Context, id: String, o: JSONObject, step: Int): BadgeLayer = withContext(Dispatchers.Default) {
        val path = "$DIR/$id/${o.getString("name")}"
        val normal = async { planes(decode(context, "${path}_b.webp", step)) }
        val edge = async { planes(decode(context, "${path}_c.webp", step)) }
        BadgeLayer(
            name = o.getString("name"),
            metal = o.getJSONArray("metal").floats(),
            thick = o.getDouble("T").toFloat(),
            dome = o.getDouble("dome").toFloat(),
            pivot = o.getJSONArray("pivot").floats(),
            burst = o.getJSONArray("burst").floats(),
            groove = o.getDouble("groove").toFloat(),
            reed = o.getDouble("reed").toFloat(),
            z = o.getDouble("z").toFloat(),
            rot = o.getDouble("rot").toFloat(),
            glow = o.getDouble("glow").toFloat(),
            shade = o.getJSONArray("shade").floats(),
            back = o.optJSONArray("back")?.floats(),
            enamel = decode(context, "${path}_a.webp", step),
            normal = normal.await(),
            edge = edge.await(),
        )
    }

    private fun decode(context: Context, path: String, step: Int): Bitmap {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = step
        }
        return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: error("нет карты $path")
    }

    /** Три серые плоскости друг под другом складываются в красный, зелёный и синий каналы одной карты. */
    private fun planes(tall: Bitmap): Bitmap {
        val n = tall.width
        val px = IntArray(n * n * 3)
        tall.getPixels(px, 0, n, 0, 0, n, n * 3)
        tall.recycle()
        val size = n * n
        val out = IntArray(size) { i -> (255 shl 24) or ((px[i] and 255) shl 16) or ((px[i + size] and 255) shl 8) or (px[i + size * 2] and 255) }
        return Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888)
    }

    private fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }
}
