package com.trenapp.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.BrandMark
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

private val restOptions = listOf(60, 90, 120, 180)

private fun restLabel(sec: Int) = if (sec % 60 == 0) "${sec / 60} мин" else "${sec / 60}:${"%02d".format(sec % 60)}"

/** Страница загрузки: APK и что изменилось в каждой версии. */
private const val RELEASES_URL = "https://github.com/one4zero/forma/releases"

/** Откуда фигура с мышцами: страница модели и её автора. */
private const val MODEL_URL = "https://github.com/Charleeh/ecorche"

@Composable
internal fun rememberVersionName(): String {
    val context = LocalContext.current
    return remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
}

/** Экран второго уровня из «Профиля»: стрелка назад, заголовок и список карточек. */
@Composable
private fun SubScreen(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Всё, что настраивается один раз: отдых, сигналы, пульс, выгрузка и резервная копия. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val scope = rememberCoroutineScope()

    SubScreen("Настройки", onBack) {
        item {
            SoftCard {
                Text("Отдых между подходами", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Text(
                    "Для свободных тренировок: в программе отдых задан у каждого упражнения.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                SegmentedPills(
                    options = restOptions.map(::restLabel),
                    selected = restOptions.indexOf(profile.restTimerSec).coerceAtLeast(0),
                    onSelect = { i -> scope.launch { container.profileStore.setRestTimer(restOptions[i]) } },
                    container = Palette.CardHigh,
                )
            }
        }
        item { SignalsCard() }
        item { PulseCard() }
        item { AiExportCard() }
        item { BackupCard() }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit) {
    val version = rememberVersionName()
    val uri = LocalUriHandler.current

    SubScreen("О приложении", onBack) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark(size = 56.dp)
                Spacer(Modifier.height(12.dp))
                Text("FORMA", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                Text("Версия $version", style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
        }
        item {
            SoftCard {
                Text(
                    "Дневник тренировок и питания для зала. Программа собирается под цель и график, " +
                        "подсказывает, когда добавить вес, а когда разгрузиться. Норма калорий, БЖУ, " +
                        "клетчатки и воды считается из профиля, дни поста учитываются.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Работает без интернета и без аккаунта: записи хранятся на этом телефоне. " +
                        "Если в телефоне включено резервное копирование, Android сохраняет их в ваш аккаунт Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
        }
        item {
            SoftCard(padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                ListRow(
                    title = "Новые версии",
                    subtitle = "APK и что изменилось, на GitHub",
                    onClick = { runCatching { uri.openUri(RELEASES_URL) } },
                )
            }
        }
        item {
            SoftCard(padding = PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 2.dp)) {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text("Фигура с мышцами", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Сделана из открытой 3D-модели Écorché, автор Charleeh. Модель собрана из BodyParts3D, " +
                            "© The Database Center for Life Science, и Z-Anatomy, автор Gauthier Kervyn. " +
                            "Для FORMA изменена.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                ListRow(
                    title = "Модель Écorché",
                    subtitle = "Страница автора на GitHub",
                    onClick = { runCatching { uri.openUri(MODEL_URL) } },
                )
                HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(horizontal = 4.dp))
                ListRow(
                    title = "Лицензии",
                    subtitle = "Фигура CC BY-SA 4.0, шрифты OFL 1.1",
                    onClick = onOpenLicenses,
                )
            }
        }
    }
}

/** Чужие материалы в приложении и их условия. Тексты лежат в assets/licenses: они обязаны быть внутри APK. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val texts = remember {
        listOf("figure.txt", "OFL-Nunito.txt", "OFL-SofiaSans.txt").map { name ->
            context.assets.open("licenses/$name").bufferedReader().use { it.readText().trim() }
        }
    }
    SubScreen("Лицензии", onBack) {
        item { LicenseCard("Фигура с мышцами", texts[0]) }
        item { LicenseCard("Шрифт Nunito", texts[1]) }
        item { LicenseCard("Шрифт Sofia Sans", texts[2]) }
    }
}

@Composable
private fun LicenseCard(title: String, text: String) {
    SoftCard {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(6.dp))
        SelectionContainer {
            Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}
