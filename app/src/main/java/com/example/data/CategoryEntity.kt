package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing task categories.
 * Allows custom categories with color hex codes and icon keys.
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: String = "#10B981",
    val iconName: String = "Folder",
    val isDefault: Boolean = false,
    val displayOrder: Int = 0
)
