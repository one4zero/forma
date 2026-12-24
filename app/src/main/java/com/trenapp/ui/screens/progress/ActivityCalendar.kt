package com.trenapp.ui.screens.progress

import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.SessionStamp
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.SessionSpan
import com.trenapp.domain.intakeStreak
import com.trenapp.ui.screens.workout.intakeTiming
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.Bar
import com.trenapp.ui.components.DeltaBars
import com.trenapp.ui.components.LevelBars
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.StatTile
import com.trenapp.ui.minutesCount
import com.trenapp.ui.plural
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CalendarMode(val title: String) {
    TRAINING("Тренировки"),
    FOOD("Питание"),
    WATER("Вода"),
    SUPPLEMENTS("Добавки"),
}

/** За сколько дней назад искать приёмы, чтобы посчитать «дней подряд». */
private const val STREAK_LOOKBACK_DAYS = 400L

private const val DAY_MS = 24 * 60 * 60 * 1000L

private const val KCAL_TOLERANCE = com.trenapp.domain.PeriodStats.KCAL_TOLERANCE

/** Примерно столько килокалорий в килограмме жира. */
private const val KCAL_PER_KG_FAT = 7700.0

/** Сколько недель показывает график посещаемости. */
private const val WEEKS_IN_CHART = 8

private val ru = Locale.forLanguageTag("ru")
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", ru)
private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)
private val weekStartFormat = DateTimeFormatter.ofPattern("d.MM", ru)
private val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

/**
 * Календарь месяца с итогами и графиком под сеткой.
 * «Тренировки»: дни с завершённой тренировкой залиты, ниже — тренировки по неделям против плана.
 * «Питание»: день подкрашен по разнице с нормой (голубой — меньше, оранжевый — больше), ниже — та же
 * разница столбиками вверх и вниз от нормы.
 * «Вода»: кольцо вокруг числа показывает долю нормы, ниже — выпито по дням.
 * «Добавки»: дни с приёмом залиты, точка под числом — день тренировки; ниже — как принимали
 * каждую добавку: до, во время, после тренировки или без неё.
 * Нажатие на день или столбик показывает подробности.
 */
@Composable
fun ActivityCalendar(
    initialMode: CalendarMode,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showModeSwitch: Boolean = true,
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val program by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val zone = ZoneId.systemDefault()
    val today = com.trenapp.ui.screens.fasting.rememberNow(60_000).toLocalDate()
    val currentMonth = YearMonth.from(today)

    var modeIndex by rememberSaveable { mutableIntStateOf(initialMode.ordinal) }
    val mode = CalendarMode.entries[modeIndex]
    // Месяц храним числом «год × 12 + месяц», чтобы он переживал поворот экрана.
    var monthKey by rememberSaveable { mutableIntStateOf(currentMonth.year * 12 + currentMonth.monthValue - 1) }
    val month = YearMonth.of(monthKey / 12, monthKey % 12 + 1)
    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    // Наступил новый день: если смотрели на сегодня, переходим вместе с ним.
    var knownToday by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    LaunchedEffect(today) {
        val was = LocalDate.ofEpochDay(knownToday)
        if (was == today) return@LaunchedEffect
        if (month == YearMonth.from(was)) monthKey = currentMonth.year * 12 + currentMonth.monthValue - 1
        if (selectedDay == knownToday) selectedDay = today.toEpochDay()
        knownToday = today.toEpochDay()
    }

    val first = month.atDay(1)
    val last = month.atEndOfMonth()
    val fromMs = first.atStartOfDay(zone).toInstant().toEpochMilli()
    val toMs = last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val sessions by remember(fromMs) { container.workouts.finishedBetween(fromMs, toMs) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val waterRows by remember(fromMs) { container.nutrition.waterByDay(first.toEpochDay(), last.toEpochDay()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val kcalRows by remember(fromMs) { container.nutrition.kcalByDay(first.toEpochDay(), last.toEpochDay()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val suppRows by remember(fromMs) { container.nutrition.supplementsBetween(first.toEpochDay(), last.toEpochDay()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    // Тренировки с запасом по краям месяца: приём 1-го числа может быть после тренировки 31-го.
    val linkSessions by remember(fromMs) { container.workouts.sessionsBetween(fromMs - DAY_MS, toMs + DAY_MS) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val streakRows by remember(today) {
        container.nutrition.supplementsBetween(today.toEpochDay() - STREAK_LOOKBACK_DAYS, today.toEpochDay())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var intakeKey by rememberSaveable { mutableStateOf("") }
    // Последние недели для графика посещаемости не зависят от выбранного месяца.
    val weeksStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(WEEKS_IN_CHART - 1L)
    val weeksFromMs = weeksStart.atStartOfDay(zone).toInstant().toEpochMilli()
    val recent by remember(weeksFromMs) {
        container.workouts.finishedBetween(weeksFromMs, today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val sessionsByDay: Map<Long, List<SessionStamp>> = sessions.groupBy {
        Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay()
    }
    val waterByDay: Map<Long, Int> = waterRows.associate { it.epochDay to it.ml }
    val targets = NutritionCalculator.targets(profile)
    val waterTarget = targets.waterMl.coerceAtLeast(1)
    val kcalTarget = targets.kcal.coerceAtLeast(1)
    val kcalByDay: Map<Long, DayKcal> = kcalRows.associateBy { it.epochDay }
    val todayEpoch = today.toEpochDay()

    val spans = linkSessions.map { SessionSpan(it.startedAt, it.finishedAt) }
    val intakes = suppRows.map { IntakeItem(it, it.intakeKey(), it.intakeTitle(), it.intakeTiming(spans, zone)) }
    val kinds = intakeKinds(intakes)
    // Выбранной добавки в этом месяце могло не быть: тогда показываем все.
    val kind = intakeKey.takeIf { k -> kinds.any { it.key == k } } ?: ""
    val shownIntakes = if (kind == "") intakes else intakes.filter { it.key == kind }
    val intakeDays = shownIntakes.map { it.day }.toSet()
    val intakesByDay = intakes.groupBy { it.day }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SoftCard {
        if (showModeSwitch) {
            SegmentedPills(CalendarMode.entries.map { it.title }, modeIndex, { modeIndex = it }, container = Palette.CardHigh)
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.format(monthFormat).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Ivory,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { monthKey -= 1 }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий месяц", tint = Palette.Ivory)
            }
            val canForward = month < currentMonth
            IconButton(onClick = { if (canForward) monthKey += 1 }, enabled = canForward) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Следующий месяц",
                    tint = if (canForward) Palette.Ivory else Palette.CardHighest,
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        when (mode) {
            CalendarMode.TRAINING -> {
                // План считаем с начала программы (или с первой тренировки месяца, если она раньше):
                // в первый день не должно быть «0 из 7».
                val programStart = program?.program?.let { Instant.ofEpochMilli(it.startedAt ?: it.createdAt).atZone(zone).toLocalDate() }
                val firstSession = sessions.minOfOrNull { it.startedAt }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
                val countFrom = (listOfNotNull(programStart, firstSession).minOrNull() ?: first).coerceAtLeast(first)
                TrainingSummary(sessionsByDay.size, sessions.size, profile.daysPerWeek, countFrom, month, today)
            }
            // Сегодняшний день ещё идёт: в итоги месяца он попадает только завтра
            // (вода — сразу, если норма уже выпита).
            CalendarMode.FOOD -> FoodSummary(
                days = kcalByDay.filterKeys { it < todayEpoch }.values.map { it.kcal },
                todayLogged = kcalByDay.containsKey(todayEpoch),
                target = kcalTarget,
            )
            CalendarMode.WATER -> WaterSummary(
                waterByDay.filter { (day, ml) -> day < todayEpoch || (day == todayEpoch && ml >= waterTarget) },
                waterTarget,
            )
            CalendarMode.SUPPLEMENTS -> {
                if (kinds.size > 1) {
                    IntakeFilter(kinds, kind) { intakeKey = it }
                    Spacer(Modifier.height(12.dp))
                }
                val isCurrent = month == currentMonth
                val streakDays = if (isCurrent) {
                    streakRows.filter { kind == "" || it.intakeKey() == kind }.map { it.epochDay }.toSet()
                } else {
                    emptySet()
                }
                SupplementSummary(
                    items = shownIntakes,
                    monthHasAny = intakes.isNotEmpty(),
                    countTo = if (isCurrent) today else last,
                    streak = if (isCurrent) intakeStreak(streakDays, todayEpoch) else null,
                    linked = sessions.count { s -> shownIntakes.any { it.isLinkedTo(s, zone) } },
                    sessions = sessions.size,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth()) {
            weekDays.forEach { d ->
                Text(
                    d,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.TextHint,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        val leading = first.dayOfWeek.value - 1
        val cells = leading + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val index = r * 7 + c
                    val dayOfMonth = index - leading + 1
                    Box(Modifier.weight(1f).aspectRatio(if (mode == CalendarMode.FOOD) 0.86f else 1f), contentAlignment = Alignment.Center) {
                        if (dayOfMonth in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayOfMonth)
                            val epoch = date.toEpochDay()
                            DayCell(
                                day = dayOfMonth,
                                isToday = date == today,
                                isFuture = date.isAfter(today),
                                isSelected = epoch == selectedDay,
                                mode = mode,
                                trained = sessionsByDay.containsKey(epoch),
                                taken = epoch in intakeDays,
                                waterFraction = (waterByDay[epoch] ?: 0) / waterTarget.toFloat(),
                                kcalDelta = kcalByDay[epoch]?.let { (it.kcal - kcalTarget).roundToInt() },
                                kcalTarget = kcalTarget,
                                onClick = { selectedDay = epoch },
                            )
                        }
                    }
                }
            }
        }

        val selected = LocalDate.ofEpochDay(selectedDay)
        if (YearMonth.from(selected) == month) {
            Spacer(Modifier.height(12.dp))
            DayDetails(
                selected = selected,
                today = today,
                mode = mode,
                sessions = sessionsByDay[selectedDay].orEmpty(),
                kcal = kcalByDay[selectedDay],
                kcalTarget = kcalTarget,
                proteinTarget = targets.protein,
                waterMl = waterByDay[selectedDay] ?: 0,
                waterTarget = waterTarget,
                intakes = intakesByDay[selectedDay].orEmpty(),
                zone = zone,
                onOpenSession = onOpenSession,
            )
        }

        Spacer(Modifier.height(20.dp))
        val days = month.lengthOfMonth()
        val dayLabel = { d: Int -> if (d == 1 || (d % 7 == 1 && d < days - 3) || d == days) "$d" else null }
        val selectedIndex = if (YearMonth.from(selected) == month) selected.dayOfMonth - 1 else null
        val selectByIndex = { i: Int ->
            val date = month.atDay(i + 1)
            if (!date.isAfter(today)) selectedDay = date.toEpochDay()
        }
        when (mode) {
            CalendarMode.TRAINING -> {
                ChartTitle("Тренировки по неделям", "пунктир — план ${profile.daysPerWeek}")
                val counts = IntArray(WEEKS_IN_CHART)
                recent.forEach { s ->
                    val d = Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate()
                    val w = ((d.toEpochDay() - weeksStart.toEpochDay()) / 7).toInt()
                    if (w in 0 until WEEKS_IN_CHART) counts[w]++
                }
                val plan = profile.daysPerWeek
                LevelBars(
                    bars = (0 until WEEKS_IN_CHART).map { w ->
                        Bar(
                            value = counts[w].toFloat(),
                            color = if (counts[w] >= plan) Palette.Ivory else Palette.Ivory.copy(alpha = 0.4f),
                            label = if (w == WEEKS_IN_CHART - 1) "эта" else weeksStart.plusWeeks(w.toLong()).format(weekStartFormat),
                        )
                    },
                    target = plan.toFloat(),
                    valueLabels = counts.map { if (it > 0) "$it" else null },
                )
            }
            CalendarMode.FOOD -> {
                ChartTitle("Разница с нормой по дням")
                DeltaBars(
                    bars = (1..days).map { d ->
                        val epoch = month.atDay(d).toEpochDay()
                        // Сегодняшний день ещё идёт: его разница почти всегда «минус» и сжала бы остальные столбики.
                        val delta = if (epoch >= todayEpoch) null else kcalByDay[epoch]?.let { (it.kcal - kcalTarget).toFloat() }
                        Bar(value = delta, color = kcalColor(delta, kcalTarget), label = dayLabel(d))
                    },
                    normLabel = "норма $kcalTarget ккал",
                    selected = selectedIndex,
                    onSelect = selectByIndex,
                )
                Legend(listOf(Palette.Protein to "меньше нормы", Palette.Ivory to "в норме", Palette.Fat to "больше"))
            }
            CalendarMode.WATER -> {
                ChartTitle("Выпито по дням", "пунктир — норма ${formatLiters(waterTarget)}")
                LevelBars(
                    bars = (1..days).map { d ->
                        val ml = waterByDay[month.atDay(d).toEpochDay()]
                        Bar(
                            value = ml?.toFloat(),
                            color = if ((ml ?: 0) >= waterTarget) Palette.Water else Palette.Water.copy(alpha = 0.45f),
                            label = dayLabel(d),
                        )
                    },
                    target = waterTarget.toFloat(),
                    selected = selectedIndex,
                    onSelect = selectByIndex,
                )
            }
            CalendarMode.SUPPLEMENTS -> if (intakes.isNotEmpty()) {
                ChartTitle("Как принимали")
                SupplementBreakdown(intakes, kinds)
            }
        }
    }
    PeriodStatsCard(mode, targets, planPerWeek = profile.daysPerWeek)
    }
}

@Composable
internal fun ChartTitle(text: String, note: String? = null) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Legend(items: List<Pair<Color, String>>) {
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEach { (color, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
    }
}

/** Цвет разницы с нормой: в пределах 10% светлый, меньше — голубой, больше — оранжевый. */
internal fun kcalColor(delta: Float?, target: Int, unfinished: Boolean = false): Color = when {
    delta == null -> Palette.TextHint
    unfinished -> Palette.TextHint
    abs(delta) <= target * KCAL_TOLERANCE -> Palette.Ivory
    delta < 0 -> Palette.Protein
    else -> Palette.Fat
}

@Composable
private fun TrainingSummary(trainedDays: Int, sessions: Int, daysPerWeek: Int, countFrom: LocalDate, month: YearMonth, today: LocalDate) {
    val last = month.atEndOfMonth()
    fun planFor(to: LocalDate): Int {
        val days = (to.toEpochDay() - countFrom.toEpochDay() + 1).coerceAtLeast(0)
        return (daysPerWeek * days / 7.0).roundToInt()
    }
    val planned = planFor(last)
    // В текущем месяце план считаем только по прошедшим дням.
    val plannedSoFar = (if (YearMonth.from(today) == month) planFor(today) else planned)
        .coerceAtLeast(if (countFrom <= minOf(today, last)) 1 else 0)
        .coerceAtLeast(trainedDays)
    if (plannedSoFar == 0) {
        Text(
            "В этом месяце программы ещё не было.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("$sessions", plural(sessions, "тренировка", "тренировки", "тренировок") + " за месяц", Modifier.weight(1f))
        StatTile("$trainedDays из $plannedSoFar", "дней по плану на сегодня", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Meter(trainedDays / plannedSoFar.toFloat(), Palette.Ivory, height = 6.dp)
    Spacer(Modifier.height(6.dp))
    Text(
        "За месяц по плану $planned ${plural(planned, "тренировка", "тренировки", "тренировок")}" +
            if (countFrom > month.atDay(1)) ", считая с ${countFrom.format(DateTimeFormatter.ofPattern("d MMMM", ru))}." else ".",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextHint,
    )
}

@Composable
private fun FoodSummary(days: List<Double>, todayLogged: Boolean, target: Int) {
    if (days.isEmpty()) {
        Text(
            if (todayLogged) {
                "Итог за месяц появится завтра: сегодняшний день ещё не закончился. Норма $target ккал в день."
            } else {
                "Записывайте еду в разделе «Питание», и здесь появится разница с нормой за каждый день."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        return
    }
    val balance = days.sumOf { it - target }.roundToInt()
    val inRange = days.count { abs(it - target) <= target * KCAL_TOLERANCE }
    val kg = abs(balance) / KCAL_PER_KG_FAT
    val sign = if (balance > 0) "+" else if (balance < 0) "−" else ""
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            sign + formatThousands(abs(balance)),
            "ккал итог за месяц",
            Modifier.weight(1f),
            valueColor = when {
                balance > target * KCAL_TOLERANCE -> Palette.Fat
                balance < -target * KCAL_TOLERANCE -> Palette.Protein
                else -> Palette.Ivory
            },
        )
        StatTile(sign + "%.1f".format(ru, kg) + " кг", if (balance < 0) "жира ушло примерно" else "к весу примерно", Modifier.weight(1f))
        StatTile("$inRange из ${days.size}", "дней в норме", Modifier.weight(1f))
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "Если записано всё съеденное. Сегодня попадёт в итог, когда день закончится. Норма $target ккал.",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextHint,
    )
}

/** 12345 -> «12 345» с узким неразрывным пробелом. */
internal fun formatThousands(n: Int): String = "%,d".format(ru, n).replace(' ', ' ').replace(',', ' ')

internal fun formatLiters(ml: Int): String = "%.1f".format(ru, ml / 1000.0) + " л"

@Composable
private fun WaterSummary(waterByDay: Map<Long, Int>, target: Int) {
    val daysWithRecords = waterByDay.values.count { it > 0 }
    if (daysWithRecords == 0) {
        Text(
            "Итог за месяц появится завтра или раньше, если норма выпита сегодня. Норма $target мл в день.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        return
    }
    val reached = waterByDay.values.count { it >= target }
    val avg = waterByDay.values.filter { it > 0 }.average() / 1000.0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("$reached из $daysWithRecords", "дней с нормой", Modifier.weight(1f))
        StatTile(
            "${"%.1f".format(ru, avg)} л",
            "в среднем за день",
            Modifier.weight(1f),
            valueColor = if (avg * 1000 >= target) Palette.Water else Palette.Ivory,
        )
    }
}

/** Подробности выбранного дня: значение крупно, разница с нормой плашкой, полоса до нормы. */
@Composable
private fun DayDetails(
    selected: LocalDate,
    today: LocalDate,
    mode: CalendarMode,
    sessions: List<SessionStamp>,
    kcal: DayKcal?,
    kcalTarget: Int,
    proteinTarget: Int,
    waterMl: Int,
    waterTarget: Int,
    intakes: List<IntakeItem>,
    zone: ZoneId,
    onOpenSession: (Long) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(Palette.CardHigh)
            .padding(12.dp),
    ) {
        Text(
            selected.format(dayFormat).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(4.dp))
        val future = selected.isAfter(today)
        when (mode) {
            CalendarMode.TRAINING -> when {
                future -> Hint("Этот день ещё впереди")
                sessions.isEmpty() -> Hint("Тренировки не было")
                else -> sessions.forEach { s -> SessionLine(s) { onOpenSession(s.id) } }
            }
            CalendarMode.FOOD -> when {
                future -> Hint("Этот день ещё впереди")
                kcal == null -> Hint("Еда не записана")
                else -> {
                    val eaten = kcal.kcal.roundToInt()
                    val delta = eaten - kcalTarget
                    val unfinished = selected == today
                    val color = kcalColor(delta.toFloat(), kcalTarget, unfinished)
                    ValueWithDelta(
                        value = "${formatThousands(eaten)} ккал",
                        delta = (if (delta > 0) "+" else if (delta < 0) "−" else "") + formatThousands(abs(delta)),
                        deltaColor = if (unfinished) Palette.TextSecondary else color,
                    )
                    Spacer(Modifier.height(8.dp))
                    Meter(eaten / kcalTarget.toFloat(), if (unfinished) Palette.Ivory else color, height = 6.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Норма $kcalTarget ккал. Белок ${kcal.protein.roundToInt()} из $proteinTarget г." +
                            if (unfinished) " День ещё идёт." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
            }
            CalendarMode.WATER -> when {
                future -> Hint("Этот день ещё впереди")
                waterMl == 0 -> Hint("Вода не отмечена")
                else -> {
                    val left = waterTarget - waterMl
                    ValueWithDelta(
                        value = "${formatThousands(waterMl)} мл",
                        delta = if (left <= 0) "норма" else "−${formatThousands(left)}",
                        deltaColor = if (left <= 0) Palette.Water else Palette.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Meter(waterMl / waterTarget.toFloat(), Palette.Water, height = 6.dp)
                    Spacer(Modifier.height(6.dp))
                    Text("Норма $waterTarget мл.", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            CalendarMode.SUPPLEMENTS -> SupplementDayDetails(intakes, sessions, future, zone, onOpenSession)
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
}

@Composable
internal fun ValueWithDelta(value: String, delta: String, deltaColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .clip(CircleShape)
                .background(deltaColor.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(delta, style = MaterialTheme.typography.labelMedium, color = deltaColor)
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    isToday: Boolean,
    isFuture: Boolean,
    isSelected: Boolean,
    mode: CalendarMode,
    trained: Boolean,
    taken: Boolean,
    waterFraction: Float,
    kcalDelta: Int?,
    kcalTarget: Int,
    onClick: () -> Unit,
) {
    if (mode == CalendarMode.FOOD) {
        FoodDayCell(day, isToday, isFuture, isSelected, kcalDelta, kcalTarget, onClick)
        return
    }
    val filled = when (mode) {
        CalendarMode.TRAINING -> trained
        CalendarMode.WATER -> waterFraction >= 1f
        CalendarMode.SUPPLEMENTS -> taken
        CalendarMode.FOOD -> false
    }
    val fillColor = when (mode) {
        CalendarMode.TRAINING -> Palette.Ivory
        CalendarMode.SUPPLEMENTS -> SupplementColor
        else -> Palette.Water
    }
    val description = buildString {
        append("$day")
        when (mode) {
            CalendarMode.TRAINING -> if (trained) append(", тренировка была")
            CalendarMode.WATER -> if (waterFraction > 0f) append(", вода ${(waterFraction * 100).roundToInt().coerceAtMost(100)} процентов нормы")
            CalendarMode.SUPPLEMENTS -> {
                if (taken) append(", добавки приняты")
                if (trained) append(", тренировка была")
            }
            CalendarMode.FOOD -> Unit
        }
        if (isToday) append(", сегодня")
    }
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .then(if (isSelected) Modifier.background(Palette.CardHighest) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .then(if (filled) Modifier.background(fillColor) else Modifier)
                .then(if (isToday && !filled) Modifier.border(1.5.dp, Palette.Ivory, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (mode == CalendarMode.WATER && !filled && waterFraction > 0f) {
                Canvas(Modifier.fillMaxSize().padding(if (isToday) 4.dp else 1.dp)) {
                    val stroke = 3.dp.toPx()
                    drawArc(
                        color = Palette.Water.copy(alpha = 0.22f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        color = Palette.Water,
                        startAngle = -90f,
                        sweepAngle = 360f * waterFraction,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                "$day",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (filled || isToday) FontWeight.ExtraBold else FontWeight.SemiBold),
                color = when {
                    filled -> Palette.Ground
                    isFuture -> Palette.TextHint
                    isToday -> Palette.Ivory
                    else -> Palette.TextSecondary
                },
            )
            // В календаре добавок точка под числом отмечает день тренировки.
            if (mode == CalendarMode.SUPPLEMENTS && trained) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (filled) Palette.Ground else Palette.Ivory),
                )
            }
        }
    }
}

/**
 * День в режиме «Питание»: плитка подкрашена по разнице с нормой, чем больше разница,
 * тем ярче. Под числом — сама разница.
 */
@Composable
private fun FoodDayCell(
    day: Int,
    isToday: Boolean,
    isFuture: Boolean,
    isSelected: Boolean,
    delta: Int?,
    target: Int,
    onClick: () -> Unit,
) {
    val color = kcalColor(delta?.toFloat(), target, unfinished = isToday)
    val strength = delta?.let { (abs(it) / (target * 0.3f)).coerceIn(0.35f, 1f) } ?: 0f
    val tint = when {
        delta == null -> Color.Transparent
        isToday -> Palette.CardHigh
        else -> color.copy(alpha = 0.10f + 0.22f * strength)
    }
    val description = buildString {
        append("$day")
        if (delta != null) append(if (delta >= 0) ", плюс $delta килокалорий" else ", минус ${-delta} килокалорий")
        if (isToday) append(", сегодня")
    }
    val shape = ControlShape
    Column(
        Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(shape)
            .background(tint)
            .then(
                when {
                    isSelected -> Modifier.border(1.5.dp, Palette.Ivory.copy(alpha = 0.8f), shape)
                    isToday -> Modifier.border(1.5.dp, Palette.TextSecondary, shape)
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "$day",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold),
            color = when {
                isFuture -> Palette.TextHint
                delta != null -> Palette.Ivory
                else -> Palette.TextSecondary
            },
        )
        if (delta != null) {
            Text(
                (if (delta > 0) "+" else if (delta < 0) "−" else "") + abs(delta),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = TextUnit(9.5f, TextUnitType.Sp)),
                color = if (isToday) Palette.TextSecondary else color,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SessionLine(s: SessionStamp, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    Surface(onClick = onClick, color = Palette.CardHigh, shape = ControlShape) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(minutesCount(minutes), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Открыть тренировку", tint = Palette.TextSecondary)
        }
    }
}

/** Отдельный экран календаря, например из карточки воды. */
@Composable
fun CalendarScreen(mode: CalendarMode, onBack: () -> Unit, onOpenSession: (Long) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Ground)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        Text(
            "Календарь",
            style = MaterialTheme.typography.headlineMedium,
            color = Palette.Ivory,
            modifier = Modifier.padding(start = PagePad, end = PagePad, bottom = 12.dp),
        )
        ActivityCalendar(
            initialMode = mode,
            onOpenSession = onOpenSession,
            modifier = Modifier.padding(start = PagePad, end = PagePad, bottom = 24.dp),
        )
    }
}
