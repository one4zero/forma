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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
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
    /** Канал «идёт тренировка» (со значком или без) не выключен. */
    val liveChannel: Boolean,
    /**
     * Android 16: можно показывать тренировку как Live Update. null — система старее или оболочка
     * их не поддерживает (vivo показывает в Origin Island только приложения из своего списка).
     */
    val promoted: Boolean?,
    /** Система не ограничивает приложение в фоне. */
    val battery: Boolean,
    /** Разрешён показ поверх других приложений: капсула с таймером у камеры. */
    val overlay: Boolean,
    /** Что человек отметил сам: «battery», «autostart», «lockscreen». */
    val marked: Set<String> = emptySet(),
    /** Значок в строке состояния включён: уведомление ведёт служба, иначе оно только в шторке. */
    val liveIcon: Boolean = true,
) {
    /** Работа в фоне: по системе или по отметке человека (у vivo и похожих система этого не видит). */
    val batteryOk: Boolean get() = battery || MARK_BATTERY in marked

    /** Без этого сигнал об отдыхе в свёрнутом приложении не придёт или опоздает. */
    val essentialOk: Boolean get() = notifications && restChannel && batteryOk

    companion object {
        const val MARK_BATTERY = "battery"
        const val MARK_AUTOSTART = "autostart"
        const val MARK_LOCKSCREEN = "lockscreen"
    }
}

/** vivo и iQOO: Live Updates в системе есть, но сторонним приложениям всегда закрыты. */
private val promotionBlocked: Boolean
    get() = Build.MANUFACTURER.lowercase().let { it.contains("vivo") || it.contains("iqoo") }

fun readSignalStatus(
    context: Context,
    sound: Boolean,
    vibration: Boolean,
    marked: Set<String> = emptySet(),
    liveIcon: Boolean = true,
): SignalStatus {
    val nm = context.getSystemService(NotificationManager::class.java)
    val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    fun channelOn(id: String) = nm?.getNotificationChannel(id)?.importance != NotificationManager.IMPORTANCE_NONE
    val restId = Signals.channelFor(sound, vibration)
    val power = context.getSystemService(PowerManager::class.java)
    return SignalStatus(
        notifications = enabled,
        restChannel = channelOn(restId),
        liveChannel = channelOn(if (liveIcon) WorkoutLive.CHANNEL else WorkoutLive.CHANNEL_QUIET),
        // Без значка тренировка в Live Updates не просится.
        promoted = if (enabled && liveIcon && !promotionBlocked) WorkoutLive.canPromote(context) else null,
        battery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true,
        overlay = Settings.canDrawOverlays(context),
        marked = marked,
        liveIcon = liveIcon,
    )
}

/**
 * Текущее состояние; null — настройки ещё читаются, и судить рано. Пока экран открыт, перечитывается раз в секунду: человек мог что-то включить
 * в настройках, а некоторые оболочки возвращают в приложение без обычного «возобновления».
 */
@Composable
fun rememberSignalStatus(): SignalStatus? {
    val container = appContainer()
    val context = LocalContext.current
    val prefs = container.profileStore.signals.collectAsStateWithLifecycle(initialValue = null).value ?: return null
    val marked = container.profileStore.signalsMarked.collectAsStateWithLifecycle(initialValue = null).value ?: return null
    val liveIcon = container.profileStore.liveIconOn.collectAsStateWithLifecycle(initialValue = null).value ?: return null
    fun read() = readSignalStatus(context, prefs.first, prefs.second, marked, liveIcon)
    var status by remember(prefs, marked, liveIcon) { mutableStateOf(read()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, prefs, marked, liveIcon) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                status = read()
                delay(1000)
            }
        }
    }
    return status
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
            "Разрешите KuwatUp автозапуск и работу в фоне, а в настройках батареи для KuwatUp выберите режим без ограничений.",
            listOf(
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity"),
            ),
        )
        m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemHelp(
            "Xiaomi",
            "Включите для KuwatUp автозапуск, а в контроле активности выберите «Нет ограничений».",
            listOf(c("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        )
        m.contains("huawei") -> OemHelp(
            "Huawei",
            "В запуске приложений отключите для KuwatUp автоматическое управление и разрешите работу в фоне.",
            listOf(
                c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ),
        )
        m.contains("honor") -> OemHelp(
            "Honor",
            "В запуске приложений отключите для KuwatUp автоматическое управление и разрешите работу в фоне.",
            listOf(c("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
        )
        m.contains("oppo") || m.contains("realme") || m.contains("oneplus") -> OemHelp(
            Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            "Разрешите KuwatUp автозапуск и работу в фоне.",
            listOf(
                c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                c("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                c("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ),
        )
        m.contains("samsung") -> OemHelp("Samsung", "В настройках батареи для KuwatUp выберите «Без ограничений».", emptyList())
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

internal fun Context.openOverlaySettings() {
    if (!tryStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))) openAppDetails()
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
fun SignalChecklist(status: SignalStatus, showInfoRows: Boolean = true, overlayRow: Boolean = true) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    var askedBefore by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Отказались второй раз — система больше не спросит: дальше только через настройки. После первого отказа не настаиваем.
        if (!granted && askedBefore) context.openNotificationSettings()
    }

    fun allowNotifications() {
        val activity = context as? Activity
        scope.launch {
            val asked = container.profileStore.askedNotifications()
            val canAsk = Build.VERSION.SDK_INT >= 33 &&
                (!asked || activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true)
            if (canAsk) {
                container.profileStore.setAskedNotifications()
                askedBefore = asked
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.openNotificationSettings()
            }
        }
    }

    fun mark(key: String, on: Boolean) {
        scope.launch { container.profileStore.setSignalMarked(key, on) }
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
                text = "Выключен в настройках уведомлений KuwatUp",
                action = "Включить" to {
                    context.openNotificationSettings(Signals.channelFor(prefs.first, prefs.second))
                },
            )
        }
        if (status.notifications && !status.liveChannel) {
            Divider()
            CheckRow(
                ok = false,
                title = if (status.liveIcon) "Тренировка на экране блокировки" else "Тренировка в шторке",
                text = if (status.liveIcon) "Уведомление «Идёт тренировка» выключено" else "Уведомление «Идёт тренировка, без значка» выключено",
                action = "Включить" to {
                    context.openNotificationSettings(if (status.liveIcon) WorkoutLive.CHANNEL else WorkoutLive.CHANNEL_QUIET)
                },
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
        if (overlayRow) Divider()
        if (overlayRow) CheckRow(
            ok = status.overlay,
            optional = true,
            title = "Таймер у камеры",
            text = if (status.overlay) {
                "Пока приложение свёрнуто, отдых виден в капсуле у камеры"
            } else {
                "Разрешите показ поверх других приложений: отдых будет виден у камеры, пока приложение свёрнуто"
            },
            action = if (status.overlay) null else ("Разрешить" to { context.openOverlaySettings() }),
        )
        Divider()
        val batteryMarked = !status.battery && SignalStatus.MARK_BATTERY in status.marked
        CheckRow(
            ok = status.batteryOk,
            title = "Работа в фоне",
            text = when {
                status.battery -> "Без ограничений"
                batteryMarked -> "Отмечено вами"
                else -> "Система может усыплять KuwatUp, и сигнал опоздает"
            },
            action = if (status.battery) null else ((if (batteryMarked) "Открыть" else "Разрешить") to {
                @android.annotation.SuppressLint("BatteryLife")
                val asked = !batteryMarked && context.tryStart(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                )
                if (!asked && !context.tryStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) context.openAppDetails()
            }),
            quiet = when {
                status.battery -> null
                batteryMarked -> "Снять отметку" to { mark(SignalStatus.MARK_BATTERY, false) }
                // Оболочка может хранить своё «без ограничений», которого система не видит.
                else -> "Уже разрешил" to { mark(SignalStatus.MARK_BATTERY, true) }
            },
        )
        if (showInfoRows) {
            oemHelp()?.let { oem ->
                Divider()
                ManualRow(
                    done = SignalStatus.MARK_AUTOSTART in status.marked,
                    title = "Автозапуск на ${oem.brand}",
                    text = oem.hint,
                    onOpen = { if (oem.screens.none { context.tryStart(Intent().setComponent(it)) }) context.openAppDetails() },
                    onMark = { mark(SignalStatus.MARK_AUTOSTART, it) },
                )
            }
            Divider()
            ManualRow(
                done = SignalStatus.MARK_LOCKSCREEN in status.marked,
                title = "Экран блокировки",
                text = "Если тренировки не видно на заблокированном экране, включите для KuwatUp показ уведомлений на экране блокировки.",
                onOpen = { context.openNotificationSettings() },
                onMark = { mark(SignalStatus.MARK_LOCKSCREEN, it) },
            )
        }
    }
}

/** Настройка, которую приложение проверить не может: человек отмечает её сам. */
@Composable
private fun ManualRow(done: Boolean, title: String, text: String, onOpen: () -> Unit, onMark: (Boolean) -> Unit) {
    CheckRow(
        ok = if (done) true else null,
        title = title,
        text = if (done) "Отмечено вами" else text,
        action = "Открыть" to onOpen,
        quiet = if (done) "Снять отметку" to { onMark(false) } else "Сделано" to { onMark(true) },
    )
}

@Composable
private fun Divider() = HorizontalDivider(color = Palette.Divider)

/**
 * @param ok true — в порядке, false — мешает, null — проверить нельзя, только подсказка
 * @param optional не обязательно: не выделяется как проблема
 * @param quiet тихая ссылка под текстом: «Сделано», «Уже разрешил»
 */
@Composable
private fun CheckRow(
    ok: Boolean?,
    title: String,
    text: String,
    action: Pair<String, () -> Unit>?,
    optional: Boolean = false,
    quiet: Pair<String, () -> Unit>? = null,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val warn = ok == false && !optional
        val (icon: ImageVector, tint) = when {
            ok == true -> Icons.Rounded.CheckCircle to Palette.TextSecondary
            warn -> Icons.Rounded.ErrorOutline to Palette.Fat
            else -> Icons.Rounded.Info to Palette.TextHint
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (warn) Palette.Fat else Palette.TextSecondary)
            if (quiet != null) {
                Text(
                    quiet.first,
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.TextHint,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = quiet.second)
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                )
            }
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            TonalButton(action.first, action.second, compact = true, container = Palette.CardHighest)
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
        if (status != null) SignalChecklist(status)
    }
}
