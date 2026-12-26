package com.trenapp.data.sync

import android.annotation.SuppressLint
import android.content.Context
import org.json.JSONObject

/**
 * Вход и отметки синхронизации. Отдельный файл: в резервную копию (свою и Android) он не попадает, иначе вместе с ней
 * ушёл бы и доступ к аккаунту.
 */
class AccountStore(context: Context) : SyncMemory {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var session: Session?
        get() = prefs.getString("session", null)?.let { s ->
            runCatching {
                val o = JSONObject(s)
                Session(
                    o.getString("uid"), o.optString("email"), o.optString("name"), o.getString("refresh"),
                    o.optString("token"), o.optLong("until"),
                )
            }.getOrNull()
        }
        @Synchronized set(v) = prefs.edit().apply {
            if (v == null) {
                remove("session")
            } else {
                putString(
                    "session",
                    JSONObject().put("uid", v.uid).put("email", v.email).put("name", v.name).put("refresh", v.refreshToken)
                        .put("token", v.idToken).put("until", v.until).toString(),
                )
            }
        }.apply()

    /** Обновить токен. Если за это время вышли или вошли заново, ничего не делает: иначе выход бы отменился. */
    @Synchronized
    fun renew(old: Session, new: Session) {
        if (session?.let { it.uid == old.uid && it.refreshToken == old.refreshToken } == true) session = new
    }

    /** Почему вход пропал сам, готовой фразой: его показываем, пока не войдут снова. */
    var lost: String?
        get() = prefs.getString("lost", null)
        set(v) = prefs.edit().putString("lost", v).apply()

    /** Почта аккаунта [owner]: по ней видно, что его удалили и завели снова. */
    var ownerEmail: String
        get() = prefs.getString("ownerEmail", "").orEmpty()
        set(v) = prefs.edit().putString("ownerEmail", v).apply()

    /** Когда последний раз всё сошлось, мс; 0 — ни разу. */
    var lastAt: Long
        get() = prefs.getLong("last", 0)
        set(v) = prefs.edit().putLong("last", v).apply()

    override var owner: String
        get() = prefs.getString("owner", "").orEmpty()
        set(v) = prefs.edit().putString("owner", v).apply()

    override var cursor: String?
        get() = prefs.getString("cursor", null)
        set(v) = prefs.edit().putString("cursor", v).apply()

    override var format: String
        get() = prefs.getString("format", "").orEmpty()
        set(v) = prefs.edit().putString("format", v).apply()

    override var settings: Map<String, WireRow>
        get() = prefs.getString("settings", null)?.let { s ->
            runCatching {
                val o = JSONObject(s)
                o.keys().asSequence().associateWith { k -> o.getJSONObject(k).let { WireRow(it.getLong("t"), it.optJSONObject("v")) } }
            }.getOrNull()
        }.orEmpty()
        set(v) {
            val o = JSONObject()
            v.forEach { (k, r) -> o.put(k, JSONObject().put("t", r.at).apply { if (r.value != null) put("v", r.value) }) }
            prefs.edit().putString("settings", o.toString()).apply()
        }

    companion object {
        private const val FILE = "account"

        /**
         * Базу заменили резервной копией: прежние отметки к ней не относятся, следующий обмен сверит всё заново.
         * Сразу после этого приложение перезапускается, поэтому запись ждём.
         */
        @SuppressLint("ApplySharedPref")
        fun restored(context: Context) {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove("owner").commit()
        }
    }
}
