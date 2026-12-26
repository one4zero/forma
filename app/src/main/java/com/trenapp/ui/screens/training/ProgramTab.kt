package com.trenapp.ui.screens.training

import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.i18n.uncap
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.FitTitle
import com.trenapp.ui.components.DrawingRow
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.Accent
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ActiveProgram
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.Setup
import com.trenapp.ui.aboutMinutes
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.PinnedBottom
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Раздел «Программа» на вкладке «Тренировки», тремя блоками: ближайший день списком упражнений, на полосе
 * все дни программы и под ней свободная тренировка. Кнопка «Начать» всегда под рукой, над вкладками.
 */
@Composable
internal fun ProgramPage(
    onOpenDay: (Long) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenOverview: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenProgress: (String) -> Unit,
) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    // null — ещё читается; пустой список — программы нет.
    val loaded by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val program = loaded?.firstOrNull()
    val unfinished by container.workouts.unfinished.collectAsStateWithLifecycle(initialValue = null)
    // Подсказки приходят вместе: появись они после списка, он потерял бы место, где его оставили.
    val loadedNotices by container.plateau.notices.collectAsStateWithLifecycle(initialValue = null)
    val fast = com.trenapp.ui.screens.fasting.rememberFastSettings()
    val now = com.trenapp.ui.screens.fasting.rememberNow(60_000)
    val scope = rememberCoroutineScope()
    var rebuild by rememberSaveable { mutableStateOf(false) }
    val saved by container.programs.saved.collectAsStateWithLifecycle(initialValue = null)
    val fastNote = if (fast.isFastDay(now.toLocalDate().toEpochDay())) {
        fast.times(now.toLocalDate())?.let { t ->
            if (now.toLocalTime() < t.iftar.plusMinutes(150)) t("Сегодня пост. ") + com.trenapp.domain.FastingAdvice.workoutTiming(t) + "." else null
        } ?: t("Сегодня пост: тренировка без отказа, веса держим, кардио спокойное.")
    } else {
        null
    }

    if (loaded == null) return
    val p = program
    if (p == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = listEnd())) {
            BuildProgramCard(profile, onBuild = { chosen ->
                scope.launch {
                    container.programs.generate(chosen)
                    onOpenOverview()
                }
            })
            Block(top = 24.dp, cardTop = 4.dp, cardBottom = 4.dp) {
                if (Look.flat) Hairline()
                ListRow(
                    t("Свободная тренировка"),
                    subtitle = t("Добавляйте упражнения по ходу, подходы сохранятся в истории"),
                    onClick = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } },
                )
            }
        }
        return
    }
    val notices = loadedNotices ?: return

    val next = p.nextDay
    val running = unfinished
    val today = java.time.LocalDate.now()
    val since = remember(today) { today.minusDays(21).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val recent by remember(since) { container.workouts.finishedStartsSince(since) }.collectAsStateWithLifecycle(initialValue = null)
    val nextLabel = recent?.let { list ->
        val days = list.map { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        com.trenapp.domain.Schedule.label(com.trenapp.domain.Schedule.nextDate(days, p.program.daysPerWeek, today), today)
    }.orEmpty()
    val pinned = running != null || next != null
    PinnedBottom(
        bottom = if (!pinned) null else ({
            // Кнопка не уезжает вместе со списком: упражнений в дне может быть и десять.
            if (running != null) {
                PillButton(t("Продолжить тренировку"), { onOpenWorkout(running.id) }, Modifier.fillMaxWidth())
            } else if (next != null) {
                PillButton(
                    t("Начать тренировку"),
                    { scope.launch { onOpenWorkout(container.workouts.startFromDay(next)) } },
                    Modifier.fillMaxWidth(),
                    enabled = next.exercises.isNotEmpty(),
                )
            }
        }),
    ) { end ->
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = end + 32.dp),
        // У карточек просвет свой.
        verticalArrangement = Arrangement.spacedBy(if (Look.flat) 12.dp else 0.dp),
    ) {
        item(key = "day") {
            Block(cardBottom = 8.dp) {
                Row(Modifier.padding(top = if (Look.flat) 10.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitTitle(
                        when {
                            running != null -> t("Тренировка идёт")
                            next == null -> t("Программа")
                            else -> nextLabel.cap()
                        },
                        MaterialTheme.typography.titleLarge,
                        Modifier.weight(1f),
                        maxLines = 3,
                    )
                    if (next != null) HeaderButton(t("Весь день и правка"), { onOpenDay(next.day.id) }, Modifier.padding(start = 10.dp))
                }
                FigureText(next?.day?.name ?: p.program.name, Figure.large, Modifier.fillMaxWidth())
                if (next != null) {
                    Text(
                        "${exercisesCount(next.exercises.size)}, ${aboutMinutes(next.minutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                    )
                }
                val notes = listOfNotNull(
                    if (p.reentryDaysLeft > 0) {
                        t("Облегчённый режим ещё {0} {1}: по 2 рабочих подхода и запас 3–4 повтора.", p.reentryDaysLeft, daysWord(p.reentryDaysLeft))
                    } else {
                        null
                    },
                    fastNote,
                )
                notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 10.dp)) }
                next?.exercises?.forEachIndexed { i, e ->
                    DrawingRow(
                        frames = container.exerciseImages.frames(e.exercise.id),
                        title = e.exercise.name,
                        note = shortPlan(e),
                        line = i > 0,
                        onClick = { onOpenExercise(e.exercise.id) },
                    )
                }
            }
        }
        if (notices.week != null || notices.weekReason != null) {
            item(key = "week") {
                DeloadWeekCard(
                    active = notices.week,
                    reason = notices.weekReason,
                    onStart = { scope.launch { container.plateau.startWeek() } },
                    onSkip = { scope.launch { container.plateau.skipWeek() } },
                    onEnd = { s -> scope.launch { container.plateau.endWeek(s) } },
                )
            }
        }
        if (notices.stalls.isNotEmpty() && notices.week == null) {
            item(key = "stalls") {
                StallsCard(
                    notices.stalls,
                    onApply = { s -> scope.launch { container.plateau.apply(s) } },
                    onHold = { s -> scope.launch { container.plateau.apply(s, com.trenapp.domain.StepKind.HOLD) } },
                    onOpen = onOpenProgress,
                )
            }
        }
        if (notices.returns.isNotEmpty()) {
            item(key = "returns") {
                ReturnsCard(notices.returns, onDecide = { r, revert -> scope.launch { container.plateau.finishReturn(r, revert) } })
            }
        }
        item(key = "days") {
            DaysCard(
                p,
                onOpenDay = onOpenDay,
                onOpenOverview = onOpenOverview,
                onRebuild = { rebuild = true },
            )
        }
        item(key = "free") {
            Block(cardTop = 4.dp, cardBottom = 4.dp) {
                ListRow(
                    t("Свободная тренировка"),
                    subtitle = t("Без программы, упражнения добавляете по ходу"),
                    onClick = { scope.launch { onOpenWorkout(container.workouts.startEmpty()) } },
                )
            }
        }
    }
    }

    if (rebuild) {
        SetupSheet(
            profile, p.program, saved,
            onDismiss = { rebuild = false },
            onBuild = { chosen ->
                scope.launch {
                    container.programs.generate(chosen)
                    onOpenOverview()
                }
            },
            onBringBack = { old, gear -> scope.launch { container.programs.bringBack(old, gear) } },
        )
    }
}

@Composable
private fun BuildProgramCard(profile: UserProfile, onBuild: (UserProfile) -> Unit) {
    val mine = SetupChoice.of(profile)
    var c by rememberSaveable(mine, stateSaver = SetupChoice.Saver) { mutableStateOf(mine) }
    SoftCard(line = false) {
        Text(t("Соберём программу под вашу цель"), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Text(
            t("Цель «{0}», опыт «{1}». ", profile.goal.short, profile.experience.title.low()) +
                tr(ProgramAdvisor.repScheme(profile.goal, Setup(c.place, c.gear, c.accent))) + ".",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        SetupFields(c) { c = it }
        Spacer(Modifier.height(20.dp))
        PillButton(t("Собрать программу"), { onBuild(c.into(profile)) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun DaysPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (2..6).forEach { d ->
            val isSel = d == selected
            Surface(
                selected = isSel,
                onClick = { onSelect(d) },
                shape = ControlShape,
                color = if (isSel) Palette.Ivory else Palette.CardHighest,
                modifier = Modifier.weight(1f).height(52.dp).semantics { role = Role.RadioButton },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "$d",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isSel) Palette.Ground else Palette.Ivory,
                    )
                }
            }
        }
    }
}

/** «4 × 6–8»: без отдыха, его видно на самом упражнении. */
internal fun shortPlan(e: com.trenapp.data.repo.PlannedExercise): String = planLabel(e).substringBefore(",")

/** Что можно поменять и под что программа собрана сейчас. */
private fun setupText(p: ActiveProgram): String {
    val accent = ProgramFit.accentOf(p.program)
    return t("Зал или дом, дни и акцент. Сейчас ") + placeText(ProgramFit.placeOf(p.program), ProgramFit.gearOf(p.program)).uncap() +
        if (accent == Accent.EVEN) "" else t(", акцент: {0}", accent.title)
}

/** Дни программы на своей полосе, отдельно от ближайшей тренировки: название, мышцы, длительность. */
@Composable
private fun DaysCard(p: ActiveProgram, onOpenDay: (Long) -> Unit, onOpenOverview: () -> Unit, onRebuild: () -> Unit) {
    Slab(if (Look.flat) Modifier.padding(top = 14.dp) else Modifier, top = 16.dp, bottom = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Дни программы"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            HeaderButton(t("Вся программа"), onOpenOverview)
        }
        p.days.forEachIndexed { i, d ->
            if (i > 0) Hairline()
            ListRow(
                title = d.day.name,
                subtitle = d.day.focus.ifBlank { null },
                trailing = if (d.day.dayIndex == p.nextDay?.day?.dayIndex) t("следующий") else t("{0} мин", d.minutes),
                onClick = { onOpenDay(d.day.id) },
            )
        }
        Hairline()
        ListRow(
            t("Пересобрать программу"),
            subtitle = setupText(p),
            onClick = onRebuild,
        )
    }
}
