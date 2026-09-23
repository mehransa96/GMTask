package com.example.di

import android.content.Context
import com.example.data.AiSettingsRepository
import com.example.data.NoteDao
import com.example.data.TaskDao
import com.example.data.TaskRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for dependency injection of the Repository layer.
 * Injects DAOs provided by [DatabaseModule] and provides Singleton repository instances.
 *
 * Created by Mehran Sabzali - GMTask
 */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    /**
     * Provides a Singleton instance of [TaskRepository] with injected [TaskDao], [NoteDao],
     * and Application [Context].
     */
    @Provides
    @Singleton
    fun provideTaskRepository(
        @ApplicationContext context: Context,
        taskDao: TaskDao,
        noteDao: NoteDao
    ): TaskRepository {
        return TaskRepository(context, taskDao, noteDao)
    }

    /**
     * Provides a Singleton instance of [AiSettingsRepository] for managing AI model configurations in DataStore.
     */
    @Provides
    @Singleton
    fun provideAiSettingsRepository(
        @ApplicationContext context: Context
    ): AiSettingsRepository {
        return AiSettingsRepository(context)
    }
}
