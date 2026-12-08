package com.example.googlesync

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GoogleTasksApiTest {
    private class Call(val method: String, val url: String, val bearer: String, val body: String?, val headers: Map<String, String>)

    private class FakeHttp(private val answers: ArrayDeque<GoogleHttpResponse>) : GoogleHttp {
        val calls = mutableListOf<Call>()
        override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String, String>): GoogleHttpResponse {
            calls += Call(method, url, bearer, body, headers)
            return answers.removeFirst()
        }
    }

    private fun newApi(vararg answers: GoogleHttpResponse): Pair<GoogleTasksApi, FakeHttp> {
        val http = FakeHttp(ArrayDeque(answers.toList()))
        return GoogleTasksApi(http, accessToken = { "tok" }, baseUrl = "https://t/v1") to http
    }

    @Test
    fun listTasksPagesAndAsksForDeletedAndHidden() {
        val (api, http) = newApi(
            GoogleHttpResponse(200, """{"items":[{"id":"a","title":"A","status":"needsAction","due":"2024-09-22T00:00:00.000Z","updated":"2024-09-20T10:00:00.000Z","etag":"e1"}],"nextPageToken":"p2"}"""),
            GoogleHttpResponse(200, """{"items":[{"id":"b","title":"B","status":"completed","completed":"2024-09-21T08:00:00.000Z","deleted":true,"hidden":true}]}""")
        )
        val tasks = api.listTasks("L1", updatedMinMillis = 0L)
        assertEquals(listOf("a", "b"), tasks.map { it.id })
        assertEquals("2024-09-22", tasks[0].dueDate)
        assertEquals("e1", tasks[0].etag)
        assertTrue(tasks[1].completed && tasks[1].deleted && tasks[1].hidden)
        assertEquals(2, http.calls.size)
        val first = http.calls[0].url
        assertTrue(first.startsWith("https://t/v1/lists/L1/tasks?"))
        assertTrue(first.contains("showDeleted=true") && first.contains("showHidden=true"))
        assertTrue(first.contains("updatedMin=1970-01-01T00%3A00%3A00Z"))
        assertTrue(first.contains("fields="))
        assertTrue(http.calls[1].url.endsWith("&pageToken=p2"))
        assertEquals("tok", http.calls[0].bearer)
    }

    @Test
    fun patchSendsIfMatchAndClearsCompletionWhenReopened() {
        val (api, http) = newApi(GoogleHttpResponse(200, """{"id":"a","title":"T","status":"needsAction"}"""))
        api.patchTask("L1", GoogleTask(id = "a", title = "T", dueDate = null, completed = false), etag = "\"e9\"")
        val c = http.calls.single()
        assertEquals("PATCH", c.method)
        assertEquals("\"e9\"", c.headers["If-Match"])
        val body = JSONObject(c.body!!)
        assertEquals("needsAction", body.getString("status"))
        assertTrue(body.isNull("completed"))
        assertTrue(body.isNull("due"))
    }

    @Test
    fun bodyRespectsGoogleLimits() {
        val body = GoogleTasksApi.taskBody(GoogleTask(id = "x", title = "t".repeat(2000), notes = "n".repeat(9000), dueDate = "2024-01-02", completed = true))
        assertEquals(GoogleTasksApi.MAX_TITLE, body.getString("title").length)
        assertEquals(GoogleTasksApi.MAX_NOTES, body.getString("notes").length)
        assertEquals("2024-01-02T00:00:00.000Z", body.getString("due"))
        assertFalse(body.has("completed"))
    }

    @Test
    fun errorsAreClassified() {
        val (api, _) = newApi(
            GoogleHttpResponse(412, """{"error":{"code":412,"message":"Precondition Failed","errors":[{"reason":"conditionNotMet"}]}}"""),
            GoogleHttpResponse(403, """{"error":{"code":403,"errors":[{"reason":"userRateLimitExceeded"}]}}"""),
            GoogleHttpResponse(401, """{"error":{"code":401,"status":"UNAUTHENTICATED"}}"""),
            GoogleHttpResponse(404, "")
        )
        val conflict = runCatching { api.patchTask("L", GoogleTask(id = "a", title = "t"), "e") }.exceptionOrNull() as GoogleApiException
        assertTrue(conflict.isConflict)
        val rate = runCatching { api.listTaskLists() }.exceptionOrNull() as GoogleApiException
        assertTrue(rate.isTransient)
        val auth = runCatching { api.listTaskLists() }.exceptionOrNull() as GoogleApiException
        assertTrue(auth.needsReconnect)
        try {
            api.deleteTask("L", "gone") // already deleted counts as success
        } catch (e: Exception) {
            fail("404 on delete should be ignored: $e")
        }
    }
}
