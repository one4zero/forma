package com.trenapp.ui.screens.workout

import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import com.trenapp.ui.components.wideClick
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
import com.trenapp.domain.IntakeGuide
import com.trenapp.domain.DoseParts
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
import com.trenapp.domain.SupplementGuide
import com.trenapp.ui.components.AmountRow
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
        title = t("Добавки и напитки"),
        note = t("Записываются в дневник питания: калории идут в норму, жидкость в воду."),
        entries = shown,
        logDay = if (recent) LocalDate.now().toEpochDay() else sessionDay,
        timingChoices = WorkoutTimings,
        defaultTiming = defaultTiming,
        explicitDefault = true,
        // В поиске продуктов время приёма не выбрать, оно определится по времени записи:
        // для старой тренировки так не получится.
        onOther = if (recent) ({ onOther(MealType.SUPPLEMENTS, LocalDate.now().toEpochDay()) }) else null,
        onEditPortion = null,
        sessions = spans,
        modifier = modifier,
        place = { IntakeLink.placeAfter(it, span, sessionDay, LocalDate.now().toEpochDay(), System.currentTimeMillis(), zone) },
        fit = { e, t -> IntakeLink.fit(t, e.createdAt, e.epochDay, span, sessionDay, zone) },
    )
}

/**
 * Спортпит из дневника питания: меню снизу экрана с добавками и дозой. После записи меню
 * закрывается, запись появляется в строке «Спортпит» дневника.
 *
 * @param kinds что предложить; одна добавка открывается сразу с выбором дозы. Для витаминов со страницы «Нутриенты»
 *   вопроса «до или после тренировки» нет
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplementsSheet(
    day: Long,
    onOther: ((MealType, Long) -> Unit)?,
    onDismiss: () -> Unit,
    title: String = t("Спортпит"),
    kinds: List<Supplement> = Supplement.SPORT,
) {
    val sport = kinds === Supplement.SPORT
    val spans = rememberSessionSpans(day)
    // Одна добавка открывается сразу с дозой. Совет и прошлую дозу ждём до открытия: шторка, которая выросла,
    // пока выезжала, остаётся срезанной снизу.
    val only = kinds.singleOrNull()
    val guide = only?.let { rememberIntakeGuide(it, day) }
    val store = appContainer().profileStore
    val saved by produceState<List<String?>?>(null, only) { value = listOf(only?.let { store.lastDose(it.name) }) }
    val last = saved
    if (only != null && (guide == null || last == null)) return
    val ready = if (guide != null && last != null) DoseStart(guide, last.first()) else null
    val isToday = day == LocalDate.now().toEpochDay()
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            // Своё число набирают на клавиатуре: меню поднимается над ней и прокручивается.
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
                SupplementsCardBody(
                    title = "",
                    note = null,
                    entries = emptyList(),
                    logDay = day,
                    timingChoices = if (sport) IntakeTiming.entries else emptyList(),
                    defaultTiming = if (isToday) IntakeLink.suggest(System.currentTimeMillis(), spans) else IntakeTiming.NONE,
                    explicitDefault = false,
                    onOther = onOther?.let { open -> { onDismiss(); open(MealType.SUPPLEMENTS, day) } },
                    onEditPortion = null,
                    sessions = spans,
                    modifier = Modifier.padding(end = 8.dp),
                    plain = true,
                    kinds = kinds,
                    start = ready,
                    onAdded = onDismiss,
                )
                if (sport) SupplementTips()
            }
        }
    }
}

/** Совет и прошлая доза, загруженные до открытия шторки. */
private class DoseStart(val guide: IntakeGuide, val saved: String?)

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
    /** null — записи из базы продуктов здесь не правят. */
    onEditPortion: ((MealEntryEntity) -> Unit)?,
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
        onEditPortion = onEditPortion?.let { edit -> { onDismiss(); edit(e) } },
        onDose = { d, t, at ->
            onDismiss()
            scope.launch {
                repo.updateDose(e.id, d)
                if (t != null) repo.setTiming(e.id, t)
                if (at != null) repo.setEntryTime(e.id, at)
            }
        },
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
    onEditPortion: ((MealEntryEntity) -> Unit)?,
    sessions: List<SessionSpan>,
    modifier: Modifier = Modifier,
    /** Без карточки и без списка принятого: содержимое меню снизу экрана. */
    plain: Boolean = false,
    kinds: List<Supplement> = Supplement.SPORT,
    start: DoseStart? = null,
    /** День и момент записи, если приём отмечают не тогда, когда он был; null — записать сейчас в [logDay]. */
    place: (IntakeTiming?) -> Pair<Long, Long>? = { null },
    /** Куда сдвинуть запись, если с новым «до» или «после» она выпала бы из этого списка; null — оставить как есть. */
    fit: (MealEntryEntity, IntakeTiming) -> Long? = { _, _ -> null },
    onAdded: (() -> Unit)? = null,
) {
    val container = appContainer()
    val repo = container.nutrition
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    // Выбирать не из чего: сразу показываем дозу.
    var open by rememberSaveable { mutableStateOf(kinds.singleOrNull()) }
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
        Column {
            if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            if (note != null) {
                Spacer(Modifier.height(4.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            val due = if (kinds === Supplement.SPORT && logDay == LocalDate.now().toEpochDay()) rememberDueSupplements() else emptyList()
            SupplementGuide.dueText(due)?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.Ivory)
            }
            if (kinds.size > 1) {
                Spacer(Modifier.height(if (plain) 8.dp else 12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Напомнили о магнии — здесь же его можно и записать.
                    (kinds + due.filter { it !in kinds }).forEach { s ->
                        Chip(s.title, selected = open == s) { open = if (open == s) null else s }
                    }
                    if (onOther != null) Chip(t("Другое"), selected = false) { onOther() }
                }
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
                    DosePanel(s, logDay, timingChoices, defaultTiming, start) { dose, remembered, timing, touched ->
                        open = null
                        scope.launch {
                            val chosen = timing.takeIf { explicitDefault || touched }
                            val at = place(chosen)
                            repo.addDose(at?.first ?: logDay, s, dose, chosen, at?.second)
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
                        Modifier.fillMaxWidth().wideClick { opened = e }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                            Text(e.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val parts = buildList {
                                e.eatenAt(zone)?.let { add(it.clock()) }
                                // «Без тренировки» в дневнике не подписываем: так проходит большинство приёмов.
                                if (timing != IntakeTiming.NONE) add(timing.title)
                                if (e.kcal >= 1 || e.waterMl >= 1 || Supplement.byName(e.supplement)?.isCapsule != true) add(SupplementCalc.summary(e.kcal, e.protein, e.waterMl))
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
            onDose = { d, t, at ->
                opened = null
                scope.launch {
                    repo.updateDose(e.id, d)
                    if (t != null) repo.setTiming(e.id, t)
                    (at ?: t?.let { fit(e, it) })?.let { repo.setEntryTime(e.id, it) }
                }
            },
            onSave = { t, at ->
                opened = null
                scope.launch {
                    if (t != null) repo.setTiming(e.id, t)
                    (at ?: t?.let { fit(e, it) })?.let { repo.setEntryTime(e.id, it) }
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

/** Запись хранит ровно то, что даёт расчёт порции: калории и БЖУ никто не правил. */
private fun SupplementDose.matches(e: MealEntryEntity): Boolean =
    listOf(kcal to e.kcal, protein to e.protein, fat to e.fat, carbs to e.carbs, 0.0 to e.fiber).all { (a, b) -> kotlin.math.abs(a - b) <= 0.1 }

/**
 * Записанный приём: можно поправить, когда принимали, изменить порцию или удалить.
 * Удаление спрятано в тихую ссылку и спрашивает подтверждение.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDialog(
    e: MealEntryEntity,
    current: IntakeTiming,
    /** Правка веса продукта из базы. Порция, собранная здесь же, правится своим окном и сохраняется через [onDose]. */
    onEditPortion: (() -> Unit)?,
    /** Новая порция вместе с временем и «когда приняли», если их меняли в этом же окне. */
    onDose: (SupplementDose, timing: IntakeTiming?, at: Long?) -> Unit,
    onSave: (timing: IntakeTiming?, at: Long?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Только то, что выбрали сами: тренировки догружаются позже, и до тех пор «когда» по ним ещё не известно.
    var timing by remember(e.id) { mutableStateOf<IntakeTiming?>(null) }
    var time by remember(e.id) { mutableStateOf(e.eatenAt()) }
    var timeTouched by remember(e.id) { mutableStateOf(false) }
    var asking by remember(e.id) { mutableStateOf(false) }
    var dosing by remember(e.id) { mutableStateOf(false) }
    val supplement = Supplement.byName(e.supplement)?.takeIf { e.foodId == null }
    // Калории могли поправить по этикетке: такую запись расчёт порции затёр бы, её правят весом.
    val parts = supplement?.let { s ->
        SupplementCalc.parts(s, e.ruName, e.grams)?.takeIf { p ->
            SupplementCalc.dose(s, p.powder, p.liquid, p.ml, p.strength).matches(e)
        }
    }
    val newTiming = timing
    val newTime = time?.takeIf { timeTouched }?.let { atTime(e.epochDay, it) }
    if (dosing && supplement != null && parts != null) {
        DoseDialog(e, supplement, parts, { onDose(it, newTiming, newTime) }, onDismiss = { dosing = false })
        return
    }
    if (asking) {
        ConfirmDialog(
            title = t("Удалить запись?"),
            text = t("{0} пропадёт из дневника питания.", e.name),
            confirm = t("Удалить"),
            destructive = true,
            onConfirm = onDelete,
            onDismiss = { asking = false },
        )
        return
    }
    ConfirmDialog(
        title = e.name,
        text = if (supplement != null && parts != null) doseText(supplement, parts) else SupplementCalc.summary(e.kcal, e.protein, e.waterMl),
        confirm = t("Сохранить"),
        onConfirm = {
            if (timing != null || timeTouched) {
                onSave(newTiming, newTime)
            } else {
                onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        Column {
            TimeRow(time, onChange = { time = it; timeTouched = true })
            Spacer(Modifier.height(8.dp))
            Text(t("Когда приняли"), style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IntakeTiming.entries.forEach { t ->
                    Chip(t.label, selected = (timing ?: current) == t) { timing = t }
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow {
                if (parts != null) {
                    QuietLink(t("Изменить порцию")) { dosing = true }
                    if (onEditPortion != null) QuietLink(t("Поправить калории и БЖУ"), onEditPortion)
                } else if (onEditPortion != null) {
                    QuietLink(t("Изменить порцию"), onEditPortion)
                }
                QuietLink(t("Удалить запись")) { asking = true }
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
        modifier = Modifier.clip(ControlShape).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp).padding(end = 12.dp),
    )
}

/** Порция, которую сейчас набирают: порошок или капсулы, чем развели и сколько миллилитров. */
private class DoseState(val s: Supplement, parts: DoseParts?) {
    var powder by mutableIntStateOf(parts?.powder ?: s.powderDefault)
    var liquid by mutableIntStateOf(s.liquids.indexOf(parts?.liquid).coerceAtLeast(0))
    var ml by mutableIntStateOf(parts?.ml ?: s.liquidDefault)
    var strength by mutableIntStateOf(parts?.strength ?: s.strengthDefault)

    /** Капсулу запивают глотком: объём спрашиваем, только если его уже указывали. */
    var asksVolume by mutableStateOf(!s.isCapsule || (parts?.ml ?: 0) > 0)
        private set
    val parts: DoseParts get() = DoseParts(powder, s.liquids.getOrNull(liquid), ml, strength)
    val dose: SupplementDose get() = SupplementCalc.dose(s, powder, s.liquids.getOrNull(liquid), ml, strength)

    /** Как порция хранится в «последней дозе»: «30;WATER;250», у капсул ещё и сколько в одной: «1;WATER;0;2000». */
    fun save(): String = "$powder;${s.liquids.getOrNull(liquid)?.name.orEmpty()};$ml" + if (s.strengthMax > 0) ";$strength" else ""

    fun restore(text: String) {
        val saved = text.split(';')
        saved.getOrNull(0)?.toIntOrNull()?.let { if (!s.isReadyDrink) powder = it.coerceIn(s.powderRange) }
        saved.getOrNull(1)?.let { name -> s.liquids.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.let { liquid = it } }
        saved.getOrNull(2)?.toIntOrNull()?.let { ml = it.coerceIn(s.liquidRange) }
        saved.getOrNull(3)?.toIntOrNull()?.let { strength = it.coerceIn(s.strengthRange) }
        if (ml > 0) asksVolume = true
    }
}

/** Что даст порция. У витаминов калорий нет, поэтому вместо «0 ккал» — сколько засчитается в «Нутриентах». */
private fun doseText(s: Supplement, p: DoseParts): String {
    if (s.strengthMax == 0) return SupplementCalc.summary(SupplementCalc.dose(s, p.powder, p.liquid, p.ml, p.strength))
    val got = s.micros(p.powder * p.strength.toDouble())
    val text = when (got.size) {
        0 -> t("Укажите дозу с упаковки: без неё в «Нутриентах» не посчитать.")
        1 -> got.entries.first().let { (m, v) -> t("В «Нутриентах» прибавится {0}", m.amountOf(v)) }
        else -> t("В «Нутриентах» прибавятся витамины, минералы записывайте отдельно")
    }
    return if (p.ml > 0) t("{0}, +{1} мл к воде", text, p.ml) else text
}

/** Поля порции: граммы или капсулы, жидкость и объём. Числа меняют шагами, быстрым выбором или вписывают свои. */
@Composable
private fun DoseFields(state: DoseState, volumesInRow: Int = Supplement.QUICK_VOLUMES.size) {
    val s = state.s
    val focus = LocalFocusManager.current
    if (!s.isReadyDrink) {
        AmountRow(
            if (s.tablet) t("Таблетки") else if (s.isCapsule) t("Капсулы") else t("Порошок"),
            state.powder,
            if (s.isCapsule) t("шт") else t("г"),
            s.powderRange,
            s.powderStep,
            { state.powder = it },
        )
    }
    if (s.strengthMax > 0) {
        AmountRow(
            if (s.tablet) t("В одной таблетке") else t("В одной капсуле"), state.strength, s.strengthUnit.substringBefore(' '),
            s.strengthRange, s.strengthStep, { state.strength = it },
        )
        if (s.strengthOf.isNotEmpty()) {
            Text(
                s.strengthOf.cap(),
                style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
    if (!state.asksVolume) return
    if (s.liquids.size > 1) {
        Spacer(Modifier.height(8.dp))
        SegmentedPills(s.liquids.map { it.title }, state.liquid, { state.liquid = it }, container = Palette.CardHigh)
        Spacer(Modifier.height(4.dp))
    }
    AmountRow(
        if (s.isReadyDrink || s.liquids.size > 1) t("Объём") else s.liquids.firstOrNull()?.title ?: t("Объём"),
        state.ml,
        t("мл"),
        s.liquidRange,
        Supplement.LIQUID_STEP,
        { state.ml = it },
    )
    Spacer(Modifier.height(8.dp))
    // Быстрый выбор объёма; «мл» уже подписано у значения выше. В узком окне правки шесть чисел в ряд обрезались бы.
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Supplement.QUICK_VOLUMES.chunked(volumesInRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { v ->
                    Chip(
                        "$v",
                        selected = state.ml == v,
                        compact = true,
                        modifier = Modifier.weight(1f).semantics { contentDescription = t("{0} мл", v) },
                    ) {
                        focus.clearFocus()
                        state.ml = v
                    }
                }
            }
        }
    }
}

/** Правка порции уже записанного приёма. */
@Composable
private fun DoseDialog(e: MealEntryEntity, s: Supplement, parts: DoseParts, onSave: (SupplementDose) -> Unit, onDismiss: () -> Unit) {
    val state = remember(e.id) { DoseState(s, parts) }
    ConfirmDialog(
        title = state.dose.name,
        text = doseText(s, state.parts),
        confirm = t("Сохранить"),
        onConfirm = { onSave(state.dose) },
        onDismiss = onDismiss,
    ) {
        Column { DoseFields(state, volumesInRow = 3) }
    }
}

/**
 * Выбор порции: граммы порошка или число капсул, чем запить и сколько миллилитров,
 * когда приняли. Ниже сразу видно, что попадёт в дневник.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DosePanel(
    s: Supplement,
    day: Long,
    timingChoices: List<IntakeTiming>,
    defaultTiming: IntakeTiming,
    start: DoseStart?,
    onLog: (SupplementDose, String, IntakeTiming, Boolean) -> Unit,
) {
    val store = appContainer().profileStore
    val state = remember(s) { DoseState(s, null).apply { start?.saved?.let(::restore) } }
    var timing by remember(s) { mutableStateOf(defaultTiming.takeIf { it in timingChoices } ?: timingChoices.firstOrNull() ?: IntakeTiming.NONE) }
    var touched by remember(s) { mutableStateOf(false) }
    if (start == null) LaunchedEffect(s) { store.lastDose(s.name)?.let(state::restore) }
    val dose = state.dose

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        (start?.guide ?: rememberIntakeGuide(s, day))?.let { g ->
            Text(g.dose, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
            Text(g.text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
        }
        DoseFields(state)
        if (timingChoices.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(t("Когда приняли"), style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                timingChoices.forEach { t ->
                    Chip(t.label, selected = timing == t) {
                        timing = t
                        touched = true
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(dose.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        Text(doseText(s, state.parts), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        Spacer(Modifier.height(12.dp))
        PillButton(
            t("Записать"),
            { onLog(dose, state.save(), timing, touched) },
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
        selected = selected,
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
