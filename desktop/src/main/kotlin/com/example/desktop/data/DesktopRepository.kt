package com.example.desktop.data

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.example.data.TaskIdentity
import com.example.data.TaskRecurrence
import com.example.util.RecurringTaskHelper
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

    // ---------------------------------------------------------------------------------------------
    // Notes
    // ---------------------------------------------------------------------------------------------

    fun saveNote(note: NoteEntity): Long {
        val id = store.transaction {
            val stamped = note.copy(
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

    fun deleteNote(note: NoteEntity) {
        store.transaction {
            deleteNoteRow(note.id)
            addTombstone(SyncTombstone(note.syncId, SyncTombstone.TYPE_NOTE, clock()))
        }
        changed()
    }
}
