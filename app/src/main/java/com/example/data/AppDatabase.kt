package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class,
        NoteEntity::class,
        AiChatMessageEntity::class,
        AiUserMemoryEntity::class,
        SyncTombstone::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun noteDao(): NoteDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun aiMemoryDao(): AiMemoryDao
    abstract fun syncTombstoneDao(): SyncTombstoneDao

    companion object {
        const val DATABASE_NAME = "taskyar_db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN categoryColor TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceInterval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceDaysOfWeek TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceEndDateJalali TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceCount INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceCurrentIndex INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * v6 adds device-independent sync identity and change tracking.
         * Existing rows get deterministic ids (see [LegacySyncIds]) and are marked dirty so the
         * first sync after the upgrade uploads them.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE daily_notes ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_notes ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 1")

                db.query("SELECT id, title, dueDateJalali, createdAt, completedTimestamp FROM tasks").use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val createdAt = c.getLong(3)
                        val completedAt = if (c.isNull(4)) 0L else c.getLong(4)
                        val values = ContentValues().apply {
                            put("syncId", LegacySyncIds.forTask(id, c.getString(1) ?: "", c.getString(2) ?: ""))
                            put("updatedAt", maxOf(createdAt, completedAt))
                        }
                        db.update("tasks", SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf<Any>(id))
                    }
                }
                db.query("SELECT id, dateJalali, content FROM daily_notes").use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val values = ContentValues().apply {
                            put("syncId", LegacySyncIds.forNote(id, c.getString(1) ?: "", c.getString(2) ?: ""))
                        }
                        db.update("daily_notes", SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf<Any>(id))
                    }
                }

                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tasks_syncId` ON `tasks` (`syncId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_dueDateJalali` ON `tasks` (`dueDateJalali`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_parentRecurringTaskId` ON `tasks` (`parentRecurringTaskId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_notes_syncId` ON `daily_notes` (`syncId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_notes_dateJalali` ON `daily_notes` (`dateJalali`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_tombstones` (`syncId` TEXT NOT NULL, " +
                        "`entityType` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`syncId`))"
                )
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(*ALL_MIGRATIONS)
                    // Schemas 1 and 2 predate any published migration path and were never exported,
                    // so they cannot be migrated faithfully. Every later version has an explicit
                    // migration; a missing one must fail loudly instead of wiping user data.
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
