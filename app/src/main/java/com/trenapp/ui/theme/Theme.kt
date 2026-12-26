package com.trenapp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.trenapp.R

/**
 * «Чертёж»: графитовый лист, белые линии и цифры, разделы отделены полосой светлее фона. Цвет есть у данных: белок голубой, вода бирюзовая.
 * Лайм означает «сюда нажимают»: главная кнопка, активная вкладка, ссылка-действие.
 * Красный стоит только на мышцах: он показывает, что работает.
 */
object Palette {
    val Ground = Color(0xFF0F1113)
    val Card = Color(0xFF1A1E22)
    /** Низ экрана: вкладки, закреплённая кнопка. */
    val NavBar = Card
    /** Спокойная полоса во всю ширину под главным на экране и плашки приёмов пищи. */
    val Slab = Color(0xFF21262B)
    /** Поле ввода на полосе. */
    val Field = Color(0xFF39424A)
    /** Незаполненная часть шкалы на полосе и заполненная часть любой шкалы. */
    val Track = Color(0xFF434B53)
    val Fill = Color(0xFFFFFFFF)
    val CardHigh = Color(0xFF2A3037)
    val CardHighest = Color(0xFF38414A)
    val Divider = Color(0xFF30373D)

    /** Основной текст: белый. */
    val Ivory = Color(0xFFFFFFFF)
    /** Самые крупные числа и названия. */
    val Big = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFC6CED6)
    val TextHint = Color(0xFF98A2AC)
    /** Стрелка «откроется»: стоит почти в каждой строке, поэтому бледная. */
    val Arrow = Color(0xFF74808B)

    val Lime = Color(0xFFC5F82A)
    val LimeSoft = Color(0xFF303D17)
    val OnLime = Color(0xFF0F1113)

    val Protein = Color(0xFF6DB8FF)
    val Fat = Color(0xFFFFB35C)
    val Carbs = Color(0xFFC3A0FF)
    val Water = Color(0xFF3FD6CB)
    /** Клетчатка: приглушённый шалфей, чтобы не спорить с лаймом действий. */
    val Fiber = Color(0xFF9BD08A)
    val Danger = Color(0xFFFF8370)
    /** Затемнение под шторкой. Стандартные 32 % делают полосу под ней почти цвета самой шторки, и край пропадает. */
    val Scrim = Color(0x99060708)
    /** Нагрузка на мышцу: немного — светло-розовая, полный объём — тёмно-красная, как живая мышца. */
    val MuscleLight = Color(0xFFF4C3BA)
    val MuscleMid = Color(0xFFDB5A4F)
    val MuscleFull = Color(0xFFA3191C)
}

private val colors = darkColorScheme(
    primary = Palette.Lime,
    onPrimary = Palette.OnLime,
    primaryContainer = Palette.LimeSoft,
    onPrimaryContainer = Palette.Lime,
    secondary = Palette.TextSecondary,
    onSecondary = Palette.Ground,
    secondaryContainer = Palette.CardHighest,
    onSecondaryContainer = Palette.Ivory,
    tertiary = Palette.Protein,
    background = Palette.Ground,
    onBackground = Palette.Ivory,
    surface = Palette.Ground,
    onSurface = Palette.Ivory,
    surfaceVariant = Palette.CardHigh,
    onSurfaceVariant = Palette.TextSecondary,
    surfaceContainerLowest = Palette.Ground,
    surfaceContainerLow = Palette.Card,
    surfaceContainer = Palette.Card,
    surfaceContainerHigh = Palette.CardHigh,
    surfaceContainerHighest = Palette.CardHighest,
    surfaceBright = Palette.CardHighest,
    surfaceDim = Palette.Ground,
    inverseSurface = Palette.Ivory,
    inverseOnSurface = Palette.Ground,
    outline = Palette.CardHighest,
    outlineVariant = Palette.Divider,
    error = Palette.Danger,
    onError = Palette.Ground,
    scrim = Palette.Scrim,
)

@OptIn(ExperimentalTextApi::class)
private fun semi(weight: Int) = Font(
    R.font.sofia_semi,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Чертёжный узкий шрифт: крупные цифры помещаются в строку, русские буквы собраны и плотны. */
val SofiaSemi = FontFamily(semi(450), semi(500), semi(600), semi(650), semi(700), semi(750), semi(800), semi(850))

private fun style(size: Int, weight: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = SofiaSemi,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.em,
    // Без языка этот шрифт рисует кириллицу по-болгарски.
    localeList = LocaleList("ru"),
)

/**
 * Самые крупные числа и названия: вес тела, остаток калорий, день программы, отдых.
 * Цифры не сжаты: при плотном наборе «1624» слипается в одно пятно.
 */
object Figure {
    val huge = style(54, 700, 54, 0.005)
    val large = style(42, 700, 44, -0.005)
    /** Остаток калорий в дневнике: главный на экране, но не кричит. */
    val calm = style(40, 500, 42, 0.005)
    val timer = style(36, 700, 40, 0.005)
    val medium = style(32, 700, 36, 0.005)
    val field = style(30, 700, 36, 0.005)
    val small = style(23, 700, 28)
}

/** Цифры, которые меняются на глазах: все одной ширины, чтобы строка не дрожала. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Подписи на графиках, которые рисуются прямо на холсте. */
val AxisStyle = style(12, 500, 14).copy(color = Palette.TextHint)

// Шрифт узкий, поэтому кегль крупнее привычного, а строка занимает столько же места по ширине.
private val typography = Typography(
    displayLarge = Figure.large,
    displayMedium = Figure.medium,
    displaySmall = style(32, 750, 36, -0.01),
    headlineLarge = style(32, 750, 36, -0.01),
    headlineMedium = style(27, 750, 31, -0.01),
    headlineSmall = style(21, 700, 26),
    titleLarge = style(19, 700, 25),
    titleMedium = style(17, 650, 23),
    titleSmall = style(17, 600, 22),
    bodyLarge = style(16, 450, 23),
    bodyMedium = style(16, 450, 22),
    bodySmall = style(15, 450, 20),
    labelLarge = style(16, 650, 20),
    labelMedium = style(14, 600, 18),
    labelSmall = style(13, 500, 16),
)

/** Один радиус на всё, что нажимают; поля и панели такие же. Круг остался только у отметок дней и подходов. */
val ControlShape = RoundedCornerShape(6.dp)

private val shapes = Shapes(
    extraSmall = ControlShape,
    small = ControlShape,
    medium = ControlShape,
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

@Composable
fun TrenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
