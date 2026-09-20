package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [CategoryEntity].
 * Handles complete CRUD operations, ordering, lookup by name/id, and counting.
 */
@Dao
interface CategoryDao {

    // --- READ / QUERY ---

    @Query("SELECT * FROM categories ORDER BY displayOrder ASC, id ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY displayOrder ASC, id ASC")
    suspend fun getAllCategoriesSnapshot(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    fun getCategoryByIdFlow(id: Long): Flow<CategoryEntity?>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun getCategoryByName(name: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    fun getCategoriesCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCount(): Int

    // --- CREATE / INSERT ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    // --- UPDATE ---

    @Update
    suspend fun updateCategory(category: CategoryEntity): Int

    @Update
    suspend fun updateAll(categories: List<CategoryEntity>): Int

    @Query("UPDATE categories SET displayOrder = :order WHERE id = :id")
    suspend fun updateDisplayOrder(id: Long, order: Int): Int

    // --- DELETE ---

    @Delete
    suspend fun deleteCategory(category: CategoryEntity): Int

    @Delete
    suspend fun deleteCategories(categories: List<CategoryEntity>): Int

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long): Int

    @Query("DELETE FROM categories WHERE isDefault = 0")
    suspend fun deleteCustomCategories(): Int

    @Query("DELETE FROM categories")
    suspend fun clearAll(): Int
}
