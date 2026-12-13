package com.example.desktop.security

import com.example.desktop.data.DesktopStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SecretStoreTest {
    private val dir: File = Files.createTempDirectory("gmtask-secrets").toFile()
    private val store = DesktopStore(File(dir, "s.db"))

    /** Stand-in for DPAPI: reversible, and visibly not the plaintext. */
    private object XorCipher : SecretCipher {
        override val id = "xor"
        override fun seal(plain: ByteArray) = plain.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        override fun open(sealed: ByteArray) = seal(sealed)
    }

    @Test
    fun plaintextEnvelopeIsResealedWhenEncryptionBecomesAvailable() {
        SecretStore(store, null).put("k", "سلام")
        assertEquals("سلام", SecretStore(store, XorCipher).get("k"))
        assertTrue(store.getSetting("k")!!.startsWith("secret:xor:"))
    }

    @Test
    fun failedEncryptionDoesNotOverwriteExistingDataOrExposeLegacySession() {
        val unavailable = SecretStore(store, object : SecretCipher by XorCipher {
            override fun seal(plain: ByteArray): ByteArray = error("unavailable")
        })
        store.setSetting("k", "legacy")
        assertNull(unavailable.get("k"))
        assertTrue(runCatching { unavailable.put("k", "new") }.isFailure)
        assertEquals("legacy", store.getSetting("k"))
        assertEquals("legacy", SecretStore(store, XorCipher).get("k"))
    }

    @After
    fun tearDown() {
        store.close()
        dir.deleteRecursively()
    }

    @Test
    fun valuesAreStoredSealedAndReadBack() {
        val secrets = SecretStore(store, XorCipher)
        secrets.put("auth.session", """{"refreshToken":"r-123"}""")
        val raw = store.getSetting("auth.session")!!
        assertTrue(raw.startsWith("secret:xor:"))
        assertFalse(raw.contains("r-123"))
        assertEquals("""{"refreshToken":"r-123"}""", secrets.get("auth.session"))
        secrets.put("auth.session", null)
        assertNull(store.getSetting("auth.session"))
    }

    @Test
    fun legacyPlaintextIsMigratedOnFirstRead() {
        store.setSetting("auth.session", """{"refreshToken":"old"}""")
        val secrets = SecretStore(store, XorCipher)
        assertEquals("""{"refreshToken":"old"}""", secrets.get("auth.session"))
        assertTrue(store.getSetting("auth.session")!!.startsWith("secret:xor:"))
        assertEquals("""{"refreshToken":"old"}""", secrets.get("auth.session"))
    }

    @Test
    fun valueSealedElsewhereReadsAsSignedOut() {
        SecretStore(store, XorCipher).put("k", "v")
        assertNull(SecretStore(store, cipher = null).get("k"))
        store.setSetting("k", "secret:xor:@@not-base64@@")
        assertNull(SecretStore(store, XorCipher).get("k"))
    }

    @Test
    fun withoutCipherValuesStillRoundTrip() {
        val secrets = SecretStore(store, cipher = null)
        assertFalse(secrets.isEncrypted)
        secrets.put("k", "سلام")
        assertTrue(store.getSetting("k")!!.startsWith("secret:plain:"))
        assertEquals("سلام", secrets.get("k"))
    }

    @Test
    fun realDpapiRoundTripsOnWindows() {
        org.junit.Assume.assumeTrue("DPAPI exists only on Windows", DpapiCipher.isSupported())
        val secrets = SecretStore(store, DpapiCipher)
        assertTrue(secrets.isEncrypted)
        secrets.put("k", """{"refreshToken":"r-۱۲۳"}""")
        val raw = store.getSetting("k")!!
        assertTrue(raw.startsWith("secret:dpapi1:"))
        assertFalse(raw.contains("r-"))
        assertEquals("""{"refreshToken":"r-۱۲۳"}""", secrets.get("k"))
    }
}
