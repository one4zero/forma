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
 * «Начать подход» или не отметит следующий подход. Так записывается настоящее время отдыха.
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

    /** О каком конце отдыха уже сказали. Подписка нужна уведомлению: после сна телефона оно должно перерисоваться сразу. */
    private val _alerted = MutableStateFlow<Long?>(null)
    val alerted: StateFlow<Long?> = _alerted
    private var targetAlerted: Long? = null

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

    /** «Начать подход»: отдых закончен, записываем, сколько отдыхали. */
    fun skip() = finishRest(record = true, extraSetMs = 0)

    /** Отдых больше не нужен (подход сняли или всё сделано): убрать без записи. */
    fun cancelRest() = finishRest(record = false, extraSetMs = 0)

    /** Сбросить без записи: тренировку отменили или завершили. */
    fun clear() {
        job?.cancel()
        signals.cancelRestAlarm()
        _state.value = null
        dropStopwatch()
    }

    private fun dropStopwatch() {
        stopwatchJob?.cancel()
        signals.cancelTargetAlarm()
        _stopwatch.value = null
    }

    /**
     * Продолжить таймеры, которые шли до выгрузки приложения. О том, что вышло, пока его не было,
     * напоминает будильник: здесь не сигналим.
     */
    fun restore(rest: RestState?, watch: StopwatchState?) {
        val t = now()
        if (rest != null && _state.value == null && rest.startedAt <= t) {
            if (rest.frozenLeftMs != null || rest.endsAt > t) {
                schedule(rest)
            } else {
                _state.value = rest
                job = scope.launch { giveUp(rest) }
            }
        }
        if (watch != null && _stopwatch.value == null && watch.startedAt <= t && watch.elapsedMs(t) < MAX_WATCH_MS) {
            _stopwatch.value = watch
            if (!watch.paused) watchTarget()
        }
    }

    /**
     * Отмечен следующий подход, а «Начать подход» не нажимали: отдых закончился, когда подход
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
                if (_state.value == s && now() < s.endsAt) signals.restAlmostOver()
            }
            delay((s.endsAt - now()).coerceAtLeast(0))
            if (_state.value == s) onRestEnded(s)
            giveUp(s)
        }
    }

    /** Забыли нажать «Начать подход»: через 15 минут перебора записываем отдых и убираем полосу. */
    private suspend fun giveUp(s: RestState) {
        delay((s.startedAt + MAX_REST_MS - now()).coerceAtLeast(0))
        if (_state.value == s) finishRest(record = true, extraSetMs = 0)
    }

    private fun onRestEnded(s: RestState) {
        if (_alerted.value == s.endsAt) return
        _alerted.value = s.endsAt
        signals.restEnded(s.exerciseName, fromAlarm = false)
    }

    /** Будильник сработал: если приложение живо и отдых тот же, сигналим один раз. */
    fun onAlarm(endsAt: Long, exerciseName: String) {
        val s = _state.value
        if (s != null && s.endsAt == endsAt) {
            if (_alerted.value == endsAt) return
            _alerted.value = endsAt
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
            if (!w.paused) {
                stopwatchJob?.cancel()
                signals.cancelTargetAlarm()
                _stopwatch.value = w.copy(accumulatedMs = w.elapsedMs(t), paused = true)
            }
        }
    }

    fun resume() {
        val t = now()
        _state.value?.let { s ->
            val left = s.frozenLeftMs ?: return@let
            val shift = (t + left) - s.endsAt
            // Отдых вышел ещё до паузы: о нём уже сигналили.
            if (left <= 0) _alerted.value = t + left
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
        dropStopwatch()
        return ((w.elapsedMs(now()) + 500) / 1000).toInt()
    }

    fun cancelStopwatch() = dropStopwatch()

    /** Момент, когда секундомер дойдёт до цели; null — цели нет или он на паузе. */
    private fun targetAt(w: StopwatchState): Long? =
        if (w.targetSec <= 0 || w.paused) null else w.startedAt - w.accumulatedMs + w.targetSec * 1000L

    private fun watchTarget() {
        stopwatchJob?.cancel()
        signals.cancelTargetAlarm()
        val w = _stopwatch.value ?: return
        val at = targetAt(w) ?: return
        if (at <= now()) return
        // Как и отдых, дублируем будильником: при погашенном экране телефон спит и delay() вместе с ним.
        signals.scheduleTargetAlarm(at)
        stopwatchJob = scope.launch {
            delay((at - now()).coerceAtLeast(0))
            onTargetAlarm(at)
        }
    }

    /** Время подхода вышло: по таймеру или по будильнику, что раньше. Сигналим один раз. */
    fun onTargetAlarm(at: Long) {
        val w = _stopwatch.value
        if (w != null && targetAt(w) != at) return
        if (targetAlerted == at) return
        targetAlerted = at
        signals.targetReached()
    }

    companion object {
        const val WARN_MS = 10_000L
        const val MAX_REST_MS = 15 * 60_000L
        const val MAX_WATCH_MS = 4 * 3_600_000L
    }
}
