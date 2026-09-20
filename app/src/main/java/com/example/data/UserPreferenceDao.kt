package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [UserPreferenceEntity].
 * Handles complete CRUD operations, individual key-value lookup, reactive flows, and updates.
 */
@Dao
interface UserPreferenceDao {

    // --- READ / QUERY ---

    @Query("SELECT * FROM user_preferences ORDER BY `key` ASC")
    fun getAllPreferences(): Flow<List<UserPreferenceEntity>>

    @Query("SELECT * FROM user_preferences ORDER BY `key` ASC")
    suspend fun getAllPreferencesSnapshot(): List<UserPreferenceEntity>

    @Query("SELECT * FROM user_preferences WHERE `key` = :key LIMIT 1")
    fun getPreferenceFlow(key: String): Flow<UserPreferenceEntity?>

    @Query("SELECT * FROM user_preferences WHERE `key` = :key LIMIT 1")
    suspend fun getPreference(key: String): UserPreferenceEntity?

    @Query("SELECT value FROM user_preferences WHERE `key` = :key LIMIT 1")
    fun getValueFlow(key: String): Flow<String?>

    @Query("SELECT value FROM user_preferences WHERE `key` = :key LIMIT 1")
    suspend fun getValue(key: String): String?

    @Query("SELECT COUNT(*) FROM user_preferences")
    suspend fun getCount(): Int

    // --- CREATE / INSERT ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setPreference(preference: UserPreferenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(preferences: List<UserPreferenceEntity>)

    // --- UPDATE ---

    @Update
    suspend fun updatePreference(preference: UserPreferenceEntity): Int

    @Query("UPDATE user_preferences SET value = :value, updatedAt = :updatedAt WHERE `key` = :key")
    suspend fun updateValue(key: String, value: String, updatedAt: Long = System.currentTimeMillis()): Int

    // --- DELETE ---

    @Delete
    suspend fun deletePreference(preference: UserPreferenceEntity): Int

    @Query("DELETE FROM user_preferences WHERE `key` = :key")
    suspend fun deleteByKey(key: String): Int

    @Query("DELETE FROM user_preferences")
    suspend fun clearAll(): Int
}
