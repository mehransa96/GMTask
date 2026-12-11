package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Links one local row (by its sync id) to the matching item in a Google service on this device:
 * a Google Tasks task, or later a Google Calendar event. Links live outside [TaskEntity] on
 * purpose: they belong to the Google account connected on this device, not to the GMTask row,
 * so they never travel through Firebase sync or backups.
 *
 * [baseJson] is the snapshot of the synced fields as they were after the last successful sync;
 * it is the common ancestor of the three-way merge (see [com.example.googlesync.TaskFieldMerge]).
 */
@Entity(
    tableName = "google_links",
    primaryKeys = ["service", "localSyncId"],
    indices = [Index(value = ["service", "remoteId"], unique = true)]
)
data class GoogleLink(
    /** [SERVICE_TASKS] or [SERVICE_CALENDAR]. */
    val service: String,
    val localSyncId: String,
    /** The Google item id (task id or event id). */
    val remoteId: String,
    /** The task list id or the calendar id that holds the item. */
    val remoteParentId: String,
    val etag: String,
    /** Google's `updated` time of the item at the last sync (epoch millis). */
    val remoteUpdatedAt: Long,
    val baseJson: String
) {
    companion object {
        const val SERVICE_TASKS = "tasks"
        const val SERVICE_CALENDAR = "calendar"
    }
}

/** Small per-device key/value state of Google sync: cursors, sync tokens, list mappings. */
@Entity(tableName = "google_sync_state")
data class GoogleSyncState(
    @PrimaryKey val stateKey: String,
    val stateValue: String
)
