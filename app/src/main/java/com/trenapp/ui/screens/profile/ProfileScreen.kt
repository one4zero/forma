package com.trenapp.ui.screens.profile

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.FastSettings
import com.trenapp.domain.NoDeficit
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.NutritionTargets
import com.trenapp.data.model.Accent
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.Setup
import com.trenapp.ui.screens.training.placeText
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.SectionPages
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.LabelColumn
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.Slab
import com.trenapp.ui.screens.fasting.rememberFastSettings
import com.trenapp.ui.screens.nutrition.fmt1
import com.trenapp.ui.screens.onboarding.OnboardingViewModel
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.components.rememberMeasurePicture
import com.trenapp.ui.screens.training.ProgramOutdatedCard
import com.trenapp.ui.screens.training.rememberOutdated
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.LookMode
import com.trenapp.ui.theme.LookStyle
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Куда ведут пункты «Профиля». */
class ProfileLinks(
    val edit: () -> Unit,
    val account: () -> Unit,
    val overview: () -> Unit,
    val training: () -> Unit,
    val pulse: () -> Unit,
    val fasting: () -> Unit,
    val data: () -> Unit,
    val about: () -> Unit,
)

/**
 * Два раздела: вы, то есть оценка тела, замеры, норма на день и план; настройки, по пункту на тему, и под каждым видно,
 * как он настроен сейчас.
 *
 * @param section 0 — профиль, 1 — настройки
 */
@Composable
fun ProfileScreen(section: Int, onSection: (Int) -> Unit, links: ProfileLinks) {
    val container = appContainer()
    val loaded by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    // Пока анкета читается, чужие значения по умолчанию не показываем.
    val profile = loaded ?: return

    // Разделов было три: место, сохранённое до обновления, может указывать на третий.
    val open = section.coerceIn(0, 1)
    SectionPages(listOf(t("Профиль"), t("Настройки")), open, onSection) { page ->
        if (page == 0) You(profile, links, shown = open == 0) else LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd(28.dp)),
        ) {
            if (container.account.available) item(key = "account") { AccountRow(links.account) }
            item(key = "theme") { ThemeChoice() }
            item(key = "topics") { Topics(profile, links) }
            item(key = "app") { AppRows(links) }
        }
    }
}

@Composable
private fun You(profile: UserProfile, links: ProfileLinks, shown: Boolean) {
    val body = rememberBody(profile) ?: return
    val sheets = remember { BodySheetsState() }
    // Выше списка: иначе после прокрутки туда и обратно фигура собиралась бы заново.
    val picture = rememberMeasurePicture()
    val outdated = rememberOutdated() != null
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd(28.dp))) {
        item(key = "who") { Who(profile, links.edit) }
        item(key = "outdated") { ProgramOutdatedCard(onRebuilt = links.overview, modifier = Modifier.padding(bottom = onSheet(20.dp))) }
        item(key = "body") { BodyCard(body, profile, picture, shown) { sheets.meaning = true } }
        // Лаймовая кнопка на экране одна: пока предлагаем пересобрать программу, она там.
        item(key = "measures") { MeasuresCard(body, lime = !outdated, onOpen = { sheets.site = it }, onWrite = { sheets.write(body.today) }) }
        item(key = "norm") { Norm(NutritionCalculator.targets(profile), NutritionCalculator.noDeficit(profile)) }
        item(key = "plan") { Plan(profile) }
    }
    BodySheets(sheets, body, profile)
}

@Composable
private fun Who(profile: UserProfile, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = if (Look.flat) 16.dp else 4.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            val who = "${if (profile.sex == Sex.MALE) t("Мужчина") else t("Женщина")}, ${profile.age}\u00A0${yearsWord(profile.age)}"
            val size = t("{0}\u00A0см, {1}\u00A0кг", profile.heightCm, OnboardingViewModel.formatWeight(profile.weightKg))
            // «Профиль» уже написано на вкладке: без имени вторая такая же строка ни к чему.
            Text(profile.name.ifBlank { who }, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
            Text(
                if (profile.name.isBlank()) size else "$who, $size",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        HeaderButton(t("Изменить"), onEdit)
    }
}

/** Сколько нужно в день: калории крупно, остальное рядом. */
@Composable
private fun Norm(t: NutritionTargets, why: NoDeficit?) {
    Slab(top = 18.dp, bottom = 18.dp) {
        Text(t("Норма на день"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Row(Modifier.padding(top = 2.dp)) {
            FigureText("${t.kcal}", Figure.calm, Modifier.weight(1f, fill = false).alignByBaseline())
            Text(t("ккал"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.alignByBaseline().padding(start = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            listOf(t("{0} г", t.protein) to t("белки"), t("{0} г", t.fat) to t("жиры"), t("{0} г", t.carbs) to t("углеводы")).forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
        Text(
            t("Вода {0}\u00A0л, клетчатка {1}\u00A0г", fmt1(t.waterMl / 1000.0), t.fiber),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 12.dp),
        )
        if (why != null) {
            Text(
                when (why) {
                    NoDeficit.TEEN -> t("Без дефицита: до 18 лет есть меньше ради веса не стоит")
                    NoDeficit.LIGHT -> t("Без дефицита: вес и так ниже обычного для вашего роста")
                    NoDeficit.OLDER -> t("Без дефицита: после 65 лет худеть при таком весе не стоит")
                },
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** На что рассчитаны норма и программа. */
@Composable
private fun Plan(profile: UserProfile) {
    Block(top = 22.dp, bottom = 24.dp) {
        Text(t("План"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
        PlanLine(t("Цель"), profile.goal.title)
        PlanLine(t("График"), t("{0} {1} в неделю, {2}", profile.daysPerWeek, daysWord(profile.daysPerWeek), tr(ProgramAdvisor.splitName(profile.daysPerWeek, Setup.of(profile))).low().replace(" / ", "\u00A0/\u00A0")))
        PlanLine(t("Место"), placeText(profile.place, profile.gear))
        if (profile.accent != Accent.EVEN) PlanLine(t("Акцент"), profile.accent.title.cap())
        PlanLine(t("Опыт"), profile.experience.title)
        PlanLine(t("Активность"), profile.activity.title)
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
private fun AccountRow(onOpen: () -> Unit) {
    val account by appContainer().account.state.collectAsStateWithLifecycle()
    val email = account.email
    Slab(top = 8.dp, bottom = 8.dp) {
        ListRow(
            title = t("Аккаунт"),
            subtitle = when {
                email == null -> account.problem ?: t("Вход через Google: одни записи на всех телефонах")
                account.problem != null && !account.running -> syncText(account)
                else -> "$email\n${syncText(account)}"
            },
            subtitleColor = if (account.problem != null && !account.running) Palette.Fat else Palette.TextSecondary,
            onClick = onOpen,
        )
    }
}

/** Тренировка, пульс, пост: у каждой темы свой экран. */
@Composable
private fun Topics(profile: UserProfile, links: ProfileLinks) {
    val container = appContainer()
    val signals by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    val problem = rememberSignalStatus()?.let(::signalProblem)
    val device by container.profileStore.hrDevice.collectAsStateWithLifecycle(initialValue = "" to "")
    var watch by rememberSaveable { mutableStateOf(false) }
    // После переноса копии на новое приложение датчик выбран, а доступа к Bluetooth ещё нет.
    var sensorAllowed by remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sensorAllowed = container.heartRate.hasPermission()
            watch = container.healthPulse.granted()
        }
    }
    val fast = rememberFastSettings()

    Slab(top = 8.dp, bottom = 8.dp) {
        ListRow(
            title = t("Тренировка"),
            subtitle = problem ?: t("Отдых {0}, {1}", restLabel(profile.restTimerSec), signalsText(signals.first, signals.second)),
            subtitleColor = if (problem != null) Palette.Fat else Palette.TextSecondary,
            onClick = links.training,
        )
        Hairline()
        val blocked = device.first.isNotEmpty() && !sensorAllowed
        ListRow(
            title = t("Пульс"),
            subtitle = if (blocked) t("Нет доступа к Bluetooth: датчик не подключится") else pulseText(device.second, watch),
            subtitleColor = if (blocked) Palette.Fat else Palette.TextSecondary,
            onClick = links.pulse,
        )
        Hairline()
        ListRow(title = t("Пост"), subtitle = fastingText(fast), onClick = links.fasting)
    }
}

@Composable
private fun AppRows(links: ProfileLinks) {
    Block(top = 8.dp, bottom = 8.dp, cardTop = 8.dp, cardBottom = 8.dp) {
        LanguageRow()
        Hairline()
        ListRow(title = t("Данные"), subtitle = t("Резервная копия, выгрузка для ИИ и Excel"), onClick = links.data)
        Hairline()
        ListRow(title = t("О приложении"), subtitle = "KuwatUp ${rememberVersionName()}", onClick = links.about)
    }
}

/** Тема и вид меняются сразу, на этом же экране: видно, что выбрал. */
@Composable
private fun ThemeChoice() {
    val context = LocalContext.current
    Block(top = 18.dp, bottom = 20.dp, cardTop = 14.dp, cardBottom = 18.dp) {
        Text(t("Тема"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        SegmentedPills(
            options = LookMode.entries.map { it.title },
            selected = Look.mode.ordinal,
            onSelect = { Look.pick(context, LookMode.entries[it]) },
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(t("Вид"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 18.dp))
        SegmentedPills(
            options = LookStyle.entries.map { it.title },
            selected = Look.style.ordinal,
            onSelect = { Look.pick(context, LookStyle.entries[it]) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Что мешает сигналу об отдыхе, одной строкой; null — всё в порядке. */
internal fun signalProblem(s: SignalStatus): String? = when {
    !s.notifications -> t("Уведомления выключены: сигнал об отдыхе не придёт")
    !s.restChannel -> t("Сигнал конца отдыха выключен в уведомлениях")
    !s.batteryOk -> t("Телефон может задержать сигнал об отдыхе")
    else -> null
}

internal fun signalsText(sound: Boolean, vibration: Boolean): String = when {
    sound && vibration -> t("звук и вибрация")
    sound -> t("звук без вибрации")
    vibration -> t("вибрация без звука")
    else -> t("без звука и вибрации")
}

internal fun pulseText(sensor: String, watch: Boolean): String = when {
    sensor.isNotBlank() && watch -> t("{0} и часы", sensor)
    sensor.isNotBlank() -> sensor
    watch -> t("Часы через Health Connect")
    else -> t("Подключить часы или нагрудный датчик")
}

private fun fastingText(fast: FastSettings): String {
    val today = LocalDate.now().toEpochDay()
    val days = buildList {
        if (fast.isFastDay(today)) add(t("сегодня пост"))
        if (fast.weekdays.isNotEmpty()) {
            add(
                DayOfWeek.entries.filter { it in fast.weekdays }
                    .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, I18n.locale) },
            )
        }
        fast.periods.firstOrNull { it.end >= today }?.let { add(it.name.ifBlank { t("период") }) }
    }
    return when {
        !fast.anyFasting -> t("Сухур и ифтар по вашему городу, еда и тренировки под пост")
        days.isEmpty() -> fast.city?.name ?: t("Город не выбран")
        else -> listOfNotNull(fast.city?.name, days.joinToString(", ")).joinToString(": ")
    }
}

private fun yearsWord(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> t("год")
    n % 10 in 2..4 && n % 100 !in 12..14 -> t("года")
    else -> t("лет")
}
