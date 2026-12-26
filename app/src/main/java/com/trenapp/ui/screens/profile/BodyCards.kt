package com.trenapp.ui.screens.profile

import com.trenapp.i18n.I18n
import com.trenapp.i18n.percent
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.BodyAssessment
import com.trenapp.domain.BodyAssessor
import com.trenapp.domain.BodyChange
import com.trenapp.domain.BodyMeasure
import com.trenapp.domain.BodySite
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.SiteChange
import com.trenapp.domain.formatKg
import com.trenapp.domain.latest
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.FigureText
import com.trenapp.ui.components.FitTitle
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.HeadLine
import com.trenapp.ui.components.LabelColumn
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.WaistPortrait
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.screens.fasting.rememberNow
import com.trenapp.ui.screens.nutrition.Nutrient
import com.trenapp.ui.screens.nutrition.OpenArrow
import com.trenapp.ui.screens.progress.weighIns
import com.trenapp.ui.theme.Figure
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private val dayMonth get() = DateTimeFormatter.ofPattern("d MMMM", I18n.locale)

internal fun measureDay(day: Long, today: Long): String = when (day) {
    today -> t("сегодня")
    today - 1 -> t("вчера")
    else -> LocalDate.ofEpochDay(day).format(dayMonth)
}

/** «−3», «+0,9»: на сколько изменилось. */
internal fun signedCm(v: Double): String = if (v == 0.0) "0" else (if (v > 0) "+" else "−") + formatKg(abs(v))

/** Замеры и то, что по ним и анкете можно сказать. */
internal class BodyData(val measures: List<BodyMeasure>, val last: Map<BodySite, Double>, val view: BodyAssessment, val conclusion: String?, val today: Long)

/** null, пока замеры читаются. */
@Composable
internal fun rememberBody(profile: UserProfile): BodyData? {
    val body = appContainer().body
    val loaded by body.measures.collectAsStateWithLifecycle(initialValue = null)
    val weights by body.weights.collectAsStateWithLifecycle(initialValue = null)
    val today = rememberNow(60_000).toLocalDate().toEpochDay()
    val measures = loaded ?: return null
    val points = weights ?: return null
    return remember(profile, measures, points, today) {
        val last = measures.latest()
        val adult = profile.age >= BodyAssessor.ADULT
        BodyData(
            measures = measures,
            last = last,
            view = BodyAssessor.assess(profile, last[BodySite.WAIST]),
            conclusion = if (adult) BodyChange.conclusion(measures, points.weighIns(), today, NutritionCalculator.fragile(profile) != null) else null,
            today = today,
        )
    }
}

/** Какая шторка замеров открыта. Живёт вместе со страницей: случайно закрытая набранного не теряет. */
internal class BodySheetsState {
    /** Правка старого дня новым замерам не мешает. */
    private val fresh = MeasureForm()
    private val fix = MeasureForm()
    var writing by mutableStateOf<MeasureForm?>(null)
    var site by mutableStateOf<BodySite?>(null)
    var meaning by mutableStateOf(false)

    fun write(today: Long) {
        fresh.start(LocalDate.ofEpochDay(today))
        writing = fresh
    }

    fun edit(day: Long) {
        fix.edit(LocalDate.ofEpochDay(day))
        writing = fix
    }
}

@Composable
internal fun BodySheets(state: BodySheetsState, data: BodyData, profile: UserProfile) {
    val body = appContainer().body
    val scope = rememberCoroutineScope()
    state.writing?.let { form ->
        MeasureSheet(
            sex = profile.sex,
            measures = data.measures,
            form = form,
            onSave = { day, values -> scope.launch { body.logMeasures(day, values) } },
            onDelete = { day -> scope.launch { body.deleteMeasures(day) } },
            onDismiss = { state.writing = null },
        )
    }
    state.site?.let { site -> SiteSheet(site, data.measures, data.today, onEdit = state::edit, onDismiss = { state.site = null }) }
    if (state.meaning) MeaningSheet(data.view, profile) { state.meaning = false }
}

/**
 * Оценка тела: вывод и числа слева, фигура с лентой на талии справа. Объяснения — за строкой внизу.
 * @param shown страница на экране, а не готовится по соседству
 */
@Composable
internal fun BodyCard(data: BodyData, profile: UserProfile, picture: ImageBitmap?, shown: Boolean, onMeaning: () -> Unit) {
    val view = data.view
    val adult = profile.age >= BodyAssessor.ADULT
    Slab(top = 18.dp, bottom = 8.dp) {
        Box(Modifier.fillMaxWidth()) {
            WaistPortrait(picture, measured = (BodySite.WAIST in data.last).takeIf { adult }, shown, TEXT_SHARE, Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth(TEXT_SHARE).heightIn(min = 264.dp).padding(bottom = 18.dp)) {
                FitTitle(view.title, MaterialTheme.typography.titleLarge, maxLines = 5)
                view.ratio100?.let { Reading(ratioText(it), t("талия к росту, хорошо до 0,5"), view.ratioTone) }
                view.fat?.let { Reading(percent("${it.first}–${it.last}"), t("жира, примерно"), BodyAssessment.Tone.FINE) }
                view.bmi?.let {
                    val usual = when {
                        view.weights == null -> ""
                        view.bmiTone == BodyAssessment.Tone.LESS -> t(", обычно от 18,5")
                        else -> t(", обычно до 25")
                    }
                    Reading(bmiText(it), t("ИМТ{0}", usual), view.bmiTone)
                }
                // Без талии чисел мало, зато есть что посоветовать.
                if (view.ratio100 == null) {
                    Text(view.text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
        Hairline()
        ListRow(title = t("Что это значит"), onClick = onMeaning)
    }
}

/** Доля ширины под текст: остальное занимает фигура. */
private const val TEXT_SHARE = 0.54f

private fun ratioText(r: Int): String = if (r < 100) "0${I18n.comma}%02d".format(r) else formatKg(r / 100.0)

private fun bmiText(v: Double): String = "%.1f".format(Locale.ROOT, v).replace('.', I18n.comma)

/** Цвет только у того, что вышло за обычное: синий — меньше, оранжевый — больше, как в календаре. */
@Composable
private fun toneColor(tone: BodyAssessment.Tone, usual: Color): Color = when (tone) {
    BodyAssessment.Tone.LESS -> Nutrient.PROTEIN.line
    BodyAssessment.Tone.FINE -> usual
    BodyAssessment.Tone.MORE -> Palette.Fat
}

/** Число крупно и под ним, что это. */
@Composable
private fun Reading(value: String, note: String, tone: BodyAssessment.Tone) {
    Column(Modifier.padding(top = 14.dp).semantics(mergeDescendants = true) {}) {
        FigureText(value, Figure.calm.copy(fontSize = 28.sp, lineHeight = 32.sp), color = toneColor(tone, Palette.Big))
        Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

/** Число и что оно значит. */
@Composable
private fun Fact(label: String, value: String, note: String, tone: BodyAssessment.Tone) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) {}) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            modifier = Modifier.alignByBaseline().widthIn(min = LabelColumn * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).padding(end = 10.dp),
        )
        Column(Modifier.weight(1f).alignByBaseline()) {
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                color = toneColor(tone, Palette.Ivory),
            )
            if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}

/** Последние замеры коротким списком. Нажатие на место открывает, как оно менялось. */
@Composable
internal fun MeasuresCard(data: BodyData, lime: Boolean, onOpen: (BodySite) -> Unit, onWrite: () -> Unit) {
    val measures = data.measures
    // Соседи стоят на полосе: в ровном виде замеры лежат на листе между ними.
    Block(top = 22.dp, bottom = 24.dp, cardTop = 18.dp, cardBottom = 18.dp) {
        val day = measures.lastOrNull()?.day
        // Меряют не всё сразу: общая дата верна, только если все числа одного дня.
        val same = day != null && data.last.keys.all { s -> measures.last { s in it.cm }.day == day }
        HeadLine(t("Замеры"), if (day == null) "" else if (same) t("{0}, см", measureDay(day, data.today)) else t("последние, см"), MaterialTheme.typography.titleLarge)
        val note = if (measures.isEmpty()) t("Хватит и одной талии: по ней оценка станет точнее. Остальное покажет, где тело меняется.").takeIf { data.view.bmi != null } else data.conclusion
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp))
        if (data.last.isNotEmpty()) SiteGrid(data, onOpen, Modifier.padding(top = 8.dp))
        // Если с разных дней, срок виден у самого места.
        val since = remember(data) { data.last.keys.mapNotNull { BodyChange.of(measures, it) }.filter { it.real }.map { it.from }.distinct().singleOrNull() }
        if (since != null) {
            Text(t("Разница с {0}", LocalDate.ofEpochDay(since).format(dayMonth)), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 8.dp))
        }
        val button = Modifier.padding(top = 14.dp).fillMaxWidth()
        if (lime) PillButton(t("Записать замеры"), onWrite, button) else TonalButton(t("Записать замеры"), onWrite, button)
    }
}

/** Место, его последнее число и насколько оно изменилось; пустая разница — в пределах ошибки ленты. */
private class SiteCell(val site: BodySite, val value: String, val diff: String, val said: String)

/** Два столбца, если самая длинная строка в половину карточки помещается, иначе один. */
@Composable
private fun SiteGrid(data: BodyData, onOpen: (BodySite) -> Unit, modifier: Modifier) {
    val cells = remember(data) {
        data.last.map { (site, cm) ->
            val change = BodyChange.of(data.measures, site)
            val told = changeText(change, data.measures.last { site in it.cm }.day, data.today)
            SiteCell(site, formatKg(cm), change?.takeIf { it.real }?.let { signedCm(it.diff) }.orEmpty(), t("{0}: {1} сантиметров. {2}", site.title, formatKg(cm), told))
        }
    }
    val measurer = rememberTextMeasurer()
    val type = MaterialTheme.typography
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val half = constraints.maxWidth / 2f - with(density) { ColumnGap.toPx() / 2 }
        val two = remember(cells, type, density, half) {
            fun wide(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width
            cells.size > 1 && cells.maxOf { wide(it.site.title, type.bodyMedium) + wide(it.value, type.titleSmall) + wide(it.diff, type.bodySmall) } +
                with(density) { CellGaps.toPx() } <= half
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
            (if (two) cells.chunked((cells.size + 1) / 2) else listOf(cells)).forEach { column ->
                Column(Modifier.weight(1f)) {
                    column.forEachIndexed { i, c ->
                        if (i > 0) Hairline()
                        SiteRow(c) { onOpen(c.site) }
                    }
                }
            }
        }
    }
}

private val ColumnGap = 26.dp

/** Просветы в строке и стрелка. */
private val CellGaps = 36.dp

@Composable
private fun SiteRow(c: SiteCell, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().wideClick(onClick = onOpen).heightIn(min = 46.dp).clearAndSetSemantics { contentDescription = c.said },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(c.site.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 1, modifier = Modifier.weight(1f))
        Text(c.value, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        if (c.diff.isNotEmpty()) Text(c.diff, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(start = 6.dp))
        Box(Modifier.padding(start = 4.dp)) { OpenArrow() }
    }
}

internal fun changeText(c: SiteChange?, day: Long, today: Long): String = when {
    c == null -> t("Пока один замер, {0}", measureDay(day, today))
    c.diff == 0.0 -> t("Без изменений с {0}", LocalDate.ofEpochDay(c.from).format(dayMonth))
    // Меньше ошибки ленты: само число — в списке замеров.
    !c.real -> t("Почти без изменений с {0}", LocalDate.ofEpochDay(c.from).format(dayMonth))
    else -> t("{0}\u00A0см с {1}", signedCm(c.diff), LocalDate.ofEpochDay(c.from).format(dayMonth))
}

/** Вывод подробнее, что значит каждое число, а ниже формулы, точность и кому всё это не подходит. */
@Composable
private fun MeaningSheet(view: BodyAssessment, profile: UserProfile, onDismiss: () -> Unit) {
    val adult = profile.age >= BodyAssessor.ADULT
    val parts = listOfNotNull(
        (t("Талия к росту") to t("Талию делим на рост. До 0,5 хорошо, от 0,5 до 0,6 её полезно уменьшать, от 0,6 стоит проверить давление и сахар. " +
            "Границы одни для мужчин и женщин и подходят тем, у кого много мышц. Их использует британский институт здоровья NICE.")).takeIf { adult },
        (t("ИМТ") to t("Вес делим на квадрат роста. Мышцы от жира он не отличает и у тренированных часто завышен, поэтому талия важнее. " +
            "Для выходцев из Азии, Африки и с Ближнего Востока граница ниже: 23 вместо 25.")).takeIf { adult },
        (t("Жир") to t("Прикидка по талии и весу. Формулу вывели на 1900 военных и сверили со сканером. Примерно у каждого третьего настоящее число " +
            "за пределами промежутка, поэтому следите за сантиметрами, а не за процентами.")).takeIf { adult },
        t("Замеры") to t("Лента в своих руках ошибается: в талии, тазе и груди до 3 см, в руке и ноге до полутора. Талию хватит мерить раз в две недели, " +
            "остальное раз в месяц, в одно и то же время дня."),
        t("Когда оценка не подходит") to t("Во время беременности и кормления, до 18 лет и при болезнях, которые меняют вес. " +
            "Это расчёт по формулам, а не диагноз: если что-то беспокоит, спросите врача."),
    )
    AppSheet(onDismiss) {
        Text(view.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(view.text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        view.ratio100?.let {
            Fact(t("Талия к росту"), ratioText(it), t("хорошо меньше 0,5, для вас это талия до {0}\u00A0см", formatKg(profile.heightCm / 2.0)), view.ratioTone)
        }
        view.bmi?.let {
            val range = view.weights?.let { w -> t(", при вашем росте это {0}–{1}\u00A0кг", w.first, w.last) } ?: t(", а после 65 лет и немного больше")
            Fact(t("ИМТ"), bmiText(it), t("обычно 18,5–24,9{0}", range), view.bmiTone)
        }
        view.fat?.let { fat ->
            val lean = view.lean?.let { t("без жира {0}–{1}\u00A0кг: мышцы, кости, вода", it.first, it.last) }.orEmpty()
            Fact(t("Жир"), percent("${fat.first}–${fat.last}"), lean, BodyAssessment.Tone.FINE)
        }
        Text(t("Как это посчитано"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(top = 28.dp))
        parts.forEach { (title, text) ->
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
