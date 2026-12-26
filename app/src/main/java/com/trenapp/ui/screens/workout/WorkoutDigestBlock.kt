package com.trenapp.ui.screens.workout

import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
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
import com.trenapp.ui.components.ShareCard
import com.trenapp.ui.plural
import com.trenapp.ui.screens.training.restLabel
import com.trenapp.ui.theme.DigestType
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong

/** Числа и строки дайджеста: одни и те же на экране и на картинке. */
object DigestFacts {
    /** Число и подпись к нему: время, подходы, килограммы. */
    fun stats(r: WorkoutResult): List<Pair<String, String>> = listOfNotNull(
        "${r.durationMin}" to "мин",
        "${r.sets}" to plural(r.sets, "подход", "подхода", "подходов"),
        if (r.volume >= 1) grouped(r.volume) to "кг" else null,
    )

    /** Сравнение с прошлым разом и рекорды: слева о чём речь, справа значение. */
    fun rows(r: WorkoutResult): List<Pair<String, String>> = buildList {
        r.volumeBefore?.let { before ->
            val d = r.volume.roundToLong() - before.roundToLong()
            add("К прошлой такой же" to if (d == 0L) "столько же" else "${if (d > 0) "+" else "−"}${grouped(abs(d).toDouble())} кг")
        }
        r.exercises.filter { it.isRecord }.forEach { e ->
            add("Рекорд, ${e.exercise.name.replaceFirstChar(Char::lowercase)}" to "${formatKg(e.sets.maxOf { it.weight })} кг")
        }
    }

    /** Отдых и паузы: важны, но не так, как числа, поэтому стоят последней тихой строкой. */
    fun note(r: WorkoutResult): String? = listOfNotNull(
        r.avgRestSec?.let { "отдых между подходами в среднем ${restLabel(it)}" },
        r.pausedMin.takeIf { it > 0 }?.let { "пауза $it мин, в длительность не входит" },
    ).takeIf { it.isNotEmpty() }?.joinToString("; ")?.replaceFirstChar(Char::uppercase)

    /** «9 870»: тысячи отделены неразрывным пробелом. */
    fun grouped(kg: Double): String = kg.roundToLong().toString().reversed().chunked(3).joinToString("\u00a0").reversed()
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
        Stats(DigestFacts.stats(r), width)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.width(width)) {
            DigestFacts.rows(r).forEach { (name, value) ->
                HorizontalDivider(color = Palette.CardHigh)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = DigestType.row, color = Palette.TextSecondary, modifier = Modifier.weight(1f))
                    Text(value, style = DigestType.value, color = Palette.Ivory, modifier = Modifier.padding(start = 12.dp))
                }
            }
            DigestFacts.note(r)?.let {
                HorizontalDivider(color = Palette.CardHigh)
                Text(it, style = DigestType.note, color = Palette.TextHint, modifier = Modifier.padding(top = 9.dp))
            }
        }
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

/** Картинка с дайджестом: формат, предпросмотр, «Поделиться» и «Сохранить». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareDigestSheet(r: WorkoutResult, digest: WorkoutDigest, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Card,
        scrimColor = Palette.Scrim,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 16.dp).navigationBarsPadding()) {
            Text("Поделиться тренировкой", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
            Spacer(Modifier.height(14.dp))
            val day = Instant.ofEpochMilli(r.session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
            ShareCard(
                name = "FORMA-тренировка-$day",
                title = "Поделиться тренировкой",
                description = "Картинка с итогами тренировки «${r.session.title}»",
                content = r.session.id,
                draw = { DigestCardImage.draw(context, r, digest, it) },
            )
        }
    }
}
