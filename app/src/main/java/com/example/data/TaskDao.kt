package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) for managing TaskEntity in Room database.
 * Provides full CRUD operations and reactive Flow-based queries.
 *
 * Created by Mehran Sabzali - GMTask
 */
@Dao
interface TaskDao {

    // =============================================================================================
    // READ / QUERY (Reactive Flow-based queries for real-time UI updates)
    // =============================================================================================

    /**
     * Retrieves all tasks ordered by date (ascending) using Flow for reactive data updates.
     */
    @Query("SELECT * FROM tasks ORDER BY dueDateJalali ASC, priority DESC, id DESC")
    fun getAllTasksOrderedByDate(): Flow<List<TaskEntity>>

    /**
     * Alias for getAllTasksOrderedByDate.
     */
    @Query("SELECT * FROM tasks ORDER BY dueDateJalali ASC, priority DESC, id DESC")
    fun getAllTasksSortedByDate(): Flow<List<TaskEntity>>

    /**
     * Retrieves all tasks ordered by completion state first, then priority, then due date.
     */
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, dueDateJalali ASC, id DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, dueDateJalali ASC, id DESC LIMIT :limit OFFSET :offset")
    fun getTasksPaged(limit: Int, offset: Int): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date ORDER BY isCompleted ASC, priority DESC, id DESC")
    fun getTasksByDate(date: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE category = :category ORDER BY dueDateJalali ASC, priority DESC, id DESC")
    fun getTasksByCategory(category: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND category = :category ORDER BY isCompleted ASC, priority DESC, id DESC")
    fun getTasksByDateAndCategory(date: String, category: String): Flow<List<TaskEntity>>

    @Query("SELECT DISTINCT category FROM tasks WHERE category IS NOT NULL AND category != '' ORDER BY category ASC")
    fun getAllCategories(): Flow<List<String>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND (priority = 'HIGH' OR priority = 'URGENT') ORDER BY isCompleted ASC, priority DESC, id DESC")
    fun getHighPriorityTasksForDate(date: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date AND (priority = 'HIGH' OR priority = 'URGENT') ORDER BY isCompleted ASC, priority DESC, id DESC")
    fun getHighPriorityTasksForDateSync(date: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    fun getTaskByIdSync(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY dueDateJalali ASC, priority DESC, id ASC")
    suspend fun getAllTasksSync(): List<TaskEntity>

    // =============================================================================================
    // CREATE / INSERT
    // =============================================================================================

    /**
     * Inserts a task into the database. If a task with the same primary key exists, it will be replaced.
     * @return The row ID of the inserted task.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    /**
     * Alias for insertTask.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    /**
     * Batch inserts multiple tasks into the database.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    // =============================================================================================
    // UPDATE
    // =============================================================================================

    /**
     * Updates an existing task entity in the database based on its primary key.
     */
    @Update
    suspend fun updateTask(task: TaskEntity)

    /**
     * Alias for updateTask.
     */
    @Update
    suspend fun update(task: TaskEntity)

    /**
     * Batch updates multiple task entities.
     */
    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    // =============================================================================================
    // DELETE
    // =============================================================================================

    /**
     * Deletes a specific task entity from the database.
     */
    @Delete
    suspend fun deleteTask(task: TaskEntity)

    /**
     * Alias for deleteTask.
     */
    @Delete
    suspend fun delete(task: TaskEntity)

    /**
     * Batch deletes multiple task entities.
     */
    @Delete
    suspend fun deleteTasks(tasks: List<TaskEntity>)

    /**
     * Deletes a task by its unique identifier (ID).
     */
    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    /**
     * Deletes all tasks from the table.
     */
    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()
}
