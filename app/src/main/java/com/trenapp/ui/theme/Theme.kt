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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.R

/**
 * Тёплый тёмный фон, мягкие тональные карточки, один яркий цвет.
 * Лайм означает «это можно нажать»: кнопки, активная вкладка, выбор.
 * Данные (цифры, графики) лаймом не красятся.
 */
object Palette {
    val Ground = Color(0xFF1A1714)
    val NavBar = Color(0xFF211D19)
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
    /** Мышца на карте тела, которая на этой неделе не работала. */
    val MuscleRest = Color(0xFF4A433A)
    /** Нагрузка на мышцу: немного — светло-розовая, полный объём — тёмно-красная, как живая мышца. */
    val MuscleLight = Color(0xFFF4C9C1)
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
private fun nunito(weight: FontWeight) = Font(
    R.font.nunito_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Nunito = FontFamily(
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
    nunito(FontWeight.ExtraBold),
    nunito(FontWeight.Black),
)

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = Nunito,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

// Шкала на модуле 8 dp: высоты строк кратны 4, крупные — 8.
private val typography = Typography(
    displayLarge = style(40, FontWeight.Black, 48, -0.6),
    displayMedium = style(34, FontWeight.Black, 40, -0.5),
    displaySmall = style(28, FontWeight.ExtraBold, 34, -0.3),
    headlineLarge = style(26, FontWeight.ExtraBold, 32, -0.3),
    headlineMedium = style(22, FontWeight.ExtraBold, 28, -0.2),
    headlineSmall = style(19, FontWeight.ExtraBold, 24, -0.1),
    titleLarge = style(17, FontWeight.Bold, 24),
    titleMedium = style(15, FontWeight.Bold, 20),
    titleSmall = style(14, FontWeight.Bold, 20),
    bodyLarge = style(15, FontWeight.Medium, 22),
    bodyMedium = style(14, FontWeight.Medium, 20),
    bodySmall = style(12, FontWeight.Medium, 16),
    labelLarge = style(14, FontWeight.Bold, 18),
    labelMedium = style(12, FontWeight.Bold, 16),
    labelSmall = style(11, FontWeight.Bold, 14),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TrenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
