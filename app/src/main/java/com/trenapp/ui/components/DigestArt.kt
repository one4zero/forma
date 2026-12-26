package com.trenapp.ui.components

import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.LocaleList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.trenapp.R
import com.trenapp.domain.BodyGuide
import com.trenapp.domain.DigestLabel
import com.trenapp.domain.DigestLayout
import com.trenapp.domain.DigestPlan
import com.trenapp.domain.DigestText
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.theme.Shades
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Тонкий технический шрифт дайджеста и картинок, которыми делятся. */
fun thinFace(context: Context): Typeface = ResourcesCompat.getFont(context, R.font.sofia_sans) ?: Typeface.DEFAULT

/** Без языка этот шрифт рисует кириллицу по-болгарски: «д» и «г» выглядят чужими. */
private val russian = LocaleList(I18n.locale)

fun thinPaint(face: Typeface, size: Float, weight: Int, color: Color = Color.White, align: Paint.Align = Paint.Align.LEFT) =
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = face
        fontVariationSettings = "'wght' $weight"
        textSize = size
        textLocales = russian
        this.color = color.toArgb()
        textAlign = align
    }

/** Фигура одной тренировки, готовая к показу. Размеры поля в dp. */
class DigestPicture(
    val plan: DigestPlan,
    val guide: BodyGuide,
    val width: Float,
    /** От макушки до стоп. */
    val height: Float,
    val painted: Bitmap,
    /** Та же фигура до тренировки: с неё начинается анимация. */
    val plain: Bitmap?,
)

/**
 * Рисует фигуру «спереди | сзади» и линии с процентами к главным мышцам. Один рисунок и для экрана, и для картинки.
 *
 * @param px точек изображения в одном dp
 * @param shades цвета подписей и линий
 * @param ground на чём стоит фигура: этим цветом обведены линии
 * @param sp размер шрифта в dp: на экране зависит от настроек телефона, на картинке — нет
 */
class DigestArt(face: Typeface, private val px: Float, private val shades: Shades, ground: Color, sp: (Float) -> Float) {
    private val text: DigestText
    private val number = thinPaint(face, sp(19f) * px, 300, shades.Ivory)
    private val sign = thinPaint(face, sp(13f) * px, 350, shades.TextSecondary)
    private val name = thinPaint(face, sp(12.5f) * px, 400, shades.TextSecondary)
    private val caption = thinPaint(face, sp(12f) * px, 400, shades.TextHint)
    private val digits = Rect().also { number.getTextBounds("0", 0, 1, it) }.height()

    private val under = stroke(2.6f, ground, 0.42f)
    private val line = stroke(0.7f, shades.Ivory, 0.75f)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shades.Ivory.toArgb() }
    private val rim = stroke(1f, ground, 1f)
    private val picture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    init {
        text = DigestText(
            number = sp(19f),
            name = sp(12.5f),
            numberWidth = { (number.measureText("$it") + sign.measureText("%")) / px + SIGN_GAP },
            nameWidth = { name.measureText(it) / px },
        )
    }

    /** Место под стопами для слов «спереди» и «сзади», dp. */
    val captionHeight: Float = 6 + sp(12f) * 1.25f

    /** Красит и раскладывает подписи: одновременно и не в главном потоке. */
    suspend fun prepare(body: BodyPictures, digest: WorkoutDigest, width: Float, height: Float, animated: Boolean) = withContext(Dispatchers.Default) {
        val painted = async { body.split.painted(digest.strength) }
        val plain = if (animated) async { body.split.painted(emptyMap()) } else null
        DigestPicture(plan(digest, body.guide, width, height), body.guide, width, height, painted.await(), plain?.await())
    }

    /** Высота строки «ещё 4 мышцы» и её ширина, dp: по ней нажимают. */
    fun restSize(p: DigestPlan): Pair<Float, Float> = maxOf(text.nameWidth(restName(p)), text.numberWidth(p.restPercent)) to text.height(1)

    /** Раскладывает подписи вокруг фигуры, какой бы стороной она ни стояла. */
    fun plan(digest: WorkoutDigest, guide: BodyGuide, width: Float, height: Float): DigestPlan = DigestLayout.plan(digest, guide, width, height, text)

    /** @param t ход анимации от 0 до 1: луч идёт сверху вниз, за ним проступают мышцы и вытягиваются линии */
    fun draw(c: Canvas, p: DigestPicture, left: Float, top: Float, t: Float = 1f, captions: Boolean = true) {
        c.save()
        c.translate(left, top)
        body(c, p, t)
        val late = ((t - SCAN) / (1 - SCAN)).coerceIn(0f, 1f)
        p.plan.labels.forEach { l -> label(c, p.width, l, ((t - SCAN * reached(l.line.last().y / p.height)) / LABEL).coerceIn(0f, 1f)) }
        rest(c, p.plan, p.width, late)
        if (captions) {
            val y = (p.height + 6) * px - caption.fontMetrics.ascent
            caption.alpha = (255 * late).toInt()
            c.drawText(t("спереди"), (p.width / 2 - 9) * px - caption.measureText(t("спереди")), y, caption)
            c.drawText(t("сзади"), (p.width / 2 + 9) * px, y, caption)
        }
        c.restore()
    }

    /** Одни подписи, без фигуры. @param t от 0 до 1: линии вытягиваются по очереди, верхняя первой */
    fun labels(c: Canvas, plan: DigestPlan, width: Float, height: Float, t: Float) {
        plan.labels.forEach { l -> label(c, width, l, ((t - 0.4f * l.line.last().y / height) / 0.6f).coerceIn(0f, 1f)) }
        rest(c, plan, width, ((t - 0.6f) / 0.4f).coerceIn(0f, 1f))
    }

    private fun rest(c: Canvas, plan: DigestPlan, width: Float, alpha: Float) {
        if (plan.rest.isNotEmpty()) words(c, true, width, plan.restTop, "${plan.restPercent}", listOf(restName(plan)), alpha, alpha, shades.TextHint)
    }

    private fun body(c: Canvas, p: DigestPicture, t: Float) {
        val g = p.guide
        val k = p.height * px / (g.bottom - g.top + 1)
        val axis = p.width * px / 2
        val box = RectF(axis - g.axis * k, -g.top * k, axis + g.axis * k, (g.height - g.top) * k)
        if (t >= 1f || p.plain == null) {
            c.drawBitmap(p.painted, null, box, picture)
            return
        }
        picture.alpha = (255 * (t / 0.08f).coerceAtMost(1f)).toInt()
        c.drawBitmap(p.plain, null, box, picture)
        picture.alpha = 255
        val u = t / SCAN
        val y = swept(u.coerceAtMost(1f)) * p.height * px
        val soft = 26 * px
        // Проступившая часть заканчивается мягко, прямо под лучом; после прохода край уезжает за стопы.
        val edge = y + soft * ((u - 1) / 0.12f).coerceIn(0f, 1f)
        val layer = c.saveLayer(box, null)
        c.drawBitmap(p.painted, null, box, picture)
        c.drawRect(box, band(edge - soft, edge, 0xFFFFFFFF.toInt(), 0x00FFFFFF, PorterDuff.Mode.DST_IN))
        c.restoreToCount(layer)
        val glow = (1 - (u - 1) / 0.1f).coerceIn(0f, 1f)
        if (glow > 0) {
            val row = (y / k).toInt() + g.top
            val a = g.reach(0, row - 2, row + 2) * k
            val b = g.reach(1, row - 2, row + 2) * k
            if (a > 0 && b > 0) c.drawRect(axis - a, y - 0.5f * px, axis + b, y + 0.5f * px, Paint().apply {
                val on = Color.White.copy(alpha = 0.75f * glow).toArgb()
                val off = Color.White.copy(alpha = 0f).toArgb()
                shader = LinearGradient(axis - a, 0f, axis + b, 0f, intArrayOf(off, on, on, off), floatArrayOf(0f, 0.2f, 0.8f, 1f), Shader.TileMode.CLAMP)
            })
        }
    }

    private fun band(from: Float, to: Float, a: Int, b: Int, mode: PorterDuff.Mode) = Paint().apply {
        shader = LinearGradient(0f, from, 0f, to, a, b, Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(mode)
    }

    private fun label(c: Canvas, width: Float, l: DigestLabel, t: Float) {
        if (t <= 0f) return
        // Линия растёт от мышцы к числу.
        val points = l.line.asReversed()
        val total = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
        var left = total * out(t / 0.55f)
        val path = Path().apply { moveTo(points[0].x * px, points[0].y * px) }
        for ((a, b) in points.zipWithNext()) {
            val long = hypot(b.x - a.x, b.y - a.y)
            val f = if (long == 0f) 1f else (left / long).coerceIn(0f, 1f)
            path.lineTo((a.x + (b.x - a.x) * f) * px, (a.y + (b.y - a.y) * f) * px)
            left -= long
            if (left <= 0) break
        }
        c.drawPath(path, under)
        c.drawPath(path, line)
        val r = 2 * px * out(t / 0.2f)
        c.drawCircle(points[0].x * px, points[0].y * px, r + 0.5f * px, rim)
        c.drawCircle(points[0].x * px, points[0].y * px, r, dot)
        val count = (l.percent * out((t - 0.35f) / 0.65f)).roundToInt()
        words(c, l.left, width, l.top, "$count", l.name, ((t - 0.35f) / 0.3f).coerceIn(0f, 1f), ((t - 0.5f) / 0.35f).coerceIn(0f, 1f), null)
    }

    /** Число и название под ним, прижатые к своему краю поля; [top] — верх числа. */
    private fun words(c: Canvas, left: Boolean, width: Float, top: Float, count: String, lines: List<String>, first: Float, second: Float, color: Color?) {
        if (first <= 0f) return
        val y = (top + text.number * 0.5f) * px + digits / 2f
        fun Paint.show(s: String, x: Float, y: Float, own: Color, alpha: Float) {
            this.color = (color ?: own).copy(alpha = alpha).toArgb()
            c.drawText(s, x, y, this)
        }
        val signWide = sign.measureText("%")
        val wide = number.measureText(count)
        val from = if (left) 0f else width * px - signWide - SIGN_GAP * px - wide
        // По-турецки знак стоит перед числом; место под подпись то же.
        val ahead = I18n.lang == Lang.TR
        number.show(count, if (ahead) from + signWide + SIGN_GAP * px else from, y, shades.Ivory, first)
        sign.show("%", if (ahead) from else from + wide + SIGN_GAP * px, y, shades.TextSecondary, first)
        val m = name.fontMetrics
        lines.forEachIndexed { i, s ->
            val mid = (top + text.number + 2 + text.lineHeight * (i + 0.5f)) * px
            name.show(s, if (left) 0f else width * px - name.measureText(s), mid - (m.ascent + m.descent) / 2, shades.TextSecondary, second)
        }
    }

    private fun stroke(width: Float, color: Color, alpha: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width * px
        strokeJoin = Paint.Join.ROUND
        this.color = color.copy(alpha = alpha).toArgb()
    }

    companion object {
        private const val SIGN_GAP = 1.2f
        /** Доля анимации, за которую луч проходит фигуру, и сколько длится одна подпись. */
        private const val SCAN = 0.68f
        private const val LABEL = 0.32f

        fun restName(p: DigestPlan): String =
            p.rest.singleOrNull()?.first?.title ?: t("ещё {0} {1}", p.rest.size, plural(p.rest.size, "мышца", "мышцы", "мышц"))

        /** Где луч в момент [u] и когда он доходит до высоты [s]: разгон и торможение плавные. */
        private fun swept(u: Float) = ((1 - cos(PI * u)) / 2).toFloat()
        private fun reached(s: Float) = (acos(1 - 2.0 * s.coerceIn(0f, 1f)) / PI).toFloat()
        private fun out(t: Float): Float = 1 - (1 - t.coerceIn(0f, 1f)).let { it * it * it }
    }
}
