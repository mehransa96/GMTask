package com.example.googlesync

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CalendarRoundTest : GoogleHttp {
    private val today = LocalDate.parse("2026-04-02")
    private val zone = ZoneId.of("Asia/Tehran")
    private var items = JSONArray()
    private var writes = 0
    private var status = 200
    private var stale = false
    private val event = JSONObject("""{"id":"e","summary":"اول","etag":"a","organizer":{"self":true},
        "start":{"date":"2026-04-02"},"end":{"date":"2026-04-04"}}""")

    override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String, String>): GoogleHttpResponse {
        assertEquals("access", bearer)
        if (status != 200) return GoogleHttpResponse(status, "{}")
        if (url.endsWith("/userinfo")) return GoogleHttpResponse(200,
            """{"email_verified":true,"sub":"a","email":"demo@example.com"}""")
        assertTrue(url.contains("/calendars/primary/events"))
        if (method == "GET") {
            assertTrue(url.contains("singleEvents=true") && url.contains("timeMax="))
            return GoogleHttpResponse(200, JSONObject().put("items", items).toString())
        }
        writes++
        val fields = JSONObject(requireNotNull(body))
        if (method == "PATCH") {
            assertEquals("a", headers["If-Match"])
            assertEquals(1, fields.length())
            if (stale) return GoogleHttpResponse(412, "{}")
            return GoogleHttpResponse(200, event.put("summary", fields.getString("summary")).put("etag", "b").toString())
        }
        assertEquals("POST", method)
        assertEquals("2026-04-03", fields.getJSONObject("end").getString("date"))
        items.put(fields.put("etag", "1").put("organizer", JSONObject().put("self", true)))
        return GoogleHttpResponse(200, fields.toString())
    }

    private fun sync(book: CalendarBook = CalendarBook(), subject: String = "a", active: Boolean = true) =
        runBlocking { CalendarRound(this@CalendarRoundTest, "access").run(subject, book, { active }, today, zone) }

    @Test fun consentCallbackTokenRefreshAndOfflineReplay() {
        val scopes = GoogleScopes.sync(true)
        assertFalse(GoogleScopes.CALENDAR_LIST_READONLY in scopes)
        assertFalse(GoogleScopes.allows(GoogleScopes.sync(false), true))
        val pkce = Pkce.create()
        val state = Pkce.newState()
        val redirect = "http://127.0.0.1:8833/callback"
        val url = GoogleOAuth.authorizationUrl("test", redirect, scopes, pkce, state)
        assertTrue(url.contains("calendar.events.owned") && url.contains(pkce.challenge))
        val code = GoogleOAuth.parseRedirect("code=abc&state=$state", state).getOrThrow()
        assertTrue(GoogleOAuth.codeExchangeBody("test", null, code, redirect, pkce.verifier).contains(pkce.verifier))
        val grant = GoogleOAuth.parseTokens(JSONObject().put("access_token", "old").put("refresh_token", "refresh")
            .put("scope", scopes.joinToString(" ")).toString(), 0)
        assertTrue(GoogleScopes.allows(grant.grantedScopes, true))
        val token = GoogleOAuth.parseTokens("""{"access_token":"access","expires_in":3600}""", 0, grant.refreshToken)
        assertEquals("refresh", token.refreshToken)
        val queued = CalendarBook.decode(CalendarBook().edit(today, null, "جلسه").encode())
        val saved = runBlocking { CalendarRound(this@CalendarRoundTest, token.accessToken).run("a", queued, { true }, today, zone) }
        assertEquals(queued.entries.single().id, saved.entries.single().id)
        assertNull(sync(queued).entries.single().pending)
        assertEquals(1, writes)
    }

    @Test fun timedDraftKeepsItsInstantWhenDeviceZoneChanges() {
        val book = CalendarBook().edit(today, null, "دیدار", "09:30", zone)
        val draft = CalendarBook.decode(book.encode()).entries.single()
        assertEquals("2026-04-02T06:00:00Z", draft.startUtc)
    }

    @Test fun conditionalEditPreservesExclusiveEndAndCancellation() {
        items.put(event)
        val book = sync()
        assertEquals(today.plusDays(1), book.entries.single().last)
        val saved = sync(book.edit(today, book.entries.single(), "تازه"))
        assertEquals("تازه", saved.entries.single().title)
        items = JSONArray().put(JSONObject().put("id","e").put("status","cancelled"))
        assertTrue(sync(saved).entries.isEmpty())
    }

    @Test fun conflictNeverOverwritesEitherSide() {
        items.put(event)
        val book = sync()
        val draft = book.edit(today, book.entries.single(), "محلی")
        stale = true
        assertTrue(sync(draft).entries.single().conflict)
        event.put("etag","b").put("summary","گوگل")
        val conflict = sync(draft).entries.single()
        assertEquals("گوگل", conflict.title)
        assertEquals("محلی", conflict.pending)
        assertTrue(conflict.conflict)
        items = JSONArray()
        assertFalse(sync(draft).entries.single().editable)
        assertEquals(1, writes)
    }

    @Test fun accountSwitchDisconnectAndRevocationStopWrites() {
        val draft = CalendarBook().edit(today, null, "کار")
        assertThrows(IllegalStateException::class.java) { sync(draft, "b") }
        assertThrows(IllegalStateException::class.java) { sync(draft, active = false) }
        status = 401
        assertTrue(assertThrows(GoogleApiException::class.java) { sync(draft) }.needsReconnect)
        status = 429
        assertTrue(assertThrows(GoogleApiException::class.java) { sync(draft) }.isTransient)
        assertEquals(0, writes)
        assertNotEquals(CalendarBook.key("a"), CalendarBook.key("b"))
    }

    @Test fun timeZoneAndRecurringInstanceArePreserved() {
        event.put("recurringEventId", "series")
            .put("start", JSONObject().put("dateTime","2026-04-01T21:00:00Z"))
            .put("end", JSONObject().put("dateTime","2026-04-02T20:30:00Z"))
        items.put(event)
        val result = sync().entries.single()
        assertEquals(today, result.first)
        assertEquals(today, result.last)
        assertEquals("00:30", result.time)
        assertFalse(result.editable)
    }

    @Test fun keepTakeoutProducesOnlyAnUnsavedLocalDraft() {
        val input = """{"title":"خرید","isPinned":true,"labels":[{"name":"خانه"}],
            "listContent":[{"text":"نان","isChecked":true},{"text":"شیر"}]}"""
        val note = KeepTransfer.draft(input.byteInputStream())
        assertEquals("- [x] نان\n- [ ] شیر", note.content)
        assertTrue(note.isPinned)
        assertEquals("خانه", note.tags)
        assertEquals(0L, note.id)
        assertThrows(IllegalArgumentException::class.java) { KeepTransfer.draft("""{"attachments":[{}]}""".byteInputStream()) }
        assertThrows(IllegalArgumentException::class.java) { KeepTransfer.draft("""{"textContent":"x","isTrashed":true}""".byteInputStream()) }
    }
}
