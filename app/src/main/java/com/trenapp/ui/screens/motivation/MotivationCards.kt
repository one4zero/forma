package com.trenapp.ui.screens.motivation

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.trenapp.ui.components.FactLine
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.GOAL_BURST_MS
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.components.goalBurst
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val ru get() = I18n.locale

private fun weeks(n: Int) = "$n ${plural(n, "неделя", "недели", "недель")}"

/** «Серия 5 недель. Ещё 2 тренировки, и будет шестая»; null — показывать нечего. */
fun streakText(s: WeekStreak, today: LocalDate = LocalDate.now()): String? {
    val more = "${s.left} ${plural(s.left, "тренировка", "тренировки", "тренировок")}"
    val daysLeft = 8 - today.dayOfWeek.value
    return when {
        s.weekMet && s.current <= 1 -> t("План недели выполнен, серия началась")
        s.weekMet -> t("План недели выполнен, {0} подряд", weeks(s.current))
        s.current > 0 && s.left <= daysLeft -> t("По плану {0}, до следующей ещё {1}", weeks(s.current), more)
        s.current > 0 -> t("По плану {0} подряд", weeks(s.current))
        s.done > 0 && s.left <= daysLeft -> t("Ещё {0}, и начнётся серия недель", more)
        else -> null
    }
}

private fun monthName(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL_STANDALONE, ru)

fun goalTitle(d: LocalDate = LocalDate.now()) = t("Цель на {0}", monthName(d))

fun goalText(p: GoalProgress): String = when (p.goal.type) {
    GoalType.WORKOUTS -> if (p.done > p.goal.target) {
        t("{0} при плане {1}", p.done, p.goal.target)
    } else {
        t("{0} из {1} {2}", p.done, p.goal.target, plural(p.goal.target, "тренировки", "тренировок", "тренировок"))
    }
    GoalType.WATER -> t("вода {0} из {1} дн.", p.done, p.goal.target)
    GoalType.PROTEIN -> t("белок {0} из {1} дн.", p.done, p.goal.target)
    GoalType.KCAL -> t("калории {0} из {1} дн.", p.done, p.goal.target)
}

/** Цель месяца строкой. Шкала нужна, пока цель впереди; когда она достигнута, один раз играет всплеск. */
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
    Column(modifier.fillMaxWidth().goalBurst(burst, Palette.Ivory, 1.4f)) {
        // «вода 13 из 20 дн.»: слово к названию, само число ярче остального.
        val words = goalText(p)
        val at = words.indexOf("${p.done}")
        FactLine(
            words.take(at).trim().let { kind -> goalTitle(today) + (if (p.reached) t(" выполнена") else "") + if (kind.isEmpty()) "" else ", $kind" },
            "${p.done}",
            words.drop(at + "${p.done}".length).trim(),
            progress = if (p.reached) null else p.fraction,
        )
    }
}

/** Цель, достижения (если раздел включён) и итоги месяца строками на вкладке «Прогресс». */
@Composable
fun MotivationRows(onOpenAchievements: () -> Unit, onOpenReport: () -> Unit) {
    val container = appContainer()
    val today = LocalDate.now().toEpochDay()
    val goal by remember(today) { container.motivation.goal(today) }.collectAsStateWithLifecycle(initialValue = null)
    var sheet by remember { mutableStateOf(false) }

    Column {
        val g = goal
        if (g == null) {
            ListRow(t("Цель на месяц"), subtitle = t("Например, 16 тренировок или 20 дней с нормой воды"), onClick = { sheet = true })
        } else {
            ListRow(
                if (g.reached) t("{0} выполнена", goalTitle()) else goalTitle(),
                subtitle = goalText(g).cap() + when {
                    g.reached -> ""
                    !g.reachable -> t(", дней уже не хватит")
                    else -> I18n.fill(plural(g.daysLeft, ", остался {0} день", ", осталось {0} дня", ", осталось {0} дней"), arrayOf(g.daysLeft))
                },
                onClick = { sheet = true },
            )
            if (!g.reached) Meter(g.fraction, Palette.Fill, Modifier.padding(bottom = 16.dp), height = 3.dp, animated = true)
        }
        HorizontalDivider(color = Palette.Divider)
        if (com.trenapp.BuildConfig.ACHIEVEMENTS) {
            AchievementsRow(onOpenAchievements)
            HorizontalDivider(color = Palette.Divider)
        }
        ListRow(t("Итоги месяца"), subtitle = t("Картинка, которой можно поделиться"), onClick = onOpenReport)
    }
    if (sheet) GoalSheet(goal?.goal) { sheet = false }
}

@Composable
private fun AchievementsRow(onOpen: () -> Unit) {
    val container = appContainer()
    val streak by container.motivation.streak.collectAsStateWithLifecycle(initialValue = null)
    var achievements by remember { mutableStateOf<List<Achievement>?>(null) }
    LaunchedEffect(streak) { if (streak != null) achievements = container.motivation.achievements() }
    val s = streak
    ListRow(
        t("Достижения"),
        subtitle = listOfNotNull(
            achievements?.let { a -> t("{0} из {1}", a.count { it.unlocked }, a.size) },
            s?.takeIf { it.best > 0 }?.let { t("лучшая серия {0}", weeks(it.best)) },
        ).joinToString(", ").ifEmpty { null },
        onClick = onOpen,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GoalSheet(current: MonthGoal?, onDismiss: () -> Unit) {
    val store = appContainer().profileStore
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(current?.type ?: GoalType.WORKOUTS) }
    var target by remember { mutableIntStateOf(current?.target ?: GoalType.WORKOUTS.start) }
    var removing by remember { mutableStateOf(false) }
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            Column(Modifier.padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
                Text(t("Цель на месяц"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Text(
                    t("Одна, чтобы не распыляться. В новом месяце счёт начнётся заново с той же целью."),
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
                    if (type == GoalType.WORKOUTS) t("Тренировок за месяц") else t("Дней за месяц"),
                    "$target",
                    onMinus = { target -= 1 },
                    onPlus = { target += 1 },
                    canMinus = target > 1,
                    canPlus = target < type.max,
                )
                Spacer(Modifier.height(14.dp))
                PillButton(t("Сохранить"), {
                    scope.launch {
                        store.setMonthGoal(MonthGoal(type, target))
                        onDismiss()
                    }
                }, Modifier.fillMaxWidth())
                if (current != null) QuietLink(t("Убрать цель"), { removing = true })
            }
        }
    }
    if (removing) {
        ConfirmDialog(
            title = t("Убрать цель месяца?"),
            text = t("Записи останутся, пропадёт только сама цель."),
            confirm = t("Убрать"),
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

/** Экран «Мышцы за неделю». */
@Composable
fun MusclesScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        com.trenapp.ui.components.BackBar(onBack)
        Column(Modifier.padding(start = com.trenapp.ui.components.PagePad, end = com.trenapp.ui.components.PagePad, bottom = 32.dp)) {
            com.trenapp.ui.components.Block { MuscleCard() }
        }
    }
}

/** Карта мышц за неделю: эту или прошлую. */
@Composable
private fun MuscleCard() {
    val container = appContainer()
    var week by rememberSaveable { mutableIntStateOf(0) }
    val monday = mondayOf(LocalDate.now().toEpochDay()) - 7L * week
    val loaded by remember(monday) { container.motivation.muscles(monday) }.collectAsStateWithLifecycle(initialValue = null)
    val load = loaded.orEmpty()
    var picked by rememberSaveable { mutableStateOf<Muscle?>(null) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Мышцы за неделю"), style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(
                t("{0} из {1}", load.count { it.value > 0 }, MuscleWeek.shown.size),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        SegmentedPills(listOf(t("Эта неделя"), t("Прошлая")), week, { week = it }, container = Palette.CardHigh)
        Spacer(Modifier.height(14.dp))
        BodyMap(loaded, picked, { picked = if (it == picked) null else it }, Modifier.padding(horizontal = 12.dp))
        Spacer(Modifier.height(10.dp))
        val m = picked
        val rest = MuscleWeek.shown.filter { (load[it] ?: 0.0) <= 0 }
        Text(
            when {
                m != null -> {
                    val sets = load[m] ?: 0.0
                    if (sets <= 0) t("{0}: подходов не было", m.title) else "${m.title}: ${formatKg(sets)} ${setsWord(sets)}"
                }
                rest.size == MuscleWeek.shown.size -> if (week == 0) t("Первая тренировка недели закрасит первые мышцы") else t("На той неделе тренировок не было")
                rest.isEmpty() -> t("Нагрузку получило всё тело")
                rest.size <= 6 -> t("Без нагрузки: {0}", rest.joinToString(", ") { it.title.low() })
                else -> t("Нажмите на мышцу, чтобы увидеть, сколько подходов она получила")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Ivory,
        )
        Text(
            t("Чем гуще красный, тем больше подходов, полный цвет с {0} за неделю. Вспомогательной мышце засчитывается половина подхода.", MuscleWeek.FULL.toInt()),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
    }
}

private fun setsWord(v: Double): String = if (v % 1.0 == 0.0) plural(v.toInt(), "подход", "подхода", "подходов") else t("подхода")
