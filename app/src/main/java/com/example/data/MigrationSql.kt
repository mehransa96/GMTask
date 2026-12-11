package com.example.data

/**
 * The SQL of every Room migration, kept free of Android types so the whole chain can be run on a
 * real SQLite engine in JVM tests (see MigrationChainTest). [AppDatabase] executes exactly these
 * statements.
 */
object MigrationSql {
    val V3_TO_V4 = listOf(
        "ALTER TABLE tasks ADD COLUMN categoryColor TEXT DEFAULT NULL"
    )

    val V4_TO_V5 = listOf(
        "ALTER TABLE tasks ADD COLUMN recurrenceInterval INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE tasks ADD COLUMN recurrenceDaysOfWeek TEXT DEFAULT NULL",
        "ALTER TABLE tasks ADD COLUMN recurrenceEndDateJalali TEXT DEFAULT NULL",
        "ALTER TABLE tasks ADD COLUMN recurrenceCount INTEGER DEFAULT NULL",
        "ALTER TABLE tasks ADD COLUMN recurrenceCurrentIndex INTEGER NOT NULL DEFAULT 1"
    )

    /** v6 part 1: sync columns (backfilled row by row before the indexes are created). */
    val V5_TO_V6_COLUMNS = listOf(
        "ALTER TABLE tasks ADD COLUMN syncId TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE tasks ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE daily_notes ADD COLUMN syncId TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE daily_notes ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 1"
    )

    val V6_TO_V7 = listOf(
        "ALTER TABLE tasks ADD COLUMN tags TEXT NOT NULL DEFAULT ''"
    )

    /** v8: notes can be pinned (additive; existing notes are not pinned). */
    val V7_TO_V8 = listOf(
        "ALTER TABLE daily_notes ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0"
    )

    /** v9: Google sync links and per-device state (see GoogleLink). */
    val V8_TO_V9 = listOf(
        "CREATE TABLE IF NOT EXISTS `google_links` (`service` TEXT NOT NULL, `localSyncId` TEXT NOT NULL, " +
            "`remoteId` TEXT NOT NULL, `remoteParentId` TEXT NOT NULL, `etag` TEXT NOT NULL, " +
            "`remoteUpdatedAt` INTEGER NOT NULL, `baseJson` TEXT NOT NULL, PRIMARY KEY(`service`, `localSyncId`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_google_links_service_remoteId` ON `google_links` (`service`, `remoteId`)",
        "CREATE TABLE IF NOT EXISTS `google_sync_state` (`stateKey` TEXT NOT NULL, `stateValue` TEXT NOT NULL, " +
            "PRIMARY KEY(`stateKey`))"
    )

    const val V5_TO_V6_SELECT_TASKS = "SELECT id, title, dueDateJalali, createdAt, completedTimestamp FROM tasks"
    const val V5_TO_V6_SELECT_NOTES = "SELECT id, dateJalali, content FROM daily_notes"

    /** v6 part 2: indexes (the unique ones need the backfilled ids) and the tombstone table. */
    val V5_TO_V6_INDEXES = listOf(
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_tasks_syncId` ON `tasks` (`syncId`)",
        "CREATE INDEX IF NOT EXISTS `index_tasks_dueDateJalali` ON `tasks` (`dueDateJalali`)",
        "CREATE INDEX IF NOT EXISTS `index_tasks_parentRecurringTaskId` ON `tasks` (`parentRecurringTaskId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_notes_syncId` ON `daily_notes` (`syncId`)",
        "CREATE INDEX IF NOT EXISTS `index_daily_notes_dateJalali` ON `daily_notes` (`dateJalali`)",
        "CREATE TABLE IF NOT EXISTS `sync_tombstones` (`syncId` TEXT NOT NULL, " +
            "`entityType` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`syncId`))"
    )

    /** Backfill for one legacy task row: deterministic sync id and a change time. */
    fun taskBackfill(id: Long, title: String?, due: String?, createdAt: Long, completedAt: Long?): Pair<String, Long> =
        LegacySyncIds.forTask(id, title.orEmpty(), due.orEmpty()) to maxOf(createdAt, completedAt ?: 0L)

    fun noteBackfill(id: Long, date: String?, content: String?): String =
        LegacySyncIds.forNote(id, date.orEmpty(), content.orEmpty())
}
