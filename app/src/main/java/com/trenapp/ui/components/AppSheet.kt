package com.trenapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

/**
 * Шторка снизу: подробности или выбор действия поверх экрана. Содержимое получает close: она плавно
 * уезжает и только потом выполняет переданное действие. Второе быстрое нажатие уже ничего не делает.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    /** Кнопка под содержимым: не прокручивается вместе с ним и стоит над клавиатурой. */
    bottom: (@Composable (close: (() -> Unit) -> Unit) -> Unit)? = null,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Unit = { then ->
        if (!closing) {
            closing = true
            scope.launch { state.hide() }.invokeOnCompletion {
                onDismiss()
                then()
            }
        }
    }
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = state,
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            Column(Modifier.navigationBarsPadding().then(if (bottom != null) Modifier.imePadding() else Modifier)) {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(start = PagePad, end = PagePad, bottom = if (bottom == null) 24.dp else 12.dp),
                ) { content(close) }
                if (bottom != null) Box(Modifier.padding(start = PagePad, end = PagePad, top = 10.dp, bottom = 14.dp)) { bottom(close) }
            }
        }
    }
}

/** Действие в шторке: значок, название и, если нужно, уточнение под ним. */
@Composable
fun SheetAction(icon: ImageVector, text: String, note: String? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Palette.Card, shape = ControlShape) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Palette.TextSecondary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
    }
}
