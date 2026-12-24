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
 * «Чертёж»: тёплый тёмный лист, светлые линии и крупные цифры, разделы отделены тонкой чертой.
 * Лайм означает «сюда нажимают»: главная кнопка, активная вкладка, ссылка-действие.
 * Красный показывает то, на что смотрят: рабочую мышцу, белок в рисунке еды, отметку на шкале.
 */
object Palette {
    val Ground = Color(0xFF1A1714)
    val NavBar = Ground
    val Card = Color(0xFF25211C)
    val CardHigh = Color(0xFF2F2A24)
    val CardHighest = Color(0xFF3A342D)
    val Divider = Color(0xFF38322B)

    val Ivory = Color(0xFFF5EFE6)
    val TextSecondary = Color(0xFFB8B0A5)
    val TextHint = Color(0xFF968E83)

    val Lime = Color(0xFFC5F82A)
    val LimeSoft = Color(0xFF3B4220)
    val OnLime = Color(0xFF1A1714)

    val Protein = Color(0xFF8EC1F0)
    val Fat = Color(0xFFF0B16E)
    val Carbs = Color(0xFFBCA3F2)
    val Water = Color(0xFF7CCFC9)
    /** Клетчатка: приглушённый шалфей, чтобы не спорить с лаймом действий. */
    val Fiber = Color(0xFFA3C48E)
    val Danger = Color(0xFFFF8A73)
    /** Отметка «сейчас» на шкалах, мышцы и белок на рисунках. Не означает ошибку. */
    val Mark = Color(0xFFDE2E26)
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
    scrim = Color(0xCC0D0B09),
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

/** Самые крупные числа и названия: вес тела, остаток калорий, день программы, отдых. */
object Figure {
    val huge = style(104, 850, 96, -0.025)
    val large = style(64, 850, 62, -0.025)
    val medium = style(50, 850, 50, -0.02)
    val small = style(28, 800, 32, -0.01)
}

/** Цифры, которые меняются на глазах: все одной ширины, чтобы строка не дрожала. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Подписи на графиках, которые рисуются прямо на холсте. */
val AxisStyle = style(12, 500, 14).copy(color = Palette.TextHint)

// Шрифт узкий, поэтому кегль крупнее привычного, а строка занимает столько же места по ширине.
private val typography = Typography(
    displayLarge = Figure.large,
    displayMedium = Figure.medium,
    displaySmall = style(40, 850, 42, -0.02),
    headlineLarge = style(40, 850, 42, -0.02),
    headlineMedium = style(32, 850, 34, -0.015),
    headlineSmall = style(25, 800, 29, -0.01),
    titleLarge = style(22, 750, 27),
    titleMedium = style(19, 700, 24),
    titleSmall = style(18, 650, 23),
    bodyLarge = style(18, 450, 24),
    bodyMedium = style(17, 450, 23),
    bodySmall = style(16, 450, 21),
    labelLarge = style(17, 700, 21),
    labelMedium = style(15, 600, 19),
    labelSmall = style(14, 500, 17),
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
