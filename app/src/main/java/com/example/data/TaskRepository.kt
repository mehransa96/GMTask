package com.example.data

import android.content.Context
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

    suspend fun insertTask(task: TaskEntity): Long {
        val id = taskDao.insertTask(task)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        taskDao.updateTask(task)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun updateTasks(tasks: List<TaskEntity>) {
        taskDao.updateTasks(tasks)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun deleteTask(task: TaskEntity) {
        taskDao.deleteTask(task)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun deleteTasks(tasks: List<TaskEntity>) {
        taskDao.deleteTasks(tasks)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun deleteTaskById(id: Long) {
        taskDao.deleteTaskById(id)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun getAllTasksSync(): List<TaskEntity> = taskDao.getAllTasksSync()

    suspend fun importTasks(tasks: List<TaskEntity>) {
        taskDao.insertTasks(tasks)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    suspend fun replaceAllTasks(tasks: List<TaskEntity>) {
        taskDao.deleteAllTasks()
        taskDao.insertTasks(tasks)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)
    }

    fun getAllNotes(): Flow<List<NoteEntity>> = noteDao.getAllNotes()

    fun getNoteByDate(date: String): Flow<NoteEntity?> = noteDao.getNoteByDate(date)

    suspend fun saveNote(note: NoteEntity) = noteDao.insertOrUpdateNote(note)

    suspend fun deleteNote(note: NoteEntity) = noteDao.deleteNote(note)

    suspend fun deleteNoteById(id: Long) = noteDao.deleteNoteById(id)

    suspend fun deleteNoteByDate(date: String) = noteDao.deleteNoteByDate(date)
}
