package com.example.data

import androidx.room.withTransaction

/**
 * Removes the signed-in account's data from this device on sign-out, for shared or handed-over
 * phones. The cloud copy is not touched: rows are deleted directly (the repository's delete
 * path would record sync tombstones and delete them remotely on the next sign-in), and the
 * sync bookkeeping is reset so the next account starts from a clean full pull.
 *
 * Settings such as theme, lock and AI provider keys stay; they belong to the device, not the
 * account.
 */
class LocalAccountDataCleaner(
    private val db: AppDatabase,
    private val preferences: UserPreferencesRepository,
    private val sync: AccountSyncControl,
    private val cancelReminders: (List<TaskEntity>) -> Unit,
    private val onDataCleared: () -> Unit
) {
    /** Local edits and deletions that have not reached the cloud yet and would be lost. */
    suspend fun unsyncedChangeCount(): Int =
        db.taskDao().countDirty() + db.noteDao().countDirty() + db.syncTombstoneDao().count()

    suspend fun clear() {
        sync.withSyncLock {
            cancelReminders(db.taskDao().getAllTasksSync())
            db.withTransaction {
                db.taskDao().deleteAllTasks()
                db.noteDao().deleteAllNotes()
                db.syncTombstoneDao().deleteAll()
                // Links to Google items point at the rows just deleted; kept, they would read as
                // "deleted in GMTask" and delete the user's Google tasks on the next sync.
                db.googleSyncDao().clearLinks()
                db.googleSyncDao().clearState()
                db.aiChatDao().clearAllMessages()
                db.aiMemoryDao().clearAllMemories()
            }
            sync.forgetAccount()
        }
        preferences.clearVoiceCommands()
        onDataCleared()
    }
}

/** The parts of the sync engine the cleaner needs (implemented by FirebaseSyncManager). */
interface AccountSyncControl {
    /** Runs [block] while no sync round can read or write the local database. */
    suspend fun <T> withSyncLock(block: suspend () -> T): T

    /** Forgets the synced account so the next sign-in starts with a full pull. */
    suspend fun forgetAccount()
}
