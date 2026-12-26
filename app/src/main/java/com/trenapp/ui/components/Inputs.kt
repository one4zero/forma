package com.trenapp.ui.components

import com.trenapp.i18n.I18n
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.trenapp.ui.theme.Figure
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.delay

/** Числовое поле: у текущего подхода число крупно и единица рядом с ним, у остальных единица под числом. */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    decimal: Boolean = false,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    /** Подход, который делают сейчас: поле на полосе, число крупно слева, единица рядом. */
    big: Boolean = false,
    /** Фон поля: на полосе и вне её он разный, иначе поле сливается. */
    container: Color = Palette.Field,
    /** Что стоит в пустом поле: например, прошлое значение. */
    hint: String = "–",
    /** Клавиша ввода ведёт в следующее поле, а не прячет клавиатуру. */
    next: Boolean = false,
    onFocus: (Boolean) -> Unit = {},
) {
    val number = if (big) Figure.field.capped() else MaterialTheme.typography.titleMedium
    val focus = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    // При фокусе выделяем всё число: в зале проще сразу набрать новое, чем стирать старое.
    LaunchedEffect(focused) {
        if (focused) {
            delay(30)
            field = field.copy(selection = TextRange(0, field.text.length))
        }
    }
    val input: @Composable (Modifier, TextStyle) -> Unit = { m, number ->
        BasicTextField(
            value = field,
            onValueChange = { v ->
                val filtered = v.text.filter { it.isDigit() || (decimal && (it == ',' || it == '.')) }.take(6).replace('.', I18n.comma)
                field = if (filtered == v.text) v else TextFieldValue(filtered, TextRange(filtered.length))
                if (filtered != value) onValueChange(filtered)
            },
            enabled = enabled,
            singleLine = true,
            textStyle = number.copy(
                color = if (dimmed) Palette.TextSecondary else Palette.Ivory,
                textAlign = if (big) TextAlign.Start else TextAlign.Center,
            ),
            cursorBrush = SolidColor(Palette.Lime),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = if (next) ImeAction.Next else ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }, onNext = { focus.moveFocus(FocusDirection.Down) }),
            modifier = m.focusRequester(requester).onFocusChanged {
                if (focused != it.isFocused) onFocus(it.isFocused)
                focused = it.isFocused
            },
            decorationBox = { inner ->
                Box(contentAlignment = if (big) Alignment.CenterStart else Alignment.Center) {
                    if (field.text.isEmpty()) Text(hint, style = number, color = Palette.TextHint)
                    inner()
                }
            },
        )
    }
    if (big) {
        val keyboard = LocalSoftwareKeyboardController.current
        val measurer = rememberTextMeasurer()
        val unitStyle = MaterialTheme.typography.bodySmall.capped(1.15f)
        BoxWithConstraints(
            modifier
                .clip(ControlShape)
                .background(container)
                .then(if (focused) Modifier.border(2.dp, Palette.Lime, ControlShape) else Modifier)
                // Нажимают на всё поле, а не только на цифры. Клавиатуру зовём сами: если её спрятали
                // жестом «назад», поле остаётся в фокусе и второй раз её не поднимает.
                .clickable(interactionSource = null, indication = null) { requester.requestFocus(); keyboard?.show() }
                .heightIn(min = 60.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Число видно целиком: «102,5» на узком телефоне становится мельче, а не теряет первую цифру.
            val room = constraints.maxWidth - measurer.measure(unit, unitStyle).size.width - with(LocalDensity.current) { 9.dp.toPx() }
            val need = measurer.measure(field.text.ifEmpty { hint }, number).size.width
            val k = (room / need).coerceIn(0.5f, 1f)
            Row {
                input(
                    Modifier.weight(1f, fill = false).width(IntrinsicSize.Min).widthIn(min = 20.dp).alignByBaseline(),
                    if (k < 1f) number.copy(fontSize = number.fontSize * k) else number,
                )
                Text(
                    unit,
                    style = unitStyle,
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp).alignByBaseline(),
                )
            }
        }
    } else {
        Column(
            modifier
                .clip(ControlShape)
                .background(if (dimmed) Palette.Card else container)
                .heightIn(min = 54.dp)
                .padding(top = 2.dp, bottom = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            input(Modifier.fillMaxWidth().padding(horizontal = 6.dp), number)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = Palette.TextSecondary)
        }
    }
}

/** Диалог подтверждения в стиле приложения. Подтверждающая кнопка лаймовая, отмена нейтральная. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = t("Отмена"),
    destructive: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    OnCard {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Palette.Card,
            shape = MaterialTheme.shapes.large,
            title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory) },
            text = {
                // Окно с полями ввода может не влезть над клавиатурой: прокручивается.
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    if (content != null) {
                        Spacer(Modifier.height(16.dp))
                        content()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(confirm, style = MaterialTheme.typography.labelLarge, color = if (destructive) Palette.Danger else Palette.Lime)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(dismiss, style = MaterialTheme.typography.labelLarge, color = Palette.TextSecondary)
                }
            },
        )
    }
}

fun formatTimer(ms: Long): String {
    val total = ((ms + 999) / 1000).coerceAtLeast(0)
    return "${total / 60}:${"%02d".format(total % 60)}"
}
