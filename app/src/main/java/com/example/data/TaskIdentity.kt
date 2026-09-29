package com.example.data

/** Rules for which parts of a stored task an update may not change. */
object TaskIdentity {
    /**
     * Returns [update] with the identity of [stored]: its sync id (the task's identity in the
     * cloud, in backups and in reminder scheduling) and its creation time.
     */
    fun keep(stored: TaskEntity, update: TaskEntity): TaskEntity =
        if (stored.syncId == update.syncId && stored.createdAt == update.createdAt) update
        else update.copy(syncId = stored.syncId, createdAt = stored.createdAt)
}
