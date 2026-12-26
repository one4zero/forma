package com.trenapp.ui.screens.workout

import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.components.HeaderButton
import com.trenapp.domain.HrStatus
import androidx.compose.ui.graphics.Color
import com.trenapp.ui.components.melt
import com.trenapp.ui.components.fullBleed
import com.trenapp.ui.components.OneLine
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.DrawingRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.DpSize
import com.trenapp.ui.theme.tabular
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.components.capped
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.FitTitle
import com.trenapp.ui.components.ExerciseDrawing
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import com.trenapp.domain.Effort
import com.trenapp.domain.WorkoutLive

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import com.trenapp.domain.Cooldown
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ActiveWorkout
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.WorkoutExercise
import com.trenapp.domain.CardioField
import com.trenapp.domain.CardioFields
import com.trenapp.domain.HomeKit
import com.trenapp.domain.Progression
import com.trenapp.domain.RestState
import com.trenapp.domain.StartingWeights
import com.trenapp.domain.StopwatchState
import com.trenapp.domain.Warmup
import com.trenapp.domain.WorkoutEnd
import com.trenapp.domain.WorkoutEstimate
import com.trenapp.domain.formatKg
import com.trenapp.domain.rangeText
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.NumberField
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.formatTimer
import com.trenapp.ui.screens.training.planLabel
import com.trenapp.ui.screens.training.restLabel
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.cardRow
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Правка подхода: что поменять в той строке, которая сейчас в базе. */
private typealias SetEdit = (set: WorkoutSetEntity, change: (WorkoutSetEntity) -> WorkoutSetEntity) -> Unit

/** Два касания ближе этого — одно двойное нажатие, а не два подхода. */
private const val DOUBLE_PRESS_MS = 600L

/** Секундомер короче этого запустили случайно: такой подход не записываем, секунды. */
private fun shortestWatch(track: TrackType): Int = if (track == TrackType.CARDIO) 30 else 3

private enum class FinishDialog { NONE, UNDONE, EMPTY, CANCEL }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    sessionId: Long,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onAddExercise: (Long) -> Unit,
    /** Выбрать замену упражнению только в этой тренировке. */
    onReplaceExercise: (order: Int, exerciseId: String) -> Unit,
    onFinished: (Long?) -> Unit,
    onOpenProgress: (String) -> Unit = {},
    onAddFood: (com.trenapp.data.model.MealType, Long) -> Unit,
) {
    val container = appContainer()
    val repo = container.workouts
    val timer = container.restTimer
    val workout by remember(sessionId) { repo.observe(sessionId) }.collectAsStateWithLifecycle(initialValue = null)
    val rest by timer.state.collectAsStateWithLifecycle()
    val stopwatch by timer.stopwatch.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var hints by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var dialog by remember { mutableStateOf(FinishDialog.NONE) }
    var menu by remember { mutableStateOf(false) }
    var tick by remember { mutableLongStateOf(timer.now()) }
    var wall by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var opened by rememberSaveable { mutableStateOf(listOf<Int>()) }
    // Упражнение, на которое переключились сами; null — идём по порядку.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    // Разминку пропустили: она остаётся строкой внизу списка, на случай если передумают.
    var warmupSkipped by rememberSaveable(sessionId) { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle

    val context = LocalContext.current
    // Живое уведомление тренировки: таймер отдыха на экране блокировки и в строке состояния.
    LaunchedEffect(sessionId) {
        // Тренировку уже завершили или удалили: здесь делать нечего.
        if (repo.isRunning(sessionId)) WorkoutLive.start(context) else onFinished(null)
    }
    val signalStatus = com.trenapp.ui.screens.profile.rememberSignalStatus()
    var signalSetup by remember { mutableStateOf(false) }
    var signalRowHidden by rememberSaveable { mutableStateOf(false) }
    // Первый раз сами объясняем, что включить: иначе человек узнает о проблеме, только когда сигнал не придёт.
    val signalsMissing = signalStatus?.essentialOk == false
    LaunchedEffect(signalsMissing) {
        if (signalsMissing && !container.profileStore.explainedSignals()) {
            container.profileStore.setExplainedSignals()
            signalSetup = true
        }
    }
    if (signalSetup) com.trenapp.ui.screens.profile.SignalSetupDialog { signalSetup = false }
    LaunchedEffect(Unit) {
        // Свёрнутому приложению перерисовывать нечего.
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                tick = timer.now()
                wall = System.currentTimeMillis()
                delay(250)
            }
        }
    }
    val exerciseKey = workout?.exercises?.map { it.order to it.exercise.id }
    LaunchedEffect(exerciseKey) {
        workout?.let { hints = repo.hints(it) }
    }

    val w = workout

    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    // После отметки на месте кнопки сразу стоит кнопка следующего подхода: второе касание того же
    // двойного нажатия не должно отметить и его.
    val lastPress = remember { longArrayOf(0L) }
    fun once(action: () -> Unit) {
        val t = android.os.SystemClock.elapsedRealtime()
        if (t - lastPress[0] < DOUBLE_PRESS_MS) return
        lastPress[0] = t
        action()
    }

    /** Останавливает секундомер этого подхода. null — он не шёл или его запустили случайно. */
    fun takeWatch(we: WorkoutExercise, set: WorkoutSetEntity): Int? {
        if (set.isDone || timer.stopwatch.value?.setId != set.id) return null
        return timer.stopStopwatch()?.takeIf { it >= shortestWatch(we.exercise.trackType) }
    }

    suspend fun resumeIfPaused() {
        if (w?.isPaused == true) {
            repo.resume(sessionId)
            timer.resume()
        }
    }

    /** Подход с секундомером сделан: время, отметка и пульс за кардио. */
    suspend fun saveWatched(we: WorkoutExercise, set: WorkoutSetEntity, sec: Int) {
        repo.editSet(set.id) { it.copy(durationSec = sec) }
        repo.toggleDone(set)
        if (we.exercise.trackType == TrackType.CARDIO) {
            container.appScope.launch { container.pulse.record(set.copy(isDone = true, completedAt = System.currentTimeMillis(), durationSec = sec)) }
        }
    }

    /** Подход отмечен: записываем отдых перед ним и запускаем отдых после него. */
    fun markDone(we: WorkoutExercise, set: WorkoutSetEntity) {
        val current = w ?: return
        // Вес и повторы уже введены: клавиатура закрывала бы следующий подход и таймер.
        focus.clearFocus()
        // Отметили подход, не нажав «Стоп»: записываем, сколько прошло, и освобождаем секундомер.
        val sec = takeWatch(we, set)
        scope.launch {
            if (sec != null) repo.editSet(set.id) { it.copy(durationSec = sec) }
            resumeIfPaused()
            val done = repo.toggleDone(set)
            if (!done) {
                if (timer.state.value?.setId == set.id) timer.cancelRest()
                return@launch
            }
            timer.onNextSetDone(WorkoutEstimate.setMs(we.exercise.trackType, if (sec != null) set.copy(durationSec = sec) else set, we.repsMin, we.exercise.id in HomeKit.sided))
            if (we.exercise.trackType == TrackType.CARDIO) {
                // Пульс за это кардио: по датчику сразу, из Health Connect — если часы уже выгрузили.
                val pulse = container.pulse
                container.appScope.launch { pulse.record(set.copy(isDone = true, completedAt = System.currentTimeMillis(), durationSec = sec ?: set.durationSec)) }
            }
            val left = current.exercises.flatMap { e -> e.sets.filter { !it.isDone && it.id != set.id }.map { e to it } }
            if (left.isEmpty() || we.exercise.trackType == TrackType.CARDIO) return@launch
            val next = left.firstOrNull { it.first.order == we.order } ?: left.first()
            // Ноль — это «без отдыха»: таймер не запустится.
            timer.start(we.restSec, set.id, we.order, next.first.exercise.name)
        }
    }

    fun changeSet(set: WorkoutSetEntity, change: (WorkoutSetEntity) -> WorkoutSetEntity) {
        // Не в области экрана: последняя набранная цифра не пропадёт, если сразу выйти.
        container.appScope.launch { repo.editSet(set.id, change) }
    }

    fun startWatch(we: WorkoutExercise, set: WorkoutSetEntity) {
        val target = if (we.exercise.trackType == TrackType.CARDIO) set.durationSec else set.durationSec.takeIf { it > 0 } ?: we.repsMin
        scope.launch {
            // Тренировка на паузе: иначе секундомер шёл бы, а часы тренировки стояли.
            resumeIfPaused()
            timer.startStopwatch(set.id, target)
        }
    }

    fun stopWatch(we: WorkoutExercise, set: WorkoutSetEntity) {
        val sec = timer.stopStopwatch() ?: return
        // Запустили случайно и сразу остановили: подход не сделан, записывать нечего.
        if (sec < shortestWatch(we.exercise.trackType)) return
        // Подход уже сделан, а секундомер на нём шёл вдвое меньше записанного: это пробный запуск, а не новый результат.
        if (set.isDone && sec * 2 < set.durationSec) return
        scope.launch {
            repo.editSet(set.id) { it.copy(durationSec = sec) }
            if (!set.isDone) markDone(we, set.copy(durationSec = sec))
        }
    }

    /** Сделанный подход закрыли, не нажав «Готово»: случайно запущенный на нём секундомер не должен идти дальше и держать остальные. */
    fun dropWatch(we: WorkoutExercise) {
        if (we.sets.any { it.isDone && it.id == timer.stopwatch.value?.setId }) timer.cancelStopwatch()
    }

    /** «Готово» после правки. Секундомер на этом подходе ещё идёт — записываем, что он насчитал, как по кнопке «Стоп». */
    fun closeSet(we: WorkoutExercise, set: WorkoutSetEntity) {
        if (timer.stopwatch.value?.setId == set.id) stopWatch(we, set)
        // Следующая кнопка встаёт на то же место: двойное нажатие не должно её задеть.
        once {}
    }

    /** «Завершить упражнение», пока идёт секундомер: этот подход тоже сделан. */
    fun finishExercise(we: WorkoutExercise) {
        dropWatch(we)
        val running = we.sets.firstOrNull { !it.isDone && it.id == timer.stopwatch.value?.setId }
        val sec = running?.let { takeWatch(we, it) }
        scope.launch {
            resumeIfPaused()
            if (running != null && sec != null) saveWatched(we, running, sec)
            repo.finishExercise(sessionId, we.order)
        }
    }

    // Все подходы отмечены (например, «Закончить упражнение» на последнем): отдых больше не нужен.
    val allDone = w != null && w.totalSets > 0 && w.doneSets == w.totalSets
    LaunchedEffect(allDone) {
        if (allDone) timer.cancelRest()
    }
    // Подход с запущенным секундомером убрали: секундомер останавливаем, иначе остальные не запустить.
    // Секундомер стоит на уже сделанном подходе: остальных он не держит, его заменит следующий запуск.
    val watchId = stopwatch?.setId
    val watchOnDone = watchId != null && w?.exercises.orEmpty().any { e -> e.sets.any { it.isDone && it.id == watchId } }
    val setIds = w?.exercises?.flatMap { e -> e.sets.map { it.id } }
    LaunchedEffect(setIds, stopwatch?.setId) {
        val id = stopwatch?.setId ?: return@LaunchedEffect
        if (setIds != null && id !in setIds) timer.cancelStopwatch()
    }

    /** Подход, который идёт по секундомеру прямо сейчас, и сколько он уже длится, секунды. */
    fun runningSet(): Pair<WorkoutExercise, WorkoutSetEntity>? {
        val watch = timer.stopwatch.value ?: return null
        val we = w?.exercises?.firstOrNull { e -> e.sets.any { it.id == watch.setId && !it.isDone } } ?: return null
        val ms = watch.elapsedMs(timer.now())
        // Забытый на часы секундомер — не подход: пусть о неотмеченном спросят, а время тренировки обрежется как обычно.
        if (ms < shortestWatch(we.exercise.trackType) * 1000L || ms > WorkoutEnd.FORGOTTEN_MS) return null
        return we to we.sets.first { it.id == watch.setId }
    }

    fun finishWorkout() {
        // Завершили, не нажав «Стоп»: идущий подход тоже сделан.
        val running = runningSet()
        val sec = running?.let { (we, set) -> takeWatch(we, set) }
        scope.launch {
            if (running != null && sec != null) saveWatched(running.first, running.second, sec)
            // Отдых после последнего подхода не пишем: это уже не отдых между подходами.
            timer.clear()
            onFinished(repo.finish(sessionId))
        }
    }

    /** «Завершить тренировку»: если что-то не отмечено, сначала спрашиваем. */
    fun requestFinish() {
        val current = w ?: return
        val done = current.doneSets + if (runningSet() != null) 1 else 0
        dialog = when {
            done == 0 -> FinishDialog.EMPTY
            done < current.totalSets -> FinishDialog.UNDONE
            else -> {
                finishWorkout()
                FinishDialog.NONE
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Ground)
            .imePadding(),
    ) {
        val done = w?.exercises.orEmpty().filter { it.isFinished }
        val todo = w?.exercises.orEmpty().filter { !it.isFinished }
        // На экране крупно одно упражнение: выбранное, иначе начатое, иначе первое несделанное.
        // Тренировка начинается с разминки: пока она на экране, упражнения ждут в «Дальше».
        val warmupStage = w != null && !w.session.warmupDone && !warmupSkipped && w.doneSets == 0
        val current = if (warmupStage) null else todo.firstOrNull { it.order == chosen } ?: todo.firstOrNull { it.doneSets > 0 } ?: todo.firstOrNull()
        KeepScreenOn(
            paused = w?.isPaused == true,
            long = stopwatch != null || current?.exercise?.trackType == TrackType.CARDIO,
            doneSets = w?.doneSets ?: 0,
        )

        WorkoutTop(w) {
            Row(Modifier.fillMaxWidth().padding(if (Look.flat) PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp) else PaddingValues(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 4.dp)), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Свернуть тренировку"), tint = Palette.Ivory)
                }
                if (w == null) {
                    Spacer(Modifier.weight(1f))
                } else {
                    WorkoutHeader(
                        when {
                            warmupStage -> t("Разминка")
                            current != null -> t("Упражнение {0} из {1}", w.ordinal(current), w.exercises.size)
                            else -> w.session.title
                        },
                        w,
                        details,
                        { details = !details },
                    ) { wall }
                }
                if (w != null && !w.isPaused) {
                    val pause: () -> Unit = {
                        scope.launch {
                            repo.pause(sessionId)
                            timer.pause()
                        }
                    }
                    if (Look.flat) QuietLink(t("Пауза"), pause, color = Palette.Ivory) else HeaderButton(t("Пауза"), pause)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = t("Ещё"), tint = Palette.Ivory)
                    }
                    // Действия с упражнением на экране и с тренировкой стоят в одном меню: вторых точек рядом нет.
                    ExerciseMenu(
                        we = current,
                        expanded = menu,
                        onDismiss = { menu = false },
                        onTechnique = { current?.let { onOpenExercise(it.exercise.id) } },
                        onProgress = { current?.let { onOpenProgress(it.exercise.id) } },
                        onRemoveLastSet = { current?.sets?.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                        onRemoveExercise = { current?.let { c -> scope.launch { repo.removeExercise(sessionId, c.order) } } },
                        onReplace = { current?.let { onReplaceExercise(it.order, it.exercise.id) } },
                    ) {
                        if (current != null) HorizontalDivider(color = Palette.CardHighest)
                        if (w?.session?.warmupDone == true) {
                            DropdownMenuItem(
                                text = { Text(t("Разминка не сделана")) },
                                onClick = { menu = false; warmupSkipped = false; scope.launch { repo.setWarmupDone(sessionId, false) } },
                            )
                        }
                        if (w?.session?.cooldownDone == true) {
                            DropdownMenuItem(
                                text = { Text(t("Заминка не сделана")) },
                                onClick = { menu = false; scope.launch { repo.setCooldownDone(sessionId, false) } },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(t("Отменить тренировку"), color = Palette.Danger) },
                            onClick = { menu = false; dialog = FinishDialog.CANCEL },
                        )
                    }
                }
            }
            if (w != null) WorkoutDetails(details, w, { details = false }) { wall }
        }
        if (w == null) return@Column

        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val firstForMuscles = remember(w.exercises.map { it.exercise.id }) { firstCompoundForMuscles(w.exercises) }
        val signals = signalsMissing && !signalRowHidden
        val above = listOf(w.allFinished, signals, w.session.fasting).count { it }
        // Перешли к другому упражнению: его начало должно быть на экране.
        var shownOrder by rememberSaveable { mutableStateOf<Int?>(null) }
        val step = if (warmupStage) WARMUP_STEP else current?.order
        LaunchedEffect(step, w.allFinished) {
            val before = shownOrder
            shownOrder = step
            if (before != null && before != step) listState.animateScrollToItem(if (step == null) 0 else above)
        }

        // Предупреждение приходит позже списка, а он держится за прежний верхний пункт: строка осталась бы выше края.
        LaunchedEffect(signals) {
            if (signals && listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        }

        // Отдых стоит полосой под списком: подходов он не закрывает. Пока открыта клавиатура, место нужнее полям.
        val r = rest
        val strip = when {
            w.isPaused -> Strip.Paused
            r != null && !WindowInsets.isImeVisible -> Strip.Rest(r)
            else -> Strip.None
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().melt(bottom = strip != Strip.None, top = true),
            state = listState,
            contentPadding = PaddingValues(
                start = PagePad,
                end = PagePad,
                top = 12.dp,
                // Полоса отдыха сама доходит до края экрана; без неё место под жестами оставляет список.
                bottom = 24.dp + if (strip != Strip.None || WindowInsets.isImeVisible) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            if (w.allFinished) {
                item(key = "all_done") { AllDoneCard(w.session.cooldownDone, { requestFinish() }, Modifier.animateItem()) }
            }
            if (signals) {
                item(key = "signals") {
                    SignalWarning(
                        notifications = signalStatus?.notifications == true,
                        onSetup = { signalSetup = true },
                        onHide = { signalRowHidden = true },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (w.session.fasting) {
                item(key = "fasting") {
                    Block(Modifier.animateItem(), bottom = 12.dp, cardTop = 12.dp, cardBottom = 12.dp) {
                        Text(
                            t("Тренировка в пост: веса держим, 2–3 повтора в запасе, кардио спокойное. Голова кружится — остановитесь."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                        )
                    }
                }
            }
            if (warmupStage) {
                // Ключ свой: с общим список прокручивался бы вниз вслед за переехавшей разминкой.
                item(key = "warmup-top") {
                    WarmupStage(
                        home = w.setup.home,
                        onDone = { scope.launch { repo.setWarmupDone(sessionId, true) } },
                        onSkip = { warmupSkipped = true },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (current != null) {
                item(key = "e${current.order}") {
                    val workWeight = current.sets.maxOfOrNull { it.weight } ?: 0.0
                    // Дома весов полегче обычно нет: вместо подводящих — лёгкие повторы из разминки.
                    val ramp = if (current.doneSets == 0 && workWeight > 0 && !w.setup.home) {
                        Warmup.ramp(current.exercise, workWeight, firstForMuscles.contains(current.order)).takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                    ExerciseBlock(
                        we = current,
                        bare = w.setup.noDumbbells,
                        hint = hints[current.order],
                        ramp = ramp?.let { Warmup.describe(it) },
                        stopwatch = stopwatch,
                        tick = if (stopwatch != null && current.sets.any { it.id == stopwatch?.setId }) tick else 0L,
                        onChange = ::changeSet,
                        onToggle = { set -> if (set.isDone) markDone(current, set) else once { markDone(current, set) } },
                        onAddSet = { dropWatch(current); scope.launch { repo.addSet(sessionId, current) } },
                        onRemoveLastSet = { current.sets.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                        onTechnique = { onOpenExercise(current.exercise.id) },
                        onProgress = { onOpenProgress(current.exercise.id) },
                        onRemoveExercise = { scope.launch { repo.removeExercise(sessionId, current.order) } },
                        onReplace = { onReplaceExercise(current.order, current.exercise.id) },
                        onFinishExercise = { once { finishExercise(current) } },
                        onCloseSet = { closeSet(current, it) },
                        onLeaveSet = { dropWatch(current) },
                        onEffort = { eff -> scope.launch { repo.setEffort(sessionId, current.order, eff) } },
                        onCollapse = null,
                        onStartWatch = { set -> once { startWatch(current, set) } },
                        onStopWatch = { set -> once { stopWatch(current, set) } },
                        watchOnDone = watchOnDone,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            val later = todo.filter { it.order != current?.order }
            if (later.isNotEmpty()) {
                item(key = "todo_title") { GroupTitle(t("Дальше"), Modifier.animateItem()) }
                itemsIndexed(later, key = { _, it -> "e${it.order}" }) { i, we ->
                    LaterRow(
                        we,
                        i > 0,
                        {
                            current?.let { dropWatch(it) }
                            chosen = we.order
                            // Выбрали упражнение вместо разминки: сразу к нему.
                            warmupSkipped = true
                        },
                        Modifier.animateItem().cardRow(i == 0, i == later.lastIndex),
                    )
                }
            }
            if (done.isNotEmpty()) {
                item(key = "done_title") { GroupTitle(t("Сделано"), Modifier.animateItem()) }
                itemsIndexed(done, key = { _, it -> "e${it.order}" }) { i, we ->
                    val place = Modifier.animateItem().cardRow(i == 0, i == done.lastIndex)
                    if (we.order in opened) OnCard(!Look.flat) {
                        ExerciseBlock(
                            we = we,
                            bare = w.setup.noDumbbells,
                            hint = null,
                            ramp = null,
                            stopwatch = stopwatch,
                            tick = if (stopwatch != null && we.sets.any { it.id == stopwatch?.setId }) tick else 0L,
                            onChange = ::changeSet,
                            onToggle = { set -> if (set.isDone) markDone(we, set) else once { markDone(we, set) } },
                            onAddSet = { dropWatch(we); scope.launch { repo.addSet(sessionId, we) } },
                            onRemoveLastSet = { we.sets.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                            onTechnique = { onOpenExercise(we.exercise.id) },
                            onProgress = { onOpenProgress(we.exercise.id) },
                            onRemoveExercise = { scope.launch { repo.removeExercise(sessionId, we.order) } },
                            onFinishExercise = null,
                            onCloseSet = { closeSet(we, it) },
                            onLeaveSet = { dropWatch(we) },
                            onEffort = null,
                            onCollapse = {
                                dropWatch(we)
                                opened = opened - we.order
                            },
                            onStartWatch = { set -> once { startWatch(we, set) } },
                            onStopWatch = { set -> once { stopWatch(we, set) } },
                            watchOnDone = watchOnDone,
                            line = i > 0 || Look.flat,
                            modifier = place,
                        )
                    } else {
                        DoneRow(
                            we,
                            line = i > 0,
                            onClick = { opened = opened + we.order },
                            onEffort = { eff -> scope.launch { repo.setEffort(sessionId, we.order, eff) } },
                            modifier = place,
                        )
                    }
                }
            }
            item(key = "add") {
                Column(Modifier.animateItem()) {
                    if (w.exercises.isEmpty() && !warmupStage) {
                        // Свободная тренировка только началась: кроме этой кнопки здесь пока делать нечего.
                        PillButton(t("Добавить упражнение"), { onAddExercise(sessionId) }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp))
                    } else {
                        Block(cardTop = 2.dp, cardBottom = 2.dp) {
                            if (Look.flat) Hairline()
                            ListRow(t("Добавить упражнение"), onClick = { onAddExercise(sessionId) })
                        }
                    }
                }
            }
            if (!w.session.warmupDone && !warmupStage) {
                item(key = "warmup") { WarmupCard(w.setup.home, { scope.launch { repo.setWarmupDone(sessionId, true) } }, Modifier.animateItem()) }
            }
            if (!w.session.cooldownDone) {
                item(key = "cooldown") {
                    CooldownCard(
                        load = Cooldown.load(
                            w.exercises.map { we ->
                                Triple(we.exercise.primary, we.exercise.secondary, if (w.doneSets > 0) we.doneSets else we.sets.size)
                            },
                        ),
                        done = false,
                        expandWhen = allDone,
                        onDone = { scope.launch { repo.setCooldownDone(sessionId, true) } },
                        modifier = Modifier.animateItem(),
                        home = w.setup.home,
                    )
                }
            }
            item(key = "supplements") {
                // Пока не сделан ни один подход, приём скорее всего «до тренировки».
                WorkoutSupplementsCard(
                    session = w.session,
                    defaultTiming = if (w.doneSets > 0) com.trenapp.domain.IntakeTiming.DURING else com.trenapp.domain.IntakeTiming.BEFORE,
                    onOther = onAddFood,
                )
            }
            // В самом конце списка: до конца тренировки кнопка не мешает.
            // Когда завершены все упражнения, её заменяет большая кнопка наверху.
            if (!w.allFinished) {
                item(key = "finish") {
                    TonalButton(t("Завершить тренировку"), { requestFinish() }, Modifier.fillMaxWidth().animateItem().padding(top = if (Look.flat) 18.dp else 4.dp))
                }
            }
        }

        BottomStrip(
            strip,
            tick = { tick },
            pausedMs = { wall - (w.session.pausedAt ?: wall) },
            onResume = {
                scope.launch {
                    repo.resume(sessionId)
                    timer.resume()
                }
            },
            onMinus = { timer.add(-15) },
            onPlus = { timer.add(15) },
            onStart = {
                timer.skip()
                // Пока отдыхали, список могли пролистать: возвращаем подход на экран.
                scope.launch { listState.animateScrollToItem(above) }
            },
        )
    }

    when (dialog) {
        FinishDialog.UNDONE -> {
            val left = (w?.totalSets ?: 0) - (w?.doneSets ?: 0) - if (runningSet() != null) 1 else 0
            ConfirmDialog(
                title = t("Завершить тренировку?"),
                text = t("Неотмеченные подходы ({0}) не сохранятся. Сделанные останутся в истории.", left),
                confirm = t("Завершить"),
                onConfirm = {
                    dialog = FinishDialog.NONE
                    finishWorkout()
                },
                onDismiss = { dialog = FinishDialog.NONE },
                dismiss = t("Продолжить"),
            )
        }
        FinishDialog.EMPTY -> ConfirmDialog(
            title = t("Ни один подход не отмечен"),
            text = t("Отмечайте сделанные подходы зелёной кнопкой. Если выйти сейчас, тренировка не сохранится."),
            confirm = t("Выйти без сохранения"),
            destructive = true,
            onConfirm = {
                dialog = FinishDialog.NONE
                scope.launch {
                    timer.clear()
                    repo.discard(sessionId)
                    onFinished(null)
                }
            },
            onDismiss = { dialog = FinishDialog.NONE },
            dismiss = t("Вернуться"),
        )
        FinishDialog.CANCEL -> ConfirmDialog(
            title = t("Отменить тренировку?"),
            text = t("Тренировка и все отмеченные подходы удалятся."),
            confirm = t("Удалить тренировку"),
            destructive = true,
            onConfirm = {
                dialog = FinishDialog.NONE
                scope.launch {
                    timer.clear()
                    repo.discard(sessionId)
                    onFinished(null)
                }
            },
            onDismiss = { dialog = FinishDialog.NONE },
            dismiss = t("Не отменять"),
        )
        FinishDialog.NONE -> Unit
    }
}

/** Порядковые номера упражнений, перед которыми нужна полная лесенка подводящих подходов. */
private fun firstCompoundForMuscles(exercises: List<WorkoutExercise>): Set<Int> {
    val warmed = mutableSetOf<com.trenapp.data.model.Muscle>()
    val result = mutableSetOf<Int>()
    exercises.sortedBy { it.order }.forEach { we ->
        val e = we.exercise
        if (e.trackType == TrackType.WEIGHT_REPS && e.mechanic == Mechanic.COMPOUND) {
            if (e.primary.none { it in warmed }) result += we.order
            warmed += e.primary
        }
    }
    return result
}

/** Шаг «Разминка» там, где у упражнений стоит номер. */
private const val WARMUP_STEP = Int.MIN_VALUE

/** Столько экран горит без отметок: дальше тренировку, скорее всего, просто забыли закончить. */
private const val SCREEN_ON_MS = 30 * 60_000L

/**
 * Экран не гаснет, пока идёт тренировка. На паузе и после [SCREEN_ON_MS] без отметок гаснет как обычно;
 * отметка или возврат на экран начинают отсчёт заново.
 * @param long кардио или секундомер: между отметками может пройти и сорок минут, поэтому ждём дольше
 */
@Composable
private fun KeepScreenOn(paused: Boolean, long: Boolean, doneSets: Int) {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var keep by remember { mutableStateOf(true) }
    LaunchedEffect(paused, long, doneSets) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            keep = !paused
            if (!paused) {
                delay(if (long) com.trenapp.domain.WorkoutEnd.FORGOTTEN_MS else SCREEN_ON_MS)
                keep = false
            }
        }
    }
    if (keep) DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/** Короткая строка над списком: сигнал об отдыхе может не прийти. Не закрывает подходы. */
@Composable
private fun SignalWarning(notifications: Boolean, onSetup: () -> Unit, onHide: () -> Unit, modifier: Modifier = Modifier) {
    Block(modifier, bottom = 8.dp, cardTop = 12.dp, cardBottom = 4.dp) {
        Text(
            if (notifications) t("Сигнал об отдыхе может опоздать при погашенном экране.") else t("Уведомления выключены: сигнал об отдыхе не придёт в фоне."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Fat,
        )
        Row(Modifier.offset(x = (-6).dp)) {
            QuietLink(t("Настроить"), onSetup, color = Palette.Ivory)
            QuietLink(t("Понятно"), onHide, color = Palette.TextHint)
        }
    }
}

/**
 * Все упражнения завершены: наверху списка одна большая кнопка. Она трижды мягко качнётся, чтобы человек
 * не ушёл с отмеченными подходами и незавершённой тренировкой.
 */
@Composable
private fun AllDoneCard(cooldownDone: Boolean, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(600)
        repeat(3) {
            pulse.animateTo(1.04f, androidx.compose.animation.core.tween(260))
            pulse.animateTo(1f, androidx.compose.animation.core.tween(420))
        }
    }
    Block(modifier, bottom = 22.dp) {
        FitTitle(t("Все упражнения сделаны"), MaterialTheme.typography.displaySmall, Modifier.fillMaxWidth(), maxLines = 2)
        Spacer(Modifier.height(4.dp))
        Text(
            t("Завершите тренировку, чтобы она попала в историю и прогресс.") +
                if (cooldownDone) "" else t(" Заминка будет и на следующем экране."),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(18.dp))
        PillButton(
            t("Завершить тренировку"),
            onFinish,
            Modifier.fillMaxWidth().graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            },
        )
    }
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = modifier.padding(top = if (Look.flat) 22.dp else 10.dp, bottom = if (Look.flat) 4.dp else 10.dp))
}

@Composable
private fun WarmupCard(home: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SoftCard(modifier, padding = PaddingValues(0.dp), animated = true) {
        StepHeader(t("Разминка"), Warmup.note(home), expanded, { expanded = !expanded }, onDone)
        if (expanded) {
            Warmup.steps(home).forEachIndexed { i, step ->
                Row(Modifier.padding(top = 6.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, modifier = Modifier.width(20.dp))
                    Text(step, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** Упражнение впереди: по нажатию становится текущим. */
@Composable
private fun LaterRow(we: WorkoutExercise, line: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = DrawingRow(
    frames = appContainer().exerciseImages.frames(we.exercise.id),
    title = we.exercise.name,
    note = if (we.doneSets > 0) t("сделано {0} из {1}", we.doneSets, we.sets.size) else planText(we).substringBefore(","),
    modifier = modifier,
    line = line,
    label = t("Перейти к упражнению"),
    onClick = onClick,
)

/**
 * Сделанное упражнение одной строкой; по нажатию раскрывается, чтобы поправить подходы.
 * Рисунка нет: упражнение позади, важны результат и «как прошло» справа.
 */
@Composable
private fun DoneRow(we: WorkoutExercise, line: Boolean, onClick: () -> Unit, onEffort: (Effort?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        if (line) Hairline()
        Row(
            Modifier.fillMaxWidth().wideClick(label = t("Раскрыть подходы"), onClick = onClick).heightIn(min = 62.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(we.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary)
                Text(summary(we), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
            // От ответа зависит, сколько прибавить в следующий раз.
            if (we.exercise.trackType != TrackType.CARDIO) EffortFaces(effortOf(we), onEffort, Modifier.padding(start = 10.dp))
        }
    }
}

private fun effortOf(we: WorkoutExercise): Effort? = Effort.of(we.sets.filter { it.isDone }.mapNotNull { it.rpe }.maxOrNull())

/** Лицо для оценки «как прошло»: от лёгкого к тяжёлому. */
private fun Effort.face(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    Effort.EASY -> Icons.Rounded.SentimentVerySatisfied
    Effort.OK -> Icons.Rounded.SentimentSatisfied
    Effort.HARD -> Icons.Rounded.SentimentDissatisfied
}

/**
 * «Как прошло?» тремя лицами: легко, нормально, тяжело. Пока оценки нет, видны все три.
 * После выбора остальные уезжают вправо и остаётся одно; нажатие на него снова раскрывает выбор.
 * Лица в цветах приложения: серые, выбранное — светлое.
 */
@Composable
fun EffortFaces(effort: Effort?, onEffort: (Effort?) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val expanded = effort == null || open
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
        Effort.entries.forEach { e ->
            val selected = e == effort
            androidx.compose.animation.AnimatedVisibility(
                visible = expanded || selected,
                enter = androidx.compose.animation.expandHorizontally(expandFrom = Alignment.End) + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkHorizontally(shrinkTowards = Alignment.End) + androidx.compose.animation.fadeOut(),
            ) {
                val tint by androidx.compose.animation.animateColorAsState(
                    when {
                        selected -> Palette.Ivory
                        effort == null -> Palette.TextSecondary
                        else -> Palette.TextHint
                    },
                    label = "face",
                )
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            if (!expanded) {
                                open = true
                            } else {
                                if (!selected) onEffort(e)
                                open = false
                            }
                        }
                        .semantics {
                            contentDescription = when {
                                !expanded -> t("Как прошло: {0}. Изменить", e.title.low())
                                selected -> t("{0}, выбрано", e.title)
                                else -> t("Как прошло: {0}", e.title.low())
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(e.face(), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

private fun summary(we: WorkoutExercise): String = setsSummary(we.exercise, we.sets.filter { it.isDone })

/** Сделанные подходы одной строкой: «60 кг × 10, 10, 9». */
internal fun setsSummary(e: Exercise, sets: List<WorkoutSetEntity>): String = when (e.trackType) {
    TrackType.CARDIO -> sets.joinToString(", ") {
        val params = CardioFields.describe(it, CardioFields.of(e.id))
        t("{0} мин", (it.durationSec + 30) / 60) + if (params.isNotEmpty()) ", $params" else ""
    }
    TrackType.TIME -> sets.joinToString(", ") { t("{0} сек", it.durationSec) }
    TrackType.BODYWEIGHT_REPS -> Progression.describe(sets, bodyweight = true)
    TrackType.WEIGHT_REPS -> Progression.describe(sets, bodyweight = false)
}

private fun planText(we: WorkoutExercise): String =
    planLabel(we.exercise.trackType, we.sets.size, we.repsMin, we.repsMax, we.restSec)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseBlock(
    we: WorkoutExercise,
    /** Гантелей нет: вес здесь может быть только в рюкзаке. */
    bare: Boolean,
    hint: String?,
    ramp: String?,
    stopwatch: StopwatchState?,
    tick: Long,
    onChange: SetEdit,
    onToggle: (WorkoutSetEntity) -> Unit,
    onAddSet: () -> Unit,
    onRemoveLastSet: () -> Unit,
    onTechnique: () -> Unit,
    onProgress: () -> Unit,
    onRemoveExercise: () -> Unit,
    /** null — заменять уже нечего. */
    onReplace: (() -> Unit)? = null,
    /** null — упражнение уже завершено. */
    onFinishExercise: (() -> Unit)?,
    /** «Готово» после правки. */
    onCloseSet: (WorkoutSetEntity) -> Unit,
    /** Открыли другой подход, не закрыв этот. */
    onLeaveSet: () -> Unit,
    /** null — оценка стоит в строке сделанного упражнения. */
    onEffort: ((Effort?) -> Unit)?,
    onCollapse: (() -> Unit)?,
    onStartWatch: (WorkoutSetEntity) -> Unit,
    onStopWatch: (WorkoutSetEntity) -> Unit,
    /** Секундомер остался на сделанном подходе: запустить его здесь он не мешает. */
    watchOnDone: Boolean,
    /** Черта над раскрытым сделанным упражнением. */
    line: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val container = appContainer()
    var menu by remember { mutableStateOf(false) }
    // Подход, который открыли сами; null — первый несделанный.
    var picked by rememberSaveable(we.order) { mutableStateOf<Long?>(null) }
    val active = we.sets.firstOrNull { it.id == picked } ?: we.sets.firstOrNull { !it.isDone }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // Раскрытое сделанное упражнение стоит в списке, полоса на экране одна — у текущего.
    val main = onCollapse == null
    // Вне полосы фон экрана почти совпадает с фоном поля: там оно на ступень плотнее. На белой карточке это не нужно.
    val field = if (main || !Look.flat) Palette.Field else Palette.CardHighest
    val frame: @Composable (@Composable ColumnScope.() -> Unit) -> Unit = { content ->
        if (main) Block(modifier, cardTop = 6.dp, cardBottom = 8.dp, content = content) else Column(modifier.fillMaxWidth(), content = content)
    }
    frame {
        if (!main && line) Hairline()
        Row(Modifier.padding(top = 8.dp)) {
            Column(Modifier.weight(1f).align(Alignment.CenterVertically).padding(bottom = if (main) 18.dp else 4.dp)) {
                FitTitle(
                    we.exercise.name,
                    if (main) Figure.small else MaterialTheme.typography.titleLarge,
                    Modifier.fillMaxWidth(),
                )
                Text(
                    planText(we),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            // У текущего упражнения рисунок стоит на полосе, как на полу.
            ExerciseDrawing(
                container.exerciseImages.frames(we.exercise.id),
                Modifier
                    .align(Alignment.Bottom)
                    .size(if (main) DpSize(122.dp, 103.dp) else DpSize(72.dp, 54.dp))
                    .clip(ControlShape)
                    .clickable(role = Role.Button, onClick = onTechnique)
                    .semantics { contentDescription = t("Техника упражнения") },
                alignment = Alignment.BottomEnd,
                fit = if (main) null else DpSize(84.dp, 62.dp),
            )
        }
        if (!main) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuietLink(t("Свернуть"), { onCollapse?.invoke() }, Modifier.offset(x = (-6).dp), color = Palette.Ivory)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = t("Действия с упражнением"), tint = Palette.TextSecondary)
                    }
                    ExerciseMenu(we, menu, { menu = false }, onTechnique, onProgress, onRemoveLastSet, onRemoveExercise)
                }
            }
        }
        val sets: @Composable ColumnScope.() -> Unit = {
            hint?.takeIf { it.isNotBlank() }?.let { HintLines(it) }
            if (ramp != null) {
                Text(
                    t("Подводящие подходы: {0}", ramp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(if (main) 16.dp else 8.dp))
            we.sets.forEachIndexed { i, set ->
                if (set.id == active?.id) {
                    ActiveSet(
                        number = i + 1,
                        set = set,
                        exerciseId = we.exercise.id,
                        track = we.exercise.trackType,
                        weightNote = when {
                            we.exercise.equipment == Equipment.BAND -> t("натяжение резинки, если указано")
                            we.exercise.trackType == TrackType.BODYWEIGHT_REPS -> t("дополнительный вес")
                            we.exercise.trackType != TrackType.WEIGHT_REPS -> null
                            bare && we.exercise.equipment == Equipment.DUMBBELL -> t("дополнительный вес")
                            StartingWeights.perHand(we.exercise) -> t("вес одной гантели")
                            else -> null
                        },
                        target = we.repsMin,
                        watch = stopwatch?.takeIf { it.setId == set.id },
                        // Секундомер на уже сделанном подходе остальных не держит: его заменит следующий запуск.
                        watchBusy = stopwatch != null && stopwatch.setId != set.id && !watchOnDone,
                        tick = tick,
                        container = field,
                        onChange = onChange,
                        onStartWatch = onStartWatch,
                        onStopWatch = onStopWatch,
                    )
                } else {
                    SetLine(i + 1, we, set, onOpen = { onLeaveSet(); picked = set.id }, onUndo = { onToggle(set) })
                }
            }
            if (we.isComplete && active == null && onEffort != null && we.exercise.trackType != TrackType.CARDIO) {
                // Спрашиваем сразу, пока упражнение на экране: от ответа зависит прибавка в следующий раз.
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Как прошло"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    EffortFaces(effortOf(we), onEffort)
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                active != null && active.isDone -> TonalButton(t("Готово"), { focus.clearFocus(); picked = null; onCloseSet(active) }, Modifier.fillMaxWidth())
                active != null -> PillButton(
                    if (we.sets.size == 1) t("Сделано") else t("Подход {0} сделан", we.sets.indexOf(active) + 1),
                    { onToggle(active); picked = null },
                    Modifier.fillMaxWidth(),
                )
                // Подходы отмечены: главное теперь — завершить упражнение, ещё один подход рядом.
                onFinishExercise != null -> Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(t("Завершить упражнение"), onFinishExercise, Modifier.weight(1f).fillMaxHeight())
                    TonalButton(t("Ещё подход"), onAddSet, Modifier.heightIn(min = 54.dp).fillMaxHeight(), compact = true, container = if (main) Palette.Field else Palette.CardHigh)
                }
            }
            if (active != null || onFinishExercise == null) {
                // У ссылок свой отступ 6 dp: расширяем строку на него, чтобы текст стоял по краям полосы и после переноса.
                FlowRow(
                    Modifier.fullBleed(6.dp).fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    QuietLink(t("Ещё подход"), onAddSet, color = Palette.Ivory)
                    if (onFinishExercise != null && we.doneSets > 0) {
                        QuietLink(t("Завершить упражнение"), onFinishExercise, color = Palette.Ivory)
                    }
                }
            }
        }
        if (main) Slab(top = if (Look.flat) 18.dp else 0.dp, bottom = if (!Look.flat) 6.dp else if (active == null) 22.dp else 12.dp, content = sets) else sets()
    }
}

/** «В прошлый раз: …» тише, что делать сегодня — ярче и своей строкой. */
@Composable
private fun HintLines(hint: String) {
    val (past, advice) = splitHint(hint)
    if (past != null) Text(past, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    if (advice != null) Text(advice, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
}

/** Делит подсказку на прошлый результат и совет; если прошлого раза в ней нет, вся она — совет. */
internal fun splitHint(hint: String): Pair<String?, String?> {
    // «В прошлый раз 55 сек ⏎ Цель 60 сек»
    if ('\n' in hint) return hint.substringBefore('\n') to hint.substringAfter('\n')
    if (!hint.startsWith(t("В прошлый раз: ")) && !hint.startsWith(t("До разгрузки: "))) {
        // У кардио советов нет, а точка бывает внутри: «пульс 128, макс. 151».
        return if (hint.startsWith(t("В прошлый раз {0} мин").substringBefore("{0}"))) hint.removeSuffix(".") to null else null to hint
    }
    val dot = hint.indexOf(". ")
    if (dot < 0) return hint.removeSuffix(".") to null
    // «10, 10, 10 повт.»: точка здесь от сокращения, её оставляем.
    val past = hint.substring(0, dot)
    return (if (past.endsWith("повт")) "$past." else past) to hint.substring(dot + 2)
}

/** Меню упражнения вместе с подтверждениями; [extra] — то, что относится ко всей тренировке. */
@Composable
private fun ExerciseMenu(
    we: WorkoutExercise?,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onTechnique: () -> Unit,
    onProgress: () -> Unit,
    onRemoveLastSet: () -> Unit,
    onRemoveExercise: () -> Unit,
    onReplace: (() -> Unit)? = null,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var confirmRemove by remember(we?.order) { mutableStateOf(false) }
    var confirmRemoveSet by remember(we?.order) { mutableStateOf(false) }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = Palette.CardHigh) {
        if (we != null) {
            DropdownMenuItem(text = { Text(t("Техника выполнения")) }, onClick = { onDismiss(); onTechnique() })
            DropdownMenuItem(text = { Text(t("Прогресс упражнения")) }, onClick = { onDismiss(); onProgress() })
            // Все подходы отмечены: заменять уже нечего, только завершить.
            if (onReplace != null && !we.isComplete) {
                DropdownMenuItem(text = { Text(t("Заменить упражнение")) }, onClick = { onDismiss(); onReplace() })
            }
            if (we.sets.size > 1) {
                DropdownMenuItem(text = { Text(t("Убрать последний подход")) }, onClick = {
                    onDismiss()
                    if (we.sets.last().isDone) confirmRemoveSet = true else onRemoveLastSet()
                })
            }
            DropdownMenuItem(text = { Text(t("Убрать упражнение")) }, onClick = { onDismiss(); confirmRemove = true })
        }
        extra()
    }
    if (we != null && confirmRemoveSet) {
        ConfirmDialog(
            title = t("Убрать последний подход?"),
            text = t("Он уже отмечен: результат удалится из тренировки."),
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                confirmRemoveSet = false
                onRemoveLastSet()
            },
            onDismiss = { confirmRemoveSet = false },
        )
    }
    if (we != null && confirmRemove) {
        ConfirmDialog(
            title = t("Убрать упражнение?"),
            text = if (we.doneSets > 0) {
                t("«{0}» удалится из этой тренировки вместе с {1} {2}.", we.exercise.name, we.doneSets, plural(we.doneSets, "отмеченным подходом", "отмеченными подходами", "отмеченными подходами"))
            } else {
                t("«{0}» пропадёт из этой тренировки. Программа не изменится.", we.exercise.name)
            },
            confirm = t("Убрать"),
            destructive = true,
            onConfirm = {
                confirmRemove = false
                onRemoveExercise()
            },
            onDismiss = { confirmRemove = false },
        )
    }
}

/** «24 кг × 9», «12 раз», «45 сек», «20 мин, 6 км/ч». Повторов ещё нет — показан план; у сделанного подхода всегда записанное. */
private fun setText(we: WorkoutExercise, set: WorkoutSetEntity): String {
    val plan = rangeText(we.repsMin, we.repsMax)
    val known = set.reps > 0 || set.isDone
    val reps = if (known) "${set.reps}" else plan
    val times = if (known) "${set.reps} ${plural(set.reps, "раз", "раза", "раз")}" else t("{0} раз", plan)
    return when (we.exercise.trackType) {
        TrackType.WEIGHT_REPS -> if (set.weight > 0) t("{0} кг × {1}", formatKg(set.weight), reps) else times
        TrackType.BODYWEIGHT_REPS -> if (set.weight > 0) t("+{0} кг × {1}", formatKg(set.weight), reps) else times
        TrackType.TIME -> if (set.durationSec > 0 || set.isDone) t("{0} сек", set.durationSec) else t("{0} сек", plan)
        TrackType.CARDIO -> {
            val params = CardioFields.describe(set, CardioFields.of(we.exercise.id))
            (if (set.durationSec > 0 || set.isDone) t("{0} мин", (set.durationSec + 30) / 60) else t("{0} мин", plan)) + if (params.isNotEmpty()) ", $params" else ""
        }
    }
}

/** Подход строкой: сделанный или следующий. Нажатие открывает его для правки, отметка справа снимается. */
@Composable
private fun SetLine(number: Int, we: WorkoutExercise, set: WorkoutSetEntity, onOpen: () -> Unit, onUndo: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).wideClick(label = t("Изменить подход"), onClick = onOpen).heightIn(min = 46.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$number", style = MaterialTheme.typography.titleMedium, color = if (set.isDone) Palette.TextSecondary else Palette.TextHint, modifier = Modifier.width(36.dp))
            Column {
                Text(setText(we, set), style = MaterialTheme.typography.titleMedium, color = if (set.isDone) Palette.TextSecondary else Palette.TextHint)
                val notes = listOfNotNull(
                    if (set.isDone && set.restSec > 0) t("отдых {0}", restLabel(set.restSec)) else null,
                    if (set.isDone && set.hrAvg != null && set.hrMax != null) t("пульс средний {0}, максимальный {1}", set.hrAvg, set.hrMax) else null,
                )
                if (notes.isNotEmpty()) Text(notes.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
        }
        if (set.isDone) SetCheck(number, onUndo, Modifier.offset(x = 10.dp))
    }
}

private fun weightText(w: Double) = if (w == 0.0) "" else formatKg(w)

private fun cardioText(v: Double) = if (v <= 0.0) "" else formatKg(v)

/** Подход, который делают сейчас: вес и повторы крупно, их можно поправить. */
@Composable
private fun ActiveSet(
    number: Int,
    set: WorkoutSetEntity,
    exerciseId: String,
    track: TrackType,
    /** Что писать в поле веса; null — понятно и так. */
    weightNote: String?,
    target: Int,
    watch: StopwatchState?,
    watchBusy: Boolean,
    tick: Long,
    container: Color,
    onChange: SetEdit,
    onStartWatch: (WorkoutSetEntity) -> Unit,
    onStopWatch: (WorkoutSetEntity) -> Unit,
) {
    // Пульс с датчика вживую — только у кардио.
    val heart = appContainer().heartRate
    val bpm = if (track == TrackType.CARDIO) heart.bpm.collectAsStateWithLifecycle().value else null
    // Датчик выбран, а доступ к Bluetooth пропал (приложение переставили): иначе пульс молча не запишется.
    val sensorBlocked = track == TrackType.CARDIO && heart.status.collectAsStateWithLifecycle().value == HrStatus.NoPermission
    var weight by remember(set.id) { mutableStateOf(weightText(set.weight)) }
    var weightFocused by remember { mutableStateOf(false) }
    // Вес мог поменяться из соседнего подхода: поле, которое сейчас не редактируют, догоняет базу.
    LaunchedEffect(set.weight) {
        if (!weightFocused) weight = weightText(set.weight)
    }
    var reps by remember(set.id) { mutableStateOf(if (set.reps > 0 || set.isDone) set.reps.toString() else "") }
    val repsKeeper = remember(set.id) { FieldKeeper() }
    val timeKeeper = remember(set.id) { FieldKeeper() }
    // Секунды и минуты меняет и секундомер: поле, в котором сейчас не печатают, следует за базой.
    var seconds by remember(set.id) { mutableStateOf(secondsText(set)) }
    var minutes by remember(set.id) { mutableStateOf(minutesText(set)) }
    var timeFocused by remember { mutableStateOf(false) }
    LaunchedEffect(set.durationSec) {
        if (!timeFocused) {
            seconds = secondsText(set)
            minutes = minutesText(set)
        }
    }
    val dim = false

    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$number", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.width(24.dp))
            when (track) {
                TrackType.WEIGHT_REPS, TrackType.BODYWEIGHT_REPS -> {
                    NumberField(
                        value = weight,
                        onValueChange = { v ->
                            weight = v
                            val parsed = if (v.isEmpty()) 0.0 else v.replace(',', '.').toDoubleOrNull()
                            if (parsed != null) onChange(set) { it.copy(weight = parsed) }
                        },
                        unit = t("кг"),
                        decimal = true,
                        big = true,
                        container = container,
                        modifier = Modifier.weight(1.2f).onFocusChanged { weightFocused = it.hasFocus },
                    )
                    Text("×", style = MaterialTheme.typography.titleMedium, color = Palette.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                    NumberField(
                        value = reps,
                        onValueChange = { v ->
                            reps = v.take(3)
                            reps.toIntOrNull()?.let { n -> onChange(set) { it.copy(reps = n) } }
                        },
                        unit = t("раз"),
                        big = true,
                        container = container,
                        modifier = Modifier.weight(1f).onFocusChanged { f ->
                            repsKeeper.onFocus(f.hasFocus, reps)?.let { old ->
                                reps = old
                                onChange(set) { it.copy(reps = old.toInt()) }
                            }
                        },
                    )
                }
                TrackType.TIME, TrackType.CARDIO -> {
                    if (watch != null) {
                        val elapsed = watch.elapsedMs(tick)
                        val goal = watch.targetSec
                        Box(
                            Modifier.weight(1f).heightIn(min = 60.dp).padding(start = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Column {
                                Text(clock(elapsed), style = Figure.field.capped().tabular(), color = Palette.Ivory)
                                Text(
                                    listOfNotNull(
                                        when {
                                            watch.paused -> t("пауза")
                                            goal > 0 && elapsed >= goal * 1000L -> t("цель выполнена")
                                            goal > 0 -> t("цель {0}", clock(goal * 1000L))
                                            else -> t("идёт")
                                        },
                                        bpm?.let { t("пульс {0}", it) } ?: if (sensorBlocked) t("нет доступа к датчику пульса") else null,
                                    ).joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextSecondary,
                                )
                            }
                        }
                    } else if (track == TrackType.TIME) {
                        NumberField(
                            value = seconds,
                            onValueChange = { v ->
                                seconds = v.take(4)
                                seconds.toIntOrNull()?.let { n -> onChange(set) { it.copy(durationSec = n) } }
                            },
                            unit = t("секунд"),
                            big = true,
                            container = container,
                            modifier = Modifier.weight(1f).onFocusChanged { f ->
                                timeFocused = f.hasFocus
                                timeKeeper.onFocus(f.hasFocus, seconds)?.let { old ->
                                    seconds = old
                                    onChange(set) { it.copy(durationSec = old.toInt()) }
                                }
                            },
                        )
                    } else {
                        NumberField(
                            value = minutes,
                            onValueChange = { v ->
                                minutes = v.take(3)
                                minutes.toIntOrNull()?.let { n -> onChange(set) { it.copy(durationSec = n * 60) } }
                            },
                            unit = t("минут"),
                            big = true,
                            container = container,
                            modifier = Modifier.weight(1f).onFocusChanged { f ->
                                timeFocused = f.hasFocus
                                timeKeeper.onFocus(f.hasFocus, minutes)?.let { old ->
                                    minutes = old
                                    onChange(set) { it.copy(durationSec = old.toInt() * 60) }
                                }
                            },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    WatchButton(
                        running = watch != null,
                        container = container,
                        enabled = watch != null || !watchBusy,
                        onClick = { if (watch != null) onStopWatch(set) else onStartWatch(set.copy(durationSec = if (track == TrackType.TIME && set.durationSec <= 0) target else set.durationSec)) },
                    )
                }
            }
        }
        if (weightNote != null) {
            Text(weightNote, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(start = 36.dp))
        }
        if (track == TrackType.CARDIO) {
            Row(
                Modifier.padding(start = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CardioFields.of(exerciseId).forEach { f ->
                    CardioInput(set, f, dim, container, onChange, Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Число стёрли и ушли, ничего не набрав: возвращаем то, что стояло до правки. Иначе подход записался бы с нулём,
 * и в следующий раз приложение сочло бы вес тяжёлым. Настоящий ноль набирают цифрой.
 */
private class FieldKeeper {
    private var before = ""
    private var focused = false

    /** @return что вернуть в поле; null — оставить как есть */
    fun onFocus(now: Boolean, text: String): String? {
        val left = focused && !now
        if (now && !focused) before = text
        focused = now
        return before.takeIf { left && text.isEmpty() && it.isNotEmpty() }
    }
}

private fun secondsText(set: WorkoutSetEntity) = if (set.durationSec > 0) set.durationSec.toString() else ""

private fun minutesText(set: WorkoutSetEntity) = if (set.durationSec > 0) ((set.durationSec + 30) / 60).toString() else ""

/** Сделанный подход отмечен простой галочкой; нажатие снимает отметку. Нажимать можно по всему квадрату 44 dp. */
@Composable
private fun SetCheck(number: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(ControlShape)
            .toggleable(value = true, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = t("Подход {0} сделан", number) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun CardioInput(set: WorkoutSetEntity, f: CardioField, dim: Boolean, container: Color, onChange: SetEdit, modifier: Modifier) {
    var text by remember(set.id, f) { mutableStateOf(cardioText(CardioFields.value(set, f))) }
    NumberField(
        value = text,
        onValueChange = { v ->
            text = v
            val parsed = if (v.isEmpty()) 0.0 else v.replace(',', '.').toDoubleOrNull()
            if (parsed != null) onChange(set) { CardioFields.with(it, f, parsed) }
        },
        unit = f.unit,
        decimal = f.decimal,
        dimmed = dim,
        container = container,
        modifier = modifier,
    )
}

@Composable
private fun WatchButton(running: Boolean, enabled: Boolean, container: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (running) Palette.Ivory else container,
        modifier = Modifier.size(60.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (running) t("Остановить и записать время") else t("Запустить секундомер"),
                tint = if (running) Palette.Ground else if (enabled) Palette.Ivory else Palette.TextHint,
            )
        }
    }
}
