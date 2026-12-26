package com.trenapp.ui.components

import com.trenapp.i18n.t
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.trenapp.ui.theme.Shades

/**
 * Холст картинки, которой делятся: общие для всех картинок фон, шрифт, знак приложения и подпись о модели тела.
 * @param shades цвета темы, которая стоит в приложении: картинка выглядит так же, как экран
 */
class ShareSheet(context: Context, val format: ShareFormat, val shades: Shades) {
    val w = format.width
    val h = format.height
    private val night = shades.dark

    /** Лист: графитовый или белый. */
    val ground: Color = if (night) shades.Ground else Color.White
    val bitmap: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { drawColor(ground.toArgb()) }
    val face: Typeface = thinFace(context)

    /** Верх и низ места, где можно ставить текст: в сторис края закрывают кнопки. */
    val top: Float = maxOf(format.safe.toFloat(), 56f)
    val bottom: Float = h - maxOf(format.safe.toFloat(), 40f)

    fun paint(size: Float, weight: Int, color: Color = shades.Ivory, align: Paint.Align = Paint.Align.LEFT) = thinPaint(face, size, weight, color, align)

    /** @param y линия шрифта; @return ширина строки */
    fun text(s: String, x: Float, y: Float, size: Float, weight: Int, color: Color = shades.Ivory, align: Paint.Align = Paint.Align.LEFT): Float {
        val p = paint(size, weight, color, align)
        canvas.drawText(s, x, y, p)
        return p.measureText(s)
    }

    fun measure(s: String, size: Float, weight: Int): Float = paint(size, weight).measureText(s)

    /** Заголовок не шире [width]: длинный становится мельче, а совсем длинный обрезается. */
    fun shrunk(s: String, x: Float, y: Float, size: Float, weight: Int, width: Float, color: Color = shades.Ivory) =
        fitted(s, x, y, (size * width / measure(s, size, weight)).coerceIn(size * 0.6f, size), weight, width, color)

    /** Строка не шире [width]: длинная обрезается многоточием. @return ширина того, что вышло */
    fun fitted(s: String, x: Float, y: Float, size: Float, weight: Int, width: Float, color: Color = shades.Ivory): Float {
        val p = paint(size, weight, color)
        var n = s.length
        while (n > 1 && p.measureText(cut(s, n)) > width) n--
        canvas.drawText(cut(s, n), x, y, p)
        return p.measureText(cut(s, n))
    }

    /**
     * Свои слова человека: не больше [lines] строк. Длинный текст сначала мельчает, а что и тогда не вошло,
     * заменяет многоточие. @param y верх текста; @return его низ
     */
    fun words(s: String, x: Float, y: Float, width: Float, lines: Int): Float {
        val text = s.trim().replace(Regex("\\s*\\n\\s*"), "\n")
        fun lay(size: Float, max: Int = Int.MAX_VALUE): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(paint(size, 400)), width.toInt())
                .setLineSpacing(0f, 1.05f).setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).build()
        val layout = WORDS.firstNotNullOfOrNull { size -> lay(size).takeIf { it.lineCount <= lines } } ?: lay(WORDS.last(), lines)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun cut(s: String, n: Int) = if (n == s.length) s else s.take(n).trimEnd() + "…"

    fun line(from: Float, to: Float, y: Float) = canvas.drawRect(RectF(from, y - 1f, to, y + 1f), Paint().apply { color = (if (night) shades.Divider else shades.CardHighest).toArgb() })

    /** Знак и имя приложения, прижатые к правому краю [right]; [y] — середина строки. @return ширина */
    fun brand(right: Float, y: Float): Float {
        val name = paint(34f, 600, shades.Ivory, Paint.Align.RIGHT)
        canvas.drawText(NAME, right, y + 12f, name)
        val radius = 18f
        val cx = right - name.measureText(NAME) - 38f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = radius * 0.5f }
        val box = RectF(cx - radius, y - radius, cx + radius, y + radius)
        canvas.drawArc(box, 34f, 232f, false, ring.apply { color = shades.Ivory.toArgb() })
        canvas.drawArc(box, -86f, 112f, false, ring.apply { color = shades.LimeFill.toArgb() })
        canvas.drawCircle(cx, y, radius * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shades.Ivory.toArgb() })
        return right - cx + radius
    }

    /** «14 → 16 кг»: стрелка нарисована под толщину букв, в шрифте её нет. @return ширина всей записи */
    fun change(before: String, after: String, right: Float, y: Float, size: Float): Float {
        val now = text(after, right, y, size, 500, align = Paint.Align.RIGHT)
        val long = size * 0.8f
        val head = size * 0.17f
        val end = right - now - size * 0.32f
        val mid = y - size * 0.34f
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.055f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = shades.TextHint.toArgb()
        }
        canvas.drawLine(end - long, mid, end, mid, stroke)
        canvas.drawPath(Path().apply { moveTo(end - head, mid - head); lineTo(end, mid); lineTo(end - head, mid + head) }, stroke)
        val was = text(before, end - long - size * 0.32f, y, size, 400, shades.TextHint, Paint.Align.RIGHT)
        return right - (end - long - size * 0.32f - was)
    }

    /**
     * Кто сделал модель тела: лицензия требует подпись на самой картинке. В сторис она стоит уже под границей
     * [bottom]: там ничего важного, зато фигуре остаётся больше места. Одна мелкая строка: видна, но не спорит
     * с результатом. @return где кончается место над ней
     */
    fun credit(x: Float): Float {
        val below = format.safe > 0
        text(CREDIT, x, if (below) bottom + 36f else bottom, 14f, 400, shades.TextHint.copy(alpha = if (night) 0.75f else 0.9f))
        return if (below) bottom else bottom - 14f - 24f
    }

    private companion object {
        const val NAME = "KuwatUp"
        val CREDIT: String get() = t("Фигура: Écorché, BodyParts3D © DBCLS, Z-Anatomy, с изменениями. CC BY-SA 4.0, github.com/Charleeh/ecorche")

        /** Размеры букв для своих слов: берём самый крупный, который помещается. */
        val WORDS = listOf(42f, 37f, 33f)
    }
}
