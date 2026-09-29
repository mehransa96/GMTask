package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room access for [TaskEntity].
 *
 * Writes should go through [TaskRepository], which stamps sync metadata, records deletions
 * and keeps reminders/widgets in step. The raw write methods here are building blocks for it
 * and for the sync engine.
 */
@Dao
interface TaskDao {

    // ---------------------------------------------------------------------------------------------
    // Reactive reads
    // ---------------------------------------------------------------------------------------------

    @Query("SELECT * FROM tasks ORDER BY dueDateJalali ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getAllTasksOrderedByDate(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, dueDateJalali ASC, id DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, dueDateJalali ASC, id DESC LIMIT :limit OFFSET :offset")
    fun getTasksPaged(limit: Int, offset: Int): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getTasksByDate(date: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE category = :category ORDER BY dueDateJalali ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getTasksByCategory(category: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND category = :category ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getTasksByDateAndCategory(date: String, category: String): Flow<List<TaskEntity>>

    @Query("SELECT DISTINCT category FROM tasks WHERE category IS NOT NULL AND category != '' ORDER BY category ASC")
    fun getAllCategories(): Flow<List<String>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND (priority = 'HIGH' OR priority = 'URGENT') ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getHighPriorityTasksForDate(date: String): Flow<List<TaskEntity>>

    /** Blocking variant for the widget's RemoteViewsFactory, which runs on a binder thread. */
    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND (priority = 'HIGH' OR priority = 'URGENT') ORDER BY isCompleted ASC, ${TaskSql.PRIORITY_RANK} DESC, id DESC")
    fun getHighPriorityTasksForDateBlocking(date: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE recurrence != 'NONE' ORDER BY dueDateJalali ASC, id DESC")
    fun getAllRecurringTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE parentRecurringTaskId = :parentTaskId OR id = :parentTaskId ORDER BY dueDateJalali ASC")
    fun getRecurringSeries(parentTaskId: Long): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM tasks WHERE recurrence != 'NONE'")
    fun getRecurringTasksCount(): Flow<Int>

    // ---------------------------------------------------------------------------------------------
    // One-shot reads
    // ---------------------------------------------------------------------------------------------

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE syncId = :syncId LIMIT 1")
    suspend fun getTaskBySyncId(syncId: String): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY dueDateJalali ASC, ${TaskSql.PRIORITY_RANK} DESC, id ASC")
    suspend fun getAllTasksSync(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE recurrence != 'NONE' ORDER BY dueDateJalali ASC, id DESC")
    suspend fun getAllRecurringTasksSync(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE parentRecurringTaskId = :parentTaskId OR id = :parentTaskId ORDER BY dueDateJalali ASC")
    suspend fun getRecurringSeriesSync(parentTaskId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE (parentRecurringTaskId = :parentTaskId OR id = :parentTaskId) AND dueDateJalali = :dueDate LIMIT 1")
    suspend fun findOccurrenceByDate(parentTaskId: Long, dueDate: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE hasAlarm = 1 AND isCompleted = 0")
    suspend fun getPendingTasksWithAlarm(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1")
    suspend fun getCompletedTasks(): List<TaskEntity>

    // ---------------------------------------------------------------------------------------------
    // Sync bookkeeping
    // ---------------------------------------------------------------------------------------------

    @Query("SELECT * FROM tasks WHERE isDirty = 1")
    suspend fun getDirtyTasks(): List<TaskEntity>

    /**
     * Clears the dirty flag only if the row was not modified again while the upload was in
     * flight (compare-and-set on [updatedAt]). Returns the number of rows updated.
     */
    @Query("UPDATE tasks SET isDirty = 0 WHERE syncId = :syncId AND updatedAt = :updatedAt")
    suspend fun markClean(syncId: String, updatedAt: Long): Int

    @Query("UPDATE tasks SET isDirty = 1")
    suspend fun markAllDirty()

    @Query("SELECT COUNT(*) FROM tasks WHERE isDirty = 1")
    suspend fun countDirty(): Int

    // ---------------------------------------------------------------------------------------------
    // Writes (use TaskRepository from UI code)
    // ---------------------------------------------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Delete
    suspend fun deleteTasks(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE parentRecurringTaskId = :parentTaskId OR id = :parentTaskId")
    suspend fun deleteRecurringSeries(parentTaskId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()
}
