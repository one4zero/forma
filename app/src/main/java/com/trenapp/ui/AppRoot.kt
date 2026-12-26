package com.trenapp.ui

import com.trenapp.i18n.t
import com.trenapp.ui.theme.Look
import com.trenapp.ui.components.lift
import com.trenapp.ui.components.BarTab
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.TabBar
import androidx.compose.foundation.layout.Spacer
import com.trenapp.ui.components.fade
import com.trenapp.ui.components.PanelShape
import com.trenapp.ui.components.LocalBarSpace
import com.trenapp.ui.components.CardGap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.trenapp.ui.components.Motion
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.trenapp.AppContainer
import com.trenapp.TrenApp
import com.trenapp.ui.screens.exercises.ExerciseDetailScreen
import com.trenapp.ui.screens.home.HomeScreen
import com.trenapp.ui.screens.nutrition.FoodSearchScreen
import com.trenapp.ui.screens.nutrition.NutritionScreen
import com.trenapp.data.model.MealType
import com.trenapp.ui.screens.onboarding.OnboardingScreen
import com.trenapp.ui.screens.profile.ProfileScreen
import com.trenapp.ui.screens.progress.ProgressScreen
import com.trenapp.ui.screens.training.ExercisePickerScreen
import com.trenapp.ui.screens.training.ProgramDayScreen
import com.trenapp.ui.screens.training.ProgramOverviewScreen
import com.trenapp.ui.screens.training.TrainingScreen
import com.trenapp.ui.screens.workout.WorkoutResultScreen
import com.trenapp.ui.screens.workout.WorkoutScreen
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val TRAINING = "training"
    const val NUTRITION = "nutrition"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val EXERCISE = "exercise/{id}"
    const val DAY = "day/{dayId}"
    const val PICK = "pick/{mode}/{target}?from={from}&order={order}"
    const val WORKOUT = "workout/{sessionId}"
    const val RESULT = "result/{sessionId}?fresh={fresh}"
    const val FOOD = "food/{meal}/{day}"
    const val CALENDAR = "calendar/{mode}?day={day}"
    const val OVERVIEW = "program_overview"
    const val ADVICE = "food_advice?meal={meal}"
    const val EXERCISE_PROGRESS = "exercise_progress/{id}"
    const val FASTING = "fasting"
    const val TRAINING_SETTINGS = "training_settings"
    const val PULSE = "pulse"
    const val DATA = "data"
    const val ACCOUNT = "account"
    const val ABOUT = "about"
    const val LICENSES = "licenses"
    const val PRIVACY = "privacy"
    const val ACHIEVEMENTS = "achievements"
    const val MONTH_REPORT = "month_report"
    const val WEIGHT = "weight"
    const val MUSCLES = "muscles"
    const val STRENGTH = "strength"
    const val LEVEL = "level"
    const val HISTORY = "history"
    fun exerciseProgress(id: String) = "exercise_progress/$id"
    fun food(meal: String, day: Long) = "food/$meal/$day"
    fun exercise(id: String) = "exercise/$id"
    fun day(id: Long) = "day/$id"
    fun pick(mode: String, target: Long, from: String? = null, order: Int = 0) = "pick/$mode/$target" + (from?.let { "?from=$it&order=$order" } ?: "")
    fun workout(id: Long) = "workout/$id"
    fun result(id: Long, fresh: Boolean) = "result/$id?fresh=$fresh"
}

private object PickMode {
    const val REPLACE = "replace"
    const val REPLACE_WORKOUT = "replace_workout"
    const val ADD_DAY = "add_day"
    const val ADD_WORKOUT = "add_workout"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs get() = listOf(
    Tab(Routes.HOME, t("Главная"), Icons.Rounded.Home),
    Tab(Routes.TRAINING, t("Тренировки"), Icons.Rounded.FitnessCenter),
    Tab(Routes.NUTRITION, t("Питание"), Icons.Rounded.Restaurant),
    Tab(Routes.PROGRESS, t("Прогресс"), Icons.Rounded.BarChart),
    Tab(Routes.PROFILE, t("Профиль"), Icons.Rounded.Person),
)
private val barTabs get() = tabs.map { BarTab(it.label, it.icon) }

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as TrenApp).container

@Composable
fun AppRoot() {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val p = profile
    when {
        p == null -> Box(Modifier.fillMaxSize().background(Palette.Ground))
        !p.onboarded -> OnboardingScreen(initial = p, startStep = 0, onDone = {})
        else -> MainScaffold()
    }
}

@Composable
private fun MainScaffold() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }
    // Панель уезжает уже на новом экране: до конца движения на ней отмечена прежняя вкладка.
    var tabRoute by rememberSaveable { mutableStateOf(Routes.HOME) }
    if (showBar && route != null && route != tabRoute) tabRoute = route
    val container = appContainer()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(lifecycle) {
        // Облегчённые недели могли закончиться, пока приложение было свёрнуто.
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            container.programs.finishReentry()
            container.programs.restorePlace()
        }
    }
    val openWorkout by com.trenapp.MainActivity.openWorkout.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(openWorkout) {
        val id = openWorkout ?: return@LaunchedEffect
        // Приложение могли открыть из недавних со старым уведомлением: та тренировка уже закончена.
        val running = container.workouts.isRunning(id)
        // Сброс — после запроса: он меняет ключ эффекта и отменил бы ожидание.
        com.trenapp.MainActivity.openWorkout.value = null
        if (running) nav.openWorkout(id)
    }

    // День, который в календаре попросили открыть в дневнике питания.
    var diaryDay by rememberSaveable { mutableStateOf<Long?>(null) }
    // Раздел «Тренировок»: 0 — программа, 1 — упражнения, 2 — история. Хранится здесь, потому что с «Главной» ведут именно к программе.
    var trainingSection by rememberSaveable { mutableIntStateOf(0) }
    // Раздел «Питания»: 0 — дневник, 1 — что съесть; «Прогресса»: 0 — обзор, 1 — календарь, 2 — советы.
    var nutritionSection by rememberSaveable { mutableIntStateOf(0) }
    var progressSection by rememberSaveable { mutableIntStateOf(0) }
    var profileSection by rememberSaveable { mutableIntStateOf(0) }

    // Место под нижней панелью вкладки держат всегда. Панель появляется чуть позже самой вкладки, и без этого
    // при возврате с внутреннего экрана список на миг становился выше и терял место прокрутки.
    var barHeight by rememberSaveable { mutableFloatStateOf(0f) }

    Scaffold(
        containerColor = Palette.Ground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Размер у панели сразу полный, меняется только место: содержимое вкладки не прыгает.
            androidx.compose.animation.AnimatedVisibility(showBar, enter = Motion.riseIn, exit = Motion.sinkOut) { BottomBar(nav, tabRoute) }
        },
    ) { inner ->
        val bar = inner.calculateBottomPadding().value
        if (bar > 0f && bar != barHeight) barHeight = bar
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars),
            // Вкладки меняются на месте, экран глубже подъезжает справа и туда же уходит.
            enterTransition = { if (targetState.isTab) Motion.tabIn else Motion.deeperIn },
            exitTransition = { if (targetState.isTab) Motion.tabOut else Motion.deeperOut },
            popEnterTransition = { if (initialState.isTab) Motion.tabIn else Motion.backIn },
            popExitTransition = { if (initialState.isTab) Motion.tabOut else Motion.backOut },
        ) {
            composable(Routes.HOME) {
                TabPage(barHeight) {
                    HomeScreen(
                        onOpenTraining = { trainingSection = 0; nav.navigateTab(Routes.TRAINING) },
                        onOpenNutrition = {
                            nutritionSection = 0
                            // На «Главной» остаток за сегодня: и дневник открываем сегодняшний, а не тот, где его оставили.
                            diaryDay = java.time.LocalDate.now().toEpochDay()
                            nav.navigateTab(Routes.NUTRITION)
                        },
                        onOpenProgress = { progressSection = 0; nav.navigateTab(Routes.PROGRESS) },
                        onOpenCalendar = { progressSection = 1; nav.navigateTab(Routes.PROGRESS) },
                        onOpenWorkout = { nav.openWorkout(it) },
                        onOpenOverview = { nav.open(Routes.OVERVIEW) },
                        onOpenFasting = { nav.open(Routes.FASTING) },
                    )
                }
            }
            composable(Routes.TRAINING) {
                TabPage(barHeight) {
                    TrainingScreen(
                        section = trainingSection,
                        onSection = { trainingSection = it },
                        onOpenExercise = { nav.open(Routes.exercise(it)) },
                        onOpenDay = { nav.open(Routes.day(it)) },
                        onOpenWorkout = { nav.openWorkout(it) },
                        onOpenOverview = { nav.open(Routes.OVERVIEW) },
                        onOpenProgress = { nav.open(Routes.exerciseProgress(it)) },
                        onOpenSession = { nav.open(Routes.result(it, fresh = false)) },
                    )
                }
            }
            composable(Routes.WEIGHT) { com.trenapp.ui.screens.progress.WeightScreen(onBack = { nav.back() }) }
            composable(Routes.MUSCLES) { com.trenapp.ui.screens.motivation.MusclesScreen(onBack = { nav.back() }) }
            composable(Routes.STRENGTH) {
                com.trenapp.ui.screens.progress.StrengthScreen(onBack = { nav.back() }, onOpen = { nav.open(Routes.exerciseProgress(it)) })
            }
            composable(Routes.LEVEL) {
                com.trenapp.ui.screens.progress.LevelScreen(onBack = { nav.back() }, onOpen = { nav.open(Routes.exerciseProgress(it)) })
            }
            composable(Routes.HISTORY) {
                com.trenapp.ui.screens.progress.HistoryScreen(onBack = { nav.back() }, onOpenSession = { nav.open(Routes.result(it, fresh = false)) })
            }
            composable(Routes.EXERCISE_PROGRESS, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                com.trenapp.ui.screens.exercises.ExerciseProgressScreen(
                    exerciseId = entry.arguments?.getString("id").orEmpty(),
                    onBack = { nav.back() },
                    onOpenTechnique = { nav.open(Routes.exercise(it)) },
                )
            }
            composable(Routes.FASTING) {
                com.trenapp.ui.screens.fasting.FastingSettingsScreen(onBack = { nav.back() })
            }
            composable(Routes.OVERVIEW) {
                ProgramOverviewScreen(
                    onBack = { nav.back() },
                    onOpenExercise = { nav.open(Routes.exercise(it)) },
                    onReplace = { id, from -> nav.open(Routes.pick(PickMode.REPLACE, id, from)) },
                    onAdd = { dayId -> nav.open(Routes.pick(PickMode.ADD_DAY, dayId)) },
                )
            }
            composable(Routes.NUTRITION) {
                TabPage(barHeight) {
                    NutritionScreen(
                        section = nutritionSection,
                        onSection = { nutritionSection = it },
                        onAddFood = { meal, day -> nav.open(Routes.food(meal.name, day)) },
                        onOpenFasting = { nav.open(Routes.FASTING) },
                        openDay = diaryDay,
                        onDayShown = { diaryDay = null },
                    )
                }
            }
            composable(
                Routes.CALENDAR,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                    navArgument("day") { type = NavType.LongType; defaultValue = -1L },
                ),
            ) { Gone(nav, Routes.CALENDAR) }
            composable(
                Routes.FOOD,
                arguments = listOf(
                    navArgument("meal") { type = NavType.StringType },
                    navArgument("day") { type = NavType.LongType },
                ),
            ) { entry ->
                val meal = MealType.entries.firstOrNull { it.name == entry.arguments?.getString("meal") } ?: MealType.SNACK
                FoodSearchScreen(
                    meal = meal,
                    openedDay = entry.arguments?.getLong("day") ?: 0L,
                    onBack = { nav.back() },
                    onAdded = { nav.popBackStack(Routes.FOOD, inclusive = true) },
                )
            }
            composable(
                Routes.ADVICE,
                arguments = listOf(navArgument("meal") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { Gone(nav, Routes.ADVICE) }
            composable(Routes.PROGRESS) {
                TabPage(barHeight) {
                    ProgressScreen(
                        section = progressSection,
                        onSection = { progressSection = it },
                        onOpenExercise = { nav.open(Routes.exerciseProgress(it)) },
                        onOpenStrength = { nav.open(Routes.STRENGTH) },
                        onOpenLevel = { nav.open(Routes.LEVEL) },
                        onOpenWeight = { nav.open(Routes.WEIGHT) },
                        onOpenMuscles = { nav.open(Routes.MUSCLES) },
                        onOpenHistory = { nav.open(Routes.HISTORY) },
                        onOpenSession = { nav.open(Routes.result(it, fresh = false)) },
                        onOpenDiary = { day ->
                            if (nav.settled()) {
                                diaryDay = day
                                nutritionSection = 0
                                nav.navigateTab(Routes.NUTRITION)
                            }
                        },
                        onOpenAchievements = { nav.open(Routes.ACHIEVEMENTS) },
                        onOpenReport = { nav.open(Routes.MONTH_REPORT) },
                    )
                }
            }
            composable(Routes.ACHIEVEMENTS) {
                if (com.trenapp.BuildConfig.ACHIEVEMENTS) {
                    com.trenapp.ui.screens.motivation.AchievementsScreen(onBack = { nav.back() })
                } else {
                    Gone(nav, Routes.ACHIEVEMENTS)
                }
            }
            composable(Routes.MONTH_REPORT) {
                com.trenapp.ui.screens.motivation.MonthReportScreen(onBack = { nav.back() })
            }
            composable(Routes.DAY, arguments = listOf(navArgument("dayId") { type = NavType.LongType })) { entry ->
                val dayId = entry.arguments?.getLong("dayId") ?: 0L
                ProgramDayScreen(
                    dayId = dayId,
                    onBack = { nav.back() },
                    onOpenExercise = { nav.open(Routes.exercise(it)) },
                    onReplace = { peId, from -> nav.open(Routes.pick(PickMode.REPLACE, peId, from)) },
                    onAdd = { nav.open(Routes.pick(PickMode.ADD_DAY, it)) },
                    onOpenWorkout = { nav.openWorkout(it) },
                )
            }
            composable(
                Routes.PICK,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                    navArgument("target") { type = NavType.LongType },
                    navArgument("from") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("order") { type = NavType.IntType; defaultValue = 0 },
                ),
            ) { entry ->
                val mode = entry.arguments?.getString("mode").orEmpty()
                val target = entry.arguments?.getLong("target") ?: 0L
                val container = appContainer()
                val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                var picked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                ExercisePickerScreen(
                    title = if (mode == PickMode.REPLACE || mode == PickMode.REPLACE_WORKOUT) t("Заменить на") else t("Добавить упражнение"),
                    note = when (mode) {
                        PickMode.REPLACE -> t("Изменится программа, история останется")
                        PickMode.REPLACE_WORKOUT -> t("Только в этой тренировке")
                        else -> null
                    },
                    insteadOf = entry.arguments?.getString("from"),
                    inWorkout = mode == PickMode.REPLACE_WORKOUT,
                    present = { now ->
                        when (mode) {
                            PickMode.REPLACE_WORKOUT -> now.workout?.exercises.orEmpty().map { it.exercise.id }.toSet()
                            PickMode.REPLACE -> now.program?.days?.firstOrNull { d -> d.exercises.any { it.item.id == target } }
                                ?.exercises.orEmpty().map { it.exercise.id }.toSet()
                            else -> emptySet()
                        }
                    },
                    onBack = { nav.back() },
                    onPick = { exerciseId ->
                        val p = profile ?: return@ExercisePickerScreen
                        // Второе быстрое нажатие не добавляет упражнение ещё раз.
                        if (picked) return@ExercisePickerScreen
                        picked = true
                        scope.launch {
                            var gone = false
                            when (mode) {
                                PickMode.REPLACE -> gone = !container.programs.replaceExercise(target, exerciseId, p)
                                PickMode.REPLACE_WORKOUT ->
                                    container.workouts.replaceExercise(target, entry.arguments?.getInt("order") ?: 0, exerciseId, p)
                                PickMode.ADD_DAY -> gone = !container.programs.addExercise(target, exerciseId, p)
                                PickMode.ADD_WORKOUT -> container.workouts.addExercise(target, exerciseId, p)
                            }
                            nav.popBackStack(Routes.PICK, inclusive = true)
                            // Экран, куда возвращаемся, может и не показывать программу: говорим, что замена прошла.
                            if (mode == PickMode.REPLACE || gone) {
                                val text = when {
                                    !gone -> t("Программа изменена")
                                    mode == PickMode.REPLACE -> t("Этого упражнения в программе уже нет")
                                    else -> t("Этого дня уже нет: программа сменилась")
                                }
                                android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
                            }
                            // Заменяли со страницы упражнения: показываем тренировку, где оно теперь стоит.
                            if (mode == PickMode.REPLACE_WORKOUT) nav.openWorkout(target)
                        }
                    },
                )
            }
            composable(Routes.WORKOUT, arguments = listOf(navArgument("sessionId") { type = NavType.LongType })) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
                WorkoutScreen(
                    sessionId = sessionId,
                    onBack = { nav.back() },
                    onOpenExercise = { nav.open(Routes.exercise(it)) },
                    onOpenProgress = { nav.open(Routes.exerciseProgress(it)) },
                    onAddExercise = { nav.open(Routes.pick(PickMode.ADD_WORKOUT, it)) },
                    onReplaceExercise = { order, from -> nav.open(Routes.pick(PickMode.REPLACE_WORKOUT, sessionId, from, order)) },
                    onAddFood = { meal, day -> nav.open(Routes.food(meal.name, day)) },
                    onFinished = { id ->
                        if (id != null) {
                            nav.navigate(Routes.result(id, fresh = true)) {
                                popUpTo(Routes.WORKOUT) { inclusive = true }
                                launchSingleTop = true
                            }
                        } else {
                            nav.popBackStack(Routes.WORKOUT, inclusive = true)
                        }
                    },
                )
            }
            composable(
                Routes.RESULT,
                arguments = listOf(
                    navArgument("sessionId") { type = NavType.LongType },
                    navArgument("fresh") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                WorkoutResultScreen(
                    onOpenProgress = { nav.open(Routes.exerciseProgress(it)) },
                    sessionId = entry.arguments?.getLong("sessionId") ?: 0L,
                    justFinished = entry.arguments?.getBoolean("fresh") ?: false,
                    onDone = { nav.back() },
                    onAddFood = { meal, day -> nav.open(Routes.food(meal.name, day)) },
                )
            }
            composable(Routes.PROFILE) {
                TabPage(barHeight) {
                    ProfileScreen(
                        section = profileSection,
                        onSection = { profileSection = it },
                        links = com.trenapp.ui.screens.profile.ProfileLinks(
                            edit = { nav.open(Routes.EDIT_PROFILE) },
                            account = { nav.open(Routes.ACCOUNT) },
                            overview = { nav.open(Routes.OVERVIEW) },
                            training = { nav.open(Routes.TRAINING_SETTINGS) },
                            pulse = { nav.open(Routes.PULSE) },
                            fasting = { nav.open(Routes.FASTING) },
                            data = { nav.open(Routes.DATA) },
                            about = { nav.open(Routes.ABOUT) },
                        ),
                    )
                }
            }
            composable(Routes.TRAINING_SETTINGS) {
                com.trenapp.ui.screens.profile.TrainingSettingsScreen(onBack = { nav.back() })
            }
            composable(Routes.PULSE) {
                com.trenapp.ui.screens.profile.PulseScreen(onBack = { nav.back() })
            }
            composable(Routes.ACCOUNT) {
                com.trenapp.ui.screens.profile.AccountScreen(onBack = { nav.back() }, onOpenPrivacy = { nav.open(Routes.PRIVACY) })
            }
            composable(Routes.DATA) {
                com.trenapp.ui.screens.profile.DataScreen(onBack = { nav.back() })
            }
            composable(Routes.ABOUT) {
                com.trenapp.ui.screens.profile.AboutScreen(onBack = { nav.back() }, onOpenLicenses = { nav.open(Routes.LICENSES) }, onOpenPrivacy = { nav.open(Routes.PRIVACY) })
            }
            composable(Routes.LICENSES) {
                com.trenapp.ui.screens.profile.LicensesScreen(onBack = { nav.back() })
            }
            composable(Routes.PRIVACY) {
                com.trenapp.ui.screens.profile.PrivacyScreen(onBack = { nav.back() })
            }
            composable(Routes.EDIT_PROFILE) {
                val container = appContainer()
                val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
                profile?.let {
                    OnboardingScreen(initial = it, startStep = 1, onDone = { nav.popBackStack(Routes.EDIT_PROFILE, inclusive = true) })
                }
            }
            composable(
                Routes.EXERCISE,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { backStack ->
                ExerciseDetailScreen(
                    exerciseId = backStack.arguments?.getString("id").orEmpty(),
                    onBack = { nav.back() },
                    onOpenProgress = { nav.open(Routes.exerciseProgress(it)) },
                    onOpenExercise = { nav.open(Routes.exercise(it)) },
                    onOpenWorkout = { nav.openWorkout(it) },
                    onReplacePlanned = { peId, from -> nav.open(Routes.pick(PickMode.REPLACE, peId, from)) },
                    onReplaceInWorkout = { session, order, from -> nav.open(Routes.pick(PickMode.REPLACE_WORKOUT, session, from, order)) },
                )
            }
        }
    }
}

private val androidx.navigation.NavBackStackEntry.isTab: Boolean get() = tabs.any { it.route == destination.route }

/** Экран на месте, а не в середине перехода: второе быстрое нажатие приходит, когда экран уже уходит. */
private fun NavHostController.settled(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) == true

/** Открыть экран; двойное нажатие открывает его один раз. */
private fun NavHostController.open(route: String) {
    if (settled()) navigate(route)
}

/** Назад по стрелке; двойное нажатие не закрывает заодно и предыдущий экран. */
private fun NavHostController.back() {
    if (settled() && previousBackStackEntry != null) popBackStack()
}

/** Экран идущей тренировки всегда один: если он уже открыт под другими экранами, возвращаемся к нему. */
private fun NavHostController.openWorkout(id: Long) {
    if (currentDestination?.route == Routes.WORKOUT) return
    if (!popBackStack(Routes.WORKOUT, inclusive = false)) navigate(Routes.workout(id)) { launchSingleTop = true }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Место экрана, которого больше нет. Сюда попадают, только если прошлую версию закрыли на нём: Android
 * восстановил бы его и после обновления, а без записи о нём приложение не открылось бы.
 */
@Composable
private fun Gone(nav: NavHostController, route: String) {
    androidx.compose.runtime.LaunchedEffect(Unit) { nav.popBackStack(route, inclusive = true) }
}

/**
 * Экран вкладки: снизу всегда оставлено место под панель высотой [bar] dp. Над карточками панель плавает, и место под
 * неё список оставляет сам, в конце. Содержимое вызывается в одном месте: при смене вида экран не создаётся заново.
 */
@Composable
private fun TabPage(bar: Float, content: @Composable () -> Unit) {
    val flat = Look.flat
    CompositionLocalProvider(LocalBarSpace provides if (flat) 0.dp else bar.dp) {
        Box(Modifier.fillMaxSize().padding(bottom = if (flat) bar.dp else 0.dp)) { content() }
    }
}

/** Панель вкладок: в ровном виде стоит полосой у края, на карточках парит над листом, и строки уходят под неё. */
@Composable
private fun BottomBar(nav: NavHostController, current: String?) {
    val bar: @Composable (Modifier) -> Unit = { m ->
        TabBar(barTabs, tabs.indexOfFirst { it.route == current }, { nav.navigateTab(tabs[it].route) }, m)
    }
    if (Look.flat) {
        Column(Modifier.fillMaxWidth().background(Palette.NavBar)) {
            if (!Look.dark) Hairline()
            bar(Modifier.fillMaxWidth().height(64.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    } else {
        Box(Modifier.fillMaxWidth().background(fade()).padding(start = CardGap, end = CardGap, top = 14.dp, bottom = 10.dp).navigationBarsPadding()) {
            Box(Modifier.lift(height = 10.dp).background(Palette.NavBar, PanelShape).padding(horizontal = 5.dp)) {
                bar(Modifier.fillMaxWidth().height(64.dp))
            }
        }
    }
}
