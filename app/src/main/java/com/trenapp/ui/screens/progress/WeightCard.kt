package com.trenapp.ui.screens.progress

import com.trenapp.i18n.I18n
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.OnCard
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.theme.AxisStyle
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.BodyChange
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.PaceVerdict
import com.trenapp.domain.WeighIn
import com.trenapp.domain.WeightTrend
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.DayPills
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.underColor
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val ru get() = I18n.locale
private val shortDate get() = DateTimeFormatter.ofPattern("d MMM", ru)
private val longDate get() = DateTimeFormatter.ofPattern(I18n.fullDate, ru)
private val periods get() = listOf(t("Месяц"), t("3 месяца"), t("Всё"))
private val periodDays = listOf(30L, 90L, null)

internal fun List<BodyMetricEntity>.weighIns(): List<WeighIn> = mapNotNull { w -> w.weight?.let { WeighIn(w.epochDay, it) } }

/** «минус 1,5 за 22 дня»: изменение за последний месяц взвешиваний; null — сравнивать не с чем. */
fun weightChange(weights: List<BodyMetricEntity>, today: Long): String? {
    val recent = WeightTrend.recent(weights.weighIns(), today)
    if (recent.size < 2) return null
    val last = recent.last()
    val from = recent.first()
    val days = (last.epochDay - from.epochDay).toInt()
    val diff = ((last.kg - from.kg) * 10).roundToInt() / 10.0
    val span = t("за {0} {1}", days, plural(days, "день", "дня", "дней"))
    return when {
        diff > 0 -> t("плюс {0} {1}", formatKg(diff), span)
        diff < 0 -> t("минус {0} {1}", formatKg(abs(diff)), span)
        else -> t("без изменений {0}", span)
    }
}

/** Экран «Вес тела»: график, темп относительно цели и все взвешивания. */
@Composable
fun WeightScreen(onBack: () -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = null)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        BackBar(onBack)
        val p = profile
        val w = weights
        if (p != null && w != null) WeightCard(p, w, Modifier.padding(start = PagePad, end = PagePad, bottom = 32.dp))
    }
}

/** Вес тела: значение, график с подписями, темп относительно цели, запись и история. */
@Composable
fun WeightCard(profile: UserProfile, weights: List<BodyMetricEntity>, modifier: Modifier = Modifier) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var period by rememberSaveable { mutableIntStateOf(0) }
    var logOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }

    val all = weights.mapNotNull { w -> w.weight?.let { WeighIn(w.epochDay, it) } }
    val today = com.trenapp.ui.screens.fasting.rememberNow(60_000).toLocalDate().toEpochDay()
    // Период отсчитываем от последнего взвешивания, если оно недавнее: так же считает строка на «Прогрессе»,
    // иначе два экрана рядом давали бы разный ответ.
    val end = all.lastOrNull()?.epochDay?.takeIf { today - it <= 14 } ?: today
    val shown = periodDays[period]?.let { days -> all.filter { it.epochDay >= end - days } } ?: all
    val latest = all.lastOrNull()
    val current = latest?.kg ?: profile.weightKg

    SoftCard(modifier, line = false, padding = PaddingValues(0.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Вес тела"), style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            if (all.isNotEmpty()) {
                IconButton(onClick = { historyOpen = true }) {
                    Icon(Icons.Rounded.History, contentDescription = t("Все взвешивания"), tint = Palette.TextSecondary)
                }
            }
            TonalButton(t("Записать"), { logOpen = true }, icon = Icons.Rounded.Add, compact = true)
        }
        val change = if (all.size >= 2 && shown.size >= 2) shown.last().kg - shown.first().kg else null
        val pace = if (all.size >= 2 && shown.size >= 2) WeightTrend.kgPerWeek(shown) else null
        Row(Modifier.padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text(formatKg(current), style = MaterialTheme.typography.displaySmall, color = Palette.Ivory)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.padding(bottom = 4.dp)) {
                Text(t("кг"), style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary)
                Text(
                    when {
                        latest == null -> t("из профиля")
                        latest.epochDay == today -> t("сегодня")
                        latest.epochDay == today - 1 -> t("вчера")
                        else -> LocalDate.ofEpochDay(latest.epochDay).format(shortDate)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.TextHint,
                )
            }
            Spacer(Modifier.weight(1f))
            // Изменение за период и темп — рядом с весом, без отдельных плиток.
            if (change != null) {
                val days = (shown.last().epochDay - shown.first().epochDay).toInt()
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        t("{0} кг за {1} {2}", signed(change), days, plural(days, "день", "дня", "дней")),
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.Ivory,
                    )
                    Text(
                        pace?.let { t("{0} кг в неделю", signed(it, 2)) } ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
            }
        }

        if (all.size >= 2) {
            Spacer(Modifier.height(10.dp))
            SegmentedPills(periods, period, { period = it }, container = Palette.CardHigh)
            Spacer(Modifier.height(10.dp))
            if (shown.size >= 2) {
                WeightChart(shown)
                if (pace != null) {
                    Spacer(Modifier.height(12.dp))
                    val measures by container.body.measures.collectAsStateWithLifecycle(initialValue = emptyList())
                    PaceNote(WeightTrend.verdict(NutritionCalculator.safeGoal(profile), current, pace), profile, BodyChange.waistDown(measures, today))
                }
            } else {
                Text(
                    t("За этот период меньше двух взвешиваний. Выберите период длиннее."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
            }
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                if (latest == null) {
                    t("Вес из анкеты. Взвешивайтесь утром натощак 2–3 раза в неделю, и здесь появится график и темп.")
                } else {
                    t("После второго взвешивания появится график и темп относительно цели.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
        }
    }

    if (logOpen) {
        LogWeightDialog(
            initial = current,
            onSave = { kg, day ->
                logOpen = false
                scope.launch { container.body.logWeight(kg, day) }
            },
            onDismiss = { logOpen = false },
        )
    }
    if (historyOpen) {
        WeightHistorySheet(
            weights = all,
            onDelete = { day -> scope.launch { container.body.deleteWeight(day) } },
            onDismiss = { historyOpen = false },
        )
    }
}

private fun signed(v: Double, decimals: Int = 1): String {
    val scale = if (decimals == 2) 100.0 else 10.0
    val r = (v * scale).roundToInt() / scale
    return when {
        r > 0 -> "+" + formatKg(r)
        r < 0 -> "−" + formatKg(abs(r))
        else -> "0"
    }
}

@Composable
private fun PaceNote(v: PaceVerdict, profile: UserProfile, waistDown: Double?) {
    val why = NutritionCalculator.keepWeight(profile, v)
    val icon = when {
        v.kgPerWeek > 0.05 -> Icons.AutoMirrored.Rounded.TrendingUp
        v.kgPerWeek < -0.05 -> Icons.AutoMirrored.Rounded.TrendingDown
        else -> Icons.AutoMirrored.Rounded.TrendingFlat
    }
    // Лайм в системе только для действий, поэтому «в норме» — слоновая кость, «не в норме» — оранжевый.
    val fine = v.status == PaceVerdict.Status.ON_TRACK || v.status == PaceVerdict.Status.ABOVE && why != null ||
        waistDown != null && WeightTrend.tapeWins(profile.goal, v)
    val tint = if (fine) Palette.Ivory else Palette.Fat
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(Palette.CardHigh)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                if (why != null) {
                    t("Сейчас вес лучше не снижать")
                } else {
                    t("Для цели «{0}»: от {1} до {2} кг в неделю", profile.goal.short, signed(v.range.start, 2), signed(v.range.endInclusive, 2))
                },
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Ivory,
            )
            Spacer(Modifier.height(2.dp))
            Text(if (why != null) WeightTrend.advice(why, v) else WeightTrend.advice(profile.goal, v, waistDown), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}

/**
 * График веса: точки взвешиваний, сглаженная линия (среднее за 7 дней) и мягкая заливка под ней.
 * Слева три деления в кг, снизу даты. Касание или ведение пальцем показывает ближайшее взвешивание.
 */
@Composable
private fun WeightChart(points: List<WeighIn>) {
    val measurer = rememberTextMeasurer()
    val smooth = remember(points) { WeightTrend.smoothed(points) }
    var touched by remember(points) { mutableStateOf<Int?>(null) }
    val lo = floor(points.minOf { it.kg } * 2 - 1) / 2
    val hi = ceil(points.maxOf { it.kg } * 2 + 1) / 2
    val d0 = points.first().epochDay
    val span = (points.last().epochDay - d0).coerceAtLeast(1)
    val axis = AxisStyle
    val under = underColor()
    val desc = t("График веса: от {0} до {1} кг", formatKg(points.first().kg), formatKg(points.last().kg))

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(176.dp)
            .semantics { contentDescription = desc }
            .pointerInput(points) {
                val left = 34.dp.toPx()
                fun nearest(x: Float): Int {
                    val day = d0 + ((x - left) / (size.width - left) * span).roundToInt()
                    return points.indices.minBy { abs(points[it].epochDay - day) }
                }
                detectTapGestures { touched = nearest(it.x) }
            }
            .pointerInput(points) {
                val left = 34.dp.toPx()
                // Только вбок: вертикальное движение прокручивает страницу.
                detectHorizontalDragGestures { change, _ ->
                    val day = d0 + ((change.position.x - left) / (size.width - left) * span).roundToInt()
                    touched = points.indices.minBy { abs(points[it].epochDay - day) }
                }
            },
    ) {
        val left = 34.dp.toPx()
        val bottom = size.height - 18.dp.toPx()
        val top = 22.dp.toPx()
        val w = size.width - left
        fun x(day: Long) = left + (day - d0) / span.toFloat() * w
        fun y(kg: Double) = (bottom - (kg - lo) / (hi - lo) * (bottom - top)).toFloat()

        // Три деления по весу.
        listOf(lo, (lo + hi) / 2, hi).forEach { v ->
            val yy = y(v)
            drawLine(Palette.Divider, Offset(left, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx())
            val label = measurer.measure(formatKg((v * 10).roundToInt() / 10.0), axis)
            drawText(label, topLeft = Offset(0f, yy - label.size.height / 2f))
        }
        // Даты: начало, конец и середина, если она есть и ей хватает места.
        fun date(day: Long) = measurer.measure(LocalDate.ofEpochDay(day).format(shortDate), axis)
        val dates = bottom + 4.dp.toPx()
        val from = date(d0)
        val to = date(d0 + span)
        drawText(from, topLeft = Offset(left, dates))
        drawText(to, topLeft = Offset(size.width - to.size.width, dates))
        if (span >= 2) {
            val mid = date(d0 + span / 2)
            val lx = x(d0 + span / 2) - mid.size.width / 2f
            val gap = 8.dp.toPx()
            if (lx > left + from.size.width + gap && lx + mid.size.width + gap < size.width - to.size.width) drawText(mid, topLeft = Offset(lx, dates))
        }

        // Сглаженная линия и заливка под ней.
        val line = Path()
        smooth.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p.epochDay), y(p.kg)) else line.lineTo(x(p.epochDay), y(p.kg)) }
        val area = Path().apply {
            addPath(line)
            lineTo(x(smooth.last().epochDay), bottom)
            lineTo(x(smooth.first().epochDay), bottom)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(Palette.Ivory.copy(alpha = 0.14f), Color.Transparent), startY = top, endY = bottom))
        points.forEach { p -> drawCircle(Palette.TextHint, radius = 2.5.dp.toPx(), center = Offset(x(p.epochDay), y(p.kg))) }
        drawPath(line, Palette.Ivory, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val lastSmooth = smooth.last()
        drawCircle(Palette.Ivory, radius = 4.dp.toPx(), center = Offset(x(lastSmooth.epochDay), y(lastSmooth.kg)))

        touched?.let { i ->
            val p = points[i]
            val px = x(p.epochDay)
            drawLine(
                Palette.TextSecondary,
                Offset(px, top),
                Offset(px, bottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            )
            drawCircle(under, radius = 7.dp.toPx(), center = Offset(px, y(p.kg)))
            drawCircle(Palette.Ivory, radius = 5.dp.toPx(), center = Offset(px, y(p.kg)))
            val text = measurer.measure(
                t("{0} кг, {1}", formatKg(p.kg), LocalDate.ofEpochDay(p.epochDay).format(shortDate)),
                AxisStyle.copy(color = Palette.Ground),
            )
            val bw = text.size.width + 16.dp.toPx()
            val bx = (px - bw / 2).coerceIn(left, size.width - bw)
            drawRoundRect(
                Palette.Ivory,
                topLeft = Offset(bx, 0f),
                size = Size(bw, text.size.height + 6.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
            )
            drawText(text, topLeft = Offset(bx + 8.dp.toPx(), 3.dp.toPx()))
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 14.dp, height = 3.dp).clip(CircleShape).background(Palette.Ivory))
        Spacer(Modifier.width(6.dp))
        Text(t("среднее за 7 дней"), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(6.dp).clip(CircleShape).background(Palette.TextHint))
        Spacer(Modifier.width(6.dp))
        Text(t("взвешивания"), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogWeightDialog(initial: Double, onSave: (Double, LocalDate) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(formatKg(initial)) }
    var day by remember { mutableStateOf(LocalDate.now()) }
    val parsed = text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 30.0..300.0 }
    ConfirmDialog(
        title = t("Записать вес"),
        text = t("Лучше взвешиваться утром натощак, после туалета."),
        confirm = t("Сохранить"),
        onConfirm = { if (parsed != null) onSave(parsed, day) },
        onDismiss = onDismiss,
    ) {
        Column {
            TextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' || it == '.' }.take(5) },
                singleLine = true,
                suffix = { Text(t("кг"), color = Palette.TextSecondary) },
                isError = parsed == null,
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = Palette.Ivory),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = ControlShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Palette.CardHigh,
                    unfocusedContainerColor = Palette.CardHigh,
                    errorContainerColor = Palette.Card,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    cursorColor = Palette.Lime,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            DayPills(day, { day = it }, t("Дата взвешивания"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightHistorySheet(weights: List<WeighIn>, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            Column(Modifier.padding(horizontal = PagePad).navigationBarsPadding()) {
                Text(t("Взвешивания"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Spacer(Modifier.height(4.dp))
                Text(
                    t("Справа — разница с предыдущим взвешиванием."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                val rows = weights.asReversed()
                var asking by remember { mutableStateOf<WeighIn?>(null) }
                asking?.let { w ->
                    com.trenapp.ui.components.ConfirmDialog(
                        title = t("Удалить взвешивание?"),
                        text = t("{0} кг, {1}.", formatKg(w.kg), LocalDate.ofEpochDay(w.epochDay).format(longDate)),
                        confirm = t("Удалить"),
                        destructive = true,
                        onConfirm = {
                            asking = null
                            onDelete(w.epochDay)
                        },
                        onDismiss = { asking = null },
                    )
                }
                Text(
                    t("Чтобы удалить ошибочное взвешивание, нажмите на него."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                )
                Spacer(Modifier.height(4.dp))
                LazyColumn(Modifier.heightIn(max = 520.dp)) {
                    items(rows.size, key = { rows[it].epochDay }) { i ->
                        val p = rows[i]
                        val prev = rows.getOrNull(i + 1)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(ControlShape).clickable { asking = p },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(t("{0} кг", formatKg(p.kg)), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                                Text(
                                    LocalDate.ofEpochDay(p.epochDay).format(longDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                            if (prev != null) {
                                Text(signed(p.kg - prev.kg), style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
