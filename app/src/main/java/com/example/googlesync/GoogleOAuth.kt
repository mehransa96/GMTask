package com.example.googlesync

import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** The PKCE pair of one authorization attempt (RFC 7636, method S256). */
data class Pkce(val verifier: String, val challenge: String) {
    override fun toString() = "Pkce(redacted)"

    companion object {
        private val random = SecureRandom()

        fun create(): Pkce {
            val bytes = ByteArray(48).also(random::nextBytes)
            val verifier = base64Url(bytes)
            return Pkce(verifier, challengeFor(verifier))
        }

        fun challengeFor(verifier: String): String =
            base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

        /** A random, unguessable `state` value that ties the browser redirect to this attempt. */
        fun newState(): String = base64Url(ByteArray(24).also(random::nextBytes))

        private fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}

/** Tokens returned by Google's token endpoint. Never logged or shown. */
data class GoogleTokens(
    val accessToken: String,
    /** Present on the first authorization (and kept from it on refreshes, which omit it). */
    val refreshToken: String?,
    val expiresAtMillis: Long,
    val grantedScopes: Set<String>
) {
    override fun toString() = "GoogleTokens(redacted)"

    fun isFresh(now: Long, marginMs: Long = 60_000L): Boolean = now + marginMs < expiresAtMillis
}

/**
 * The OAuth 2.0 "installed application" flow Google prescribes for desktop apps: the system
 * browser opens [authorizationUrl], Google redirects to a loopback address
 * (`http://127.0.0.1:<port>`) the app listens on, and the code is exchanged with the PKCE
 * verifier. The desktop client secret is not confidential (Google says so for installed apps);
 * the security comes from PKCE, `state` and the loopback-only redirect.
 */
object GoogleOAuth {
    const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    const val REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke"

    fun authorizationUrl(
        clientId: String,
        redirectUri: String,
        scopes: List<String>,
        pkce: Pkce,
        state: String,
        loginHint: String? = null
    ): String {
        val params = linkedMapOf(
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "response_type" to "code",
            "scope" to scopes.joinToString(" "),
            "code_challenge" to pkce.challenge,
            "code_challenge_method" to "S256",
            "state" to state,
            // A refresh token for offline use, and incremental authorization: scopes granted
            // earlier stay granted when a feature asks for more.
            "access_type" to "offline",
            "include_granted_scopes" to "true",
            "prompt" to "consent"
        )
        if (!loginHint.isNullOrBlank()) params["login_hint"] = loginHint
        return AUTH_ENDPOINT + "?" + params.entries.joinToString("&") { (k, v) -> "$k=${enc(v)}" }
    }

    /** Form body exchanging an authorization code for tokens. */
    fun codeExchangeBody(clientId: String, clientSecret: String?, code: String, redirectUri: String, verifier: String): String =
        form(
            "client_id" to clientId,
            "client_secret" to clientSecret,
            "code" to code,
            "code_verifier" to verifier,
            "grant_type" to "authorization_code",
            "redirect_uri" to redirectUri
        )

    /** Form body refreshing an access token. */
    fun refreshBody(clientId: String, clientSecret: String?, refreshToken: String): String =
        form(
            "client_id" to clientId,
            "client_secret" to clientSecret,
            "refresh_token" to refreshToken,
            "grant_type" to "refresh_token"
        )

    /** Parses a token endpoint answer; a refresh answer keeps [previousRefreshToken]. */
    fun parseTokens(json: String, now: Long, previousRefreshToken: String? = null): GoogleTokens {
        val o = JSONObject(json)
        return GoogleTokens(
            accessToken = o.getString("access_token"),
            refreshToken = o.optString("refresh_token").takeIf { it.isNotBlank() } ?: previousRefreshToken,
            expiresAtMillis = now + o.optLong("expires_in", 3600L) * 1000L,
            grantedScopes = o.optString("scope").split(' ').filter { it.isNotBlank() }.toSet()
        )
    }

    /**
     * Reads the loopback redirect's query string. Returns the code only when [expectedState]
     * matches; an `error` (the user pressed Cancel) or a wrong state yields a failure.
     */
    fun parseRedirect(query: String?, expectedState: String): Result<String> {
        val params = mutableMapOf<String, String>()
        try {
            for (part in query.orEmpty().split('&')) {
                val name = java.net.URLDecoder.decode(part.substringBefore('='), "UTF-8")
                if (name != "code" && name != "state" && name != "error") continue
                if (name in params) return Result.failure(SecurityException("ambiguous_redirect"))
                params[name] = java.net.URLDecoder.decode(part.substringAfter('=', ""), "UTF-8")
            }
        } catch (_: IllegalArgumentException) {
            return Result.failure(IllegalArgumentException("invalid_redirect"))
        }
        if (expectedState.isBlank() || params["state"] != expectedState) {
            return Result.failure(SecurityException("state_mismatch"))
        }
        params["error"]?.let {
            val message = if (it == "access_denied") "authorization_access_denied" else "authorization_failed"
            return Result.failure(IllegalStateException(message))
        }
        val code = params["code"]?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("missing_code"))
        return Result.success(code)
    }

    private fun form(vararg pairs: Pair<String, String?>): String =
        pairs.filter { it.second != null }.joinToString("&") { (k, v) -> "$k=${enc(v!!)}" }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
