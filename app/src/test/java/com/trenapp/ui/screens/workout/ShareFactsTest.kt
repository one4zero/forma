package com.trenapp.ui.screens.workout

import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.ui.components.SharePart
import com.trenapp.ui.components.shareWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Что попадает на картинку, которой делятся, и что с неё можно убрать. */
class ShareFactsTest {
    private val date = "24 декабря, четверг"

    private fun heading(title: String, vararg hidden: SharePart) = DigestFacts.heading(title, date, hidden.toSet()).let { listOf(it.head, it.name, it.date) }

    @Test
    fun `заголовок понятен чужому человеку`() {
        assertEquals(listOf("Тренировка", "Верх Б", date), heading("Верх Б"))
        assertEquals("слово не повторяется", listOf("Свободная тренировка", null, date), heading("Свободная тренировка"))
        assertEquals("пустое название", listOf("Тренировка", null, date), heading(""))
    }

    @Test
    fun `заголовок и дата скрываются отдельно`() {
        assertEquals(listOf(null, null, date), heading("Верх Б", SharePart.TITLE))
        assertEquals(listOf("Тренировка", "Верх Б", null), heading("Верх Б", SharePart.DATE))
        assertEquals(listOf(null, null, null), heading("Верх Б", SharePart.TITLE, SharePart.DATE))
    }

    @Test
    fun `сравнение скрывается, а на квадрате строк нет совсем`() {
        val r = WorkoutResult(WorkoutSessionEntity(ruTitle = "Верх Б", startedAt = 0), emptyList(), volumeBefore = 500.0)
        assertEquals(listOf("К прошлой такой же" to "−500 кг"), DigestFacts.picked(r, emptySet(), 2))
        assertTrue(DigestFacts.picked(r, setOf(SharePart.COMPARE), 2).isEmpty())
        assertTrue(DigestFacts.picked(r, emptySet(), 0).isEmpty())
    }

    @Test
    fun `рекорды и сравнение делят место`() {
        val records = listOf("Рекорд, жим" to "60 кг", "Рекорд, тяга" to "80 кг", "Рекорд, присед" to "100 кг")
        val compare = "К прошлой такой же" to "+100 кг"
        assertEquals(records.take(2) + compare, DigestFacts.fit(records, compare, 3))
        assertEquals(listOf(records[0], compare), DigestFacts.fit(records, compare, 2))
        assertEquals(records, DigestFacts.fit(records, null, 3))
        assertEquals(listOf(compare), DigestFacts.fit(emptyList(), compare, 1))
        assertTrue(DigestFacts.fit(records, compare, 0).isEmpty())
    }

    @Test
    fun `своих слов не больше, чем помещается, и эмодзи не рвётся`() {
        assertEquals("Легко", shareWords("Легко"))
        assertEquals(200, shareWords("а".repeat(500)).length)
        val edge = "а".repeat(199) + "\uD83D\uDCAA"
        assertEquals("а".repeat(199), shareWords(edge))
    }

    @Test
    fun `незнакомое скрытое из новой версии пропускаем`() {
        assertEquals(setOf(SharePart.RECORDS), SharePart.of(setOf("RECORDS", "МУЗЫКА")))
        assertNull(SharePart.of(emptySet()).firstOrNull())
    }
}
