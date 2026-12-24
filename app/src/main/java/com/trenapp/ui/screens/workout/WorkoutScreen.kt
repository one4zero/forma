package com.trenapp.ui.screens.workout

import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.draw.alpha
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
import androidx.compose.material.icons.rounded.NightsStay
import com.trenapp.domain.WorkoutLive
import androidx.compose.material.icons.rounded.NotificationsOff

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import com.trenapp.domain.Cooldown
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.TrackType
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.ActiveWorkout
import com.trenapp.data.repo.WorkoutExercise
import com.trenapp.domain.CardioField
import com.trenapp.domain.CardioFields
import com.trenapp.domain.Progression
import com.trenapp.domain.RestState
import com.trenapp.domain.StartingWeights
import com.trenapp.domain.StopwatchState
import com.trenapp.domain.Warmup
import com.trenapp.domain.WorkoutEstimate
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.ExerciseThumb
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.NumberField
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.formatTimer
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.plural
import com.trenapp.ui.screens.training.restLabel
import com.trenapp.ui.theme.Palette
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Правка подхода: что поменять в той строке, которая сейчас в базе. */
private typealias SetEdit = (set: WorkoutSetEntity, change: (WorkoutSetEntity) -> WorkoutSetEntity) -> Unit

private enum class FinishDialog { NONE, UNDONE, EMPTY, CANCEL }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    sessionId: Long,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onAddExercise: (Long) -> Unit,
    onFinished: (Long?) -> Unit,
    onOpenProgress: (String) -> Unit = {},
    onAddFood: (com.trenapp.data.model.MealType, Long) -> Unit,
) {
    val container = appContainer()
    val repo = container.workouts
    val timer = container.restTimer
    val workout by remember(sessionId) { repo.observe(sessionId) }.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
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

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle

    KeepScreenOn()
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
    LaunchedEffect(Unit) {
        if (!signalStatus.essentialOk && !container.profileStore.explainedSignals()) {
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

    /** Подход отмечен: записываем отдых перед ним и запускаем отдых после него. */
    fun markDone(we: WorkoutExercise, set: WorkoutSetEntity) {
        val current = w ?: return
        // Вес и повторы уже введены: клавиатура закрывала бы следующий подход и таймер.
        focus.clearFocus()
        // Отметили подход, не нажав «Стоп»: записываем, сколько прошло, и освобождаем секундомер.
        val sec = if (!set.isDone && timer.stopwatch.value?.setId == set.id) timer.stopStopwatch() else null
        scope.launch {
            if (sec != null) repo.editSet(set.id) { it.copy(durationSec = sec) }
            if (current.isPaused) {
                repo.resume(sessionId)
                timer.resume()
            }
            val done = repo.toggleDone(set)
            if (!done) {
                if (timer.state.value?.setId == set.id) timer.cancelRest()
                return@launch
            }
            timer.onNextSetDone(WorkoutEstimate.setMs(we.exercise.trackType, if (sec != null) set.copy(durationSec = sec) else set, we.repsMin))
            if (we.exercise.trackType == TrackType.CARDIO) {
                // Пульс за это кардио: по датчику сразу, из Health Connect — если часы уже выгрузили.
                val pulse = container.pulse
                container.appScope.launch { pulse.record(set.copy(isDone = true, completedAt = System.currentTimeMillis(), durationSec = sec ?: set.durationSec)) }
            }
            val left = current.exercises.flatMap { e -> e.sets.filter { !it.isDone && it.id != set.id }.map { e to it } }
            if (left.isEmpty() || we.exercise.trackType == TrackType.CARDIO) return@launch
            val next = left.firstOrNull { it.first.order == we.order } ?: left.first()
            // В программе ноль — это «без отдыха», а не «не задано».
            val pause = if (current.session.programDayId != null) we.restSec else profile.restTimerSec
            timer.start(pause, set.id, we.order, next.first.exercise.name)
        }
    }

    fun changeSet(set: WorkoutSetEntity, change: (WorkoutSetEntity) -> WorkoutSetEntity) {
        // Не в области экрана: последняя набранная цифра не пропадёт, если сразу выйти.
        container.appScope.launch { repo.editSet(set.id, change) }
    }

    fun startWatch(we: WorkoutExercise, set: WorkoutSetEntity) {
        val target = if (we.exercise.trackType == TrackType.CARDIO) set.durationSec else set.durationSec.takeIf { it > 0 } ?: we.repsMin
        timer.startStopwatch(set.id, target)
    }

    fun stopWatch(we: WorkoutExercise, set: WorkoutSetEntity) {
        val sec = timer.stopStopwatch() ?: return
        scope.launch {
            repo.editSet(set.id) { it.copy(durationSec = sec) }
            if (!set.isDone) markDone(we, set.copy(durationSec = sec))
        }
    }

    /** «Завершить упражнение», пока идёт секундомер: этот подход тоже сделан. */
    fun finishExercise(we: WorkoutExercise) {
        val running = we.sets.firstOrNull { !it.isDone && it.id == timer.stopwatch.value?.setId }
        val sec = if (running != null) timer.stopStopwatch() else null
        scope.launch {
            if (running != null && sec != null) {
                repo.editSet(running.id) { it.copy(durationSec = sec) }
                repo.toggleDone(running)
                if (we.exercise.trackType == TrackType.CARDIO) {
                    container.appScope.launch { container.pulse.record(running.copy(isDone = true, completedAt = System.currentTimeMillis(), durationSec = sec)) }
                }
            }
            repo.finishExercise(sessionId, we.order)
        }
    }

    // Все подходы отмечены (например, «Закончить упражнение» на последнем): отдых больше не нужен.
    val allDone = w != null && w.totalSets > 0 && w.doneSets == w.totalSets
    LaunchedEffect(allDone) {
        if (allDone) timer.cancelRest()
    }
    // Подход с запущенным секундомером убрали: секундомер останавливаем, иначе остальные не запустить.
    val setIds = w?.exercises?.flatMap { e -> e.sets.map { it.id } }
    LaunchedEffect(setIds, stopwatch?.setId) {
        val id = stopwatch?.setId ?: return@LaunchedEffect
        if (setIds != null && id !in setIds) timer.cancelStopwatch()
    }

    fun finishWorkout() {
        scope.launch {
            timer.skip()
            timer.clear()
            onFinished(repo.finish(sessionId))
        }
    }

    /** «Завершить тренировку»: если что-то не отмечено, сначала спрашиваем. */
    fun requestFinish() {
        val current = w ?: return
        dialog = when {
            current.doneSets == 0 -> FinishDialog.EMPTY
            current.doneSets < current.totalSets -> FinishDialog.UNDONE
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
            .navigationBarsPadding()
            .imePadding(),
    ) {
        val done = w?.exercises.orEmpty().filter { it.isFinished }
        val todo = w?.exercises.orEmpty().filter { !it.isFinished }
        // На экране крупно одно упражнение: выбранное, иначе начатое, иначе первое несделанное.
        val current = todo.firstOrNull { it.order == chosen } ?: todo.firstOrNull { it.doneSets > 0 } ?: todo.firstOrNull()

        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Свернуть тренировку", tint = Palette.Ivory)
            }
            Column(Modifier.weight(1f).padding(start = 2.dp)) {
                if (w != null) {
                    Text(
                        if (current != null) "Упражнение ${w.exercises.indexOf(current) + 1} из ${w.exercises.size}" else w.session.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusLine(w, wall)
                }
            }
            if (w != null && !w.isPaused) {
                QuietLink("Пауза", {
                    scope.launch {
                        repo.pause(sessionId)
                        timer.pause()
                    }
                }, color = Palette.Ivory)
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Ещё", tint = Palette.Ivory)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Palette.CardHigh) {
                    if (w?.session?.warmupDone == true) {
                        DropdownMenuItem(
                            text = { Text("Разминка не сделана") },
                            onClick = { menu = false; scope.launch { repo.setWarmupDone(sessionId, false) } },
                        )
                    }
                    if (w?.session?.cooldownDone == true) {
                        DropdownMenuItem(
                            text = { Text("Заминка не сделана") },
                            onClick = { menu = false; scope.launch { repo.setCooldownDone(sessionId, false) } },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Отменить тренировку", color = Palette.Danger) },
                        onClick = { menu = false; dialog = FinishDialog.CANCEL },
                    )
                }
            }
        }
        if (w == null) return@Column

        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val firstForMuscles = remember(w.exercises.map { it.exercise.id }) { firstCompoundForMuscles(w.exercises) }
        val warmupOnTop = !w.session.warmupDone && w.doneSets == 0
        val signals = !signalStatus.essentialOk && !signalRowHidden
        val above = listOf(w.allFinished, signals, w.session.fasting, warmupOnTop).count { it }
        // Перешли к другому упражнению: его начало должно быть на экране.
        var shownOrder by rememberSaveable { mutableStateOf<Int?>(null) }
        LaunchedEffect(current?.order, w.allFinished) {
            val before = shownOrder
            shownOrder = current?.order
            if (before != null && before != current?.order) listState.animateScrollToItem(if (current == null) 0 else above)
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(start = PagePad, end = PagePad, top = 10.dp, bottom = 24.dp),
        ) {
            if (w.allFinished) {
                item(key = "all_done") { AllDoneCard(w.session.cooldownDone, { requestFinish() }, Modifier.animateItem()) }
            }
            if (signals) {
                item(key = "signals") {
                    SignalWarning(
                        notifications = signalStatus.notifications,
                        onSetup = { signalSetup = true },
                        onHide = { signalRowHidden = true },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (w.session.fasting) {
                item(key = "fasting") {
                    Text(
                        "Тренировка в пост: веса держим, 2–3 повтора в запасе, кардио спокойное. Голова кружится — остановитесь.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.animateItem().padding(bottom = 12.dp),
                    )
                }
            }
            if (warmupOnTop) {
                // Ключ свой: с общим список после первого подхода прокручивался вниз вслед за переехавшей разминкой.
                item(key = "warmup-top") {
                    WarmupCard({ scope.launch { repo.setWarmupDone(sessionId, true) } }, Modifier.animateItem(), line = false)
                }
            }
            if (current != null) {
                item(key = "e${current.order}") {
                    val workWeight = current.sets.maxOfOrNull { it.weight } ?: 0.0
                    val ramp = if (current.doneSets == 0 && workWeight > 0) {
                        Warmup.ramp(current.exercise, workWeight, firstForMuscles.contains(current.order)).takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                    ExerciseBlock(
                        we = current,
                        hint = hints[current.order],
                        ramp = ramp?.let { Warmup.describe(it) },
                        stopwatch = stopwatch,
                        tick = if (stopwatch != null && current.sets.any { it.id == stopwatch?.setId }) tick else 0L,
                        onChange = ::changeSet,
                        onToggle = { set -> markDone(current, set) },
                        onAddSet = { scope.launch { repo.addSet(sessionId, current) } },
                        onRemoveLastSet = { current.sets.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                        onTechnique = { onOpenExercise(current.exercise.id) },
                        onProgress = { onOpenProgress(current.exercise.id) },
                        onRemoveExercise = { scope.launch { repo.removeExercise(sessionId, current.order) } },
                        onFinishExercise = { finishExercise(current) },
                        onEffort = { eff -> scope.launch { repo.setEffort(sessionId, current.order, eff) } },
                        onCollapse = null,
                        onStartWatch = { set -> startWatch(current, set) },
                        onStopWatch = { set -> stopWatch(current, set) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            val later = todo.filter { it.order != current?.order }
            if (later.isNotEmpty()) {
                item(key = "todo_title") { GroupTitle("Дальше", Modifier.animateItem()) }
                items(later, key = { "e${it.order}" }) { we ->
                    LaterRow(we, { chosen = we.order }, Modifier.animateItem())
                }
            }
            if (done.isNotEmpty()) {
                item(key = "done_title") { GroupTitle("Сделано", Modifier.animateItem()) }
                items(done, key = { "e${it.order}" }) { we ->
                    if (we.order in opened) {
                        ExerciseBlock(
                            we = we,
                            hint = null,
                            ramp = null,
                            stopwatch = stopwatch,
                            tick = if (stopwatch != null && we.sets.any { it.id == stopwatch?.setId }) tick else 0L,
                            onChange = ::changeSet,
                            onToggle = { set -> markDone(we, set) },
                            onAddSet = { scope.launch { repo.addSet(sessionId, we) } },
                            onRemoveLastSet = { we.sets.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                            onTechnique = { onOpenExercise(we.exercise.id) },
                            onProgress = { onOpenProgress(we.exercise.id) },
                            onRemoveExercise = { scope.launch { repo.removeExercise(sessionId, we.order) } },
                            onFinishExercise = null,
                            onEffort = null,
                            onCollapse = { opened = opened - we.order },
                            onStartWatch = { set -> startWatch(we, set) },
                            onStopWatch = { set -> stopWatch(we, set) },
                            modifier = Modifier.animateItem(),
                        )
                    } else {
                        DoneRow(
                            we,
                            onClick = { opened = opened + we.order },
                            onEffort = { eff -> scope.launch { repo.setEffort(sessionId, we.order, eff) } },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
            item(key = "add") {
                Column(Modifier.animateItem()) {
                    if (w.exercises.isEmpty()) {
                        // Свободная тренировка только началась: кроме этой кнопки здесь пока делать нечего.
                        PillButton("Добавить упражнение", { onAddExercise(sessionId) }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp))
                    } else {
                        Hairline()
                        ListRow("Добавить упражнение", onClick = { onAddExercise(sessionId) })
                    }
                }
            }
            if (!w.session.warmupDone && !warmupOnTop) {
                item(key = "warmup") { WarmupCard({ scope.launch { repo.setWarmupDone(sessionId, true) } }, Modifier.animateItem()) }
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
                    TonalButton("Завершить тренировку", { requestFinish() }, Modifier.fillMaxWidth().animateItem().padding(top = 18.dp))
                }
            }
        }

        // Отдых стоит полосой под списком: подходов он не закрывает. Пока открыта клавиатура, место нужнее полям.
        val r = rest
        when {
            w.isPaused -> PauseBar(
                pausedMs = wall - (w.session.pausedAt ?: wall),
                onResume = {
                    scope.launch {
                        repo.resume(sessionId)
                        timer.resume()
                    }
                },
            )
            r != null && !WindowInsets.isImeVisible -> RestStrip(r, tick, { timer.add(-15) }, { timer.add(15) }, { timer.skip() })
        }
    }

    when (dialog) {
        FinishDialog.UNDONE -> {
            val left = (w?.totalSets ?: 0) - (w?.doneSets ?: 0)
            ConfirmDialog(
                title = "Завершить тренировку?",
                text = "Неотмеченные подходы ($left) не сохранятся. Сделанные останутся в истории.",
                confirm = "Завершить",
                onConfirm = {
                    dialog = FinishDialog.NONE
                    finishWorkout()
                },
                onDismiss = { dialog = FinishDialog.NONE },
                dismiss = "Продолжить",
            )
        }
        FinishDialog.EMPTY -> ConfirmDialog(
            title = "Ни один подход не отмечен",
            text = "Отмечайте сделанные подходы зелёной кнопкой. Если выйти сейчас, тренировка не сохранится.",
            confirm = "Выйти без сохранения",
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
            dismiss = "Вернуться",
        )
        FinishDialog.CANCEL -> ConfirmDialog(
            title = "Отменить тренировку?",
            text = "Тренировка и все отмеченные подходы удалятся.",
            confirm = "Удалить тренировку",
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
            dismiss = "Не отменять",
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

@Composable
private fun KeepScreenOn() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/** Короткая строка над списком: сигнал об отдыхе может не прийти. Не закрывает подходы. */
@Composable
private fun SignalWarning(notifications: Boolean, onSetup: () -> Unit, onHide: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            if (notifications) "Сигнал об отдыхе может опоздать при погашенном экране." else "Уведомления выключены: сигнал об отдыхе не придёт в фоне.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Fat,
        )
        Row(Modifier.offset(x = (-6).dp)) {
            QuietLink("Настроить", onSetup, color = Palette.Ivory)
            QuietLink("Скрыть", onHide, color = Palette.TextHint)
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
    Column(modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        FitTitle("Все упражнения сделаны", MaterialTheme.typography.displaySmall, Modifier.fillMaxWidth(), maxLines = 2)
        Spacer(Modifier.height(4.dp))
        Text(
            "Завершите тренировку, чтобы она попала в историю и прогресс." +
                if (cooldownDone) "" else " Заминка будет и на следующем экране.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(18.dp))
        PillButton(
            "Завершить тренировку",
            onFinish,
            Modifier.fillMaxWidth().graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            },
        )
    }
}

private fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "$h:${"%02d".format(m)}:${"%02d".format(sec)}" else "$m:${"%02d".format(sec)}"
}

/** «12:40, осталось около 48 мин»: сколько идёт тренировка и сколько примерно ещё. */
@Composable
private fun StatusLine(w: ActiveWorkout, wall: Long) {
    val active = w.activeMs(wall)
    val stopwatch by appContainer().restTimer.stopwatch.collectAsStateWithLifecycle()
    val lastDone = w.exercises.flatMap { it.sets }.mapNotNull { if (it.isDone) it.completedAt else null }.maxOrNull()
    val since = if (lastDone != null) wall - lastDone else active
    val left = WorkoutEstimate.remainingMs(w.exercises, active, since, stopwatch?.setId)
    val leftMin = ((left + 59_999) / 60_000).toInt()
    Text(
        clock(active) + when {
            w.isPaused -> ", пауза"
            w.exercises.isEmpty() -> ""
            w.totalSets > 0 && w.doneSets == w.totalSets -> ", всё сделано"
            else -> ", осталось ≈ $leftMin мин"
        },
        style = MaterialTheme.typography.bodySmall.tabular(),
        color = Palette.TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = modifier.padding(top = 26.dp, bottom = 10.dp))
}

@Composable
private fun WarmupCard(onDone: () -> Unit, modifier: Modifier = Modifier, line: Boolean = true) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SoftCard(modifier.animateContentSize(), padding = PaddingValues(bottom = if (line) 0.dp else 10.dp), line = line) {
        StepHeader("Разминка", "10–12 минут, без усталости", expanded, { expanded = !expanded }, onDone)
        if (expanded) {
            Warmup.general.forEachIndexed { i, step ->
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
private fun LaterRow(we: WorkoutExercise, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().wideClick(label = "Перейти к упражнению", onClick = onClick).padding(vertical = 8.dp).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(appContainer().exerciseImages.frames(we.exercise.id))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(we.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (we.doneSets > 0) "сделано ${we.doneSets} из ${we.sets.size}" else planText(we).substringBefore(","),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
        }
    }
}

/**
 * Сделанное упражнение одной строкой; по нажатию раскрывается, чтобы поправить подходы.
 * Справа — «как прошло» лицами.
 */
@Composable
private fun DoneRow(we: WorkoutExercise, onClick: () -> Unit, onEffort: (Effort?) -> Unit, modifier: Modifier = Modifier) {
    val effort = effortOf(we)
    val rated = we.exercise.trackType != TrackType.CARDIO
    Column(modifier) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().wideClick(label = "Раскрыть подходы", onClick = onClick).padding(vertical = 8.dp).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(appContainer().exerciseImages.frames(we.exercise.id), Modifier.alpha(0.55f))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(we.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(summary(we), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // От ответа зависит, сколько прибавить в следующий раз.
            if (rated) EffortFaces(effort, onEffort, Modifier.padding(start = 4.dp))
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
                                !expanded -> "Как прошло: ${e.title.lowercase()}. Изменить"
                                selected -> "${e.title}, выбрано"
                                else -> "Как прошло: ${e.title.lowercase()}"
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

private fun summary(we: WorkoutExercise): String {
    val sets = we.sets.filter { it.isDone }
    return when (we.exercise.trackType) {
        TrackType.CARDIO -> sets.joinToString(", ") {
            val params = CardioFields.describe(it, CardioFields.of(we.exercise.id))
            "${(it.durationSec + 30) / 60} мин" + if (params.isNotEmpty()) ", $params" else ""
        }
        TrackType.TIME -> sets.joinToString(", ") { "${it.durationSec} сек" }
        TrackType.BODYWEIGHT_REPS -> Progression.describe(sets, bodyweight = true)
        TrackType.WEIGHT_REPS -> Progression.describe(sets, bodyweight = false)
    }
}

private fun planText(we: WorkoutExercise): String = when (we.exercise.trackType) {
    TrackType.CARDIO -> "${we.repsMin}–${we.repsMax} минут"
    TrackType.TIME -> "${we.sets.size} × ${we.repsMin}–${we.repsMax} секунд"
    else -> "${we.sets.size} × ${we.repsMin}–${we.repsMax}" + if (we.restSec > 0) ", отдых ${restLabel(we.restSec)}" else ""
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseBlock(
    we: WorkoutExercise,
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
    /** null — упражнение уже завершено. */
    onFinishExercise: (() -> Unit)?,
    /** null — оценка стоит в строке сделанного упражнения. */
    onEffort: ((Effort?) -> Unit)?,
    onCollapse: (() -> Unit)?,
    onStartWatch: (WorkoutSetEntity) -> Unit,
    onStopWatch: (WorkoutSetEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = appContainer()
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmRemoveSet by remember { mutableStateOf(false) }
    // Подход, который открыли сами; null — первый несделанный.
    var picked by rememberSaveable(we.order) { mutableStateOf<Long?>(null) }
    val active = we.sets.firstOrNull { it.id == picked } ?: we.sets.firstOrNull { !it.isDone }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    Column(modifier.fillMaxWidth()) {
        if (onCollapse != null) Hairline()
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FitTitle(
                we.exercise.name,
                if (onCollapse == null) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
                Modifier.weight(1f),
            )
            Spacer(Modifier.width(14.dp))
            ExerciseDrawing(
                container.exerciseImages.frames(we.exercise.id),
                Modifier
                    .size(if (onCollapse == null) DpSize(156.dp, 172.dp) else DpSize(96.dp, 84.dp))
                    .clip(ControlShape)
                    .clickable(role = Role.Button, onClick = onTechnique)
                    .semantics { contentDescription = "Техника упражнения" },
                large = true,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(planText(we), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.weight(1f))
            if (onCollapse != null) QuietLink("Свернуть", onCollapse)
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "Действия с упражнением", tint = Palette.TextSecondary)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Palette.CardHigh) {
                    DropdownMenuItem(text = { Text("Техника выполнения") }, onClick = { menu = false; onTechnique() })
                    DropdownMenuItem(text = { Text("Прогресс упражнения") }, onClick = { menu = false; onProgress() })
                    if (we.sets.size > 1) {
                        DropdownMenuItem(text = { Text("Убрать последний подход") }, onClick = {
                            menu = false
                            if (we.sets.last().isDone) confirmRemoveSet = true else onRemoveLastSet()
                        })
                    }
                    DropdownMenuItem(text = { Text("Убрать упражнение") }, onClick = { menu = false; confirmRemove = true })
                }
            }
        }
        if (confirmRemoveSet) {
            ConfirmDialog(
                title = "Убрать последний подход?",
                text = "Он уже отмечен: результат удалится из тренировки.",
                confirm = "Убрать",
                destructive = true,
                onConfirm = {
                    confirmRemoveSet = false
                    onRemoveLastSet()
                },
                onDismiss = { confirmRemoveSet = false },
            )
        }
        if (confirmRemove) {
            ConfirmDialog(
                title = "Убрать упражнение?",
                text = if (we.doneSets > 0) {
                    "«${we.exercise.name}» удалится из этой тренировки вместе с ${we.doneSets} ${com.trenapp.domain.ruPlural(we.doneSets, "отмеченным подходом", "отмеченными подходами", "отмеченными подходами")}."
                } else {
                    "«${we.exercise.name}» пропадёт из этой тренировки. Программа не изменится."
                },
                confirm = "Убрать",
                destructive = true,
                onConfirm = {
                    confirmRemove = false
                    onRemoveExercise()
                },
                onDismiss = { confirmRemove = false },
            )
        }
        if (!hint.isNullOrBlank()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
        if (ramp != null) {
            Text(
                "Подводящие подходы: $ramp",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        we.sets.forEachIndexed { i, set ->
            Hairline()
            if (set.id == active?.id) {
                ActiveSet(
                    number = i + 1,
                    set = set,
                    exerciseId = we.exercise.id,
                    track = we.exercise.trackType,
                    perHand = StartingWeights.perHand(we.exercise),
                    target = we.repsMin,
                    watch = stopwatch?.takeIf { it.setId == set.id },
                    watchBusy = stopwatch != null && stopwatch.setId != set.id,
                    tick = tick,
                    onChange = onChange,
                    onStartWatch = onStartWatch,
                    onStopWatch = onStopWatch,
                )
            } else {
                SetLine(i + 1, we, set, onOpen = { picked = set.id }, onUndo = { onToggle(set) })
            }
        }
        if (we.isComplete && active == null) {
            Hairline()
            if (onEffort != null && we.exercise.trackType != TrackType.CARDIO) {
                // Спрашиваем сразу, пока упражнение на экране: от ответа зависит прибавка в следующий раз.
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Как прошло", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    EffortFaces(effortOf(we), onEffort)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        when {
            active != null && active.isDone -> TonalButton("Готово", { focus.clearFocus(); picked = null }, Modifier.fillMaxWidth())
            active != null -> PillButton(
                if (we.sets.size == 1) "Сделано" else "Подход ${we.sets.indexOf(active) + 1} сделан",
                { onToggle(active); picked = null },
                Modifier.fillMaxWidth(),
            )
            // Подходы отмечены: главное теперь — завершить упражнение, ещё один подход рядом.
            onFinishExercise != null -> Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Завершить упражнение", onFinishExercise, Modifier.weight(1f).fillMaxHeight())
                TonalButton("Ещё подход", onAddSet, Modifier.heightIn(min = 58.dp).fillMaxHeight(), compact = true)
            }
        }
        if (active != null || onFinishExercise == null) {
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                QuietLink("Ещё подход", onAddSet, Modifier.offset(x = (-6).dp))
                if (onFinishExercise != null && we.doneSets > 0) QuietLink("Завершить упражнение", onFinishExercise, Modifier.offset(x = 6.dp))
            }
        }
    }
}

/** «24 кг × 9», «12 раз», «45 сек», «20 мин, 6 км/ч». Повторов ещё нет — показан план. */
private fun setText(we: WorkoutExercise, set: WorkoutSetEntity): String {
    val plan = if (we.repsMin == we.repsMax) "${we.repsMin}" else "${we.repsMin}–${we.repsMax}"
    val reps = if (set.reps > 0) "${set.reps}" else plan
    return when (we.exercise.trackType) {
        TrackType.WEIGHT_REPS -> if (set.weight > 0) "${formatKg(set.weight)} кг × $reps" else "$reps раз"
        TrackType.BODYWEIGHT_REPS -> if (set.weight > 0) "+${formatKg(set.weight)} кг × $reps" else "$reps раз"
        TrackType.TIME -> if (set.durationSec > 0) "${set.durationSec} сек" else "$plan сек"
        TrackType.CARDIO -> {
            val params = CardioFields.describe(set, CardioFields.of(we.exercise.id))
            (if (set.durationSec > 0) "${(set.durationSec + 30) / 60} мин" else "$plan мин") + if (params.isNotEmpty()) ", $params" else ""
        }
    }
}

/** Подход строкой: сделанный или следующий. Нажатие открывает его для правки, отметка справа снимается. */
@Composable
private fun SetLine(number: Int, we: WorkoutExercise, set: WorkoutSetEntity, onOpen: () -> Unit, onUndo: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).wideClick(label = "Изменить подход", onClick = onOpen).heightIn(min = 56.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$number", style = MaterialTheme.typography.titleLarge.tabular(), color = Palette.TextHint, modifier = Modifier.width(36.dp))
            Column {
                Text(setText(we, set), style = MaterialTheme.typography.titleLarge.tabular(), color = if (set.isDone) Palette.TextSecondary else Palette.TextHint)
                val notes = listOfNotNull(
                    if (set.isDone && set.restSec > 0) "отдых ${restLabel(set.restSec)}" else null,
                    if (set.isDone && set.hrAvg != null && set.hrMax != null) "пульс средний ${set.hrAvg}, максимальный ${set.hrMax}" else null,
                )
                if (notes.isNotEmpty()) Text(notes.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
        }
        if (set.isDone) SetCheck(done = true, number = number, onClick = onUndo, modifier = Modifier.offset(x = 8.dp))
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
    perHand: Boolean,
    target: Int,
    watch: StopwatchState?,
    watchBusy: Boolean,
    tick: Long,
    onChange: SetEdit,
    onStartWatch: (WorkoutSetEntity) -> Unit,
    onStopWatch: (WorkoutSetEntity) -> Unit,
) {
    // Пульс с датчика вживую — только у кардио.
    val bpm = if (track == TrackType.CARDIO) appContainer().heartRate.bpm.collectAsStateWithLifecycle().value else null
    var weight by remember(set.id) { mutableStateOf(weightText(set.weight)) }
    var weightFocused by remember { mutableStateOf(false) }
    // Вес мог поменяться из соседнего подхода: поле, которое сейчас не редактируют, догоняет базу.
    LaunchedEffect(set.weight) {
        if (!weightFocused) weight = weightText(set.weight)
    }
    var reps by remember(set.id) { mutableStateOf(if (set.reps > 0) set.reps.toString() else "") }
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

    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$number", style = MaterialTheme.typography.titleLarge.tabular(), color = Palette.Ivory, modifier = Modifier.width(28.dp))
            when (track) {
                TrackType.WEIGHT_REPS, TrackType.BODYWEIGHT_REPS -> {
                    NumberField(
                        value = weight,
                        onValueChange = { v ->
                            weight = v
                            val parsed = if (v.isEmpty()) 0.0 else v.replace(',', '.').toDoubleOrNull()
                            if (parsed != null) onChange(set) { it.copy(weight = parsed) }
                        },
                        unit = when {
                            track == TrackType.BODYWEIGHT_REPS -> "доп. кг"
                            perHand -> "кг, 1 гантель"
                            else -> "кг"
                        },
                        decimal = true,
                        big = true,
                        modifier = Modifier.weight(1.15f).onFocusChanged { weightFocused = it.hasFocus },
                    )
                    Text("×", style = MaterialTheme.typography.headlineMedium, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 18.dp))
                    NumberField(
                        value = reps,
                        onValueChange = { v ->
                            reps = v.take(3)
                            val n = reps.toIntOrNull() ?: 0
                            onChange(set) { it.copy(reps = n) }
                        },
                        unit = "повторов",
                        big = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                TrackType.TIME, TrackType.CARDIO -> {
                    if (watch != null) {
                        val elapsed = watch.elapsedMs(tick)
                        val goal = watch.targetSec
                        Box(
                            Modifier.weight(1f).heightIn(min = 72.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(clock(elapsed), style = MaterialTheme.typography.displaySmall.capped().tabular(), color = Palette.Ivory)
                                Text(
                                    listOfNotNull(
                                        when {
                                            watch.paused -> "пауза"
                                            goal > 0 && elapsed >= goal * 1000L -> "цель выполнена"
                                            goal > 0 -> "цель ${clock(goal * 1000L)}"
                                            else -> "идёт"
                                        },
                                        bpm?.let { "пульс $it" },
                                    ).joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.TextHint,
                                )
                            }
                        }
                    } else if (track == TrackType.TIME) {
                        NumberField(
                            value = seconds,
                            onValueChange = { v ->
                                seconds = v.take(4)
                                val n = seconds.toIntOrNull() ?: 0
                                onChange(set) { it.copy(durationSec = n) }
                            },
                            unit = "секунд",
                            big = true,
                            modifier = Modifier.weight(1f).onFocusChanged { timeFocused = it.hasFocus },
                        )
                    } else {
                        NumberField(
                            value = minutes,
                            onValueChange = { v ->
                                minutes = v.take(3)
                                val n = (minutes.toIntOrNull() ?: 0) * 60
                                onChange(set) { it.copy(durationSec = n) }
                            },
                            unit = "минут",
                            big = true,
                            modifier = Modifier.weight(1f).onFocusChanged { timeFocused = it.hasFocus },
                        )
                    }
                    WatchButton(
                        running = watch != null,
                        enabled = watch != null || !watchBusy,
                        onClick = { if (watch != null) onStopWatch(set) else onStartWatch(set.copy(durationSec = if (track == TrackType.TIME && set.durationSec <= 0) target else set.durationSec)) },
                    )
                }
            }
        }
        if (track == TrackType.CARDIO) {
            Row(
                Modifier.padding(start = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CardioFields.of(exerciseId).forEach { f ->
                    CardioInput(set, f, dim, onChange, Modifier.weight(1f))
                }
            }
        }
    }
}

private fun secondsText(set: WorkoutSetEntity) = if (set.durationSec > 0) set.durationSec.toString() else ""

private fun minutesText(set: WorkoutSetEntity) = if (set.durationSec > 0) ((set.durationSec + 30) / 60).toString() else ""

/**
 * Отметка подхода: пустое кольцо, по нажатию заливается и в нём проступает галочка.
 * Кольцо небольшое, а нажимать можно по всему квадрату 44 dp.
 */
@Composable
private fun SetCheck(done: Boolean, number: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fill by androidx.compose.animation.animateColorAsState(
        if (done) Palette.Ivory else Palette.Ivory.copy(alpha = 0f),
        androidx.compose.animation.core.tween(160),
        label = "setFill",
    )
    val ring by androidx.compose.animation.animateColorAsState(
        if (done) Palette.Ivory else Palette.TextHint,
        androidx.compose.animation.core.tween(160),
        label = "setRing",
    )
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = "Подход $number сделан" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(26.dp).border(1.5.dp, ring, CircleShape).background(fill, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = done,
                enter = androidx.compose.animation.scaleIn(initialScale = 0.5f) + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.fadeOut(),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.Ground, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CardioInput(set: WorkoutSetEntity, f: CardioField, dim: Boolean, onChange: SetEdit, modifier: Modifier) {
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
        modifier = modifier,
    )
}

@Composable
private fun WatchButton(running: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (running) Palette.Ivory else Palette.CardHigh,
        modifier = Modifier.size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (running) "Остановить и записать время" else "Запустить секундомер",
                tint = if (running) Palette.Ground else if (enabled) Palette.Ivory else Palette.TextHint,
            )
        }
    }
}

/**
 * Отдых полосой под списком: крупно время, рядом −15, +15 и «Пропустить». Черта сверху укорачивается вместе
 * со временем. Когда отдых закончился, показываем, сколько прошло сверх.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestStrip(state: RestState, tick: Long, onMinus: () -> Unit, onPlus: () -> Unit, onSkip: () -> Unit) {
    val remaining = state.frozenLeftMs ?: (state.endsAt - tick)
    val over = remaining <= 0
    Column(Modifier.fillMaxWidth().background(Palette.Ground)) {
        Meter(if (over) 0f else remaining / state.totalMs.toFloat(), Palette.Ivory, height = 2.dp)
        Row(Modifier.padding(start = PagePad, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (over) "+${formatTimer(-remaining)}" else formatTimer(remaining),
                style = Figure.large.capped().tabular(),
                color = if (over) Palette.TextSecondary else Palette.Ivory,
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (over) "отдых закончился" else "отдых",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                FlowRow {
                    if (!over) QuietLink("−15", onMinus, Modifier.semantics { contentDescription = "Убавить 15 секунд" }, color = Palette.Ivory)
                    QuietLink("+15", onPlus, Modifier.semantics { contentDescription = "Добавить 15 секунд" }, color = Palette.Ivory)
                    QuietLink(if (over) "Скрыть" else "Пропустить", onSkip, color = Palette.Ivory)
                }
            }
        }
    }
}

/** Пауза стоит на месте отдыха; время паузы в длительность тренировки не входит. */
@Composable
private fun PauseBar(pausedMs: Long, onResume: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Palette.Ground)) {
        Hairline()
        Row(Modifier.padding(start = PagePad, end = PagePad, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("пауза", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                Text(clock(pausedMs), style = Figure.medium.capped().tabular(), color = Palette.Ivory, maxLines = 1)
            }
            PillButton("Продолжить", onResume)
        }
    }
}
