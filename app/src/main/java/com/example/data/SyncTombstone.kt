package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Records a local deletion so it can be propagated to the cloud even if the device was offline
 * when the user deleted the item. Rows are removed once the deletion has been uploaded.
 */
@Entity(tableName = "sync_tombstones")
data class SyncTombstone(
    @PrimaryKey
    val syncId: String,
    val entityType: String,
    val deletedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_TASK = "task"
        const val TYPE_NOTE = "note"
    }
}
