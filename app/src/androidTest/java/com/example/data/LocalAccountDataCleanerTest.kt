package com.example.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calendar.JalaliDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAccountDataCleanerTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TaskRepository
    private lateinit var cleaner: LocalAccountDataCleaner
    private val events = mutableListOf<String>()
    private val cancelledReminders = mutableListOf<TaskEntity>()

    private val fakeSync = object : AccountSyncControl {
        override suspend fun <T> withSyncLock(block: suspend () -> T): T {
            events += "lock"
            return block().also { events += "unlock" }
        }

        override suspend fun forgetAccount() {
            events += "forget"
        }
    }

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repo = TaskRepository(db = db, effects = TaskChangeEffects.None, today = { JalaliDate(1403, 7, 1) })
        cleaner = LocalAccountDataCleaner(
            db = db,
            preferences = UserPreferencesRepository(context),
            sync = fakeSync,
            cancelReminders = { cancelledReminders += it },
            onDataCleared = { events += "cleared" }
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun countsEditsAndDeletionsThatAreNotUploaded() = runBlocking {
        val keep = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01"))
        val gone = repo.insertTask(TaskEntity(title = "b", dueDateJalali = "1403/07/01"))
        repo.saveDailyNote("1403/07/01", "note")
        repo.deleteTask(db.taskDao().getTaskById(gone)!!)

        // One dirty task, one dirty note, one tombstone for the deleted task.
        assertEquals(3, cleaner.unsyncedChangeCount())
        assertTrue(db.taskDao().getTaskById(keep)!!.isDirty)
    }

    @Test
    fun clearRemovesAccountDataWithoutQueuingCloudDeletes() = runBlocking {
        val id = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01", hasAlarm = true, dueTime = "09:00"))
        repo.saveDailyNote("1403/07/01", "note")
        db.aiChatDao().insertMessage(AiChatMessageEntity(role = "user", content = "hi"))

        cleaner.clear()

        assertTrue(db.taskDao().getAllTasksSync().isEmpty())
        assertTrue(db.noteDao().getAllNotesSync().isEmpty())
        // No tombstones: signing in again must not delete this data from the cloud.
        assertTrue(db.syncTombstoneDao().getAll().isEmpty())
        assertEquals(0, cleaner.unsyncedChangeCount())
        assertEquals(listOf(id), cancelledReminders.map { it.id })
        // The wipe and the sync reset happen under the sync lock, then observers are told.
        assertEquals(listOf("lock", "forget", "unlock", "cleared"), events)
    }
}
