package com.example.googlesync

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/** One HTTP answer from a Google API. */
data class GoogleHttpResponse(val status: Int, val body: String, val headers: Map<String, String> = emptyMap())

/**
 * Minimal HTTPS transport for Google REST APIs, shared by Android and Windows. An interface so
 * tests can substitute an in-memory fake of Google Tasks/Calendar.
 */
interface GoogleHttp {
    fun send(method: String, url: String, bearer: String, body: String? = null, headers: Map<String, String> = emptyMap()): GoogleHttpResponse
}

/**
 * A failed Google API call. [reason] is Google's machine-readable reason (`rateLimitExceeded`,
 * `notFound`, `conditionNotMet` …). Messages never include tokens or request bodies.
 */
class GoogleApiException(val status: Int, val reason: String, message: String) : IOException(message) {
    /** Worth retrying later with backoff (quota, rate limit or a server-side error). */
    val isTransient: Boolean
        get() = status == 429 || status >= 500 || (status == 403 && reason in RATE_REASONS)

    /** The access was revoked or expired for good; the user has to connect the account again. */
    val needsReconnect: Boolean get() = status == 401

    /** The item changed in Google since it was read (If-Match failed). */
    val isConflict: Boolean get() = status == 412

    companion object {
        private val RATE_REASONS = setOf("rateLimitExceeded", "userRateLimitExceeded", "quotaExceeded")

        fun from(response: GoogleHttpResponse): GoogleApiException {
            val reason = runCatching {
                val err = JSONObject(response.body).getJSONObject("error")
                err.optJSONArray("errors")?.optJSONObject(0)?.optString("reason")?.takeIf { it.isNotBlank() }
                    ?: err.optString("status").takeIf { it.isNotBlank() }
            }.getOrNull() ?: "http${response.status}"
            return GoogleApiException(response.status, reason, "Google API request failed: ${response.status} $reason")
        }
    }
}

/**
 * [GoogleHttp] on `java.net.HttpURLConnection`, available on both Android and the desktop JVM.
 * PATCH, which HttpURLConnection does not support, is sent as POST with Google's
 * `X-HTTP-Method-Override` header. Responses are requested gzip-compressed.
 */
class UrlConnectionGoogleHttp(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) : GoogleHttp {
    override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String, String>): GoogleHttpResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = false
            if (method == "PATCH") {
                connection.requestMethod = "POST"
                connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                connection.requestMethod = method
            }
            connection.setRequestProperty("Authorization", "Bearer $bearer")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Accept-Encoding", "gzip")
            connection.setRequestProperty("User-Agent", "GMTask (gzip)")
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val raw = if (status >= 400) connection.errorStream else connection.inputStream
            val stream = if (raw != null && connection.contentEncoding.equals("gzip", ignoreCase = true)) GZIPInputStream(raw) else raw
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val responseHeaders = connection.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.lowercase() }
                .mapValues { it.value.joinToString(",") }
            return GoogleHttpResponse(status, text, responseHeaders)
        } finally {
            connection.disconnect()
        }
    }
}

/** Never treat malformed pagination metadata as a completed snapshot. */
internal fun JSONObject.nextPage(): String? {
    if (!has("nextPageToken")) return null
    return (opt("nextPageToken") as? String)?.takeIf { it.isNotBlank() }
        ?: throw IOException("Invalid Google page token")
}
