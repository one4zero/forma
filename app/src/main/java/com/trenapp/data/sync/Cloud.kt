package com.trenapp.data.sync

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

/** Кто вошёл. Токен [idToken] живёт час, новый берётся по [refreshToken]. */
data class Session(
    val uid: String,
    val email: String,
    val name: String,
    val refreshToken: String,
    val idToken: String,
    /** До какого времени годен [idToken], мс. */
    val until: Long,
    /** Аккаунт завели только что, этим самым входом. Не хранится. */
    val created: Boolean = false,
)

/** Документ с записями. [version] — время его последней записи: по нему сервер замечает чужую правку. */
data class CloudDoc(val id: String, val at: String, val version: String, val rows: ByteArray)

/** @param version какой документ меняем; null — его ещё нет */
class CloudWrite(val id: String, val rows: ByteArray, val version: String?)

sealed class CloudException(message: String) : Exception(message) {
    /** Вход больше не действует: аккаунт удалён или доступ отозван. */
    class SignedOut(message: String) : CloudException(message)

    /** Такого аккаунта нет: его удалили или не заводили. */
    class NoAccount(message: String) : CloudException(message)

    /** Сервер не принял токен. Обычно он просто кончился раньше, чем показывают часы телефона: нужен свежий. */
    class TokenExpired(message: String) : CloudException(message)

    /** Для удаления аккаунта Google просит войти ещё раз. */
    class SignInAgain(message: String) : CloudException(message)

    /** Документ за это время записал другой телефон. */
    class Conflict(message: String) : CloudException(message)

    /** На сегодня закончился объём сервера. */
    class Quota(message: String) : CloudException(message)

    /** Правила сервера не пускают запись: аккаунт удаляют с другого телефона. */
    class Refused(message: String) : CloudException(message)

    class Failed(val code: Int, message: String) : CloudException(message)
}

/** Сервер, каким его видит обмен записями. */
interface PartsApi {
    /** Тот же вход со свежим токеном, если прежний кончается. */
    fun fresh(s: Session): Session

    /**
     * Документы, записанные после [since], от старых к новым, не больше [Cloud.PAGE] за раз.
     * @param after последний документ прошлой страницы
     */
    fun changed(s: Session, since: String?, after: CloudDoc?): List<CloudDoc>

    /** Документы с этими номерами, какие есть. */
    fun get(s: Session, parts: List<String>): Map<String, CloudDoc>

    /** Записывает всё или ничего. Если документ уже поменяли с другого телефона — [CloudException.Conflict]. */
    fun commit(s: Session, writes: List<CloudWrite>)
}

data class CloudConfig(
    val apiKey: String,
    val project: String,
    /** Для входа через Google на телефоне. */
    val webClientId: String,
    /** Пакет и отпечаток ключа: по ним Google отличает приложение от чужих запросов с тем же ключом. */
    val headers: Map<String, String> = emptyMap(),
    val auth: String = "https://identitytoolkit.googleapis.com/v1",
    val token: String = "https://securetoken.googleapis.com/v1",
    val firestore: String = "https://firestore.googleapis.com/v1",
) {
    val ready: Boolean get() = apiKey.isNotEmpty() && project.isNotEmpty() && webClientId.isNotEmpty()
}

/**
 * Firebase через обычные запросы: вход и база Firestore. Библиотеки Firebase добавили бы к приложению несколько
 * мегабайт ради пяти запросов. Все функции ждут ответа сети: вызывать не на главном потоке.
 */
class Cloud(private val config: CloudConfig, private val now: () -> Long = System::currentTimeMillis) : PartsApi {

    // Вход

    /**
     * @param create завести аккаунт, если его ещё нет
     * @throws CloudException.NoAccount аккаунта нет, а заводить не просили
     */
    fun signIn(googleIdToken: String, create: Boolean = true): Session {
        val r = post(
            "${config.auth}/accounts:signInWithIdp?key=${config.apiKey}",
            JSONObject()
                .put("postBody", "id_token=${enc(googleIdToken)}&providerId=google.com")
                .put("requestUri", "http://localhost")
                .put("returnSecureToken", true)
                .put("autoCreate", create),
        )
        val s = Session(
            uid = r.getString("localId"), email = r.optString("email"), name = r.optString("displayName"),
            refreshToken = r.getString("refreshToken"), idToken = r.getString("idToken"), until = until(r.getString("expiresIn")),
            created = r.optBoolean("isNewUser"),
        )
        if (create || !s.created) return s
        // Эмулятор Firebase заводит аккаунт, даже если попросить этого не делать.
        deleteUser(s)
        throw CloudException.NoAccount("USER_NOT_FOUND")
    }

    override fun fresh(s: Session): Session {
        // Токен живёт час. Осталось больше — значит, часы телефона перевели назад, и верить им нельзя.
        if (s.until - now() in 2 * 60_000L..60 * 60_000L) return s
        val body = "grant_type=refresh_token&refresh_token=${enc(s.refreshToken)}"
        val r = send("POST", "${config.token}/token?key=${config.apiKey}", body.toByteArray(), "application/x-www-form-urlencoded", null)
        return s.copy(idToken = r.getString("id_token"), refreshToken = r.getString("refresh_token"), until = until(r.getString("expires_in")))
    }

    fun deleteUser(s: Session) {
        post("${config.auth}/accounts:delete?key=${config.apiKey}", JSONObject().put("idToken", s.idToken))
    }

    // Записи

    private val root = "projects/${config.project}/databases/(default)/documents"
    private fun name(s: Session, part: String) = "$root/users/${s.uid}/parts/$part"

    override fun changed(s: Session, since: String?, after: CloudDoc?): List<CloudDoc> {
        val query = JSONObject()
            .put("from", JSONArray().put(JSONObject().put("collectionId", "parts")))
            .put("orderBy", JSONArray().put(order("at")).put(order("__name__")))
            .put("limit", PAGE)
        if (since != null) {
            query.put(
                "where",
                JSONObject().put(
                    "fieldFilter",
                    JSONObject().put("field", field("at")).put("op", "GREATER_THAN").put("value", JSONObject().put("timestampValue", since)),
                ),
            )
        }
        if (after != null) {
            val values = JSONArray()
                .put(JSONObject().put("timestampValue", after.at))
                .put(JSONObject().put("referenceValue", name(s, after.id)))
            query.put("startAt", JSONObject().put("values", values).put("before", false))
        }
        return array("${config.firestore}/$root/users/${s.uid}:runQuery", JSONObject().put("structuredQuery", query), s)
            .mapNotNull { it.optJSONObject("document") }.map(::doc)
    }

    override fun get(s: Session, parts: List<String>): Map<String, CloudDoc> {
        val names = JSONArray(parts.map { name(s, it) })
        return array("${config.firestore}/$root:batchGet", JSONObject().put("documents", names), s)
            .mapNotNull { it.optJSONObject("found") }.map(::doc).associateBy { it.id }
    }

    override fun commit(s: Session, writes: List<CloudWrite>) {
        val list = JSONArray()
        writes.forEach { w ->
            val fields = JSONObject()
                .put("rows", JSONObject().put("bytesValue", Base64.getEncoder().encodeToString(w.rows)))
                .put("v", JSONObject().put("integerValue", "1"))
            list.put(
                JSONObject()
                    .put("update", JSONObject().put("name", name(s, w.id)).put("fields", fields))
                    .put("updateTransforms", JSONArray().put(JSONObject().put("fieldPath", "at").put("setToServerValue", "REQUEST_TIME")))
                    .put("currentDocument", if (w.version == null) JSONObject().put("exists", false) else JSONObject().put("updateTime", w.version)),
            )
        }
        post("${config.firestore}/$root:commit", JSONObject().put("writes", list), s)
    }

    /**
     * Удаляет все документы человека. Второй телефон с ещё годным токеном мог бы тут же записать их снова, поэтому
     * сначала ставит отметку: записи от входов, сделанных до неё, сервер больше не примет (firebase/firestore.rules).
     */
    fun deleteAll(s: Session) {
        val mark = JSONObject()
            .put("update", JSONObject().put("name", "$root/users/${s.uid}").put("fields", JSONObject()))
            .put("updateTransforms", JSONArray().put(JSONObject().put("fieldPath", "at").put("setToServerValue", "REQUEST_TIME")))
        post("${config.firestore}/$root:commit", JSONObject().put("writes", JSONArray().put(mark)), s)
        while (true) {
            val query = JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", "parts")))
                .put("select", JSONObject().put("fields", JSONArray().put(field("__name__"))))
                .put("limit", PAGE)
            val names = array("${config.firestore}/$root/users/${s.uid}:runQuery", JSONObject().put("structuredQuery", query), s)
                .mapNotNull { it.optJSONObject("document")?.getString("name") }
            if (names.isEmpty()) return
            post("${config.firestore}/$root:commit", JSONObject().put("writes", JSONArray(names.map { JSONObject().put("delete", it) })), s)
        }
    }

    private fun doc(o: JSONObject): CloudDoc {
        val f = o.getJSONObject("fields")
        return CloudDoc(
            id = o.getString("name").substringAfterLast('/'),
            at = f.getJSONObject("at").getString("timestampValue"),
            version = o.getString("updateTime"),
            rows = Base64.getDecoder().decode(f.getJSONObject("rows").getString("bytesValue")),
        )
    }

    private fun field(path: String) = JSONObject().put("fieldPath", path)
    private fun order(path: String) = JSONObject().put("field", field(path)).put("direction", "ASCENDING")
    private fun until(seconds: String) = now() + seconds.toLong() * 1000
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // Сеть

    private fun post(url: String, body: JSONObject, s: Session? = null): JSONObject = send("POST", url, body.toString().toByteArray(), JSON, s)

    private fun array(url: String, body: JSONObject, s: Session): List<JSONObject> {
        val a = JSONArray(call("POST", url, body.toString().toByteArray(), JSON, s))
        return (0 until a.length()).map(a::getJSONObject)
    }

    private fun send(method: String, url: String, body: ByteArray, type: String, s: Session?): JSONObject =
        JSONObject(call(method, url, body, type, s).ifBlank { "{}" })

    /** @throws IOException нет сети */
    private fun call(method: String, url: String, body: ByteArray, type: String, s: Session?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 40_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", type)
            config.headers.forEach(c::setRequestProperty)
            if (s != null) c.setRequestProperty("Authorization", "Bearer ${s.idToken}")
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
            val code = c.responseCode
            if (code in 200..299) return c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
            throw error(code, c.errorStream?.use { it.readBytes() }?.toString(Charsets.UTF_8).orEmpty())
        } finally {
            c.disconnect()
        }
    }

    private fun error(code: Int, text: String): CloudException {
        // runQuery и batchGet присылают ошибку внутри списка.
        val o = runCatching { if (text.trimStart().startsWith("[")) JSONArray(text).getJSONObject(0) else JSONObject(text) }.getOrNull()?.optJSONObject("error")
        val status = o?.optString("status").orEmpty()
        val message = o?.optString("message").orEmpty().ifEmpty { "HTTP $code" }
        return when {
            message.startsWith("USER_NOT_FOUND") -> CloudException.NoAccount(message)
            SIGNED_OUT.any(message::startsWith) -> CloudException.SignedOut(message)
            code == 401 -> CloudException.TokenExpired(message)
            message.startsWith("CREDENTIAL_TOO_OLD") -> CloudException.SignInAgain(message)
            status == "FAILED_PRECONDITION" || status == "ALREADY_EXISTS" || status == "ABORTED" || code == 409 -> CloudException.Conflict(message)
            code == 429 -> CloudException.Quota(message)
            else -> CloudException.Failed(code, message)
        }
    }

    companion object {
        const val PAGE = 100
        private const val JSON = "application/json; charset=utf-8"
        private val SIGNED_OUT = listOf("TOKEN_EXPIRED", "USER_DISABLED", "INVALID_REFRESH_TOKEN", "INVALID_ID_TOKEN", "MISSING_REFRESH_TOKEN")
    }
}
