package com.trenapp.ui.screens.fasting

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.uncap
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import com.trenapp.data.location.DeviceLocation
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.Manifest
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.Cities
import com.trenapp.domain.City
import com.trenapp.domain.FajrMethod
import com.trenapp.domain.FastPeriod
import com.trenapp.domain.FastSettings
import com.trenapp.domain.FastTimes
import com.trenapp.domain.FastingAdvice
import com.trenapp.domain.Ramadan
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ru get() = I18n.locale
private val dayMonth get() = DateTimeFormatter.ofPattern("d MMMM", ru)
private val dayMonthYear get() = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)

/** Текущее время, обновляется раз в [periodMs]: для обратного отсчёта до ифтара. */
@Composable
fun rememberNow(periodMs: Long = 30_000): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(periodMs) {
        while (true) {
            now = LocalDateTime.now()
            delay(periodMs)
        }
    }
    // Телефон лежал с погашенным экраном: таймер выше стоял, поэтому при возвращении время обновляем сразу.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        now = LocalDateTime.now()
        onPauseOrDispose {}
    }
    return now
}

@Composable
fun rememberFastSettings(): FastSettings {
    val container = appContainer()
    val s by container.profileStore.fastSettings.collectAsStateWithLifecycle(initialValue = FastSettings())
    return s
}

/** «Сухур до 6:31, ифтар в 15:58». */
fun timesLine(t: FastTimes): String = t("Сухур до {0}, ифтар в {1}", FastingAdvice.hm(t.suhoorEnd), FastingAdvice.hm(t.iftar))

/** Что сейчас с постом, одной строкой: заголовок, справа подпись, под ними шкала дня. */
data class FastState(val title: String, val trailing: String?, val progress: Float?)

/** Строка поста для выбранного дня. Без города времени нет: просим выбрать. */
fun fastState(settings: FastSettings, day: LocalDate, now: LocalDateTime): FastState {
    val times = settings.times(day) ?: return FastState(t("Пост"), if (settings.city == null) t("выберите город") else t("нет времени заката"), null)
    if (day != now.toLocalDate()) {
        return FastState(t("Пост"), t("сухур до {0}, ифтар в {1}", FastingAdvice.hm(times.suhoorEnd), FastingAdvice.hm(times.iftar)), null)
    }
    val t = now.toLocalTime()
    return when {
        t < times.suhoorEnd -> FastState(t("Сухур до {0}", FastingAdvice.hm(times.suhoorEnd)), t("осталось {0}", FastingAdvice.left(t, times.suhoorEnd)), null)
        t < times.iftar -> {
            val total = Duration.between(times.suhoorEnd, times.iftar).toMinutes().coerceAtLeast(1)
            val gone = Duration.between(times.suhoorEnd, t).toMinutes().coerceIn(0, total)
            FastState(t("Ифтар в {0}", FastingAdvice.hm(times.iftar)), t("через {0}", FastingAdvice.left(t, times.iftar)), gone.toFloat() / total)
        }
        else -> {
            val tomorrow = day.plusDays(1)
            val next = if (settings.isFastDay(tomorrow.toEpochDay())) settings.times(tomorrow) else null
            FastState(
                t("Ифтар был в {0}", FastingAdvice.hm(times.iftar)),
                next?.let { t("завтра сухур до {0}", FastingAdvice.hm(it.suhoorEnd)) } ?: t("завтра без поста"),
                null,
            )
        }
    }
}

/** Строка поста: луна, «Ифтар в 15:58», справа «через 5 ч 57 мин», под ней тонкая шкала дня. */
@Composable
fun FastLine(state: FastState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            // Без запаса по бокам скругление срезало бы концы шкалы.
            .wideClick(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Palette.Ivory, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            // Не помещаются рядом — подпись уходит под заголовок: время ифтара обрезать нельзя.
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(state.title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(end = 10.dp))
                state.trailing?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
        state.progress?.let {
            Spacer(Modifier.height(6.dp))
            Meter(it, Palette.Ivory, height = 4.dp)
        }
    }
}

/** Настройки поста: город, когда пост, сверка с мечетью. */
@Composable
fun FastingSettingsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val store = container.profileStore
    val s = rememberFastSettings()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var cityPicker by remember { mutableStateOf(false) }
    var methodPicker by remember { mutableStateOf(false) }
    var addPeriod by remember { mutableStateOf(false) }
    var removePeriod by remember { mutableStateOf<FastPeriod?>(null) }
    var mosque by rememberSaveable { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var locateNote by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val ramadan = remember(today) { runCatching { Ramadan.next(today) }.getOrNull() }
    val ramadanAdded = ramadan?.let { r -> s.periods.firstOrNull { it.start == r.start } }

    fun locate() {
        locating = true
        locateNote = null
        scope.launch {
            when (val r = DeviceLocation.find(context)) {
                is DeviceLocation.Result.Found -> store.setFastCity(Cities.locate(r.lat, r.lon))
                DeviceLocation.Result.Off -> locateNote = t("Местоположение выключено в настройках телефона. Включите его или выберите город из списка.")
                DeviceLocation.Result.NotFound -> locateNote = t("Не получилось определить место. Попробуйте ещё раз или выберите город из списка.")
            }
            locating = false
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else locateNote = t("Без доступа к местоположению город выбирается из списка.")
    }

    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
            }
            Text(t("Пост"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = PagePad),
            verticalArrangement = Arrangement.spacedBy(onSheet(12.dp)),
        ) {
            Text(
                t("В дни поста еда — сухур до рассвета и ифтар после заката. Время считается по городу.") + " " +
                    t("При диабете, беременности, кормлении грудью, болезнях почек и постоянных лекарствах сначала посоветуйтесь с врачом."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(bottom = 12.dp - onSheet(12.dp)),
            )
            // Город.
            SoftCard(padding = PaddingValues(top = 6.dp, bottom = 12.dp)) {
                val todayTimes = s.times(today)
                ListRow(
                    title = s.city?.name ?: t("Город не выбран"),
                    subtitle = todayTimes?.let { t("Сегодня: ") + timesLine(it).uncap() }
                        ?: if (s.city == null) {
                            t("Нужен для времени сухура и ифтара")
                        } else {
                            t("Солнце здесь сейчас не заходит или не восходит. Время поста узнайте в местной мечети")
                        },
                    onClick = { cityPicker = true },
                )
                TonalButton(
                    if (locating) t("Определяю место") else t("Определить по местоположению"),
                    {
                        if (DeviceLocation.hasPermission(context)) locate()
                        else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    icon = Icons.Rounded.MyLocation,
                    enabled = !locating,
                    compact = true,
                )
                if (s.city == null) {
                    Text(
                        t("Место берётся один раз и примерно, с точностью около 5 км: по нему считаются рассвет и закат."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                    )
                }
                locateNote?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 8.dp, end = 8.dp))
                }
            }
            // Когда пост.
            SoftCard(padding = PaddingValues(top = 14.dp, bottom = 8.dp)) {
                Text(t("Когда пост"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(
                    t("Отдельный день включается внизу экрана «Питание». Здесь то, что повторяется."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(t("По дням недели"), style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                Spacer(Modifier.height(8.dp))
                // Семь кружков в ряд, как неделя на главной: светлый — день поста.
                Row(Modifier.fillMaxWidth().padding(end = 8.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        val on = d in s.weekdays
                        val name = d.getDisplayName(TextStyle.SHORT, ru).cap()
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Surface(
                                onClick = { scope.launch { store.setFastWeekdays(if (on) s.weekdays - d else s.weekdays + d) } },
                                shape = CircleShape,
                                color = if (on) Palette.Ivory else Palette.CardHighest,
                                contentColor = if (on) Palette.Ground else Palette.Ivory,
                                modifier = Modifier
                                    .size(42.dp)
                                    .semantics {
                                        contentDescription = d.getDisplayName(TextStyle.FULL, ru) + if (on) t(", день поста") else ""
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(name, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(end = 8.dp))
                if (ramadan != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(ramadan.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                            Text(
                                t("{0}. Начало может сдвинуться на день", periodText(ramadan)),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextSecondary,
                            )
                        }
                        if (ramadanAdded != null) {
                            QuietLink(t("Убрать"), { removePeriod = ramadanAdded })
                        } else {
                            TonalButton(t("Добавить"), { scope.launch { store.addFastPeriod(ramadan) } }, compact = true)
                        }
                    }
                }
                s.periods.filter { it.end >= today.toEpochDay() - 30 && it.start != ramadan?.start }.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name.ifBlank { t("Пост") }, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                            Text(periodText(p), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                        QuietLink(t("Убрать"), { removePeriod = p })
                    }
                }
                QuietLink(t("Другие даты подряд"), { addPeriod = true }, Modifier.offset(x = (-6).dp))
            }
            // Сверка с мечетью: метод и поправки нужны редко, поэтому свёрнуты.
            SoftCard(padding = PaddingValues(top = 2.dp, bottom = 2.dp), animated = true) {
                val adjusted = s.method != FajrMethod.DUM_RF || s.suhoorOffsetMin > 0 || s.iftarOffsetMin > 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .clickable { mosque = !mosque }
                        .heightIn(min = 56.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Сверить с мечетью"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                        Text(
                            if (adjusted) t("{0}, сухур −{1} мин, ифтар +{2} мин", s.method.title, s.suhoorOffsetMin, s.iftarOffsetMin)
                            else t("Если время в расписании вашей мечети другое"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                    }
                    Icon(
                        if (mosque) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (mosque) t("Свернуть") else t("Развернуть"),
                        tint = Palette.TextHint,
                    )
                }
                if (mosque) {
                    HorizontalDivider(color = Palette.Divider)
                    ListRow(
                        title = s.method.title,
                        subtitle = t("Рассвет, когда солнце на {0}° под горизонтом", formatAngle(s.method.angle)),
                        onClick = { methodPicker = true },
                    )
                    Column(Modifier.padding(bottom = 8.dp)) {
                        StepperRow(
                            t("Сухур раньше рассвета"),
                            t("{0} мин", s.suhoorOffsetMin),
                            onMinus = { scope.launch { store.setFastOffsets((s.suhoorOffsetMin - 1).coerceAtLeast(0), s.iftarOffsetMin) } },
                            onPlus = { scope.launch { store.setFastOffsets((s.suhoorOffsetMin + 1).coerceAtMost(40), s.iftarOffsetMin) } },
                            canMinus = s.suhoorOffsetMin > 0,
                            canPlus = s.suhoorOffsetMin < 40,
                            valueWidth = 80.dp,
                        )
                        StepperRow(
                            t("Ифтар позже заката"),
                            t("{0} мин", s.iftarOffsetMin),
                            onMinus = { scope.launch { store.setFastOffsets(s.suhoorOffsetMin, (s.iftarOffsetMin - 1).coerceAtLeast(0)) } },
                            onPlus = { scope.launch { store.setFastOffsets(s.suhoorOffsetMin, (s.iftarOffsetMin + 1).coerceAtMost(20)) } },
                            canMinus = s.iftarOffsetMin > 0,
                            canPlus = s.iftarOffsetMin < 20,
                            valueWidth = 80.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (cityPicker) {
        CityPickerDialog(
            current = s.city,
            onPick = { c ->
                cityPicker = false
                locateNote = null
                scope.launch { store.setFastCity(c) }
            },
            onDismiss = { cityPicker = false },
        )
    }
    if (methodPicker) {
        MethodDialog(s.method, onPick = { m ->
            methodPicker = false
            scope.launch { store.setFastMethod(m) }
        }, onDismiss = { methodPicker = false })
    }
    if (addPeriod) {
        PeriodDialog(onPick = { p ->
            addPeriod = false
            scope.launch { store.addFastPeriod(p) }
        }, onDismiss = { addPeriod = false })
    }
    removePeriod?.let { p ->
        ConfirmDialog(
            title = t("Убрать период?"),
            text = t("{0}, {1}. Отметки дней из него пропадут, записи в дневнике останутся.", p.name.ifBlank { t("Пост") }, periodText(p)),
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                removePeriod = null
                scope.launch { store.removeFastPeriod(p) }
            },
            onDismiss = { removePeriod = null },
        )
    }
}

private fun formatAngle(a: Double): String = if (a % 1.0 == 0.0) a.toInt().toString() else a.toString().replace('.', I18n.comma)

fun periodText(p: FastPeriod): String {
    val a = LocalDate.ofEpochDay(p.start)
    val b = LocalDate.ofEpochDay(p.end)
    return if (a.year == b.year) "${a.format(dayMonth)} – ${b.format(dayMonthYear)}" else "${a.format(dayMonthYear)} – ${b.format(dayMonthYear)}"
}

@Composable
private fun CityPickerDialog(current: City?, onPick: (City) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf(false) }
    var lat by remember { mutableStateOf(current?.lat?.toString().orEmpty()) }
    var lon by remember { mutableStateOf(current?.lon?.toString().orEmpty()) }
    val found = remember(query) { Cities.search(query) }
    OnCard {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Palette.Card,
            shape = MaterialTheme.shapes.large,
            title = { Text(if (custom) t("Свои координаты") else t("Город"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
            text = {
                if (custom) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            t("Широта и долгота в градусах, например 55,75 и 37,62. Их можно взять в картах: долгое нажатие на точку."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                        CoordField(t("Широта"), lat) { lat = it }
                        CoordField(t("Долгота"), lon) { lon = it }
                    }
                } else {
                    Column {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            placeholder = { Text(t("Найти город"), color = Palette.TextHint) },
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(Modifier.heightIn(max = 340.dp)) {
                            items(found, key = { it.ru }) { c ->
                                val selected = current != null && Cities.isNear(current, c)
                                Surface(onClick = { onPick(c) }, color = if (selected) Palette.CardHighest else Palette.CardHigh, shape = ControlShape) {
                                    Text(
                                        c.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Palette.Ivory,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                                    )
                                }
                            }
                            if (found.isEmpty()) {
                                item {
                                    Text(
                                        t("Такого города нет в списке. Выберите ближайший или введите координаты."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Palette.TextSecondary,
                                        modifier = Modifier.padding(vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (custom) {
                    val la = lat.replace(',', '.').toDoubleOrNull()
                    val lo = lon.replace(',', '.').toDoubleOrNull()
                    val ok = la != null && lo != null && la in -70.0..70.0 && lo in -180.0..180.0
                    TextButton(onClick = { if (ok) onPick(Cities.custom(la!!, lo!!)) }, enabled = ok) {
                        Text(t("Готово"), color = if (ok) Palette.Lime else Palette.TextHint)
                    }
                } else {
                    TextButton(onClick = { custom = true }) { Text(t("Свои координаты"), color = Palette.TextSecondary) }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (custom) custom = false else onDismiss() }) {
                    Text(if (custom) t("К списку") else t("Отмена"), color = Palette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun CoordField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' || it == '-' }.take(10)) },
        singleLine = true,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Palette.Ivory,
    unfocusedTextColor = Palette.Ivory,
    focusedBorderColor = Palette.TextSecondary,
    unfocusedBorderColor = Palette.CardHighest,
    cursorColor = Palette.Ivory,
    focusedLabelColor = Palette.TextSecondary,
    unfocusedLabelColor = Palette.TextHint,
)

@Composable
private fun MethodDialog(current: FajrMethod, onPick: (FajrMethod) -> Unit, onDismiss: () -> Unit) {
    OnCard {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Palette.Card,
            shape = MaterialTheme.shapes.large,
            title = { Text(t("Как считать рассвет"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
            text = {
                Column {
                    Text(
                        t("Духовные управления считают рассвет при разном положении солнца. Выберите то, по которому составлено расписание вашей мечети."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    FajrMethod.entries.forEach { m ->
                        Surface(onClick = { onPick(m) }, color = Palette.CardHigh, shape = ControlShape) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = m == current,
                                    onClick = { onPick(m) },
                                    colors = RadioButtonDefaults.colors(selectedColor = Palette.Ivory, unselectedColor = Palette.TextHint),
                                )
                                Column {
                                    Text(m.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                                    Text("${formatAngle(m.angle)}°", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text(t("Закрыть"), color = Palette.TextSecondary) } },
        )
    }
}

@Composable
private fun PeriodDialog(onPick: (FastPeriod) -> Unit, onDismiss: () -> Unit) {
    com.trenapp.ui.components.DateRangeDialog(
        title = t("Дни поста"),
        confirm = t("Добавить"),
        onPick = { from, to -> onPick(FastPeriod(from, to, k("Пост"))) },
        onDismiss = onDismiss,
    )
}

/** Кнопка «Пост» у даты: включает или снимает пост на выбранный день. Включена — светлая. */
@Composable
fun FastDayPill(fasting: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = if (fasting) Palette.Ivory else Palette.Card,
        contentColor = if (fasting) Palette.Ground else Palette.TextSecondary,
        modifier = Modifier
            .heightIn(min = 32.dp)
            .semantics { contentDescription = if (fasting) t("День поста, снять отметку") else t("Отметить день постом") },
    ) {
        Row(Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(t("Пост"), style = MaterialTheme.typography.labelLarge)
        }
    }
}
