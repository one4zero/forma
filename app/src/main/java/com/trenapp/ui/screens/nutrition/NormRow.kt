package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trenapp.R
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette

/** Что считаем за день: своя иконка и цвет. Линия тише иконки: читают числа, она только подсказывает. */
enum class Nutrient(private val ruTitle: String, @param:DrawableRes val icon: Int, private val shade: () -> Color, private val bar: () -> Color) {
    PROTEIN(k("Белок"), R.drawable.nutrient_protein, { Palette.Protein }, { Palette.ProteinBar }),
    WATER(k("Вода"), R.drawable.nutrient_water, { Palette.Water }, { Palette.WaterBar }),
    FAT(k("Жиры"), R.drawable.nutrient_fat, { Palette.Fat }, { Palette.FatBar }),
    CARBS(k("Углеводы"), R.drawable.nutrient_carbs, { Palette.Carbs }, { Palette.CarbsBar }),
    FIBER(k("Клетчатка"), R.drawable.nutrient_fiber, { Palette.Fiber }, { Palette.FiberBar });

    val title: String get() = tr(ruTitle)


    val tint: Color get() = shade()
    val line: Color get() = if (Look.dark) shade().copy(alpha = 0.8f) else bar()
}

/** Цвет линии калорий: они главные и без своего цвета. */
val KcalLine: Color get() = if (Look.dark) Palette.TextHint else Palette.Fill

/** Стрелка строки, которая открывает подробности. Маленькая и бледная: стоит в каждой строке и не должна спорить с числами. */
@Composable
internal fun OpenArrow() = Icon(
    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    contentDescription = null,
    tint = Palette.Arrow,
    modifier = Modifier.size(ArrowSize),
)

/** Тонкая линия дня: пустая часть едва видна на полосе. */
@Composable
fun QuietLine(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "line")
    Box(
        modifier.fillMaxWidth().height(if (!Look.flat) 5.dp else if (Look.dark) 2.dp else 3.dp).drawBehind {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(if (Look.dark) Palette.CardHighest else Palette.Track, cornerRadius = round)
            if (p > 0f) drawRoundRect(color, size = Size((size.width * p).coerceAtLeast(size.height), size.height), cornerRadius = round)
        },
    )
}

/**
 * Остаток до нормы. Белок, воду и клетчатку важно набрать, поэтому выше нормы у них тоже «набрано»;
 * у жиров и углеводов показываем, сколько вышло сверх.
 */
internal fun leftText(n: Nutrient, left: Double, unit: String): String = when {
    left > 0 -> t("ещё {0} {1}~~остаток до нормы", fmt1(left), unit)
    left < 0 && (n == Nutrient.FAT || n == Nutrient.CARBS) -> t("сверх {0} {1}", fmt1(-left), unit)
    else -> t("набрано")
}

/**
 * Норма дня строкой: иконка, название, линия с подписью «118 из 187 г» и остаток справа. Начало линий и
 * остатки стоят друг под другом. Нажатие открывает, из чего это набралось. Когда при крупном шрифте линии не хватает места, она переходит под строку.
 */
@Composable
fun NormRow(
    nutrient: Nutrient,
    /** Сколько уже есть и норма, округлённые так же, как на экране: остаток должен с ними сойтись. */
    have: Double,
    target: Double,
    unit: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(500))
    val small = MaterialTheme.typography.bodySmall
    val eaten = t("{0} из {1} {2}", fmt1(have), fmt1(target), unit)
    val rest = leftText(nutrient, Math.round((target - have) * 10) / 10.0, unit)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Ширины столбцов — по самым длинным словам, поэтому у всех строк они одинаковые.
    val columns = remember(name, small, density) {
        fun widest(texts: List<String>, style: TextStyle) = texts.maxOf { measurer.measure(it, style).size.width }
        val label = widest(Nutrient.entries.map { it.title }, name)
        val value = widest(listOf(t("сверх {0} {1}", "000", t("г")), t("ещё {0} {1}~~остаток до нормы", "000", t("г")), t("набрано")), small)
        val under = measurer.measure(t("{0} из {1} {2}", 200, 200, t("г")), small).size.width
        with(density) { Triple(label.toDp() + 2.dp, value.toDp() + 2.dp, under.toDp() + 2.dp) }
    }
    val (labelWidth, valueWidth, underWidth) = columns
    val progress = if (target > 0) (have / target).toFloat() else 0f
    BoxWithConstraints(modifier.wideClick(label = t("Откуда пришло"), onClick = onClick).padding(vertical = 4.dp).fillMaxWidth()) {
        val inline = maxWidth - (IconSize + Gap + labelWidth + Gap + Gap + valueWidth + 4.dp + ArrowSize) >= underWidth
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(nutrient.icon), contentDescription = null, tint = nutrient.tint, modifier = Modifier.size(IconSize))
                Spacer(Modifier.width(Gap))
                Text(nutrient.title, style = name, color = Palette.Ivory, maxLines = 1, softWrap = false, modifier = Modifier.width(labelWidth))
                Spacer(Modifier.width(Gap))
                if (inline) {
                    Column(Modifier.weight(1f)) {
                        // Сверху столько же пустоты, сколько подписи снизу: линия стоит вровень с названием.
                        Spacer(Modifier.height(with(density) { small.lineHeight.toDp() } + 3.dp))
                        QuietLine(progress, nutrient.line)
                        Spacer(Modifier.height(3.dp))
                        Text(eaten, style = small, color = Palette.TextHint, maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(Gap))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    rest,
                    style = small,
                    color = Palette.Big,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = if (inline) Modifier.width(valueWidth) else Modifier,
                )
                Spacer(Modifier.width(4.dp))
                OpenArrow()
            }
            if (!inline) {
                QuietLine(progress, nutrient.line, Modifier.padding(top = 9.dp, bottom = 5.dp))
                Text(eaten, style = small, color = Palette.TextHint, modifier = Modifier.padding(bottom = 10.dp))
            }
        }
    }
}

private val IconSize = 20.dp
private val ArrowSize = 16.dp
private val Gap = 10.dp
