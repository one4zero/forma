package com.trenapp.ui.screens.motivation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.trenapp.R
import com.trenapp.domain.BodyFigure
import com.trenapp.domain.MonthReport
import com.trenapp.domain.formatKg
import com.trenapp.ui.components.BodyPaths
import com.trenapp.ui.components.muscleColor
import com.trenapp.ui.plural
import com.trenapp.ui.theme.Palette
import java.time.format.TextStyle
import java.util.Locale

/** Карточка итогов месяца 1080 × 1350 (4:5): в ленту и в сообщения входит целиком. */
object MonthCardImage {
    const val W = 1080
    const val H = 1350
    private const val PAD = 72f
    private val ru = Locale.forLanguageTag("ru")

    fun draw(context: Context, r: MonthReport, showWeight: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val font = ResourcesCompat.getFont(context, R.font.nunito_variable) ?: Typeface.DEFAULT
        fun paint(size: Float, weight: Int, color: Color, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            fontVariationSettings = "'wght' $weight"
            textSize = size
            this.color = color.toArgb()
            textAlign = align
        }
        c.drawColor(Palette.Ground.toArgb())

        // Месяц и знак приложения.
        val month = r.month.month.getDisplayName(TextStyle.FULL_STANDALONE, ru).replaceFirstChar { it.uppercase() }
        c.drawText(month, PAD, 158f, paint(104f, 800, Palette.Ivory))
        c.drawText("${r.month.year}", PAD, 232f, paint(40f, 600, Palette.TextHint))
        val brand = paint(38f, 800, Palette.Ivory, Paint.Align.RIGHT)
        c.drawText("FORMA", W - PAD, 118f, brand)
        mark(c, W - PAD - brand.measureText("FORMA") - 44f, 105f, 21f)

        // Числа слева, фигура справа.
        val hours = r.minutes / 60.0
        val stats = listOf(
            "${r.workouts}" to plural(r.workouts, "тренировка", "тренировки", "тренировок"),
            (if (hours >= 10) "${Math.round(hours)}" else formatKg(Math.round(hours * 10) / 10.0)) to "ч в зале",
            (if (r.volume >= 1000) formatKg(Math.round(r.volume / 100) / 10.0) else "${r.volume.toInt()}") to (if (r.volume >= 1000) "т поднято" else "кг поднято"),
            "${r.sets}" to plural(r.sets, "подход", "подхода", "подходов"),
        )
        stats.forEachIndexed { i, (value, label) ->
            val y = 372f + i * 158f
            c.drawText(value, PAD, y, paint(96f, 800, Palette.Ivory))
            c.drawText(label, PAD, y + 44f, paint(34f, 600, Palette.TextSecondary))
        }
        figures(c, r, left = 420f, top = 292f, height = 620f)

        // Рекорды, а без них — питание. Не больше трёх строк, чтобы низ не был плотным.
        c.drawRect(RectF(PAD, 970f, W - PAD, 972f), Paint().apply { color = Palette.Divider.toArgb() })
        val rows = buildList {
            r.records.take(3).forEach { add(it.name to "${formatKg(it.before)} → ${formatKg(it.weight)} кг") }
            if (showWeight) r.weight?.let { (a, b) -> add("Вес тела" to "${formatKg(a)} → ${formatKg(b)} кг") }
            if (r.proteinDays > 0) add("Норма белка" to days(r.proteinDays))
            if (r.waterDays > 0) add("Норма воды" to days(r.waterDays))
        }.let { all -> if (showWeight && r.weight != null) (all.filter { it.first != "Вес тела" }.take(2) + all.first { it.first == "Вес тела" }) else all.take(3) }
        val title = if (r.records.isNotEmpty()) "Рекорды и нормы" else "Нормы месяца"
        if (rows.isEmpty()) {
            c.drawText("Мышцы: ${r.muscles.count { it.value > 0 }} из ${com.trenapp.domain.MuscleWeek.shown.size} получили нагрузку", PAD, 1060f, paint(38f, 600, Palette.TextSecondary))
        } else {
            c.drawText(title, PAD, 1040f, paint(38f, 700, Palette.TextHint))
            rows.forEachIndexed { i, (name, value) ->
                val y = 1114f + i * 72f
                val v = paint(42f, 800, Palette.Ivory, Paint.Align.RIGHT)
                c.drawText(value, W - PAD, y, v)
                val n = paint(42f, 600, Palette.TextSecondary)
                c.drawText(fit(name, n, W - PAD * 2 - v.measureText(value) - 32f), PAD, y, n)
            }
        }
        return bmp
    }

    private fun days(n: Int) = "$n ${plural(n, "день", "дня", "дней")}"

    /** Длинное название упражнения обрезается многоточием. */
    private fun fit(text: String, p: Paint, width: Float): String {
        if (p.measureText(text) <= width) return text
        var n = text.length
        while (n > 1 && p.measureText(text.take(n).trimEnd() + "…") > width) n--
        return text.take(n).trimEnd() + "…"
    }

    /** Знак FORMA: кольцо, часть которого лаймовая, и точка. */
    private fun mark(c: Canvas, cx: Float, cy: Float, radius: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = radius * 0.5f }
        val box = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        c.drawArc(box, 34f, 232f, false, p.apply { color = Palette.Ivory.toArgb() })
        c.drawArc(box, -86f, 112f, false, p.apply { color = Palette.Lime.toArgb() })
        c.drawCircle(cx, cy, radius * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.Ivory.toArgb() })
    }

    private fun figures(c: Canvas, r: MonthReport, left: Float, top: Float, height: Float) {
        val paths = BodyPaths()
        val k = height / BodyFigure.HEIGHT
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // За месяц подходов больше, чем за неделю: приводим к среднему за неделю.
        val weeks = r.month.lengthOfMonth() / 7.0
        listOf(paths.front, paths.back).forEachIndexed { i, parts ->
            listOf(false, true).forEach { mirror ->
                c.save()
                c.translate(left + i * (BodyFigure.WIDTH * k + 26f), top)
                c.scale(k, k)
                if (mirror) c.scale(-1f, 1f, 50f, 0f)
                c.drawPath(paths.silhouette.asAndroidPath(), p.apply { color = Palette.CardHigh.toArgb() })
                parts.forEach { (m, path) -> c.drawPath(path.asAndroidPath(), p.apply { color = muscleColor((r.muscles[m] ?: 0.0) / weeks).toArgb() }) }
                c.restore()
            }
        }
    }
}
