package com.trenapp.ui.screens.profile

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.i18n.t
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.theme.Palette

@Composable
internal fun LanguageRow() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    val picked = remember(I18n.lang) { I18n.picked(context) }
    ListRow(
        title = t("Язык"),
        subtitle = if (picked == null) t("{0}, как в телефоне", I18n.lang.own) else picked.own,
        onClick = { open = true },
    )
    if (open) LanguageSheet { open = false }
}

/** Языки названы на самих себе: свой найдёт и тот, кто не читает на нынешнем. */
@Composable
internal fun LanguageSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val picked = remember { I18n.picked(context) }
    AppSheet(onDismiss) { close ->
        Text(t("Язык"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 8.dp))
        (listOf(null) + Lang.entries).forEach { l ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = l == picked, role = Role.RadioButton) {
                        close {
                            onDismiss()
                            if (l != picked) I18n.pick(context, l) { activity?.recreate() }
                        }
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = l == picked,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = Palette.Ivory, unselectedColor = Palette.TextHint),
                )
                Column(Modifier.padding(start = 14.dp)) {
                    Text(l?.own ?: t("Как в телефоне"), style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
                }
            }
        }
    }
}
