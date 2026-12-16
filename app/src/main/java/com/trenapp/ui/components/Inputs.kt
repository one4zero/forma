package com.trenapp.ui.components

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * Компактное числовое поле для таблицы подходов: крупная цифра по центру,
 * единица измерения мелко под ней.
 */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    decimal: Boolean = false,
    enabled: Boolean = true,
    dimmed: Boolean = false,
) {
    val focus = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var focused by remember { mutableStateOf(false) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    // При фокусе выделяем всё число: в зале проще сразу набрать новое, чем стирать старое.
    LaunchedEffect(focused) {
        if (focused) {
            delay(30)
            field = field.copy(selection = TextRange(0, field.text.length))
        }
    }
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (dimmed) Palette.Card else Palette.CardHigh),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicTextField(
                value = field,
                onValueChange = { v ->
                    val filtered = v.text.filter { it.isDigit() || (decimal && (it == ',' || it == '.')) }.take(6).replace('.', ',')
                    field = if (filtered == v.text) v else TextFieldValue(filtered, TextRange(filtered.length))
                    if (filtered != value) onValueChange(filtered)
                },
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = if (dimmed) Palette.TextSecondary else Palette.Ivory,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(Palette.Lime),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                        if (field.text.isEmpty()) {
                            Text("—", style = MaterialTheme.typography.titleMedium, color = Palette.TextHint)
                        }
                        inner()
                    }
                },
            )
            Text(unit, style = MaterialTheme.typography.labelSmall, color = Palette.TextHint)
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
    dismiss: String = "Отмена",
    destructive: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.CardHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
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

fun formatTimer(ms: Long): String {
    val total = ((ms + 999) / 1000).coerceAtLeast(0)
    return "${total / 60}:${"%02d".format(total % 60)}"
}
