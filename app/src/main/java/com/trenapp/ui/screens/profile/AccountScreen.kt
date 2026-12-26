package com.trenapp.ui.screens.profile

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.sync.AccountSync
import com.trenapp.data.sync.GoogleSignIn
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Вход через Google: одно и то же с экрана аккаунта и из анкеты. Живёт вместе с приложением: окно Google может
 * закрыть экран, а вход должен дойти до конца.
 */
class SignInFlow(private val account: AccountSync, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    /** Вошли под другим аккаунтом: ждём ответа, добавлять ли в него записи с телефона. */
    var other by mutableStateOf<AccountSync.SignIn.OtherAccount?>(null)
        private set

    /** @param after что сделать, когда первый обмен закончится; null — не ждать его */
    fun start(activity: Activity?, after: (suspend () -> Unit)? = null) = go { ask(activity, after) }

    /** Вошли не в тот аккаунт: выйти и сразу спросить другой. */
    fun change(activity: Activity?, after: suspend () -> Unit) = go {
        account.switchAccount()
        if (activity != null) GoogleSignIn.forget(activity)
        ask(activity, after)
    }

    private suspend fun ask(activity: Activity?, after: (suspend () -> Unit)?) {
        when (val r = GoogleSignIn.ask(activity ?: return, account.webClientId)) {
            GoogleSignIn.Result.Cancelled -> Unit
            is GoogleSignIn.Result.Failed -> message = r.message
            is GoogleSignIn.Result.Token -> when (val s = account.signIn(r.value)) {
                AccountSync.SignIn.Done -> finish(after)
                is AccountSync.SignIn.OtherAccount -> other = s
                is AccountSync.SignIn.Failed -> message = s.message
            }
        }
    }

    /** Войти получилось, а забрать записи — нет. */
    fun retry(after: suspend () -> Unit) = go {
        account.request()
        finish(after)
    }

    fun answer(add: Boolean, after: (suspend () -> Unit)? = null) {
        val session = other?.session ?: return
        other = null
        if (add) {
            go {
                account.confirm(session)
                finish(after)
            }
        } else {
            account.decline(session)
        }
    }

    fun delete(activity: Activity?) = go {
        when (val r = GoogleSignIn.ask(activity ?: return@go, account.webClientId)) {
            GoogleSignIn.Result.Cancelled -> Unit
            is GoogleSignIn.Result.Failed -> message = r.message
            is GoogleSignIn.Result.Token -> message = account.delete(r.value)
        }
    }

    fun signOut(activity: Activity?) = go {
        account.signOut()
        if (activity != null) GoogleSignIn.forget(activity)
    }

    private suspend fun finish(after: (suspend () -> Unit)?) {
        if (after == null) return
        account.await()
        after()
    }

    fun say(text: String?) {
        message = text
    }

    private fun go(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun rememberSignIn(): SignInFlow {
    val container = appContainer()
    return remember { SignInFlow(container.account, container.appScope) }
}

/** Вошли под другим аккаунтом, а на телефоне записи прежнего: они уйдут и сюда, поэтому спрашиваем. */
@Composable
fun OtherAccountDialog(flow: SignInFlow, after: (suspend () -> Unit)? = null) {
    val other = flow.other ?: return
    val email = other.session.email
    ConfirmDialog(
        title = "Добавить записи в этот аккаунт?",
        text = if (other.again) {
            "Прежний аккаунт $email удалён, это новый. После входа записи с телефона появятся в нём."
        } else {
            "На телефоне записи, которые вы синхронизировали с другим аккаунтом. После входа они появятся и в $email."
        },
        confirm = "Добавить",
        onConfirm = { flow.answer(true, after) },
        onDismiss = { flow.answer(false) },
    )
}

@Composable
fun AccountScreen(onBack: () -> Unit) {
    val container = appContainer()
    val state by container.account.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val flow = rememberSignIn()
    var asking by rememberSaveable { mutableStateOf("") }

    SubScreen("Аккаунт", onBack) {
        item {
            Block(top = 12.dp, bottom = 26.dp) {
                val email = state.email
                if (state.deleting) {
                    Text("Удаляю аккаунт…", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    Note("Записи стираются с сервера. На этом телефоне они останутся.")
                } else if (email == null) {
                    Text("Одни записи на всех телефонах", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    Note("Войдите через Google, и тренировки, программа, питание, вес и профиль появятся на каждом вашем телефоне. Записи с этого телефона добавятся к аккаунту.")
                    Note("Без интернета всё работает как раньше: изменения уйдут, когда вы откроете приложение со связью.")
                    Spacer(Modifier.height(20.dp))
                    PillButton(if (flow.busy) "Вхожу…" else "Войти через Google", { flow.start(activity) }, Modifier.fillMaxWidth(), enabled = !flow.busy)
                    Outcome(flow.message ?: state.problem)
                } else {
                    Text(state.name.ifBlank { email }, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    if (state.name.isNotBlank()) Text(email, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                    Text(
                        syncText(state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.problem != null && !state.running) Palette.Fat else Palette.TextSecondary,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    TonalButton("Синхронизировать", { container.account.request() }, enabled = !state.running && !flow.busy, compact = true)
                    Outcome(flow.message)
                }
            }
        }
        item {
            SettingsBlock(
                "Что хранится в аккаунте",
                "Тренировки с пульсом, программа, дневник питания, вода, вес и замеры, профиль, дни поста и город с примерными координатами, " +
                    "точность около 5 км. Записи лежат на сервере Google в Европе, другим пользователям их не видно. Почту и имя хранит " +
                    "служба входа Google. Звук, датчик пульса и разрешения у каждого телефона свои.",
                band = true,
            ) {}
        }
        if (state.email != null) {
            item {
                Column(Modifier.padding(top = onSheet(10.dp))) {
                    QuietLink("Выйти", { asking = OUT })
                    QuietLink("Удалить аккаунт", { asking = DELETE })
                }
            }
        }
    }

    OtherAccountDialog(flow)
    when (asking) {
        OUT -> ConfirmDialog(
            title = "Выйти из аккаунта?",
            text = "Записи останутся и на телефоне, и в аккаунте. Новые изменения перестанут синхронизироваться, пока вы снова не войдёте.",
            confirm = "Выйти",
            onConfirm = { asking = ""; flow.signOut(activity) },
            onDismiss = { asking = "" },
        )
        DELETE -> ConfirmDialog(
            title = "Удалить аккаунт?",
            text = "Все записи сотрутся с сервера навсегда. На этом телефоне они останутся. Google попросит войти ещё раз: так мы проверим, что это вы.",
            confirm = "Удалить",
            destructive = true,
            onConfirm = { asking = ""; flow.delete(activity) },
            onDismiss = { asking = "" },
        )
    }
}

private const val OUT = "out"
private const val DELETE = "delete"

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Outcome(text: String?) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 14.dp))
}

/** Строка под почтой и в списке настроек. */
internal fun syncText(s: AccountSync.State, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String = when {
    s.running -> "Синхронизирую…"
    s.problem != null -> s.problem
    s.lastAt == 0L -> "Ещё не синхронизировано"
    else -> {
        val at = Instant.ofEpochMilli(s.lastAt).atZone(zone)
        val day = when (at.toLocalDate()) {
            today -> "сегодня"
            today.minusDays(1) -> "вчера"
            else -> at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru")))
        }
        "Синхронизировано $day в ${at.format(DateTimeFormatter.ofPattern("H:mm"))}"
    }
}
