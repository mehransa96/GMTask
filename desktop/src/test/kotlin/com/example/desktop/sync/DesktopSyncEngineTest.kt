package com.example.desktop.sync

import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Two desktop installs ("devices") syncing through one fake Firebase project. */
class DesktopSyncEngineTest {
    private val cloud = FakeFirebase()
    private val dir: File = Files.createTempDirectory("gmtask-sync").toFile()
    // Ahead of the wall clock: entities default updatedAt to the real time, and the write stamp
    // is max(clock, previous + 1), so the fake clock must be later for the test to order edits.
    private var now = System.currentTimeMillis() + 86_400_000L

    private inner class Device(name: String) {
        val store = DesktopStore(File(dir, "$name.db"))
        val repo = DesktopRepository(store, clock = { now }, today = { JalaliDate(1405, 7, 8) })
        val sync = DesktopSyncEngine(store, repo, cloud, clock = { now }).apply { saveConfig("key", "p") }
    }

    private val a = Device("a")
    private val b = Device("b")

    @After
    fun tearDown() {
        a.store.close(); b.store.close(); dir.deleteRecursively()
    }

    private fun signInBoth() {
        assertTrue(a.sync.signIn("me@example.com", "secret1", createAccount = true).isSuccess)
        assertTrue(b.sync.signIn("me@example.com", "secret1", createAccount = false).isSuccess)
    }

    @Test
    fun uploadsWithServerTimeTransformMergeMaskAndCleansRows() {
        a.repo.saveTask(TaskEntity(title = "جلسه", dueDateJalali = "1405/07/08", priority = TaskPriority.HIGH))
        assertTrue(a.sync.signIn("me@example.com", "secret1", createAccount = true).isSuccess)
        assertEquals(Result.success(1), a.sync.syncNow().map { it })

        val commit = JSONObject(cloud.requests.last { it.first.endsWith(":commit") }.second)
        val write = commit.getJSONArray("writes").getJSONObject(0)
        assertEquals("REQUEST_TIME", write.getJSONArray("updateTransforms").getJSONObject(0).getString("setToServerValue"))
        assertEquals("serverUpdatedAt", write.getJSONArray("updateTransforms").getJSONObject(0).getString("fieldPath"))
        val fields = write.getJSONObject("update").getJSONObject("fields")
        assertFalse("serverUpdatedAt must come only from the transform", fields.has("serverUpdatedAt"))
        assertEquals("HIGH", fields.getJSONObject("priority").getString("stringValue"))
        assertTrue(fields.getJSONObject("updatedAt").has("integerValue"))
        assertTrue(write.getJSONObject("update").getString("name").endsWith("/users/uid-1/tasks/" + a.store.allTasks().single().syncId))
        assertFalse(a.store.allTasks().single().isDirty)
    }

    @Test
    fun taskCreatedOnOneDeviceArrivesOnTheOtherThenEditsAndDeletesFollow() {
        signInBoth()
        val id = a.repo.saveTask(TaskEntity(title = "خرید", dueDateJalali = "1405/07/08", description = "نان"))
        a.sync.syncNow()
        b.sync.syncNow()
        val onB = b.store.allTasks().single()
        assertEquals("خرید", onB.title)
        assertEquals("نان", onB.description)
        assertFalse(onB.isDirty)

        now += 1_000
        b.repo.saveTask(onB.copy(title = "خرید میوه"))
        b.sync.syncNow()
        a.sync.syncNow()
        assertEquals("خرید میوه", a.store.taskById(id)!!.title)

        now += 1_000
        a.repo.deleteTask(a.store.taskById(id)!!)
        a.sync.syncNow()
        b.sync.syncNow()
        assertTrue(b.store.allTasks().isEmpty())
        assertTrue(a.store.tombstones().isEmpty())
    }

    @Test
    fun newerEditWinsOverOlderConcurrentEdit() {
        signInBoth()
        a.repo.saveTask(TaskEntity(title = "x", dueDateJalali = "1405/07/08"))
        a.sync.syncNow(); b.sync.syncNow()

        now += 1_000
        a.repo.saveTask(a.store.allTasks().single().copy(title = "from A (older)"))
        now += 1_000
        b.repo.saveTask(b.store.allTasks().single().copy(title = "from B (newer)"))
        a.sync.syncNow(); b.sync.syncNow(); a.sync.syncNow()
        assertEquals("from B (newer)", a.store.allTasks().single().title)
        assertEquals("from B (newer)", b.store.allTasks().single().title)
    }

    @Test
    fun recurringSeriesKeepsItsParentLinkAcrossDevices() {
        signInBoth()
        val rootId = a.repo.saveTask(TaskEntity(title = "ورزش", dueDateJalali = "1405/07/08", recurrence = com.example.data.TaskRecurrence.DAILY))
        a.repo.setCompleted(a.store.taskById(rootId)!!, true)
        a.sync.syncNow(); b.sync.syncNow()
        val onB = b.store.allTasks()
        assertEquals(2, onB.size)
        val root = onB.single { it.parentRecurringTaskId == null }
        assertEquals(root.id, onB.single { it.parentRecurringTaskId != null }.parentRecurringTaskId)
    }

    @Test
    fun notesSyncBothWays() {
        signInBoth()
        a.repo.saveNote(NoteEntity(title = "ایده", dateJalali = "1405/07/08", content = "متن"))
        a.sync.syncNow(); b.sync.syncNow()
        val note = b.store.allNotes().single()
        assertEquals("متن", note.content)
        now += 1_000
        b.repo.deleteNote(note)
        b.sync.syncNow(); a.sync.syncNow()
        assertTrue(a.store.allNotes().isEmpty())
    }

    @Test
    fun pagingReadsEveryChangedDocument() {
        signInBoth()
        repeat(650) { a.repo.saveTask(TaskEntity(title = "t$it", dueDateJalali = "1405/07/08")) }
        a.sync.syncNow()
        b.sync.syncNow()
        assertEquals(650, b.store.allTasks().size)
    }

    @Test
    fun offlineRoundKeepsRowsDirtyAndReportsError() {
        signInBoth()
        a.repo.saveTask(TaskEntity(title = "x", dueDateJalali = "1405/07/08"))
        cloud.failNext = FirebaseException(503, "UNAVAILABLE", "down")
        assertTrue(a.sync.syncNow().isFailure)
        assertEquals(SyncPhase.ERROR, a.sync.status.value.phase)
        assertTrue(a.store.allTasks().single().isDirty)
        assertTrue(a.sync.syncNow().isSuccess)
        assertFalse(a.store.allTasks().single().isDirty)
    }

    @Test
    fun wrongPasswordIsReportedInPersianAndDoesNotSignIn() {
        assertTrue(a.sync.signIn("me@example.com", "secret1", createAccount = true).isSuccess)
        assertTrue(b.sync.signIn("me@example.com", "wrong", createAccount = false).isFailure)
        assertEquals("ایمیل یا رمز عبور نادرست است.", b.sync.status.value.message)
        assertNull(b.sync.status.value.accountEmail)
    }

    @Test
    fun syncWithoutConfigOrAccountFailsWithGuidance() {
        val c = Device("c")
        c.store.setSetting("firebase.apiKey", null)
        val fresh = DesktopSyncEngine(c.store, c.repo, cloud, clock = { now })
        assertEquals(DesktopSyncEngine.MSG_NOT_CONFIGURED, fresh.syncNow().exceptionOrNull()!!.message)
        fresh.saveConfig("key", "p")
        assertEquals(DesktopSyncEngine.MSG_SIGN_IN, fresh.syncNow().exceptionOrNull()!!.message)
        c.store.close()
    }

    @Test
    fun googleServicesJsonProvidesKeyAndProject() {
        val json = """{"project_info":{"project_id":"gmtask-123"},"client":[{"api_key":[{"current_key":"AIzaXYZ"}]}]}"""
        val cfg = FirebaseConfig.fromGoogleServicesJson(json)
        assertEquals("gmtask-123", cfg.projectId)
        assertEquals("AIzaXYZ", cfg.apiKey)
    }

    @Test
    fun firestoreValuesRoundTrip() {
        val data = mapOf("s" to "متن", "i" to 42L, "b" to true, "n" to null)
        assertEquals(data, FirestoreValues.decode(FirestoreValues.encode(data)))
    }
}
