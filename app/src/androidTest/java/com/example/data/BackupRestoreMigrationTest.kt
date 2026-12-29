package com.example.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calendar.JalaliDate
import com.example.util.TaskBackupManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic v1.12.1 JSON backup (format v4), restored into a separate, fresh Room database.
 * This covers the data migration used when the old signing identity cannot be upgraded in place.
 * It never accesses a user's data or the app's normal database. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreMigrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database() = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private fun repo(db: AppDatabase) = TaskRepository(
        db = db,
        effects = object : TaskChangeEffects {
            override fun onTasksSaved(tasks: List<TaskEntity>) = Unit
            override fun onTasksDeleted(tasks: List<TaskEntity>) = Unit
        },
        clock = { 1800L },
        today = { JalaliDate(1405, 10, 8) }
    )

    // Same keys and shape as public v1.12.1's TaskBackupManager.exportTasksToJson.
    private val legacyJson = """
        {
          "version":4,"appName":"GMTask","exportTimestamp":1700,"taskCount":2,
          "tasks":[
            {"id":50,"syncId":"legacy-root","title":"کار نمونه","description":"متن فارسی",
             "category":"کاری","categoryColor":"#10B981","tags":"مهم, آزمون","priority":"HIGH",
             "dueDateJalali":"1405/10/08","dueTime":"08:15","isCompleted":true,"completedTimestamp":1600,
             "hasAlarm":true,"recurrence":"WEEKLY","recurrenceInterval":1,"recurrenceDaysOfWeek":"0,3",
             "recurrenceEndDateJalali":"1405/12/20","recurrenceCount":5,"recurrenceCurrentIndex":1,
             "parentRecurringTaskId":null,"createdAt":1100,"updatedAt":1600},
            {"id":51,"syncId":"legacy-child","title":"تکرار","description":"","category":"کاری",
             "categoryColor":null,"tags":"","priority":"MEDIUM","dueDateJalali":"1405/10/15",
             "dueTime":null,"isCompleted":false,"completedTimestamp":null,"hasAlarm":false,
             "recurrence":"WEEKLY","recurrenceInterval":1,"recurrenceDaysOfWeek":"0,3",
             "recurrenceEndDateJalali":"1405/12/20","recurrenceCount":5,"recurrenceCurrentIndex":2,
             "parentRecurringTaskId":50,"createdAt":1600,"updatedAt":1600}
          ],
          "noteCount":1,"notes":[
            {"syncId":"legacy-note","title":"یادداشت فارسی","dateJalali":"1405/10/08",
             "content":"- [x] نان\n- [ ] شیر","tags":"خرید","tagColorHex":"#3B82F6",
             "isPinned":true,"updatedAt":1500}
          ]
        }
    """.trimIndent()

    @Test
    fun legacyBackupRestoresIntoFreshDatabaseAndReimportsWithoutDuplicates(): Unit = runBlocking {
        val parsed = TaskBackupManager.parseBackup(legacyJson)
        assertTrue(parsed.hasNotesSection)
        assertEquals(2, parsed.tasks.size)
        assertEquals(1, parsed.notes.size)
        val targetDb = database()
        try {
            val target = repo(targetDb)
            repeat(2) {
                assertEquals(2, target.importTasks(parsed.tasks, replaceExisting = false))
                assertEquals(1, target.importNotes(parsed.notes, replaceExisting = false))
                val actual = target.getAllTasksSync().associateBy { it.syncId }
                val root = actual.getValue("legacy-root")
                val child = actual.getValue("legacy-child")
                assertEquals(2, actual.size)
                assertEquals(root.id, child.parentRecurringTaskId)
                parsed.tasks.forEach { expected ->
                    val restored = actual.getValue(expected.syncId)
                    assertEquals(expected.copy(id = restored.id,
                        parentRecurringTaskId = restored.parentRecurringTaskId,
                        updatedAt = restored.updatedAt, isDirty = true), restored)
                }
                val note = target.getAllNotesSync().single()
                assertEquals(parsed.notes.single().copy(id = note.id, updatedAt = note.updatedAt, isDirty = true), note)
            }
            // Re-export from the restored database, then import into another clean database.
            val roundTrip = TaskBackupManager.parseBackup(TaskBackupManager.exportTasksToJson(
                target.getAllTasksSync(), notes = target.getAllNotesSync()))
            val freshDb = database()
            try {
                val fresh = repo(freshDb)
                assertEquals(2, fresh.importTasks(roundTrip.tasks, replaceExisting = false))
                assertEquals(1, fresh.importNotes(roundTrip.notes, replaceExisting = false))
                val restored = fresh.getAllTasksSync().associateBy { it.syncId }
                assertEquals(restored.getValue("legacy-root").id, restored.getValue("legacy-child").parentRecurringTaskId)
                assertEquals("متن فارسی", restored.getValue("legacy-root").description)
                val note = fresh.getAllNotesSync().single()
                assertEquals("- [x] نان\n- [ ] شیر", note.content)
                assertTrue(note.isPinned)
            } finally {
                freshDb.close()
            }
        } finally {
            targetDb.close()
        }
    }
}
