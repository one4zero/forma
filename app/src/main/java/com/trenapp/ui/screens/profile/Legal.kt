package com.trenapp.ui.screens.profile

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.trenapp.R
import com.trenapp.domain.BodyAssessor
import com.trenapp.i18n.I18n
import com.trenapp.i18n.t
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette

/** Чего приложение не делает. Стоит в «О приложении» и в конце анкеты, то же самое в описании в магазине. */
internal fun medicalNote(): String =
    t("KuwatUp не медицинское изделие: не ставит диагнозов и не лечит. При болезнях, беременности и постоянных лекарствах до тренировок, диеты, поста и добавок посоветуйтесь с врачом.")

/** Политика лежит в самом приложении и открывается без интернета. Из этих же файлов tools/store/site.py делает страницу. */
private fun policy(context: Context): List<String> =
    legal(context, "privacy.${I18n.lang.tag}.txt").replace("{contact}", contact(context)).split("\n\n")

/** Почта для вопросов: она же в политике, на сайте и в Google Play. */
internal fun contact(context: Context): String = legal(context, "contact.txt")

private fun legal(context: Context, name: String) =
    context.assets.open("legal/$name").bufferedReader().use { it.readText() }.replace("\r\n", "\n").trim()

@Composable
internal fun PolicyText() {
    val context = LocalContext.current
    val parts = remember(I18n.lang) { policy(context) }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Первая строка — заголовок страницы, на экране он уже есть.
            parts.drop(1).forEach { p ->
                if (p.startsWith("# ")) {
                    Text(p.drop(2), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 10.dp))
                } else {
                    Text(p, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                }
            }
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    SubScreen(t("Политика конфиденциальности"), onBack) {
        item { Block(top = 12.dp, bottom = 26.dp) { PolicyText() } }
    }
}

/** Что уйдёт на сервер и зачем: до входа, отдельно от политики, с ответом человека. */
@Composable
internal fun ConsentSheet(onAgree: () -> Unit, onDismiss: () -> Unit) {
    var whole by rememberSaveable { mutableStateOf(false) }
    AppSheet(
        onDismiss,
        bottom = { close ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GoogleButton(t("Войти через Google"), { close(onAgree) }, Modifier.fillMaxWidth())
                QuietLink(t("Не сейчас"), { close(onDismiss) })
            }
        },
    ) {
        Text(t("Что уйдёт в аккаунт"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        listOf(
            t("KuwatUp будет хранить на сервере Google в Европе ваши записи: тренировки с пульсом и заметками, программу, питание, воду, добавки, вес и замеры, " +
                "профиль (имя, пол, год рождения, рост, цель, опыт, активность, место и снаряжение), дни поста и город с примерными координатами."),
            t("Это нужно только для того, чтобы записи были на всех ваших телефонах. Они уходят после входа и при каждом изменении. Рекламы нет, данные не продаются и не передаются."),
            t("Имя, почту и ссылку на фото профиля хранит служба входа Google в США. Удалить всё можно в любой момент: «Профиль», «Настройки», «Аккаунт», «Удалить аккаунт»."),
            t("Входя, вы соглашаетесь на это и подтверждаете, что вам есть {0} лет.", BodyAssessor.YOUNGEST),
        ).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 10.dp))
        }
        if (whole) {
            PolicyText()
            Spacer(Modifier.height(16.dp))
        } else {
            QuietLink(t("Политика конфиденциальности"), { whole = true }, Modifier.offset(x = (-6).dp))
        }
    }
}

/** Кнопка по правилам Google: их знак, белая или почти чёрная, с тонкой рамкой. */
@Composable
internal fun GoogleButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val dark = Look.dark
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (dark) Color(0xFF131314) else Color.White,
        border = BorderStroke(1.dp, if (dark) Color(0xFF8E918F) else Color(0xFF747775)),
        modifier = modifier.alpha(if (enabled) 1f else 0.6f),
    ) {
        Row(
            Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_google), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F),
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
