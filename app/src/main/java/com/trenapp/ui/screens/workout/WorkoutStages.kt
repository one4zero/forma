package com.trenapp.ui.screens.workout

import com.trenapp.i18n.t
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.PanelShape
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.lift
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.repo.ActiveWorkout
import com.trenapp.domain.RestState
import com.trenapp.domain.Warmup
import com.trenapp.domain.WorkoutEstimate
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.FitTitle
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.Motion
import com.trenapp.ui.components.OneLine
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.capped
import com.trenapp.ui.components.formatTimer
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.CardPad
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.components.strip
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import com.trenapp.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Разминка — первый шаг тренировки и стоит на месте упражнения: шаги раскрыты, одна главная кнопка
 * ведёт к первому упражнению.
 */
@Composable
internal fun WarmupStage(home: Boolean, onDone: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    Block(modifier, cardBottom = 6.dp) {
        FitTitle(t("Разминка"), Figure.small, Modifier.fillMaxWidth().padding(top = onSheet(8.dp)))
        Text(
            Warmup.note(home),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
        )
        Slab(top = onSheet(18.dp), bottom = 12.dp) {
            Warmup.steps(home).forEachIndexed { i, step ->
                Row(Modifier.padding(bottom = 12.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = Palette.TextHint, modifier = Modifier.width(22.dp))
                    Text(step, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                }
            }
            PillButton(t("Приступить к упражнениям"), onDone, Modifier.fillMaxWidth().padding(top = 6.dp))
            QuietLink(t("Начать без разминки"), onSkip, Modifier.padding(top = 4.dp).offset(x = (-6).dp))
        }
    }
}

/**
 * Верх тренировки: номер упражнения и время, пауза и меню, под ними подробности. У карточек это панель с чертой
 * сделанных подходов, в ровном виде строка лежит прямо на листе.
 */
@Composable
internal fun WorkoutTop(w: ActiveWorkout?, content: @Composable ColumnScope.() -> Unit) {
    if (Look.flat) {
        Column(Modifier.fillMaxWidth(), content = content)
        return
    }
    Column(
        Modifier.padding(start = CardGap, end = CardGap, top = 6.dp).fillMaxWidth().lift().background(Palette.Card, PanelShape).clip(PanelShape),
    ) {
        OnCard { content() }
        if (w != null && w.totalSets > 0) {
            Meter(
                w.doneSets / w.totalSets.toFloat(), Palette.Fill,
                Modifier.padding(start = CardPad, end = CardPad, bottom = 12.dp), height = 4.dp, animated = true, track = Palette.Track,
            )
        }
    }
}

/** Что идёт и сколько времени прошло. Нажатие раскрывает подробности под шапкой, повторное убирает их. */
@Composable
internal fun RowScope.WorkoutHeader(title: String, w: ActiveWorkout, open: Boolean, onToggle: () -> Unit, now: () -> Long) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(Motion.FAST), label = "arrow")
    Row(
        Modifier
            .weight(1f)
            .clip(ControlShape)
            .clickable(role = Role.Button, onClickLabel = if (open) t("Скрыть подробности") else t("Подробности тренировки"), onClick = onToggle)
            .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            OneLine(title, MaterialTheme.typography.titleMedium, Palette.Ivory)
            StatusLine(w, now)
        }
        Icon(
            Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = Palette.TextSecondary,
            modifier = Modifier.padding(start = 6.dp).size(22.dp).rotate(turn),
        )
    }
}

internal fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "$h:${"%02d".format(m)}:${"%02d".format(sec)}" else "$m:${"%02d".format(sec)}"
}

/** Сколько примерно осталось, минут. */
@Composable
private fun minutesLeft(w: ActiveWorkout, wall: Long): Int {
    val stopwatch by appContainer().restTimer.stopwatch.collectAsStateWithLifecycle()
    val active = w.activeMs(wall)
    val lastDone = w.exercises.flatMap { it.sets }.mapNotNull { if (it.isDone) it.completedAt else null }.maxOrNull()
    val pausedSince by appContainer().workouts.pausedSinceMark.collectAsStateWithLifecycle()
    val since = if (lastDone != null) ((w.session.pausedAt ?: wall) - lastDone - pausedSince).coerceAtLeast(0) else active
    return ((WorkoutEstimate.remainingMs(w.exercises, active, since, stopwatch?.setId) + 59_999) / 60_000).toInt()
}

/** «12:40, ещё ≈ 48 мин»: сколько идёт тренировка и сколько примерно ещё. */
@Composable
private fun StatusLine(w: ActiveWorkout, now: () -> Long) {
    val wall = now()
    val left = minutesLeft(w, wall)
    OneLine(
        clock(w.activeMs(wall)) + when {
            w.isPaused -> t(", пауза")
            w.exercises.isEmpty() -> ""
            w.totalSets > 0 && w.doneSets == w.totalSets -> t(", всё сделано")
            else -> t(", ещё ≈ {0} мин", left)
        },
        MaterialTheme.typography.bodySmall.tabular(),
        Palette.TextSecondary,
    )
}

private val hourFormat get() = DateTimeFormatter.ofPattern("H:mm")

private fun hour(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(hourFormat)

/** Подробности идущей тренировки под шапкой. Нажатие в любом месте убирает их. */
@Composable
internal fun WorkoutDetails(open: Boolean, w: ActiveWorkout, onHide: () -> Unit, now: () -> Long) {
    AnimatedVisibility(open, enter = Motion.open, exit = Motion.close) {
        val wall = now()
        val left = minutesLeft(w, wall)
        val rests = remember(w) { w.exercises.flatMap { it.sets }.mapNotNull { s -> s.restSec.takeIf { s.isDone && it > 0 } } }
        val paused = w.session.pausedMs + (w.session.pausedAt?.let { (wall - it).coerceAtLeast(0) } ?: 0L)
        val facts = buildList {
            add(clock(w.activeMs(wall)) to t("идёт, начало в {0}", hour(w.session.startedAt)))
            if (left > 0) add(t("≈ {0} мин", left) to t("осталось, до {0}", hour(wall + left * 60_000L)))
            add(t("{0} из {1}", w.doneSets, w.totalSets) to t("подходов"))
            add(t("{0} из {1}", w.doneExercises, w.exercises.size) to t("упражнений"))
            if (w.volume > 0) add(formatVolume(w.volume) to t("поднято"))
            if (rests.isNotEmpty()) add(formatTimer(rests.average().toLong() * 1000) to t("отдых в среднем"))
            if (paused >= 1000) add(clock(paused) to t("на паузе"))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Slab)
                .clickable(onClickLabel = t("Скрыть подробности"), onClick = onHide)
                .padding(start = StripPad, end = StripPad, top = if (Look.flat) 14.dp else 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // На панели черта сделанного видна и без подробностей.
            if (Look.flat && w.totalSets > 0) Meter(w.doneSets / w.totalSets.toFloat(), Palette.Ivory, height = 4.dp)
            facts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pair.forEach { (value, label) ->
                        Column(Modifier.weight(1f)) {
                            OneLine(value, MaterialTheme.typography.titleMedium.tabular(), Palette.Ivory)
                            Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Что стоит полосой под списком. */
internal sealed interface Strip {
    data object None : Strip
    data object Paused : Strip
    data class Rest(val state: RestState) : Strip
}

private val StripPad get() = if (Look.flat) PagePad else CardPad

/** Полоса отдыха или паузы под списком: выезжает снизу и уезжает туда же, список плавно подстраивается. */
@Composable
internal fun BottomStrip(
    strip: Strip,
    tick: () -> Long,
    pausedMs: () -> Long,
    onResume: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onStart: () -> Unit,
) {
    AnimatedContent(
        targetState = strip,
        transitionSpec = { (Motion.riseIn togetherWith Motion.sinkOut).using(SizeTransform(clip = false) { _, _ -> tween(Motion.FAST) }) },
        contentKey = { it::class },
        contentAlignment = Alignment.BottomCenter,
        label = "strip",
    ) { s ->
        when (s) {
            Strip.None -> Spacer(Modifier.fillMaxWidth().height(0.dp))
            Strip.Paused -> PauseBar(pausedMs, onResume)
            is Strip.Rest -> RestStrip(s.state, tick, onMinus, onPlus, onStart)
        }
    }
}

/**
 * Отдых: крупно время, рядом −15 и +15, справа «Начать подход» — отдых кончается, и на экране снова текущий
 * подход. Черта сверху укорачивается вместе со временем. Когда время вышло, видно, сколько прошло сверх.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestStrip(state: RestState, now: () -> Long, onMinus: () -> Unit, onPlus: () -> Unit, onStart: () -> Unit) {
    val remaining = state.frozenLeftMs ?: (state.endsAt - now())
    val over = remaining <= 0
    Column(Modifier.strip()) {
        // На карточке черта отступает от скруглённых углов.
        Meter(
            if (over) 0f else remaining / state.totalMs.toFloat(),
            Palette.TextSecondary,
            if (Look.flat) Modifier else Modifier.padding(start = CardPad, end = CardPad, top = 12.dp),
            height = 3.dp,
            track = if (Look.flat) Palette.Slab else Palette.Track,
        )
        Row(Modifier.padding(start = StripPad, end = StripPad, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                OneLine(if (over) t("отдых закончился") else t("отдых"), MaterialTheme.typography.bodySmall, Palette.TextSecondary)
                // Крупный шрифт на узком экране: кнопки времени уходят под число, а не сжимаются.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (over) "+${formatTimer(-remaining)}" else formatTimer(remaining),
                        style = Figure.timer.capped().tabular(),
                        color = if (over) Palette.TextSecondary else Palette.Big,
                        maxLines = 1,
                    )
                    Row {
                        if (!over) QuietLink("−15", onMinus, Modifier.semantics { contentDescription = t("Убавить 15 секунд") }, color = Palette.Ivory)
                        QuietLink("+15", onPlus, Modifier.semantics { contentDescription = t("Добавить 15 секунд") }, color = Palette.Ivory)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            // Лаймовая кнопка на экране одна — «Подход сделан».
            TonalButton(t("Начать подход"), onStart, compact = true, container = Palette.Field)
        }
    }
}

/** Пауза стоит на месте отдыха; время паузы в длительность тренировки не входит. */
@Composable
private fun PauseBar(pausedMs: () -> Long, onResume: () -> Unit) {
    Column(Modifier.strip()) {
        Row(Modifier.padding(start = StripPad, end = StripPad, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("пауза"), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                Text(clock(pausedMs()), style = Figure.timer.capped().tabular(), color = Palette.Big, maxLines = 1)
            }
            PillButton(t("Продолжить"), onResume, compact = true)
        }
    }
}
