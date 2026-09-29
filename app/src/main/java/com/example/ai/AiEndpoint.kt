package com.example.ai

import java.net.URI

/** Validation for user-entered AI endpoint addresses. */
object AiEndpoint {
    /**
     * Null when [raw] is a usable base URL, otherwise a Persian message for the settings form.
     * Only HTTPS is accepted: the API key travels in a request header, so a plain-HTTP endpoint
     * would expose it (the platform also blocks cleartext, but only with an obscure error).
     * Credentials, queries and fragments are rejected because the client appends paths to it.
     */
    fun baseUrlError(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null // the provider default is used
        val uri = runCatching { URI(text) }.getOrNull() ?: return INVALID
        return when {
            uri.scheme.equals("http", ignoreCase = true) -> "آدرس باید با https:// شروع شود تا کلید API رمزنگاری‌شده ارسال شود."
            !uri.scheme.equals("https", ignoreCase = true) -> INVALID
            uri.host.isNullOrBlank() -> INVALID
            uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null -> INVALID
            else -> null
        }
    }

    private const val INVALID = "آدرس سرور معتبر نیست؛ مثال: https://api.example.com/v1"
}
