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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import com.trenapp.ui.components.HeadLine
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.LabelColumn
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.MeasureFigure
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.rememberMeasurePicture
import com.trenapp.ui.screens.nutrition.Nutrient
import com.trenapp.ui.screens.fasting.rememberNow
import com.trenapp.ui.screens.progress.weighIns
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

internal fun measureDay(day: Long, today: Long): String = when (day) {
    today -> "сегодня"
    today - 1 -> "вчера"
    else -> LocalDate.ofEpochDay(day).format(dayMonth)
}

/** «−3», «+0,9»: на сколько изменилось. */
internal fun signedCm(v: Double): String = if (v == 0.0) "0" else (if (v > 0) "+" else "−") + formatKg(abs(v))

/**
 * Вкладка «Тело»: что говорят рост, вес и талия, фигура с замерами и как они менялись.
 * @param shown вкладка на экране, а не готовится по соседству
 */
@Composable
internal fun BodyPage(profile: UserProfile, shown: Boolean) {
    val body = appContainer().body
    val scope = rememberCoroutineScope()
    val loaded by body.measures.collectAsStateWithLifecycle(initialValue = null)
    val weights by body.weights.collectAsStateWithLifecycle(initialValue = null)
    val today = rememberNow(60_000).toLocalDate().toEpochDay()
    // Живут вместе со вкладкой: случайно закрытая шторка набранного не теряет. Правка старого дня новым замерам не мешает.
    val fresh = remember { MeasureForm() }
    val fix = remember { MeasureForm() }
    var writing by remember { mutableStateOf<MeasureForm?>(null) }
    var how by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<BodySite?>(null) }
    val measures = loaded ?: return
    val weighIns = weights?.weighIns() ?: return

    val last = remember(measures) { measures.latest() }
    val view = remember(profile, last) { BodyAssessor.assess(profile, last[BodySite.WAIST]) }
    // Выше списка: иначе после прокрутки туда и обратно фигура собиралась бы заново.
    val picture = rememberMeasurePicture()
    val adult = profile.age >= BodyAssessor.ADULT

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd(28.dp))) {
        item(key = "verdict") { Verdict(view, profile.heightCm) { how = true } }
        item(key = "figure") {
            Slab(top = 18.dp, bottom = 20.dp) {
                HeadLine("Замеры", measures.lastOrNull()?.let { "${measureDay(it.day, today)}, см" }.orEmpty(), MaterialTheme.typography.titleLarge)
                if (measures.isEmpty()) {
                    Text(
                        "Хватит и одной талии: по ней оценка станет точнее. Остальное покажет, где тело меняется.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                MeasureFigure(picture, last, shown, Modifier.padding(top = 18.dp, bottom = 20.dp))
                PillButton("Записать замеры", { fresh.start(LocalDate.ofEpochDay(today)); writing = fresh }, Modifier.fillMaxWidth())
            }
        }
        // Пока у каждого места по одному числу, список повторил бы фигуру.
        if (BodySite.entries.any { BodyChange.of(measures, it) != null }) {
            item(key = "changes") {
                Changes(measures, last, today, if (adult) BodyChange.conclusion(measures, weighIns, today, NutritionCalculator.fragile(profile) != null) else null) { open = it }
            }
        }
    }

    writing?.let { form ->
        MeasureSheet(
            sex = profile.sex,
            measures = measures,
            form = form,
            onSave = { day, values -> scope.launch { body.logMeasures(day, values) } },
            onDelete = { day -> scope.launch { body.deleteMeasures(day) } },
            onDismiss = { writing = null },
        )
    }
    open?.let { site ->
        SiteSheet(
            site = site,
            measures = measures,
            today = today,
            onEdit = { day -> fix.edit(LocalDate.ofEpochDay(day)); writing = fix },
            onDismiss = { open = null },
        )
    }
    if (how) HowSheet(adult) { how = false }
}

@Composable
private fun Verdict(view: BodyAssessment, heightCm: Int, onHow: () -> Unit) {
    Block(top = 18.dp, bottom = 8.dp, cardBottom = 6.dp) {
        Text(view.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(view.text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        view.ratio100?.let {
            Fact("Талия к росту", "0,%02d".format(it).takeIf { _ -> it < 100 } ?: formatKg(it / 100.0), "хорошо меньше 0,5, для вас это талия до ${formatKg(heightCm / 2.0)}\u00A0см", view.ratioTone)
        }
        view.bmi?.let {
            val range = view.weights?.let { w -> ", при вашем росте это ${w.first}–${w.last}\u00A0кг" } ?: ", а после 65 лет и немного больше"
            Fact("ИМТ", "%.1f".format(Locale.ROOT, it).replace('.', ','), "обычно 18,5–24,9$range", view.bmiTone)
        }
        view.fat?.let { fat ->
            val lean = view.lean?.let { "без жира ${it.first}–${it.last}\u00A0кг: мышцы, кости, вода" }.orEmpty()
            Fact("Жир", "${fat.first}–${fat.last}\u00A0%", lean, BodyAssessment.Tone.FINE)
        }
        Hairline(Modifier.padding(top = 12.dp))
        ListRow(title = "Как это посчитано", onClick = onHow)
    }
}

/** Число и что оно значит. Цвет только у того, что вышло за обычное: синий — меньше, оранжевый — больше, как в календаре. */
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
                color = when (tone) {
                    BodyAssessment.Tone.LESS -> Nutrient.PROTEIN.line
                    BodyAssessment.Tone.FINE -> Palette.Ivory
                    BodyAssessment.Tone.MORE -> Palette.Fat
                },
            )
            if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}

@Composable
private fun Changes(measures: List<BodyMeasure>, last: Map<BodySite, Double>, today: Long, conclusion: String?, onOpen: (BodySite) -> Unit) {
    Block(top = 22.dp, bottom = 8.dp, cardBottom = 6.dp) {
        Text("Как менялось", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        if (conclusion != null) {
            Text(conclusion, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
        }
        last.entries.forEachIndexed { i, (site, cm) ->
            if (i > 0) Hairline()
            ListRow(
                title = site.title,
                subtitle = changeText(BodyChange.of(measures, site), measures.last { site in it.cm }.day, today),
                trailing = "${formatKg(cm)}\u00A0см",
                onClick = { onOpen(site) },
            )
        }
    }
}

private fun changeText(c: SiteChange?, day: Long, today: Long): String = when {
    c == null -> "Пока один замер, ${measureDay(day, today)}"
    c.diff == 0.0 -> "Без изменений с ${LocalDate.ofEpochDay(c.from).format(dayMonth)}"
    // Меньше ошибки ленты: само число — в списке замеров.
    !c.real -> "Почти без изменений с ${LocalDate.ofEpochDay(c.from).format(dayMonth)}"
    else -> "${signedCm(c.diff)}\u00A0см с ${LocalDate.ofEpochDay(c.from).format(dayMonth)}"
}

/** Формулы, точность и кому всё это не подходит. */
@Composable
private fun HowSheet(adult: Boolean, onDismiss: () -> Unit) {
    val parts = listOfNotNull(
        ("Талия к росту" to "Талию делим на рост. До 0,5 хорошо, от 0,5 до 0,6 её полезно уменьшать, от 0,6 стоит проверить давление и сахар. " +
            "Границы одни для мужчин и женщин и подходят тем, у кого много мышц. Их использует британский институт здоровья NICE.").takeIf { adult },
        ("ИМТ" to "Вес делим на квадрат роста. Мышцы от жира он не отличает и у тренированных часто завышен, поэтому талия важнее. " +
            "Для выходцев из Азии, Африки и с Ближнего Востока граница ниже: 23 вместо 25.").takeIf { adult },
        ("Жир" to "Прикидка по талии и весу. Формулу вывели на 1900 военных и сверили со сканером. Примерно у каждого третьего настоящее число " +
            "за пределами промежутка, поэтому следите за сантиметрами, а не за процентами.").takeIf { adult },
        "Замеры" to "Лента в своих руках ошибается: в талии, тазе и груди до 3 см, в руке и ноге до полутора. Талию хватит мерить раз в две недели, " +
            "остальное раз в месяц, в одно и то же время дня.",
        "Когда оценка не подходит" to "Во время беременности и кормления, до 18 лет и при болезнях, которые меняют вес. " +
            "Это расчёт по формулам, а не диагноз: если что-то беспокоит, спросите врача.",
    )
    AppSheet(onDismiss) {
        Text("Как это посчитано", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        parts.forEach { (title, text) ->
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
