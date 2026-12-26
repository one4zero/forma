package com.trenapp.ui.components

import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Palette

/** Что можно убрать с картинки, которой делятся. */
enum class SharePart(private val ruTitle: String) {
    TITLE(k("Заголовок")),
    DATE(k("Дата")),
    RECORDS(k("Рекорды")),
    COMPARE(k("Сравнение")),
    MONTH(k("Месяц")),
    WEIGHT(k("Вес тела")),
    ;

    val title: String get() = tr(ruTitle)


    companion object {
        /** Скрытое, как оно лежит в настройках; незнакомое пропускаем. */
        fun of(names: Set<String>): Set<SharePart> = entries.filter { it.name in names }.toSet()
    }
}

/** Своих слов на картинке помещается немного. Половинку эмодзи на краю не оставляем. */
fun shareWords(s: String): String = s.take(SHARE_WORDS).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }

private const val SHARE_WORDS = 200

/** Части картинки: светлая видна, тёмная скрыта. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SharePills(parts: List<SharePart>, hidden: Set<SharePart>, onHide: (SharePart, Boolean) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        parts.forEach { p -> FilterPill(p.title, p !in hidden, { onHide(p, p !in hidden) }, inset = 12.dp) }
    }
}

/** Своё на картинку: ощущения, с кем занимались. Не заполнили — на картинке пусто. */
@Composable
internal fun ShareWordsField(text: String, onText: (String) -> Unit) {
    val focus = LocalFocusManager.current
    TextField(
        value = text,
        onValueChange = { onText(shareWords(it)) },
        placeholder = { Text(t("Добавить своё: ощущения, мысли"), style = MaterialTheme.typography.bodyLarge) },
        maxLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        shape = ControlShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.CardHigh,
            unfocusedContainerColor = Palette.CardHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedPlaceholderColor = Palette.TextHint,
            unfocusedPlaceholderColor = Palette.TextSecondary,
            cursorColor = Palette.Lime,
            focusedTextColor = Palette.Ivory,
            unfocusedTextColor = Palette.Ivory,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
