package com.example.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val taskDao: TaskDao) {

    val allTasks: Flow<List<TaskEntity>> = taskDao.getAllTasks()

    fun getTasksByDate(date: String): Flow<List<TaskEntity>> = taskDao.getTasksByDate(date)

    fun getTasksCompletedBetween(startTime: Long, endTime: Long): Flow<List<TaskEntity>> =
        taskDao.getTasksCompletedBetween(startTime, endTime)

    suspend fun getTopPendingTasks(limit: Int): List<TaskEntity> = taskDao.getTopPendingTasks(limit)

    suspend fun getPendingTasksCount(): Int = taskDao.getPendingTasksCount()

    suspend fun getTaskById(id: Long): TaskEntity? = taskDao.getTaskById(id)

    suspend fun getAllTasksSnapshot(): List<TaskEntity> = taskDao.getAllTasksSnapshot()

    suspend fun insertTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun insertAll(tasks: List<TaskEntity>) = taskDao.insertAll(tasks)

    suspend fun updateTask(task: TaskEntity) = taskDao.updateTask(task)

    suspend fun deleteTask(task: TaskEntity) = taskDao.deleteTask(task)

    suspend fun deleteTaskById(id: Long) = taskDao.deleteTaskById(id)

    suspend fun clearAll() = taskDao.clearAll()
}
