package com.trenapp.ui.screens.profile

import com.trenapp.i18n.t
import com.trenapp.ui.components.OnCard
import android.os.PersistableBundle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.backup.BackupManager
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Копия всех данных и выгрузки: что лежит на телефоне и как это забрать. */
@Composable
fun DataScreen(onBack: () -> Unit) {
    SubScreen(t("Данные"), onBack) {
        item { BackupBlock() }
        item { AiExportBlock() }
        item { TableBlock() }
    }
}

internal val NO_FILES: String get() = t("На телефоне нет приложения для выбора файлов")

/**
 * Одно действие с файлом. Живёт вместе с приложением, а не с экраном: система создаёт пустой файл ещё до записи,
 * и если уйти сразу, он так и остался бы пустым. Кто ушёл, узнаёт результат из всплывающей строки.
 */
private class FileTask(private val app: Context, private val scope: CoroutineScope) {
    var status by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
        private set
    var onScreen = true

    /** @param block возвращает, чем закончилось */
    fun run(failure: String, block: suspend () -> String) {
        if (busy) return
        busy = true
        status = null
        scope.launch {
            try {
                status = try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "$failure: ${e.message ?: e.javaClass.simpleName}"
                }
            } finally {
                busy = false
            }
            if (!onScreen) Toast.makeText(app, status, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun rememberFileTask(): FileTask {
    val container = appContainer()
    val app = LocalContext.current.applicationContext
    val task = remember { FileTask(app, container.appScope) }
    DisposableEffect(task) {
        task.onScreen = true
        onDispose { task.onScreen = false }
    }
    return task
}

/** Чем закончилось действие: стоит под своей кнопкой. */
@Composable
private fun Outcome(text: String?) {
    if (text != null) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 12.dp))
    }
}

/** Кнопка слева, ссылки справа; при крупном шрифте ссылки вместе уходят на следующую строку. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(button: @Composable () -> Unit, links: @Composable () -> Unit = {}) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        button()
        Row { links() }
    }
}

/**
 * Резервная копия. Автоматически данные уходят в аккаунт Google средствами Android,
 * вручную — в файл, который можно положить на Google Диск.
 */
@Composable
private fun BackupBlock() {
    val container = appContainer()
    val task = rememberFileTask()
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    val restore by container.backup.restore.collectAsStateWithLifecycle()
    val signedIn = container.account.state.collectAsStateWithLifecycle().value.email != null

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) task.run(t("Не удалось сохранить копию")) { container.backup.export(uri) ?: t("Копия сохранена") }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pending = uri }

    SettingsBlock(
        t("Резервная копия"),
        t("Android сам сохраняет данные в аккаунт Google раз в сутки, если копирование включено в настройках телефона. " +
            "Вручную копию можно положить на Google Диск или в любую папку."),
        band = true,
    ) {
        Actions(
            button = {
                TonalButton(
                    t("Сохранить копию"),
                    {
                        task.status = null
                        container.backup.clearError()
                        runCatching { save.launch(t("KuwatUp-копия-{0}.zip", LocalDate.now())) }.onFailure { task.status = NO_FILES }
                    },
                    enabled = !task.busy,
                    compact = true,
                    container = Palette.CardHighest,
                )
            },
            links = {
                QuietLink(t("Восстановить"), {
                    if (!task.busy) {
                        task.status = null
                        container.backup.clearError()
                        runCatching { open.launch(BACKUP_TYPES) }.onFailure { task.status = NO_FILES }
                    }
                })
            },
        )
        Outcome(task.status ?: (restore as? BackupManager.Restore.Failed)?.message)
    }

    pending?.let { uri ->
        ConfirmDialog(
            title = t("Восстановить из копии?"),
            text = t("Тренировки, программа, питание и профиль заменятся данными из файла. Приложение перезапустится.") +
                if (signedIn) t(" Потом записи сверятся с аккаунтом: останется то, что новее.") else "",
            confirm = t("Восстановить"),
            destructive = true,
            onConfirm = {
                pending = null
                task.status = null
                container.backup.startRestore(uri)
            },
            onDismiss = { pending = null },
        )
    }
    if (restore == BackupManager.Restore.Running) RestoringDialog()
}

/** Копия на Диске числится то одним типом, то другим: загруженная с компьютера под Windows — вторым. */
internal val BACKUP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

@Composable
internal fun RestoringDialog() {
    // Закрыть нельзя: пока данные заменяются, записывать в приложение нечего.
    OnCard {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            containerColor = Palette.Card,
            title = { Text(t("Восстанавливаю…"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory) },
            text = {
                Text(
                    t("Приложение само перезапустится, когда закончит."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
            },
        )
    }
}

private val exportPeriods get() = listOf(30 to t("30 дней"), 90 to t("90 дней"), 365 to t("Год"), null to t("Всё"))

/**
 * Все данные одним текстовым файлом для анализа в чате с ИИ. Файл уходит через
 * системное «Поделиться»: можно сразу выбрать ChatGPT, Claude, Gemini или мессенджер.
 */
@Composable
private fun AiExportBlock() {
    val container = appContainer()
    val context = LocalContext.current
    val app = context.applicationContext
    val task = rememberFileTask()
    var period by rememberSaveable { mutableIntStateOf(1) }

    fun withText(failure: String, block: suspend (String) -> String) {
        val days = exportPeriods[period].first
        task.run(failure) { block(container.aiExport.build(days)) }
    }

    // Собираем текст здесь, а не до выбора файла: пока он открыт, система могла выгрузить приложение.
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            withText(t("Не удалось сохранить файл")) { text ->
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: error(t("нет доступа к файлу"))
                }
                t("Файл сохранён")
            }
        }
    }

    SettingsBlock(
        t("Разбор в ИИ"),
        t("Профиль, тренировки, питание, вес, дни поста и программа одним файлом для ChatGPT или Claude. " +
            "Что проанализировать, уже написано в начале файла. Это данные о здоровье: дальше с ними обращаются по правилам сервиса, который вы выберете."),
    ) {
        SegmentedPills(
            options = exportPeriods.map { it.second },
            selected = period,
            onSelect = { period = it },
            modifier = Modifier.padding(top = 14.dp),
        )
        Actions(
            button = {
                TonalButton(
                    t("Отправить"),
                    {
                        withText(t("Не удалось собрать данные")) { text ->
                            val file = container.aiExport.writeShareFile(text)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .putExtra(Intent.EXTRA_SUBJECT, t("KuwatUp: мои данные"))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            send.clipData = ClipData.newRawUri(file.name, uri)
                            if (task.onScreen) {
                                context.startActivity(Intent.createChooser(send, t("Куда отправить данные")))
                                t("Файл {0}, {1}", file.name, kb(text))
                            } else {
                                // Окно «Поделиться» поверх другого раздела ни к чему.
                                t("Файл не отправлен: вы ушли с экрана «Данные»")
                            }
                        }
                    },
                    enabled = !task.busy,
                    compact = true,
                    container = Palette.CardHighest,
                )
            },
            links = {
                QuietLink(t("Сохранить"), {
                    if (!task.busy) {
                        task.status = null
                        runCatching { save.launch(container.aiExport.fileName()) }.onFailure { task.status = NO_FILES }
                    }
                })
                QuietLink(t("Копировать"), {
                    withText(t("Не удалось собрать данные")) { text ->
                        if (text.length > 400_000) {
                            t("Данных слишком много для буфера обмена ({0}). Отправьте файлом или выберите период короче.", kb(text))
                        } else {
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                ClipData.newPlainText("KuwatUp", text).apply {
                                    // Android 13+ не покажет содержимое во всплывающем окне буфера.
                                    description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                                },
                            )
                            t("Скопировано {0}: вставьте в чат с ИИ", kb(text))
                        }
                    }
                })
            },
        )
        Outcome(task.status)
    }
}

private fun kb(text: String): String {
    val bytes = text.toByteArray().size
    return if (bytes < 1024) t("{0} Б", bytes) else t("{0} КБ", (bytes + 512) / 1024)
}

/** Все подходы таблицей CSV. */
@Composable
private fun TableBlock() {
    val container = appContainer()
    val task = rememberFileTask()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            task.run(t("Не удалось сохранить файл")) {
                val n = container.export.exportWorkouts(uri).getOrThrow()
                if (n == 0) t("Пока нет завершённых тренировок: файл пустой") else t("Выгружено подходов: {0}", n)
            }
        }
    }

    SettingsBlock(
        t("Таблица тренировок"),
        t("Все подходы для Excel и Google Таблиц: вес, повторы, время, отдых, пульс на кардио."),
        band = true,
    ) {
        Actions(
            button = {
                TonalButton(
                    t("Сохранить таблицу"),
                    {
                        task.status = null
                        runCatching { export.launch(t("KuwatUp-тренировки-{0}.csv", LocalDate.now())) }.onFailure { task.status = NO_FILES }
                    },
                    enabled = !task.busy,
                    compact = true,
                    container = Palette.CardHighest,
                )
            },
        )
        Outcome(task.status)
    }
}
