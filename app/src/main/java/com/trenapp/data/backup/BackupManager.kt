package com.trenapp.data.backup

import com.trenapp.i18n.t
import android.app.Application
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.sync.AccountStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

/**
 * Резервная копия в файл: zip с базой и настройками профиля. Файл можно сохранить
 * куда угодно через системное окно выбора, в том числе на Google Диск, и восстановить
 * на этом или другом телефоне. Копии прежней FORMA (до 1.4) устроены так же и тоже подходят.
 */
class BackupManager(private val app: Application, private val db: AppDatabase, private val scope: CoroutineScope) {

    sealed interface Restore {
        data object Idle : Restore
        data object Running : Restore
        data class Failed(val message: String) : Restore
    }

    private val _restore = MutableStateFlow<Restore>(Restore.Idle)
    val restore: StateFlow<Restore> = _restore

    /**
     * Восстановление живёт вместе с приложением, а не с экраном: если уйти с «Настроек» на середине,
     * оно всё равно дойдёт до конца и до перезапуска.
     */
    fun startRestore(uri: Uri) {
        if (_restore.value == Restore.Running) return
        _restore.value = Restore.Running
        scope.launch {
            val error = import(uri)
            if (error == null) restart() else _restore.value = Restore.Failed(error)
        }
    }

    /** Начали другое действие с копией: прошлая ошибка к нему не относится. */
    fun clearError() {
        val now = _restore.value
        if (now is Restore.Failed) _restore.compareAndSet(now, Restore.Idle)
    }

    private val dbFile: File get() = app.getDatabasePath(AppDatabase.NAME)
    private val prefsFile: File get() = File(app.filesDir, PREFS_PATH)

    /**
     * Пишет копию в [uri]. Возвращает текст ошибки или null при успехе. Архив сначала собирается в кэше: если места
     * не хватит, выбранный файл останется нетронутым. Сорвалась сама запись — недописанный файл удаляем,
     * иначе он лежал бы в папке под видом хорошей копии.
     */
    suspend fun export(uri: Uri): String? = exporting.withLock { write(uri) }

    /** Архив в кэше один: вторая копия ждёт, пока допишется первая. */
    private val exporting = Mutex()

    private suspend fun write(uri: Uri): String? = withContext(Dispatchers.IO) {
        val tmp = File(app.cacheDir, "backup.zip")
        try {
            pack(tmp)
            val out = app.contentResolver.openOutputStream(uri, "wt") ?: error(t("файл не открывается для записи"))
            try {
                out.use { o -> tmp.inputStream().use { it.copyTo(o) } }
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
                throw e
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            dropEmpty(uri)
            t("Не удалось сохранить копию: {0}", e.message ?: e.javaClass.simpleName)
        } finally {
            tmp.delete()
        }
    }

    /** Файл система создаёт заранее, пустым. Не вышло его заполнить — убираем; старую копию, выбранную для замены, не трогаем. */
    private fun dropEmpty(uri: Uri) {
        runCatching {
            val size = app.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize }
            if (size == 0L) DocumentsContract.deleteDocument(app.contentResolver, uri)
        }
    }

    private fun pack(file: File) {
        val sql = db.openHelper.writableDatabase
        // Пока идёт копирование, никто не пишет в базу: файл получается целостным.
        sql.beginTransaction()
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST))
                val manifest = JSONObject()
                    .put("app", "KuwatUp")
                    .put("format", FORMAT)
                    .put("dbVersion", sql.version)
                    .put("createdAt", System.currentTimeMillis())
                zip.write(manifest.toString(2).toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(DB_ENTRY))
                dbFile.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                if (prefsFile.exists()) {
                    zip.putNextEntry(ZipEntry(PREFS_ENTRY))
                    prefsFile.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } finally {
            sql.endTransaction()
        }
    }

    /**
     * Проверяет копию и заменяет ею текущие данные. Возвращает текст ошибки, если данные остались
     * прежними, или null, если база уже закрыта: тогда приложение обязательно перезапускают ([restart]),
     * даже если замена сорвалась, — с закрытой базой оно ничего не запишет.
     */
    private suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        val tmp = File(app.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            val input = app.contentResolver.openInputStream(uri) ?: return@withContext t("Не удалось открыть файл")
            input.use { unzip(it, tmp) }
            val newDb = File(tmp, DB_ENTRY)
            if (!newDb.exists()) return@withContext t("Это не резервная копия: в файле нет данных приложения")
            if (!isSqlite(newDb)) return@withContext t("Файл копии повреждён")
            val version = runCatching {
                SQLiteDatabase.openDatabase(newDb.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
                    d.rawQuery("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'exercises'", null).use { c ->
                        c.moveToFirst()
                        if (c.getInt(0) == 0) -1 else d.version
                    }
                }
            }.getOrDefault(-1)
            if (version < 1) return@withContext t("Файл копии повреждён")
            if (version > AppDatabase.VERSION) return@withContext t("Копия сделана в более новой версии. Сначала обновите приложение")

            if (!opens(newDb)) return@withContext t("Файл копии повреждён")

            // Всё, что может не получиться (место, запись), делаем до закрытия базы. После него — только переименования.
            val newPrefs = File(tmp, PREFS_ENTRY).takeIf { it.exists() }
            val dbPart = stage(newDb, dbFile)
            val prefsPart = newPrefs?.let {
                try {
                    stage(it, prefsFile)
                } catch (e: Exception) {
                    dbPart.delete()
                    throw e
                }
            }
            db.close()
            runCatching {
                swap(dbPart, dbFile)
                listOf("-journal", "-wal", "-shm").forEach { File(dbFile.path + it).delete() }
                if (prefsPart != null) swap(prefsPart, prefsFile)
                AccountStore.restored(app)
            }
            null
        } catch (e: Exception) {
            t("Не удалось восстановить: {0}", e.message ?: e.javaClass.simpleName)
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Перезапуск после восстановления: новый процесс откроет подменённые файлы. */
    private fun restart() {
        val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        runCatching { if (intent != null) app.startActivity(intent) }
        exitProcess(0)
    }

    /**
     * Открывает базу из копии так же, как это сделает приложение: с переносом со старых версий и сверкой
     * таблиц. Негодная копия иначе роняла бы приложение при каждом запуске.
     */
    private fun opens(file: File): Boolean {
        val trial = app.getDatabasePath(TRIAL)
        trial.parentFile?.mkdirs()
        return try {
            file.copyTo(trial, overwrite = true)
            val room = AppDatabase.create(app, TRIAL)
            try {
                room.openHelper.writableDatabase.query("SELECT count(*) FROM workout_sets").use { it.moveToFirst() }
            } finally {
                room.close()
            }
        } catch (e: java.io.IOException) {
            throw e
        } catch (e: android.database.sqlite.SQLiteFullException) {
            throw e
        } catch (_: Exception) {
            false
        } finally {
            SQLiteDatabase.deleteDatabase(trial)
        }
    }

    /** Берёт из архива только известные файлы и не больше [MAX_BYTES]. */
    private fun unzip(input: InputStream, dir: File) {
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (!entry.isDirectory && (name == DB_ENTRY || name == PREFS_ENTRY)) {
                    File(dir, name).outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = zip.read(buf)
                            if (n < 0) break
                            total += n
                            require(total <= MAX_BYTES) { t("файл слишком большой") }
                            out.write(buf, 0, n)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun isSqlite(f: File): Boolean = f.inputStream().use { s ->
        val head = ByteArray(16)
        s.read(head) == 16 && String(head, 0, 15, Charsets.US_ASCII) == "SQLite format 3"
    }

    /** Кладёт файл рядом с целевым: замена потом — одно переименование, целевой файл не бывает наполовину записан. */
    private fun stage(src: File, target: File): File {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".restore")
        try {
            src.copyTo(part, overwrite = true)
        } catch (e: Exception) {
            part.delete()
            throw e
        }
        return part
    }

    private fun swap(part: File, target: File) {
        if (!part.renameTo(target)) {
            target.delete()
            check(part.renameTo(target)) { t("не удалось заменить {0}", target.name) }
        }
    }

    companion object {
        private const val FORMAT = 1
        private const val TRIAL = "restore_check.db"
        private const val MANIFEST = "kuwatup.json"
        private const val DB_ENTRY = "trenapp.db"
        private const val PREFS_ENTRY = "settings.preferences_pb"
        private const val PREFS_PATH = "datastore/settings.preferences_pb"
        private const val MAX_BYTES = 200L * 1024 * 1024
    }
}
