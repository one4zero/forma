package com.trenapp.ui.screens.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.FastSettings
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.NutritionTargets
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.LabelColumn
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.Slab
import com.trenapp.ui.screens.fasting.rememberFastSettings
import com.trenapp.ui.screens.nutrition.fmt1
import com.trenapp.ui.screens.onboarding.OnboardingViewModel
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.screens.training.ProgramOutdatedCard
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Куда ведут пункты «Профиля». */
class ProfileLinks(
    val edit: () -> Unit,
    val overview: () -> Unit,
    val training: () -> Unit,
    val pulse: () -> Unit,
    val fasting: () -> Unit,
    val data: () -> Unit,
    val about: () -> Unit,
)

/**
 * Кто вы, сколько вам нужно в день и на что рассчитан план, а ниже настройки: по пункту на тему,
 * и под каждым видно, как он настроен сейчас.
 */
@Composable
fun ProfileScreen(links: ProfileLinks) {
    val container = appContainer()
    val loaded by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    // Пока анкета читается, чужие значения по умолчанию не показываем.
    val profile = loaded ?: return

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = 28.dp),
    ) {
        item(key = "who") { Who(profile, links.edit) }
        item(key = "outdated") { ProgramOutdatedCard(onRebuilt = links.overview, modifier = Modifier.padding(bottom = 20.dp)) }
        item(key = "norm") { Norm(NutritionCalculator.targets(profile)) }
        item(key = "plan") { Plan(profile) }
        item(key = "settings") { Settings(profile, links) }
    }
}

@Composable
private fun Who(profile: UserProfile, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(profile.name.ifBlank { "Профиль" }, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
            Text(
                "${if (profile.sex == Sex.MALE) "Мужчина" else "Женщина"}, ${profile.age} ${yearsWord(profile.age)}, " +
                    "${profile.heightCm}\u00A0см, ${OnboardingViewModel.formatWeight(profile.weightKg)}\u00A0кг",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        HeaderButton("Изменить", onEdit)
    }
}

/** Сколько нужно в день: калории крупно, остальное рядом. */
@Composable
private fun Norm(t: NutritionTargets) {
    Slab(top = 18.dp, bottom = 18.dp) {
        Text("Норма на день", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Row(Modifier.padding(top = 2.dp)) {
            FigureText("${t.kcal}", Figure.calm, Modifier.weight(1f, fill = false).alignByBaseline())
            Text("ккал", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.alignByBaseline().padding(start = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            listOf("${t.protein} г" to "белки", "${t.fat} г" to "жиры", "${t.carbs} г" to "углеводы").forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
        Text(
            "Вода ${fmt1(t.waterMl / 1000.0)}\u00A0л, клетчатка ${t.fiber}\u00A0г",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** На что рассчитаны норма и программа. */
@Composable
private fun Plan(profile: UserProfile) {
    Column(Modifier.padding(top = 22.dp, bottom = 24.dp)) {
        Text("План", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
        PlanLine("Цель", profile.goal.title)
        PlanLine("График", "${profile.daysPerWeek} ${daysWord(profile.daysPerWeek)} в неделю, ${ProgramAdvisor.splitName(profile.daysPerWeek).lowercase().replace(" / ", "\u00A0/\u00A0")}")
        PlanLine("Опыт", profile.experience.title)
        PlanLine("Активность", profile.activity.title)
    }
}

@Composable
private fun PlanLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            maxLines = 1,
            modifier = Modifier.alignByBaseline().widthIn(min = LabelColumn * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).padding(end = 8.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f).alignByBaseline())
    }
}

@Composable
private fun Settings(profile: UserProfile, links: ProfileLinks) {
    val container = appContainer()
    val signals by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    val problem = rememberSignalStatus()?.let(::signalProblem)
    val device by container.profileStore.hrDevice.collectAsStateWithLifecycle(initialValue = "" to "")
    var watch by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { watch = container.healthPulse.granted() }
    }
    val fast = rememberFastSettings()

    Slab(top = 20.dp, bottom = 8.dp) {
        Text("Настройки", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
        ListRow(
            title = "Тренировка",
            subtitle = problem ?: "Отдых ${restLabel(profile.restTimerSec)}, ${signalsText(signals.first, signals.second)}",
            subtitleColor = if (problem != null) Palette.Fat else Palette.TextSecondary,
            onClick = links.training,
        )
        Hairline()
        ListRow(title = "Пульс", subtitle = pulseText(device.second, watch), onClick = links.pulse)
        Hairline()
        ListRow(title = "Пост", subtitle = fastingText(fast), onClick = links.fasting)
        Hairline()
        ListRow(title = "Данные", subtitle = "Резервная копия, выгрузка для ИИ и Excel", onClick = links.data)
        Hairline()
        ListRow(title = "О приложении", subtitle = "FORMA ${rememberVersionName()}", onClick = links.about)
    }
}

/** Что мешает сигналу об отдыхе, одной строкой; null — всё в порядке. */
internal fun signalProblem(s: SignalStatus): String? = when {
    !s.notifications -> "Уведомления выключены: сигнал об отдыхе не придёт"
    !s.restChannel -> "Сигнал конца отдыха выключен в уведомлениях"
    !s.batteryOk -> "Телефон может задержать сигнал об отдыхе"
    else -> null
}

internal fun signalsText(sound: Boolean, vibration: Boolean): String = when {
    sound && vibration -> "звук и вибрация"
    sound -> "звук без вибрации"
    vibration -> "вибрация без звука"
    else -> "без звука и вибрации"
}

internal fun pulseText(sensor: String, watch: Boolean): String = when {
    sensor.isNotBlank() && watch -> "$sensor и часы"
    sensor.isNotBlank() -> sensor
    watch -> "Часы через Health Connect"
    else -> "Подключить часы или нагрудный датчик"
}

private fun fastingText(fast: FastSettings): String {
    val today = LocalDate.now().toEpochDay()
    val days = buildList {
        if (fast.isFastDay(today)) add("сегодня пост")
        if (fast.weekdays.isNotEmpty()) {
            add(
                DayOfWeek.entries.filter { it in fast.weekdays }
                    .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("ru")) },
            )
        }
        fast.periods.firstOrNull { it.end >= today }?.let { add(it.name.ifBlank { "период" }) }
    }
    return when {
        !fast.anyFasting -> "Сухур и ифтар по вашему городу, еда и тренировки под пост"
        days.isEmpty() -> fast.city?.name ?: "Город не выбран"
        else -> listOfNotNull(fast.city?.name, days.joinToString(", ")).joinToString(": ")
    }
}

private fun yearsWord(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> "год"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "года"
    else -> "лет"
}
