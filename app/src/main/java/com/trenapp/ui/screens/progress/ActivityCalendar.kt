package com.trenapp.ui.screens.progress

import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.OneLine
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.Slab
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

/**
 * Календарь: сверху месяц и сетка, под ней выбранный день, ниже показатели за месяц с графиком и средние показатели.
 * «Тренировки»: дни с завершённой тренировкой залиты, график — тренировки по неделям против плана.
 * «Питание»: день подкрашен по разнице с нормой (голубой — меньше, оранжевый — больше), график — та же
 * разница столбиками вверх и вниз от нормы.
 * «Вода»: кольцо вокруг числа показывает долю нормы, график — выпито по дням.
 * «Добавки»: дни с приёмом залиты, точка под числом — день тренировки; ниже — как принимали
 * каждую добавку: до, во время, после тренировки или без неё.
 * Нажатие на день или столбик показывает подробности, смахивание по сетке листает месяцы.
 */
@Composable
fun CalendarScreen(
    initialMode: CalendarMode,
    onBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    /** Открыть дневник питания за этот день. */
    onOpenDiary: (Long) -> Unit,
    /** День, на котором открыть календарь; null — сегодня. */
    startDay: Long? = null,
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
    val firstDay = startDay?.let { LocalDate.ofEpochDay(it) }?.takeIf { YearMonth.from(it) <= currentMonth } ?: today
    var monthKey by rememberSaveable { mutableIntStateOf(firstDay.year * 12 + firstDay.monthValue - 1) }
    val month = YearMonth.of(monthKey / 12, monthKey % 12 + 1)
    var selectedDay by rememberSaveable { mutableLongStateOf(firstDay.toEpochDay()) }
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

    val selected = LocalDate.ofEpochDay(selectedDay)
    val canForward = month < currentMonth
    val turn: (Int) -> Unit = { by ->
        if (by < 0 || canForward) {
            monthKey += by
            // В своём месяце снова выбран сегодняшний день, в другом день выбирают сами.
            if (monthKey == currentMonth.year * 12 + currentMonth.monthValue - 1) selectedDay = todayEpoch
        }
    }
    val turnNow by rememberUpdatedState(turn)

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        // Месяц и стрелки не уезжают при прокрутке.
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
            }
            OneLine(
                month.format(monthFormat).replaceFirstChar { it.uppercase() },
                MaterialTheme.typography.headlineSmall,
                Palette.Ivory,
                Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            IconButton(onClick = { turn(-1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий месяц", tint = Palette.Ivory)
            }
            IconButton(onClick = { turn(1) }, enabled = canForward) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Следующий месяц",
                    tint = if (canForward) Palette.Ivory else Palette.CardHighest,
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 28.dp)) {
            SegmentedPills(
                CalendarMode.entries.map { it.title },
                modeIndex,
                { modeIndex = it },
                Modifier.padding(top = 6.dp, bottom = 14.dp),
                container = Palette.Card,
            )
            Slab(top = 14.dp, bottom = 14.dp) {
                val marks = MonthMarks(
                    mode = mode,
                    trained = sessionsByDay.keys,
                    taken = intakeDays,
                    waterMl = waterByDay,
                    waterTarget = waterTarget,
                    kcal = kcalByDay.mapValues { it.value.kcal },
                    kcalTarget = kcalTarget,
                )
                MonthGrid(
                    month, today, marks, selectedDay, { selectedDay = it },
                    Modifier.pointerInput(Unit) {
                        var moved = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { moved = 0f },
                            onDragEnd = { if (abs(moved) > 56.dp.toPx()) turnNow(if (moved > 0) -1 else 1) },
                        ) { change, dx ->
                            change.consume()
                            moved += dx
                        }
                    },
                )
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Legend(mode, Modifier.weight(1f))
                    if (month != currentMonth) QuietLink("Сегодня", { turn(((currentMonth.year * 12 + currentMonth.monthValue - 1) - monthKey)) }, Modifier.offset(x = 6.dp), color = Palette.Ivory)
                }
                if (mode == CalendarMode.SUPPLEMENTS && kinds.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    IntakeFilter(kinds, kind) { intakeKey = it }
                }
            }

            // Выбранный день сразу под сеткой: нажатие и ответ видно вместе.
            if (YearMonth.from(selected) == month) {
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
                    onOpenDiary = onOpenDiary,
                )
            } else {
                Text(
                    "Нажмите на день, чтобы увидеть подробности",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(vertical = 22.dp),
                )
            }

            Slab {
                Text("За месяц", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Spacer(Modifier.height(12.dp))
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
                        past = month < currentMonth,
                        target = kcalTarget,
                    )
                    CalendarMode.WATER -> WaterSummary(
                        waterByDay.filter { (day, ml) -> day < todayEpoch || (day == todayEpoch && ml >= waterTarget) },
                        waterTarget,
                        past = month < currentMonth,
                    )
                    CalendarMode.SUPPLEMENTS -> {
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
                            past = month < currentMonth,
                        )
                    }
                }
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
                            background = Palette.Slab,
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
                    CalendarMode.FOOD -> if (kcalByDay.keys.any { it < todayEpoch }) {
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
                    }
                    CalendarMode.WATER -> if (waterByDay.isNotEmpty()) {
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
            PeriodStatsCard(mode, targets, planPerWeek = profile.daysPerWeek, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun ChartTitle(text: String, note: String? = null) {
    Spacer(Modifier.height(20.dp))
    Text(text, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
    Spacer(Modifier.height(10.dp))
}

/** Что значат отметки на сетке. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(mode: CalendarMode, modifier: Modifier = Modifier) {
    val items = when (mode) {
        CalendarMode.TRAINING -> listOf(Palette.Ivory to "была тренировка")
        CalendarMode.FOOD -> listOf(Palette.Protein to "меньше нормы", Palette.Ivory to "в норме", Palette.Fat to "больше")
        CalendarMode.WATER -> listOf(Palette.Water to "норма выпита", Palette.Water.copy(alpha = 0.4f) to "часть нормы")
        CalendarMode.SUPPLEMENTS -> listOf(SupplementColor to "был приём", Palette.Ivory to "тренировка")
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (color, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Тренировка в календаре добавок отмечена маленькой точкой, поэтому и здесь точка меньше.
                Box(Modifier.size(if (mode == CalendarMode.SUPPLEMENTS && color == Palette.Ivory) 5.dp else 9.dp).background(color, CircleShape))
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
        StatTile("$trainedDays из $plannedSoFar", if (YearMonth.from(today) == month) "дней по плану на сегодня" else "дней по плану", Modifier.weight(1f))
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
private fun FoodSummary(days: List<Double>, todayLogged: Boolean, target: Int, past: Boolean) {
    if (days.isEmpty()) {
        Text(
            if (past) {
                "В этом месяце еда не записана."
            } else if (todayLogged) {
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
private fun WaterSummary(waterByDay: Map<Long, Int>, target: Int, past: Boolean) {
    val daysWithRecords = waterByDay.values.count { it > 0 }
    if (daysWithRecords == 0) {
        Text(
            if (past) {
                "В этом месяце вода не отмечена."
            } else {
                "Итог за месяц появится завтра или раньше, если норма выпита сегодня. Норма $target мл в день."
            },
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

/** Подробности выбранного дня: значение крупно, разница с нормой рядом, полоса до нормы. */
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
    onOpenDiary: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 20.dp)) {
        Text(
            selected.format(dayFormat).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ivory,
        )
        Spacer(Modifier.height(6.dp))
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
        if (mode != CalendarMode.TRAINING && !future) {
            QuietLink("Открыть дневник за этот день", { onOpenDiary(selected.toEpochDay()) }, Modifier.offset(x = (-6).dp).padding(top = 6.dp), color = Palette.Ivory)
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
internal fun SessionLine(s: SessionStamp, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    ListRow(s.title, subtitle = minutesCount(minutes), onClick = onClick)
}
