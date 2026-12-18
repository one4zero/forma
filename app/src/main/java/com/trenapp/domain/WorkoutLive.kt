package com.trenapp.domain

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trenapp.MainActivity
import com.trenapp.R
import com.trenapp.TrenApp
import com.trenapp.data.repo.ActiveWorkout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Что показать в живом уведомлении тренировки. Отдельно от Android, чтобы проверять тестами. */
data class LiveContent(
    val title: String,
    val text: String,
    /** Момент для секундомера в уведомлении (по часам телефона); null — без секундомера. */
    val chronoAt: Long?,
    /** Секундомер считает вниз (отдых), иначе вверх. */
    val countDown: Boolean,
    /** Короткая подпись в чипе строки состояния (Live Update) вместо секундомера. */
    val chip: String?,
    val done: Int,
    val total: Int,
    /** Идёт отдых: кнопки «+15 с» и «Дальше». */
    val resting: Boolean,
    /** Отдых вышел, ждём следующий подход: только «Дальше». */
    val restOver: Boolean,
)

object LiveText {
    /**
     * @param nowElapsed время по [SystemClock.elapsedRealtime] (по нему идут таймеры)
     * @param nowWall время по часам телефона (по нему показывает уведомление)
     */
    fun content(w: ActiveWorkout, rest: RestState?, watch: StopwatchState?, nowElapsed: Long, nowWall: Long): LiveContent {
        val progress = "Подходов ${w.doneSets} из ${w.totalSets}"
        fun wall(elapsed: Long): Long = ((nowWall + (elapsed - nowElapsed)) / 1000) * 1000
        if (w.isPaused) {
            return LiveContent("${w.session.title}: пауза", "$progress. Откройте, чтобы продолжить", null, false, "Пауза", w.doneSets, w.totalSets, false, false)
        }
        if (watch != null && !watch.paused) {
            val name = w.exercises.firstOrNull { e -> e.sets.any { it.id == watch.setId } }?.exercise?.name.orEmpty()
            val target = if (watch.targetSec > 0) ", цель ${watch.targetSec} с" else ""
            return LiveContent("Подход на время", "$name$target", wall(watch.startedAt - watch.accumulatedMs), false, null, w.doneSets, w.totalSets, false, false)
        }
        if (rest != null && rest.frozenLeftMs == null) {
            val next = nextUp(w, rest)
            val over = rest.endsAt <= nowElapsed
            return LiveContent(
                title = if (over) "Отдых закончился" else "Отдых",
                text = if (over) "Пора: ${next ?: rest.exerciseName}" else next?.let { "Дальше: $it" } ?: progress,
                chronoAt = wall(rest.endsAt),
                countDown = !over,
                // В чипе у камеры и на AOD: идёт отдых — обратный отсчёт, вышел — «Пора».
                chip = if (over) "Пора" else null,
                done = w.doneSets,
                total = w.totalSets,
                resting = !over,
                restOver = over,
            )
        }
        val next = w.exercises.firstOrNull { !it.isComplete }?.let { e ->
            val idx = e.sets.indexOfFirst { !it.isDone }
            if (idx >= 0) "${e.exercise.name}, подход ${idx + 1} из ${e.sets.size}" else null
        }
        return LiveContent(
            title = w.session.title,
            text = if (next != null) "$progress. Дальше: $next" else "$progress. Всё сделано, можно завершать",
            chronoAt = w.session.startedAt + w.session.pausedMs,
            countDown = false,
            chip = null,
            done = w.doneSets,
            total = w.totalSets,
            resting = false,
            restOver = false,
        )
    }

    /** «Жим лёжа, подход 3 из 4»: тот же порядок, что на экране тренировки. */
    fun nextUp(w: ActiveWorkout, r: RestState): String? {
        val same = w.exercises.firstOrNull { it.order == r.exerciseOrder }
        val target = same?.takeIf { !it.isComplete } ?: w.exercises.firstOrNull { !it.isComplete } ?: return null
        val idx = target.sets.indexOfFirst { !it.isDone }
        if (idx < 0) return null
        return "${target.exercise.name}, подход ${idx + 1} из ${target.sets.size}"
    }
}

/**
 * Живое уведомление идущей тренировки: время, отдых с обратным отсчётом, следующий подход.
 * Видно на экране блокировки. На Android 16 просится в «Live Updates»: значок с таймером
 * в строке состояния и крупная карточка на экране блокировки (у vivo — Origin Island).
 * Держится службой переднего плана: так система не выгружает приложение посреди тренировки
 * и сигнал об отдыхе приходит вовремя.
 */
object WorkoutLive {
    const val CHANNEL = "workout_live"
    const val ID = 40
    const val ACTION_ADD = "com.trenapp.live.ADD15"
    const val ACTION_SKIP = "com.trenapp.live.SKIP"
    const val EXTRA_OPEN_WORKOUT = "open_workout"

    /** Запустить, если идёт тренировка. Можно звать сколько угодно раз. */
    fun start(context: Context) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, WorkoutLiveService::class.java))
        } catch (_: Exception) {
            // Запуск из фона запрещён (Android 12+): запустим, когда приложение откроют.
        }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL, "Идёт тренировка", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Время тренировки и отдых с обратным отсчётом, на экране блокировки тоже"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    /** Android 16: разрешено ли показывать тренировку как Live Update. null — система старее. */
    fun canPromote(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < 36) return null
        return context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications()
    }

    fun build(context: Context, c: LiveContent?, sessionId: Long?): Notification {
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (sessionId != null) putExtra(EXTRA_OPEN_WORKOUT, sessionId) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_forma)
            .setColor(0xFFC5F82A.toInt())
            .setContentTitle(c?.title ?: "Идёт тренировка")
            .setContentText(c?.text ?: "")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(if (Build.VERSION.SDK_INT >= 31) NotificationCompat.CATEGORY_WORKOUT else NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setRequestPromotedOngoing(true)
        if (c == null) return b.build()
        if (c.chronoAt != null) {
            b.setWhen(c.chronoAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(c.countDown)
        } else {
            b.setShowWhen(false)
        }
        // Чип у камеры (и остров на vivo, Xiaomi, Samsung) показывает секундомер, если подписи нет.
        c.chip?.let { b.setShortCriticalText(it) }
        if (c.total > 0) {
            if (Build.VERSION.SDK_INT >= 36) {
                b.setStyle(
                    NotificationCompat.ProgressStyle()
                        .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(c.total).setColor(0xFFC5F82A.toInt())))
                        .setProgress(c.done),
                )
            } else {
                b.setProgress(c.total, c.done, false)
            }
        }
        if (c.resting) b.addAction(0, "+15 с", action(context, ACTION_ADD))
        if (c.resting || c.restOver) b.addAction(0, "Дальше", action(context, ACTION_SKIP))
        return b.build()
    }

    private fun action(context: Context, name: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        name.hashCode(),
        Intent(context, WorkoutActionReceiver::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Держит живое уведомление, пока идёт тренировка, и сама останавливается после неё. */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutLiveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var foreground = false
    private val capsule by lazy { WorkoutCapsule(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        WorkoutLive.ensureChannel(this)
        if (!foreground) {
            try {
                val n = WorkoutLive.build(this, null, null)
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(WorkoutLive.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(WorkoutLive.ID, n)
                }
                foreground = true
            } catch (_: Exception) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (job == null) job = scope.launch { follow() }
        return START_STICKY
    }

    private suspend fun follow() {
        val c = (application as TrenApp).container
        val nm = getSystemService(NotificationManager::class.java)
        var last: LiveContent? = null
        val workout = c.workouts.unfinished
            .flatMapLatest { s -> if (s == null) flowOf(null) else c.workouts.observe(s.id) }
            .combine(c.restTimer.state) { w, r -> w to r }
            .combine(c.restTimer.stopwatch) { (w, r), sw -> Triple(w, r, sw) }
        // Капсула у камеры: только пока приложение свёрнуто и капсула включена.
        scope.launch {
            combine(workout, AppVisibility.foreground, c.profileStore.capsuleOn, c.heartRate.bpm) { (w, r, sw), fg, on, bpm ->
                (if (w != null && on && !fg) CapsuleText.state(w, r, sw) else null) to bpm
            }.collect { (state, bpm) -> capsule.render(state, bpm) }
        }
        workout
            .collectLatest { (w, r, sw) ->
                if (w == null) {
                    stop()
                    return@collectLatest
                }
                fun post() {
                    val content = LiveText.content(w, r, sw, SystemClock.elapsedRealtime(), System.currentTimeMillis())
                    if (content == last) return
                    last = content
                    try {
                        nm?.notify(WorkoutLive.ID, WorkoutLive.build(this, content, w.session.id))
                    } catch (_: SecurityException) {
                    }
                }
                post()
                // Когда отдых выйдет, уведомление меняется на «Пора: …».
                if (r != null && r.frozenLeftMs == null) {
                    val left = r.endsAt - SystemClock.elapsedRealtime()
                    if (left > 0) {
                        delay(left + 300)
                        post()
                    }
                }
            }
    }

    private fun stop() {
        capsule.hide()
        foreground = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        capsule.hide()
        scope.cancel()
        super.onDestroy()
    }
}

/** Кнопки уведомления: «+15 с» и «Дальше». */
class WorkoutActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? TrenApp ?: return
        when (intent.action) {
            WorkoutLive.ACTION_ADD -> app.container.restTimer.add(15)
            WorkoutLive.ACTION_SKIP -> app.container.restTimer.skip()
        }
    }
}
