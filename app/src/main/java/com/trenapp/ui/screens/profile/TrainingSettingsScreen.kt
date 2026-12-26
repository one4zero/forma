package com.trenapp.ui.screens.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.WorkoutLive
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

private val restOptions = listOf(60, 90, 120, 180)

internal fun restLabel(sec: Int) = if (sec % 60 == 0) "${sec / 60} мин" else "${sec / 60}:${"%02d".format(sec % 60)}"

/** Всё, что касается хода тренировки: сигналы, отдых, что видно вне приложения. */
@Composable
fun TrainingSettingsScreen(onBack: () -> Unit) {
    val store = appContainer().profileStore
    val status = rememberSignalStatus()
    val signals by store.signals.collectAsStateWithLifecycle(initialValue = null)
    val profile by store.profile.collectAsStateWithLifecycle(initialValue = null)
    val capsule by store.capsuleOn.collectAsStateWithLifecycle(initialValue = null)
    val liveIcon by store.liveIconOn.collectAsStateWithLifecycle(initialValue = null)
    SubScreen("Тренировка", onBack) {
        // Пока настройки читаются, ничего не рисуем: иначе выключатели мелькнули бы не в том положении.
        val s = status ?: return@SubScreen
        val on = signals ?: return@SubScreen
        val p = profile ?: return@SubScreen
        val c = capsule ?: return@SubScreen
        val icon = liveIcon ?: return@SubScreen
        item { SignalsBlock(s, on) }
        item { RestBlock(p.restTimerSec) }
        item { OutsideBlock(s, c, icon) }
    }
}

/** Звук и вибрация в конце отдыха и когда вышло время планки. */
@Composable
private fun SignalsBlock(status: SignalStatus, signals: Pair<Boolean, Boolean>) {
    val container = appContainer()
    val scope = rememberCoroutineScope()

    SettingsBlock("Сигналы", "Конец отдыха и времени планки, даже если приложение свёрнуто или экран погашен.", band = true) {
        SwitchRow("Звук", "Короткий сигнал, за 10 секунд тихий", signals.first) { on -> scope.launch { container.profileStore.setSound(on) } }
        Hairline()
        SwitchRow("Вибрация", null, signals.second) { on -> scope.launch { container.profileStore.setVibration(on) } }
        Hairline()
        // Когда всё нужное включено, список свёрнут в одну строку.
        var open by rememberSaveable { mutableStateOf<Boolean?>(null) }
        val expanded = open ?: !status.essentialOk
        Row(
            Modifier
                .fillMaxWidth()
                .wideClick(label = if (expanded) "Свернуть" else "Развернуть") { open = !expanded }
                .heightIn(min = 56.dp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Чтобы сигнал точно пришёл", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Text(
                    if (status.essentialOk) "Всё нужное включено" else "Есть что включить",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.essentialOk) Palette.TextSecondary else Palette.Fat,
                )
            }
            Icon(
                if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Palette.TextHint,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) SignalChecklist(status, overlayRow = false)
    }
}

@Composable
private fun RestBlock(restSec: Int) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    SettingsBlock("Отдых между подходами", "Для свободных тренировок. В программе отдых задан у каждого упражнения.") {
        SegmentedPills(
            options = restOptions.map(::restLabel),
            selected = restOptions.indexOf(restSec),
            onSelect = { i -> scope.launch { container.profileStore.setRestTimer(restOptions[i]) } },
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

/** Что видно, пока идёт тренировка, а открыто другое приложение. */
@Composable
private fun OutsideBlock(status: SignalStatus, capsule: Boolean, liveIcon: Boolean) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shown = status.overlay && capsule

    SettingsBlock("Когда приложение свёрнуто", null, band = true) {
        SwitchRow(
            "Таймер у камеры",
            if (status.overlay) "Отдых в небольшой капсуле вверху экрана" else "Отдых в капсуле вверху экрана. Понадобится разрешение «Поверх других приложений»",
            shown,
        ) { on ->
            scope.launch { container.profileStore.setCapsule(on) }
            if (on && !status.overlay) context.openOverlaySettings()
        }
        if (shown) {
            // Это уведомление шлёт сама система, и приложение убрать его не может: подсказываем, где оно скрывается.
            Text(
                "Android при этом пишет «KuwatUp поверх других приложений». Чтобы скрыть, зажмите это уведомление в шторке.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
                modifier = Modifier.padding(end = 56.dp, bottom = 10.dp),
            )
        }
        Hairline()
        SwitchRow(
            "Значок в строке состояния",
            if (liveIcon) "Виден слева вверху, пока идёт тренировка" else "Тренировка только в шторке, одной строкой",
            liveIcon,
        ) { on ->
            scope.launch {
                container.profileStore.setLiveIcon(on)
                WorkoutLive.refresh(context)
            }
        }
    }
}

/** Переключается нажатием на всю строку, а не только на сам переключатель. */
@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Ground,
                checkedTrackColor = Palette.Ivory,
                uncheckedThumbColor = Palette.TextSecondary,
                uncheckedTrackColor = Palette.CardHighest,
                uncheckedBorderColor = Palette.CardHighest,
            ),
        )
    }
}
