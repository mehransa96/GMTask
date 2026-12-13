package com.example.googlesync

import com.example.data.TaskEntity
import java.io.IOException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LinkedTaskSyncTest : GoogleHttp {
    private val api = GoogleTasksApi(this, { "fake" })
    private val sync = LinkedTaskSync(api)
    private val replies = ArrayDeque<GoogleHttpResponse>()
    private val writes = mutableListOf<Pair<String, JSONObject>>()
    private val local = TaskEntity(title = "ویرایش", dueDateJalali = "1403/07/01", dueTime = "10:45")
    private val base = SyncedTaskFields("اول", "", null, false, local.dueDateJalali)

    override fun send(method: String, url: String, bearer: String, body: String?, headers: Map<String,String>): GoogleHttpResponse {
        if (method == "PATCH") writes.add(headers.getValue("If-Match") to JSONObject(body!!))
        return replies.removeFirst()
    }

    private fun reply(title: String, etag: String, status: String = "needsAction") {
        replies.add(GoogleHttpResponse(200, """{"id":"t","title":"$title","etag":"$etag","updated":"2026-01-02T00:00:00Z","status":"$status"}"""))
    }

    @Test fun staleWriteMergesAgainAndKeepsTheLocalOnlyDate() {
        reply(base.title, "one")
        replies.add(GoogleHttpResponse(412, "{}"))
        reply(base.title, "two", "completed")
        reply(local.title, "three", "completed")
        val result = sync.reconcile("l", "t", local, base) as LinkedTaskSync.Result.Ready
        assertEquals(listOf("one", "two"), writes.map { it.first })
        assertTrue(writes.last().second.isNull("due"))
        assertTrue(result.updateLocal && result.snapshot.completed)
        assertEquals(local.dueDateJalali, result.snapshot.localDue)
        assertEquals("three", result.etag)
    }

    @Test fun simultaneousTitleChangesAreNotOverwritten() {
        reply("گوگل", "a")
        val conflict = sync.reconcile("l", "t", local, base) as LinkedTaskSync.Result.Conflict
        assertEquals(setOf("title"), conflict.fields)
        assertTrue(writes.isEmpty())
    }

    @Test fun noWriteForDeletedOrOversizedTasks() {
        replies.add(GoogleHttpResponse(200, """{"id":"t","deleted":true}"""))
        assertEquals(LinkedTaskSync.Result.DeletedRemotely, sync.reconcile("l", "t", local, base))
        reply(base.title, "a")
        assertEquals(LinkedTaskSync.Result.TooLong, sync.reconcile("l", "t", local.copy(description = "ن".repeat(8193)), base))
        assertTrue(writes.isEmpty())
    }

    @Test fun interruptedWriteDoesNotAdvanceSnapshot() {
        reply(base.title, "a")
        replies.add(GoogleHttpResponse(503, "{}"))
        assertThrows(GoogleApiException::class.java) { sync.reconcile("l", "t", local, base) }
        assertEquals(1, writes.size)
    }

    @Test fun repeatedPageCannotMasqueradeAsCompleteList() {
        repeat(2) { replies.add(GoogleHttpResponse(200, """{"nextPageToken":"same"}""")) }
        assertThrows(IOException::class.java) { api.listTasks("l") }
    }
}
