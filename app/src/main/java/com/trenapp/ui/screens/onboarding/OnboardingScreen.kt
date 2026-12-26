package com.trenapp.ui.screens.onboarding

import com.trenapp.domain.BodyAssessor
import com.trenapp.i18n.I18n
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.ui.screens.profile.LanguageSheet
import com.trenapp.ui.screens.profile.medicalNote
import androidx.compose.runtime.remember
import com.trenapp.ui.theme.ControlShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.ui.components.QuietLink
import com.trenapp.data.backup.BackupManager
import com.trenapp.ui.screens.profile.BACKUP_TYPES
import com.trenapp.ui.screens.profile.NO_FILES
import com.trenapp.ui.screens.profile.RestoringDialog
import com.trenapp.ui.screens.profile.SignInWindows
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.trenapp.ui.screens.profile.SignInFlow
import com.trenapp.ui.screens.profile.rememberSignIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trenapp.data.model.ActivityLevel
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.Setup
import com.trenapp.domain.text
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.BrandMark
import com.trenapp.ui.components.ChoiceCard
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.ValueLabel
import com.trenapp.ui.screens.training.AccentPills
import com.trenapp.ui.screens.training.GearPills
import com.trenapp.ui.screens.training.placeText
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

class OnboardingViewModel(
    private val store: ProfileStore,
    private val body: com.trenapp.data.repo.BodyRepository,
    private val initial: UserProfile,
) : ViewModel() {
    /** Анкету уже открывали: после выгрузки приложения модель новая, а номер шага система восстановила. */
    var opened = false

    var draft by mutableStateOf(initial)
        private set
    var nameText by mutableStateOf(initial.name)
    var ageText by mutableStateOf(if (initial.onboarded) initial.age.toString() else "")
    var heightText by mutableStateOf(if (initial.onboarded) initial.heightCm.toString() else "")
    var weightText by mutableStateOf(if (initial.onboarded) formatWeight(initial.weightKg) else "")

    fun update(change: (UserProfile) -> UserProfile) {
        draft = change(draft)
    }

    /** Тем, кто заполнил анкету раньше, менять профиль это не мешает. */
    private val youngest = if (initial.onboarded) minOf(BodyAssessor.YOUNGEST, initial.age) else BodyAssessor.YOUNGEST
    val age: Int? get() = ageText.toIntOrNull()?.takeIf { it in youngest..90 }
    val height: Int? get() = heightText.toIntOrNull()?.takeIf { it in 120..230 }
    val weight: Double? get() = weightText.replace(',', '.').toDoubleOrNull()?.takeIf { it in 35.0..250.0 }

    val aboutValid: Boolean get() = age != null && height != null && weight != null

    /** Переносит введённые числа в профиль. */
    fun applyAbout() {
        val a = age ?: return
        val h = height ?: return
        val w = weight ?: return
        val today = LocalDate.now()
        // Возраст не трогали — дату не сдвигаем: иначе правка веса в январе прибавила бы год.
        val typed = !initial.onboarded || a != initial.age || (a < BodyAssessor.ADULT && initial.bornBy == 0)
        draft = draft.copy(
            birthYear = if (typed) today.year - a else initial.birthYear,
            bornBy = if (!typed) initial.bornBy else if (a < BodyAssessor.ADULT) today.minusYears(a.toLong()).toEpochDay().toInt() else 0,
            name = nameText.trim(),
            heightCm = h,
            weightKg = w,
        )
    }

    /** Только то, что поменяли в анкете: пока она была открыта, остальное могло прийти с другого телефона. */
    private fun edited(now: UserProfile): UserProfile {
        fun <T> pick(field: (UserProfile) -> T): T = field(if (field(draft) != field(initial)) draft else now)
        return now.copy(
            name = pick { it.name }, sex = pick { it.sex }, birthYear = pick { it.birthYear }, bornBy = pick { it.bornBy }, heightCm = pick { it.heightCm },
            weightKg = pick { it.weightKg }, goal = pick { it.goal }, experience = pick { it.experience }, trainingBreak = pick { it.trainingBreak },
            daysPerWeek = pick { it.daysPerWeek }, activity = pick { it.activity },
            place = pick { it.place }, gear = pick { it.gear }, accent = pick { it.accent },
        )
    }

    fun finish(onDone: () -> Unit) {
        applyAbout()
        viewModelScope.launch {
            // Анкету закрывают сразу: запись не должна оборваться вместе с экраном.
            withContext(NonCancellable) {
                val (before, saved) = store.update { if (initial.onboarded) edited(it) else draft.copy(onboarded = true) }
                body.onProfileSaved(before, saved)
            }
            onDone()
        }
    }

    companion object {
        fun formatWeight(w: Double): String =
            if (w % 1.0 == 0.0) w.roundToInt().toString() else w.toString().replace('.', I18n.comma)
    }
}

private const val LAST_STEP = 6

@Composable
fun OnboardingScreen(initial: UserProfile, startStep: Int, onDone: () -> Unit) {
    val container = appContainer()
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.profileStore, container.body, initial) }
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    val editing = initial.onboarded
    val signIn = rememberSignIn()
    // Система освободила память, и ответы пропали, а шаг остался: возвращаемся к первому, иначе норма
    // посчиталась бы на чужие рост и вес, а при правке анкеты изменения молча бы потерялись.
    LaunchedEffect(Unit) {
        if (!vm.opened && step > 1) step = 1
        vm.opened = true
    }

    val back: () -> Unit = {
        if (step > startStep) step-- else if (editing) onDone()
    }
    BackHandler(enabled = step > startStep || editing, onBack = back)

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Ground)
            .systemBarsPadding()
            .imePadding(),
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(260)) { it / 8 * dir } + fadeIn(tween(260)))
                    .togetherWith(slideOutHorizontally(tween(200)) { -it / 8 * dir } + fadeOut(tween(160)))
            },
            label = "onboarding",
        ) { s ->
            if (s == 0) {
                IntroStep(onStart = { signIn.say(null); step = 1 }, signIn = signIn.takeIf { container.account.available && !editing })
            } else {
                StepFrame(
                    step = s,
                    showBack = s > startStep || editing,
                    onBack = back,
                    buttonText = when {
                        s < LAST_STEP -> t("Далее")
                        editing -> t("Сохранить")
                        else -> t("Начать тренироваться")
                    },
                    buttonEnabled = s != 1 || vm.aboutValid,
                    onNext = {
                        if (s == 1) vm.applyAbout()
                        if (s == LAST_STEP) vm.finish(onDone) else step = s + 1
                    },
                ) {
                    when (s) {
                        1 -> AboutStep(vm)
                        2 -> GoalStep(vm)
                        3 -> ExperienceStep(vm)
                        4 -> PlaceStep(vm)
                        5 -> ScheduleStep(vm)
                        else -> SummaryStep(vm.draft)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroStep(onStart: () -> Unit, signIn: SignInFlow?) {
    var language by rememberSaveable { mutableStateOf(false) }
    if (language) LanguageSheet { language = false }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        QuietLink(I18n.lang.own, { language = true }, Modifier.align(Alignment.End))
        // Прокручивается: на маленьком экране с крупным шрифтом кнопка иначе ушла бы за край.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
            BrandMark(size = 64.dp)
            Spacer(Modifier.height(32.dp))
            Text(
                t("Тренировки, питание и прогресс в одном месте"),
                style = MaterialTheme.typography.displaySmall,
                color = Palette.Ivory,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                t("Ответьте на несколько вопросов, и KuwatUp посчитает норму калорий и подскажет, как тренироваться под вашу цель."),
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(32.dp))
            Feature(t("Техника"), t("У каждого упражнения две картинки: начало и конец движения."))
            Spacer(Modifier.height(16.dp))
            Feature(t("Дневник"), t("Подходы, рекорды и подсказка, когда прибавить вес."))
            Spacer(Modifier.height(16.dp))
            Feature(t("Питание"), t("Калории, белки, жиры, углеводы и вода с нормой под цель."))
            Spacer(Modifier.height(16.dp))
        }
        PillButton(t("Начать"), onStart, Modifier.fillMaxWidth(), enabled = signIn?.busy != true)
        if (signIn != null) HaveAccount(signIn)
        BringData()
    }
}

/** Записи из прежнего приложения или с другого телефона: анкета тогда не нужна, профиль лежит в копии. */
@Composable
private fun ColumnScope.BringData() {
    val container = appContainer()
    val restore by container.backup.restore.collectAsStateWithLifecycle()
    var problem by remember { mutableStateOf<String?>(null) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.backup.startRestore(uri)
    }
    (problem ?: (restore as? BackupManager.Restore.Failed)?.message)?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 12.dp))
    }
    QuietLink(t("Перенести из копии"), {
        problem = null
        container.backup.clearError()
        runCatching { open.launch(BACKUP_TYPES) }.onFailure { problem = NO_FILES }
    }, Modifier.align(Alignment.CenterHorizontally))
    if (restore == BackupManager.Restore.Running) RestoringDialog()
}

/**
 * На новом телефоне анкета не нужна: профиль приедет из аккаунта, и экран сменится сам. Поэтому вход стоит до
 * анкеты — она записала бы сегодняшний вес поверх настоящего.
 */
@Composable
private fun ColumnScope.HaveAccount(flow: SignInFlow) {
    val container = appContainer()
    val activity = LocalActivity.current
    val state by container.account.state.collectAsStateWithLifecycle()
    val after: suspend () -> Unit = {
        if (!container.profileStore.profile.first().onboarded) {
            flow.say(
                container.account.state.value.problem ?: if (container.account.empty) {
                    t("В аккаунте {0} ещё нет записей. Если они в другом аккаунте, войдите в него. " +
                        "Если на другом телефоне, сначала войдите в аккаунт там. Если записывать только начинаете, нажмите «Начать»", container.account.state.value.email.orEmpty())
                } else {
                    t("Другой телефон ещё загружает записи. Подождите минуту и попробуйте ещё раз")
                },
            )
        }
    }
    flow.message?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 12.dp))
    }
    when {
        flow.busy -> Text(
            t("Загружаю записи…"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
        )
        state.email == null -> QuietLink(t("Уже есть аккаунт? Войти"), { flow.start() }, Modifier.align(Alignment.CenterHorizontally))
        else -> {
            QuietLink(t("Попробовать ещё раз"), { flow.retry(after) }, Modifier.align(Alignment.CenterHorizontally))
            QuietLink(t("Войти в другой аккаунт"), { flow.change(activity, after) }, Modifier.align(Alignment.CenterHorizontally))
        }
    }
    SignInWindows(flow, after)
}

@Composable
private fun Feature(title: String, text: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(2.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
    }
}

@Composable
private fun StepFrame(
    step: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    buttonText: String,
    buttonEnabled: Boolean,
    onNext: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 24.dp, top = 8.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
            Spacer(Modifier.width(12.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 1..LAST_STEP) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (i <= step) Palette.Ivory else Palette.CardHigh),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Text(t("{0} из {1}", step, LAST_STEP), style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            content()
        }
        PillButton(
            buttonText,
            onNext,
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            enabled = buttonEnabled,
        )
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
    Spacer(Modifier.height(8.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
    Spacer(Modifier.height(32.dp))
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun AboutStep(vm: OnboardingViewModel) {
    StepTitle(t("Расскажите о себе"), t("Это нужно для расчёта нормы калорий. Без входа в аккаунт данные хранятся на телефоне, а если включено резервное копирование, Android сохраняет копию в ваш аккаунт Google."))
    GroupLabel(t("Пол"))
    val sexCard: @Composable (Sex, Modifier) -> Unit = { sex, modifier ->
        ChoiceCard(
            selected = vm.draft.sex == sex,
            title = sex.title,
            onClick = { vm.update { it.copy(sex = sex) } },
            modifier = modifier,
        )
    }
    // На узком экране с крупным шрифтом «Мужской» рвался посередине: там варианты друг под другом.
    if (LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 320) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Sex.entries.forEach { sexCard(it, Modifier.fillMaxWidth()) } }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Sex.entries.forEach { sexCard(it, Modifier.weight(1f)) } }
    }
    Spacer(Modifier.height(24.dp))
    InputField(t("Имя, если хотите"), vm.nameText, { vm.nameText = it }, keyboard = KeyboardType.Text)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InputField(
            t("Возраст"), vm.ageText, { vm.ageText = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f),
            suffix = vm.ageText.toIntOrNull()?.let { plural(it, "год", "года", "лет") } ?: t("лет"), error = vm.ageText.isNotEmpty() && vm.age == null,
        )
        InputField(
            t("Рост"), vm.heightText, { vm.heightText = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f),
            suffix = t("см"), error = vm.heightText.length >= 3 && vm.height == null,
        )
    }
    Spacer(Modifier.height(12.dp))
    InputField(
        t("Вес"),
        vm.weightText,
        { v -> vm.weightText = v.filter { it.isDigit() || it == ',' || it == '.' }.take(5) },
        suffix = t("кг"),
        keyboard = KeyboardType.Decimal,
        error = vm.weightText.length >= 2 && vm.weight == null,
        last = true,
    )
    if (!vm.aboutValid) {
        Spacer(Modifier.height(16.dp))
        Text(
            t("Возраст от {0} до 90 лет, рост от 120 до 230 см, вес от 35 до 250 кг.", BodyAssessor.YOUNGEST),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
    }
}

@Composable
private fun InputField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    keyboard: KeyboardType = KeyboardType.Number,
    error: Boolean = false,
    last: Boolean = false,
) {
    val focus = LocalFocusManager.current
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        isError = error,
        suffix = suffix?.let { { Text(it, color = Palette.TextSecondary) } },
        textStyle = MaterialTheme.typography.titleMedium.copy(color = Palette.Ivory),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        shape = ControlShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.Card,
            unfocusedContainerColor = Palette.Card,
            errorContainerColor = Palette.Card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            focusedLabelColor = Palette.TextSecondary,
            unfocusedLabelColor = Palette.TextSecondary,
            errorLabelColor = Palette.Danger,
            cursorColor = Palette.Lime,
        ),
    )
}

private fun goalIcon(goal: Goal): ImageVector = when (goal) {
    Goal.MUSCLE_GAIN -> Icons.Rounded.FitnessCenter
    Goal.RECOMP -> Icons.Rounded.Balance
    Goal.FAT_LOSS -> Icons.Rounded.LocalFireDepartment
    Goal.STRENGTH -> Icons.Rounded.Bolt
    Goal.FITNESS -> Icons.Rounded.Spa
}

@Composable
private fun GoalStep(vm: OnboardingViewModel) {
    StepTitle(t("Какая у вас цель?"), t("От цели зависят калории, белок и схема повторений."))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Goal.entries.forEach { goal ->
            ChoiceCard(
                selected = vm.draft.goal == goal,
                title = goal.title,
                // Кому худеть не на пользу, дефицит и не обещаем.
                subtitle = (if (goal == Goal.FAT_LOSS) NutritionCalculator.noDeficit(vm.draft.copy(goal = goal))?.text else null) ?: goal.subtitle,
                icon = goalIcon(goal),
                onClick = { vm.update { it.copy(goal = goal) } },
            )
        }
    }
}

@Composable
private fun ExperienceStep(vm: OnboardingViewModel) {
    StepTitle(t("Какой у вас опыт?"), t("От опыта зависят объём программы и выбор упражнений."))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Experience.entries.forEach { e ->
            ChoiceCard(
                selected = vm.draft.experience == e,
                title = e.title,
                subtitle = e.subtitle,
                icon = when (e) {
                    Experience.BEGINNER -> Icons.Rounded.SelfImprovement
                    Experience.INTERMEDIATE -> Icons.AutoMirrored.Rounded.TrendingUp
                    Experience.ADVANCED -> Icons.Rounded.WorkspacePremium
                },
                onClick = { vm.update { it.copy(experience = e) } },
            )
        }
    }
    Spacer(Modifier.height(32.dp))
    GroupLabel(t("Был ли перерыв в тренировках?"))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TrainingBreak.entries.forEach { b ->
            ChoiceCard(
                selected = vm.draft.trainingBreak == b,
                title = b.title,
                subtitle = if (b.reentryWeeks > 0) t("Первые {0} недели — облегчённый режим", b.reentryWeeks) else null,
                onClick = { vm.update { it.copy(trainingBreak = b) } },
            )
        }
    }
}

@Composable
private fun PlaceStep(vm: OnboardingViewModel) {
    StepTitle(t("Где тренируетесь?"), t("От места и снаряжения зависят упражнения. Поменять можно в любой день."))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TrainPlace.entries.forEach { p ->
            ChoiceCard(
                selected = vm.draft.place == p,
                title = p.title,
                subtitle = p.subtitle,
                icon = if (p == TrainPlace.HOME) Icons.Rounded.Home else Icons.Rounded.FitnessCenter,
                onClick = { vm.update { it.copy(place = p) } },
            )
        }
    }
    if (vm.draft.place == TrainPlace.HOME) {
        Spacer(Modifier.height(32.dp))
        GroupLabel(t("Что есть дома?"))
        GearPills(vm.draft.gear) { gear -> vm.update { it.copy(gear = gear) } }
    }
    Spacer(Modifier.height(32.dp))
    GroupLabel(t("На что сделать акцент?"))
    AccentPills(vm.draft.accent) { accent -> vm.update { it.copy(accent = accent) } }
}

@Composable
private fun ScheduleStep(vm: OnboardingViewModel) {
    StepTitle(t("Сколько тренировок в неделю?"), t("Выберите число, которое получится держать стабильно."))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (2..6).forEach { d ->
            val selected = vm.draft.daysPerWeek == d
            Surface(
                selected = selected,
                onClick = { vm.update { it.copy(daysPerWeek = d) } },
                modifier = Modifier.weight(1f).height(64.dp).semantics { role = Role.RadioButton },
                shape = ControlShape,
                color = if (selected) Palette.Ivory else Palette.Card,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "$d",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (selected) Palette.Ground else Palette.Ivory,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        t("Подойдёт схема «{0}»", tr(ProgramAdvisor.splitName(vm.draft.daysPerWeek, Setup.of(vm.draft)))),
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.TextSecondary,
    )
    Spacer(Modifier.height(32.dp))
    GroupLabel(t("Насколько вы активны вне тренировок?"))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityLevel.entries.forEach { a ->
            ChoiceCard(
                selected = vm.draft.activity == a,
                title = a.title,
                subtitle = a.subtitle,
                icon = when (a) {
                    ActivityLevel.SEDENTARY -> Icons.Rounded.Chair
                    ActivityLevel.MODERATE -> Icons.AutoMirrored.Rounded.DirectionsWalk
                    ActivityLevel.ACTIVE -> Icons.AutoMirrored.Rounded.DirectionsRun
                },
                onClick = { vm.update { it.copy(activity = a) } },
            )
        }
    }
}

@Composable
private fun SummaryStep(p: UserProfile) {
    val t = NutritionCalculator.targets(p)
    StepTitle(t("Ваш план готов"), t("Всё можно поменять в профиле. Норма пересчитается, когда изменится вес."))

    SoftCard {
        Text(t("Калории в день"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${t.kcal}", style = MaterialTheme.typography.displayMedium, color = Palette.Ivory)
            Spacer(Modifier.width(8.dp))
            Text(t("ккал"), style = MaterialTheme.typography.titleMedium, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 8.dp))
        }
        Text(
            t("Поддержание веса — {0} ккал. Для цели «{1}» норма {2}.", t.maintenance, p.goal.short, if (t.kcal < t.maintenance) t("ниже") else if (t.kcal > t.maintenance) t("выше") else t("такая же")),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        NutritionCalculator.noDeficit(p)?.let {
            Text(it.text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(20.dp))
        Row {
            ValueLabel(t("{0} г", t.protein), t("белок~~в граммах на день"), Modifier.weight(1f), valueColor = Palette.Ivory)
            ValueLabel(t("{0} г", t.fat), t("жиры"), Modifier.weight(1f), valueColor = Palette.Ivory)
            ValueLabel(t("{0} г", t.carbs), t("углеводы"), Modifier.weight(1f), valueColor = Palette.Ivory)
        }
        Spacer(Modifier.height(16.dp))
        ValueLabel(t("{0} л", "%.1f".format(t.waterMl / 1000.0).replace('.', I18n.comma)), t("воды в день"), valueColor = Palette.Ivory)
    }
    Spacer(Modifier.height(12.dp))
    SoftCard {
        Text(t("Тренировки"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Text(
            t("{0}, {1} {2} в неделю", tr(ProgramAdvisor.splitName(p.daysPerWeek, Setup.of(p))), p.daysPerWeek, daysWord(p.daysPerWeek)),
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ivory,
        )
        Spacer(Modifier.height(4.dp))
        Text(placeText(p.place, p.gear) + tr(ProgramAdvisor.accentText(p.accent)) + ". " + tr(ProgramAdvisor.repScheme(p.goal, Setup.of(p))) + ".", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        if (p.trainingBreak != TrainingBreak.NONE) {
            Spacer(Modifier.height(16.dp))
            Text(
                t("Первые {0} недели — облегчённый режим: меньше подходов и запас 3–4 повтора до отказа. Потом полный объём.", p.trainingBreak.reentryWeeks),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Ivory,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(medicalNote(), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
}

fun daysWord(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> t("день")
    n % 10 in 2..4 && n % 100 !in 12..14 -> t("дня")
    else -> t("дней")
}
