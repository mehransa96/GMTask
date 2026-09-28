package com.example.data

import android.content.Context
import com.example.util.RecurringTaskHelper
import com.example.widget.TodayHighPriorityWidgetProvider
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val context: Context,
    private val taskDao: TaskDao,
    private val noteDao: NoteDao
) {
    fun getAllTasks(): Flow<List<TaskEntity>> = taskDao.getAllTasks()

    fun getAllTasksOrderedByDate(): Flow<List<TaskEntity>> = taskDao.getAllTasksOrderedByDate()

    fun getAllTasksSortedByDate(): Flow<List<TaskEntity>> = taskDao.getAllTasksSortedByDate()

    fun getTasksPaged(limit: Int, offset: Int): Flow<List<TaskEntity>> = taskDao.getTasksPaged(limit, offset)

    fun getTasksByDate(date: String): Flow<List<TaskEntity>> = taskDao.getTasksByDate(date)
 
    fun getTasksByCategory(category: String): Flow<List<TaskEntity>> = taskDao.getTasksByCategory(category)

    fun getTasksByDateAndCategory(date: String, category: String): Flow<List<TaskEntity>> =
        taskDao.getTasksByDateAndCategory(date, category)

    fun getAllCategories(): Flow<List<String>> = taskDao.getAllCategories()

    fun getHighPriorityTasksForDate(date: String): Flow<List<TaskEntity>> =
        taskDao.getHighPriorityTasksForDate(date)

    suspend fun getTaskById(id: Long): TaskEntity? = taskDao.getTaskById(id)

    // =============================================================================================
    // RECURRING TASKS
    // =============================================================================================

    fun getAllRecurringTasks(): Flow<List<TaskEntity>> = taskDao.getAllRecurringTasks()

    suspend fun getAllRecurringTasksSync(): List<TaskEntity> = taskDao.getAllRecurringTasksSync()

    fun getRecurringSeries(parentTaskId: Long): Flow<List<TaskEntity>> = taskDao.getRecurringSeries(parentTaskId)

    suspend fun getRecurringSeriesSync(parentTaskId: Long): List<TaskEntity> = taskDao.getRecurringSeriesSync(parentTaskId)

    private fun safeUpdateWidgets() {
        try {
            TodayHighPriorityWidgetProvider.updateAllWidgets(context)
        } catch (_: Throwable) {
            // Widget update failures should never crash data operations
        }
    }

    suspend fun deleteRecurringSeries(parentTaskId: Long) {
        taskDao.deleteRecurringSeries(parentTaskId)
        safeUpdateWidgets()
    }

    /**
     * Checks if a recurring task should spawn its next occurrence when marked completed,
     * creates it if so, and inserts into database.
     */
    suspend fun handleRecurringTaskCompletion(task: TaskEntity): TaskEntity? {
        if (task.recurrence == TaskRecurrence.NONE) return null

        val nextTask = RecurringTaskHelper.createNextOccurrence(task) ?: return null
        val rootParentId = task.parentRecurringTaskId ?: task.id

        val existing = taskDao.findOccurrenceByDate(rootParentId, nextTask.dueDateJalali)
        if (existing == null) {
            val insertedId = taskDao.insertTask(nextTask)
            safeUpdateWidgets()
            return nextTask.copy(id = insertedId)
        }
        return null
    }

    suspend fun insertTask(task: TaskEntity): Long {
        val id = taskDao.insertTask(task)
        safeUpdateWidgets()
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        taskDao.updateTask(task)
        safeUpdateWidgets()
    }

    suspend fun updateTasks(tasks: List<TaskEntity>) {
        taskDao.updateTasks(tasks)
        safeUpdateWidgets()
    }

    suspend fun deleteTask(task: TaskEntity) {
        taskDao.deleteTask(task)
        safeUpdateWidgets()
    }

    suspend fun deleteTasks(tasks: List<TaskEntity>) {
        taskDao.deleteTasks(tasks)
        safeUpdateWidgets()
    }

    suspend fun deleteTaskById(id: Long) {
        taskDao.deleteTaskById(id)
        safeUpdateWidgets()
    }

    suspend fun getAllTasksSync(): List<TaskEntity> = taskDao.getAllTasksSync()

    suspend fun importTasks(tasks: List<TaskEntity>) {
        taskDao.insertTasks(tasks)
        safeUpdateWidgets()
    }

    suspend fun replaceAllTasks(tasks: List<TaskEntity>) {
        taskDao.deleteAllTasks()
        taskDao.insertTasks(tasks)
        safeUpdateWidgets()
    }

    fun getAllNotes(): Flow<List<NoteEntity>> = noteDao.getAllNotes()

    fun getNoteByDate(date: String): Flow<NoteEntity?> = noteDao.getNoteByDate(date)

    suspend fun saveNote(note: NoteEntity) = noteDao.insertOrUpdateNote(note)

    suspend fun deleteNote(note: NoteEntity) = noteDao.deleteNote(note)

    suspend fun deleteNoteById(id: Long) = noteDao.deleteNoteById(id)

    suspend fun deleteNoteByDate(date: String) = noteDao.deleteNoteByDate(date)
}
