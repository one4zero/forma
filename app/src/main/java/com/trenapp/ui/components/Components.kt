package com.trenapp.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.ui.theme.Palette

val CardShape = RoundedCornerShape(20.dp)

/** Мягкая пружина при нажатии: единственная «живая» реакция интерфейса. */
@Composable
private fun pressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    return scale
}

/** Тональная карточка без рамки: одна мысль на карточку. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = Palette.Card,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val scale = if (onClick != null) pressScale(source) else 1f
    Surface(
        modifier = modifier.fillMaxWidth().scale(scale),
        shape = CardShape,
        color = color,
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (onClick != null) {
                        Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(padding),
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
        modifier.fillMaxWidth().padding(top = 20.dp, bottom = 2.dp),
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
    Column(modifier.padding(top = 12.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
        if (supporting != null) {
            Spacer(Modifier.height(4.dp))
            Text(supporting, style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
        }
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
        shape = CircleShape,
        color = if (enabled) Palette.Lime else Palette.CardHigh,
        contentColor = if (enabled) Palette.OnLime else Palette.TextHint,
        modifier = modifier.heightIn(min = if (compact) 40.dp else 48.dp).scale(scale),
    ) {
        Row(
            if (compact) Modifier.padding(horizontal = 16.dp, vertical = 9.dp) else Modifier.padding(horizontal = 22.dp, vertical = 13.dp),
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

/** Второстепенная кнопка: тональная, без лайма. */
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressScale(source)
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = CircleShape,
        color = Palette.CardHighest,
        contentColor = if (enabled) Palette.Ivory else Palette.TextHint,
        modifier = modifier.heightIn(min = if (compact) 36.dp else 42.dp).scale(scale),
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

/** Полоса заполнения на мягкой дорожке. */
@Composable
fun Meter(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp, animated: Boolean = false) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(Palette.CardHighest),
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
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** «Белок — 40 из 188 г» с полосой. */
@Composable
fun MacroBar(label: String, value: Int, target: Int, color: Color, modifier: Modifier = Modifier, unit: String = "г") {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text("$value из $target $unit", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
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
            .clip(CircleShape)
            .background(Palette.CardHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = Palette.Ivory, maxLines = 1)
    }
}

/** Фильтр-пилюля: выбранная светлая, лайм остаётся только у действий. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, container: Color = Palette.Card) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Palette.Ivory else container,
        contentColor = if (selected) Palette.Ground else Palette.Ivory,
        modifier = modifier.heightIn(min = 36.dp),
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Переключатель из нескольких вариантов; активный — светлый. */
@Composable
fun SegmentedPills(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Palette.Card,
) {
    Surface(shape = CircleShape, color = container, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { i, title ->
                val isSel = i == selected
                Surface(
                    onClick = { onSelect(i) },
                    shape = CircleShape,
                    color = if (isSel) Palette.Ivory else container,
                    contentColor = if (isSel) Palette.Ground else Palette.TextSecondary,
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) {
                        // На узком экране длинная подпись уменьшается, а не обрезается.
                        val style = MaterialTheme.typography.labelLarge
                        androidx.compose.foundation.text.BasicText(
                            title,
                            style = style.copy(color = androidx.compose.material3.LocalContentColor.current, textAlign = TextAlign.Center),
                            maxLines = 1,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                                minFontSize = 8.sp,
                                maxFontSize = style.fontSize,
                                stepSize = 0.5.sp,
                            ),
                        )
                    }
                }
            }
        }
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
        onClick = onClick,
        interactionSource = source,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Palette.CardHigh else Palette.Card,
        border = if (selected) BorderStroke(2.dp, Palette.Ivory) else null,
        modifier = modifier.fillMaxWidth().scale(scale),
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
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Выбрано", tint = Palette.Ivory, modifier = Modifier.size(24.dp))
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

data class DayMark(val label: String, val isToday: Boolean, val isDone: Boolean)

/**
 * Неделя из семи отметок. Выполненный день «прокомпостирован»: залит светлым
 * и отмечен галочкой. Сегодняшний день обведён.
 */
@Composable
fun WeekStrip(days: List<DayMark>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    d.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (d.isToday) Palette.Ivory else Palette.TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (d.isDone) Palette.Ivory else Palette.CardHigh)
                        .then(if (d.isToday && !d.isDone) Modifier.border(2.dp, Palette.Ivory, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (d.isDone) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Тренировка выполнена",
                            tint = Palette.Ground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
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
        drawArc(Palette.Lime, -86f, 112f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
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
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    FactPill(badge)
                }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        if (chevron && onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Palette.TextHint,
                modifier = Modifier.size(20.dp),
            )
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
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
    )
}
