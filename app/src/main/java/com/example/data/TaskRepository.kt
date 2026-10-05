package com.example.data

import androidx.room.withTransaction
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.util.RecurringTaskHelper
import kotlinx.coroutines.flow.Flow

/**
 * Side effects that must follow every local change: reminders, cloud sync and widgets.
 * Kept behind an interface so the repository stays testable without Android services.
 */
interface TaskChangeEffects {
    fun onTasksSaved(tasks: List<TaskEntity>) {}
    fun onTasksDeleted(tasks: List<TaskEntity>) {}
    fun onDataChanged() {}

    object None : TaskChangeEffects
}

/**
 * The single write path for tasks and notes.
 *
 * Every mutation:
 *  1. stamps [TaskEntity.updatedAt] / marks the row dirty so the sync engine uploads it,
 *  2. records a [SyncTombstone] in the same transaction when something is deleted, so the
 *     deletion reaches other devices even if this one is offline right now,
 *  3. notifies [TaskChangeEffects] (reminders, sync scheduling, widgets).
 *
 * ViewModels must not call DAOs directly for writes; doing so would silently skip sync.
 */
class TaskRepository(
    private val db: AppDatabase,
    private val effects: TaskChangeEffects = TaskChangeEffects.None,
    private val clock: () -> Long = System::currentTimeMillis,
    private val today: () -> JalaliDate = JalaliCalendar::now
) {
    private val taskDao = db.taskDao()
    private val noteDao = db.noteDao()
    private val tombstoneDao = db.syncTombstoneDao()

    // ---------------------------------------------------------------------------------------------
    // Reads
    // ---------------------------------------------------------------------------------------------

    fun getAllTasks(): Flow<List<TaskEntity>> = taskDao.getAllTasks()

    fun getAllTasksOrderedByDate(): Flow<List<TaskEntity>> = taskDao.getAllTasksOrderedByDate()

    fun getAllTasksSortedByDate(): Flow<List<TaskEntity>> = taskDao.getAllTasksOrderedByDate()

    fun getTasksPaged(limit: Int, offset: Int): Flow<List<TaskEntity>> = taskDao.getTasksPaged(limit, offset)

    fun getTasksByDate(date: String): Flow<List<TaskEntity>> = taskDao.getTasksByDate(date)

    fun getTasksByCategory(category: String): Flow<List<TaskEntity>> = taskDao.getTasksByCategory(category)

    fun getTasksByDateAndCategory(date: String, category: String): Flow<List<TaskEntity>> =
        taskDao.getTasksByDateAndCategory(date, category)

    fun getAllCategories(): Flow<List<String>> = taskDao.getAllCategories()

    fun getHighPriorityTasksForDate(date: String): Flow<List<TaskEntity>> =
        taskDao.getHighPriorityTasksForDate(date)

    fun getAllRecurringTasks(): Flow<List<TaskEntity>> = taskDao.getAllRecurringTasks()

    fun getRecurringSeries(parentTaskId: Long): Flow<List<TaskEntity>> = taskDao.getRecurringSeries(parentTaskId)

    suspend fun getTaskById(id: Long): TaskEntity? = taskDao.getTaskById(id)

    suspend fun getAllTasksSync(): List<TaskEntity> = taskDao.getAllTasksSync()

    suspend fun getAllRecurringTasksSync(): List<TaskEntity> = taskDao.getAllRecurringTasksSync()

    suspend fun getRecurringSeriesSync(parentTaskId: Long): List<TaskEntity> =
        taskDao.getRecurringSeriesSync(parentTaskId)

    // ---------------------------------------------------------------------------------------------
    // Task writes
    // ---------------------------------------------------------------------------------------------

    private fun stamp(task: TaskEntity): TaskEntity = task.copy(
        syncId = task.syncId.ifBlank { TaskEntity.newSyncId() },
        updatedAt = maxOf(clock(), task.updatedAt + 1),
        isDirty = true
    )

    suspend fun insertTask(task: TaskEntity): Long {
        val stamped = stamp(task.copy(id = 0L))
        val id = db.withTransaction {
            // Re-inserting a deleted item (e.g. "undo") must cancel its pending deletion.
            tombstoneDao.delete(stamped.syncId)
            taskDao.insertTask(stamped)
        }
        afterSave(listOf(stamped.copy(id = id)))
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        val stamped = stamp(withStoredIdentity(task))
        taskDao.updateTask(stamped)
        afterSave(listOf(stamped))
    }

    suspend fun updateTasks(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        val stamped = tasks.map { stamp(withStoredIdentity(it)) }
        taskDao.updateTasks(stamped)
        afterSave(stamped)
    }

    /**
     * An update may change a task's content but never its identity. A caller that rebuilt the
     * entity from scratch (as the edit dialog once did) would otherwise swap in a new sync id:
     * the cloud document under the old id is never deleted and syncs back as a duplicate, and
     * the reminder keyed by the old id is never cancelled.
     */
    private suspend fun withStoredIdentity(task: TaskEntity): TaskEntity {
        val stored = taskDao.getTaskById(task.id) ?: return task
        return TaskIdentity.keep(stored, task)
    }

    /**
     * Moves tasks to [dateJalali], changing only the date of each row as stored now (a sync or a
     * tick since the list was drawn is kept). Reminders follow through [afterSave].
     */
    suspend fun rescheduleTasks(tasks: List<TaskEntity>, dateJalali: String) {
        val moved = tasks.mapNotNull { taskDao.getTaskById(it.id) }
            .filter { it.dueDateJalali != dateJalali }
            .map { stamp(it.copy(dueDateJalali = dateJalali)) }
        if (moved.isEmpty()) return
        taskDao.updateTasks(moved)
        afterSave(moved)
    }

    /** Changes one task as it is stored now (a subtask tick), keeping edits made meanwhile. */
    suspend fun editTask(task: TaskEntity, change: (TaskEntity) -> TaskEntity) {
        val current = taskDao.getTaskById(task.id) ?: return
        val updated = stamp(change(current))
        taskDao.updateTask(updated)
        afterSave(listOf(updated))
    }

    /** Inserts new tasks (id == 0) and updates existing ones. Returns the row id. */
    suspend fun saveTask(task: TaskEntity): Long =
        if (task.id == 0L) insertTask(task) else task.id.also { updateTask(task) }

    /**
     * Marks [task] complete/incomplete. Completing an occurrence of a recurring series creates
     * the next occurrence atomically (at most once per date). Returns the new occurrence, if any.
     */
    suspend fun setTaskCompleted(task: TaskEntity, completed: Boolean): TaskEntity? {
        val updated = stamp(
            task.copy(
                isCompleted = completed,
                completedTimestamp = if (completed) clock() else null
            )
        )
        val next = db.withTransaction {
            taskDao.updateTask(updated)
            if (completed) createNextOccurrenceIfNeeded(updated) else null
        }
        afterSave(listOfNotNull(updated, next))
        return next
    }

    suspend fun setTasksCompleted(tasks: List<TaskEntity>, completed: Boolean): List<TaskEntity> {
        if (tasks.isEmpty()) return emptyList()
        val now = clock()
        val updated = tasks.map {
            stamp(it.copy(isCompleted = completed, completedTimestamp = if (completed) now else null))
        }
        val created = db.withTransaction {
            taskDao.updateTasks(updated)
            if (completed) updated.mapNotNull { createNextOccurrenceIfNeeded(it) } else emptyList()
        }
        afterSave(updated + created)
        return created
    }

    private suspend fun createNextOccurrenceIfNeeded(completed: TaskEntity): TaskEntity? {
        if (completed.recurrence == TaskRecurrence.NONE) return null
        val rootId = completed.parentRecurringTaskId ?: completed.id
        val root = if (rootId == completed.id) completed else taskDao.getTaskById(rootId)
        val anchorDay = JalaliDate.parse(root?.dueDateJalali)?.day
        val next = RecurringTaskHelper.createNextOccurrence(
            task = completed,
            today = today(),
            anchorDayOfMonth = anchorDay,
            nowMillis = clock()
        ) ?: return null
        if (taskDao.findOccurrenceByDate(rootId, next.dueDateJalali) != null) return null
        val id = taskDao.insertTask(next)
        return next.copy(id = id)
    }

    suspend fun deleteTask(task: TaskEntity) = deleteTasks(listOf(task))

    suspend fun deleteTasks(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        db.withTransaction {
            taskDao.deleteTasks(tasks)
            tombstoneDao.insertAll(tasks.map { SyncTombstone(it.syncId, SyncTombstone.TYPE_TASK, clock()) })
        }
        afterDelete(tasks)
    }

    suspend fun deleteTaskById(id: Long) {
        taskDao.getTaskById(id)?.let { deleteTask(it) }
    }

    suspend fun deleteRecurringSeries(parentTaskId: Long) {
        deleteTasks(taskDao.getRecurringSeriesSync(parentTaskId))
    }

    suspend fun deleteCompletedTasks(): Int {
        val completed = taskDao.getCompletedTasks()
        deleteTasks(completed)
        return completed.size
    }

    suspend fun deleteAllTasks() {
        deleteTasks(taskDao.getAllTasksSync())
    }

    /**
     * Imports tasks from a backup. Items whose [TaskEntity.syncId] already exists are updated
     * instead of duplicated, local ids are re-assigned, and recurring-series parent links are
     * remapped to the new ids. Returns the number of imported tasks.
     */
    suspend fun importTasks(tasks: List<TaskEntity>, replaceExisting: Boolean): Int {
        if (tasks.isEmpty()) return 0
        val deleted = if (replaceExisting) taskDao.getAllTasksSync() else emptyList()
        val saved = mutableListOf<TaskEntity>()
        db.withTransaction {
            if (replaceExisting) {
                taskDao.deleteAllTasks()
                tombstoneDao.insertAll(deleted.map { SyncTombstone(it.syncId, SyncTombstone.TYPE_TASK, clock()) })
            }
            val idMap = HashMap<Long, Long>()
            // Roots first so children can be linked to their parent's new id.
            for (task in tasks.sortedBy { it.parentRecurringTaskId != null }) {
                val existing = task.syncId.takeIf { it.isNotBlank() }?.let { taskDao.getTaskBySyncId(it) }
                val parent = task.parentRecurringTaskId?.let { idMap[it] }
                val row = stamp(task.copy(id = existing?.id ?: 0L, parentRecurringTaskId = parent))
                val newId = if (existing != null) {
                    taskDao.updateTask(row); existing.id
                } else {
                    taskDao.insertTask(row)
                }
                tombstoneDao.delete(row.syncId)
                if (task.id != 0L) idMap[task.id] = newId
                saved += row.copy(id = newId)
            }
        }
        if (deleted.isNotEmpty()) afterDelete(deleted.filter { d -> saved.none { it.syncId == d.syncId } })
        afterSave(saved)
        return saved.size
    }

    private fun afterSave(tasks: List<TaskEntity>) {
        effects.onTasksSaved(tasks)
        effects.onDataChanged()
    }

    private fun afterDelete(tasks: List<TaskEntity>) {
        effects.onTasksDeleted(tasks)
        effects.onDataChanged()
    }

    // ---------------------------------------------------------------------------------------------
    // Notes
    // ---------------------------------------------------------------------------------------------

    fun getAllNotes(): Flow<List<NoteEntity>> = noteDao.getAllNotes()

    fun getNoteByDate(date: String): Flow<NoteEntity?> = noteDao.getNoteByDate(date)

    suspend fun getAllNotesSync(): List<NoteEntity> = noteDao.getAllNotesSync()

    suspend fun saveNote(note: NoteEntity): Long {
        val stamped = com.example.util.NoteTools.withinLimit(note).copy(
            syncId = note.syncId.ifBlank { java.util.UUID.randomUUID().toString() },
            updatedAt = maxOf(clock(), note.updatedAt + 1),
            isDirty = true
        )
        val id = noteDao.insertOrUpdateNote(stamped)
        effects.onDataChanged()
        return id
    }

    /**
     * Creates or updates the single "daily note" for [date]. A blank [content] deletes it.
     * Previously every save inserted a new row, silently accumulating duplicates.
     */
    suspend fun saveDailyNote(date: String, content: String) {
        val existing = noteDao.getNoteByDateSync(date)
        when {
            content.isBlank() && existing != null -> deleteNote(existing)
            content.isBlank() -> Unit
            existing != null -> saveNote(existing.copy(content = content))
            else -> saveNote(NoteEntity(dateJalali = date, content = content))
        }
    }

    /**
     * Imports notes from a backup: a note whose sync id already exists is updated, others are
     * inserted. [replaceExisting] first deletes every local note (with tombstones, so the
     * deletion reaches other devices), mirroring [importTasks]. Returns the number imported.
     */
    suspend fun importNotes(notes: List<NoteEntity>, replaceExisting: Boolean): Int {
        if (notes.isEmpty() && !replaceExisting) return 0
        val keep = notes.mapTo(HashSet()) { it.syncId }
        db.withTransaction {
            if (replaceExisting) {
                val removed = noteDao.getAllNotesSync().filter { it.syncId !in keep }
                removed.forEach { noteDao.deleteNote(it) }
                tombstoneDao.insertAll(removed.map { SyncTombstone(it.syncId, SyncTombstone.TYPE_NOTE, clock()) })
            }
            for (note in notes) {
                val existing = note.syncId.takeIf { it.isNotBlank() }?.let { noteDao.getNoteBySyncId(it) }
                noteDao.insertOrUpdateNote(
                    com.example.util.NoteTools.withinLimit(note).copy(
                        id = existing?.id ?: 0L,
                        updatedAt = maxOf(clock(), note.updatedAt + 1),
                        isDirty = true
                    )
                )
                tombstoneDao.delete(note.syncId)
            }
        }
        effects.onDataChanged()
        return notes.size
    }

    /**
     * Changes one note as it is stored now (pin, checklist tick), so a sync or an edit since the
     * list was drawn is not overwritten by the list's snapshot.
     */
    suspend fun editNote(note: NoteEntity, change: (NoteEntity) -> NoteEntity) {
        val current = noteDao.getNoteBySyncId(note.syncId) ?: return
        saveNote(change(current))
    }

    /** Undo of [deleteNote]: the note comes back under its sync id and its tombstone is dropped. */
    suspend fun restoreNote(note: NoteEntity) {
        db.withTransaction {
            if (noteDao.getNoteBySyncId(note.syncId) != null) return@withTransaction
            tombstoneDao.delete(note.syncId)
            noteDao.insertOrUpdateNote(note.copy(id = 0L, updatedAt = maxOf(clock(), note.updatedAt + 1), isDirty = true))
        }
        effects.onDataChanged()
    }

    suspend fun deleteNote(note: NoteEntity) {
        db.withTransaction {
            noteDao.deleteNote(note)
            tombstoneDao.insert(SyncTombstone(note.syncId, SyncTombstone.TYPE_NOTE, clock()))
        }
        effects.onDataChanged()
    }

    suspend fun deleteNoteById(id: Long) {
        noteDao.getNoteById(id)?.let { deleteNote(it) }
    }

    suspend fun deleteNoteByDate(date: String) {
        noteDao.getNotesByDateSync(date).forEach { deleteNote(it) }
    }
}
