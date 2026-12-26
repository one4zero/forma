package com.trenapp.ui.components

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.trenapp.domain.WeekDay
import com.trenapp.ui.minutesCount
import com.trenapp.ui.theme.tabular
import java.time.LocalDate
import java.util.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.trenapp.ui.theme.ControlShape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette

/** Мягкая пружина при нажатии: единственная «живая» реакция интерфейса. */
@Composable
internal fun pressScale(source: MutableInteractionSource, to: Float = 0.97f): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) to else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    return scale
}

/** Поле страницы: от края экрана до текста и рисунков. */
val PagePad = 24.dp

/** Тонкая черта между разделами. */
@Composable
fun Hairline(modifier: Modifier = Modifier) = androidx.compose.material3.HorizontalDivider(modifier, thickness = 1.dp, color = Palette.Divider)

/**
 * Нажимается строка чуть шире текста, а сам текст стоит на той же линии, что и всё на странице.
 */
fun Modifier.wideClick(
    extra: Dp = 12.dp,
    label: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this
    .layout { measurable, constraints ->
        val e = extra.roundToPx()
        val p = measurable.measure(constraints.offset(horizontal = 2 * e))
        layout((p.width - 2 * e).coerceAtLeast(0), p.height) { p.place(-e, 0) }
    }
    .clip(ControlShape)
    .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
    .padding(horizontal = extra)

/** Растягивает содержимое на всю ширину экрана, за поля страницы: сетки с чертами идут от края до края. */
fun Modifier.fullBleed(pad: Dp = PagePad): Modifier = this.layout { measurable, constraints ->
    val e = pad.roundToPx()
    val p = measurable.measure(constraints.offset(horizontal = 2 * e))
    layout((p.width - 2 * e).coerceAtLeast(0), p.height) { p.place(-e, 0) }
}

/** Системный крупный шрифт увеличивает эту надпись не больше чем в [max] раз: она и так самая большая. */
@Composable
fun TextStyle.capped(max: Float = 1.1f): TextStyle {
    val density = LocalDensity.current
    val k = density.fontScale.coerceAtMost(max)
    return with(density) { copy(fontSize = (fontSize.value * k).dp.toSp(), lineHeight = (lineHeight.value * k).dp.toSp()) }
}

/** Крупная цифра или название одной строкой: если не помещается, становится меньше, а не обрезается. */
@Composable
fun FigureText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Palette.Big) {
    val s = style.capped()
    BasicText(
        text,
        modifier = modifier,
        style = s.copy(color = color),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = s.fontSize, stepSize = 1.sp),
    )
}

/** Короткая строка в тесной шапке: если не помещается, становится мельче, и только потом обрезается. */
@Composable
fun OneLine(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.65f, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    )
}

/** Подпись слева и уточнение справа; не помещаются рядом, и уточнение уходит на строку ниже, а не прилипает. */
@Composable
fun HeadLine(text: String, note: String, style: TextStyle, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = style, color = Palette.Ivory, modifier = Modifier.padding(end = 12.dp).alignByBaseline())
        Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.alignByBaseline())
    }
}

/**
 * Название в узкой колонке: переносится только между словами. Если самое длинное слово или все строки
 * не помещаются, кегль уменьшается.
 */
@Composable
fun FitTitle(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 4, color: Color = Palette.Ivory) {
    val measurer = rememberTextMeasurer()
    val base = style.capped()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val fitted = remember(text, base, width) {
            val longest = text.split(' ')
            // Крупное название сжимается до 18 sp, мелкое до 45 %: при крупном шрифте слово лучше уменьшить, чем разорвать.
            val least = minOf(18f, base.fontSize.value * 0.45f)
            val sizes = (100 downTo 30 step 5).filter { base.fontSize.value * it / 100 >= least }
                .map { base.copy(fontSize = base.fontSize * (it / 100f), lineHeight = base.lineHeight * (it / 100f)) }
            sizes.firstOrNull { st ->
                longest.all { measurer.measure(it, st, softWrap = false).size.width <= width } &&
                    measurer.measure(text, st, constraints = Constraints(maxWidth = width)).lineCount <= maxLines
            } ?: sizes.last()
        }
        Text(text, style = fitted, color = color)
    }
}

/** Ширина подписи, когда значения стоят столбцом: «План» в профиле. */
val LabelColumn = 100.dp

/** Факт дня строкой: «Белок» слева, «118 из 187 г» справа, под ними линия, если есть норма. Не помещаются рядом — число уходит на строку ниже. */
@Composable
fun FactLine(
    label: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier,
    /** Доля нормы; null — линии нет. */
    progress: Float? = null,
    color: Color = Palette.Fill,
) {
    Column(modifier.fillMaxWidth()) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight(500),
                color = Palette.Ivory,
                modifier = Modifier.alignByBaseline().padding(end = 12.dp),
            )
            Text(
                buildAnnotatedString {
                    withStyle(MaterialTheme.typography.titleLarge.toSpanStyle().copy(color = Palette.Ivory)) { append(value) }
                    append(" ")
                    append(note)
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 25.sp),
                color = Palette.TextSecondary,
                modifier = Modifier.alignByBaseline(),
            )
        }
        if (progress != null) Meter(progress, color, Modifier.padding(top = 4.dp), animated = true, track = Palette.Track)
    }
}

/** Раздел листа: тонкая черта сверху и содержимое без подложки, на карточках — одна из них. Одна мысль на раздел. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(top = 16.dp, bottom = 4.dp),
    /** false — черта уже есть у соседа сверху. */
    line: Boolean = true,
    /** Высота меняется плавно. Снаружи [modifier] этого не сделать: он обрезал бы края карточки и тень. */
    animated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val card = !Look.flat && !LocalOnCard.current
    Block(modifier, cardTop = 10.dp, cardBottom = 12.dp) {
        if (line && !card) Hairline()
        Column(
            (if (animated) Modifier.animateContentSize() else Modifier)
                .fillMaxWidth().then(if (onClick != null) Modifier.wideClick(onClick = onClick) else Modifier)
                .padding(if (card) PaddingValues(vertical = 4.dp) else padding),
            content = content,
        )
    }
}

/** Заголовок раздела: обычный регистр, больше воздуха сверху, чем снизу. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    onTrailing: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(top = 28.dp, bottom = 4.dp),
        verticalAlignment = if (onTrailing != null) Alignment.CenterVertically else Alignment.Bottom,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
        if (trailing != null && onTrailing != null) {
            androidx.compose.material3.TextButton(onClick = onTrailing, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(trailing, style = MaterialTheme.typography.labelLarge, color = Palette.Ivory)
            }
        } else if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
    }
}

/** Заголовок экрана; уточнение идёт под ним, а не над ним. */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, supporting: String? = null) {
    Column(modifier.padding(top = 16.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
        if (supporting != null) {
            Spacer(Modifier.height(4.dp))
            Text(supporting, style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
        }
    }
}

/** Стрелка «назад» над заголовком вложенного экрана. */
@Composable
fun BackBar(onBack: () -> Unit, modifier: Modifier = Modifier, title: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
        }
        Text(title.orEmpty(), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Главная кнопка экрана. Лайм всегда означает действие. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    /** Небольшая кнопка внутри карточки, рядом с текстом, а не на всю ширину. */
    compact: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = ControlShape,
        color = if (enabled) Palette.LimeFill else Palette.CardHigh,
        contentColor = if (enabled) Palette.OnLime else Palette.TextHint,
        modifier = modifier.semantics { role = Role.Button }.heightIn(min = if (compact) 42.dp else 52.dp).scale(scale),
    ) {
        Row(
            if (compact) Modifier.padding(horizontal = 16.dp, vertical = 10.dp) else Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Второстепенная кнопка: тональная, без лайма. */
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    container: Color = softFill(),
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = ControlShape,
        color = container,
        contentColor = if (enabled) Palette.Ivory else Palette.TextHint,
        modifier = modifier.semantics { role = Role.Button }.heightIn(min = if (compact) 40.dp else 48.dp).scale(scale),
    ) {
        Row(
            if (compact) Modifier.padding(horizontal = 14.dp, vertical = 8.dp) else Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Полоса заполнения. */
@Composable
fun Meter(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = if (Look.flat) 4.dp else 7.dp,
    animated: Boolean = false,
    track: Color = Palette.Divider,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(track, MeterShape),
    ) {
        val target = progress.coerceIn(0f, 1f)
        val p = if (animated) {
            androidx.compose.animation.core.animateFloatAsState(target, androidx.compose.animation.core.tween(500), label = "meter").value
        } else {
            target
        }
        if (p > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(p)
                    .height(height)
                    .background(color, MeterShape),
            )
        }
    }
}

private val MeterShape = RoundedCornerShape(4.dp)

/** «Белок — 40 из 188 г» с полосой. */
@Composable
fun MacroBar(label: String, value: Int, target: Int, color: Color, modifier: Modifier = Modifier, unit: String = t("г")) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(t("{0} из {1} {2}", value, target, unit), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Meter(if (target > 0) value / target.toFloat() else 0f, color)
    }
}

/** Нейтральная плашка с фактом (повторы, оборудование). */
@Composable
fun FactPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(ControlShape)
            .background(softFill())
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = Palette.Ivory, maxLines = 1)
    }
}

/** Фильтр-пилюля: выбранная светлая, лайм остаётся только у действий. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, container: Color = softFill(), inset: Dp = 14.dp) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = ControlShape,
        color = if (selected) Palette.Ivory else container,
        contentColor = if (selected) Palette.OnFill else Palette.Ivory,
        modifier = modifier.heightIn(min = 40.dp),
    ) {
        Box(Modifier.padding(horizontal = inset, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Переключатель из нескольких вариантов. Выбранный залит целиком, без просвета до края дорожки, и при смене выбора
 * заливка едет на новое место; буквы светлеют ровно под ней. Обычной подсветки нажатия нет: она прямоугольная и
 * торчала из-под скруглённой заливки квадратом. Вместо неё чуть сжимается подпись.
 */
@Composable
fun SegmentedPills(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    container: Color = if (Look.flat || LocalOnCard.current) Palette.CardHigh else Palette.Rail,
) {
    val label = MaterialTheme.typography.labelLarge
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = LocalDensity.current
    // Когда вкладок много, место делится по длине подписей: иначе длинная сжимается одна, и буквы выходят разными.
    val shares = remember(options, label, density) {
        val raw = if (options.size < 4) {
            List(options.size) { 1f }
        } else {
            options.map { measurer.measure(it, label, maxLines = 1).size.width + with(density) { 18.dp.toPx() } }
        }
        raw.map { it / raw.sum() }
    }
    val from = shares.take(selected.coerceAtLeast(0)).sum()
    val left = animateFloatAsState(from, Motion.glide(), label = "from")
    val right = animateFloatAsState(from + (shares.getOrNull(selected) ?: 0f), Motion.glide(), label = "to")
    val shape = ControlShape
    val fill = remember { Path() }
    Box(modifier.fillMaxWidth().clip(shape).background(container)) {
        Row(Modifier.selectableGroup()) {
            options.forEachIndexed { i, title ->
                val source = remember { MutableInteractionSource() }
                SegmentLabel(
                    title, label, Palette.TextSecondary,
                    Modifier.weight(shares[i]).selectable(i == selected, source, indication = null, role = Role.RadioButton) { onSelect(i) }
                        .scale(pressScale(source, 0.93f)),
                )
            }
        }
        // Те же подписи поверх, видны только сквозь заливку.
        Row(
            Modifier.matchParentSize().clearAndSetSemantics { }.drawWithContent {
                val r = shape.topStart.toPx(size, this)
                fill.reset()
                fill.addRoundRect(RoundRect(left.value * size.width, 0f, right.value * size.width, size.height, CornerRadius(r)))
                drawPath(fill, Palette.Fill)
                clipPath(fill) { this@drawWithContent.drawContent() }
            },
        ) {
            options.forEachIndexed { i, title -> SegmentLabel(title, label, Palette.OnFill, Modifier.weight(shares[i])) }
        }
    }
}

@Composable
private fun SegmentLabel(title: String, style: TextStyle, color: Color, modifier: Modifier) {
    Box(modifier.heightIn(min = 44.dp).padding(vertical = 10.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
        // На узком экране длинная подпись уменьшается, а не обрезается.
        androidx.compose.foundation.text.BasicText(
            title,
            style = style.copy(color = color, textAlign = TextAlign.Center),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
    }
}

/**
 * Выключатель. Отвечает на нажатие сам: ползунок подрастает и едет. Ореола вокруг него нет.
 * @param onChange null — нажимается вся строка, тогда её [source] передают сюда
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, source: MutableInteractionSource? = null) {
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            interactionSource = source,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Ground,
                checkedTrackColor = Palette.Ivory,
                uncheckedThumbColor = Palette.TextSecondary,
                uncheckedTrackColor = Palette.CardHighest,
                uncheckedBorderColor = Palette.CardHighest,
            ),
        )
    }
}

/** Карточка выбора в анкете. Выбранная обведена светлой рамкой и отмечена галочкой. */
@Composable
fun ChoiceCard(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    Surface(
        selected = selected,
        onClick = onClick,
        interactionSource = source,
        shape = ControlShape,
        color = if (selected && (Look.flat || Look.dark)) Palette.CardHigh else Palette.Card,
        border = if (selected) BorderStroke(2.dp, Palette.Ivory) else null,
        modifier = modifier.fillMaxWidth().scale(scale).semantics { role = Role.RadioButton },
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (selected) Palette.Ivory else Palette.TextSecondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            if (selected) {
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Rounded.CheckCircle, contentDescription = t("Выбрано"), tint = Palette.Ivory, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Пара «подпись — значение» для строк профиля. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

/** Пара «значение / подпись» в столбик: 188 г — белок. */
@Composable
fun ValueLabel(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = Palette.Ivory) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

/** Ниже этой планки самая длинная тренировка недели не растягивается на всю высоту: 10 минут не должны выглядеть как час. */
private const val FULL_BAR_MIN = 45
private val BarHeight = 72.dp
private val ru get() = I18n.locale

/**
 * Неделя столбиками: высота — минуты тренировки. Пунктиром стоит ближайшая по плану, у дней без тренировки
 * только низкая черта. Сегодняшний день подписан ярче. Высота блока всегда одна: растут столбики, а не строка.
 */
@Composable
fun WeekBars(days: List<WeekDay>, today: LocalDate, modifier: Modifier = Modifier) {
    val full = days.maxOf { maxOf(it.minutes ?: 0, it.planned ?: 0) }.coerceAtLeast(FULL_BAR_MIN)
    val area = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() } + 2.dp + BarHeight
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { d ->
            val name = d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, ru).cap()
            val share = (d.minutes ?: d.planned)?.let { it / full.toFloat() }
            val height by animateDpAsState(if (share == null) 3.dp else (BarHeight * share).coerceAtLeast(8.dp), tween(350), label = "bar")
            Column(
                Modifier.weight(1f).clearAndSetSemantics {
                    contentDescription = name + (if (d.date == today) t(", сегодня") else "") + when {
                        d.minutes != null -> t(", тренировка {0}", minutesCount(d.minutes))
                        d.planned != null -> t(", по плану тренировка")
                        else -> ""
                    }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.height(area), Arrangement.Bottom, Alignment.CenterHorizontally) {
                    if (d.minutes != null) {
                        Text("${d.minutes}", style = MaterialTheme.typography.labelMedium.tabular(), color = Palette.TextSecondary, maxLines = 1, softWrap = false)
                        Spacer(Modifier.height(2.dp))
                    }
                    Box(
                        Modifier.fillMaxWidth().height(height).then(
                            when {
                                d.minutes != null -> Modifier.background(Palette.Fill, BarShape)
                                d.planned != null -> Modifier.drawBehind { drawPlanned() }
                                else -> Modifier.background(Palette.Track, BarShape)
                            },
                        ),
                    )
                }
                Text(
                    name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight(if (d.date == today) 700 else 500),
                    color = if (d.date == today || d.minutes != null) Palette.Ivory else Palette.TextHint,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

private val BarShape get() = if (Look.flat) RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp) else RoundedCornerShape(7.dp, 7.dp, 3.dp, 3.dp)

/** Контур будущего столбика: пунктир по бокам и сверху, снизу открыт. */
private fun DrawScope.drawPlanned() {
    val line = 1.5.dp.toPx()
    val r = (if (Look.flat) 4.dp else 7.dp).toPx()
    val l = line / 2
    val w = size.width - l
    val path = Path().apply {
        moveTo(l, size.height)
        lineTo(l, l + r)
        quadraticTo(l, l, l + r, l)
        lineTo(w - r, l)
        quadraticTo(w, l, w, l + r)
        lineTo(w, size.height)
    }
    drawPath(path, Palette.TextSecondary, style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
}

/** Тихая заметка о том, что раздел ещё в работе. */
@Composable
fun SoonNote(title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    SoftCard(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            TonalButton(action, onAction)
        }
    }
}

/**
 * Знак приложения: диск штанги, четверть которого подсвечена лаймом.
 * Совпадает с иконкой приложения.
 */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 72.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = s * 0.2f
        val r = s * 0.4f
        val topLeft = Offset(center.x - r, center.y - r)
        val arcSize = Size(r * 2, r * 2)
        drawArc(Palette.Ivory, 34f, 232f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Palette.LimeFill, -86f, 112f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawCircle(Palette.Ivory, radius = s * 0.1f, center = center)
    }
}

/**
 * Строка списка внутри карточки: заголовок, подпись под ним, справа значение и стрелка.
 * Вся строка — одна цель нажатия.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null,
    badge: String? = null,
    chevron: Boolean = true,
    subtitleColor: Color = Palette.TextSecondary,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.wideClick(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    FactPill(badge)
                }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        }
        if (chevron && onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Palette.Arrow,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Кнопка в строке заголовка или даты: открывает экран этого раздела. На подложке, потому что
 * голый текст рядом с заголовком читается как подпись, а не как кнопка.
 */
@Composable
fun HeaderButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = if (Look.flat || Look.dark) Palette.CardHighest else softFill(),
        contentColor = Palette.Ivory,
        modifier = modifier.semantics { role = Role.Button }.heightIn(min = 38.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge.capped(), maxLines = 1, softWrap = false)
        }
    }
}

/** Тихая текстовая ссылка: второстепенное действие без кнопки. */
@Composable
fun QuietLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.TextSecondary) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = modifier
            .clip(ControlShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
    )
}
