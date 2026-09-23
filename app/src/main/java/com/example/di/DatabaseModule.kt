package com.example.di

import android.content.Context
import com.example.data.AiChatDao
import com.example.data.AiMemoryDao
import com.example.data.AppDatabase
import com.example.data.NoteDao
import com.example.data.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for dependency injection of Room Database and DAOs.
 * Ensures a single shared instance (Singleton) across the application lifecycle.
 *
 * Created by Mehran Sabzali - GMTask
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Provides a Singleton instance of the Room [AppDatabase].
     */
    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return AppDatabase.getDatabase(context)
    }

    /**
     * Provides the [TaskDao] instance from [AppDatabase].
     */
    @Provides
    @Singleton
    fun provideTaskDao(
        database: AppDatabase
    ): TaskDao {
        return database.taskDao()
    }

    /**
     * Provides the [NoteDao] instance from [AppDatabase].
     */
    @Provides
    @Singleton
    fun provideNoteDao(
        database: AppDatabase
    ): NoteDao {
        return database.noteDao()
    }

    /**
     * Provides the [AiChatDao] instance from [AppDatabase].
     */
    @Provides
    @Singleton
    fun provideAiChatDao(
        database: AppDatabase
    ): AiChatDao {
        return database.aiChatDao()
    }

    /**
     * Provides the [AiMemoryDao] instance from [AppDatabase].
     */
    @Provides
    @Singleton
    fun provideAiMemoryDao(
        database: AppDatabase
    ): AiMemoryDao {
        return database.aiMemoryDao()
    }
}
