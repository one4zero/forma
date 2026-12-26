package com.trenapp.ui.theme

import com.trenapp.i18n.I18n
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.trenapp.ui.components.PressFade
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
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
 * Цвета одной темы. «Чертёж»: лист, линии и цифры, разделы отделены полосой. Цвет есть у данных: белок голубой,
 * вода бирюзовая. Лайм означает «сюда нажимают»: главная кнопка, активная вкладка, ссылка-действие.
 */
class Shades(
    val dark: Boolean,
    val Ground: Color,
    val Card: Color,
    /** Спокойная полоса во всю ширину под главным на экране и плашки приёмов пищи. */
    val Slab: Color,
    /** Поле ввода на полосе. */
    val Field: Color,
    /** Незаполненная часть шкалы на полосе. */
    val Track: Color,
    /** Заполненная часть шкалы, столбик недели. */
    val Fill: Color,
    val CardHigh: Color,
    val CardHighest: Color,
    val Divider: Color,
    /** Основной текст. */
    val Ivory: Color,
    /** Самые крупные числа и названия. */
    val Big: Color,
    val TextSecondary: Color,
    val TextHint: Color,
    /** Стрелка «откроется»: стоит почти в каждой строке, поэтому бледная. */
    val Arrow: Color,
    /** Лайм для букв, значков и линий: на белом листе яркий не прочитать, поэтому там он тёмный. */
    val Lime: Color,
    /** Лайм сплошной заливкой: главная кнопка. Надпись на нём [OnLime]. */
    val LimeFill: Color,
    val LimeSoft: Color,
    val Protein: Color,
    val Fat: Color,
    val Carbs: Color,
    val Water: Color,
    /** Клетчатка: приглушённый шалфей, чтобы не спорить с лаймом действий. */
    val Fiber: Color,
    val Danger: Color,
    /** Затемнение под шторкой. Стандартные 32 % делают полосу под ней почти цвета самой шторки, и край пропадает. */
    val Scrim: Color,
    /** Дорожка переключателя, который лежит прямо на листе. */
    val Rail: Color = CardHigh,
    /** Шкалы и линии того же смысла: буквам на белом нужен цвет темнее, шкале — ярче. */
    val ProteinBar: Color = Protein,
    val FatBar: Color = Fat,
    val CarbsBar: Color = Carbs,
    val WaterBar: Color = Water,
    val FiberBar: Color = Fiber,
    /** Подсказка состояния «выбрано» и сплошные кнопки: надпись на [Fill]. */
    val OnFill: Color = Ground,
    /** Выбранный раздел экрана на дорожке [Rail]. */
    val Thumb: Color = Card,
    /** Низ экрана: вкладки, закреплённая кнопка, отдых. */
    val NavBar: Color = Card,
) {
    val OnLime: Color get() = Color(0xFF0F1113)
}

/** Тёмная тема, ровный вид: графитовый лист, полосы светлее листа. */
val NightShades = Shades(
    dark = true,
    Ground = Color(0xFF0F1113),
    Card = Color(0xFF1A1E22),
    Slab = Color(0xFF21262B),
    Field = Color(0xFF39424A),
    Track = Color(0xFF434B53),
    Fill = Color(0xFFFFFFFF),
    CardHigh = Color(0xFF2A3037),
    CardHighest = Color(0xFF38414A),
    Divider = Color(0xFF30373D),
    Ivory = Color(0xFFFFFFFF),
    Big = Color(0xFFFFFFFF),
    TextSecondary = Color(0xFFC6CED6),
    TextHint = Color(0xFF98A2AC),
    Arrow = Color(0xFF74808B),
    Lime = Color(0xFFC5F82A),
    LimeFill = Color(0xFFC5F82A),
    LimeSoft = Color(0xFF303D17),
    Protein = Color(0xFF6DB8FF),
    Fat = Color(0xFFFFB35C),
    Carbs = Color(0xFFC3A0FF),
    Water = Color(0xFF3FD6CB),
    Fiber = Color(0xFF9BD08A),
    Danger = Color(0xFFFF8370),
    Scrim = Color(0x99060708),
    Rail = Color(0xFF1A1E22),
)

/** Тёмная тема, карточки: лист темнее, карточка заметно светлее его, то, что плавает, ещё светлее. */
val NightCards = Shades(
    dark = true,
    Ground = Color(0xFF0B0D0F),
    Card = Color(0xFF1B1F24),
    Slab = Color(0xFF1B1F24),
    Field = Color(0xFF2E353C),
    Track = Color(0xFF39424A),
    Fill = Color(0xFFFFFFFF),
    CardHigh = Color(0xFF2A3037),
    CardHighest = Color(0xFF38414A),
    Divider = Color(0xFF2D343A),
    Ivory = Color(0xFFFFFFFF),
    Big = Color(0xFFFFFFFF),
    TextSecondary = Color(0xFFC6CED6),
    TextHint = Color(0xFF98A2AC),
    Arrow = Color(0xFF74808B),
    Lime = Color(0xFFC5F82A),
    LimeFill = Color(0xFFC5F82A),
    LimeSoft = Color(0xFF303D17),
    Protein = Color(0xFF6DB8FF),
    Fat = Color(0xFFFFB35C),
    Carbs = Color(0xFFC3A0FF),
    Water = Color(0xFF3FD6CB),
    Fiber = Color(0xFF9BD08A),
    Danger = Color(0xFFFF8370),
    Scrim = Color(0x99060708),
    Rail = Color(0xFF1B1F24),
    Thumb = Color(0xFF414B54),
    NavBar = Color(0xFF23292F),
)

/** Светлая тема, карточки: серый лист, на нём белые карточки с тенью, чёрные столбики и шкалы, яркий цвет у данных. */
val DayShades = Shades(
    dark = false,
    Ground = Color(0xFFE8EBEE),
    Card = Color(0xFFFFFFFF),
    Slab = Color(0xFFFFFFFF),
    Field = Color(0xFFEDF0F3),
    Track = Color(0xFFE3E7EB),
    Fill = Color(0xFF14181B),
    CardHigh = Color(0xFFEDF0F3),
    CardHighest = Color(0xFFDDE2E7),
    Divider = Color(0xFFE6EAED),
    Ivory = Color(0xFF12171B),
    Big = Color(0xFF0B0F12),
    TextSecondary = Color(0xFF4A555F),
    TextHint = Color(0xFF5C6771),
    Arrow = Color(0xFF98A2AB),
    Lime = Color(0xFF466400),
    LimeFill = Color(0xFFBDF01F),
    LimeSoft = Color(0xFFE3F5B0),
    Protein = Color(0xFF125A9E),
    Fat = Color(0xFF8F4A00),
    Carbs = Color(0xFF7446CC),
    Water = Color(0xFF035F59),
    Fiber = Color(0xFF417433),
    Danger = Color(0xFFBC3522),
    Scrim = Color(0x730B0F12),
    Rail = Color(0xFFD7DCE1),
    ProteinBar = Color(0xFF2F7DE1),
    FatBar = Color(0xFFE08C22),
    CarbsBar = Color(0xFF8A5CE0),
    WaterBar = Color(0xFF12A094),
    FiberBar = Color(0xFF5E9C4B),
    OnFill = Color(0xFFFFFFFF),
)

/** Светлая тема, ровный вид: белый лист, полосы чуть темнее его, поля на них снова белые. */
val DaySheet = Shades(
    dark = false,
    Ground = Color(0xFFFFFFFF),
    Card = Color(0xFFF5F7F9),
    Slab = Color(0xFFEFF2F5),
    Field = Color(0xFFFFFFFF),
    Track = Color(0xFFD8DEE3),
    Fill = Color(0xFF14181B),
    CardHigh = Color(0xFFE8ECF0),
    CardHighest = Color(0xFFDCE2E7),
    Divider = Color(0xFFE2E6EA),
    Ivory = Color(0xFF12171B),
    Big = Color(0xFF0B0F12),
    TextSecondary = Color(0xFF4A555F),
    TextHint = Color(0xFF5C6771),
    Arrow = Color(0xFF98A2AB),
    Lime = Color(0xFF466400),
    LimeFill = Color(0xFFBDF01F),
    LimeSoft = Color(0xFFE3F5B0),
    Protein = Color(0xFF125A9E),
    Fat = Color(0xFF8F4A00),
    Carbs = Color(0xFF7446CC),
    Water = Color(0xFF035F59),
    Fiber = Color(0xFF417433),
    Danger = Color(0xFFBC3522),
    Scrim = Color(0x730B0F12),
    Rail = Color(0xFFEFF2F5),
    ProteinBar = Color(0xFF2F7DE1),
    FatBar = Color(0xFFE08C22),
    CarbsBar = Color(0xFF8A5CE0),
    WaterBar = Color(0xFF12A094),
    FiberBar = Color(0xFF5E9C4B),
    OnFill = Color(0xFFFFFFFF),
)

/**
 * Цвета текущей темы. Читать во время рисования, а не складывать в `val`: при смене темы экран перерисуется сам.
 * Красный стоит только на мышцах: он показывает, что работает, и от темы не зависит.
 */
object Palette {
    val now: Shades get() = if (Look.flat) (if (Look.dark) NightShades else DaySheet) else if (Look.dark) NightCards else DayShades

    val Ground: Color get() = now.Ground
    val Card: Color get() = now.Card
    val NavBar: Color get() = now.NavBar
    val Slab: Color get() = now.Slab
    val Field: Color get() = now.Field
    val Track: Color get() = now.Track
    val Fill: Color get() = now.Fill
    val CardHigh: Color get() = now.CardHigh
    val CardHighest: Color get() = now.CardHighest
    val Divider: Color get() = now.Divider
    val Ivory: Color get() = now.Ivory
    val Big: Color get() = now.Big
    val TextSecondary: Color get() = now.TextSecondary
    val TextHint: Color get() = now.TextHint
    val Arrow: Color get() = now.Arrow
    val Lime: Color get() = now.Lime
    val LimeFill: Color get() = now.LimeFill
    val OnLime: Color get() = now.OnLime
    val Protein: Color get() = now.Protein
    val Fat: Color get() = now.Fat
    val Carbs: Color get() = now.Carbs
    val Water: Color get() = now.Water
    val Fiber: Color get() = now.Fiber
    val Danger: Color get() = now.Danger
    val Scrim: Color get() = now.Scrim
    val Rail: Color get() = now.Rail
    val ProteinBar: Color get() = now.ProteinBar
    val FatBar: Color get() = now.FatBar
    val CarbsBar: Color get() = now.CarbsBar
    val WaterBar: Color get() = now.WaterBar
    val FiberBar: Color get() = now.FiberBar
    val OnFill: Color get() = now.OnFill
    val Thumb: Color get() = now.Thumb

    /**
     * Нагрузка на мышцу: немного — приглушённая, полный объём — густо-красная. Розовой её
     * делать нельзя: он такой же светлый, как лайм на кнопке, и они спорят.
     */
    val MuscleLight = Color(0xFF8A7573)
    val MuscleMid = Color(0xFFB4544D)
    val MuscleFull = Color(0xFFB01E22)
}

private fun Shades.scheme(): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = Lime,
    onPrimary = if (dark) OnLime else Card,
    primaryContainer = LimeSoft,
    onPrimaryContainer = Lime,
    secondary = TextSecondary,
    onSecondary = Ground,
    secondaryContainer = CardHighest,
    onSecondaryContainer = Ivory,
    tertiary = Protein,
    background = Ground,
    onBackground = Ivory,
    surface = Ground,
    onSurface = Ivory,
    surfaceVariant = CardHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Ground,
    surfaceContainerLow = Card,
    surfaceContainer = Card,
    surfaceContainerHigh = CardHigh,
    surfaceContainerHighest = CardHighest,
    surfaceBright = CardHighest,
    surfaceDim = Ground,
    inverseSurface = Ivory,
    inverseOnSurface = Ground,
    outline = CardHighest,
    outlineVariant = Divider,
    error = Danger,
    onError = if (dark) Ground else Card,
    scrim = Scrim,
)

private val schemes = listOf(NightShades, NightCards, DayShades, DaySheet).associateWith { it.scheme() }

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
    localeList = LocaleList(I18n.lang.tag),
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
val AxisStyle: TextStyle get() = axis.copy(color = Palette.TextHint)
private val axis = style(12, 500, 14)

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
val ControlShape: RoundedCornerShape get() = if (Look.flat) SharpShape else RoundShape
private val SharpShape = RoundedCornerShape(6.dp)

/** На карточках углы мягче: рядом с круглыми карточками острые кнопки выглядят чужими. */
private val RoundShape = RoundedCornerShape(14.dp)

private val sharp = shapes(SharpShape, RoundedCornerShape(10.dp))
private val round = shapes(RoundShape, RoundedCornerShape(26.dp))

private fun shapes(control: RoundedCornerShape, sheet: RoundedCornerShape) =
    Shapes(extraSmall = control, small = control, medium = control, large = sheet, extraLarge = sheet)

@Composable
fun TrenTheme(content: @Composable () -> Unit) {
    val shades = Palette.now
    val activity = LocalContext.current as? ComponentActivity
    if (activity != null) {
        SideEffect {
            activity.dress()
        }
    }
    MaterialTheme(colorScheme = schemes.getValue(shades), typography = typography, shapes = if (Look.flat) sharp else round) {
        CompositionLocalProvider(LocalIndication provides PressFade, content = content)
    }
}

/** Окно под экраном и значки системы на нём: часы и заряд на светлом листе тёмные. */
fun ComponentActivity.dress() {
    val shades = Palette.now
    val clear = android.graphics.Color.TRANSPARENT
    // На старых Android кнопки внизу всегда белые: под ними на светлой теме нужна тёмная полоса.
    val bars = if (shades.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, shades.Fill.toArgb())
    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    window.setBackgroundDrawable(ColorDrawable(shades.Ground.toArgb()))
}
