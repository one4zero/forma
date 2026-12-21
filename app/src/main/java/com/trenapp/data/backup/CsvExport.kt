package com.trenapp.data.backup

import android.app.Application
import android.net.Uri
import com.trenapp.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Выгрузка всех тренировок в CSV: одна строка — один подход.
 * Разделитель «;» и запятая в дробях: так файл сразу открывается в Excel и Google Таблицах
 * с русскими настройками. BOM в начале — чтобы Excel понял кодировку UTF-8.
 */
class CsvExport(private val app: Application, private val db: AppDatabase) {
    private val date = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val time = DateTimeFormatter.ofPattern("HH:mm")

    /** Возвращает число строк или текст ошибки. */
    suspend fun exportWorkouts(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rows = db.workoutDao().exportRows()
            val zone = ZoneId.systemDefault()
            val header = listOf(
                "Дата", "Начало", "Тренировка", "Длительность, мин", "Пауза, мин", "Упражнение", "Подход",
                "Вес, кг", "Повторы", "Время, сек", "Скорость, км/ч", "Наклон, %", "Уровень", "Дистанция, км",
                "Отдых после, сек", "Объём, кг", "Пульс средний", "Пульс макс.", "Как прошло", "Разгрузка", "Пост",
            )
            val out = StringBuilder("\uFEFF")
            out.append(header.joinToString(";")).append("\r\n")
            val setNumbers = HashMap<Pair<Long, Int>, Int>()
            rows.forEach { r ->
                val setNo = setNumbers.merge(r.sessionId to r.exerciseOrder, 1, Int::plus) ?: 1
                val start = Instant.ofEpochMilli(r.startedAt).atZone(zone)
                val duration = r.finishedAt?.let { ((it - r.startedAt - r.pausedMs).coerceAtLeast(0) / 60_000).toString() }.orEmpty()
                val cells = listOf(
                    start.format(date),
                    start.format(time),
                    r.title,
                    duration,
                    (r.pausedMs / 60_000).toString(),
                    r.exerciseName ?: r.exerciseId,
                    setNo.toString(),
                    num(r.weight),
                    if (r.reps > 0) r.reps.toString() else "",
                    if (r.durationSec > 0) r.durationSec.toString() else "",
                    num(r.speedKmh),
                    num(r.incline),
                    num(r.level),
                    num(r.distanceM / 1000.0),
                    if (r.restSec > 0) r.restSec.toString() else "",
                    if (r.weight > 0 && r.reps > 0) num(r.weight * r.reps) else "",
                    r.hrAvg?.toString().orEmpty(),
                    r.hrMax?.toString().orEmpty(),
                    com.trenapp.domain.Effort.of(r.rpe)?.title?.lowercase().orEmpty(),
                    if (r.deload) "да" else "",
                    if (r.fasting) "да" else "",
                )
                out.append(cells.joinToString(";") { cell(it) }).append("\r\n")
            }
            val stream = app.contentResolver.openOutputStream(uri, "wt") ?: error("Не удалось открыть файл для записи")
            stream.use { it.write(out.toString().toByteArray(Charsets.UTF_8)) }
            rows.size
        }
    }

    private fun num(v: Double): String {
        if (v <= 0.0) return ""
        val r = Math.round(v * 100) / 100.0
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', ',')
    }

    private fun cell(s: String): String =
        if (s.contains(';') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
