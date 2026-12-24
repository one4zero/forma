package com.trenapp.domain

/**
 * Когда тренировка закончилась на самом деле. Её могли забыть завершить и открыть приложение через день:
 * тогда концом считается последний отмеченный подход, а не нажатие кнопки.
 */
object WorkoutEnd {
    /** Столько без единого подхода (и без паузы) ещё похоже на долгую заминку, а не на забытую тренировку. */
    const val FORGOTTEN_MS = 90 * 60_000L

    /**
     * @param lastSet когда отмечен последний подход; null — неизвестно
     * @param pausedMs сколько всего длились паузы
     * @return конец тренировки и паузы, которые в неё попали
     */
    fun of(startedAt: Long, lastSet: Long?, pausedMs: Long, now: Long): Pair<Long, Long> {
        if (lastSet == null || lastSet < startedAt || now - lastSet <= FORGOTTEN_MS) return now to pausedMs
        // Пауза могла быть и до последнего подхода. Если она длиннее всей тренировки до него, она точно была после.
        val before = pausedMs.takeIf { it < lastSet - startedAt } ?: 0L
        val idle = now - lastSet - (pausedMs - before)
        return if (before == 0L && idle <= FORGOTTEN_MS) now to pausedMs else lastSet to before
    }
}
