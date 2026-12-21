package com.trenapp.ui.screens.fasting

import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", ru)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)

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
fun timesLine(t: FastTimes): String = "Сухур до ${FastingAdvice.hm(t.suhoorEnd)}, ифтар в ${FastingAdvice.hm(t.iftar)}"

/** Что сейчас с постом, одной строкой: заголовок, справа подпись, под ними шкала дня. */
data class FastState(val title: String, val trailing: String?, val progress: Float?)

/** Строка поста для выбранного дня. Без города времени нет: просим выбрать. */
fun fastState(settings: FastSettings, day: LocalDate, now: LocalDateTime): FastState {
    val times = settings.times(day) ?: return FastState("Пост", "выберите город", null)
    if (day != now.toLocalDate()) {
        return FastState("Пост", "сухур до ${FastingAdvice.hm(times.suhoorEnd)}, ифтар в ${FastingAdvice.hm(times.iftar)}", null)
    }
    val t = now.toLocalTime()
    return when {
        t < times.suhoorEnd -> FastState("Сухур до ${FastingAdvice.hm(times.suhoorEnd)}", "осталось ${FastingAdvice.left(t, times.suhoorEnd)}", null)
        t < times.iftar -> {
            val total = Duration.between(times.suhoorEnd, times.iftar).toMinutes().coerceAtLeast(1)
            val gone = Duration.between(times.suhoorEnd, t).toMinutes().coerceIn(0, total)
            FastState("Ифтар в ${FastingAdvice.hm(times.iftar)}", "через ${FastingAdvice.left(t, times.iftar)}", gone.toFloat() / total)
        }
        else -> {
            val tomorrow = day.plusDays(1)
            val next = if (settings.isFastDay(tomorrow.toEpochDay())) settings.times(tomorrow) else null
            FastState(
                "Ифтар был в ${FastingAdvice.hm(times.iftar)}",
                next?.let { "завтра сухур до ${FastingAdvice.hm(it.suhoorEnd)}" } ?: "завтра без поста",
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Palette.Ivory, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(state.title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, maxLines = 1, modifier = Modifier.weight(1f))
            state.trailing?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 1)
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
                DeviceLocation.Result.Off -> locateNote = "Местоположение выключено в настройках телефона. Включите его или выберите город из списка."
                DeviceLocation.Result.NotFound -> locateNote = "Не получилось определить место. Попробуйте ещё раз или выберите город из списка."
            }
            locating = false
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else locateNote = "Без доступа к местоположению город выбирается из списка."
    }

    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
            }
            Text("Пост", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        }
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "В дни поста еда — сухур до рассвета и ифтар после заката. Время считается по городу.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Город.
            SoftCard(padding = PaddingValues(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 12.dp)) {
                val todayTimes = s.times(today)
                ListRow(
                    title = s.city?.name ?: "Город не выбран",
                    subtitle = todayTimes?.let { "Сегодня: " + timesLine(it).replaceFirstChar { c -> c.lowercase() } }
                        ?: "Нужен для времени сухура и ифтара",
                    onClick = { cityPicker = true },
                )
                TonalButton(
                    if (locating) "Определяю место" else "Определить по местоположению",
                    {
                        if (DeviceLocation.hasPermission(context)) locate()
                        else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    Modifier.padding(start = 4.dp),
                    icon = Icons.Rounded.MyLocation,
                    enabled = !locating,
                    compact = true,
                )
                locateNote?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 8.dp))
                }
            }
            // Когда пост.
            SoftCard(padding = PaddingValues(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
                Text("Когда пост", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(
                    "Отдельный день отмечается кнопкой «Пост» на экране «Питание». Здесь то, что повторяется.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text("По дням недели", style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                Spacer(Modifier.height(8.dp))
                // Семь кружков в ряд, как неделя на главной: светлый — день поста.
                Row(Modifier.fillMaxWidth().padding(end = 8.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        val on = d in s.weekdays
                        val name = d.getDisplayName(TextStyle.SHORT, ru).replaceFirstChar { it.uppercase() }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Surface(
                                onClick = { scope.launch { store.setFastWeekdays(if (on) s.weekdays - d else s.weekdays + d) } },
                                shape = CircleShape,
                                color = if (on) Palette.Ivory else Palette.CardHighest,
                                contentColor = if (on) Palette.Ground else Palette.Ivory,
                                modifier = Modifier
                                    .size(42.dp)
                                    .semantics {
                                        contentDescription = d.getDisplayName(TextStyle.FULL, ru) + if (on) ", день поста" else ""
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
                                "${periodText(ramadan)}. Начало может сдвинуться на день",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextSecondary,
                            )
                        }
                        if (ramadanAdded != null) {
                            QuietLink("Убрать", { removePeriod = ramadanAdded })
                        } else {
                            TonalButton("Добавить", { scope.launch { store.addFastPeriod(ramadan) } }, compact = true)
                        }
                    }
                }
                s.periods.filter { it.end >= today.toEpochDay() - 30 && it.start != ramadan?.start }.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name.ifBlank { "Пост" }, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                            Text(periodText(p), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                        QuietLink("Убрать", { removePeriod = p })
                    }
                }
                QuietLink("Другие даты подряд", { addPeriod = true }, Modifier.offset(x = (-6).dp))
            }
            // Сверка с мечетью: метод и поправки нужны редко, поэтому свёрнуты.
            SoftCard(Modifier.animateContentSize(), padding = PaddingValues(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)) {
                val adjusted = s.method != FajrMethod.DUM_RF || s.suhoorOffsetMin > 0 || s.iftarOffsetMin > 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { mosque = !mosque }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Сверить с мечетью", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                        Text(
                            if (adjusted) "${s.method.title}, сухур −${s.suhoorOffsetMin} мин, ифтар +${s.iftarOffsetMin} мин"
                            else "Если время в расписании вашей мечети другое",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                    }
                    Icon(
                        if (mosque) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (mosque) "Свернуть" else "Развернуть",
                        tint = Palette.TextHint,
                    )
                }
                if (mosque) {
                    HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
                    ListRow(
                        title = s.method.title,
                        subtitle = "Рассвет, когда солнце на ${formatAngle(s.method.angle)}° под горизонтом",
                        onClick = { methodPicker = true },
                    )
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)) {
                        StepperRow(
                            "Сухур раньше рассвета",
                            "${s.suhoorOffsetMin} мин",
                            onMinus = { scope.launch { store.setFastOffsets((s.suhoorOffsetMin - 1).coerceAtLeast(0), s.iftarOffsetMin) } },
                            onPlus = { scope.launch { store.setFastOffsets((s.suhoorOffsetMin + 1).coerceAtMost(40), s.iftarOffsetMin) } },
                            canMinus = s.suhoorOffsetMin > 0,
                            canPlus = s.suhoorOffsetMin < 40,
                            valueWidth = 80.dp,
                        )
                        StepperRow(
                            "Ифтар позже заката",
                            "${s.iftarOffsetMin} мин",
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
            title = "Убрать период?",
            text = "${p.name.ifBlank { "Пост" }}, ${periodText(p)}. Отметки дней из него пропадут, записи в дневнике останутся.",
            confirm = "Убрать",
            destructive = true,
            onConfirm = {
                removePeriod = null
                scope.launch { store.removeFastPeriod(p) }
            },
            onDismiss = { removePeriod = null },
        )
    }
}

private fun formatAngle(a: Double): String = if (a % 1.0 == 0.0) a.toInt().toString() else a.toString().replace('.', ',')

fun periodText(p: FastPeriod): String {
    val a = LocalDate.ofEpochDay(p.start)
    val b = LocalDate.ofEpochDay(p.end)
    return if (a.year == b.year) "${a.format(dayMonth)} — ${b.format(dayMonthYear)}" else "${a.format(dayMonthYear)} — ${b.format(dayMonthYear)}"
}

@Composable
private fun CityPickerDialog(current: City?, onPick: (City) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf(false) }
    var lat by remember { mutableStateOf(current?.lat?.toString().orEmpty()) }
    var lon by remember { mutableStateOf(current?.lon?.toString().orEmpty()) }
    val found = remember(query) { Cities.search(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.CardHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (custom) "Свои координаты" else "Город", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
        text = {
            if (custom) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Широта и долгота в градусах, например 55,75 и 37,62. Их можно взять в картах: долгое нажатие на точку.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                    CoordField("Широта", lat) { lat = it }
                    CoordField("Долгота", lon) { lon = it }
                }
            } else {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Найти город", color = Palette.TextHint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        items(found, key = { it.name }) { c ->
                            val selected = current != null && Cities.isNear(current, c)
                            Surface(onClick = { onPick(c) }, color = if (selected) Palette.CardHighest else Palette.CardHigh, shape = RoundedCornerShape(12.dp)) {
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
                                    "Такого города нет в списке. Выберите ближайший или введите координаты.",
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
                    Text("Готово", color = if (ok) Palette.Lime else Palette.TextHint)
                }
            } else {
                TextButton(onClick = { custom = true }) { Text("Свои координаты", color = Palette.TextSecondary) }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (custom) custom = false else onDismiss() }) {
                Text(if (custom) "К списку" else "Отмена", color = Palette.TextSecondary)
            }
        },
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.CardHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Как считать рассвет", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
        text = {
            Column {
                Text(
                    "Духовные управления считают рассвет при разном положении солнца. Выберите то, по которому составлено расписание вашей мечети.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                FajrMethod.entries.forEach { m ->
                    Surface(onClick = { onPick(m) }, color = Palette.CardHigh, shape = RoundedCornerShape(12.dp)) {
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = Palette.TextSecondary) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodDialog(onPick: (FastPeriod) -> Unit, onDismiss: () -> Unit) {
    val state = remember {
        DateRangePickerState(locale = ru)
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            val a = state.selectedStartDateMillis
            val b = state.selectedEndDateMillis ?: a
            TextButton(
                onClick = {
                    if (a != null && b != null) {
                        val d1 = Instant.ofEpochMilli(a).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        val d2 = Instant.ofEpochMilli(b).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        onPick(FastPeriod(minOf(d1, d2), maxOf(d1, d2), "Пост"))
                    }
                },
                enabled = a != null,
            ) { Text("Добавить", color = if (a != null) Palette.Lime else Palette.TextHint) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Palette.TextSecondary) } },
        colors = DatePickerDefaults.colors(containerColor = Palette.CardHigh),
    ) {
        DateRangePicker(
            state = state,
            showModeToggle = false,
            title = {
                Text(
                    "Дни поста",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                )
            },
            headline = {
                val a = state.selectedStartDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                val b = state.selectedEndDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                Text(
                    when {
                        a == null -> "Первый день"
                        b == null -> "${a.format(dayMonth)} — последний день"
                        else -> "${a.format(dayMonth)} — ${b.format(dayMonth)}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Palette.Ivory,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                )
            },
            modifier = Modifier.heightIn(max = 520.dp),
        )
    }
}

/** Кнопка «Пост» у даты: включает или снимает пост на выбранный день. Включена — светлая. */
@Composable
fun FastDayPill(fasting: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (fasting) Palette.Ivory else Palette.Card,
        contentColor = if (fasting) Palette.Ground else Palette.TextSecondary,
        modifier = Modifier
            .heightIn(min = 32.dp)
            .semantics { contentDescription = if (fasting) "День поста, снять отметку" else "Отметить день постом" },
    ) {
        Row(Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Пост", style = MaterialTheme.typography.labelLarge)
        }
    }
}
