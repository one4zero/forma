package com.trenapp.ui.screens.motivation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.Muscle
import com.trenapp.domain.Achievement
import com.trenapp.domain.GoalProgress
import com.trenapp.domain.GoalType
import com.trenapp.domain.MonthGoal
import com.trenapp.domain.MuscleWeek
import com.trenapp.domain.WeekStreak
import com.trenapp.domain.formatKg
import com.trenapp.domain.mondayOf
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.BodyMap
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.GOAL_BURST_MS
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.components.goalBurst
import com.trenapp.ui.plural
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")

private fun weeks(n: Int) = "$n ${plural(n, "неделя", "недели", "недель")}"

/** «Серия 5 недель. Ещё 2 тренировки, и будет шестая»; null — показывать нечего. */
fun streakText(s: WeekStreak, today: LocalDate = LocalDate.now()): String? {
    val more = "${s.left} ${plural(s.left, "тренировка", "тренировки", "тренировок")}"
    val daysLeft = 8 - today.dayOfWeek.value
    return when {
        s.weekMet && s.current <= 1 -> "План недели выполнен, серия началась"
        s.weekMet -> "План недели выполнен, ${weeks(s.current)} подряд"
        s.current > 0 && s.left <= daysLeft -> "По плану ${weeks(s.current)}, до следующей ещё $more"
        s.current > 0 -> "По плану ${weeks(s.current)} подряд"
        s.done > 0 && s.left <= daysLeft -> "Ещё $more, и начнётся серия недель"
        else -> null
    }
}

private fun monthName(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL_STANDALONE, ru)

fun goalTitle(d: LocalDate = LocalDate.now()) = "Цель на ${monthName(d)}"

fun goalText(p: GoalProgress): String = when (p.goal.type) {
    GoalType.WORKOUTS -> "${p.done} из ${p.goal.target} ${plural(p.goal.target, "тренировки", "тренировок", "тренировок")}"
    GoalType.WATER -> "вода ${p.done} из ${p.goal.target} дн."
    GoalType.PROTEIN -> "белок ${p.done} из ${p.goal.target} дн."
    GoalType.KCAL -> "калории ${p.done} из ${p.goal.target} дн."
}

/** Цель месяца строкой со шкалой; когда она достигнута, на шкале один раз играет всплеск. */
@Composable
fun GoalLine(p: GoalProgress, modifier: Modifier = Modifier) {
    val store = appContainer().profileStore
    var burst by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    LaunchedEffect(p.reached, p.goal) {
        if (p.reached && store.cheerMonthGoal("${today.year}-${today.monthValue}:${p.goal.encode()}")) {
            delay(500)
            burst = true
            delay(GOAL_BURST_MS + 200L)
            burst = false
        }
    }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (p.reached) "${goalTitle(today)} выполнена" else goalTitle(today),
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Ivory,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(goalText(p), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Meter(p.fraction, Palette.Ivory, Modifier.goalBurst(burst, Palette.Ivory, 1.4f), height = 6.dp, animated = true)
    }
}

/** Цель, достижения и итоги месяца на вкладке «Прогресс». */
@Composable
fun MotivationCard(onOpenAchievements: () -> Unit, onOpenReport: () -> Unit) {
    val container = appContainer()
    val today = LocalDate.now().toEpochDay()
    val goal by remember(today) { container.motivation.goal(today) }.collectAsStateWithLifecycle(initialValue = null)
    val streak by container.motivation.streak.collectAsStateWithLifecycle(initialValue = null)
    var achievements by remember { mutableStateOf<List<Achievement>?>(null) }
    LaunchedEffect(streak) { achievements = container.motivation.achievements() }
    var sheet by remember { mutableStateOf(false) }

    SoftCard(padding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)) {
        val g = goal
        if (g == null) {
            ListRow("Цель на месяц", subtitle = "Например, 16 тренировок или 20 дней с нормой воды", onClick = { sheet = true })
        } else {
            ListRow(
                if (g.reached) "${goalTitle()} выполнена" else goalTitle(),
                subtitle = goalText(g).replaceFirstChar { it.uppercase() } + when {
                    g.reached -> ""
                    !g.reachable -> ", дней уже не хватит"
                    else -> ", осталось ${g.daysLeft} ${plural(g.daysLeft, "день", "дня", "дней")}"
                },
                onClick = { sheet = true },
            )
            Meter(g.fraction, Palette.Ivory, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp), height = 5.dp, animated = true)
        }
        HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
        val s = streak
        ListRow(
            "Достижения",
            subtitle = listOfNotNull(
                achievements?.let { a -> "${a.count { it.unlocked }} из ${a.size}" },
                s?.takeIf { it.best > 0 }?.let { "лучшая серия ${weeks(it.best)}" },
            ).joinToString(", ").ifEmpty { null },
            onClick = onOpenAchievements,
        )
        HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
        ListRow("Итоги месяца", subtitle = "Картинка, которой можно поделиться", onClick = onOpenReport)
    }
    if (sheet) GoalSheet(goal?.goal) { sheet = false }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GoalSheet(current: MonthGoal?, onDismiss: () -> Unit) {
    val store = appContainer().profileStore
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(current?.type ?: GoalType.WORKOUTS) }
    var target by remember { mutableIntStateOf(current?.target ?: GoalType.WORKOUTS.start) }
    var removing by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Card,
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp).navigationBarsPadding()) {
            Text("Цель на месяц", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
            Text(
                "Одна, чтобы не распыляться. В новом месяце счёт начнётся заново с той же целью.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalType.entries.forEach { t ->
                    FilterPill(t.title, t == type, {
                        type = t
                        target = if (t == current?.type) current.target else t.start
                    }, container = Palette.CardHighest)
                }
            }
            Spacer(Modifier.height(12.dp))
            StepperRow(
                if (type == GoalType.WORKOUTS) "Тренировок за месяц" else "Дней за месяц",
                "$target",
                onMinus = { target -= 1 },
                onPlus = { target += 1 },
                canMinus = target > 1,
                canPlus = target < type.max,
            )
            Spacer(Modifier.height(14.dp))
            PillButton("Сохранить", {
                scope.launch {
                    store.setMonthGoal(MonthGoal(type, target))
                    onDismiss()
                }
            }, Modifier.fillMaxWidth())
            if (current != null) QuietLink("Убрать цель", { removing = true })
        }
    }
    if (removing) {
        ConfirmDialog(
            title = "Убрать цель месяца?",
            text = "Записи останутся, пропадёт только сама цель.",
            confirm = "Убрать",
            destructive = true,
            onConfirm = {
                removing = false
                scope.launch {
                    store.setMonthGoal(null)
                    onDismiss()
                }
            },
            onDismiss = { removing = false },
        )
    }
}

/** Карта мышц за неделю: эту или прошлую. */
@Composable
fun MuscleCard() {
    val container = appContainer()
    var week by rememberSaveable { mutableIntStateOf(0) }
    val monday = mondayOf(LocalDate.now().toEpochDay()) - 7L * week
    val load by remember(monday) { container.motivation.muscles(monday) }.collectAsStateWithLifecycle(initialValue = emptyMap())
    var picked by rememberSaveable { mutableStateOf<Muscle?>(null) }
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Мышцы за неделю", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(
                "${load.count { it.value > 0 }} из ${MuscleWeek.shown.size}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        SegmentedPills(listOf("Эта неделя", "Прошлая"), week, { week = it }, container = Palette.CardHigh)
        Spacer(Modifier.height(14.dp))
        BodyMap(load, picked, { picked = if (it == picked) null else it }, Modifier.padding(horizontal = 12.dp))
        Spacer(Modifier.height(10.dp))
        val m = picked
        val rest = MuscleWeek.shown.filter { (load[it] ?: 0.0) <= 0 }
        Text(
            when {
                m != null -> {
                    val sets = load[m] ?: 0.0
                    if (sets <= 0) "${m.title}: подходов не было" else "${m.title}: ${formatKg(sets)} ${setsWord(sets)}"
                }
                rest.size == MuscleWeek.shown.size -> if (week == 0) "Первая тренировка недели закрасит первые мышцы" else "На той неделе тренировок не было"
                rest.isEmpty() -> "Нагрузку получило всё тело"
                rest.size <= 6 -> "Без нагрузки: ${rest.joinToString(", ") { it.title.lowercase() }}"
                else -> "Нажмите на мышцу, чтобы увидеть, сколько подходов она получила"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Ivory,
        )
        Text(
            "Чем темнее красный, тем больше подходов, самый тёмный с ${MuscleWeek.FULL.toInt()} за неделю. Серые не работали. Вспомогательной мышце засчитывается половина подхода.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
    }
}

private fun setsWord(v: Double): String = if (v % 1.0 == 0.0) plural(v.toInt(), "подход", "подхода", "подходов") else "подхода"

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)

/** Одно достижение: полученное светлое, с датой, если её видно; остальные — со шкалой. */
@Composable
fun AchievementRow(a: Achievement, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                a.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (a.unlocked) Palette.Ivory else Palette.TextSecondary,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                if (a.unlocked) a.day?.let { LocalDate.ofEpochDay(it).format(dayFormat) } ?: "получено" else a.progress,
                style = MaterialTheme.typography.bodySmall,
                color = if (a.unlocked) Palette.TextSecondary else Palette.TextHint,
            )
        }
        Text(a.text, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
        if (!a.unlocked) {
            Spacer(Modifier.height(6.dp))
            Meter(a.fraction, Palette.TextSecondary, height = 4.dp)
        }
    }
}

/** Новые достижения в итогах тренировки: появляются один раз, со всплеском. */
@Composable
fun FreshAchievementsCard(list: List<Achievement>) {
    var burst by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500)
        burst = true
    }
    SoftCard {
        Text(
            if (list.size == 1) "Новое достижение" else "Новые достижения: ${list.size}",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ivory,
            modifier = Modifier.fillMaxWidth().goalBurst(burst, Palette.Ivory, 1.4f),
        )
        list.forEach { AchievementRow(it) }
    }
}
