package com.trenapp.ui.screens.profile

import com.trenapp.ui.components.OnCard
import com.trenapp.ui.theme.ControlShape
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.trenapp.domain.FoundSensor
import com.trenapp.domain.HealthPulse
import com.trenapp.domain.HrStatus
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Palette
import com.trenapp.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Откуда брать пульс на кардио: часы через Health Connect и нагрудный датчик по Bluetooth. */
@Composable
fun PulseScreen(onBack: () -> Unit) {
    SubScreen("Пульс", onBack) { item { PulseSources() } }
}

@Composable
private fun PulseSources() {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val health = container.healthPulse
    val monitor = container.heartRate
    val device by container.profileStore.hrDevice.collectAsStateWithLifecycle(initialValue = "" to "")
    val bpm by monitor.bpm.collectAsStateWithLifecycle()
    val link by monitor.status.collectAsStateWithLifecycle()

    var sdk by remember { mutableIntStateOf(health.sdkStatus()) }
    var granted by remember { mutableStateOf(false) }
    // После отказов система своё окно больше не показывает: доступ включается только в самом Health Connect.
    var refused by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sdk = health.sdkStatus()
            granted = health.granted()
        }
    }
    val askHealth = rememberLauncherForActivityResult(HealthPulse.permissionContract()) { set ->
        granted = health.permission in set
        refused = !granted
        // Пульс за кардио последнего месяца, если часы его уже выгрузили.
        if (granted) container.appScope.launch { container.pulse.fillMissing(days = 30) }
    }

    // Пока карточка на экране, датчик подключён: видно, что он работает.
    LifecycleStartEffect(Unit) {
        monitor.testing.value = true
        onStopOrDispose { monitor.testing.value = false }
    }

    var picking by remember { mutableStateOf(false) }
    var forgetting by remember { mutableStateOf(false) }

    Column {
        Text(
            "Средний и максимальный пульс за ходьбу, бег или велотренажёр. Виден в истории тренировок и попадает в выгрузку.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(bottom = 20.dp),
        )
        SourceRow(
            title = "Часы и браслеты",
            band = true,
            text = when {
                sdk == HealthConnectClient.SDK_UNAVAILABLE -> "Health Connect на этом телефоне недоступен"
                sdk == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "Нужен Health Connect: установите или обновите его"
                refused && !granted -> "Доступа нет. Его можно включить в Health Connect: «Разрешения приложений», KuwatUp"
                granted -> "Пульс берётся из Health Connect. Часы выгружают его с задержкой, поэтому он может появиться в истории позже"
                else -> "Через Health Connect: туда пишут пульс Samsung Health, Mi Fitness, Zepp, Huawei Health и другие"
            },
            action = when {
                sdk == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "Установить" to {
                    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${HealthPulse.PACKAGE}&url=healthconnect%3A%2F%2Fonboarding"))
                        .setPackage("com.android.vending")
                    try {
                        context.startActivity(market)
                    } catch (_: Exception) {
                        // Нет ни Маркета, ни браузера: открывать нечем, но и падать незачем.
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${HealthPulse.PACKAGE}"))) }
                    }
                }
                sdk == HealthConnectClient.SDK_AVAILABLE && !granted && refused -> "Открыть" to {
                    try {
                        context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context))
                    } catch (_: Exception) {
                        refused = false
                    }
                }
                sdk == HealthConnectClient.SDK_AVAILABLE && !granted -> "Разрешить" to {
                    try {
                        askHealth.launch(setOf(health.permission))
                    } catch (_: Exception) {
                    }
                }
                else -> null
            },
        )
        val chosen = device.first.isNotEmpty()
        SourceRow(
            title = if (chosen) device.second else "Нагрудный датчик",
            text = when {
                !monitor.supported -> "Bluetooth на этом телефоне недоступен"
                !chosen -> "Polar, Garmin, Coros и другие датчики с Bluetooth. Часы тоже подойдут, если включить на них трансляцию пульса"
                link is HrStatus.NoPermission -> "Нет доступа к Bluetooth: нажмите «Сменить» и разрешите"
                link is HrStatus.BluetoothOff -> "Bluetooth выключен"
                bpm != null -> "Подключён. Во время тренировки пульс виден на кардио и в капсуле у камеры"
                else -> "Ждём сигнал: наденьте датчик. Во время тренировки подключится сам"
            },
            action = when {
                !monitor.supported -> null
                chosen -> "Сменить" to { picking = true }
                else -> "Найти" to { picking = true }
            },
            quiet = if (chosen) "Забыть датчик" to { forgetting = true } else null,
            live = bpm.takeIf { chosen },
        )
    }

    if (picking) {
        SensorPicker(
            onPick = { s ->
                picking = false
                scope.launch {
                    container.profileStore.setHrDevice(s.address, s.name)
                    // Тот же датчик после того, как дали доступ: настройка не поменялась, поэтому подключаем сами.
                    monitor.retry()
                }
            },
            onDismiss = { picking = false },
        )
    }
    if (forgetting) {
        ConfirmDialog(
            title = "Забыть датчик?",
            text = "Пульс с ${device.second} больше не будет записываться. Найти его снова можно здесь же.",
            confirm = "Забыть",
            destructive = true,
            onConfirm = {
                forgetting = false
                scope.launch { container.profileStore.setHrDevice("", "") }
            },
            onDismiss = { forgetting = false },
        )
    }
}

/** Один источник пульса: что это, что с ним сейчас и что можно сделать. */
@Composable
private fun SourceRow(
    title: String,
    text: String,
    action: Pair<String, () -> Unit>?,
    quiet: Pair<String, () -> Unit>? = null,
    live: Int? = null,
    band: Boolean = false,
) {
    SettingsBlock(title, text, band) {
        if (live != null) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Palette.Danger, modifier = Modifier.size(18.dp))
                Text("$live", style = Figure.small.tabular(), color = Palette.Big, modifier = Modifier.padding(start = 8.dp))
                Text("уд/мин", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (action != null || quiet != null) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (action != null) TonalButton(action.first, action.second, compact = true, container = Palette.CardHighest)
                Spacer(Modifier.weight(1f))
                if (quiet != null) QuietLink(quiet.first, quiet.second)
            }
        }
    }
}

/** Поиск датчиков пульса рядом: сначала доступ к Bluetooth, потом список найденного. */
@Composable
private fun SensorPicker(onPick: (FoundSensor) -> Unit, onDismiss: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val monitor = container.heartRate
    var allowed by remember { mutableStateOf(monitor.hasPermission()) }
    var asked by remember { mutableStateOf(false) }
    var btOn by remember { mutableStateOf(monitor.bluetoothOn) }
    var placeOn by remember { mutableStateOf(monitor.locationOn) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        allowed = monitor.hasPermission()
        if (allowed) monitor.retry()
    }
    LaunchedEffect(Unit) {
        if (!allowed) ask.launch(monitor.permissions())
    }
    // Bluetooth могли включить в шторке, не закрывая окно.
    LaunchedEffect(Unit) {
        while (true) {
            btOn = monitor.bluetoothOn
            allowed = monitor.hasPermission()
            placeOn = monitor.locationOn
            delay(1000)
        }
    }
    var found by remember { mutableStateOf(emptyList<FoundSensor>()) }
    var searching by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(allowed, btOn, placeOn, round) {
        if (!allowed || !btOn || !placeOn) return@LaunchedEffect
        searching = true
        // Поиск 30 секунд: дольше держать радио незачем.
        kotlinx.coroutines.withTimeoutOrNull(30_000) {
            monitor.scan().collect { found = it }
        }
        searching = false
    }

    OnCard {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Palette.Card,
            shape = MaterialTheme.shapes.large,
            title = { Text("Датчик пульса", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        !allowed -> {
                            Text(
                                if (asked) "Без доступа к устройствам рядом датчик не найти. Разрешите его в настройках KuwatUp." else "Разрешите доступ к устройствам рядом.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                            )
                            if (asked) {
                                Spacer(Modifier.height(8.dp))
                                TonalButton("Открыть настройки", {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                                })
                            }
                        }
                        btOn && !placeOn -> {
                            Text("Включите геолокацию: без неё Android не показывает датчики рядом.", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            TonalButton("Настройки геолокации", {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                } catch (_: Exception) {
                                }
                            })
                        }
                        !btOn -> {
                            Text("Включите Bluetooth.", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            TonalButton("Настройки Bluetooth", {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                } catch (_: Exception) {
                                }
                            })
                        }
                        else -> {
                            Text(
                                "Наденьте датчик и смочите электроды. Часы переведите в режим трансляции пульса.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            found.forEach { s ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(ControlShape)
                                        .clickable { onPick(s) }
                                        .padding(horizontal = 8.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Palette.Danger, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(s.name, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                                }
                            }
                            if (searching) {
                                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = Palette.TextHint, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Ищем рядом", style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint)
                                }
                            } else {
                                if (found.isEmpty()) {
                                    Text(
                                        "Ничего не нашлось. Проверьте, что датчик надет и не подключён к другому телефону.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Palette.TextHint,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                }
                                TonalButton("Искать снова", { round++ })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Закрыть", color = Palette.TextSecondary) }
            },
        )
    }
}
