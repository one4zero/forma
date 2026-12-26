package com.trenapp.data.sync

import com.trenapp.i18n.t
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Build
import android.util.Base64
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import com.trenapp.BuildConfig
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.repo.BodyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

/**
 * Аккаунт и синхронизация. Телефон остаётся главным: без входа и без связи всё работает как раньше, а обмен идёт
 * сам — при открытии приложения, через несколько секунд после правки и при выходе из него.
 *
 * @param seeded встроенные продукты загружены: записи из аккаунта могут на них ссылаться
 */
class AccountSync(
    private val app: Application,
    private val db: AppDatabase,
    private val profile: ProfileStore,
    private val seeded: Job,
    private val scope: CoroutineScope,
) {
    data class State(
        /** Почта вошедшего; null — входа нет. */
        val email: String?,
        val name: String,
        val running: Boolean,
        /** Когда последний раз всё сошлось, мс; 0 — ни разу. */
        val lastAt: Long,
        /** Что не получилось, готовой фразой. */
        val problem: String?,
        /** Аккаунт как раз удаляют: входить пока нельзя, новый вход записал бы данные в то, что вот-вот исчезнет. */
        val deleting: Boolean = false,
    )

    sealed interface SignIn {
        data object Done : SignIn

        /**
         * На телефоне записи другого аккаунта: спросить, добавлять ли их сюда ([confirm] или [decline]).
         * @param again почта та же: прежний аккаунт удалили, и это новый
         */
        data class OtherAccount(val session: Session, val again: Boolean) : SignIn
        data class Failed(val message: String) : SignIn
    }

    private val config: CloudConfig = config(app)
    private val cloud = Cloud(config)
    private val store = AccountStore(app)
    private val engine = SyncEngine(cloud, Home(), store)
    private val mutex = Mutex()

    /** В сборке есть настройки сервера: без них входить некуда. */
    val available: Boolean get() = config.ready
    val webClientId: String get() = config.webClientId

    private val _state = MutableStateFlow(store.session.let { State(it?.email, it?.name.orEmpty(), false, store.lastAt, if (it == null) store.lost else null) })
    val state: StateFlow<State> = _state

    /** Обмен прошёл, а в аккаунте ничего не нашлось. */
    val empty: Boolean get() = store.cursor == null

    private var again = false
    private var job: Job? = null

    init {
        if (available) watch()
    }

    @OptIn(FlowPreview::class)
    private fun watch() {
        scope.launch {
            // Ждём именно новую правку: неудачная отправка базу тоже трогает, и повторы пошли бы без конца.
            combine(db.syncDao().waiting(), profile.synced, state.map { it.email }) { waiting, settings, email -> Triple(waiting, settings, email) }
                .distinctUntilChanged()
                .debounce(PAUSE_MS)
                .collect { (waiting, settings, email) -> if (email != null && (waiting > 0 || dirty(settings))) request() }
        }
    }

    private fun dirty(settings: Map<String, Any>): Boolean {
        val agreed = store.settings
        return SettingsMerge.merge(settings, agreed, agreed, 0).push
    }

    /** Приложение открыли: забрать то, что сделали на другом телефоне. */
    fun onOpen() {
        val s = _state.value
        if (s.email != null && (s.problem != null || System.currentTimeMillis() - s.lastAt !in 0..FRESH_MS)) request()
    }

    /** Приложение свернули: не ждать паузы, отдать правки сразу. */
    fun onClose() {
        if (_state.value.email == null) return
        scope.launch { if (db.syncDao().waiting().first() > 0L || dirty(profile.synced.first())) request() }
    }

    /** Синхронизировать сейчас. Во время обмена просьба запоминается: после него будет ещё один. */
    fun request() {
        if (store.session == null) return
        if (job?.isActive == true) {
            again = true
            return
        }
        job = scope.launch {
            do {
                again = false
                run()
            } while (again)
        }
    }

    private suspend fun run(): Unit = mutex.withLock {
        val session = store.session ?: return
        // Пока шёл обмен, могли выйти или войти под другим: тогда его исход уже ни к чему.
        fun current() = store.session?.uid == session.uid
        _state.update { it.copy(running = true) }
        val problem = try {
            seeded.join()
            withContext(Dispatchers.IO) { exchange(session) }
            store.lastAt = System.currentTimeMillis()
            null
        } catch (e: CancellationException) {
            if (current()) _state.update { it.copy(running = false) }
            throw e
        } catch (e: CloudException.NoAccount) {
            lose(t("Аккаунт удалён. Записи остались на этом телефоне"), ::current)
        } catch (e: CloudException.SignedOut) {
            lose(t("Вход больше не действует. Войдите снова"), ::current)
        } catch (e: Exception) {
            // Профиля ещё нет — телефон новый, и ждали мы загрузки, а не отправки.
            explain(e, if (profile.profile.first().onboarded) SAVED else NOT_LOADED)
        }
        val now = store.session
        if (now == null || current()) _state.value = State(now?.email, now?.name.orEmpty(), false, store.lastAt, if (now == null) store.lost else problem)
    }

    /** Часы телефона могут спешить или отставать: если сервер не принял токен, берём свежий и пробуем ещё раз. */
    private suspend fun exchange(session: Session) {
        var known = session
        val keep: (Session) -> Unit = {
            store.renew(known, it)
            known = it
        }
        try {
            try {
                engine.sync(session, keep)
            } catch (_: CloudException.TokenExpired) {
                engine.sync(known.copy(until = 0), keep)
            }
        } catch (e: CloudException.Failed) {
            if (e.code != 403) throw e
            // Так отвечает и аккаунт, который удалили с другого телефона. Свежий токен скажет, есть ли он ещё. Самим
            // токеном не пользуемся: он новее отметки об удалении, и правила пустили бы с ним запись в удалённое.
            cloud.fresh(known.copy(until = 0))
            throw CloudException.Refused(e.message.orEmpty())
        }
    }

    /** Вход пропал сам. Причину помним: экран могут открыть и через неделю. */
    private fun lose(why: String, current: () -> Boolean): String {
        if (current()) {
            store.lost = why
            store.session = null
        }
        return why
    }

    /** @param googleToken что выдал экран входа Google */
    suspend fun signIn(googleToken: String): SignIn {
        val session = try {
            withContext(Dispatchers.IO) { cloud.signIn(googleToken) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SignIn.Failed(explain(e, t("Попробуйте войти ещё раз")))
        }
        if (store.owner.isNotEmpty() && store.owner != session.uid) return SignIn.OtherAccount(session, again = session.email == store.ownerEmail)
        confirm(session)
        return SignIn.Done
    }

    /** Передумали. Аккаунт, который завёл этот вход, никому не нужен. */
    fun decline(session: Session) {
        if (session.created) scope.launch(Dispatchers.IO) { runCatching { cloud.deleteUser(session) } }
    }

    fun confirm(session: Session) {
        store.session = session
        store.ownerEmail = session.email
        store.lost = null
        _state.value = State(session.email, session.name, false, if (store.owner == session.uid) store.lastAt else 0, null)
        request()
    }

    /** Дождаться конца обмена: на новом телефоне анкета не нужна, если профиль пришёл из аккаунта. */
    suspend fun await() {
        job?.join()
    }

    /** Записи остаются и на телефоне, и в аккаунте. Обмена, который ещё идёт, не ждём: без сети это была бы минута. */
    fun signOut() {
        job?.cancel()
        leave()
    }

    /** Вошли не туда. Если оттуда ничего не пришло, забываем этот аккаунт совсем: спрашивать о его записях незачем. */
    fun switchAccount() {
        job?.cancel()
        if (empty) forget() else leave()
    }

    private fun leave() {
        store.session = null
        store.lost = null
        _state.value = State(null, "", false, store.lastAt, null)
    }

    /** Аккаунта больше нет, и сверять с ним нечего. */
    private fun forget() {
        store.owner = ""
        store.ownerEmail = ""
        store.lastAt = 0
        leave()
    }

    /**
     * Стирает записи с сервера и сам аккаунт. На телефоне всё остаётся.
     * @param googleToken свежий вход: удалить может только владелец
     * @return чем закончилось, готовой фразой
     */
    suspend fun delete(googleToken: String): String {
        job?.cancel()
        return mutex.withLock {
            val mine = store.session ?: return t("Вы уже вышли из аккаунта")
            val other = t("Это другой аккаунт. Выберите {0}", mine.email)
            val session = try {
                withContext(Dispatchers.IO) { cloud.signIn(googleToken, create = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudException.NoAccount) {
                if (emailOf(googleToken) != mine.email) return other
                forget()
                return t("Аккаунт уже удалён. Записи остались на этом телефоне")
            } catch (e: Exception) {
                return explain(e, t("Аккаунт не удалён, попробуйте ещё раз"))
            }
            if (session.uid != mine.uid) return other
            // Выходим до удаления: если оно оборвётся на середине, телефон не должен отправить всё обратно или
            // принять пустой сервер за настоящий.
            forget()
            // Приложение могут закрыть посреди удаления: тогда об этом скажет экран аккаунта, когда его откроют снова.
            store.lost = UNFINISHED
            _state.update { it.copy(deleting = true) }
            try {
                withContext(Dispatchers.IO) {
                    cloud.deleteAll(session)
                    cloud.deleteUser(session)
                }
                if (store.session == null) store.lost = null
                t("Аккаунт и записи на сервере удалены")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (store.session == null) _state.update { it.copy(problem = UNFINISHED) }
                UNFINISHED
            } finally {
                _state.update { it.copy(deleting = false) }
            }
        }
    }

    /** Почта внутри токена Google. */
    private fun emailOf(googleToken: String): String? = runCatching {
        JSONObject(String(Base64.decode(googleToken.split('.')[1], Base64.URL_SAFE))).getString("email")
    }.getOrNull()

    /** @param then что с записями или что делать дальше */
    private fun explain(e: Exception, then: String): String = when (e) {
        is IOException -> t("Нет связи с сервером. {0}", then)
        is CloudException.Quota -> t("Сервер сегодня перегружен. {0}", then)
        is CloudException.Conflict -> t("Другой телефон сейчас тоже синхронизируется. Попробуйте ещё раз")
        is CloudException.TokenExpired -> t("Сервер не принял вход. Проверьте, верно ли идут часы телефона")
        is CloudException.Refused -> t("Сервер пока не принимает записи этого аккаунта. Они остались на телефоне, попробуйте позже")
        is CloudException.Failed -> t("Сервер ответил ошибкой {0}: {1}. {2}", e.code, e.message, then)
        else -> t("Не получилось: {0}", e.message ?: e.javaClass.simpleName)
    }

    private inner class Home : SyncHome {
        override suspend fun <T> tx(block: (SyncStore) -> T): T = db.withTransaction { block(SyncStore(RoomSql(db.openHelper.writableDatabase))) }
        override suspend fun settings(): Map<String, Any> = profile.synced.first()
        override suspend fun setSettings(values: Map<String, Any?>) = profile.setSynced(values)
        override fun knows(key: String, value: Any?): Boolean = profile.isSynced(key, value)
        override suspend fun format(): String = tx { it.format() } + "-" + profile.syncedKeys

        /** Норма считается по весу из профиля, а он всегда равен последнему взвешиванию: оно могло прийти с другого телефона. */
        override suspend fun arrived() = BodyRepository(db.bodyMetricDao(), db.bodyMeasureDao(), profile).onSynced()
    }

    private companion object {
        /** Пауза после правки: подход за подходом не должен гонять сеть. */
        const val PAUSE_MS = 8_000L

        val SAVED: String get() = t("Записи сохранены на телефоне и уйдут, когда вы откроете приложение со связью")

        val NOT_LOADED: String get() = t("Записи из аккаунта ещё не загрузились. Попробуйте ещё раз чуть позже")

        val UNFINISHED: String get() = t("Удаление не закончено, часть записей могла остаться на сервере. Войдите в этот аккаунт ещё раз и повторите удаление")

        /** Открыли снова так скоро — забирать ещё нечего. */
        const val FRESH_MS = 60_000L

        fun config(app: Application): CloudConfig {
            // Проба на эмуляторе Firebase: -PcloudTest=10.0.2.2. В обычной сборке пусто.
            val test = BuildConfig.CLOUD_TEST
            if (test.isNotEmpty()) {
                return CloudConfig(
                    "test", "demo-kuwatup", "test", emptyMap(),
                    "http://$test:9099/identitytoolkit.googleapis.com/v1", "http://$test:9099/securetoken.googleapis.com/v1", "http://$test:8080/v1",
                )
            }
            return CloudConfig(
                BuildConfig.CLOUD_KEY, BuildConfig.CLOUD_PROJECT, BuildConfig.CLOUD_CLIENT,
                buildMap {
                    put("X-Android-Package", app.packageName)
                    certificate(app)?.let { put("X-Android-Cert", it) }
                },
            )
        }

        /** SHA-1 ключа, которым подписано приложение. */
        @SuppressLint("PackageManagerGetSignatures")
        @Suppress("DEPRECATION")
        fun certificate(app: Application): String? = runCatching {
            val pm = app.packageManager
            val sign = if (Build.VERSION.SDK_INT >= 28) {
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners.first()
            } else {
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNATURES).signatures!!.first()
            }
            MessageDigest.getInstance("SHA-1").digest(sign.toByteArray()).joinToString("") { "%02X".format(it) }
        }.getOrNull()
    }
}

/** Запросы синхронизации к базе приложения. */
private class RoomSql(private val db: SupportSQLiteDatabase) : SyncSql {
    override fun query(sql: String, vararg args: Any?): List<Map<String, Any?>> = db.query(SimpleSQLiteQuery(sql, args)).use { c ->
        val names = c.columnNames
        buildList(c.count) {
            while (c.moveToNext()) {
                add(
                    names.indices.associate { i ->
                        names[i] to when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            else -> c.getString(i)
                        }
                    },
                )
            }
        }
    }

    override fun exec(sql: String, vararg args: Any?) = db.compileStatement(sql).use {
        SimpleSQLiteQuery.bind(it, args)
        it.executeUpdateDelete()
        Unit
    }

    override fun insert(sql: String, vararg args: Any?): Long = db.compileStatement(sql).use {
        SimpleSQLiteQuery.bind(it, args)
        it.executeInsert()
    }
}
