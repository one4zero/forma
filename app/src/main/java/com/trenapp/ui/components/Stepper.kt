package com.trenapp.ui.components

import com.trenapp.i18n.t
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette

/** Строка «подпись, минус, значение, плюс». Кнопка гаснет на краю диапазона. */
@Composable
fun StepperRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    canMinus: Boolean = true,
    canPlus: Boolean = true,
    valueWidth: Dp = 76.dp,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
        StepButton(Icons.Rounded.Remove, t("{0}: меньше", label), onMinus, canMinus)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ivory,
            modifier = Modifier.width(valueWidth),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        StepButton(Icons.Rounded.Add, t("{0}: больше", label), onPlus, canPlus)
    }
}

/**
 * Количество: минус, поле с числом и плюс. Число можно менять шагами [step] или нажать на него и вписать своё.
 * Больше верхнего края [range] ввести нельзя, под строкой появляется подсказка.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmountRow(
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var field by remember { mutableStateOf(TextFieldValue("$value", TextRange("$value".length))) }
    // Последнее число, которое сообщило само поле: другое значение пришло снаружи, от кнопок или быстрого выбора.
    var sent by remember { mutableIntStateOf(value) }
    var focused by remember { mutableStateOf(false) }
    // Число до правки: к нему возвращаемся, если поле стёрли, а ноль здесь невозможен.
    var before by remember { mutableIntStateOf(value) }
    var tooMuch by remember { mutableStateOf(false) }
    if (value != sent) {
        sent = value
        before = value
        tooMuch = false
        field = TextFieldValue("$value", TextRange("$value".length))
    }
    val requester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focused) {
        if (focused) {
            // Число выделяется целиком: проще сразу набрать новое.
            delay(30)
            field = field.copy(selection = TextRange(0, field.text.length))
        } else {
            tooMuch = false
            field = TextFieldValue("$sent", TextRange("$sent".length))
        }
    }
    // Кнопками до нуля доходят, только когда ноль возможен; меньше шага можно вписать самому.
    val floor = if (range.first == 0) 0 else step
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // В узком окне с крупным шрифтом кнопки встают под подпись, а не ломают её по слогам.
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(end = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton(Icons.Rounded.Remove, t("{0}: меньше", label), { onChange((value - step).coerceAtLeast(floor)) }, value > floor)
                Row(
                    Modifier
                        .padding(horizontal = 6.dp)
                        .width(104.dp)
                        .heightIn(min = 46.dp)
                        .clip(ControlShape)
                        .background(Palette.Field)
                        .then(if (focused) Modifier.border(2.dp, Palette.Lime, ControlShape) else Modifier.border(1.dp, Palette.TextHint, ControlShape))
                        .clickable(interactionSource = null, indication = null, onClickLabel = t("Вписать число")) {
                            requester.requestFocus()
                            keyboard?.show()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = field,
                        onValueChange = { v ->
                            val digits = v.text.filter { it.isDigit() }.trimStart('0').ifEmpty { if (v.text.any { it == '0' }) "0" else "" }
                            val n = digits.toIntOrNull()
                            if (digits.length > 6 || (n != null && n > range.last)) {
                                tooMuch = true
                            } else {
                                tooMuch = false
                                field = if (digits == v.text) v else TextFieldValue(digits, TextRange(digits.length))
                                // Стёртое поле — это ноль или прежнее число, а не последняя оставшаяся цифра.
                                val now = n?.takeIf { it in range } ?: if (range.first == 0) 0 else before
                                if (now != sent) {
                                    sent = now
                                    onChange(now)
                                }
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.capped().copy(color = Palette.Ivory),
                        cursorBrush = SolidColor(Palette.Lime),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier
                            .width(IntrinsicSize.Min)
                            .widthIn(min = 12.dp)
                            .focusRequester(requester)
                            .onFocusChanged {
                                if (it.isFocused && !focused) before = sent
                                focused = it.isFocused
                            }
                            .semantics { contentDescription = "$label, $unit" },
                    )
                    Text(
                        unit,
                        style = MaterialTheme.typography.bodySmall.capped(),
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                StepButton(Icons.Rounded.Add, t("{0}: больше", label), { onChange((value + step).coerceAtMost(range.last)) }, value < range.last)
            }
        }
        if (tooMuch) {
            Text(
                t("Не больше {0} {1} за раз", range.last, unit),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit, enabled: Boolean) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (enabled) Palette.CardHighest else Palette.CardHigh,
        modifier = Modifier.size(46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (enabled) Palette.Ivory else Palette.TextHint.copy(alpha = 0.5f))
        }
    }
}

