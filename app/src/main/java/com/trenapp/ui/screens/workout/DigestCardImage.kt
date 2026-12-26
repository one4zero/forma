package com.trenapp.ui.screens.workout

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.components.BodyPictures
import com.trenapp.ui.components.DigestArt
import com.trenapp.ui.components.ShareFormat
import com.trenapp.ui.components.ShareSheet
import com.trenapp.ui.theme.Shades

/** Дайджест тренировки картинкой: сторис, публикация или квадрат. */
object DigestCardImage {
    private const val PAD = 64f

    /** @param k точек в dp фигуры и подписей; @param rows сколько строк под числами */
    private class Look(val k: Float, val title: Float, val rows: Int, val row: Float)

    private fun look(f: ShareFormat) = when (f) {
        ShareFormat.STORY -> Look(k = 2.75f, title = 84f, rows = 2, row = 66f)
        ShareFormat.POST -> Look(k = 2.5f, title = 74f, rows = 1, row = 62f)
        ShareFormat.SQUARE -> Look(k = 2.3f, title = 62f, rows = 0, row = 0f)
    }

    suspend fun draw(context: Context, r: WorkoutResult, digest: WorkoutDigest, format: ShareFormat, shades: Shades): Bitmap {
        val s = ShareSheet(context, format, shades)
        val look = look(format)
        val right = s.w - PAD
        val top = s.top + look.title * 0.8f
        val brand = s.brand(right, top - look.title * 0.24f)
        s.shrunk(r.session.title, PAD, top, look.title, 300, right - brand - PAD - 48f)
        s.text(formatDate(r.session.startedAt), PAD, top + look.title * 0.66f, look.title * 0.45f, 400, shades.TextHint)

        // Снизу вверх: подпись о модели, строки, числа. Всё, что осталось, — фигуре.
        // Рекорд рассказывает о тренировке больше, чем разница с прошлой: он первый, если строка одна.
        val rows = DigestFacts.rows(r).sortedBy { !it.first.startsWith("Рекорд") }.take(look.rows)
        val rowsTop = s.credit(PAD) - rows.size * look.row
        rows.forEachIndexed { i, (name, value) ->
            val y = rowsTop + (i + 1) * look.row - look.row * 0.32f
            s.line(PAD, right, rowsTop + i * look.row)
            val wide = s.text(value, right, y, 38f, 500, align = Paint.Align.RIGHT)
            s.fitted(name, PAD, y, 38f, 400, right - PAD - wide - 32f, shades.TextSecondary)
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

        val from = top + look.title * 0.66f + 20f
        val to = statsY - 60f - 34f
        val art = DigestArt(s.face, look.k, shades, s.ground) { it }
        val picture = art.prepare(BodyPictures.load(context), digest, (right - PAD) / look.k, (to - from) / look.k, animated = false)
        art.draw(s.canvas, picture, PAD, from, captions = false)
        return s.bitmap
    }
}
