package com.trenapp.data.backup

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.trenapp.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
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
 * на этом или другом телефоне.
 */
class BackupManager(private val app: Application, private val db: AppDatabase) {

    private val dbFile: File get() = app.getDatabasePath(AppDatabase.NAME)
    private val prefsFile: File get() = File(app.filesDir, PREFS_PATH)

    /** Пишет копию в [uri]. Возвращает текст ошибки или null при успехе. */
    suspend fun export(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val out = app.contentResolver.openOutputStream(uri, "wt") ?: return@runCatching "Не удалось открыть файл для записи"
            val sql = db.openHelper.writableDatabase
            // Пока идёт копирование, никто не пишет в базу: файл получается целостным.
            sql.beginTransaction()
            try {
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry(MANIFEST))
                    val manifest = JSONObject()
                        .put("app", "FORMA")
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
            null
        }.getOrElse { "Не удалось сохранить копию: ${it.message ?: it.javaClass.simpleName}" }
    }

    /**
     * Проверяет копию и заменяет ею текущие данные. После успеха приложение нужно
     * перезапустить ([restart]): база и настройки уже подменены на диске.
     * Возвращает текст ошибки или null при успехе.
     */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        val tmp = File(app.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            val input = app.contentResolver.openInputStream(uri) ?: return@withContext "Не удалось открыть файл"
            input.use { unzip(it, tmp) }
            val newDb = File(tmp, DB_ENTRY)
            if (!newDb.exists()) return@withContext "Это не копия FORMA: в файле нет данных приложения"
            if (!isSqlite(newDb)) return@withContext "Файл копии повреждён"
            val version = runCatching {
                SQLiteDatabase.openDatabase(newDb.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
                    d.rawQuery("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'exercises'", null).use { c ->
                        c.moveToFirst()
                        if (c.getInt(0) == 0) -1 else d.version
                    }
                }
            }.getOrDefault(-1)
            if (version < 1) return@withContext "Файл копии повреждён"
            if (version > AppDatabase.VERSION) return@withContext "Копия сделана в более новой версии FORMA. Сначала обновите приложение"

            db.close()
            replace(newDb, dbFile)
            listOf("-journal", "-wal", "-shm").forEach { File(dbFile.path + it).delete() }
            val newPrefs = File(tmp, PREFS_ENTRY)
            if (newPrefs.exists()) replace(newPrefs, prefsFile)
            null
        } catch (e: Exception) {
            "Не удалось восстановить: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Перезапуск после восстановления: новый процесс откроет подменённые файлы. */
    fun restart(activity: Activity) {
        val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.finishAffinity()
        if (intent != null) app.startActivity(intent)
        exitProcess(0)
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
                            require(total <= MAX_BYTES) { "файл слишком большой" }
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

    /** Замена через временный файл рядом и переименование: целевой файл не бывает наполовину записан. */
    private fun replace(src: File, target: File) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".restore")
        src.copyTo(part, overwrite = true)
        if (!part.renameTo(target)) {
            target.delete()
            check(part.renameTo(target)) { "не удалось заменить ${target.name}" }
        }
    }

    companion object {
        private const val FORMAT = 1
        private const val MANIFEST = "forma.json"
        private const val DB_ENTRY = "trenapp.db"
        private const val PREFS_ENTRY = "settings.preferences_pb"
        private const val PREFS_PATH = "datastore/settings.preferences_pb"
        private const val MAX_BYTES = 200L * 1024 * 1024
    }
}
