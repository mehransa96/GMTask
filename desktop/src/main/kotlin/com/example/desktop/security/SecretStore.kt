package com.example.desktop.security

import com.example.desktop.data.DesktopStore
import java.util.Base64

/** Encrypts small secrets (sign-in sessions, OAuth refresh tokens) for the current OS user. */
interface SecretCipher {
    /** Short tag stored with each value, so a value sealed by one cipher is never opened by another. */
    val id: String
    fun seal(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray
}

/**
 * Windows DPAPI (CryptProtectData, user scope): only the same Windows account on the same PC can
 * decrypt, so a copied database file or backup does not leak the tokens.
 */
object DpapiCipher : SecretCipher {
    override val id = "dpapi1"
    private val entropy = "GMTask secret store v1".toByteArray(Charsets.UTF_8)

    override fun seal(plain: ByteArray): ByteArray = com.sun.jna.platform.win32.Crypt32Util.cryptProtectData(
        plain, entropy, com.sun.jna.platform.win32.WinCrypt.CRYPTPROTECT_UI_FORBIDDEN, "GMTask", null
    )

    override fun open(sealed: ByteArray): ByteArray = com.sun.jna.platform.win32.Crypt32Util.cryptUnprotectData(
        sealed, entropy, com.sun.jna.platform.win32.WinCrypt.CRYPTPROTECT_UI_FORBIDDEN, null
    )

    fun isSupported(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
}

/**
 * Secret values kept in the settings table, sealed with [cipher] (DPAPI on Windows).
 *
 * Stored form: `secret:<cipher id>:<base64>`. Without a cipher (Linux/macOS development builds
 * and tests) values are stored as `secret:plain:<base64>`, which is no worse than before.
 * A legacy plaintext value (written by versions before 1.11) is still read once and immediately
 * re-written in sealed form, so existing sign-ins survive the upgrade.
 */
class SecretStore(
    private val store: DesktopStore,
    private val cipher: SecretCipher? = if (DpapiCipher.isSupported()) DpapiCipher else null
) {
    fun get(key: String): String? {
        val raw = store.getSetting(key) ?: return null
        if (!raw.startsWith(PREFIX)) {
            // Legacy plaintext: migrate in place.
            return migrate(key, raw)
        }
        val rest = raw.removePrefix(PREFIX)
        val sep = rest.indexOf(':')
        if (sep <= 0) return null
        val tag = rest.substring(0, sep)
        val bytes = runCatching { Base64.getDecoder().decode(rest.substring(sep + 1)) }.getOrNull() ?: return null
        val c = cipher
        return when {
            tag == PLAIN -> bytes.toString(Charsets.UTF_8).let { if (c == null) it else migrate(key, it) }
            c != null && tag == c.id -> runCatching { c.open(bytes).toString(Charsets.UTF_8) }.getOrNull()
            else -> null // sealed by another cipher or another Windows account: treat as signed out
        }
    }

    // A temporarily unavailable Windows profile must not break guest startup or erase a session.
    private fun migrate(key: String, value: String): String? =
        runCatching { put(key, value) }.getOrNull()?.let { value }

    fun put(key: String, value: String?) {
        if (value == null) {
            store.setSetting(key, null)
            return
        }
        val plain = value.toByteArray(Charsets.UTF_8)
        val sealed = cipher?.let { c -> c.id to c.seal(plain) }
        val (tag, bytes) = sealed ?: (PLAIN to plain)
        store.setSetting(key, PREFIX + tag + ":" + Base64.getEncoder().encodeToString(bytes))
    }

    /** True when values are actually encrypted (false on non-Windows development machines). */
    val isEncrypted: Boolean get() = cipher != null

    companion object {
        const val PREFIX = "secret:"
        const val PLAIN = "plain"
    }
}
