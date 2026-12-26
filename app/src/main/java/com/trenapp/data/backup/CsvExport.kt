package com.trenapp.data.backup

import com.trenapp.i18n.I18n
import com.trenapp.i18n.low
import com.trenapp.i18n.t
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
    private val date get() = DateTimeFormatter.ofPattern(I18n.fileDate)
    private val time get() = DateTimeFormatter.ofPattern("HH:mm")

    /** Возвращает число строк или текст ошибки. */
    suspend fun exportWorkouts(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rows = db.workoutDao().exportRows()
            val zone = ZoneId.systemDefault()
            val header = listOf(
                t("Дата"), t("Начало"), t("Тренировка"), t("Длительность, мин"), t("Пауза, мин"), t("Упражнение"), t("Подход"),
                t("Вес, кг"), t("Повторы"), t("Время, сек"), t("Скорость, км/ч"), t("Наклон, %"), t("Уровень"), t("Дистанция, км"),
                t("Отдых после, сек"), t("Объём, кг"), t("Пульс средний"), t("Пульс макс."), t("Как прошло"), t("Разгрузка"), t("Пост"),
            )
            val out = StringBuilder("\uFEFF")
            out.append(header.joinToString(I18n.listSeparator) { cell(it) }).append("\r\n")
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
                    com.trenapp.domain.Effort.of(r.rpe)?.title?.low().orEmpty(),
                    if (r.deload) t("да") else "",
                    if (r.fasting) t("да") else "",
                )
                out.append(cells.joinToString(I18n.listSeparator) { cell(it) }).append("\r\n")
            }
            val stream = app.contentResolver.openOutputStream(uri, "wt") ?: error(t("Не удалось открыть файл для записи"))
            stream.use { it.write(out.toString().toByteArray(Charsets.UTF_8)) }
            rows.size
        }
    }

    private fun num(v: Double): String {
        if (v <= 0.0) return ""
        val r = Math.round(v * 100) / 100.0
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', I18n.comma)
    }

    private fun cell(s: String): String =
        if (s.contains(I18n.listSeparator) || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
