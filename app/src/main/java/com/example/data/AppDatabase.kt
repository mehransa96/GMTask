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
        SyncTombstone::class,
        GoogleLink::class,
        GoogleSyncState::class
    ],
    version = 9,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun noteDao(): NoteDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun aiMemoryDao(): AiMemoryDao
    abstract fun syncTombstoneDao(): SyncTombstoneDao
    abstract fun googleSyncDao(): GoogleSyncDao

    companion object {
        const val DATABASE_NAME = "taskyar_db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = MigrationSql.V3_TO_V4.forEach(db::execSQL)
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = MigrationSql.V4_TO_V5.forEach(db::execSQL)
        }

        /**
         * v6 adds device-independent sync identity and change tracking.
         * Existing rows get deterministic ids (see [LegacySyncIds]) and are marked dirty so the
         * first sync after the upgrade uploads them.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MigrationSql.V5_TO_V6_COLUMNS.forEach(db::execSQL)
                db.query(MigrationSql.V5_TO_V6_SELECT_TASKS).use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val (syncId, updatedAt) = MigrationSql.taskBackfill(
                            id, c.getString(1), c.getString(2), c.getLong(3), if (c.isNull(4)) null else c.getLong(4)
                        )
                        val values = ContentValues().apply {
                            put("syncId", syncId)
                            put("updatedAt", updatedAt)
                        }
                        db.update("tasks", SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf<Any>(id))
                    }
                }
                db.query(MigrationSql.V5_TO_V6_SELECT_NOTES).use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val values = ContentValues().apply { put("syncId", MigrationSql.noteBackfill(id, c.getString(1), c.getString(2))) }
                        db.update("daily_notes", SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf<Any>(id))
                    }
                }
                MigrationSql.V5_TO_V6_INDEXES.forEach(db::execSQL)
            }
        }

        /** v7 adds free-form tags to tasks (additive; existing rows get no tags). */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) = MigrationSql.V6_TO_V7.forEach(db::execSQL)
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) = MigrationSql.V7_TO_V8.forEach(db::execSQL)
        }

        /** v9: Google sync links and state (two new tables; existing data untouched). */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) = MigrationSql.V8_TO_V9.forEach(db::execSQL)
        }

        // taskyar_db at 87ec10f had the v3 task fields and four note fields.
        // Accept intermediate shapes additively. Room validates the final schema in the
        // upgrade transaction, so an unknown layout rolls back without clearing any rows.
        private val legacyAiTables = listOf(
            "CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`messageId` TEXT NOT NULL, `role` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, " +
                "`providerName` TEXT NOT NULL, `modelName` TEXT NOT NULL, `suggestedTaskJson` TEXT, `isTaskSaved` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `ai_user_memories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`memoryKey` TEXT NOT NULL, `titleFa` TEXT NOT NULL, `content` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )

        private fun legacyMigration(version: Int) = object : Migration(version, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val columns = db.query("PRAGMA table_info(daily_notes)").use { cursor ->
                    val name = cursor.getColumnIndexOrThrow("name")
                    buildSet { while (cursor.moveToNext()) add(cursor.getString(name)) }
                }
                check(columns.containsAll(listOf("id", "dateJalali", "content", "updatedAt")))
                for ((column, value) in mapOf("title" to "", "tags" to "", "tagColorHex" to "#3B82F6")) {
                    if (column !in columns) {
                        db.execSQL("ALTER TABLE daily_notes ADD COLUMN $column TEXT NOT NULL DEFAULT '$value'")
                    }
                }
                legacyAiTables.forEach(db::execSQL)
            }
        }

        val ALL_MIGRATIONS = arrayOf<Migration>(
            legacyMigration(1), legacyMigration(2),
            MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9
        )

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
