package com.trenapp.ui.screens.workout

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
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Свернуть тренировку", tint = Palette.Ivory)
            }
            Text(
                w?.session?.title.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            if (w != null) {
                IconButton(onClick = {
                    scope.launch {
                        if (w.isPaused) {
                            repo.resume(sessionId)
                            timer.resume()
                        } else {
                            repo.pause(sessionId)
                            timer.pause()
                        }
                    }
                }) {
                    Icon(
                        if (w.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (w.isPaused) "Продолжить тренировку" else "Пауза",
                        tint = Palette.Ivory,
                    )
                }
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

        StatusPanel(w, wall, Modifier.padding(horizontal = 16.dp))

        val done = w.exercises.filter { it.isFinished }
        val todo = w.exercises.filter { !it.isFinished }
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        // Последнее упражнение завершено: показываем, что осталось завершить тренировку.
        LaunchedEffect(w.allFinished) { if (w.allFinished) listState.animateScrollToItem(0) }
        val firstForMuscles = remember(w.exercises.map { it.exercise.id }) { firstCompoundForMuscles(w.exercises) }

        val r = rest
        // Отдых показываем плавающей кнопкой с обратным отсчётом, чтобы не закрывать подходы.
        // По нажатию она раскрывается в панель с −15, +15 и «Дальше»; новый отдых снова свёрнут.
        // Пока открыта клавиатура, кнопка не закрывает поле, в которое вводят вес.
        val keyboardOpen = WindowInsets.isImeVisible
        val resting = r != null && !w.isPaused
        var restOpen by rememberSaveable(r?.setId) { mutableStateOf(false) }
        var restBarPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        // Снизу запас под кнопку или раскрытую панель отдыха, чтобы конец списка можно было прокрутить выше неё.
        val listBottom = when {
            !resting -> 20.dp
            restOpen -> with(androidx.compose.ui.platform.LocalDensity.current) { restBarPx.toDp() } + 24.dp
            else -> 96.dp
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = listBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (w.allFinished) {
                    item(key = "all_done") { AllDoneCard(w.session.cooldownDone, { requestFinish() }, Modifier.animateItem()) }
                }
                if (!signalStatus.essentialOk && !signalRowHidden) {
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
                        Row(
                            Modifier.animateItem().fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Тренировка в пост: веса держим, 2–3 повтора в запасе, кардио спокойное. Голова кружится — остановитесь.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextSecondary,
                            )
                        }
                    }
                }
                item(key = "warmup") {
                    WarmupCard(
                        done = w.session.warmupDone,
                        startExpanded = w.doneSets == 0,
                        onDone = { scope.launch { repo.setWarmupDone(sessionId, !w.session.warmupDone) } },
                        modifier = Modifier.animateItem(),
                    )
                }
                if (done.isNotEmpty()) {
                    item(key = "done_title") {
                        GroupTitle("Сделано: ${exercisesCount(done.size)}", Modifier.animateItem())
                    }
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
                if (todo.isNotEmpty()) {
                    item(key = "todo_title") {
                        GroupTitle(
                            if (done.isEmpty()) "Упражнения: ${todo.size}" else "Осталось: ${exercisesCount(todo.size)}",
                            Modifier.animateItem(),
                        )
                    }
                }
                items(todo, key = { "e${it.order}" }) { we ->
                    val workWeight = we.sets.maxOfOrNull { it.weight } ?: 0.0
                    val ramp = if (we.doneSets == 0 && workWeight > 0) {
                        Warmup.ramp(we.exercise, workWeight, firstForMuscles.contains(we.order)).takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                    ExerciseBlock(
                        we = we,
                        hint = hints[we.order],
                        ramp = ramp?.let { Warmup.describe(it) },
                        stopwatch = stopwatch,
                        tick = if (stopwatch != null && we.sets.any { it.id == stopwatch?.setId }) tick else 0L,
                        onChange = ::changeSet,
                        onToggle = { set -> markDone(we, set) },
                        onAddSet = { scope.launch { repo.addSet(sessionId, we) } },
                        onRemoveLastSet = { we.sets.lastOrNull()?.let { s -> scope.launch { repo.removeSet(s.id) } } },
                        onTechnique = { onOpenExercise(we.exercise.id) },
                        onProgress = { onOpenProgress(we.exercise.id) },
                        onRemoveExercise = { scope.launch { repo.removeExercise(sessionId, we.order) } },
                        onFinishExercise = { finishExercise(we) },
                        onCollapse = null,
                        onStartWatch = { set -> startWatch(we, set) },
                        onStopWatch = { set -> stopWatch(we, set) },
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "add") {
                    TonalButton("Добавить упражнение", { onAddExercise(sessionId) }, Modifier.fillMaxWidth().animateItem(), icon = Icons.Rounded.Add)
                }
                item(key = "cooldown") {
                    CooldownCard(
                        load = Cooldown.load(
                            w.exercises.map { we ->
                                Triple(we.exercise.primary, we.exercise.secondary, if (w.doneSets > 0) we.doneSets else we.sets.size)
                            },
                        ),
                        done = w.session.cooldownDone,
                        expandWhen = allDone,
                        onDone = { scope.launch { repo.setCooldownDone(sessionId, true) } },
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "supplements") {
                    // Пока не сделан ни один подход, приём скорее всего «до тренировки».
                    WorkoutSupplementsCard(
                        session = w.session,
                        defaultTiming = if (w.doneSets > 0) com.trenapp.domain.IntakeTiming.DURING else com.trenapp.domain.IntakeTiming.BEFORE,
                        onOther = onAddFood,
                    )
                }
                // В самом конце списка, а не поверх него: до конца тренировки кнопка не мешает.
                // Когда завершены все упражнения, её заменяет карточка наверху.
                if (!w.allFinished) {
                    item(key = "finish") {
                        Box(Modifier.fillMaxWidth().animateItem().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                            TonalButton("Завершить тренировку", { requestFinish() }, icon = Icons.Rounded.DoneAll, compact = true)
                        }
                    }
                }
            }

            if (resting && r != null) {
                if (restOpen) {
                    val restOf = w.exercises.firstOrNull { it.order == r.exerciseOrder }
                    RestBar(
                        state = r,
                        tick = tick,
                        canFinishExercise = restOf != null && !restOf.isFinished && restOf.doneSets > 0,
                        exerciseName = restOf?.exercise?.name,
                        next = nextUp(w, r),
                        onMinus = { timer.add(-15) },
                        onPlus = { timer.add(15) },
                        onSkip = { timer.skip() },
                        onFinishExercise = { scope.launch { repo.finishExercise(sessionId, r.exerciseOrder) } },
                        onCollapse = { restOpen = false },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .onSizeChanged { restBarPx = it.height },
                    )
                } else if (!keyboardOpen) {
                    RestFab(
                        state = r,
                        tick = tick,
                        onClick = { restOpen = true },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                    )
                }
            }
        }

        if (w.isPaused) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                PauseBar(
                    pausedMs = wall - (w.session.pausedAt ?: wall),
                    onResume = {
                        scope.launch {
                            repo.resume(sessionId)
                            timer.resume()
                        }
                    },
                )
            }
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
            text = "Отмечайте сделанные подходы кружком справа. Если выйти сейчас, тренировка не сохранится.",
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

/** «Дальше: Жим лёжа, подход 3 из 4». */
private fun nextUp(w: ActiveWorkout, r: RestState): String? {
    val same = w.exercises.firstOrNull { it.order == r.exerciseOrder }
    val target = same?.takeIf { !it.isComplete } ?: w.exercises.firstOrNull { !it.isComplete } ?: return null
    val idx = target.sets.indexOfFirst { !it.isDone }
    if (idx < 0) return null
    return "Дальше: ${target.exercise.name}, подход ${idx + 1} из ${target.sets.size}"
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
    Surface(color = Palette.Card, shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = Palette.Fat, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (notifications) "Сигнал об отдыхе может опоздать при погашенном экране" else "Уведомления выключены: сигнал об отдыхе не придёт в фоне",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSetup) { Text("Настроить", style = MaterialTheme.typography.labelLarge, color = Palette.Ivory) }
            TextButton(onClick = onHide) { Text("Скрыть", style = MaterialTheme.typography.labelLarge, color = Palette.TextHint) }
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
    SoftCard(modifier) {
        Text("Все упражнения сделаны", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Завершите тренировку, чтобы она попала в историю и прогресс." +
                if (cooldownDone) "" else " Заминка будет и на следующем экране.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        PillButton(
            "Завершить тренировку",
            onFinish,
            Modifier.fillMaxWidth().graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            },
            icon = Icons.Rounded.DoneAll,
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

@Composable
private fun StatusPanel(w: ActiveWorkout, wall: Long, modifier: Modifier = Modifier) {
    val active = w.activeMs(wall)
    val stopwatch by appContainer().restTimer.stopwatch.collectAsStateWithLifecycle()
    val lastDone = w.exercises.flatMap { it.sets }.mapNotNull { if (it.isDone) it.completedAt else null }.maxOrNull()
    val since = if (lastDone != null) wall - lastDone else active
    val left = WorkoutEstimate.remainingMs(w.exercises, active, since, stopwatch?.setId)
    val leftMin = ((left + 59_999) / 60_000).toInt()
    Surface(color = Palette.Card, shape = RoundedCornerShape(20.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row {
                StatusValue(clock(active), if (w.isPaused) "на паузе" else "идёт", Modifier.weight(1f))
                StatusValue(
                    if (w.totalSets > 0 && w.doneSets == w.totalSets) "0" else "≈ $leftMin мин",
                    if (w.totalSets > 0 && w.doneSets == w.totalSets) "всё сделано" else "осталось",
                    Modifier.weight(1f),
                )
                StatusValue(
                    "${w.doneExercises} из ${w.exercises.size}",
                    plural(w.exercises.size, "упражнения", "упражнений", "упражнений"),
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Meter(if (w.totalSets > 0) w.doneSets / w.totalSets.toFloat() else 0f, Palette.Ivory, height = 4.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Подходов ${w.doneSets} из ${w.totalSets}" +
                    if (w.session.pausedMs > 0 || w.isPaused) {
                        val paused = w.session.pausedMs + (w.session.pausedAt?.let { wall - it } ?: 0L)
                        ", пауза ${clock(paused)}"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextHint,
            )
        }
    }
}

@Composable
private fun StatusValue(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 1)
    }
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = Palette.TextSecondary,
        modifier = modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun WarmupCard(done: Boolean, startExpanded: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(startExpanded) }
    if (done) {
        Surface(color = Palette.Card, shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Разминка сделана", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
        }
        return
    }
    SoftCard(modifier.animateContentSize(), padding = PaddingValues(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Разминка", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Text("10–12 минут, без усталости", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Как разминаться",
                tint = Palette.TextHint,
                modifier = Modifier.padding(end = 8.dp).rotate(if (expanded) 180f else 0f),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            Warmup.general.forEachIndexed { i, step ->
                Row(Modifier.padding(end = 8.dp, top = 6.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Palette.TextHint, modifier = Modifier.width(20.dp))
                    Text(step, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TonalButton("Разминка сделана", onDone, Modifier.padding(end = 8.dp).fillMaxWidth(), icon = Icons.Rounded.Check)
    }
}

/**
 * Сделанное упражнение одной строкой; по нажатию раскрывается, чтобы поправить подходы.
 * Справа — «как прошло» лицами.
 */
@Composable
private fun DoneRow(we: WorkoutExercise, onClick: () -> Unit, onEffort: (Effort?) -> Unit, modifier: Modifier = Modifier) {
    val container = appContainer()
    val effort = Effort.of(we.sets.filter { it.isDone }.mapNotNull { it.rpe }.maxOrNull())
    val rated = we.exercise.trackType != TrackType.CARDIO
    Surface(onClick = onClick, color = Palette.Card, shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseThumb(container.exerciseImages.frames(we.exercise.id), size = 40.dp, background = Palette.CardHigh)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(we.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(summary(we), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (rated) {
                // От ответа зависит, сколько прибавить в следующий раз.
                EffortFaces(effort, onEffort, Modifier.padding(start = 4.dp))
            } else {
                Icon(Icons.Rounded.ExpandMore, contentDescription = "Раскрыть подходы", tint = Palette.TextHint, modifier = Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}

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
    onCollapse: (() -> Unit)?,
    onStartWatch: (WorkoutSetEntity) -> Unit,
    onStopWatch: (WorkoutSetEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = appContainer()
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmRemoveSet by remember { mutableStateOf(false) }
    SoftCard(modifier, padding = PaddingValues(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onTechnique).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExerciseThumb(container.exerciseImages.frames(we.exercise.id), size = 48.dp, background = Palette.CardHigh)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).semantics { contentDescription = "${we.exercise.name}, открыть технику" }) {
                    Text(we.exercise.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(planText(we), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            if (onCollapse != null) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Свернуть", tint = Palette.TextSecondary, modifier = Modifier.rotate(180f))
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Действия с упражнением", tint = Palette.TextSecondary)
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
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Palette.Ivory, modifier = Modifier.padding(start = 4.dp, end = 12.dp))
        }
        if (ramp != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Подводящие подходы: $ramp",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(start = 4.dp, end = 12.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 4.dp, end = 8.dp)) {
            we.sets.forEachIndexed { i, set ->
                SetRow(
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
                    onToggle = onToggle,
                    onStartWatch = onStartWatch,
                    onStopWatch = onStopWatch,
                )
            }
        }
        // Подходы отмечены — упражнение ждёт: добавить ещё подход или завершить. Завершение становится главным.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SmallAction("Подход", Icons.Rounded.Add, onAddSet)
            if (onFinishExercise != null && we.doneSets > 0) {
                if (we.isComplete) {
                    PillButton("Завершить упражнение", onFinishExercise, icon = Icons.Rounded.DoneAll, compact = true)
                } else {
                    SmallAction("Завершить упражнение", Icons.Rounded.DoneAll, onFinishExercise)
                }
            }
        }
    }
}

@Composable
private fun SmallAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palette.Card, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
        }
    }
}

private fun weightText(w: Double) = if (w == 0.0) "" else formatKg(w)

private fun cardioText(v: Double) = if (v <= 0.0) "" else formatKg(v)

@Composable
private fun SetRow(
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
    onToggle: (WorkoutSetEntity) -> Unit,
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
    val dim = set.isDone

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "$number",
                style = MaterialTheme.typography.labelLarge,
                color = if (dim) Palette.TextHint else Palette.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(18.dp),
            )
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
                        dimmed = dim,
                        modifier = Modifier.weight(1f).onFocusChanged { weightFocused = it.hasFocus },
                    )
                    NumberField(
                        value = reps,
                        onValueChange = { v ->
                            reps = v.take(3)
                            val n = reps.toIntOrNull() ?: 0
                            onChange(set) { it.copy(reps = n) }
                        },
                        unit = "повторов",
                        dimmed = dim,
                        modifier = Modifier.weight(1f),
                    )
                }
                TrackType.TIME, TrackType.CARDIO -> {
                    if (watch != null) {
                        val elapsed = watch.elapsedMs(tick)
                        val goal = watch.targetSec
                        Box(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).background(Palette.CardHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(clock(elapsed), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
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
                            dimmed = dim,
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
                            dimmed = dim,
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
            SetCheck(done = set.isDone, number = number, onClick = { onToggle(set) })
        }
        if (track == TrackType.CARDIO) {
            Row(
                Modifier.padding(start = 26.dp, end = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CardioFields.of(exerciseId).forEach { f ->
                    CardioInput(set, f, dim, onChange, Modifier.weight(1f))
                }
            }
        }
        if (set.isDone && set.hrAvg != null && set.hrMax != null) {
            Text(
                "Пульс средний ${set.hrAvg}, максимальный ${set.hrMax}",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextHint,
                modifier = Modifier.padding(start = 26.dp),
            )
        }
        if (set.isDone && set.restSec > 0) {
            Text(
                "Отдых после подхода ${restLabel(set.restSec)}",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextHint,
                modifier = Modifier.padding(start = 26.dp),
            )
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
private fun SetCheck(done: Boolean, number: Int, onClick: () -> Unit) {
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
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = "Подход $number сделан" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(28.dp).border(1.5.dp, ring, CircleShape).background(fill, CircleShape),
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
        color = if (running) Palette.Lime else Palette.CardHigh,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (running) "Остановить и записать время" else "Запустить секундомер",
                tint = if (running) Palette.OnLime else if (enabled) Palette.Ivory else Palette.TextHint,
            )
        }
    }
}

@Composable
private fun RestBar(
    state: RestState,
    tick: Long,
    canFinishExercise: Boolean,
    exerciseName: String?,
    next: String?,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onSkip: () -> Unit,
    onFinishExercise: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val frozen = state.frozenLeftMs
    val remaining = frozen ?: (state.endsAt - tick)
    val over = remaining <= 0
    Surface(color = Palette.CardHigh, shape = RoundedCornerShape(24.dp), shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 0.dp, bottom = 14.dp)) {
            // Ручка сверху сворачивает панель обратно в кнопку.
            Box(
                Modifier.fillMaxWidth().height(32.dp).clickable(role = Role.Button, onClick = onCollapse),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ExpandMore, contentDescription = "Свернуть таймер", tint = Palette.TextHint)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (over) "Отдых закончился" else "Отдых",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (over) Palette.Ivory else Palette.TextSecondary,
                    )
                    Text(
                        if (over) "+${formatTimer(-remaining)}" else formatTimer(remaining),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (over) Palette.TextSecondary else Palette.Ivory,
                    )
                }
                if (!over) {
                    SmallRound("−15", "Убавить 15 секунд", onMinus)
                    Spacer(Modifier.width(8.dp))
                }
                SmallRound("+15", "Добавить 15 секунд", onPlus)
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onSkip,
                    shape = CircleShape,
                    color = if (over) Palette.Lime else Palette.CardHighest,
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text("Дальше", style = MaterialTheme.typography.labelLarge, color = if (over) Palette.OnLime else Palette.Ivory)
                    }
                }
            }
            if (!over) {
                Spacer(Modifier.height(10.dp))
                Meter(remaining / state.totalMs.toFloat(), Palette.Ivory, height = 6.dp)
            }
            if (next != null) {
                Spacer(Modifier.height(8.dp))
                Text(next, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canFinishExercise && exerciseName != null) {
                Row(
                    Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onFinishExercise)
                        .heightIn(min = 40.dp)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Это был последний подход, завершить упражнение",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Свёрнутый отдых: круглая кнопка с оставшимся временем и кольцом прогресса.
 * Когда отдых закончился, кнопка становится лаймовой и показывает, сколько прошло сверх.
 */
@Composable
private fun RestFab(state: RestState, tick: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val remaining = state.frozenLeftMs ?: (state.endsAt - tick)
    val over = remaining <= 0
    val text = if (over) "+${formatTimer(-remaining)}" else formatTimer(remaining)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (over) Palette.Lime else Palette.CardHighest,
        contentColor = if (over) Palette.OnLime else Palette.Ivory,
        shadowElevation = 8.dp,
        modifier = modifier
            .size(72.dp)
            .semantics {
                contentDescription = if (over) "Отдых закончился, прошло $text. Открыть таймер" else "Отдых, осталось $text. Открыть таймер"
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (!over) {
                val fraction = (remaining / state.totalMs.toFloat()).coerceIn(0f, 1f)
                Canvas(Modifier.size(64.dp)) {
                    val stroke = 3.dp.toPx()
                    drawArc(Palette.Ivory.copy(alpha = 0.18f), 0f, 360f, false, style = Stroke(stroke))
                    drawArc(Palette.Ivory, -90f, 360f * fraction, false, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

@Composable
private fun PauseBar(pausedMs: Long, onResume: () -> Unit) {
    Surface(color = Palette.CardHigh, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Пауза", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    Text(clock(pausedMs), style = MaterialTheme.typography.displaySmall, color = Palette.Ivory)
                }
                PillButton("Продолжить", onResume, icon = Icons.Rounded.PlayArrow)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Время паузы записывается отдельно и не входит в длительность тренировки.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
            )
        }
    }
}

@Composable
private fun SmallRound(text: String, description: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Palette.CardHighest, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = Palette.Ivory,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}
