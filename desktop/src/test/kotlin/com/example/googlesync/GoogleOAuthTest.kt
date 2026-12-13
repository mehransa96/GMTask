package com.example.googlesync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleOAuthTest {
    @Test
    fun pkceChallengeMatchesRfc7636Example() {
        // RFC 7636 appendix B.
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            Pkce.challengeFor("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")
        )
        val a = Pkce.create()
        val b = Pkce.create()
        assertNotEquals(a.verifier, b.verifier)
        assertTrue(a.verifier.length in 43..128)
        assertNotEquals(Pkce.newState(), Pkce.newState())
    }

    @Test
    fun authorizationUrlCarriesPkceStateAndOfflineAccess() {
        val pkce = Pkce("v", Pkce.challengeFor("v"))
        val url = GoogleOAuth.authorizationUrl("cid.apps.googleusercontent.com", "http://127.0.0.1:4711", GoogleScopes.forTasks, pkce, "st8")
        assertTrue(url.startsWith(GoogleOAuth.AUTH_ENDPOINT + "?"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("code_challenge=${pkce.challenge}"))
        assertTrue(url.contains("state=st8"))
        assertTrue(url.contains("access_type=offline"))
        assertTrue(url.contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A4711"))
        assertTrue(url.contains("scope=openid+email+https%3A%2F%2Fwww.googleapis.com%2Fauth%2Ftasks"))
    }

    @Test
    fun redirectIsAcceptedOnlyWithTheRightState() {
        assertEquals("4/abc", GoogleOAuth.parseRedirect("state=s1&code=4%2Fabc&scope=x", "s1").getOrThrow())
        assertTrue(GoogleOAuth.parseRedirect("state=evil&code=x", "s1").exceptionOrNull() is SecurityException)
        assertEquals("authorization_access_denied", GoogleOAuth.parseRedirect("error=access_denied&state=s1", "s1").exceptionOrNull()?.message)
        assertTrue(GoogleOAuth.parseRedirect(null, "s1").isFailure)
    }

    @Test
    fun refreshKeepsThePreviousRefreshToken() {
        val first = GoogleOAuth.parseTokens("""{"access_token":"a1","refresh_token":"r1","expires_in":3599,"scope":"openid https://www.googleapis.com/auth/tasks"}""", now = 1_000)
        assertEquals("r1", first.refreshToken)
        assertEquals(1_000 + 3_599_000L, first.expiresAtMillis)
        assertEquals(setOf("openid", GoogleScopes.TASKS), first.grantedScopes)
        val refreshed = GoogleOAuth.parseTokens("""{"access_token":"a2","expires_in":3599}""", now = 5_000, previousRefreshToken = "r1")
        assertEquals("r1", refreshed.refreshToken)
        assertTrue(refreshed.isFresh(5_000))
        assertTrue(!refreshed.isFresh(5_000 + 3_599_000L))
    }

    @Test
    fun formBodiesAreEncodedAndSkipMissingSecret() {
        val body = GoogleOAuth.codeExchangeBody("cid", null, "4/a b", "http://127.0.0.1:1", "ver")
        assertTrue(body.contains("code=4%2Fa+b"))
        assertTrue(body.contains("grant_type=authorization_code"))
        assertTrue(!body.contains("client_secret"))
    }

    @Test fun malformedOrAmbiguousRedirectsFailWithoutEchoingInput() {
        for (query in listOf("code=%", "code=", "code=a&code=b", "code=a&%73tate=b", "error=private-data")) {
            val result = GoogleOAuth.parseRedirect("state=s&$query", "s")
            assertTrue(result.isFailure)
            assertTrue("private-data" !in result.exceptionOrNull()?.message.orEmpty())
        }
    }

    @Test fun tokenObjectsAreRedacted() {
        assertEquals("Pkce(redacted)", Pkce.create().toString())
        assertEquals("GoogleTokens(redacted)", GoogleTokens("a", "b", 1, emptySet()).toString())
        assertEquals("AuthSession(redacted)", com.example.desktop.sync.AuthSession("u", "e", "a", "r", 1).toString())
    }
}
