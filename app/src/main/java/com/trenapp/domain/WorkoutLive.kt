package com.trenapp.domain

import com.trenapp.i18n.t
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest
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
    /** Идёт отдых: кнопки «+15 с» и «Начать подход». */
    val resting: Boolean,
    /** Отдых вышел, ждём следующий подход: только «Начать подход». */
    val restOver: Boolean,
)

object LiveText {
    /**
     * @param nowElapsed время по [SystemClock.elapsedRealtime] (по нему идут таймеры)
     * @param nowWall время по часам телефона (по нему показывает уведомление)
     */
    fun content(w: ActiveWorkout, rest: RestState?, watch: StopwatchState?, nowElapsed: Long, nowWall: Long): LiveContent {
        val progress = t("Подходов {0} из {1}", w.doneSets, w.totalSets)
        fun wall(elapsed: Long): Long = ((nowWall + (elapsed - nowElapsed)) / 1000) * 1000
        if (w.isPaused) {
            return LiveContent(t("{0}: пауза", w.session.title), t("{0}. Откройте, чтобы продолжить", progress), null, false, t("Пауза"), w.doneSets, w.totalSets, false, false)
        }
        if (watch != null && !watch.paused) {
            val name = w.exercises.firstOrNull { e -> e.sets.any { it.id == watch.setId } }?.exercise?.name.orEmpty()
            // Кардио длится минуты: «цель 30:00», а не «1800 с».
            val target = when {
                watch.targetSec <= 0 -> ""
                watch.targetSec > 60 -> t(", цель {0}", CapsuleText.clock(watch.targetSec.toLong()))
                else -> t(", цель {0} с", watch.targetSec)
            }
            return LiveContent(t("Подход на время"), "$name$target", wall(watch.startedAt - watch.accumulatedMs), false, null, w.doneSets, w.totalSets, false, false)
        }
        if (rest != null && rest.frozenLeftMs == null) {
            val next = nextUp(w, rest)
            val over = rest.endsAt <= nowElapsed
            return LiveContent(
                title = if (over) t("Отдых закончился") else t("Отдых"),
                text = if (over) t("Пора: {0}", next ?: rest.exerciseName) else next?.let { t("Дальше: {0}", it) } ?: progress,
                chronoAt = wall(rest.endsAt),
                countDown = !over,
                // В чипе у камеры и на AOD: идёт отдых — обратный отсчёт, вышел — «Пора».
                chip = if (over) t("Пора") else null,
                done = w.doneSets,
                total = w.totalSets,
                resting = !over,
                restOver = over,
            )
        }
        val next = w.exercises.firstOrNull { !it.isComplete }?.let { e ->
            val idx = e.sets.indexOfFirst { !it.isDone }
            if (idx >= 0) t("{0}, подход {1} из {2}", e.exercise.name, idx + 1, e.sets.size) else null
        }
        return LiveContent(
            title = if (next != null || w.totalSets == 0) w.session.title else t("Всё сделано: завершите тренировку"),
            text = when {
                next != null -> t("{0}. Дальше: {1}", progress, next)
                w.totalSets == 0 -> progress
                else -> t("{0}. Без завершения она не попадёт в историю", progress)
            },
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
        return t("{0}, подход {1} из {2}", target.exercise.name, idx + 1, target.sets.size)
    }
}


/**
 * Живое уведомление идущей тренировки: время, отдых с обратным отсчётом, следующий подход.
 *
 * Обычно его держит служба переднего плана: система не выгружает приложение посреди тренировки,
 * уведомление видно на экране блокировки, а на Android 16 оно просится в «Live Updates».
 * У такого уведомления всегда есть значок в строке состояния. Если человек его выключил,
 * тренировку ведёт само приложение обычным свёрнутым уведомлением, только в шторке
 * ([QuietLive]); сигнал об отдыхе всё равно приходит по будильнику.
 */
object WorkoutLive {
    const val CHANNEL = "workout_live"
    const val CHANNEL_QUIET = "workout_quiet"
    const val ID = 40
    // Свой номер: 41 и 42 заняты сигналами отдыха ([Signals.REST_ID], [Signals.TARGET_ID]), иначе они затирают друг друга.
    const val ID_QUIET = 43
    /** Тренировку забыли завершить: служба остановилась, осталось обычное уведомление, его можно смахнуть. */
    const val ID_LEFT = 44
    const val ACTION_ADD = "com.trenapp.live.ADD15"
    const val ACTION_SKIP = "com.trenapp.live.SKIP"
    const val EXTRA_OPEN_WORKOUT = "open_workout"

    /** Запустить, если идёт тренировка. Можно звать сколько угодно раз. */
    fun start(context: Context) {
        val app = context.applicationContext as? TrenApp ?: return
        app.getSystemService(NotificationManager::class.java)?.cancel(ID_LEFT)
        app.appScope.launch {
            if (app.container.profileStore.liveIconOn.first()) {
                QuietLive.stop()
                try {
                    ContextCompat.startForegroundService(app, Intent(app, WorkoutLiveService::class.java))
                } catch (_: Exception) {
                    // Запуск из фона запрещён (Android 12+): запустим, когда приложение откроют.
                }
            } else {
                app.stopService(Intent(app, WorkoutLiveService::class.java))
                QuietLive.start(app)
            }
        }
    }

    /** Значок включили или выключили: если тренировка идёт, переводим уведомление на новый способ. */
    fun refresh(context: Context) {
        val app = context.applicationContext as? TrenApp ?: return
        app.appScope.launch {
            if (app.container.workouts.unfinished.first() != null) start(app)
        }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL, t("Идёт тренировка"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = t("Время тренировки и отдых с обратным отсчётом, на экране блокировки тоже")
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // Минимальная важность: без значка в строке состояния, в шторке одной строкой.
        val quiet = NotificationChannel(CHANNEL_QUIET, t("Идёт тренировка, без значка"), NotificationManager.IMPORTANCE_MIN).apply {
            description = t("То же уведомление, но только в шторке: значка в строке состояния нет")
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(channel, quiet))
    }

    /** Android 16: разрешено ли показывать тренировку как Live Update. null — система старее. */
    fun canPromote(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < 36) return null
        return context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications()
    }

    fun build(context: Context, c: LiveContent?, sessionId: Long?, quiet: Boolean = false): Notification {
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (sessionId != null) putExtra(EXTRA_OPEN_WORKOUT, sessionId) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(context, if (quiet) CHANNEL_QUIET else CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_app)
            .setColor(0xFFC5F82A.toInt())
            .setContentTitle(c?.title ?: t("Идёт тренировка"))
            .setContentText(c?.text ?: "")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(if (Build.VERSION.SDK_INT >= 31) NotificationCompat.CATEGORY_WORKOUT else NotificationCompat.CATEGORY_PROGRESS)
        if (quiet) {
            b.setPriority(NotificationCompat.PRIORITY_MIN)
        } else {
            b.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setRequestPromotedOngoing(true)
        }
        if (c == null) return b.build()
        if (c.chronoAt != null) {
            b.setWhen(c.chronoAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(c.countDown)
        } else {
            b.setShowWhen(false)
        }
        // Чип у камеры (и остров на vivo, Xiaomi, Samsung) показывает секундомер, если подписи нет.
        if (!quiet) c.chip?.let { b.setShortCriticalText(it) }
        if (c.total > 0) {
            if (Build.VERSION.SDK_INT >= 36 && !quiet) {
                b.setStyle(
                    NotificationCompat.ProgressStyle()
                        .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(c.total).setColor(0xFFC5F82A.toInt())))
                        .setProgress(c.done),
                )
            } else {
                b.setProgress(c.total, c.done, false)
            }
        }
        if (c.resting) b.addAction(0, t("+15 с"), action(context, ACTION_ADD))
        if (c.resting || c.restOver) b.addAction(0, t("Начать подход"), action(context, ACTION_SKIP))
        return b.build()
    }

    /** Полтора часа без единого подхода: держать службу незачем, напоминаем один раз. */
    fun postLeft(context: Context, sessionId: Long) {
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_OPEN_WORKOUT, sessionId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_app)
            .setContentTitle(t("Тренировка не завершена"))
            .setContentText(t("Откройте, чтобы продолжить или завершить"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)?.notify(ID_LEFT, n)
        } catch (_: SecurityException) {
        }
    }

    private fun action(context: Context, name: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        name.hashCode(),
        Intent(context, WorkoutActionReceiver::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Ведёт последнее значение, пока оно живое: новое прерывает [step] прежнего.
 * @return null, как только пришло неживое, иначе то, чем закончился [step]
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun <T, R : Any> Flow<T>.followWhile(alive: (T) -> Boolean, step: suspend (T) -> R): R? =
    // Не takeWhile: он закрывает поток, но прежний step остаётся доживать, а он может ждать полтора часа.
    transformLatest { emit(if (alive(it)) step(it) else null) }.first()

/**
 * Ведёт уведомление и капсулу у камеры, пока идёт тренировка, и возвращается, когда она закончилась.
 * Общая часть для службы и для режима без значка.
 * @return какую тренировку бросили: в ней давно ничего не отмечали; null — она закончилась как положено
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun followWorkout(context: Context, capsule: WorkoutCapsule, quiet: Boolean): Long? = coroutineScope {
    val c = (context.applicationContext as TrenApp).container
    val nm = context.getSystemService(NotificationManager::class.java)
    val id = if (quiet) WorkoutLive.ID_QUIET else WorkoutLive.ID
    var last: LiveContent? = null
    val workout = c.workouts.unfinished
        .flatMapLatest { s -> if (s == null) flowOf(null) else c.workouts.observe(s.id) }
        .combine(c.restTimer.state) { w, r -> w to r }
        .combine(c.restTimer.stopwatch) { (w, r), sw -> Triple(w, r, sw) }
        // Конец отдыха после сна телефона первым замечает будильник: по нему уведомление и перерисовываем.
        .combine(c.restTimer.alerted) { all, _ -> all }
    // Капсула у камеры: только пока приложение свёрнуто и капсула включена.
    val capsuleJob = launch {
        combine(workout, AppVisibility.foreground, c.profileStore.capsuleOn, c.heartRate.bpm) { (w, r, sw), fg, on, bpm ->
            (if (w != null && on && !fg) CapsuleText.state(w, r, sw) else null) to bpm
        }.collect { (state, bpm) -> capsule.render(state, bpm) }
    }
    try {
        workout
            .followWhile({ it.first != null }) { (w, r, sw) ->
                checkNotNull(w)
                fun post() {
                    val content = LiveText.content(w, r, sw, SystemClock.elapsedRealtime(), System.currentTimeMillis())
                    if (content == last) return
                    last = content
                    try {
                        nm?.notify(id, WorkoutLive.build(context, content, w.session.id, quiet))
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
                // Любая перемена — подход, пауза, отдых — начинает отсчёт заново. Идёт секундомер: человек занимается.
                val since = SystemClock.elapsedRealtime()
                val most = if (sw != null && !sw.paused) RestTimer.MAX_WATCH_MS else WorkoutEnd.FORGOTTEN_MS
                while (true) {
                    // Во сне телефона delay стоит, поэтому сверяемся с часами, а не ждём одним куском.
                    val left = since + most - SystemClock.elapsedRealtime()
                    if (left <= 0 && !AppVisibility.isForeground) break
                    delay(left.coerceIn(60_000L, 10 * 60_000L))
                }
                w.session.id
            }
    } finally {
        capsuleJob.cancel()
        capsule.hide()
    }
}

/** Держит живое уведомление, пока идёт тренировка, и сама останавливается после неё. */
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
                    startForeground(WorkoutLive.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
                } else {
                    startForeground(WorkoutLive.ID, n)
                }
                foreground = true
            } catch (_: Exception) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (job == null) {
            job = scope.launch {
                val left = followWorkout(this@WorkoutLiveService, capsule, quiet = false)
                stop()
                if (left != null) WorkoutLive.postLeft(this@WorkoutLiveService, left)
            }
        }
        return START_STICKY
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

/**
 * Тренировка без значка в строке состояния: свёрнутое уведомление в шторке, его ведёт само приложение.
 * Службы переднего плана нет, поэтому значка нет; пока видна капсула у камеры, система считает
 * приложение заметным и не выгружает его.
 */
object QuietLive {
    private var job: Job? = null

    fun start(app: TrenApp) {
        if (job?.isActive == true) return
        WorkoutLive.ensureChannel(app)
        val capsule = WorkoutCapsule(app)
        job = app.appScope.launch {
            try {
                followWorkout(app, capsule, quiet = true)?.let { WorkoutLive.postLeft(app, it) }
            } finally {
                capsule.hide()
                app.getSystemService(NotificationManager::class.java)?.cancel(WorkoutLive.ID_QUIET)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

/** Кнопки уведомления: «+15 с» и «Начать подход». */
class WorkoutActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? TrenApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                // Нажатие могло само запустить приложение: сначала вспоминаем, что шло.
                app.container.timersReady.join()
                when (intent.action) {
                    WorkoutLive.ACTION_ADD -> app.container.restTimer.add(15)
                    WorkoutLive.ACTION_SKIP -> app.container.restTimer.skip()
                }
                WorkoutLive.refresh(app)
            } finally {
                pending.finish()
            }
        }
    }
}
