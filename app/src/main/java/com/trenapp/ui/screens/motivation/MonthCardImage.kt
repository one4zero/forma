package com.trenapp.ui.screens.motivation

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.i18n.uncap
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.trenapp.domain.MonthReport
import com.trenapp.domain.MuscleWeek
import com.trenapp.domain.formatKg
import com.trenapp.ui.components.ASPECT
import com.trenapp.ui.components.BodyPictures
import com.trenapp.ui.components.ShareFormat
import com.trenapp.ui.components.SharePart
import com.trenapp.ui.components.ShareSheet
import com.trenapp.ui.components.painted
import com.trenapp.ui.theme.Shades
import java.time.format.TextStyle
import java.util.Locale

/** Итоги месяца картинкой: сторис, публикация или квадрат. */
object MonthCardImage {
    private const val PAD = 72f
    private val ru get() = I18n.locale

    /** @param words свои слова человека; пусто — их нет */
    suspend fun draw(context: Context, r: MonthReport, format: ShareFormat, shades: Shades, hidden: Set<SharePart>, words: String): Bitmap {
        val s = ShareSheet(context, format, shades)
        val month = r.month.month.getDisplayName(TextStyle.FULL_STANDALONE, ru).cap()
        val square = format == ShareFormat.SQUARE
        val top = s.top + if (square) 84f else 100f
        val under = if (square) 52f else 66f
        s.brand(s.w - PAD, top - if (square) 26f else 34f)
        // Низ того, что уже стоит сверху: сначала это знак приложения.
        var y = top - 8f
        if (SharePart.MONTH !in hidden) {
            s.text(month, PAD, top, if (square) 80f else 100f, 300)
            s.text("${r.month.year}", PAD, top + under, if (square) 34f else 38f, 400, shades.TextHint)
            y = top + under
        }
        if (words.isNotBlank()) y = s.words(words, PAD, y + 28f, s.w - PAD * 2, if (square) 2 else if (format == ShareFormat.POST) 3 else 4)

        val rows = rows(r, hidden).take(if (format == ShareFormat.POST) 3 else 2)
        val rowStep = if (square) 60f else 70f
        val size = if (square) 34f else 38f
        // Снизу вверх: подпись о модели, строки, черта; всё, что осталось, — фигуре и числам.
        val rowsTop = s.credit(PAD) - rows.size * rowStep
        rows.forEachIndexed { i, row ->
            val base = rowsTop + (i + 1) * rowStep - 20f
            s.line(PAD, s.w - PAD, base - rowStep + 20f)
            val v = if (row.before == null) s.text(row.value, s.w - PAD, base, size, 500, align = Paint.Align.RIGHT) else s.change(row.before, row.value, s.w - PAD, base, size)
            s.fitted(row.name, PAD, base, size, 400, s.w - PAD * 2 - v - 32f, shades.TextSecondary)
        }

        val from = y + if (square) 32f else 44f
        val to = rowsTop - 24f
        val stats = stats(r)
        if (format == ShareFormat.STORY) {
            // Фигура во всю ширину, числа строкой под ней.
            val line = to - 84f
            figures(context, s.canvas, r, 0f, s.w.toFloat(), from - 24f, line - 74f - from + 24f)
            stats.forEachIndexed { i, (value, label) ->
                val x = PAD + (s.w - PAD * 2) * (i * 2 + 1) / (stats.size * 2)
                s.text(value, x, line + 28f, 66f, 300, align = Paint.Align.CENTER)
                s.text(label, x, line + 70f, 28f, 400, shades.TextSecondary, Paint.Align.CENTER)
            }
        } else {
            val step = (to - from) / stats.size
            stats.forEachIndexed { i, (value, label) ->
                val base = from + step * i + step * 0.5f
                s.text(value, PAD, base, if (square) 72f else 88f, 300)
                s.text(label, PAD, base + if (square) 36f else 42f, if (square) 27f else 31f, 400, shades.TextSecondary)
            }
            figures(context, s.canvas, r, 390f, s.w - PAD + 20f, from - 40f, to - from + 40f)
        }
        return s.bitmap
    }

    private fun stats(r: MonthReport): List<Pair<String, String>> {
        val hours = r.minutes / 60.0
        return listOf(
            "${r.workouts}" to plural(r.workouts, "тренировка", "тренировки", "тренировок"),
            (if (hours >= 10) "${Math.round(hours)}" else formatKg(Math.round(hours * 10) / 10.0)) to t("ч тренировок"),
            (if (r.volume >= 1000) formatKg(Math.round(r.volume / 100) / 10.0) else "${r.volume.toInt()}") to (if (r.volume >= 1000) t("т поднято") else t("кг поднято")),
            "${r.sets}" to plural(r.sets, "подход", "подхода", "подходов"),
        )
    }

    private class Row(val name: String, val value: String, val before: String? = null)

    /** Рекорды, а без них — питание. Вес, если его показать попросили, всегда помещается. */
    private fun rows(r: MonthReport, hidden: Set<SharePart>): List<Row> = buildList {
        if (SharePart.WEIGHT !in hidden) r.weight?.let { (a, b) -> add(Row(t("Вес тела"), t("{0} кг", formatKg(b)), formatKg(a))) }
        if (SharePart.RECORDS !in hidden) r.records.take(3).forEach { add(Row(t("Рекорд, {0}", it.name.uncap()), t("{0} кг", formatKg(it.weight)), formatKg(it.before))) }
        if (r.proteinDays > 0) add(Row(t("Норма белка"), days(r.proteinDays)))
        if (r.waterDays > 0) add(Row(t("Норма воды"), days(r.waterDays)))
        if (isEmpty()) {
            val n = r.muscles.count { it.value > 0 }
            add(Row(t("Нагрузку получили"), t("{0} {1} из {2}", n, plural(n, "мышца", "мышцы", "мышц"), MuscleWeek.shown.size)))
        }
    }

    private fun days(n: Int) = "$n ${plural(n, "день", "дня", "дней")}"

    private suspend fun figures(context: Context, c: Canvas, r: MonthReport, left: Float, right: Float, top: Float, height: Float) {
        val body = BodyPictures.load(context)
        // За месяц подходов больше, чем за неделю: приводим к среднему за неделю.
        val weeks = r.month.lengthOfMonth() / 7.0
        val strength = r.muscles.filterValues { it > 0 }.mapValues { MuscleWeek.fill(it.value / weeks) }
        val h = minOf(height, (right - left) / 2.12f / ASPECT)
        val width = h * ASPECT
        val gap = minOf((right - left - width * 2) / 3, width * 0.3f)
        val x0 = (left + right - width * 2 - gap) / 2
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        listOf(body.front, body.back).forEachIndexed { i, side ->
            val x = x0 + i * (width + gap)
            c.drawBitmap(side.painted(strength), null, RectF(x, top, x + width, top + h), p)
        }
    }
}
