package com.trenapp.ui.screens.workout

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.components.BodyPictures
import com.trenapp.ui.components.DigestArt
import com.trenapp.ui.components.ShareFormat
import com.trenapp.ui.components.SharePart
import com.trenapp.ui.components.ShareSheet
import com.trenapp.ui.theme.Shades

/** Дайджест тренировки картинкой: сторис, публикация или квадрат. */
object DigestCardImage {
    private const val PAD = 64f

    /** @param k точек в dp фигуры и подписей; @param rows сколько строк под числами; @param words сколько строк своих слов */
    private class Look(val k: Float, val title: Float, val rows: Int, val row: Float, val words: Int)

    private fun look(f: ShareFormat) = when (f) {
        ShareFormat.STORY -> Look(k = 2.75f, title = 84f, rows = 3, row = 66f, words = 4)
        ShareFormat.POST -> Look(k = 2.5f, title = 74f, rows = 2, row = 62f, words = 3)
        ShareFormat.SQUARE -> Look(k = 2.3f, title = 62f, rows = 0, row = 0f, words = 2)
    }

    /** Сколько строк с рекордами и сравнением помещается на картинку такого формата. */
    fun rows(format: ShareFormat): Int = look(format).rows

    /** @param words свои слова человека; пусто — их нет */
    suspend fun draw(
        context: Context,
        r: WorkoutResult,
        digest: WorkoutDigest,
        format: ShareFormat,
        shades: Shades,
        hidden: Set<SharePart>,
        words: String,
    ): Bitmap {
        val s = ShareSheet(context, format, shades)
        val look = look(format)
        val right = s.w - PAD
        val top = s.top + look.title * 0.8f
        val brand = s.brand(right, top - look.title * 0.24f)
        val beside = right - brand - PAD - 48f
        val heading = DigestFacts.heading(r.session.ruTitle, formatDate(r.session.startedAt), hidden)
        // Низ того, что уже стоит сверху: сначала это знак приложения.
        var y = top - look.title * 0.24f + 18f
        if (heading.head != null) {
            s.shrunk(heading.head, PAD, top, look.title, 300, beside)
            y = top
            val size = look.title * 0.45f
            val date = heading.date?.let { if (heading.name == null) it else ", $it" }.orEmpty()
            // Не помещается — короче становится название, дата остаётся целой.
            val name = heading.name?.let { s.fitted(it, PAD, top + look.title * 0.66f, size, 400, right - PAD - s.measure(date, size, 400), shades.TextHint) } ?: 0f
            s.text(date, PAD + name, top + look.title * 0.66f, size, 400, shades.TextHint)
            if (heading.name != null || heading.date != null) y = top + look.title * 0.66f
        } else if (heading.date != null) {
            s.shrunk(heading.date, PAD, top, look.title * 0.6f, 300, beside, shades.TextSecondary)
            y = top
        }
        if (words.isNotBlank()) y = s.words(words, PAD, y + 28f, right - PAD, look.words)

        // Снизу вверх: подпись о модели, строки, числа. Всё, что осталось, — фигуре.
        val rows = DigestFacts.picked(r, hidden, look.rows)
        val rowsTop = s.credit(PAD) - rows.size * look.row
        rows.forEachIndexed { i, (name, value) ->
            val base = rowsTop + (i + 1) * look.row - look.row * 0.32f
            s.line(PAD, right, rowsTop + i * look.row)
            val wide = s.text(value, right, base, 38f, 500, align = Paint.Align.RIGHT)
            s.fitted(name, PAD, base, 38f, 400, right - PAD - wide - 32f, shades.TextSecondary)
        }
        val statsY = rowsTop - if (rows.isEmpty()) 24f else 34f
        val stats = DigestFacts.stats(r)
        stats.forEachIndexed { i, (value, unit) ->
            val wide = s.measure(value, 60f, 300) + 14f + s.measure(unit, 36f, 400)
            val x = when (i) {
                0 -> PAD
                stats.lastIndex -> right - wide
                else -> (s.w - wide) / 2
            }
            val n = s.text(value, x, statsY, 60f, 300)
            s.text(unit, x + n + 14f, statsY, 36f, 400, shades.TextSecondary)
        }

        val from = y + 20f
        val to = statsY - 60f - 34f
        val art = DigestArt(s.face, look.k, shades, s.ground) { it }
        val picture = art.prepare(BodyPictures.load(context), digest, (right - PAD) / look.k, (to - from) / look.k, animated = false)
        art.draw(s.canvas, picture, PAD, from, captions = false)
        return s.bitmap
    }
}
