package com.trenapp.data.sync

import java.time.Instant

/** Что запоминается между обменами. Лежит отдельно от настроек: в резервную копию не входит. */
interface SyncMemory {
    /** С чьим аккаунтом согласованы отметки «отправлено»; пусто — ни с чьим. */
    var owner: String

    /** Время последнего полученного документа. */
    var cursor: String?

    /** Настройки, согласованные с сервером. */
    var settings: Map<String, WireRow>

    /** [SyncHome.format] при последнем обмене; пусто — обменов ещё не было или приложение было старым. */
    var format: String
}

/** База и настройки телефона. */
interface SyncHome {
    /** Всё внутри — одной транзакцией. */
    suspend fun <T> tx(block: (SyncStore) -> T): T
    suspend fun settings(): Map<String, Any>

    /** null — убрать настройку. */
    suspend fun setSettings(values: Map<String, Any?>)

    /** Есть ли здесь такая настройка. Другой телефон мог обновиться раньше: незнакомое не трогаем и не стираем. */
    fun knows(key: String, value: Any?): Boolean = true

    /** Что понимает эта версия приложения: столбцы и настройки. Меняется, когда их становится больше. */
    suspend fun format(): String = tx { it.format() }

    /** Записи пришли: привести в порядок то, что из них выводится. */
    suspend fun arrived() = Unit
}

/**
 * Один обмен с сервером: сначала забрать чужие правки, потом отдать свои. Прервать можно в любом месте: следующий
 * обмен повторит недоделанное.
 */
class SyncEngine(
    private val cloud: PartsApi,
    private val home: SyncHome,
    private val memory: SyncMemory,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** @return вход со свежим токеном */
    suspend fun sync(session: Session, keep: (Session) -> Unit = {}): Session {
        val s = cloud.fresh(session)
        if (s != session) keep(s)
        if (memory.owner != s.uid) {
            home.tx { it.resetSent() }
            memory.cursor = null
            memory.settings = emptyMap()
            memory.owner = s.uid
        }
        // Старая версия пропускала то, чего не знала, а записи считала принятыми: после обновления читаем всё ещё раз.
        val format = home.format()
        val again = memory.format != format
        if (again) home.tx { it.resetSent() }
        if (pull(s, again)) home.arrived()
        memory.format = format
        if (push(s)) home.arrived()
        return s
    }

    /**
     * @param all не только новое
     * @return что-то пришло
     */
    private suspend fun pull(s: Session, all: Boolean): Boolean {
        val cursor = memory.cursor
        // Документы с разных телефонов могут появиться не по порядку времени: берём с запасом, повтор безвреден.
        val since = cursor?.takeUnless { all }?.let { Instant.parse(it).minusSeconds(60).toString() }
        val docs = ArrayList<CloudDoc>()
        while (true) {
            val page = cloud.changed(s, since, docs.lastOrNull())
            docs += page
            if (page.size < Cloud.PAGE) break
        }
        if (docs.isEmpty()) return false
        val parts = docs.associate { it.id to Wire.unpack(it.rows) }
        // Всё сразу: тренировка ссылается на программу из другого документа.
        home.tx { it.apply(parts - SETTINGS, first = cursor == null) }
        parts[SETTINGS]?.let { takeSettings(it) }
        memory.cursor = docs.maxBy { Instant.parse(it.at) }.at
        return true
    }

    /** @return список для сервера, если есть что добавить */
    private suspend fun takeSettings(server: PartRows): Map<String, WireRow>? {
        val (theirs, foreign) = server[SETTINGS].orEmpty().entries.partition { home.knows(it.key, SettingsMerge.decode(it.value.value)) }
            .let { (a, b) -> a.associate { it.toPair() } to b.associate { it.toPair() } }
        val r = SettingsMerge.merge(home.settings() - foreign.keys, memory.settings - foreign.keys, theirs, now())
        if (r.apply.isNotEmpty()) home.setSettings(r.apply)
        // Своё, ещё не отправленное, согласованным не считаем.
        memory.settings = memory.settings + r.settled
        return if (r.push) foreign + r.rows else null
    }

    private suspend fun settingsWait(): Boolean = SettingsMerge.merge(home.settings(), memory.settings, memory.settings, now()).push

    /**
     * Первая отправка большая и может оборваться, а другой телефон — войти посреди неё. Поэтому сначала уходит профиль
     * с программой и первыми тренировками, потом то, на что ссылаются остальные записи ([SyncStore.waiting]): и половина тогда сходится.
     * @return по дороге что-то пришло
     */
    private suspend fun push(s: Session): Boolean {
        val waiting = (if (settingsWait()) listOf(SETTINGS) else emptyList()) + home.tx { it.prepare(); it.waiting() }
        var came = false
        waiting.chunked(BATCH).forEach { batch ->
            var attempt = 0
            while (true) {
                try {
                    if (send(s, batch)) came = true
                    break
                } catch (e: CloudException.Conflict) {
                    // Другой телефон успел раньше: взять его версию и дополнить её своей.
                    if (++attempt >= 4) throw e
                }
            }
        }
        return came
    }

    /** @return у сервера были записи новее здешних */
    private suspend fun send(s: Session, batch: List<String>): Boolean {
        val docs = cloud.get(s, batch)
        val server = batch.associateWith { id -> docs[id]?.let { Wire.unpack(it.rows) }.orEmpty() }
        val writes = ArrayList<CloudWrite>()
        val marks = home.tx { store ->
            val parts = server - SETTINGS
            store.apply(parts.filterValues { it.isNotEmpty() })
            parts.flatMap { (id, rows) ->
                val p = store.payload(id, rows)
                if (p.changed) writes += CloudWrite(id, Wire.pack(p.rows), docs[id]?.version)
                p.marks
            }
        }
        val settings = if (SETTINGS in batch) takeSettings(server.getValue(SETTINGS)) else null
        if (settings != null) writes += CloudWrite(SETTINGS, Wire.pack(mapOf(SETTINGS to settings)), docs[SETTINGS]?.version)
        if (writes.isNotEmpty()) cloud.commit(s, writes)
        home.tx { it.markSent(marks) }
        if (settings != null) memory.settings = settings.filter { (k, row) -> home.knows(k, SettingsMerge.decode(row.value)) }
        return docs.isNotEmpty()
    }

    companion object {
        const val SETTINGS = "settings"
        private const val BATCH = 20
    }
}
