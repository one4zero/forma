package com.trenapp.domain

import com.trenapp.i18n.t
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trenapp.MainActivity
import com.trenapp.R
import com.trenapp.TrenApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Приложение на экране: тогда сигналим звуком в приложении, а не уведомлением. */
object AppVisibility {
    @Volatile var started = 0
        set(value) {
            field = value
            foreground.value = value > 0
        }
    val isForeground: Boolean get() = started > 0

    /** То же, но с подпиской: капсула у камеры прячется, когда приложение на экране. */
    val foreground = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/**
 * Звук, вибрация и уведомления тренировки. Настройки звука и вибрации меняются
 * в профиле; здесь хранится их текущее значение.
 */
class Signals(private val context: Context) {
    @Volatile var soundOn: Boolean = true
    @Volatile var vibrationOn: Boolean = true

    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    init {
        createChannels()
    }

    fun restEnded(exerciseName: String, fromAlarm: Boolean) {
        if (AppVisibility.isForeground) {
            beep(ToneGenerator.TONE_PROP_ACK, 400)
            vibrate(longArrayOf(0, 300, 150, 300))
        } else {
            postRestNotification(exerciseName)
        }
    }

    /** За 10 секунд до конца отдыха: короткий тихий сигнал, только когда приложение открыто. */
    fun restAlmostOver() {
        if (AppVisibility.isForeground) beep(ToneGenerator.TONE_PROP_BEEP, 120)
    }

    /** Планка или кардио: цель по времени достигнута. */
    fun targetReached() {
        if (AppVisibility.isForeground) {
            beep(ToneGenerator.TONE_PROP_ACK, 400)
            vibrate(longArrayOf(0, 200, 120, 200))
        } else {
            post(
                TARGET_ID,
                t("Время вышло"),
                t("Цель по времени выполнена. Остановите секундомер, когда закончите."),
            )
        }
    }

    fun scheduleRestAlarm(endsAtElapsed: Long, exerciseName: String) {
        setAlarm(endsAtElapsed, alarmIntent(exerciseName, endsAtElapsed), restDirect) { timer?.onAlarm(endsAtElapsed, exerciseName) }
    }

    /** Вышло время планки или кардио. */
    fun scheduleTargetAlarm(atElapsed: Long) = setAlarm(atElapsed, targetIntent(atElapsed), targetDirect) { timer?.onTargetAlarm(atElapsed) }

    /** Кому сообщить о прямом будильнике. Подключается в AppContainer. */
    var timer: RestTimer? = null

    /**
     * Будильник, который система отдаёт прямо работающему приложению. Точный и без разрешения (Android 14+), но живёт,
     * только пока процесс жив: во время тренировки его держит служба.
     */
    private inner class Direct : AlarmManager.OnAlarmListener {
        var action: (() -> Unit)? = null

        override fun onAlarm() {
            action?.invoke()
        }
    }

    private val restDirect = Direct()
    private val targetDirect = Direct()
    private val main = Handler(Looper.getMainLooper())

    /** Точный будильник разрешён: так всегда в сборке с GitHub, а в сборке из Google Play — если человек включил сам. */
    val exactAllowed: Boolean get() = Build.VERSION.SDK_INT < 31 || alarms?.canScheduleExactAlarms() == true

    private fun setAlarm(endsAtElapsed: Long, pi: PendingIntent, direct: Direct, onTime: () -> Unit) {
        val am = alarms ?: return
        val exact = exactAllowed
        if (!exact && Build.VERSION.SDK_INT >= 34) {
            // Повторный сигнал не страшен: таймер помнит, о чём уже сказал. Неточный будильник ниже остаётся запасным.
            direct.action = onTime
            runCatching { am.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAtElapsed, TAG, direct, main) }
        }
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAtElapsed, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAtElapsed, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAtElapsed, pi)
        }
    }

    fun cancelRestAlarm() {
        alarms?.cancel(alarmIntent("", 0))
        alarms?.cancel(restDirect)
        notifications?.cancel(REST_ID)
    }

    /** Секундомер остановили: ни будильник, ни «Время вышло» в шторке больше не нужны. */
    fun cancelTargetAlarm() {
        alarms?.cancel(targetIntent(0))
        alarms?.cancel(targetDirect)
        notifications?.cancel(TARGET_ID)
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(exerciseName: String, endsAt: Long): PendingIntent {
        val intent = Intent(context, RestAlarmReceiver::class.java)
            .putExtra(EXTRA_NAME, exerciseName)
            .putExtra(EXTRA_ENDS_AT, endsAt)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun targetIntent(at: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        // Свой номер: с нулевым он затирал бы будильник отдыха.
        1,
        Intent(context, RestAlarmReceiver::class.java).putExtra(EXTRA_TARGET, true).putExtra(EXTRA_ENDS_AT, at),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun postRestNotification(exerciseName: String) {
        val text = if (exerciseName.isNotBlank()) t("Пора продолжать: {0}", exerciseName) else t("Пора делать следующий подход")
        post(REST_ID, t("Отдых закончился"), text)
    }

    private fun post(id: Int, title: String, text: String) {
        if (!canNotify()) {
            // Без разрешения на уведомления хотя бы вибрируем.
            vibrate(longArrayOf(0, 300, 150, 300))
            return
        }
        val open = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channelFor(soundOn, vibrationOn))
            .setSmallIcon(R.drawable.ic_stat_app)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setTimeoutAfter(10 * 60_000L)
            .build()
        try {
            notifications?.notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    private fun createChannels() {
        val nm = notifications ?: return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val loud = NotificationChannel(CHANNEL_LOUD, t("Конец отдыха: звук"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = t("Сигнал, что отдых закончился и пора делать подход")
            setSound(sound, attrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
        }
        val soundOnly = NotificationChannel(CHANNEL_SOUND, t("Конец отдыха: звук без вибрации"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = t("Только звук")
            setSound(sound, attrs)
            enableVibration(false)
        }
        val vibrate = NotificationChannel(CHANNEL_VIBRATE, t("Конец отдыха: вибрация"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = t("Без звука, только вибрация")
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
        }
        val silent = NotificationChannel(CHANNEL_SILENT, t("Конец отдыха: тихо"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = t("Без звука и вибрации")
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannels(listOf(loud, soundOnly, vibrate, silent))
    }

    private fun beep(tone: Int, durationMs: Int) {
        if (!soundOn) return
        try {
            val gen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            gen.startTone(tone, durationMs)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ gen.release() }, durationMs + 300L)
        } catch (_: RuntimeException) {
            // Звук занят другим приложением: обойдёмся вибрацией.
        }
    }

    private fun vibrate(pattern: LongArray) {
        if (!vibrationOn) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    companion object {
        private const val TAG = "kuwatup:signal"
        const val CHANNEL_LOUD = "rest_end_sound"
        const val CHANNEL_SOUND = "rest_end_sound_only"
        const val CHANNEL_VIBRATE = "rest_end_vibrate"
        const val CHANNEL_SILENT = "rest_end_silent"
        const val REST_ID = 41
        const val TARGET_ID = 42
        const val EXTRA_NAME = "exercise_name"
        const val EXTRA_ENDS_AT = "ends_at"
        const val EXTRA_TARGET = "target"

        /** Канал по выключателям «Звук» и «Вибрация». */
        fun channelFor(sound: Boolean, vibration: Boolean): String = when {
            sound && vibration -> CHANNEL_LOUD
            sound -> CHANNEL_SOUND
            vibration -> CHANNEL_VIBRATE
            else -> CHANNEL_SILENT
        }
    }
}

/** Будильник конца отдыха: срабатывает и при погашенном экране. */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? TrenApp ?: return
        val endsAt = intent.getLongExtra(Signals.EXTRA_ENDS_AT, 0L)
        // Будильник от старого отдыха, который уже давно прошёл (например, после перезагрузки), молчит.
        if (endsAt > 0 && SystemClock.elapsedRealtime() - endsAt > 5 * 60_000L) return
        val target = intent.getBooleanExtra(Signals.EXTRA_TARGET, false)
        val name = intent.getStringExtra(Signals.EXTRA_NAME).orEmpty()
        val pending = goAsync()
        app.appScope.launch {
            try {
                // Приложение могло только что запуститься ради будильника: настройки звука ещё не прочитаны.
                val (sound, vibration) = app.container.profileStore.signals.first()
                app.container.signals.soundOn = sound
                app.container.signals.vibrationOn = vibration
                app.container.timersReady.join()
                if (target) app.container.restTimer.onTargetAlarm(endsAt) else app.container.restTimer.onAlarm(endsAt, name)
            } finally {
                pending.finish()
            }
        }
    }
}
