package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a database exactly as schema v5 (the last release before sync metadata) created it,
 * fills it with data, then opens it with the current AppDatabase. Room validates the migrated
 * schema against the entities, so any mismatch in MIGRATION_5_6 fails this test.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun createDatabase(version: Int = 5, schema: List<String> = V5_SCHEMA, seed: (SupportSQLiteDatabase) -> Unit) {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = schema.forEach(db::execSQL)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
            seed(helper.writableDatabase)
        }
    }

    @Test fun upgradeOriginalTaskyarDatabase() = upgradeLegacy(1)
    @Test fun upgradePartialNoteSchemaPreservesTitle() = upgradeLegacy(2)

    private fun upgradeLegacy(version: Int) {
        val schema = listOf(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` TEXT NOT NULL, " +
                "`dueDateJalali` TEXT NOT NULL, `dueTime` TEXT, `isCompleted` INTEGER NOT NULL, `completedTimestamp` INTEGER, " +
                "`hasAlarm` INTEGER NOT NULL, `recurrence` TEXT NOT NULL, `parentRecurringTaskId` INTEGER, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE daily_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "dateJalali TEXT NOT NULL, content TEXT NOT NULL, updatedAt INTEGER NOT NULL)"
        )
        createDatabase(version, schema) { db ->
            db.execSQL("INSERT INTO tasks VALUES (7,'جلسه','','کاری','HIGH','1403/07/01',NULL,0,NULL,1,'NONE',NULL,123)")
            db.execSQL("INSERT INTO daily_notes VALUES (8,'1403/07/01','یادداشت',456)")
            if (version == 2) db.execSQL("ALTER TABLE daily_notes ADD COLUMN title TEXT NOT NULL DEFAULT 'ایده'")
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS).build()
        try {
            val db = room.openHelper.writableDatabase
            db.query("SELECT title, syncId FROM tasks WHERE id=7").use {
                assertTrue(it.moveToFirst())
                assertEquals("جلسه", it.getString(0))
                assertTrue(it.getString(1).isNotBlank())
            }
            db.query("SELECT title, content, updatedAt, syncId FROM daily_notes WHERE id=8").use {
                assertTrue(it.moveToFirst())
                assertEquals(if (version == 2) "ایده" else "", it.getString(0))
                assertEquals("یادداشت", it.getString(1))
                assertEquals(456L, it.getLong(2))
                assertTrue(it.getString(3).isNotBlank())
            }
        } finally {
            room.close()
        }
    }

    private fun insertTask(db: SupportSQLiteDatabase, id: Long, title: String, due: String, parent: Long? = null) {
        val v = ContentValues().apply {
            put("id", id); put("title", title); put("description", ""); put("category", "کاری")
            put("priority", "HIGH"); put("dueDateJalali", due); put("isCompleted", 0); put("hasAlarm", 1)
            put("recurrence", if (parent == null) "WEEKLY" else "NONE"); put("recurrenceInterval", 1)
            put("recurrenceCurrentIndex", 1); put("createdAt", 1_000L + id)
            if (parent != null) put("parentRecurringTaskId", parent)
        }
        db.insert("tasks", SQLiteDatabase.CONFLICT_ABORT, v)
    }

    @Test
    fun migrate5To6KeepsEveryRowAndAssignsDeterministicSyncIds() = runBlocking {
        createDatabase { db ->
            insertTask(db, 1, "جلسه هفتگی", "1403/07/01")
            insertTask(db, 2, "جلسه هفتگی", "1403/07/08", parent = 1)
            insertTask(db, 3, "خرید", "1403/07/02")
            db.insert("daily_notes", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("id", 1); put("title", "ایده"); put("dateJalali", "1403/07/01"); put("content", "متن")
                put("tags", "کاری"); put("tagColorHex", "#EF4444"); put("updatedAt", 55L)
            })
            db.insert("ai_user_memories", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("memoryKey", "PROFILE"); put("titleFa", "t"); put("content", "c"); put("category", "x"); put("updatedAt", 1L)
            })
        }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
        try {
            val tasks = room.taskDao().getAllTasksSync().associateBy { it.id }
            assertEquals(3, tasks.size)
            assertEquals(LegacySyncIds.forTask(1, "جلسه هفتگی", "1403/07/01"), tasks.getValue(1).syncId)
            assertNotEquals(tasks.getValue(1).syncId, tasks.getValue(2).syncId)
            assertEquals(1L, tasks.getValue(2).parentRecurringTaskId)
            assertTrue(tasks.values.all { it.isDirty && it.updatedAt == it.createdAt })
            assertTrue("v7 adds empty tags to existing tasks", tasks.values.all { it.tags == "" })

            val note = room.noteDao().getAllNotesSync().single()
            assertEquals("ایده", note.title)
            assertEquals("#EF4444", note.tagColorHex)
            assertEquals(LegacySyncIds.forNote(1, "1403/07/01", "متن"), note.syncId)
            assertTrue(note.isDirty)
            assertFalse("v8 adds unpinned notes", note.isPinned)

            assertEquals(1, room.aiMemoryDao().getAllMemoriesSync().size)
            assertTrue(room.syncTombstoneDao().getAll().isEmpty())
        } finally {
            room.close()
        }
    }

    private companion object {
        /** CREATE statements Room 2.6 generated for AppDatabase version 5. */
        val V5_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, `category` TEXT NOT NULL, `categoryColor` TEXT, `priority` TEXT NOT NULL, " +
                "`dueDateJalali` TEXT NOT NULL, `dueTime` TEXT, `isCompleted` INTEGER NOT NULL, `completedTimestamp` INTEGER, " +
                "`hasAlarm` INTEGER NOT NULL, `recurrence` TEXT NOT NULL, `recurrenceInterval` INTEGER NOT NULL, " +
                "`recurrenceDaysOfWeek` TEXT, `recurrenceEndDateJalali` TEXT, `recurrenceCount` INTEGER, " +
                "`recurrenceCurrentIndex` INTEGER NOT NULL, `parentRecurringTaskId` INTEGER, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `daily_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`dateJalali` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL, `tagColorHex` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`messageId` TEXT NOT NULL, `role` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, " +
                "`providerName` TEXT NOT NULL, `modelName` TEXT NOT NULL, `suggestedTaskJson` TEXT, `isTaskSaved` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `ai_user_memories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`memoryKey` TEXT NOT NULL, `titleFa` TEXT NOT NULL, `content` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )
    }
}
