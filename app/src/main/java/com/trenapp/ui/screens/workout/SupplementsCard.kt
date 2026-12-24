package com.trenapp.ui.screens.workout

import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import com.trenapp.data.repo.atTime
import com.trenapp.data.repo.eatenAt
import com.trenapp.ui.screens.nutrition.TimeRow
import com.trenapp.ui.screens.nutrition.clock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.model.MealType
import com.trenapp.domain.IntakeLink
import com.trenapp.domain.IntakeTiming
import com.trenapp.domain.SessionSpan
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementCalc
import com.trenapp.domain.SupplementDose
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.StepperRow
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Время приёма, которое можно выбрать на тренировке: без тренировки там не бывает. */
private val WorkoutTimings = listOf(IntakeTiming.BEFORE, IntakeTiming.DURING, IntakeTiming.AFTER)

/** Когда приняли добавку: время выбрано явно или определено по времени записи. */
fun MealEntryEntity.intakeTiming(sessions: List<SessionSpan>, zone: ZoneId = ZoneId.systemDefault()): IntakeTiming =
    IntakeLink.resolve(timing, createdAt, epochDay, sessions, zone)

/**
 * Добавки вокруг тренировки: на экране тренировки и в её итогах. Показывает приёмы
 * за 3 часа до начала, во время и 3 часа после конца, а также отмеченные в этот день
 * как «до», «во время» или «после». Запись попадает в дневник питания.
 */
@Composable
fun WorkoutSupplementsCard(
    session: WorkoutSessionEntity,
    defaultTiming: IntakeTiming,
    onOther: (MealType, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = appContainer().nutrition
    val zone = ZoneId.systemDefault()
    val sessionDay = Instant.ofEpochMilli(session.startedAt).atZone(zone).toLocalDate().toEpochDay()
    val end = session.finishedAt
    val entries by remember(session.startedAt, end, sessionDay) {
        repo.supplementsAround(
            session.startedAt - IntakeLink.WINDOW_MS,
            end?.plus(IntakeLink.WINDOW_MS) ?: Long.MAX_VALUE,
            sessionDay,
        )
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val span = SessionSpan(session.startedAt, end)
    val spans = listOf(span)
    // Приём «после» прошлой тренировки, записанный за минуту до этой, сюда не относится.
    val shown = entries
        .filter { IntakeLink.belongsTo(it.timing, it.createdAt, it.epochDay, span, sessionDay, zone) }
        .map { it to it.intakeTiming(spans, zone) }
    // Тренировка идёт или закончилась недавно: приём записываем в сегодняшний день.
    // Иначе это просмотр старой тренировки, и забытый приём попадёт в её день.
    val recent = end == null || System.currentTimeMillis() <= end + IntakeLink.WINDOW_MS
    SupplementsCardBody(
        title = "Добавки и напитки",
        note = "Записываются в дневник питания: калории идут в норму, жидкость в воду.",
        entries = shown,
        logDay = if (recent) LocalDate.now().toEpochDay() else sessionDay,
        timingChoices = WorkoutTimings,
        defaultTiming = defaultTiming,
        explicitDefault = true,
        // В поиске продуктов время приёма не выбрать, оно определится по времени записи:
        // для старой тренировки так не получится.
        onOther = if (recent) ({ onOther(MealType.SUPPLEMENTS, LocalDate.now().toEpochDay()) }) else null,
        onOpenCalendar = null,
        onEditPortion = null,
        sessions = spans,
        modifier = modifier,
    )
}

/**
 * Спортпит в дневнике питания за выбранный день. Время приёма по умолчанию подсказывает
 * идущая или недавняя тренировка. Если его не меняли, оно уточнится само: креатин,
 * отмеченный дома, станет «до тренировки», когда тренировка начнётся.
 */
@Composable
fun DaySupplementsCard(
    day: Long,
    entries: List<MealEntryEntity>,
    onOther: (MealType, Long) -> Unit,
    onOpenCalendar: () -> Unit,
    onEditPortion: (MealEntryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = appContainer()
    val zone = ZoneId.systemDefault()
    val date = LocalDate.ofEpochDay(day)
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    // Тренировки, с которыми могут быть связаны приёмы этого дня: вчерашняя вечерняя тоже.
    val sessions by remember(day) { container.workouts.sessionsBetween(dayStart - DAY_MS, dayEnd + IntakeLink.WINDOW_MS) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val spans = sessions.map { SessionSpan(it.startedAt, it.finishedAt) }
    val isToday = day == LocalDate.now().toEpochDay()
    SupplementsCardBody(
        title = MealType.SUPPLEMENTS.title,
        note = null,
        entries = entries.map { it to it.intakeTiming(spans, zone) },
        logDay = day,
        timingChoices = IntakeTiming.entries,
        defaultTiming = if (isToday) IntakeLink.suggest(System.currentTimeMillis(), spans) else IntakeTiming.NONE,
        explicitDefault = false,
        onOther = { onOther(MealType.SUPPLEMENTS, day) },
        onOpenCalendar = onOpenCalendar,
        onEditPortion = onEditPortion,
        sessions = spans,
        modifier = modifier,
    )
}

/**
 * Спортпит из дневника питания: меню снизу экрана с добавками и дозой. После записи меню
 * закрывается, запись появляется в строке «Спортпит» дневника.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplementsSheet(
    day: Long,
    onOther: (MealType, Long) -> Unit,
    onOpenCalendar: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spans = rememberSessionSpans(day)
    val isToday = day == LocalDate.now().toEpochDay()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Card,
    ) {
        Column(Modifier.padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Спортпит", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDismiss(); onOpenCalendar() }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "Календарь добавок", tint = Palette.Ivory)
                }
            }
            SupplementsCardBody(
                title = "",
                note = null,
                entries = emptyList(),
                logDay = day,
                timingChoices = IntakeTiming.entries,
                defaultTiming = if (isToday) IntakeLink.suggest(System.currentTimeMillis(), spans) else IntakeTiming.NONE,
                explicitDefault = false,
                onOther = { onDismiss(); onOther(MealType.SUPPLEMENTS, day) },
                onOpenCalendar = null,
                onEditPortion = null,
                sessions = spans,
                modifier = Modifier.padding(end = 8.dp),
                plain = true,
                onAdded = onDismiss,
            )
        }
    }
}

/** Тренировки вокруг дня (с запасом в сутки назад и окно после): по ним видно «до», «во время» или «после». */
@Composable
fun rememberSessionSpans(day: Long): List<SessionSpan> {
    val container = appContainer()
    val zone = ZoneId.systemDefault()
    val date = LocalDate.ofEpochDay(day)
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val sessions by remember(day) { container.workouts.sessionsBetween(dayStart - DAY_MS, dayEnd + IntakeLink.WINDOW_MS) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    return remember(sessions) { sessions.map { SessionSpan(it.startedAt, it.finishedAt) } }
}

/** Правка записи спортпита из дневника: когда принимали, порция, удаление. */
@Composable
fun SupplementEntryEditor(
    e: MealEntryEntity,
    onEditPortion: (MealEntryEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val container = appContainer()
    val repo = container.nutrition
    // Окно закрывается сразу после нажатия: запись не должна оборваться вместе с ним.
    val scope = container.appScope
    val zone = ZoneId.systemDefault()
    val spans = rememberSessionSpans(e.epochDay)
    EntryDialog(
        e = e,
        current = e.intakeTiming(spans, zone),
        onEditPortion = { onDismiss(); onEditPortion(e) },
        onSave = { t, at ->
            onDismiss()
            scope.launch {
                if (t != null) repo.setTiming(e.id, t)
                if (at != null) repo.setEntryTime(e.id, at)
            }
        },
        onDelete = {
            onDismiss()
            scope.launch { repo.deleteEntry(e.id) }
        },
        onDismiss = onDismiss,
    )
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

/**
 * @param explicitDefault сохранять время приёма по умолчанию как выбранное. Если false
 *   и его не трогали, запись получит «не выбрано» и время определится по часам.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupplementsCardBody(
    title: String,
    note: String?,
    entries: List<Pair<MealEntryEntity, IntakeTiming>>,
    logDay: Long,
    timingChoices: List<IntakeTiming>,
    defaultTiming: IntakeTiming,
    explicitDefault: Boolean,
    onOther: (() -> Unit)?,
    onOpenCalendar: (() -> Unit)?,
    onEditPortion: ((MealEntryEntity) -> Unit)?,
    sessions: List<SessionSpan>,
    modifier: Modifier = Modifier,
    /** Без карточки и без списка принятого: содержимое меню снизу экрана. */
    plain: Boolean = false,
    onAdded: (() -> Unit)? = null,
) {
    val container = appContainer()
    val repo = container.nutrition
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    var open by rememberSaveable { mutableStateOf<Supplement?>(null) }
    var opened by remember { mutableStateOf<MealEntryEntity?>(null) }

    val frame: @Composable (@Composable () -> Unit) -> Unit = { content ->
        if (plain) {
            Column(modifier) { content() }
        } else {
            SoftCard(
                modifier,
                padding = PaddingValues(top = 16.dp, bottom = 4.dp),
            ) { content() }
        }
    }
    frame {
        Column(Modifier.padding(end = if (onOpenCalendar != null) 8.dp else 0.dp)) {
            if (title.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                if (onOpenCalendar != null) {
                    IconButton(onClick = onOpenCalendar) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Календарь добавок", tint = Palette.Ivory)
                    }
                }
            }
            if (note != null) {
                Spacer(Modifier.height(4.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Spacer(Modifier.height(if (plain) 4.dp else 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Supplement.entries.forEach { s ->
                    Chip(s.title, selected = open == s) { open = if (open == s) null else s }
                }
                if (onOther != null) Chip("Другое", selected = false) { onOther() }
            }
            AnimatedVisibility(
                visible = open != null,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
            ) {
                // Последнее открытое значение держим, пока панель сворачивается.
                var shown by remember { mutableStateOf(open) }
                if (open != null) shown = open
                shown?.let { s ->
                    DosePanel(s, timingChoices, defaultTiming) { dose, remembered, timing, touched ->
                        open = null
                        scope.launch {
                            repo.addDose(logDay, s, dose, timing.takeIf { explicitDefault || touched })
                            container.profileStore.setLastDose(s.name, remembered)
                            onAdded?.invoke()
                        }
                    }
                }
            }
            if (entries.isNotEmpty() && !plain) {
                Spacer(Modifier.height(12.dp))
                entries.forEach { (e, timing) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { opened = e },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                            Text(e.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val parts = buildList {
                                e.eatenAt(zone)?.let { add(it.clock()) }
                                // «Без тренировки» в дневнике не подписываем: так проходит большинство приёмов.
                                if (timing != IntakeTiming.NONE) add(timing.title)
                                add(SupplementCalc.summary(e.kcal, e.protein, e.waterMl))
                            }
                            Text(parts.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                    }
                }
            }
        }
    }

    opened?.let { e ->
        // Время приёма пересчитываем по свежему списку: запись могли изменить.
        val current = entries.firstOrNull { it.first.id == e.id }?.second ?: e.intakeTiming(sessions)
        EntryDialog(
            e = e,
            current = current,
            onEditPortion = onEditPortion?.let { edit -> { opened = null; edit(e) } },
            onSave = { t, at ->
                opened = null
                scope.launch {
                    if (t != null) repo.setTiming(e.id, t)
                    if (at != null) repo.setEntryTime(e.id, at)
                }
            },
            onDelete = {
                opened = null
                scope.launch { repo.deleteEntry(e.id) }
            },
            onDismiss = { opened = null },
        )
    }
}

/**
 * Записанный приём: можно поправить, когда принимали, изменить порцию или удалить.
 * Удаление спрятано в тихую ссылку и спрашивает подтверждение.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDialog(
    e: MealEntryEntity,
    current: IntakeTiming,
    onEditPortion: (() -> Unit)?,
    onSave: (timing: IntakeTiming?, at: Long?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var timing by remember(e.id) { mutableStateOf(current) }
    var touched by remember(e.id) { mutableStateOf(false) }
    var time by remember(e.id) { mutableStateOf(e.eatenAt()) }
    var timeTouched by remember(e.id) { mutableStateOf(false) }
    var asking by remember(e.id) { mutableStateOf(false) }
    if (asking) {
        ConfirmDialog(
            title = "Удалить запись?",
            text = "${e.name} пропадёт из дневника питания.",
            confirm = "Удалить",
            destructive = true,
            onConfirm = onDelete,
            onDismiss = { asking = false },
        )
        return
    }
    ConfirmDialog(
        title = e.name,
        text = SupplementCalc.summary(e.kcal, e.protein, e.waterMl),
        confirm = "Сохранить",
        onConfirm = {
            if (touched || timeTouched) {
                onSave(timing.takeIf { touched }, time?.takeIf { timeTouched }?.let { atTime(e.epochDay, it) })
            } else {
                onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        Column {
            TimeRow(time, onChange = { time = it; timeTouched = true })
            Spacer(Modifier.height(8.dp))
            Text("Когда приняли", style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IntakeTiming.entries.forEach { t ->
                    Chip(t.label, selected = timing == t) {
                        timing = t
                        touched = true
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                if (onEditPortion != null) QuietLink("Изменить порцию", onEditPortion)
                QuietLink("Удалить запись") { asking = true }
            }
        }
    }
}

@Composable
private fun QuietLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Palette.TextHint,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp).padding(end = 12.dp),
    )
}

/**
 * Выбор порции: граммы порошка или число капсул, чем запить и сколько миллилитров,
 * когда приняли. Ниже сразу видно, что попадёт в дневник.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DosePanel(
    s: Supplement,
    timingChoices: List<IntakeTiming>,
    defaultTiming: IntakeTiming,
    onLog: (SupplementDose, String, IntakeTiming, Boolean) -> Unit,
) {
    val store = appContainer().profileStore
    var powder by remember(s) { mutableIntStateOf(s.powderDefault) }
    var liquidIdx by remember(s) { mutableIntStateOf(0) }
    var ml by remember(s) { mutableIntStateOf(s.liquidDefault) }
    var timing by remember(s) { mutableStateOf(defaultTiming.takeIf { it in timingChoices } ?: timingChoices.first()) }
    var touched by remember(s) { mutableStateOf(false) }
    LaunchedEffect(s) {
        val saved = store.lastDose(s.name)?.split(';') ?: return@LaunchedEffect
        saved.getOrNull(0)?.toIntOrNull()?.let { if (!s.isReadyDrink) powder = it.coerceIn(s.powderStep, s.powderMax) }
        saved.getOrNull(1)?.let { name -> s.liquids.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.let { liquidIdx = it } }
        saved.getOrNull(2)?.toIntOrNull()?.let { ml = it.coerceIn(s.liquidMin, s.liquidMax) }
    }
    val liquid = s.liquids.getOrNull(liquidIdx)
    val dose = SupplementCalc.dose(s, powder, liquid, ml)
    val step = Supplement.LIQUID_STEP

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        if (!s.isReadyDrink) {
            StepperRow(
                if (s.isCapsule) "Капсулы" else "Порошок",
                if (s.isCapsule) "$powder шт" else "$powder г",
                onMinus = { powder = (powder - s.powderStep).coerceAtLeast(s.powderStep) },
                onPlus = { powder = (powder + s.powderStep).coerceAtMost(s.powderMax) },
                canMinus = powder > s.powderStep,
                canPlus = powder < s.powderMax,
                valueWidth = 88.dp,
            )
        }
        if (s.liquids.size > 1) {
            Spacer(Modifier.height(8.dp))
            SegmentedPills(s.liquids.map { it.title }, liquidIdx, { liquidIdx = it }, container = Palette.CardHigh)
            Spacer(Modifier.height(4.dp))
        }
        StepperRow(
            if (s.isReadyDrink || s.liquids.size > 1) "Объём" else liquid?.title ?: "Объём",
            if (ml == 0) "без" else "$ml мл",
            onMinus = { ml = (ml - step).coerceAtLeast(s.liquidMin) },
            onPlus = { ml = (ml + step).coerceAtMost(s.liquidMax) },
            canMinus = ml > s.liquidMin,
            canPlus = ml < s.liquidMax,
            valueWidth = 88.dp,
        )
        Spacer(Modifier.height(8.dp))
        // Быстрый выбор объёма в одну строку; «мл» уже подписано у значения выше.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Supplement.QUICK_VOLUMES.forEach { v ->
                Chip(
                    "$v",
                    selected = ml == v,
                    compact = true,
                    modifier = Modifier.weight(1f).semantics { contentDescription = "$v мл" },
                ) { ml = v }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Когда приняли", style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            timingChoices.forEach { t ->
                Chip(t.label, selected = timing == t) {
                    timing = t
                    touched = true
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(dose.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        Text(SupplementCalc.summary(dose), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        Spacer(Modifier.height(12.dp))
        PillButton(
            "Записать",
            { onLog(dose, "$powder;${liquid?.name ?: ""};$ml", timing, touched) },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Chip(
    text: String,
    selected: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = if (selected) Palette.Ivory else Palette.CardHighest,
        contentColor = if (selected) Palette.Ground else Palette.Ivory,
        modifier = modifier,
    ) {
        Box(
            Modifier.heightIn(min = if (compact) 40.dp else 44.dp).padding(horizontal = if (compact) 4.dp else 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
