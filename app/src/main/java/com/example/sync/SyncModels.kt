package com.example.sync

import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence

/**
 * Wire format of a synced task/note document, independent of Firestore types so it can be
 * unit tested. Firestore stores whole numbers as Long; everything is read defensively because
 * documents may have been written by older app versions.
 */
object SyncMapper {
    const val SCHEMA_VERSION = 1L

    const val FIELD_UPDATED_AT = "updatedAt"
    const val FIELD_SERVER_UPDATED_AT = "serverUpdatedAt"
    const val FIELD_DELETED = "deleted"
    const val FIELD_SYNC_ID = "syncId"

    fun taskToRemote(task: TaskEntity, parentSyncId: String?): Map<String, Any?> = mapOf(
        FIELD_SYNC_ID to task.syncId,
        "schemaVersion" to SCHEMA_VERSION,
        "title" to task.title,
        "description" to task.description,
        "category" to task.category,
        "categoryColor" to task.categoryColor,
        "priority" to task.priority.name,
        "dueDateJalali" to task.dueDateJalali,
        "dueTime" to task.dueTime,
        "isCompleted" to task.isCompleted,
        "completedTimestamp" to task.completedTimestamp,
        "hasAlarm" to task.hasAlarm,
        "recurrence" to task.recurrence.name,
        "recurrenceInterval" to task.recurrenceInterval.toLong(),
        "recurrenceDaysOfWeek" to task.recurrenceDaysOfWeek,
        "recurrenceEndDateJalali" to task.recurrenceEndDateJalali,
        "recurrenceCount" to task.recurrenceCount?.toLong(),
        "recurrenceCurrentIndex" to task.recurrenceCurrentIndex.toLong(),
        "parentSyncId" to parentSyncId,
        "tags" to task.tags,
        "createdAt" to task.createdAt,
        FIELD_UPDATED_AT to task.updatedAt,
        FIELD_DELETED to false
    )

    fun noteToRemote(note: NoteEntity): Map<String, Any?> = mapOf(
        FIELD_SYNC_ID to note.syncId,
        "schemaVersion" to SCHEMA_VERSION,
        "title" to note.title,
        "dateJalali" to note.dateJalali,
        "content" to note.content,
        "tags" to note.tags,
        "tagColorHex" to note.tagColorHex,
        "isPinned" to note.isPinned,
        FIELD_UPDATED_AT to note.updatedAt,
        FIELD_DELETED to false
    )

    fun tombstoneToRemote(syncId: String, deletedAt: Long): Map<String, Any?> = mapOf(
        FIELD_SYNC_ID to syncId,
        "schemaVersion" to SCHEMA_VERSION,
        FIELD_UPDATED_AT to deletedAt,
        FIELD_DELETED to true
    )

    /** A remote document reduced to what the merge needs. */
    data class RemoteHeader(val syncId: String, val updatedAt: Long, val deleted: Boolean)

    fun header(docId: String, data: Map<String, Any?>): RemoteHeader = RemoteHeader(
        syncId = (data[FIELD_SYNC_ID] as? String)?.takeIf { it.isNotBlank() } ?: docId,
        updatedAt = data.long(FIELD_UPDATED_AT) ?: 0L,
        deleted = data[FIELD_DELETED] as? Boolean ?: false
    )

    /**
     * Builds a local entity from a remote document. [localId] preserves the existing primary key,
     * [parentLocalId] is the already-resolved local id of the series root. Returns null if the
     * document lacks mandatory fields.
     */
    fun remoteToTask(docId: String, data: Map<String, Any?>, localId: Long, parentLocalId: Long?): TaskEntity? {
        val h = header(docId, data)
        val title = data["title"] as? String ?: return null
        val due = data["dueDateJalali"] as? String ?: return null
        return TaskEntity(
            id = localId,
            title = title,
            description = data["description"] as? String ?: "",
            category = data["category"] as? String ?: "عمومی",
            categoryColor = data["categoryColor"] as? String,
            priority = enumOr(data["priority"], TaskPriority.MEDIUM),
            dueDateJalali = due,
            dueTime = data["dueTime"] as? String,
            isCompleted = data["isCompleted"] as? Boolean ?: false,
            completedTimestamp = data.long("completedTimestamp"),
            hasAlarm = data["hasAlarm"] as? Boolean ?: false,
            recurrence = enumOr(data["recurrence"], TaskRecurrence.NONE),
            recurrenceInterval = (data.long("recurrenceInterval") ?: 1L).toInt().coerceAtLeast(1),
            recurrenceDaysOfWeek = data["recurrenceDaysOfWeek"] as? String,
            recurrenceEndDateJalali = data["recurrenceEndDateJalali"] as? String,
            recurrenceCount = data.long("recurrenceCount")?.toInt(),
            recurrenceCurrentIndex = (data.long("recurrenceCurrentIndex") ?: 1L).toInt(),
            parentRecurringTaskId = parentLocalId,
            // Absent in documents written by apps before tags existed.
            tags = data["tags"] as? String ?: "",
            createdAt = data.long("createdAt") ?: h.updatedAt,
            syncId = h.syncId,
            updatedAt = h.updatedAt,
            isDirty = false
        )
    }

    fun remoteToNote(docId: String, data: Map<String, Any?>, localId: Long): NoteEntity? {
        val h = header(docId, data)
        val date = data["dateJalali"] as? String ?: return null
        return NoteEntity(
            id = localId,
            title = data["title"] as? String ?: "",
            dateJalali = date,
            content = data["content"] as? String ?: "",
            tags = data["tags"] as? String ?: "",
            tagColorHex = data["tagColorHex"] as? String ?: "#3B82F6",
            isPinned = data["isPinned"] as? Boolean ?: false,
            updatedAt = h.updatedAt,
            syncId = h.syncId,
            isDirty = false
        )
    }

    /**
     * Deterministic digest of the user-visible content, used only to break exact updatedAt
     * ties: both devices compare the same two digests and so pick the same winner. Local ids,
     * sync bookkeeping and the parent link (a device-local id) are excluded.
     */
    fun fingerprint(task: TaskEntity): String = digest(
        listOf(
            task.title, task.description, task.category, task.categoryColor, task.priority.name,
            task.dueDateJalali, task.dueTime, task.isCompleted, task.completedTimestamp, task.hasAlarm,
            task.recurrence.name, task.recurrenceInterval, task.recurrenceDaysOfWeek,
            task.recurrenceEndDateJalali, task.recurrenceCount, task.recurrenceCurrentIndex, task.createdAt
        ) + listOfNotNull(task.tags.takeIf { it.isNotBlank() }) // untagged tasks keep their old digest
    )

    fun fingerprint(note: NoteEntity): String =
        // Unpinned notes keep their old digest.
        digest(listOf(note.title, note.dateJalali, note.content, note.tags, note.tagColorHex) + listOfNotNull(true.takeIf { note.isPinned }))

    private fun digest(fields: List<Any?>): String {
        // Length-prefixed so ("ab","c") and ("a","bc") cannot collide.
        val canonical = fields.joinToString("") { v -> (v?.toString() ?: "\u0000").let { "${it.length}:$it|" } }
        return java.security.MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun Map<String, Any?>.long(key: String): Long? = (this[key] as? Number)?.toLong()

    private inline fun <reified E : Enum<E>> enumOr(value: Any?, default: E): E =
        (value as? String)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
}

/** What to do with one incoming remote document. */
enum class MergeDecision { APPLY_REMOTE, DELETE_LOCAL, KEEP_LOCAL, IGNORE }

/**
 * Last-write-wins on the client-side [TaskEntity.updatedAt] timestamp, with tombstones.
 *
 * Ties between two live versions are broken by content fingerprint (the larger wins), so two
 * devices that saved different content in the same millisecond converge on the same version
 * instead of each keeping its own forever; an identical fingerprint is our own echo. At a tie
 * a deletion wins over an edit, on both sides. A local edit made after a remote deletion wins
 * and resurrects the item; a remote deletion newer than the local edit removes it. LWW depends
 * on device clocks being roughly right; this is an accepted trade-off for a single-user,
 * multi-device app (see docs/ARCHITECTURE_DECISIONS.md, ADR-005).
 */
object SyncConflictResolver {
    fun decide(
        localUpdatedAt: Long?,
        localTombstoneDeletedAt: Long?,
        remote: SyncMapper.RemoteHeader,
        localFingerprint: String? = null,
        remoteFingerprint: String? = null
    ): MergeDecision {
        if (localUpdatedAt == null) {
            if (remote.deleted) return MergeDecision.IGNORE
            if (localTombstoneDeletedAt != null && localTombstoneDeletedAt >= remote.updatedAt) {
                return MergeDecision.IGNORE
            }
            return MergeDecision.APPLY_REMOTE
        }
        if (remote.deleted) {
            return if (remote.updatedAt >= localUpdatedAt) MergeDecision.DELETE_LOCAL else MergeDecision.KEEP_LOCAL
        }
        return when {
            remote.updatedAt > localUpdatedAt -> MergeDecision.APPLY_REMOTE
            remote.updatedAt < localUpdatedAt -> MergeDecision.KEEP_LOCAL
            localFingerprint != null && remoteFingerprint != null && remoteFingerprint > localFingerprint ->
                MergeDecision.APPLY_REMOTE
            else -> MergeDecision.KEEP_LOCAL
        }
    }
}

/**
 * Size limits of cloud sync. Notes and descriptions have no length limit on the device; Firestore
 * stores at most 1 MiB per document and 10 MiB per write request, so long items are sent in
 * smaller batches and an item too large for one document stays on this device only.
 */
object SyncLimits {
    /** Largest document sent (Firestore's limit is 1,048,576 bytes; room left for field names). */
    const val MAX_DOC_BYTES = 1_000_000

    /** Largest write request (Firestore's limit is 10 MiB). */
    const val MAX_BATCH_BYTES = 8_000_000

    /** Approximate stored size of a note: its text in UTF-8 plus the fixed fields. */
    fun noteBytes(note: NoteEntity): Int =
        utf8(note.title) + utf8(note.content) + utf8(note.tags) + utf8(note.dateJalali) + FIXED_FIELDS_BYTES

    fun taskBytes(task: TaskEntity): Int =
        utf8(task.title) + utf8(task.description) + utf8(task.tags) + utf8(task.category) + FIXED_FIELDS_BYTES

    fun fitsInCloud(note: NoteEntity): Boolean = noteBytes(note) <= MAX_DOC_BYTES

    /**
     * Splits [items] into write batches of at most [maxCount] items and [maxBytes] bytes, leaving
     * out items larger than [maxDocBytes] (they cannot be stored as one document).
     */
    fun <T> batches(
        items: List<T>,
        sizeOf: (T) -> Int,
        maxCount: Int,
        maxBytes: Int = MAX_BATCH_BYTES,
        maxDocBytes: Int = MAX_DOC_BYTES
    ): List<List<T>> {
        val result = ArrayList<List<T>>()
        var current = ArrayList<T>()
        var bytes = 0
        for (item in items) {
            val size = sizeOf(item)
            if (size > maxDocBytes) continue
            if (current.isNotEmpty() && (current.size >= maxCount || bytes + size > maxBytes)) {
                result += current
                current = ArrayList()
                bytes = 0
            }
            current += item
            bytes += size
        }
        if (current.isNotEmpty()) result += current
        return result
    }

    private fun utf8(s: String?): Int {
        if (s == null) return 0
        var n = 0
        var i = 0
        while (i < s.length) {
            val c = s[i]
            n += when {
                c.code < 0x80 -> 1
                c.code < 0x800 -> 2
                Character.isHighSurrogate(c) && i + 1 < s.length -> { i++; 4 }
                else -> 3
            }
            i++
        }
        return n
    }

    private const val FIXED_FIELDS_BYTES = 1_024
}
