package com.example.googlesync

import com.example.data.GoogleLink
import com.example.data.TaskEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleTaskRoundTest {
    private class MemoryStore : GoogleTaskStore {
        val rows = mutableMapOf<String, Pair<TaskEntity, GoogleLink>>()

        override suspend fun linked(id: String) = rows[id]
        override suspend fun importOnce(task: TaskEntity, link: GoogleLink) =
            rows.putIfAbsent(task.syncId, task to link) == null

        override suspend fun commit(change: TaskSyncCommit): Boolean {
            check(rows[change.before.syncId] == (change.before to change.link))
            rows[change.before.syncId] = change.nextTask to change.nextLink
            return true
        }
    }

    private class FakeGoogle : GoogleHttp {
        var subject = "account-a"
        var revision = "rev1"
        var remoteTitle = "Remote task"
        var calls = 0
        var patched = 0

        override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String, String>): GoogleHttpResponse {
            calls++
            if (url.contains("/userinfo")) {
                return GoogleHttpResponse(200, """{"sub":"$subject","email":"tester@example.com","email_verified":true}""")
            }
            assertTrue(url.contains("/lists/%40default/tasks"))
            if (method == "PATCH") {
                assertEquals(revision, headers["If-Match"])
                remoteTitle = org.json.JSONObject(requireNotNull(body)).getString("title")
                revision = "rev3"
                patched++
            } else {
                assertEquals("GET", method)
            }
            val task = """{"id":"a","title":"$remoteTitle","etag":"$revision","updated":"2026-02-03T10:00:00Z","status":"needsAction"}"""
            val removed = """{"id":"deleted","deleted":true}"""
            val list = url.contains("/tasks?")
            return GoogleHttpResponse(200, if (list) """{"items":[$task,$removed]}""" else task)
        }
    }

    @Test
    fun importsOnceAndReconcilesEditsWithoutSendingLocalOnlyFields() = runBlocking {
        val google = FakeGoogle()
        val round = GoogleTaskRound(google, "token")
        val store = MemoryStore()
        assertEquals(1, round.run(google.subject, store).added)
        assertEquals(0, round.run(google.subject, store).added)
        val id = store.rows.keys.single()
        val (added, _) = store.rows.getValue(id)
        assertEquals("Google Tasks", added.category)

        google.remoteTitle = "Changed in Google"
        google.revision = "rev2"
        assertEquals(1, round.run(google.subject, store).changed)
        val (updated, link) = store.rows.getValue(id)
        assertEquals("Changed in Google", updated.title)
        assertEquals(0, google.patched)

        store.rows[id] = updated.copy(title = "Changed in GMTask", tags = "Private") to link
        assertEquals(1, round.run(google.subject, store).changed)
        assertEquals(1, google.patched)
        assertEquals("Changed in GMTask", google.remoteTitle)
        assertEquals("Private", store.rows.getValue(id).first.tags)
    }

    @Test
    fun mismatchedAccountDoesNotListOrWriteTasks() = runBlocking {
        val google = FakeGoogle()
        val store = MemoryStore()
        val round = GoogleTaskRound(google, "token")
        assertTrue(runCatching { round.run("different-account", store) }.isFailure)
        assertEquals(1, google.calls)
        assertTrue(store.rows.isEmpty())

        round.run(google.subject, store)
        val first = store.rows.keys.single()
        google.subject = "account-b"
        round.run(google.subject, store)
        assertNotEquals(first, store.rows.keys.last())
    }
}
