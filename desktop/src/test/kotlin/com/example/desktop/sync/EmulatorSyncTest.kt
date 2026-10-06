package com.example.desktop.sync

import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

/**
 * End to end against the real Firebase Auth and Firestore emulators with the repository's
 * firestore.rules loaded: the desktop client's REST writes (types, merge masks, REQUEST_TIME)
 * must be accepted by the same rules that protect the Android app's data, and two installs must
 * converge. Runs when GMTASK_EMULATOR_HOST is set (CI: `npm run test:desktop` in firestore-tests).
 */
class EmulatorSyncTest {
    private val host: String? = System.getenv("GMTASK_EMULATOR_HOST")
    private val dir: File = Files.createTempDirectory("gmtask-emu").toFile()
    private val stores = mutableListOf<DesktopStore>()

    @After
    fun tearDown() {
        stores.forEach { it.close() }
        dir.deleteRecursively()
    }

    private fun device(name: String): Pair<DesktopRepository, DesktopSyncEngine> {
        val store = DesktopStore(File(dir, "$name.db")).also { stores += it }
        val repo = DesktopRepository(store, today = { JalaliDate(1405, 7, 8) })
        val sync = DesktopSyncEngine(store, repo)
        sync.saveConfig(apiKey = "fake-api-key", projectId = "demo-gmtask")
        sync.useEmulator(host)
        return repo to sync
    }

    @Test
    fun twoInstallsConvergeThroughTheRealRules() {
        assumeTrue("GMTASK_EMULATOR_HOST not set", host != null)
        val email = "desktop-${UUID.randomUUID()}@example.com"
        val (repoA, syncA) = device("a")
        val (repoB, syncB) = device("b")
        assertTrue(syncA.signIn(email, "secret123", createAccount = true).getOrThrow().let { true })
        assertTrue(syncB.signIn(email, "secret123", createAccount = false).isSuccess)

        val rootId = repoA.saveTask(TaskEntity(title = "جلسه تیم", dueDateJalali = "1405/07/08", dueTime = "09:30", recurrence = TaskRecurrence.DAILY))
        repoA.setCompleted(repoA.tasks.value.single { it.id == rootId }, true) // creates a child occurrence
        repoA.saveNote(NoteEntity(title = "ایده", dateJalali = "1405/07/08", content = "متن"))

        // Throws with the server's code (e.g. PERMISSION_DENIED) if the rules reject a write.
        syncA.syncNow().getOrThrow()
        syncB.syncNow().getOrThrow()
        assertEquals(2, repoB.tasks.value.size)
        assertEquals("متن", repoB.notes.value.single().content)

        val onB = repoB.tasks.value.single { it.parentRecurringTaskId == null }
        Thread.sleep(5)
        repoB.saveTask(onB.copy(title = "جلسه تیم (ویرایش)"))
        repoB.deleteNote(repoB.notes.value.single())
        syncB.syncNow().getOrThrow()
        syncA.syncNow().getOrThrow()
        assertEquals("جلسه تیم (ویرایش)", repoA.tasks.value.single { it.id == rootId }.title)
        assertTrue(repoA.notes.value.isEmpty())
    }

    @Test
    fun longNotesSyncWholeAndAnOversizedOneStaysLocal() {
        assumeTrue("GMTASK_EMULATOR_HOST not set", host != null)
        val email = "desktop-${UUID.randomUUID()}@example.com"
        val (repoA, syncA) = device("long-a")
        val (repoB, syncB) = device("long-b")
        assertTrue(syncA.signIn(email, "secret123", createAccount = true).isSuccess)
        assertTrue(syncB.signIn(email, "secret123", createAccount = false).isSuccess)

        // Fifteen notes of ~760 KB each (~11 MB): over one 10 MiB request, so batches split by size.
        val book = "یک متن بلند فارسی برای آزمون. ".repeat(13_000)
        repeat(15) { i -> repoA.saveNote(NoteEntity(title = "کتاب $i", dateJalali = "1405/07/08", content = book)) }
        // Three-byte characters at full length are over Firestore's 1 MiB document limit.
        repoA.saveNote(NoteEntity(title = "خیلی بزرگ", dateJalali = "1405/07/08", content = "中".repeat(com.example.util.NoteTools.MAX_CONTENT_CHARS)))

        syncA.syncNow().getOrThrow()
        syncB.syncNow().getOrThrow()
        val onB = repoB.notes.value
        assertEquals(15, onB.size)
        assertTrue(onB.all { it.content == book })
        assertTrue(repoA.notes.value.any { it.title == "خیلی بزرگ" })
    }
}
