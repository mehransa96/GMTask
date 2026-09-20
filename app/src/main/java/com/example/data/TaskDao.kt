package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [TaskEntity].
 * Handles complete CRUD operations, date/category filtering, completion toggles, and statistics queries.
 */
@Dao
interface TaskDao {

    // --- READ / QUERY ---

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, dueTimestamp ASC, id DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, dueTimestamp ASC, id DESC")
    suspend fun getAllTasksSnapshot(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    fun getTaskByIdFlow(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE dueDateJalali = :date ORDER BY isCompleted ASC, dueTimestamp ASC")
    fun getTasksByDate(date: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE category = :category ORDER BY isCompleted ASC, priority DESC, dueTimestamp ASC")
    fun getTasksByCategory(category: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = :completed ORDER BY priority DESC, dueTimestamp ASC")
    fun getTasksByCompletionStatus(completed: Boolean): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE completedAtTimestamp >= :startTime AND completedAtTimestamp <= :endTime")
    fun getTasksCompletedBetween(startTime: Long, endTime: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY priority DESC, dueTimestamp ASC LIMIT :limit")
    suspend fun getTopPendingTasks(limit: Int): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0")
    fun getPendingTasksCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0")
    suspend fun getPendingTasksCount(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1")
    suspend fun getCompletedTasksCount(): Int

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun getTotalTasksCount(): Int

    // --- CREATE / INSERT ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TaskEntity>): List<Long>

    // --- UPDATE ---

    @Update
    suspend fun updateTask(task: TaskEntity): Int

    @Update
    suspend fun updateAll(tasks: List<TaskEntity>): Int

    @Query("UPDATE tasks SET isCompleted = :isCompleted, completedAtTimestamp = :completedAt WHERE id = :id")
    suspend fun updateTaskCompletion(id: Long, isCompleted: Boolean, completedAt: Long?): Int

    @Query("UPDATE tasks SET isAlarmActive = :isActive WHERE id = :id")
    suspend fun updateAlarmStatus(id: Long, isActive: Boolean): Int

    // --- DELETE ---

    @Delete
    suspend fun deleteTask(task: TaskEntity): Int

    @Delete
    suspend fun deleteTasks(tasks: List<TaskEntity>): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long): Int

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks(): Int

    @Query("DELETE FROM tasks")
    suspend fun clearAll(): Int
}
