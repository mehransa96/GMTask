package com.example.googlesync

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class GoogleCalendarApiTest : GoogleHttp {
    private val replies = ArrayDeque<GoogleHttpResponse>()
    private val urls = mutableListOf<String>()
    private val api = GoogleCalendarApi(this) { "fake" }
    private var lastHeaders = emptyMap<String, String>()

    override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String, String>): GoogleHttpResponse {
        assertEquals("fake", bearer)
        urls.add(url)
        lastHeaders = headers
        return replies.removeFirst()
    }

    @Test fun deletedEventsAndOpaqueCursorsSurvivePagination() {
        replies.add(GoogleHttpResponse(200, """{"nextPageToken":"a+b","items":[{"id":"1","status":"cancelled"}]}"""))
        replies.add(GoogleHttpResponse(200, """{"nextSyncToken":"new"}"""))
        val delta = api.changes("a/b", "t=")
        assertFalse(delta.fullSnapshot)
        assertEquals("cancelled", delta.events.single().getString("status"))
        assertEquals("new", delta.nextSyncToken)
        assertTrue(urls.all { "a%2Fb/events" in it && "syncToken=t%3D" in it && "showDeleted=true" in it })
        assertTrue("pageToken=a%2Bb" in urls.last())
    }

    @Test fun expiredCursorDiscardsPartialChanges() {
        replies.add(GoogleHttpResponse(200, """{"items":[{"id":"old"}],"nextPageToken":"p"}"""))
        replies.add(GoogleHttpResponse(410, "{}"))
        replies.add(GoogleHttpResponse(200, """{"nextSyncToken":"fresh"}"""))
        val result = api.changes("primary", "old")
        assertTrue(result.fullSnapshot)
        assertTrue(result.events.isEmpty())
        assertFalse("syncToken" in urls.last())
    }

    @Test fun invalidResponsesNeverAdvanceCursor() {
        replies.add(GoogleHttpResponse(200, "{}"))
        assertThrows(IOException::class.java) { api.changes("primary") }
        repeat(2) { replies.add(GoogleHttpResponse(200, """{"nextPageToken":"p"}""")) }
        assertThrows(IOException::class.java) { api.changes("primary") }
    }

    @Test fun conditionalWritesSurfaceConflicts() {
        replies.add(GoogleHttpResponse(412, "{}"))
        val conflict = assertThrows(GoogleApiException::class.java) {
            api.patch("primary", "123", "old", JSONObject())
        }
        assertTrue(conflict.isConflict)
        assertEquals("old", lastHeaders["If-Match"])
        replies.add(GoogleHttpResponse(204, ""))
        api.delete("primary", "123", "new")
        assertEquals("new", lastHeaders["If-Match"])
    }
}
