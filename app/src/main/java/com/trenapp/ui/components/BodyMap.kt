package com.trenapp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.trenapp.data.model.Muscle
import com.trenapp.domain.BodyGuide
import com.trenapp.domain.BodyModel
import com.trenapp.domain.BodyPainter
import com.trenapp.domain.BodySide
import com.trenapp.domain.MuscleWeek
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.SoftReference
import java.util.zip.GZIPInputStream

/** Модель тела из assets/body: свет (WebP) и номера мышц (байты в gzip). Откуда она взялась — tools/body/README.md. */
class BodyPictures(val front: BodySide, val back: BodySide) {
    /** Слева вид спереди, справа сзади. */
    val split: BodySide by lazy { BodyModel.split(front, back, SPLIT_GAP) }

    /** Где на такой фигуре лежат мышцы: по этим данным проводятся линии дайджеста. */
    val guide: BodyGuide by lazy { BodyGuide(split) }

    companion object {
        private const val SPLIT_GAP = 6

        // Карты нужны редко и весят мегабайты: при нехватке памяти система вправе их забрать.
        @Volatile private var kept = SoftReference<BodyPictures>(null)
        private val once = Mutex()

        /** Читает с диска, все карты одновременно; вторая просьба ждёт первую, а не читает заново. */
        suspend fun load(context: Context): BodyPictures = kept.get() ?: once.withLock {
            kept.get() ?: withContext(Dispatchers.Default) {
                val back = async { side(context, "back") }
                BodyPictures(side(context, "front"), back.await())
            }.also { kept = SoftReference(it) }
        }

        private suspend fun side(context: Context, name: String): BodySide = coroutineScope {
            val muscle = async { pixels(context, "${name}_muscle").first }
            val (skin, w, h) = pixels(context, "${name}_skin")
            val ids = context.assets.open("body/$name.ids").use { GZIPInputStream(it).readBytes() }
            BodySide(w, h, skin, muscle.await(), ids)
        }

        private fun pixels(context: Context, name: String): Triple<IntArray, Int, Int> {
            val options = BitmapFactory.Options().apply {
                inPremultiplied = false // каналы — это свет, а не цвет: умножать их на прозрачность нельзя
                inScaled = false
            }
            val bmp = context.assets.open("body/$name.webp").use { BitmapFactory.decodeStream(it, null, options) } ?: error("нет карты $name")
            val px = IntArray(bmp.width * bmp.height)
            bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            return Triple(px, bmp.width, bmp.height).also { bmp.recycle() }
        }
    }
}

/** Цвет мышцы при нагрузке 0, половина и полная. */
internal val muscleTones = listOf(Palette.MuscleLight, Palette.MuscleMid, Palette.MuscleFull).map { it.toArgb() }

/**
 * Раскрашенная сторона модели. Считает по точкам: вызывать не из главного потока.
 * @param strength нагрузка на мышцу от 0 (светло-розовая) до 1 (тёмно-красная); кого нет, тот не работал
 */
fun BodySide.painted(strength: Map<Muscle, Float>, selected: Muscle? = null): Bitmap {
    val pixels = BodyPainter.paint(this, strength, muscleTones, selected, Palette.Ivory.toArgb())
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).apply { setHasMipMap(true) }
}

/** Просвет между видом спереди и сзади в долях ширины фигуры. */
private const val GAP = 0.12f

/**
 * Карта мышц за неделю: вид спереди и сзади. Чем больше подходов получила мышца, тем она темнее и краснее.
 * @param onPick нажали на мышцу; null — мимо
 */
@Composable
fun BodyMap(load: Map<Muscle, Double>, selected: Muscle?, onPick: (Muscle?) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val body by produceState<BodyPictures?>(null) { value = BodyPictures.load(context) }
    val images by produceState<List<ImageBitmap>>(emptyList(), body, load, selected) {
        val b = body ?: return@produceState
        val strength = load.filterValues { it > 0 }.mapValues { MuscleWeek.fill(it.value) }
        value = withContext(Dispatchers.Default) { listOf(b.front, b.back).map { async { it.painted(strength, selected).asImageBitmap() } }.awaitAll() }
    }
    val pick by rememberUpdatedState(onPick)
    val worked = load.count { it.value > 0 }
    val field = ASPECT * (2 + GAP)
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(field)
            .semantics { contentDescription = "Карта мышц: нагрузку получили $worked из ${MuscleWeek.shown.size}" }
            .pointerInput(body) {
                val b = body ?: return@pointerInput
                detectTapGestures { o ->
                    val one = size.width / (2 + GAP)
                    val back = o.x > one * (1 + GAP / 2)
                    val side = if (back) b.back else b.front
                    val k = side.width / one
                    val x = (o.x - if (back) one * (1 + GAP) else 0f) * k
                    // Мелкие мышцы пальцем не поймать: берём ближайшую в пределах 10 dp.
                    pick(side.muscleAt(x.toInt(), (o.y * k).toInt(), (10 * density * k).toInt()))
                }
            },
    ) {
        val one = size.width / (2 + GAP)
        images.forEachIndexed { i, image -> body(image, i * one * (1 + GAP), 0f, one) }
    }
}

/** Ширина кадра к высоте. */
const val ASPECT = 600f / 1600f

/** Фигура шириной [width]; уменьшается с mip-уровнями, иначе волокна мышц рябят. */
fun DrawScope.body(image: ImageBitmap, left: Float, top: Float, width: Float, alpha: Float = 1f) = drawImage(
    image,
    dstOffset = IntOffset(left.toInt(), top.toInt()),
    dstSize = IntSize(width.toInt(), (width / ASPECT).toInt()),
    alpha = alpha,
    filterQuality = FilterQuality.Medium,
)
