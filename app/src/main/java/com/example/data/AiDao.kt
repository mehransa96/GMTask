package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC, id ASC")
    fun getAllMessages(): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC, id ASC")
    suspend fun getAllMessagesSync(): List<AiChatMessageEntity>

    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiChatMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<AiChatMessageEntity>)

    @Update
    suspend fun updateMessage(message: AiChatMessageEntity)

    @Query("UPDATE ai_chat_messages SET isTaskSaved = 1 WHERE id = :id")
    suspend fun markTaskSaved(id: Long)

    @Query("DELETE FROM ai_chat_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface AiMemoryDao {
    @Query("SELECT * FROM ai_user_memories ORDER BY updatedAt DESC, id ASC")
    fun getAllMemories(): Flow<List<AiUserMemoryEntity>>

    @Query("SELECT * FROM ai_user_memories ORDER BY updatedAt DESC, id ASC")
    suspend fun getAllMemoriesSync(): List<AiUserMemoryEntity>

    @Query("SELECT * FROM ai_user_memories WHERE memoryKey = :key LIMIT 1")
    suspend fun getMemoryByKey(key: String): AiUserMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateMemory(memory: AiUserMemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: AiUserMemoryEntity)

    @Delete
    suspend fun deleteMemory(memory: AiUserMemoryEntity)

    @Query("DELETE FROM ai_user_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM ai_user_memories")
    suspend fun clearAllMemories()
}
