package com.trenapp.ui.screens.training

import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.model.Accent
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.Setup
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.FilterPill
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette

/** Что выбирают перед сборкой программы. */
internal data class SetupChoice(val place: TrainPlace, val gear: Set<HomeGear>, val accent: Accent, val days: Int) {
    fun into(p: UserProfile) = p.copy(place = place, gear = gear, accent = accent, daysPerWeek = days)

    companion object {
        fun of(p: UserProfile) = SetupChoice(p.place, p.gear, p.accent, p.daysPerWeek)

        val Saver = listSaver<SetupChoice, String>(
            save = { c -> listOf(c.place.name, c.accent.name, "${c.days}") + c.gear.map { it.name } },
            restore = { v -> SetupChoice(TrainPlace.valueOf(v[0]), v.drop(3).map(HomeGear::valueOf).toSet(), Accent.valueOf(v[1]), v[2].toInt()) },
        )
    }
}

/** «для дома». */
internal fun forPlace(place: TrainPlace): String = if (place == TrainPlace.HOME) t("для дома") else t("для зала")

/** «Дом: гантели, резинка» или «Зал». */
internal fun placeText(place: TrainPlace, gear: Set<HomeGear>): String =
    if (place == TrainPlace.HOME) "${place.title}: ${ProgramFit.gearText(gear)}" else place.title

@Composable
private fun FieldTitle(text: String, top: Boolean = true) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = if (top) 20.dp else 0.dp, bottom = 10.dp))
}

@Composable
private fun FieldNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 8.dp))
}

/** Снаряжение дома: можно отметить несколько. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GearPills(gear: Set<HomeGear>, onChange: (Set<HomeGear>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeGear.entries.forEach { g -> FilterPill(g.title, g in gear, { onChange(if (g in gear) gear - g else gear + g) }) }
    }
    FieldNote(
        if (gear.isEmpty()) {
            t("Отметьте, что есть. Без снаряжения хватит своего веса, рюкзака с водой, стула и стены.")
        } else {
            t("Гирю считайте гантелью. Рюкзак с водой, стул и стена пригодятся тоже.")
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentPills(accent: Accent, onChange: (Accent) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Accent.entries.forEach { a -> FilterPill(a.short, a == accent, { onChange(a) }) }
    }
    FieldNote(
        when (accent) {
            Accent.EVEN -> t("Всем мышцам поровну.")
            Accent.LOWER -> t("Больше работы на ноги и ягодицы, мелких упражнений на верх меньше.")
            Accent.UPPER -> t("Больше работы на грудь, спину, плечи и руки, мелких упражнений на ноги меньше.")
        },
    )
}

/** Место, снаряжение, акцент и число тренировок. Одни и те же поля в карточке первой сборки и на листе пересборки. */
@Composable
internal fun SetupFields(c: SetupChoice, onChange: (SetupChoice) -> Unit) {
    Column {
        FieldTitle(t("Где тренируетесь"), top = false)
        SegmentedPills(TrainPlace.entries.map { it.title }, c.place.ordinal, { onChange(c.copy(place = TrainPlace.entries[it])) }, Modifier.fillMaxWidth())
        if (c.place == TrainPlace.HOME) {
            FieldTitle(t("Что есть дома"))
            GearPills(c.gear) { onChange(c.copy(gear = it)) }
        }
        FieldTitle(t("Акцент"))
        AccentPills(c.accent) { onChange(c.copy(accent = it)) }
        FieldTitle(t("Тренировок в неделю"))
        DaysPicker(c.days) { onChange(c.copy(days = it)) }
        FieldNote(t("Схема «{0}»", tr(ProgramAdvisor.splitName(c.days, Setup(c.place, c.gear, c.accent)))))
    }
}

/**
 * Пересборка программы. Под то же место прежняя заменяется, под другое откладывается, и здесь же её можно вернуть.
 *
 * @param saved отложенная программа для другого места
 */
@Composable
internal fun SetupSheet(
    profile: UserProfile,
    current: ProgramEntity,
    saved: ProgramEntity?,
    onDismiss: () -> Unit,
    onBuild: (UserProfile) -> Unit,
    onBringBack: (ProgramEntity, Set<HomeGear>) -> Unit,
) {
    val now = ProgramFit.placeOf(current)
    var c by rememberSaveable(stateSaver = SetupChoice.Saver) { mutableStateOf(SetupChoice.of(profile)) }
    val back = saved?.takeIf { ProgramFit.placeOf(it) == c.place }
    AppSheet(
        onDismiss,
        bottom = { close ->
            PillButton(if (back != null) t("Собрать новую") else t("Собрать программу"), { close { onBuild(c.into(profile)) } }, Modifier.fillMaxWidth())
        },
    ) { close ->
        Text(t("Пересобрать программу"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(18.dp))
        SetupFields(c) { c = it }
        Text(
            when {
                back != null -> t("Прежняя программа {0} сохранена вместе с вашими правками. Новая займёт её место.", forPlace(c.place))
                c.place != now -> t("Программа {0} не пропадёт: вернуть её можно будет здесь же.", forPlace(now))
                else -> t("Текущая программа и ваши правки в ней заменятся новой. История тренировок останется.")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 20.dp),
        )
        if (back != null) {
            TonalButton(t("Вернуть прежнюю"), { close { onBringBack(back, c.gear) } }, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}
