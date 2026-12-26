package com.trenapp.ui.screens.progress

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.ui.components.OneLine
import com.trenapp.ui.components.capped
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val weekDays get() = listOf(t("Пн"), t("Вт"), t("Ср"), t("Чт"), t("Пт"), t("Сб"), t("Вс"))

private val monthFormat get() = DateTimeFormatter.ofPattern("LLLL yyyy", I18n.locale)

/** Название месяца и стрелки: вперёд нельзя дальше нынешнего. */
@Composable
internal fun MonthHeader(month: YearMonth, canForward: Boolean, onTurn: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OneLine(
            month.format(monthFormat).cap(),
            MaterialTheme.typography.headlineSmall,
            Palette.Ivory,
            Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        IconButton(onClick = { onTurn(-1) }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = t("Предыдущий месяц"), tint = Palette.Ivory)
        }
        IconButton(onClick = { onTurn(1) }, enabled = canForward) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = t("Следующий месяц"),
                tint = if (canForward) Palette.Ivory else Palette.CardHighest,
            )
        }
    }
}

/** Смахивание по сетке листает месяцы. */
@Composable
internal fun Modifier.swipeMonths(onTurn: (Int) -> Unit): Modifier {
    val turn by rememberUpdatedState(onTurn)
    return pointerInput(Unit) {
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = { moved = 0f },
            onDragEnd = { if (abs(moved) > 56.dp.toPx()) turn(if (moved > 0) -1 else 1) },
        ) { change, dx ->
            change.consume()
            moved += dx
        }
    }
}

/** Что отметить на днях месяца. Ключ везде — номер дня от 1970 года. */
internal class MonthMarks(
    val mode: CalendarMode,
    val trained: Set<Long> = emptySet(),
    val taken: Set<Long> = emptySet(),
    val waterMl: Map<Long, Int> = emptyMap(),
    val waterTarget: Int = 1,
    val kcal: Map<Long, Double> = emptyMap(),
    val kcalTarget: Int = 1,
)

/**
 * Месяц сеткой: дни недели сверху, отметка на каждом дне. Клетки одной высоты во всех режимах, поэтому
 * сетка не прыгает при переключении. Стоит на полосе [Palette.Slab] или прямо на листе.
 */
@Composable
internal fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    marks: MonthMarks,
    selected: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** Всегда шесть недель: высота одна у всех месяцев. */
    steady: Boolean = false,
    /** Дни позже этого не нажимаются. */
    lastDay: Long = Long.MAX_VALUE,
) {
    val cell = 48.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.2f)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).clearAndSetSemantics { }) {
            weekDays.forEach { d ->
                Text(
                    d,
                    style = MaterialTheme.typography.labelMedium.capped(),
                    color = Palette.TextSecondary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        val leading = month.atDay(1).dayOfWeek.value - 1
        val rows = if (steady) 6 else (leading + month.lengthOfMonth() + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - leading + 1
                    Box(Modifier.weight(1f).height(cell), contentAlignment = Alignment.Center) {
                        if (n in 1..month.lengthOfMonth()) {
                            val date = month.atDay(n)
                            val day = date.toEpochDay()
                            DayCell(n, day, date == today, date.isAfter(today), day == selected, day <= lastDay, marks) { onSelect(day) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(n: Int, day: Long, isToday: Boolean, isFuture: Boolean, isSelected: Boolean, enabled: Boolean, marks: MonthMarks, onClick: () -> Unit) {
    val food = marks.mode == CalendarMode.FOOD
    val delta = if (food) marks.kcal[day]?.let { (it - marks.kcalTarget).roundToInt() } else null
    val water = if (marks.mode == CalendarMode.WATER) (marks.waterMl[day] ?: 0) / marks.waterTarget.coerceAtLeast(1).toFloat() else 0f
    val trained = day in marks.trained
    val filled = when (marks.mode) {
        CalendarMode.TRAINING -> trained
        CalendarMode.WATER -> water >= 1f
        CalendarMode.SUPPLEMENTS -> day in marks.taken
        CalendarMode.FOOD -> false
    }
    // День в «Питании» подкрашен по разнице с нормой: чем она больше, тем ярче. Сегодняшний ещё идёт.
    val deltaColor = kcalColor(delta?.toFloat(), marks.kcalTarget, unfinished = isToday)
    val tint = when {
        delta == null || isToday -> Color.Transparent
        else -> deltaColor.copy(alpha = 0.08f + 0.14f * (abs(delta) / (marks.kcalTarget * 0.3f)).coerceIn(0.35f, 1f))
    }
    val description = buildString {
        append("$n")
        when (marks.mode) {
            CalendarMode.TRAINING -> if (trained) append(t(", тренировка была"))
            CalendarMode.FOOD -> if (delta != null) append(if (delta >= 0) t(", плюс {0} килокалорий", delta) else t(", минус {0} килокалорий", -delta))
            CalendarMode.WATER -> if (water > 0f) append(t(", вода {0} процентов нормы", (water * 100).roundToInt().coerceAtMost(100)))
            CalendarMode.SUPPLEMENTS -> {
                if (filled) append(t(", добавки приняты"))
                if (trained) append(t(", тренировка была"))
            }
        }
        if (isToday) append(t(", сегодня"))
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(ControlShape)
            .background(if (food) tint else if (isSelected) Palette.Field else Color.Transparent)
            .then(
                when {
                    food && isSelected -> Modifier.border(2.dp, Palette.Ivory, ControlShape)
                    food && isToday -> Modifier.border(1.5.dp, Palette.TextHint, ControlShape)
                    else -> Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        val number = MaterialTheme.typography.bodyMedium.capped()
        if (food) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    "$n",
                    style = number.copy(fontWeight = FontWeight(if (isToday) 750 else 550), lineHeight = 19.sp),
                    color = if (isFuture) Palette.TextHint else Palette.Ivory,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                if (delta != null) {
                    OneLine(
                        (if (delta > 0) "+" else if (delta < 0) "−" else "") + abs(delta),
                        MaterialTheme.typography.labelSmall.capped().copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                        if (isToday) Palette.TextSecondary else deltaColor,
                        Modifier.padding(horizontal = 4.dp).clearAndSetSemantics { },
                    )
                }
            }
        } else {
            val fill = when (marks.mode) {
                CalendarMode.WATER -> Palette.Water
                CalendarMode.SUPPLEMENTS -> SupplementColor
                else -> Palette.Ivory
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .then(if (filled) Modifier.background(fill) else Modifier)
                    .then(if (isToday && !filled) Modifier.border(1.5.dp, Palette.TextSecondary, CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (water > 0f && !filled) WaterRing(water, Modifier.fillMaxSize().padding(if (isToday) 4.dp else 1.dp))
                Text(
                    "$n",
                    style = number.copy(fontWeight = FontWeight(if (filled || isToday) 750 else 550)),
                    color = if (filled) Palette.Ground else if (isFuture) Palette.TextHint else Palette.Ivory,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                // В календаре добавок точка под числом отмечает день тренировки.
                if (marks.mode == CalendarMode.SUPPLEMENTS && trained) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 3.dp)
                            .size(4.dp)
                            .background(if (filled) Palette.Ground else Palette.Ivory, CircleShape),
                    )
                }
            }
        }
    }
}

/** Доля нормы воды кольцом вокруг числа. */
@Composable
private fun WaterRing(fraction: Float, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 3.dp.toPx()
        drawArc(Palette.Water.copy(alpha = 0.22f), 0f, 360f, useCenter = false, style = Stroke(stroke))
        drawArc(Palette.Water, -90f, 360f * fraction, useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}
