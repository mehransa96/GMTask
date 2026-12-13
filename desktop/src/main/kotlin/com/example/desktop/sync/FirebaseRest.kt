package com.example.desktop.sync

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant

/**
 * The Firebase project the desktop app talks to: the same one the Android app uses, so both
 * sign in to the same accounts and read/write the same Firestore documents. The web API key and
 * project id are public identifiers (access is controlled by Auth and the security rules).
 * Base URLs are overridable so tests can run against the Firebase emulators.
 */
data class FirebaseConfig(
    val apiKey: String,
    val projectId: String,
    val authBaseUrl: String = "https://identitytoolkit.googleapis.com",
    val tokenBaseUrl: String = "https://securetoken.googleapis.com",
    val firestoreBaseUrl: String = "https://firestore.googleapis.com"
) {
    val isComplete: Boolean get() = apiKey.isNotBlank() && projectId.isNotBlank()

    companion object {
        /** Reads apiKey and projectId from an Android `google-services.json`. */
        fun fromGoogleServicesJson(json: String): FirebaseConfig {
            val root = JSONObject(json)
            val projectId = root.getJSONObject("project_info").getString("project_id")
            val apiKey = root.getJSONArray("client").getJSONObject(0)
                .getJSONArray("api_key").getJSONObject(0).getString("current_key")
            return FirebaseConfig(apiKey = apiKey, projectId = projectId)
        }
    }
}

/** A failed Firebase call; [code] is the server's error code (e.g. INVALID_PASSWORD, PERMISSION_DENIED). */
class FirebaseException(val status: Int, val code: String, message: String) : IOException(message)

/** Minimal JSON-over-HTTPS transport; an interface so tests can substitute a fake server. */
interface JsonHttp {
    fun post(url: String, body: String, contentType: String = "application/json", bearer: String? = null): String
}

class JdkJsonHttp(private val client: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()) : JsonHttp {
    override fun post(url: String, body: String, contentType: String, bearer: String?): String {
        val builder = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", contentType)
            .POST(HttpRequest.BodyPublishers.ofString(body))
        if (bearer != null) builder.header("Authorization", "Bearer $bearer")
        val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            val code = FirebaseErrors.code(response.body(), response.statusCode())
            // Never include the request body (passwords, tokens) or the response in the message.
            throw FirebaseException(response.statusCode(), code, "Firebase request failed: $code")
        }
        return response.body()
    }
}

/**
 * Extracts the error code from a Firebase error body. Auth answers carry the precise code in
 * `message` ("INVALID_PASSWORD", "WEAK_PASSWORD : Password should be…"); the token service adds
 * a generic `status` ("INVALID_ARGUMENT") next to its precise message ("INVALID_REFRESH_TOKEN");
 * Firestore puts prose in `message` and the code in `status` ("PERMISSION_DENIED").
 */
object FirebaseErrors {
    /** A message that is itself a code, optionally followed by " : explanation". */
    private val CODE_MESSAGE = Regex("^([A-Z][A-Z0-9_]{2,})\\s*(:.*)?$")

    fun code(body: String, httpStatus: Int): String = runCatching {
        val err = JSONObject(body).getJSONObject("error")
        CODE_MESSAGE.find(err.optString("message").trim())?.groupValues?.get(1)
            ?: errorInfoReason(err)
            ?: err.optString("status").takeIf { it.isNotBlank() }
            ?: "HTTP_$httpStatus"
    }.getOrDefault("HTTP_$httpStatus")

    /** Google APIs name the precise cause (e.g. API_KEY_INVALID) in an ErrorInfo detail. */
    private fun errorInfoReason(err: JSONObject): String? {
        val details = err.optJSONArray("details") ?: return null
        for (i in 0 until details.length()) {
            val reason = details.optJSONObject(i)?.optString("reason").orEmpty()
            if (reason.isNotBlank()) return reason
        }
        return null
    }
}

/** A signed-in user. [idToken] expires after about an hour; [refreshToken] renews it. */
data class AuthSession(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long
) {
    override fun toString() = "AuthSession(redacted)"
}

class FirebaseAuthClient(private val config: FirebaseConfig, private val http: JsonHttp, private val clock: () -> Long = System::currentTimeMillis) {

    fun signIn(email: String, password: String): AuthSession =
        passwordCall("accounts:signInWithPassword", email, password)

    fun signUp(email: String, password: String): AuthSession =
        passwordCall("accounts:signUp", email, password)

    fun sendPasswordReset(email: String) {
        http.post(
            "${config.authBaseUrl}/v1/accounts:sendOobCode?key=${config.apiKey}",
            JSONObject().put("requestType", "PASSWORD_RESET").put("email", email).toString()
        )
    }

    /** Returns a session whose ID token is valid for at least five more minutes. */
    fun fresh(session: AuthSession): AuthSession {
        if (session.expiresAtMillis - clock() > 5 * 60_000) return session
        val form = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(session.refreshToken, Charsets.UTF_8)
        val r = JSONObject(http.post("${config.tokenBaseUrl}/v1/token?key=${config.apiKey}", form, "application/x-www-form-urlencoded"))
        return session.copy(
            uid = r.optString("user_id", session.uid),
            idToken = r.getString("id_token"),
            refreshToken = r.optString("refresh_token", session.refreshToken),
            expiresAtMillis = clock() + r.optString("expires_in", "3600").toLong() * 1000
        )
    }

    private fun passwordCall(method: String, email: String, password: String): AuthSession {
        val body = JSONObject().put("email", email).put("password", password).put("returnSecureToken", true).toString()
        val r = JSONObject(http.post("${config.authBaseUrl}/v1/$method?key=${config.apiKey}", body))
        return AuthSession(
            uid = r.getString("localId"),
            email = r.optString("email", email),
            idToken = r.getString("idToken"),
            refreshToken = r.getString("refreshToken"),
            expiresAtMillis = clock() + r.optString("expiresIn", "3600").toLong() * 1000
        )
    }
}

/** A Firestore document as the sync engine sees it: id, decoded fields, server update time. */
data class RemoteDoc(val id: String, val data: Map<String, Any?>, val serverUpdatedAtMillis: Long?)

/**
 * The two Firestore REST calls the sync needs, for documents under `users/{uid}/{collection}`:
 * merge-writes that stamp `serverUpdatedAt` with the server's request time (what the security
 * rules require, like FieldValue.serverTimestamp() on Android), and ordered reads of documents
 * changed after a server-time cursor.
 */
class FirestoreRestClient(private val config: FirebaseConfig, private val http: JsonHttp) {
    private val databaseRoot get() = "projects/${config.projectId}/databases/(default)/documents"

    /** Merge-writes [docs] (doc id → fields) in one atomic commit. */
    fun mergeWrite(idToken: String, uid: String, collection: String, docs: List<Pair<String, Map<String, Any?>>>) {
        if (docs.isEmpty()) return
        val writes = JSONArray()
        for ((id, fields) in docs) {
            val data = fields - SERVER_UPDATED_AT
            writes.put(
                JSONObject()
                    .put("update", JSONObject().put("name", "$databaseRoot/users/$uid/$collection/$id").put("fields", FirestoreValues.encode(data)))
                    // Merge semantics: only the written fields change, like SetOptions.merge().
                    .put("updateMask", JSONObject().put("fieldPaths", JSONArray(data.keys.map(FirestoreValues::fieldPath))))
                    .put("updateTransforms", JSONArray().put(JSONObject().put("fieldPath", SERVER_UPDATED_AT).put("setToServerValue", "REQUEST_TIME")))
            )
        }
        http.post("${config.firestoreBaseUrl}/v1/$databaseRoot:commit", JSONObject().put("writes", writes).toString(), bearer = idToken)
    }

    /**
     * Documents of `users/{uid}/{collection}` with serverUpdatedAt > [afterMillis] (all when null),
     * ordered by (serverUpdatedAt, name), one page of at most [limit] starting after [startAfter].
     */
    fun changedSince(idToken: String, uid: String, collection: String, afterMillis: Long?, limit: Int, startAfter: RemoteDoc? = null): List<RemoteDoc> {
        val query = JSONObject()
            .put("from", JSONArray().put(JSONObject().put("collectionId", collection)))
            .put("orderBy", JSONArray()
                .put(JSONObject().put("field", JSONObject().put("fieldPath", SERVER_UPDATED_AT)).put("direction", "ASCENDING"))
                .put(JSONObject().put("field", JSONObject().put("fieldPath", "__name__")).put("direction", "ASCENDING")))
            .put("limit", limit)
        if (afterMillis != null) {
            query.put("where", JSONObject().put("fieldFilter", JSONObject()
                .put("field", JSONObject().put("fieldPath", SERVER_UPDATED_AT))
                .put("op", "GREATER_THAN")
                .put("value", JSONObject().put("timestampValue", FirestoreValues.timestamp(afterMillis)))))
        }
        if (startAfter?.serverUpdatedAtMillis != null) {
            query.put("startAt", JSONObject().put("before", false).put("values", JSONArray()
                .put(JSONObject().put("timestampValue", FirestoreValues.timestamp(startAfter.serverUpdatedAtMillis)))
                .put(JSONObject().put("referenceValue", "$databaseRoot/users/$uid/$collection/${startAfter.id}"))))
        }
        val response = http.post(
            "${config.firestoreBaseUrl}/v1/$databaseRoot/users/$uid:runQuery",
            JSONObject().put("structuredQuery", query).toString(),
            bearer = idToken
        )
        val rows = JSONArray(response)
        return buildList {
            for (i in 0 until rows.length()) {
                val doc = rows.getJSONObject(i).optJSONObject("document") ?: continue
                val fields = FirestoreValues.decode(doc.optJSONObject("fields") ?: JSONObject())
                add(RemoteDoc(doc.getString("name").substringAfterLast('/'), fields - SERVER_UPDATED_AT, fields[SERVER_UPDATED_AT] as? Long))
            }
        }
    }

    companion object {
        const val SERVER_UPDATED_AT = "serverUpdatedAt"
    }
}

/** Firestore's typed JSON value encoding. */
object FirestoreValues {
    fun encode(data: Map<String, Any?>): JSONObject = JSONObject().also { o -> data.forEach { (k, v) -> o.put(k, value(v)) } }

    fun value(v: Any?): JSONObject = when (v) {
        null -> JSONObject().put("nullValue", JSONObject.NULL)
        is Boolean -> JSONObject().put("booleanValue", v)
        is Int, is Long -> JSONObject().put("integerValue", (v as Number).toLong().toString())
        is Double, is Float -> JSONObject().put("doubleValue", (v as Number).toDouble())
        is String -> JSONObject().put("stringValue", v)
        else -> error("Unsupported Firestore value ${v::class.simpleName}")
    }

    /** Integers become Long and timestamps epoch millis, as the Android SDK's Map view gives them. */
    fun decode(fields: JSONObject): Map<String, Any?> = fields.keySet().associateWith { k ->
        val v = fields.getJSONObject(k)
        when {
            v.has("stringValue") -> v.getString("stringValue")
            v.has("integerValue") -> v.getString("integerValue").toLong()
            v.has("booleanValue") -> v.getBoolean("booleanValue")
            v.has("doubleValue") -> v.getDouble("doubleValue")
            v.has("timestampValue") -> Instant.parse(v.getString("timestampValue")).toEpochMilli()
            else -> null
        }
    }

    fun timestamp(millis: Long): String = Instant.ofEpochMilli(millis).toString()

    /** Field paths with characters outside [A-Za-z0-9_] must be back-quoted. */
    fun fieldPath(name: String): String = if (name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) name else "`$name`"
}
