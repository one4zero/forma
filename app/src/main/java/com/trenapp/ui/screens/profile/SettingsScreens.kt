package com.trenapp.ui.screens.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.i18n.t
import com.trenapp.BuildConfig
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.trenapp.ui.components.BrandMark
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette

/** Страница загрузки: APK и что изменилось в каждой версии. */
private const val RELEASES_URL = "https://github.com/one4zero/kuwatup/releases"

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
internal fun SubScreen(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PagePad, end = PagePad, top = onSheet(8.dp), bottom = listEnd(28.dp)),
            content = content,
        )
    }
}

/**
 * Раздел настроек: заголовок, пояснение и содержимое. Соседние разделы чередуют полосу и фон,
 * поэтому границу видно без черты; на карточках каждый стоит на своей карточке.
 */
@Composable
internal fun SettingsBlock(title: String, note: String?, band: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable ColumnScope.() -> Unit = {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp))
        }
        content()
    }
    if (band) {
        Slab(top = 20.dp, bottom = 16.dp, content = body)
    } else {
        Block(top = 22.dp, bottom = 26.dp, content = body)
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit, onOpenPrivacy: () -> Unit) {
    val version = rememberVersionName()
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val email = remember { contact(context) }

    SubScreen(t("О приложении"), onBack) {
        item {
            Block(top = 12.dp, bottom = 26.dp, cardTop = 22.dp) {
                Column(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandMark(size = 56.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("KuwatUp", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
                    Text(t("Версия {0}", version), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
                Text(
                    t("Дневник тренировок и питания для зала и дома. Программа собирается под цель, график и снаряжение, " +
                        "подсказывает, когда добавить вес, а когда разгрузиться. Норма калорий, БЖУ, " +
                        "клетчатки и воды считается из профиля, дни поста учитываются."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    t("Работает без интернета и без аккаунта: записи хранятся на этом телефоне.") + " " +
                        (if (appContainer().account.available) t("Если войти через Google, они синхронизируются между вашими телефонами.") + " " else "") +
                        t("Если в телефоне включено резервное копирование, Android хранит копию в вашем аккаунте Google."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(medicalNote(), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
        }
        item {
            Slab(top = 8.dp, bottom = 8.dp) {
                ListRow(title = t("Политика конфиденциальности"), onClick = onOpenPrivacy)
                Hairline()
                ListRow(
                    title = t("Написать разработчику"),
                    subtitle = email,
                    onClick = {
                        runCatching { uri.openUri("mailto:$email?subject=KuwatUp%20$version") }.onFailure {
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("KuwatUp", email))
                            Toast.makeText(context, t("Почтового приложения нет. Адрес скопирован"), Toast.LENGTH_LONG).show()
                        }
                    },
                )
                // В Google Play обновления приходят из самого магазина, и ссылка на APK там запрещена.
                if (!BuildConfig.STORE) {
                    Hairline()
                    ListRow(
                        title = t("Новые версии"),
                        subtitle = t("APK и что изменилось, на GitHub"),
                        onClick = { runCatching { uri.openUri(RELEASES_URL) } },
                    )
                }
            }
        }
        item {
            SettingsBlock(
                t("Фигура с мышцами"),
                t("Сделана из открытой 3D-модели Écorché, автор Charleeh. Модель собрана из BodyParts3D, " +
                    "© The Database Center for Life Science, и Z-Anatomy, автор Gauthier Kervyn. " +
                    "Для KuwatUp изменена."),
            ) {
                Spacer(Modifier.height(8.dp))
                ListRow(
                    title = t("Модель Écorché"),
                    subtitle = t("Страница автора на GitHub"),
                    onClick = { runCatching { uri.openUri(MODEL_URL) } },
                )
                Hairline()
                ListRow(
                    title = t("Лицензии"),
                    subtitle = t("Фигура, шрифты, продукты, библиотеки"),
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
        listOf("figure.txt", "OFL-SofiaSans.txt", "usda.txt", "libraries.txt").map { name ->
            // Лицензия шрифта и так на английском, остальные есть на двух языках.
            val file = if (I18n.lang == Lang.RU || name.startsWith("OFL")) name else name.replace(".txt", ".en.txt")
            context.assets.open("licenses/$file").bufferedReader().use { it.readText().trim() }
        }
    }
    SubScreen(t("Лицензии"), onBack) {
        item { LicenseBlock(t("Фигура с мышцами"), texts[0]) }
        item { LicenseBlock(t("Шрифты Sofia Sans и Sofia Sans Semi Condensed"), texts[1], band = true) }
        item { LicenseBlock(t("Состав продуктов"), texts[2]) }
        item { LicenseBlock(t("Библиотеки"), texts[3], band = true) }
    }
}

@Composable
private fun LicenseBlock(title: String, text: String, band: Boolean = false) {
    SettingsBlock(title, null, band) {
        SelectionContainer(Modifier.padding(top = 6.dp)) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}
