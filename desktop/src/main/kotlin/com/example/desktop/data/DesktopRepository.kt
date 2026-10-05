package com.example.desktop.data

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.example.data.TaskIdentity
import com.example.data.TaskRecurrence
import com.example.util.RecurringTaskHelper
import com.example.util.TaskBackupManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The desktop app's single write path, with the same rules as the Android TaskRepository:
 * every write stamps `updatedAt = max(clock, previous + 1)` and marks the row dirty for sync,
 * updates keep the stored identity (sync id, creation time), deletions leave tombstones, and
 * completing an occurrence of a recurring series creates the next one at most once per date.
 *
 * The UI observes [tasks] and [notes]; they are reloaded from the store after each write.
 */
class DesktopRepository(
    private val store: DesktopStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val today: () -> JalaliDate = { JalaliCalendar.now() }
) {
    private val _tasks = MutableStateFlow(store.allTasks())
    val tasks: StateFlow<List<TaskEntity>> = _tasks.asStateFlow()

    private val _notes = MutableStateFlow(store.allNotes())
    val notes: StateFlow<List<NoteEntity>> = _notes.asStateFlow()

    /** Called after local writes, e.g. to schedule an upload. */
    var onLocalChange: () -> Unit = {}

    fun reload() {
        _tasks.value = store.allTasks()
        _notes.value = store.allNotes()
    }

    private fun stamp(task: TaskEntity) = task.copy(
        syncId = task.syncId.ifBlank { TaskEntity.newSyncId() },
        updatedAt = maxOf(clock(), task.updatedAt + 1),
        isDirty = true
    )

    private fun changed() {
        reload()
        onLocalChange()
    }

    // ---------------------------------------------------------------------------------------------
    // Tasks
    // ---------------------------------------------------------------------------------------------

    /** Inserts a new task (id 0) or updates an existing one. Returns the row id. */
    fun saveTask(task: TaskEntity): Long {
        val id = store.transaction {
            if (task.id == 0L) {
                val stamped = stamp(task)
                removeTombstone(stamped.syncId) // re-adding a deleted item cancels its deletion
                upsertTask(stamped)
            } else {
                val stored = taskById(task.id)
                upsertTask(stamp(if (stored != null) TaskIdentity.keep(stored, task) else task))
            }
        }
        changed()
        return id
    }

    /**
     * Applies an editor's changes to the task as it is stored now. The editor was opened on an
     * earlier snapshot; applying its fields to the current row keeps whatever changed meanwhile
     * outside the editor (completion ticked in the list, fields the editor does not show), where
     * saving the snapshot would silently undo it. A task deleted meanwhile is re-created.
     */
    fun saveEdits(snapshot: TaskEntity, edit: (TaskEntity) -> TaskEntity): Long {
        if (snapshot.id == 0L) return saveTask(edit(snapshot))
        val id = store.transaction {
            val current = taskById(snapshot.id) ?: taskBySyncId(snapshot.syncId)
            if (current != null) upsertTask(stamp(edit(current)))
            else {
                val restored = stamp(edit(snapshot).copy(id = 0L))
                removeTombstone(restored.syncId)
                upsertTask(restored)
            }
        }
        changed()
        return id
    }

    /** Returns the next occurrence created by completing a recurring task, if any. */
    fun setCompleted(task: TaskEntity, completed: Boolean): TaskEntity? {
        val next = store.transaction {
            val stored = taskById(task.id) ?: return@transaction null
            val updated = stamp(stored.copy(isCompleted = completed, completedTimestamp = if (completed) clock() else null))
            upsertTask(updated)
            if (completed) createNextOccurrence(updated) else null
        }
        changed()
        return next
    }

    private fun DesktopStore.createNextOccurrence(completed: TaskEntity): TaskEntity? {
        if (completed.recurrence == TaskRecurrence.NONE) return null
        val rootId = completed.parentRecurringTaskId ?: completed.id
        val root = if (rootId == completed.id) completed else taskById(rootId)
        val next = RecurringTaskHelper.createNextOccurrence(
            task = completed,
            today = today(),
            anchorDayOfMonth = JalaliDate.parse(root?.dueDateJalali)?.day,
            nowMillis = clock()
        ) ?: return null
        if (occurrenceOn(rootId, next.dueDateJalali) != null) return null
        val id = upsertTask(next.copy(id = 0L))
        return next.copy(id = id)
    }

    fun deleteTasks(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        store.transaction {
            for (t in tasks) {
                deleteTaskRow(t.id)
                addTombstone(SyncTombstone(t.syncId, SyncTombstone.TYPE_TASK, clock()))
            }
        }
        changed()
    }

    fun deleteTask(task: TaskEntity) = deleteTasks(listOf(task))

    /** Moves tasks to [dateJalali], changing only the date of each row as stored now. */
    fun rescheduleTasks(tasks: List<TaskEntity>, dateJalali: String) {
        if (tasks.isEmpty()) return
        store.transaction {
            for (t in tasks) {
                val current = taskById(t.id) ?: continue
                if (current.dueDateJalali != dateJalali) upsertTask(stamp(current.copy(dueDateJalali = dateJalali)))
            }
        }
        changed()
    }

    /**
     * Undo of [deleteTasks]: puts the rows back under their sync ids (new local ids) and drops
     * their tombstones, so no other device deletes them. A recurring occurrence is re-linked to its
     * series when the series is still here.
     */
    fun restoreTasks(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        store.transaction {
            for (t in tasks) {
                if (taskBySyncId(t.syncId) != null) continue
                removeTombstone(t.syncId)
                val parent = t.parentRecurringTaskId?.takeIf { taskById(it) != null }
                upsertTask(stamp(t.copy(id = 0L, parentRecurringTaskId = parent)))
            }
        }
        changed()
    }

    // ---------------------------------------------------------------------------------------------
    // Notes
    // ---------------------------------------------------------------------------------------------

    fun saveNote(note: NoteEntity): Long {
        val id = store.transaction {
            val stamped = com.example.util.NoteTools.withinLimit(note).copy(
                syncId = note.syncId.ifBlank { java.util.UUID.randomUUID().toString() },
                updatedAt = maxOf(clock(), note.updatedAt + 1),
                isDirty = true
            )
            if (note.id == 0L) removeTombstone(stamped.syncId)
            upsertNote(stamped)
        }
        changed()
        return id
    }

    /** Applies a note editor's changes to the note as stored now (see [saveEdits]). */
    fun saveNoteEdits(snapshot: NoteEntity, edit: (NoteEntity) -> NoteEntity): Long {
        if (snapshot.id == 0L) return saveNote(edit(snapshot))
        val current = store.noteBySyncId(snapshot.syncId)
        return saveNote(if (current != null) edit(current) else edit(snapshot).copy(id = 0L))
    }

    /** Undo of [deleteNote]. */
    fun restoreNote(note: NoteEntity) {
        if (store.noteBySyncId(note.syncId) != null) return
        saveNote(note.copy(id = 0L))
    }

    fun deleteNote(note: NoteEntity) {
        store.transaction {
            deleteNoteRow(note.id)
            addTombstone(SyncTombstone(note.syncId, SyncTombstone.TYPE_NOTE, clock()))
        }
        changed()
    }

    // ---------------------------------------------------------------------------------------------
    // Backup (same JSON format as the Android app, so backups move between phone and PC)
    // ---------------------------------------------------------------------------------------------

    fun exportBackup(): String = TaskBackupManager.exportTasksToJson(store.allTasks(), clock(), store.allNotes())

    data class ImportResult(val tasks: Int, val notes: Int)

    /**
     * Imports a backup with the Android app's rules: an item whose sync id already exists is
     * updated instead of duplicated, recurring series are re-linked to the new local ids, and
     * [replaceExisting] first deletes everything else (with tombstones, so the deletion also
     * reaches other devices). Throws [IllegalArgumentException] for a file that is not a backup.
     */
    fun importBackup(json: String, replaceExisting: Boolean): ImportResult {
        val backup = TaskBackupManager.parseBackup(json)
        require(backup.tasks.isNotEmpty() || backup.notes.isNotEmpty()) { "فایل پشتیبان هیچ وظیفه یا یادداشتی ندارد." }
        val result = store.transaction {
            if (replaceExisting) {
                val keepTasks = backup.tasks.mapTo(HashSet()) { it.syncId }
                for (t in allTasks()) {
                    deleteTaskRow(t.id)
                    if (t.syncId !in keepTasks) addTombstone(SyncTombstone(t.syncId, SyncTombstone.TYPE_TASK, clock()))
                }
                if (backup.hasNotesSection) {
                    val keepNotes = backup.notes.mapTo(HashSet()) { it.syncId }
                    for (n in allNotes()) {
                        deleteNoteRow(n.id)
                        if (n.syncId !in keepNotes) addTombstone(SyncTombstone(n.syncId, SyncTombstone.TYPE_NOTE, clock()))
                    }
                }
            }
            val idMap = HashMap<Long, Long>()
            // Roots first so children can be linked to their parent's new id.
            for (task in backup.tasks.sortedBy { it.parentRecurringTaskId != null }) {
                val existing = task.syncId.takeIf { it.isNotBlank() }?.let { taskBySyncId(it) }
                val row = stamp(task.copy(id = existing?.id ?: 0L, parentRecurringTaskId = task.parentRecurringTaskId?.let { idMap[it] }))
                val newId = upsertTask(row)
                removeTombstone(row.syncId)
                if (task.id != 0L) idMap[task.id] = newId
            }
            for (note in backup.notes) {
                val existing = note.syncId.takeIf { it.isNotBlank() }?.let { noteBySyncId(it) }
                val row = note.copy(
                    id = existing?.id ?: 0L,
                    syncId = note.syncId.ifBlank { java.util.UUID.randomUUID().toString() },
                    updatedAt = maxOf(clock(), note.updatedAt + 1),
                    isDirty = true
                )
                upsertNote(row)
                removeTombstone(row.syncId)
            }
            ImportResult(backup.tasks.size, backup.notes.size)
        }
        changed()
        return result
    }
}
