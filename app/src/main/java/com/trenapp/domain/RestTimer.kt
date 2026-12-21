package com.trenapp.domain

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Отдых после подхода. [endsAt] и [startedAt] — по elapsedRealtime, смена часов не влияет.
 * Когда время вышло, состояние не исчезает: идёт перебор, пока человек не нажмёт
 * «Дальше» или не отметит следующий подход. Так записывается настоящее время отдыха.
 */
data class RestState(
    val endsAt: Long,
    val totalMs: Long,
    val startedAt: Long,
    /** Подход, после которого отдыхаем: ему запишется время отдыха. */
    val setId: Long,
    val exerciseOrder: Int,
    val exerciseName: String,
    /** Тренировка на паузе: сколько оставалось отдыха в момент паузы. */
    val frozenLeftMs: Long? = null,
)

/** Секундомер подхода на время (планка, кардио). */
data class StopwatchState(
    val setId: Long,
    val targetSec: Int,
    val startedAt: Long,
    val accumulatedMs: Long = 0,
    val paused: Boolean = false,
) {
    fun elapsedMs(now: Long): Long = accumulatedMs + if (paused) 0 else now - startedAt
}

/**
 * Таймеры тренировки живут на уровне приложения: идут, если уйти с экрана тренировки.
 * Конец отдыха дублируется будильником Android, поэтому сигнал придёт и при
 * погашенном экране или свёрнутом приложении.
 */
class RestTimer(private val signals: Signals, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<RestState?>(null)
    val state: StateFlow<RestState?> = _state
    private val _stopwatch = MutableStateFlow<StopwatchState?>(null)
    val stopwatch: StateFlow<StopwatchState?> = _stopwatch
    private var job: Job? = null
    private var stopwatchJob: Job? = null
    private var alerted: Long? = null

    /** Запись отдыха в базу: подход и секунды. Подключается в AppContainer. */
    var recorder: (suspend (setId: Long, seconds: Int) -> Unit)? = null

    fun now(): Long = SystemClock.elapsedRealtime()

    fun start(seconds: Int, setId: Long, exerciseOrder: Int, exerciseName: String) {
        if (seconds <= 0) return
        finishRest(record = true, extraSetMs = 0)
        val t = now()
        schedule(RestState(t + seconds * 1000L, seconds * 1000L, t, setId, exerciseOrder, exerciseName))
    }

    fun add(seconds: Int) {
        val s = _state.value ?: return
        if (s.frozenLeftMs != null) return
        val endsAt = maxOf(s.endsAt, now()) + seconds * 1000L
        if (endsAt <= now()) {
            schedule(s.copy(endsAt = now(), totalMs = (s.totalMs + seconds * 1000L).coerceAtLeast(1000L)))
        } else {
            schedule(s.copy(endsAt = endsAt, totalMs = (s.totalMs + seconds * 1000L).coerceAtLeast(1000L)))
        }
    }

    /** «Дальше»: отдых закончен, записываем, сколько отдыхали. */
    fun skip() = finishRest(record = true, extraSetMs = 0)

    /** Отдых больше не нужен (подход сняли или всё сделано): убрать без записи. */
    fun cancelRest() = finishRest(record = false, extraSetMs = 0)

    /** Сбросить без записи: тренировку отменили или завершили. */
    fun clear() {
        job?.cancel()
        signals.cancelRestAlarm()
        _state.value = null
        stopwatchJob?.cancel()
        _stopwatch.value = null
    }

    /**
     * Отмечен следующий подход, а «Дальше» не нажимали: отдых закончился, когда подход
     * начался. Длительность самого подхода вычитаем примерно.
     */
    fun onNextSetDone(estimatedSetMs: Long) = finishRest(record = true, extraSetMs = estimatedSetMs)

    private fun finishRest(record: Boolean, extraSetMs: Long) {
        val s = _state.value ?: return
        job?.cancel()
        signals.cancelRestAlarm()
        _state.value = null
        if (!record) return
        val end = if (s.frozenLeftMs != null) s.endsAt - s.frozenLeftMs else now()
        val ms = (end - s.startedAt - extraSetMs).coerceIn(0, MAX_REST_MS)
        val sec = (ms / 1000).toInt()
        if (sec >= 5) scope.launch { recorder?.invoke(s.setId, sec) }
    }

    private fun schedule(s: RestState) {
        job?.cancel()
        _state.value = s
        if (s.frozenLeftMs != null) return
        if (s.endsAt > now()) signals.scheduleRestAlarm(s.endsAt, s.exerciseName)
        job = scope.launch {
            val warnAt = s.endsAt - WARN_MS
            if (s.totalMs > WARN_MS * 2 && warnAt > now()) {
                delay(warnAt - now())
                if (_state.value == s) signals.restAlmostOver()
            }
            delay((s.endsAt - now()).coerceAtLeast(0))
            if (_state.value == s) onRestEnded(s)
            // Забыли нажать «Дальше»: через 15 минут перебора записываем отдых и убираем полосу.
            delay((s.startedAt + MAX_REST_MS - now()).coerceAtLeast(0))
            if (_state.value == s) finishRest(record = true, extraSetMs = 0)
        }
    }

    private fun onRestEnded(s: RestState) {
        if (alerted == s.endsAt) return
        alerted = s.endsAt
        signals.restEnded(s.exerciseName, fromAlarm = false)
    }

    /** Будильник сработал: если приложение живо и отдых тот же, сигналим один раз. */
    fun onAlarm(endsAt: Long, exerciseName: String) {
        val s = _state.value
        if (s != null && s.endsAt == endsAt) {
            if (alerted == endsAt) return
            alerted = endsAt
            signals.restEnded(s.exerciseName, fromAlarm = true)
        } else if (s == null) {
            // Процесс был перезапущен: состояния нет, но человеку всё равно нужно напомнить.
            signals.restEnded(exerciseName, fromAlarm = true)
        }
    }

    /** Пауза тренировки: останавливаем отдых и секундомер. */
    fun pause() {
        val t = now()
        _state.value?.let { s ->
            if (s.frozenLeftMs == null) {
                job?.cancel()
                signals.cancelRestAlarm()
                _state.value = s.copy(frozenLeftMs = s.endsAt - t)
            }
        }
        _stopwatch.value?.let { w ->
            if (!w.paused) _stopwatch.value = w.copy(accumulatedMs = w.elapsedMs(t), paused = true)
        }
    }

    fun resume() {
        val t = now()
        _state.value?.let { s ->
            val left = s.frozenLeftMs ?: return@let
            val shift = (t + left) - s.endsAt
            // Отдых вышел ещё до паузы: о нём уже сигналили.
            if (left <= 0) alerted = t + left
            schedule(s.copy(endsAt = t + left, startedAt = s.startedAt + shift, frozenLeftMs = null))
        }
        _stopwatch.value?.let { w ->
            if (w.paused) {
                _stopwatch.value = w.copy(startedAt = t, paused = false)
                watchTarget()
            }
        }
    }

    fun startStopwatch(setId: Long, targetSec: Int) {
        finishRest(record = true, extraSetMs = 0)
        _stopwatch.value = StopwatchState(setId, targetSec, now())
        watchTarget()
    }

    /** Останавливает секундомер и возвращает, сколько секунд прошло. */
    fun stopStopwatch(): Int? {
        val w = _stopwatch.value ?: return null
        stopwatchJob?.cancel()
        _stopwatch.value = null
        return ((w.elapsedMs(now()) + 500) / 1000).toInt()
    }

    fun cancelStopwatch() {
        stopwatchJob?.cancel()
        _stopwatch.value = null
    }

    private fun watchTarget() {
        stopwatchJob?.cancel()
        val w = _stopwatch.value ?: return
        if (w.targetSec <= 0) return
        val left = w.targetSec * 1000L - w.elapsedMs(now())
        if (left <= 0) return
        stopwatchJob = scope.launch {
            delay(left)
            if (_stopwatch.value?.setId == w.setId && _stopwatch.value?.paused == false) signals.targetReached()
        }
    }

    companion object {
        const val WARN_MS = 10_000L
        const val MAX_REST_MS = 15 * 60_000L
    }
}
