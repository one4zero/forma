package com.trenapp.ui.screens.workout

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.i18n.uncap
import com.trenapp.ui.components.OnCard
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.WorkoutDigest
import com.trenapp.domain.formatKg
import com.trenapp.ui.components.DigestFigure
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ShareCard
import com.trenapp.ui.components.SharePart
import kotlinx.coroutines.launch
import com.trenapp.ui.screens.training.restLabel
import com.trenapp.ui.theme.DigestType
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.CardPad
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong

/** Числа и строки дайджеста: одни и те же на экране и на картинке. */
object DigestFacts {
    /** Число и подпись к нему: время, подходы, килограммы. */
    fun stats(r: WorkoutResult): List<Pair<String, String>> = listOfNotNull(
        "${r.durationMin}" to t("мин"),
        "${r.sets}" to plural(r.sets, "подход", "подхода", "подходов"),
        if (r.volume >= 1) grouped(r.volume) to t("кг") else null,
    )

    /** Сравнение с прошлым разом и рекорды: слева о чём речь, справа значение. */
    fun rows(r: WorkoutResult): List<Pair<String, String>> = listOfNotNull(compare(r)) + records(r)

    fun compare(r: WorkoutResult): Pair<String, String>? = r.volumeBefore?.let { before ->
        val d = r.volume.roundToLong() - before.roundToLong()
        t("К прошлой такой же") to if (d == 0L) t("столько же") else t("{0}{1} кг", if (d > 0) "+" else "−", grouped(abs(d).toDouble()))
    }

    fun records(r: WorkoutResult): List<Pair<String, String>> = r.exercises.filter { it.isRecord }.map { e ->
        t("Рекорд, {0}", e.exercise.name.uncap()) to t("{0} кг", formatKg(e.sets.maxOf { it.weight }))
    }

    /** Строки для картинки, не больше [max]: рекорды первыми, но сравнению место остаётся, если его не скрыли. */
    fun picked(r: WorkoutResult, hidden: Set<SharePart>, max: Int): List<Pair<String, String>> {
        return fit(if (SharePart.RECORDS in hidden) emptyList() else records(r), if (SharePart.COMPARE in hidden) null else compare(r), max)
    }

    internal fun fit(records: List<Pair<String, String>>, compare: Pair<String, String>?, max: Int): List<Pair<String, String>> =
        if (max <= 0) emptyList() else records.take(if (compare == null) max else max - 1) + listOfNotNull(compare)

    /** Заголовок картинки: чужому человеку «Верх Б» ни о чём не говорит, поэтому сверху «Тренировка». */
    class Heading(val head: String?, val name: String?, val date: String?)

    private val OWN_WORD = listOf("трениров", "workout", "antrenman")

    /** @param title название дня, как оно лежит в базе */
    fun heading(title: String, date: String, hidden: Set<SharePart>): Heading {
        val shown = SharePart.TITLE !in hidden
        val clear = OWN_WORD.any { title.contains(it, ignoreCase = true) }
        return Heading(
            head = if (!shown) null else if (clear) tr(title) else t("Тренировка"),
            name = tr(title).takeIf { shown && !clear && it.isNotBlank() },
            date = date.takeIf { SharePart.DATE !in hidden },
        )
    }

    /** Отдых и паузы: важны, но не так, как числа, поэтому стоят последней тихой строкой. */
    fun note(r: WorkoutResult): String? = listOfNotNull(
        r.avgRestSec?.let { t("отдых между подходами в среднем {0}", restLabel(it)) },
        r.pausedMin.takeIf { it > 0 }?.let { t("пауза {0} мин, в длительность не входит", it) },
    ).takeIf { it.isNotEmpty() }?.joinToString("; ")?.cap()

    /** «9 870», «9,870», «9.870»: тысячи отделены так, как принято в языке. */
    fun grouped(kg: Double): String = kg.roundToLong().toString().reversed().chunked(3).joinToString(I18n.thousands).reversed()
}

/** Дайджест: название, фигура с процентами, числа, сравнение с прошлым разом и рекорды. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutDigestBlock(r: WorkoutResult, digest: WorkoutDigest, width: Dp, figureHeight: Dp) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Длинное название забирает строку целиком, дата переходит под него.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(r.session.title, style = DigestType.title, color = Palette.Ivory, modifier = Modifier.alignByBaseline().padding(end = 12.dp))
            Text(formatDate(r.session.startedAt), style = DigestType.date, color = Palette.TextHint, modifier = Modifier.alignByBaseline())
        }
        if (!digest.isEmpty) {
            Spacer(Modifier.height(14.dp))
            DigestFigure(digest, width, figureHeight)
        }
        Spacer(Modifier.height(18.dp))
        // Числа могут стоять на карточке, а она внутри чуть уже страницы.
        Block(horizontalAlignment = Alignment.CenterHorizontally) {
        val inner = if (Look.flat) width else width - (CardGap + CardPad - PagePad) * 2
        val rows = DigestFacts.rows(r)
        val note = DigestFacts.note(r)
        Stats(DigestFacts.stats(r), inner)
        if (rows.isNotEmpty() || note != null) Spacer(Modifier.height(10.dp))
        Column(Modifier.width(inner)) {
            rows.forEach { (name, value) ->
                HorizontalDivider(color = Palette.CardHigh)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = DigestType.row, color = Palette.TextSecondary, modifier = Modifier.weight(1f))
                    Text(value, style = DigestType.value, color = Palette.Ivory, modifier = Modifier.padding(start = 12.dp))
                }
            }
            note?.let {
                HorizontalDivider(color = Palette.CardHigh)
                Text(it, style = DigestType.note, color = Palette.TextHint, modifier = Modifier.padding(top = 9.dp))
            }
        }
        }
    }
}

/** Название и дата не помещаются в одну строку. */
@Composable
internal fun digestTitleWraps(r: WorkoutResult, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(r.session.title, r.session.startedAt, width, density) {
        val need = measurer.measure(r.session.title, DigestType.title).size.width + measurer.measure(formatDate(r.session.startedAt), DigestType.date).size.width
        with(density) { need.toDp() } + 12.dp > width
    }
}

/** Числа одной строкой. Если с крупным шрифтом телефона они не помещаются, вся строка становится мельче. */
@Composable
private fun Stats(values: List<Pair<String, String>>, width: Dp) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun line(k: Float): List<AnnotatedString> = values.map { (value, unit) ->
        buildAnnotatedString {
            withStyle(DigestType.stat.toSpanStyle().copy(color = Palette.Ivory, fontSize = DigestType.stat.fontSize * k)) { append(value) }
            append("\u00a0")
            append(unit)
        }
    }
    val k = remember(values, width, density) {
        val need = with(density) { line(1f).map { measurer.measure(it, DigestType.unit).size.width.toDp() } }
        // Среднее число стоит по центру, поэтому края не должны заходить за свою треть.
        val side = maxOf(need.first(), need.last())
        val total = if (need.size == 3) side * 2 + need[1] + 24.dp else need.fold(24.dp) { a, b -> a + b }
        minOf(1f, width / total)
    }
    val unit = DigestType.unit.copy(fontSize = DigestType.unit.fontSize * k, color = Palette.TextSecondary)
    Row(Modifier.width(width), verticalAlignment = Alignment.CenterVertically) {
        line(k).forEachIndexed { i, s ->
            val side = i == 0 || i == values.lastIndex
            Text(
                s,
                style = unit,
                maxLines = 1,
                softWrap = false,
                textAlign = if (i > 0 && i == values.lastIndex) androidx.compose.ui.text.style.TextAlign.End else null,
                modifier = if (side) Modifier.weight(1f) else Modifier,
            )
        }
    }
}

/**
 * Картинка с дайджестом: формат, предпросмотр, что показать, свои слова, «Поделиться» и «Сохранить».
 * @param onNote свои слова хранятся вместе с тренировкой
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareDigestSheet(r: WorkoutResult, digest: WorkoutDigest, onNote: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = appContainer().profileStore
    val scope = rememberCoroutineScope()
    // Шторку показываем уже с содержимым: если оно появится следом, она остановится, не открывшись до конца.
    val hidden = store.shareHidden.collectAsState(null).value?.let(SharePart::of) ?: return
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
                Text(t("Поделиться тренировкой"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Spacer(Modifier.height(14.dp))
                val day = Instant.ofEpochMilli(r.session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                ShareCard(
                    name = t("KuwatUp-тренировка-{0}", day),
                    title = t("Поделиться тренировкой"),
                    description = t("Картинка с итогами тренировки «{0}»", r.session.title),
                    content = r.session.id,
                    draw = { format, shades, words -> DigestCardImage.draw(context, r, digest, format, shades, hidden, words) },
                    parts = { format ->
                        val rows = DigestCardImage.rows(format) > 0
                        listOfNotNull(
                            SharePart.TITLE,
                            SharePart.DATE,
                            SharePart.RECORDS.takeIf { rows && DigestFacts.records(r).isNotEmpty() },
                            SharePart.COMPARE.takeIf { rows && r.volumeBefore != null },
                        )
                    },
                    hidden = hidden,
                    onHide = { part, hide -> scope.launch { store.setShareHidden(part.name, hide) } },
                    text = r.session.note,
                    onText = onNote,
                )
            }
        }
    }
}
