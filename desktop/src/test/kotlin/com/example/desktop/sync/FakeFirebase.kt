package com.example.desktop.sync

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * In-memory stand-in for Firebase Auth + Firestore REST, faithful to what the sync relies on:
 * merge writes honour updateMask, REQUEST_TIME transforms set a strictly increasing server
 * time, runQuery filters/orders by (serverUpdatedAt, name) and pages with startAt. It also
 * records every request so tests can inspect the wire format.
 */
class FakeFirebase : JsonHttp {
    /** "users/{uid}/{collection}/{id}" → fields (typed JSON values). */
    val docs = sortedMapOf<String, JSONObject>()
    val requests = mutableListOf<Pair<String, String>>()
    private val accounts = mutableMapOf<String, Pair<String, String>>() // email -> (password, uid)
    private var serverTime = Instant.parse("2026-09-30T10:00:00Z").toEpochMilli()
    var failNext: FirebaseException? = null

    override fun post(url: String, body: String, contentType: String, bearer: String?): String {
        requests += url to body
        failNext?.let { failNext = null; throw it }
        return when {
            url.contains("accounts:signUp") -> {
                val b = JSONObject(body)
                val email = b.getString("email")
                if (email in accounts) throw FirebaseException(400, "EMAIL_EXISTS", "exists")
                accounts[email] = b.getString("password") to "uid-${accounts.size + 1}"
                session(email)
            }
            url.contains("accounts:signInWithPassword") -> {
                val b = JSONObject(body)
                val acc = accounts[b.getString("email")] ?: throw FirebaseException(400, "EMAIL_NOT_FOUND", "no")
                if (acc.first != b.getString("password")) throw FirebaseException(400, "INVALID_PASSWORD", "bad")
                session(b.getString("email"))
            }
            url.contains("/v1/token") -> JSONObject().put("id_token", "refreshed").put("refresh_token", "r2")
                .put("expires_in", "3600").put("user_id", "uid-1").toString()
            url.endsWith(":commit") -> commit(JSONObject(body))
            url.endsWith(":runQuery") -> runQuery(url, JSONObject(body))
            else -> error("unexpected $url")
        }
    }

    private fun session(email: String): String = JSONObject()
        .put("localId", accounts.getValue(email).second).put("email", email)
        .put("idToken", "token-$email").put("refreshToken", "refresh-$email").put("expiresIn", "3600").toString()

    private fun commit(body: JSONObject): String {
        val writes = body.getJSONArray("writes")
        val time = ++serverTime
        for (i in 0 until writes.length()) {
            val w = writes.getJSONObject(i)
            val update = w.getJSONObject("update")
            val path = update.getString("name").substringAfter("/documents/")
            val existing = docs[path] ?: JSONObject()
            val fields = update.getJSONObject("fields")
            val mask = w.getJSONObject("updateMask").getJSONArray("fieldPaths")
            for (j in 0 until mask.length()) {
                val f = mask.getString(j).trim('`')
                if (fields.has(f)) existing.put(f, fields.getJSONObject(f)) else existing.remove(f)
            }
            val transforms = w.getJSONArray("updateTransforms")
            for (j in 0 until transforms.length()) {
                val t = transforms.getJSONObject(j)
                check(t.getString("setToServerValue") == "REQUEST_TIME")
                existing.put(t.getString("fieldPath"), JSONObject().put("timestampValue", Instant.ofEpochMilli(time).toString()))
            }
            docs[path] = existing
        }
        return JSONObject().put("commitTime", Instant.ofEpochMilli(time).toString()).toString()
    }

    private fun ts(o: JSONObject?): Long? = o?.optJSONObject("serverUpdatedAt")?.optString("timestampValue")?.let { Instant.parse(it).toEpochMilli() }

    private fun runQuery(url: String, body: JSONObject): String {
        val parent = url.substringAfter("/documents/").removeSuffix(":runQuery")
        val q = body.getJSONObject("structuredQuery")
        val collection = q.getJSONArray("from").getJSONObject(0).getString("collectionId")
        val after = q.optJSONObject("where")?.getJSONObject("fieldFilter")?.getJSONObject("value")?.getString("timestampValue")
            ?.let { Instant.parse(it).toEpochMilli() }
        val limit = q.getInt("limit")
        var rows = docs.entries
            .filter { it.key.startsWith("$parent/$collection/") && it.key.count { c -> c == '/' } == parent.count { c -> c == '/' } + 2 }
            .filter { after == null || (ts(it.value) ?: Long.MIN_VALUE) > after }
            .sortedWith(compareBy({ ts(it.value) ?: Long.MIN_VALUE }, { it.key }))
        q.optJSONObject("startAt")?.let { start ->
            val v = start.getJSONArray("values")
            val t = Instant.parse(v.getJSONObject(0).getString("timestampValue")).toEpochMilli()
            val name = v.getJSONObject(1).getString("referenceValue").substringAfter("/documents/")
            rows = rows.filter { (ts(it.value) ?: Long.MIN_VALUE) > t || ((ts(it.value) ?: Long.MIN_VALUE) == t && it.key > name) }
        }
        val out = JSONArray()
        rows.take(limit).forEach { (path, fields) ->
            out.put(JSONObject().put("document", JSONObject().put("name", "projects/p/databases/(default)/documents/$path").put("fields", fields)))
        }
        if (out.length() == 0) out.put(JSONObject().put("readTime", "x"))
        return out.toString()
    }
}
