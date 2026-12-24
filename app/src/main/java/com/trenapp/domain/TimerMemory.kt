package com.trenapp.domain

/**
 * Отдых и секундомер на случай, если систему попросили освободить память или приложение остановили
 * посреди тренировки. Таймеры идут по elapsedRealtime, а оно после перезагрузки начинается с нуля,
 * поэтому рядом записаны номер загрузки и часы телефона.
 */
data class TimerMemory(
    val rest: RestState?,
    val watch: StopwatchState?,
    /** Номер загрузки телефона; 0 — неизвестен. */
    val boot: Int,
    /** Часы телефона минус elapsedRealtime. */
    val offset: Long,
) {
    fun encode(): String = buildList {
        add("$VERSION")
        add("$boot")
        add("$offset")
        add(rest?.run { listOf(endsAt, totalMs, startedAt, setId, exerciseOrder, frozenLeftMs ?: "", exerciseName.replace(SEP, ' ')).joinToString(";") }.orEmpty())
        add(watch?.run { listOf(setId, targetSec, startedAt, accumulatedMs, paused).joinToString(";") }.orEmpty())
    }.joinToString(SEP.toString())

    /** Те же таймеры по часам текущей загрузки. */
    fun at(boot: Int, offset: Long): TimerMemory {
        if (boot == this.boot && boot != 0) return this
        val shift = this.offset - offset
        return TimerMemory(
            rest?.let { it.copy(endsAt = it.endsAt + shift, startedAt = it.startedAt + shift) },
            watch?.let { it.copy(startedAt = it.startedAt + shift) },
            boot,
            offset,
        )
    }

    companion object {
        private const val VERSION = 1
        private const val SEP = '\u001F'

        fun decode(text: String): TimerMemory? = runCatching {
            val p = text.split(SEP)
            require(p.size == 5 && p[0].toInt() == VERSION)
            TimerMemory(
                rest = p[3].takeIf { it.isNotEmpty() }?.split(";", limit = 7)?.let {
                    RestState(it[0].toLong(), it[1].toLong(), it[2].toLong(), it[3].toLong(), it[4].toInt(), it[6], it[5].toLongOrNull())
                },
                watch = p[4].takeIf { it.isNotEmpty() }?.split(";")?.let {
                    StopwatchState(it[0].toLong(), it[1].toInt(), it[2].toLong(), it[3].toLong(), it[4].toBooleanStrict())
                },
                boot = p[1].toInt(),
                offset = p[2].toLong(),
            )
        }.getOrNull()
    }
}
