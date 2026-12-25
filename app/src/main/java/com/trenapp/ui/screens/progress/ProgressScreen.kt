package com.trenapp.ui.screens.progress

import com.trenapp.ui.components.HeadLine
import com.trenapp.ui.screens.fasting.rememberNow
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.DrawingRow
import com.trenapp.ui.components.ValueUnit
import com.trenapp.domain.WeighIn
import com.trenapp.domain.WeightTrend
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.navigationBarsPadding
import com.trenapp.ui.exercisesCount
import com.trenapp.data.repo.ExerciseInsight
import com.trenapp.data.model.TrackType
import com.trenapp.domain.StrengthLevels
import com.trenapp.domain.Trend
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.components.HeaderButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.TonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.SessionSummary
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.minutesCount
import com.trenapp.ui.plural
import com.trenapp.ui.screens.workout.formatDate
import com.trenapp.ui.screens.workout.formatVolume
import com.trenapp.ui.setsCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Сколько тренировок истории показано сразу и шаги «показать ещё». */
private const val FIRST_PAGE = 10
private val STEPS = listOf(10, 20, 50, 100)

/** Кнопки «Ещё N»: шаги меньше остатка и последняя — ровно на остаток. */
internal fun moreSteps(remaining: Int): List<Int> {
    if (remaining <= 0) return emptyList()
    val below = STEPS.filter { it < remaining }
    return below + remaining.coerceAtMost(STEPS.last()).takeIf { it !in below }.let { listOfNotNull(it) }
}

/**
 * «Прогресс» блоками, лист и полоса по очереди: вес и его путь, календарь тренировок, сила, цель и итоги месяца.
 * Подробности открываются на своих экранах.
 */
@Composable
fun ProgressScreen(
    onOpenExercise: (String) -> Unit,
    onOpenStrength: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenMuscles: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSession: (Long) -> Unit,
    /** Дневник питания за день. */
    onOpenDiary: (Long) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenReport: () -> Unit,
) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val insights by container.plateau.insights.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val weights by container.body.weights.collectAsStateWithLifecycle(initialValue = null)
    val count by container.workouts.finishedCount.collectAsStateWithLifecycle(initialValue = null)
    val recent by remember { container.workouts.historyPage(3) }.collectAsStateWithLifecycle(initialValue = null)
    var logOpen by remember { mutableStateOf(false) }
    var openDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val today = rememberNow().toLocalDate().toEpochDay()
    val p = profile
    val w = weights
    val lifts = insights
    val total = count
    // Список сразу целиком: иначе, вернувшись с другого экрана, он не нашёл бы прежнее место и встал бы выше.
    if (p == null || w == null || lifts == null || total == null || recent == null) return
    val current = w.lastOrNull { it.weight != null }?.weight ?: p.weightKg
    val strength = lifts.filter { it.status.trend != Trend.NEW }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp),
    ) {
        item(key = "weight") {
            Column {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Вес", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    HeaderButton("График", onOpenWeight)
                }
                Row(Modifier.padding(top = 4.dp)) {
                    FigureText(formatKg(current), Figure.huge, Modifier.weight(1f, fill = false).alignByBaseline())
                    Text("кг", style = MaterialTheme.typography.titleMedium, color = Palette.TextSecondary, modifier = Modifier.alignByBaseline().padding(start = 7.dp))
                }
                val recent = remember(w, today) { WeightTrend.recent(w.weighIns(), today) }
                val line = recent.size >= 2
                if (line) {
                    WeightPath(
                        recent,
                        today,
                        Modifier.padding(top = 14.dp).clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOpenWeight),
                    )
                } else {
                    Spacer(Modifier.height(18.dp))
                }
                Slab(top = if (line) 4.dp else 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 14.dp)) {
                            Text(
                                weightChange(w, today)?.replaceFirstChar { it.uppercase() } ?: if (recent.isEmpty()) "Вес из анкеты" else "Первое взвешивание",
                                style = MaterialTheme.typography.titleSmall,
                                color = Palette.Ivory,
                            )
                            Text(weightNote(recent, p, today), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                        PillButton("Записать вес", { logOpen = true }, compact = true)
                    }
                }
            }
        }
        item(key = "calendar") {
            CalendarBlock(LocalDate.ofEpochDay(today), onOpenCalendar) { openDay = it }
        }
        if (total > 0) {
            item(key = "history") { RecentWorkouts(recent.orEmpty(), total, onOpenHistory, onOpenSession) }
        }
        item(key = "strength") {
            Slab(top = 22.dp, bottom = 8.dp) {
                val rising = strength.filter { it.status.trend == Trend.RISING }
                val top = (rising.sortedByDescending { strengthGain(it)?.share ?: 0.0 } + strength.filter { it !in rising }).take(3)
                HeadLine(
                    if (rising.isEmpty()) "Сила" else "Сила растёт",
                    when {
                        strength.isEmpty() -> ""
                        rising.isEmpty() -> exercisesCount(strength.size)
                        else -> "${exercisesCount(rising.size)} из ${strength.size}"
                    },
                    MaterialTheme.typography.titleLarge,
                    Modifier.padding(bottom = 6.dp),
                )
                if (strength.isEmpty()) {
                    Text(
                        "Здесь появятся упражнения, в которых растёт вес или число повторов",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                top.forEachIndexed { i, x -> LiftRow(x, null, line = i > 0) { onOpenExercise(x.exercise.id) } }
                Hairline()
                if (strength.size > top.size) {
                    ListRow("Сила по всем упражнениям", trailing = "${strength.size}", onClick = onOpenStrength)
                    Hairline()
                }
                ListRow("Мышцы за неделю", onClick = onOpenMuscles)
            }
        }
        item(key = "goals") {
            Column(Modifier.padding(top = 22.dp)) {
                Text(if (com.trenapp.BuildConfig.ACHIEVEMENTS) "Цели и награды" else "Цель и итоги", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
                com.trenapp.ui.screens.motivation.MotivationRows(onOpenAchievements, onOpenReport)
            }
        }
    }
    openDay?.let { DaySheet(it, { openDay = null }, onOpenSession, onOpenDiary) }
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
}

/** Текущий месяц прямо на экране: в какие дни были тренировки. Нажатие на день открывает его подробности. */
@Composable
private fun CalendarBlock(today: LocalDate, onOpenCalendar: () -> Unit, onOpenDay: (Long) -> Unit) {
    val container = appContainer()
    val month = YearMonth.from(today)
    val zone = ZoneId.systemDefault()
    val sessions by remember(month) {
        container.workouts.finishedBetween(
            month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }.collectAsStateWithLifecycle(initialValue = null)
    val trained = remember(sessions) { sessions.orEmpty().map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay() }.toSet() }
    Column(Modifier.padding(top = 16.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Календарь", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            HeaderButton("Открыть", onOpenCalendar, icon = Icons.Rounded.CalendarMonth)
        }
        Text(
            month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ru")).replaceFirstChar { it.uppercase() } +
                when (val n = sessions?.size) {
                    // Ещё читается: не говорим, что тренировок не было.
                    null -> ""
                    0 -> ", тренировок пока не было"
                    else -> ", $n ${plural(n, "тренировка", "тренировки", "тренировок")}"
                },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        MonthGrid(month, today, MonthMarks(CalendarMode.TRAINING, trained = trained), selected = null, onSelect = onOpenDay)
    }
}

/** Последние тренировки сразу на экране, вся история — по кнопке. */
@Composable
private fun RecentWorkouts(recent: List<SessionSummary>, total: Int, onOpenHistory: () -> Unit, onOpenSession: (Long) -> Unit) {
    Column(Modifier.padding(top = 16.dp, bottom = 14.dp)) {
        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Последние тренировки", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            if (total > recent.size) HeaderButton("Все $total", onOpenHistory, Modifier.padding(start = 10.dp))
        }
        recent.forEachIndexed { i, s ->
            if (i > 0) Hairline()
            SessionRow(s) { onOpenSession(s.id) }
        }
    }
}

/** Что значит изменение веса для цели; пока данных мало — что нужно, чтобы это сказать. */
private fun weightNote(recent: List<WeighIn>, p: UserProfile, today: Long): String {
    val last = recent.lastOrNull() ?: return "Взвесьтесь утром натощак, и здесь начнётся линия"
    if (recent.size < 2) return "После второго появится линия"
    // Месяц без взвешиваний: темп уже ничего не говорит о том, что происходит сейчас.
    if (today - last.epochDay > 14) return "Последнее взвешивание ${com.trenapp.domain.Schedule.ago(LocalDate.ofEpochDay(last.epochDay), LocalDate.ofEpochDay(today))}"
    val pace = WeightTrend.kgPerWeek(recent) ?: return if (last.epochDay - recent.first().epochDay < 7) {
        "Темп будет виден через неделю взвешиваний"
    } else {
        "Темп будет виден после третьего взвешивания"
    }
    return WeightTrend.note(p.goal, WeightTrend.verdict(p.goal, last.kg, pace), last.kg - recent.first().kg)
}

/** На сколько вырос рабочий вес (или повторы, секунды) примерно за два месяца. */
internal class Gain(val text: String, val share: Double)

private fun top(x: ExerciseInsight, s: com.trenapp.domain.ExerciseSession): Double = when (x.exercise.trackType) {
    TrackType.WEIGHT_REPS -> s.sets.maxOfOrNull { it.weight } ?: 0.0
    TrackType.TIME -> s.sets.maxOfOrNull { it.durationSec }?.toDouble() ?: 0.0
    else -> s.sets.maxOfOrNull { it.reps }?.toDouble() ?: 0.0
}

internal fun strengthGain(x: ExerciseInsight): Gain? {
    val sessions = x.sessions.filter { it.regular }.sortedBy { it.startedAt }
    val last = sessions.lastOrNull() ?: return null
    val day = 86_400_000L
    val first = sessions.first { it.startedAt >= last.startedAt - 62 * day }
    val was = top(x, first)
    val diff = top(x, last) - was
    if (diff <= 0) return null
    val days = ((last.startedAt - first.startedAt) / day).toInt().coerceAtLeast(1)
    val span = when {
        days >= 53 -> "два месяца"
        days >= 14 -> (days / 7).let { "$it ${com.trenapp.ui.plural(it, "неделю", "недели", "недель")}" }
        else -> "$days ${com.trenapp.ui.plural(days, "день", "дня", "дней")}"
    }
    val unit = when (x.exercise.trackType) {
        TrackType.WEIGHT_REPS -> " кг"
        TrackType.TIME -> " сек"
        else -> " " + com.trenapp.ui.plural(diff.toInt(), "повтор", "повтора", "повторов")
    }
    return Gain("плюс ${formatKg(diff)}$unit за $span", if (was > 0) diff / was else 1.0)
}

/** Упражнение: рисунок, что изменилось и крупно рабочий вес последней тренировки. */
@Composable
private fun LiftRow(x: ExerciseInsight, level: String?, line: Boolean = true, onClick: () -> Unit) {
    val now = x.sessions.filter { it.regular }.maxByOrNull { it.startedAt }?.let { top(x, it) } ?: 0.0
    val unit = when (x.exercise.trackType) {
        TrackType.WEIGHT_REPS -> "кг"
        TrackType.TIME -> "сек"
        else -> "раз"
    }
    val note = when (x.status.trend) {
        Trend.RISING -> strengthGain(x)?.text ?: "растёт"
        Trend.HOLDING -> "держится"
        Trend.STALLED -> "без роста ${x.status.without} ${com.trenapp.domain.ruPlural(x.status.without, "тренировку", "тренировки", "тренировок")}"
        Trend.DECLINING -> "снижается"
        Trend.NEW -> "мало данных"
    }
    DrawingRow(
        frames = appContainer().exerciseImages.frames(x.exercise.id),
        title = x.exercise.name,
        note = if (level == null) note else "$note\n$level",
        line = line,
        onClick = onClick,
    ) {
        if (now > 0) ValueUnit(formatKg(now), unit)
    }
}

/** Сила по всем упражнениям: что растёт, что держится, где встало. */
@Composable
fun StrengthScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val container = appContainer()
    val insights by container.plateau.insights.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        BackBar(onBack)
        val p = profile ?: return@Column
        val items = insights?.filter { it.status.trend != Trend.NEW } ?: return@Column
        LazyColumn(contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp)) {
            item {
                Text("Сила", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                Text(
                    "Растёт в ${items.count { it.status.trend == Trend.RISING }} из ${items.size}. Справа вес последней тренировки.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
            }
            items(items, key = { it.exercise.id }) { x ->
                val level = StrengthLevels.standing(x.exercise, x.sessions.flatMap { s -> s.sets.map { it.weight to it.reps } }, p.weightKg, p.sex)?.level?.title
                LiftRow(x, level?.let { "Уровень: ${it.lowercase()}" }) { onOpen(x.exercise.id) }
            }
        }
    }
}

/** История отдельным экраном: сюда ведёт «Прогресс». */
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpenSession: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        BackBar(onBack)
        HistoryList(onOpenSession, title = "История тренировок")
    }
}

/** Все завершённые тренировки, частями по 10–100. [title] нужен, когда над списком нет подписанной вкладки. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryList(onOpenSession: (Long) -> Unit, title: String? = null) {
    val container = appContainer()
    var limit by rememberSaveable { mutableIntStateOf(FIRST_PAGE) }
    val history by remember(limit) { container.workouts.historyPage(limit) }.collectAsStateWithLifecycle(initialValue = null)
    val count by container.workouts.finishedCount.collectAsStateWithLifecycle(initialValue = null)
    // Пока грузится следующая часть, прежняя остаётся на месте: список не прыгает.
    var shown by remember { mutableStateOf<List<SessionSummary>?>(null) }
    LaunchedEffect(history) { history?.let { shown = it } }
    val list = shown ?: return
    val total = count ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 32.dp)) {
        item {
            if (title != null) Text(title, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
            Text(
                if (total == 0) {
                    "Здесь появятся завершённые тренировки: дата, длительность, подходы и общий поднятый вес."
                } else {
                    "Показано ${list.size} из $total"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = if (title != null) 4.dp else 16.dp, bottom = 14.dp),
            )
        }
        items(list, key = { it.id }) { s ->
            Hairline()
            SessionRow(s) { onOpenSession(s.id) }
        }
        if (total > 0) {
            item(key = "more") {
                val remaining = (total - list.size).coerceAtLeast(0)
                Hairline()
                if (remaining > 0 || list.size > FIRST_PAGE) {
                    FlowRow(
                        Modifier.padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        moreSteps(remaining).forEach { step -> TonalButton("Ещё $step", { limit = list.size + step }, compact = true) }
                        if (list.size > FIRST_PAGE) QuietLink("Свернуть", { limit = FIRST_PAGE })
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: SessionSummary, onClick: () -> Unit) {
    val minutes = (((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000).toInt()
    ListRow(
        title = s.title,
        subtitle = "${minutesCount(minutes)}, ${setsCount(s.sets)}" + if (s.volume > 0) ", ${formatVolume(s.volume)}" else "",
        trailing = formatDate(s.startedAt).substringBefore(","),
        onClick = onClick,
    )
}
