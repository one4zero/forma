package com.trenapp.ui.screens.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.DayRange
import com.trenapp.domain.FastSplit
import com.trenapp.domain.NutritionTargets
import com.trenapp.domain.PeriodStats
import com.trenapp.domain.StatPeriod
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.DateRangeDialog
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.MiniMacro
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.StatTile
import com.trenapp.ui.plural
import com.trenapp.ui.screens.workout.formatVolume
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ru = Locale.forLanguageTag("ru")
private val dayMonth = DateTimeFormatter.ofPattern("d MMM", ru)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", ru)

/** «15 дек. – 21 дек.»; год — только если он не нынешний. */
private fun rangeText(r: DayRange, today: LocalDate): String {
    fun f(day: Long) = LocalDate.ofEpochDay(day).let { it.format(if (it.year == today.year) dayMonth else dayMonthYear) }
    return if (r.from == r.to) f(r.from) else "${f(r.from)} – ${f(r.to)}"
}

/** «4,1», а ровное число — без «,0». */
private fun one(v: Double): String = "%.1f".format(ru, v).removeSuffix(",0")

/** «2 раза», «6 раз», «4,1 раза». */
private fun times(v: Double): String = one(v).let { t -> "$t " + (t.toIntOrNull()?.let { plural(it, "раз", "раза", "раз") } ?: "раза") }

private fun daysText(n: Int) = "$n ${plural(n, "день", "дня", "дней")}"

/**
 * Средние показатели под календарём: за неделю, месяц, 3 месяца, всё время или свой отрезок дат.
 * Показывает то же, что выбрано в календаре: тренировки, питание, воду или добавки.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeriodStatsCard(mode: CalendarMode, targets: NutritionTargets, planPerWeek: Int, modifier: Modifier = Modifier) {
    var periodIndex by rememberSaveable { mutableIntStateOf(StatPeriod.WEEK.ordinal) }
    var customFrom by rememberSaveable { mutableLongStateOf(-1L) }
    var customTo by rememberSaveable { mutableLongStateOf(-1L) }
    var picking by remember { mutableStateOf(false) }
    val period = StatPeriod.entries[periodIndex]
    val custom = if (customFrom >= 0) DayRange(customFrom, customTo) else null
    val today = LocalDate.now()
    // Тренировка и добавка — уже случились; еда и вода сегодня ещё не закончены и занизили бы среднее.
    val withToday = mode == CalendarMode.TRAINING || mode == CalendarMode.SUPPLEMENTS
    val range = PeriodStats.range(period, today.toEpochDay(), custom, withToday)

    SoftCard(modifier, line = false) {
        Text("В среднем", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPeriod.entries.forEach { p ->
                val title = if (p == StatPeriod.CUSTOM && custom != null) rangeText(custom, today) else p.title
                FilterChip(title, p == period) {
                    if (p == StatPeriod.CUSTOM) picking = true else periodIndex = p.ordinal
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (range == null) {
            Note("В этом периоде только сегодняшний день, а он ещё идёт. Выберите даты раньше.")
        } else {
            when (mode) {
                CalendarMode.TRAINING -> TrainingAverage(range, period, planPerWeek, today)
                CalendarMode.FOOD -> FoodAverage(range, period, targets, today)
                CalendarMode.WATER -> WaterAverage(range, period, targets.waterMl.coerceAtLeast(1), today)
                CalendarMode.SUPPLEMENTS -> SupplementAverage(range, period, today)
            }
        }
    }

    if (picking) {
        DateRangeDialog(
            title = "Период",
            confirm = "Показать",
            lastDay = today.toEpochDay(),
            initial = custom?.let { it.from to it.to },
            onPick = { from, to ->
                customFrom = from
                customTo = to
                periodIndex = StatPeriod.CUSTOM.ordinal
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
}

/** Что именно посчитано: даты и сколько в них дней с записями. */
@Composable
private fun Source(period: StatPeriod, range: DayRange, first: Long, today: LocalDate, rest: String) {
    val from = if (period == StatPeriod.ALL) first else range.from
    Text(
        "${rangeText(DayRange(from, range.to), today)}: $rest",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextHint,
    )
}

@Composable
private fun FastNote(split: FastSplit?, format: (Double) -> String) {
    if (split == null) return
    Spacer(Modifier.height(8.dp))
    Note("В дни поста ${format(split.fastAvg)} (${daysText(split.fastDays)}), в обычные ${format(split.otherAvg)}.")
}

@Composable
private fun FoodAverage(range: DayRange, period: StatPeriod, t: NutritionTargets, today: LocalDate) {
    val repo = appContainer().nutrition
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val rows by remember(range) { repo.kcalByDay(range.from, range.to) }.collectAsStateWithLifecycle(initialValue = null)
    val list = rows ?: return
    val a = PeriodStats.food(list, range, t.kcal, fast::isFastDay)
    if (a == null) {
        Note("За этот период еда не записана. Сегодняшний день войдёт в среднее завтра.")
        return
    }
    val kcal = a.kcal.roundToInt()
    val delta = kcal - t.kcal
    val color = kcalColor(delta.toFloat(), t.kcal)
    ValueWithDelta(
        value = "${formatThousands(kcal)} ккал",
        delta = (if (delta > 0) "+" else if (delta < 0) "−" else "") + formatThousands(abs(delta)),
        deltaColor = color,
    )
    Note("в день, норма ${formatThousands(t.kcal)}")
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            Triple("Белок", a.protein to t.protein, Palette.Protein),
            Triple("Жиры", a.fat to t.fat, Palette.Fat),
            Triple("Углеводы", a.carbs to t.carbs, Palette.Carbs),
            Triple("Клетчатка", a.fiber to t.fiber, Palette.Fiber),
        ).forEach { (name, v, c) ->
            val (avg, norm) = v
            MiniMacro(name, "${avg.roundToInt()}/$norm г", if (norm > 0) (avg / norm).toFloat() else 0f, c, Modifier.weight(1f), stacked = true)
        }
    }
    FastNote(a.fast) { "${formatThousands(it.roundToInt())} ккал" }
    Spacer(Modifier.height(10.dp))
    Source(period, range, list.minOf { it.epochDay }, today, "${daysText(a.days)} с записями, в норме ${a.inNorm}")
}

@Composable
private fun WaterAverage(range: DayRange, period: StatPeriod, target: Int, today: LocalDate) {
    val repo = appContainer().nutrition
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val rows by remember(range) { repo.waterByDay(range.from, range.to) }.collectAsStateWithLifecycle(initialValue = null)
    val list = rows ?: return
    val a = PeriodStats.water(list, range, target, fast::isFastDay)
    if (a == null) {
        Note("За этот период вода не отмечена. Сегодняшний день войдёт в среднее завтра.")
        return
    }
    val left = target - a.ml
    ValueWithDelta(
        value = formatLiters(a.ml.roundToInt()),
        delta = if (left <= 0) "норма" else "−${formatLiters(left.roundToInt())}",
        deltaColor = if (left <= 0) Palette.Water else Palette.TextSecondary,
    )
    Note("в день, норма ${formatLiters(target)}")
    Spacer(Modifier.height(10.dp))
    Meter((a.ml / target).toFloat(), Palette.Water, height = 6.dp, animated = true)
    FastNote(a.fast) { formatLiters(it.roundToInt()) }
    Spacer(Modifier.height(10.dp))
    Source(period, range, list.minOf { it.epochDay }, today, "${daysText(a.days)} с записями, норма выпита ${times(a.reached.toDouble())}")
}

@Composable
private fun TrainingAverage(range: DayRange, period: StatPeriod, plan: Int, today: LocalDate) {
    val history by appContainer().workouts.history.collectAsStateWithLifecycle(initialValue = null)
    val all = history ?: return
    val a = PeriodStats.training(all, range)
    if (a == null) {
        Note("За этот период тренировок не было.")
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(one(a.perWeek), "в неделю", Modifier.weight(1f))
        StatTile(a.minutes?.let { "${it.roundToInt()} мин" } ?: "—", "длится", Modifier.weight(1f))
        StatTile(formatVolume(a.volume), "поднято", Modifier.weight(1.2f))
    }
    Spacer(Modifier.height(10.dp))
    val first = all.minOf { java.time.Instant.ofEpochMilli(it.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() }
    val sets = a.sets.roundToInt()
    Source(
        period, range, first, today,
        "${a.count} ${plural(a.count, "тренировка", "тренировки", "тренировок")}, в каждой около $sets ${plural(sets, "подхода", "подходов", "подходов")}. План — $plan в неделю",
    )
}

@Composable
private fun SupplementAverage(range: DayRange, period: StatPeriod, today: LocalDate) {
    val repo = appContainer().nutrition
    val rows by remember(range) { repo.supplementsBetween(range.from, range.to) }.collectAsStateWithLifecycle(initialValue = null)
    val list = rows ?: return
    val items = PeriodStats.supplements(list.map { Triple(it.epochDay, it.intakeKey(), it.intakeTitle()) }, range)
    if (items.isEmpty()) {
        Note("За этот период добавки не отмечены.")
        return
    }
    items.forEach { s ->
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Text(
                "${times(s.perWeek)} в неделю",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    val days = list.map { it.epochDay }.distinct().size
    Source(period, range, list.minOf { it.epochDay }, today, "${daysText(days)} с приёмом")
}
