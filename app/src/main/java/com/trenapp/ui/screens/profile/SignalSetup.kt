package com.trenapp.ui.screens.profile

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.Signals
import com.trenapp.domain.WorkoutLive
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

/** Что мешает сигналам на тренировке. */
data class SignalStatus(
    /** Уведомления приложению разрешены. */
    val notifications: Boolean,
    /** Канал «конец отдыха» (тот, что сейчас используется) не выключен. */
    val restChannel: Boolean,
    /** Канал «идёт тренировка» не выключен. */
    val liveChannel: Boolean,
    /** Android 16: можно показывать тренировку как Live Update. null — система старее. */
    val promoted: Boolean?,
    /** Система не ограничивает приложение в фоне. */
    val battery: Boolean,
) {
    /** Без этого сигнал об отдыхе в свёрнутом приложении не придёт или опоздает. */
    val essentialOk: Boolean get() = notifications && restChannel && battery
}

fun readSignalStatus(context: Context, sound: Boolean, vibration: Boolean): SignalStatus {
    val nm = context.getSystemService(NotificationManager::class.java)
    val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    fun channelOn(id: String) = nm?.getNotificationChannel(id)?.importance != NotificationManager.IMPORTANCE_NONE
    val restId = when {
        sound -> Signals.CHANNEL_LOUD
        vibration -> Signals.CHANNEL_VIBRATE
        else -> Signals.CHANNEL_SILENT
    }
    val power = context.getSystemService(PowerManager::class.java)
    return SignalStatus(
        notifications = enabled,
        restChannel = channelOn(restId),
        liveChannel = channelOn(WorkoutLive.CHANNEL),
        promoted = if (enabled) WorkoutLive.canPromote(context) else null,
        battery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true,
    )
}

/** Текущее состояние, перечитывается при каждом возвращении в приложение: человек мог что-то включить в настройках. */
@Composable
fun rememberSignalStatus(): SignalStatus {
    val container = appContainer()
    val context = LocalContext.current
    val prefs by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    var tick by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    return remember(tick, prefs) { readSignalStatus(context, prefs.first, prefs.second) }
}

/**
 * Оболочки vivo, Xiaomi, Huawei и других усыпляют приложения сильнее обычного Android.
 * Для них — отдельная строка с переходом в их настройки автозапуска.
 */
private data class OemHelp(val brand: String, val hint: String, val screens: List<ComponentName>)

private fun oemHelp(): OemHelp? {
    val m = Build.MANUFACTURER.lowercase()
    fun c(pkg: String, cls: String) = ComponentName(pkg, cls)
    return when {
        m.contains("vivo") || m.contains("iqoo") -> OemHelp(
            "vivo",
            "Разрешите FORMA автозапуск и работу в фоне, а в настройках батареи для FORMA выберите режим без ограничений.",
            listOf(
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity"),
            ),
        )
        m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemHelp(
            "Xiaomi",
            "Включите для FORMA автозапуск, а в контроле активности выберите «Нет ограничений».",
            listOf(c("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        )
        m.contains("huawei") -> OemHelp(
            "Huawei",
            "В запуске приложений отключите для FORMA автоматическое управление и разрешите работу в фоне.",
            listOf(
                c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ),
        )
        m.contains("honor") -> OemHelp(
            "Honor",
            "В запуске приложений отключите для FORMA автоматическое управление и разрешите работу в фоне.",
            listOf(c("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
        )
        m.contains("oppo") || m.contains("realme") || m.contains("oneplus") -> OemHelp(
            Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            "Разрешите FORMA автозапуск и работу в фоне.",
            listOf(
                c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                c("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                c("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ),
        )
        m.contains("samsung") -> OemHelp("Samsung", "В настройках батареи для FORMA выберите «Без ограничений».", emptyList())
        else -> null
    }
}

private fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: Exception) {
    false
}

private fun Context.openAppDetails() {
    tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}

fun Context.openNotificationSettings(channel: String? = null) {
    val intent = if (channel != null) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channel)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    }
    if (!tryStart(intent)) openAppDetails()
}

/**
 * Что проверить, чтобы сигнал об отдыхе приходил при погашенном экране, а тренировка
 * была видна на экране блокировки. У каждой строки — состояние и кнопка, которая ведёт
 * прямо в нужную настройку.
 */
@Composable
fun SignalChecklist(status: SignalStatus, showInfoRows: Boolean = true) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Отказались второй раз — система больше не спросит: дальше только через настройки.
        if (!granted) context.openNotificationSettings()
    }

    fun allowNotifications() {
        val activity = context as? Activity
        scope.launch {
            val asked = container.profileStore.askedNotifications()
            val canAsk = Build.VERSION.SDK_INT >= 33 &&
                (!asked || activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true)
            if (canAsk) {
                container.profileStore.setAskedNotifications()
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.openNotificationSettings()
            }
        }
    }

    Column {
        CheckRow(
            ok = status.notifications,
            title = "Уведомления",
            text = if (status.notifications) "Разрешены" else "Выключены: в свёрнутом приложении сигнал об отдыхе не придёт",
            action = if (status.notifications) null else ("Разрешить" to ::allowNotifications),
        )
        if (status.notifications && !status.restChannel) {
            Divider()
            CheckRow(
                ok = false,
                title = "Сигнал конца отдыха",
                text = "Выключен в настройках уведомлений FORMA",
                action = "Включить" to {
                    context.openNotificationSettings(
                        when {
                            prefs.first -> Signals.CHANNEL_LOUD
                            prefs.second -> Signals.CHANNEL_VIBRATE
                            else -> Signals.CHANNEL_SILENT
                        },
                    )
                },
            )
        }
        if (status.notifications && !status.liveChannel) {
            Divider()
            CheckRow(
                ok = false,
                title = "Тренировка на экране блокировки",
                text = "Уведомление «Идёт тренировка» выключено",
                action = "Включить" to { context.openNotificationSettings(WorkoutLive.CHANNEL) },
            )
        }
        status.promoted?.let { promoted ->
            Divider()
            CheckRow(
                ok = promoted,
                title = "Live Updates",
                text = if (promoted) {
                    "Таймер тренировки в строке состояния и крупно на экране блокировки"
                } else {
                    "Выключены: тренировка будет обычным уведомлением"
                },
                action = if (promoted) null else ("Включить" to {
                    if (Build.VERSION.SDK_INT < 36 || !context.tryStart(
                            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    ) {
                        context.openNotificationSettings()
                    }
                }),
            )
        }
        Divider()
        CheckRow(
            ok = status.battery,
            title = "Работа в фоне",
            text = if (status.battery) "Без ограничений" else "Система может усыплять FORMA, и сигнал опоздает",
            action = if (status.battery) null else ("Разрешить" to {
                @android.annotation.SuppressLint("BatteryLife")
                val asked = context.tryStart(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                )
                if (!asked && !context.tryStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) context.openAppDetails()
            }),
        )
        if (showInfoRows) {
            oemHelp()?.let { oem ->
                Divider()
                CheckRow(
                    ok = null,
                    title = "Автозапуск на ${oem.brand}",
                    text = oem.hint,
                    action = "Открыть" to {
                        if (oem.screens.none { context.tryStart(Intent().setComponent(it)) }) context.openAppDetails()
                    },
                )
            }
            Divider()
            CheckRow(
                ok = null,
                title = "Экран блокировки",
                text = "Если тренировки не видно на заблокированном экране, включите для FORMA показ уведомлений на экране блокировки.",
                action = "Открыть" to { context.openNotificationSettings() },
            )
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = Palette.Divider)

/**
 * @param ok true — в порядке, false — мешает, null — проверить нельзя, только подсказка
 */
@Composable
private fun CheckRow(ok: Boolean?, title: String, text: String, action: Pair<String, () -> Unit>?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val (icon: ImageVector, tint) = when (ok) {
            true -> Icons.Rounded.CheckCircle to Palette.TextSecondary
            false -> Icons.Rounded.ErrorOutline to Palette.Fat
            null -> Icons.Rounded.Info to Palette.TextHint
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (ok == false) Palette.Fat else Palette.TextSecondary)
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            TonalButton(action.first, action.second)
        }
    }
}

/** Окно настройки сигналов: с экрана тренировки и с главной. */
@Composable
fun SignalSetupDialog(onDismiss: () -> Unit) {
    val status = rememberSignalStatus()
    ConfirmDialog(
        title = "Сигналы на тренировке",
        text = "Чтобы телефон напомнил о следующем подходе при погашенном экране, а время отдыха было видно на экране блокировки:",
        confirm = "Готово",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        dismiss = "Позже",
    ) {
        SignalChecklist(status)
    }
}
