package com.example.sync

import android.content.Context
import android.util.Log
import com.example.data.NoteEntity
import com.example.data.NoteRepository
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.ui.settings.AppSettings
import com.example.ui.theme.AccentOption
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeMode
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    data class Synced(val timestamp: Long, val message: String = "همگام‌سازی ابری برقرار است") : SyncState()
    data class Error(val message: String) : SyncState()
}

object FirestoreSyncManager {

    private const val TAG = "FirestoreSync"
    private const val COLLECTION_SYNC_GROUPS = "sync_groups"
    private const val SUBCOLLECTION_TASKS = "tasks"
    private const val SUBCOLLECTION_NOTES = "notes"
    private const val SUBCOLLECTION_SETTINGS = "settings"
    private const val DOC_SETTINGS = "current"

    private var firestoreInstance: FirebaseFirestore? = null
    private var tasksListenerRegistration: ListenerRegistration? = null
    private var notesListenerRegistration: ListenerRegistration? = null
    private var settingsListenerRegistration: ListenerRegistration? = null

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    @Volatile
    private var isApplyingRemoteUpdate = false

    @Synchronized
    fun getFirestore(context: Context): FirebaseFirestore? {
        if (firestoreInstance != null) return firestoreInstance

        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId(context.packageName)
                    .setProjectId("taskyar-cloud-sync")
                    .setApiKey("AIzaSyB3taskyarLocalFirestoreClientConfig2026")
                    .build()
                FirebaseApp.initializeApp(context, options)
            }
            val firestore = FirebaseFirestore.getInstance()
            val settings = FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .build()
            firestore.firestoreSettings = settings
            firestoreInstance = firestore
            firestore
        } catch (e: Exception) {
            Log.w(TAG, "Firestore initialization fallback: ${e.message}")
            try {
                // Fallback attempt
                FirebaseFirestore.getInstance().also { firestoreInstance = it }
            } catch (fallbackEx: Exception) {
                Log.e(TAG, "Failed to get Firestore instance: ${fallbackEx.message}")
                null
            }
        }
    }

    fun startRealtimeSync(
        context: Context,
        scope: CoroutineScope,
        repository: TaskRepository,
        noteRepository: NoteRepository? = null,
        settings: AppSettings,
        onSettingsRemoteUpdated: ((ThemeMode, AccentOption, FontScaleOption, Boolean) -> Unit)? = null
    ) {
        if (!settings.isRealtimeSyncEnabled) {
            stopRealtimeSync()
            FirestoreSyncWorker.cancelPeriodicSync(context)
            _syncState.value = SyncState.Idle
            return
        }

        // Setup background periodic sync with WorkManager
        FirestoreSyncWorker.setupPeriodicSync(context)

        val db = getFirestore(context)
        if (db == null) {
            _syncState.value = SyncState.Error("سرویس فایراستور در دسترس نیست.")
            return
        }

        stopRealtimeSync()
        val syncId = settings.syncId
        _syncState.value = SyncState.Syncing

        try {
            // Real-time listener for tasks
            tasksListenerRegistration = db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_TASKS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Tasks snapshot listener error", error)
                        _syncState.value = SyncState.Error("خطا در همگام‌سازی تسک‌ها: ${error.localizedMessage ?: "قطع اتصال"}")
                        return@addSnapshotListener
                    }

                    if (snapshot == null) return@addSnapshotListener

                    scope.launch(Dispatchers.IO) {
                        try {
                            isApplyingRemoteUpdate = true
                            for (doc in snapshot.documents) {
                                val isDeleted = doc.getBoolean("deleted") ?: false
                                val taskId = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue

                                if (isDeleted) {
                                    repository.deleteTaskById(taskId)
                                } else {
                                    val priorityStr = doc.getString("priority") ?: TaskPriority.MEDIUM.name
                                    val priority = try {
                                        TaskPriority.valueOf(priorityStr)
                                    } catch (e: Exception) {
                                        TaskPriority.MEDIUM
                                    }

                                    val remoteTask = TaskEntity(
                                        id = taskId,
                                        title = doc.getString("title") ?: "",
                                        description = doc.getString("description") ?: "",
                                        category = doc.getString("category") ?: "کاری",
                                        priority = priority,
                                        dueDateJalali = doc.getString("dueDateJalali") ?: "",
                                        dueTime = doc.getString("dueTime") ?: "",
                                        dueTimestamp = doc.getLong("dueTimestamp") ?: 0L,
                                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                                        completedAtTimestamp = doc.getLong("completedAtTimestamp"),
                                        hasAlarm = doc.getBoolean("hasAlarm") ?: false,
                                        isCloudSynced = true,
                                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                                    )

                                    val localExisting = repository.getTaskById(taskId)
                                    if (localExisting == null || localExisting != remoteTask) {
                                        repository.insertTask(remoteTask)
                                    }
                                }
                            }
                            _syncState.value = SyncState.Synced(
                                timestamp = System.currentTimeMillis(),
                                message = "تسک‌ها با موفقیت همگام‌سازی شدند"
                            )
                        } catch (e: Exception) {
                            Log.e(TAG, "Error applying remote tasks update", e)
                        } finally {
                            isApplyingRemoteUpdate = false
                        }
                    }
                }

            // Real-time listener for notes
            if (noteRepository != null) {
                notesListenerRegistration = db.collection(COLLECTION_SYNC_GROUPS)
                    .document(syncId)
                    .collection(SUBCOLLECTION_NOTES)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.e(TAG, "Notes snapshot listener error", error)
                            return@addSnapshotListener
                        }
                        if (snapshot == null) return@addSnapshotListener

                        scope.launch(Dispatchers.IO) {
                            try {
                                isApplyingRemoteUpdate = true
                                for (doc in snapshot.documents) {
                                    val isDeleted = doc.getBoolean("deleted") ?: false
                                    val noteId = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue

                                    if (isDeleted) {
                                        noteRepository.deleteNoteById(noteId)
                                    } else {
                                        val remoteNote = NoteEntity(
                                            id = noteId,
                                            title = doc.getString("title") ?: "",
                                            content = doc.getString("content") ?: "",
                                            category = doc.getString("category") ?: "عمومی",
                                            colorIndex = (doc.getLong("colorIndex") ?: 0L).toInt(),
                                            isPinned = doc.getBoolean("isPinned") ?: false,
                                            tags = doc.getString("tags") ?: "",
                                            isCloudSynced = true,
                                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                                            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                                        )

                                        val localExisting = noteRepository.getNoteById(noteId)
                                        if (localExisting == null || localExisting != remoteNote) {
                                            noteRepository.insertNote(remoteNote)
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Error applying remote notes update", e)
                            } finally {
                                isApplyingRemoteUpdate = false
                            }
                        }
                    }
            }

            // Real-time listener for app settings
            settingsListenerRegistration = db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_SETTINGS)
                .document(DOC_SETTINGS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Settings snapshot listener error", error)
                        return@addSnapshotListener
                    }

                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener

                    try {
                        val themeModeStr = snapshot.getString("themeMode")
                        val accentStr = snapshot.getString("accentOption")
                        val fontScaleStr = snapshot.getString("fontScale")
                        val persianDigits = snapshot.getBoolean("persianDigitsEnabled")

                        var changed = false
                        var newTheme = settings.themeMode
                        var newAccent = settings.accentOption
                        var newFont = settings.fontScale
                        var newDigits = settings.persianDigitsEnabled

                        if (themeModeStr != null) {
                            try {
                                val t = ThemeMode.valueOf(themeModeStr)
                                if (t != settings.themeMode) {
                                    settings.themeMode = t
                                    newTheme = t
                                    changed = true
                                }
                            } catch (_: Exception) {}
                        }

                        if (accentStr != null) {
                            try {
                                val a = AccentOption.valueOf(accentStr)
                                if (a != settings.accentOption) {
                                    settings.accentOption = a
                                    newAccent = a
                                    changed = true
                                }
                            } catch (_: Exception) {}
                        }

                        if (fontScaleStr != null) {
                            try {
                                val f = FontScaleOption.valueOf(fontScaleStr)
                                if (f != settings.fontScale) {
                                    settings.fontScale = f
                                    newFont = f
                                    changed = true
                                }
                            } catch (_: Exception) {}
                        }

                        if (persianDigits != null && persianDigits != settings.persianDigitsEnabled) {
                            settings.persianDigitsEnabled = persianDigits
                            newDigits = persianDigits
                            changed = true
                        }

                        if (changed) {
                            onSettingsRemoteUpdated?.invoke(newTheme, newAccent, newFont, newDigits)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error applying remote settings", e)
                    }
                }

        } catch (e: Exception) {
            Log.e(TAG, "Error starting Firestore realtime listeners", e)
            _syncState.value = SyncState.Error("خطا در برقراری ارتباط ابری: ${e.message}")
        }
    }

    fun stopRealtimeSync() {
        tasksListenerRegistration?.remove()
        tasksListenerRegistration = null
        notesListenerRegistration?.remove()
        notesListenerRegistration = null
        settingsListenerRegistration?.remove()
        settingsListenerRegistration = null
    }

    suspend fun pushTask(context: Context, syncId: String, task: TaskEntity) {
        if (isApplyingRemoteUpdate) return
        val db = getFirestore(context) ?: return
        try {
            val taskMap = hashMapOf(
                "id" to task.id,
                "title" to task.title,
                "description" to task.description,
                "category" to task.category,
                "priority" to task.priority.name,
                "dueDateJalali" to task.dueDateJalali,
                "dueTime" to task.dueTime,
                "dueTimestamp" to task.dueTimestamp,
                "isCompleted" to task.isCompleted,
                "completedAtTimestamp" to task.completedAtTimestamp,
                "hasAlarm" to task.hasAlarm,
                "createdAt" to task.createdAt,
                "updatedAt" to System.currentTimeMillis(),
                "deleted" to false
            )
            db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_TASKS)
                .document(task.id.toString())
                .set(taskMap, SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not push task to Firestore: ${e.message}")
        }
    }

    suspend fun deleteTask(context: Context, syncId: String, taskId: Long) {
        if (isApplyingRemoteUpdate) return
        val db = getFirestore(context) ?: return
        try {
            val deleteMap = hashMapOf(
                "id" to taskId,
                "deleted" to true,
                "deletedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_TASKS)
                .document(taskId.toString())
                .set(deleteMap, SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not mark task as deleted in Firestore: ${e.message}")
        }
    }

    suspend fun pushNote(context: Context, syncId: String, note: NoteEntity) {
        if (isApplyingRemoteUpdate) return
        val db = getFirestore(context) ?: return
        try {
            val noteMap = hashMapOf(
                "id" to note.id,
                "title" to note.title,
                "content" to note.content,
                "category" to note.category,
                "colorIndex" to note.colorIndex,
                "isPinned" to note.isPinned,
                "tags" to note.tags,
                "createdAt" to note.createdAt,
                "updatedAt" to note.updatedAt,
                "deleted" to false
            )
            db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_NOTES)
                .document(note.id.toString())
                .set(noteMap, SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not push note to Firestore: ${e.message}")
        }
    }

    suspend fun deleteNote(context: Context, syncId: String, noteId: Long) {
        if (isApplyingRemoteUpdate) return
        val db = getFirestore(context) ?: return
        try {
            val deleteMap = hashMapOf(
                "id" to noteId,
                "deleted" to true,
                "deletedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_NOTES)
                .document(noteId.toString())
                .set(deleteMap, SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not mark note as deleted in Firestore: ${e.message}")
        }
    }

    suspend fun pushSettings(context: Context, syncId: String, settings: AppSettings) {
        val db = getFirestore(context) ?: return
        try {
            val settingsMap = hashMapOf(
                "themeMode" to settings.themeMode.name,
                "accentOption" to settings.accentOption.name,
                "fontScale" to settings.fontScale.name,
                "persianDigitsEnabled" to settings.persianDigitsEnabled,
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_SETTINGS)
                .document(DOC_SETTINGS)
                .set(settingsMap, SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not push settings to Firestore: ${e.message}")
        }
    }

    suspend fun syncAllBidirectional(
        context: Context,
        repository: TaskRepository,
        noteRepository: NoteRepository? = null,
        settings: AppSettings
    ): Boolean {
        val db = getFirestore(context)
        if (db == null) {
            _syncState.value = SyncState.Error("امکان اتصال به فایراستور وجود ندارد.")
            return false
        }

        _syncState.value = SyncState.Syncing
        val syncId = settings.syncId

        return try {
            // 1. Sync settings up
            pushSettings(context, syncId, settings)

            // 2. Fetch all remote tasks
            val remoteSnapshot = db.collection(COLLECTION_SYNC_GROUPS)
                .document(syncId)
                .collection(SUBCOLLECTION_TASKS)
                .get()
                .await()

            val remoteTasksMap = mutableMapOf<Long, TaskEntity>()
            val deletedTaskIds = mutableSetOf<Long>()

            for (doc in remoteSnapshot.documents) {
                val isDeleted = doc.getBoolean("deleted") ?: false
                val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue
                if (isDeleted) {
                    deletedTaskIds.add(id)
                } else {
                    val priorityStr = doc.getString("priority") ?: TaskPriority.MEDIUM.name
                    val priority = try {
                        TaskPriority.valueOf(priorityStr)
                    } catch (e: Exception) {
                        TaskPriority.MEDIUM
                    }

                    remoteTasksMap[id] = TaskEntity(
                        id = id,
                        title = doc.getString("title") ?: "",
                        description = doc.getString("description") ?: "",
                        category = doc.getString("category") ?: "کاری",
                        priority = priority,
                        dueDateJalali = doc.getString("dueDateJalali") ?: "",
                        dueTime = doc.getString("dueTime") ?: "",
                        dueTimestamp = doc.getLong("dueTimestamp") ?: 0L,
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        completedAtTimestamp = doc.getLong("completedAtTimestamp"),
                        hasAlarm = doc.getBoolean("hasAlarm") ?: false,
                        isCloudSynced = true,
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
            }

            // Apply remote deletes
            for (deletedId in deletedTaskIds) {
                repository.deleteTaskById(deletedId)
            }

            // Apply remote tasks to local
            for ((_, remoteTask) in remoteTasksMap) {
                repository.insertTask(remoteTask)
            }

            // Push local tasks that aren't in remote yet
            val localTasks = repository.getAllTasksSnapshot()
            for (local in localTasks) {
                if (!remoteTasksMap.containsKey(local.id) && !deletedTaskIds.contains(local.id)) {
                    pushTask(context, syncId, local)
                }
            }

            // 3. Synchronize Notes if repository provided
            if (noteRepository != null) {
                val remoteNotesSnapshot = db.collection(COLLECTION_SYNC_GROUPS)
                    .document(syncId)
                    .collection(SUBCOLLECTION_NOTES)
                    .get()
                    .await()

                val remoteNotesMap = mutableMapOf<Long, NoteEntity>()
                val deletedNoteIds = mutableSetOf<Long>()

                for (doc in remoteNotesSnapshot.documents) {
                    val isDeleted = doc.getBoolean("deleted") ?: false
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue
                    if (isDeleted) {
                        deletedNoteIds.add(id)
                    } else {
                        remoteNotesMap[id] = NoteEntity(
                            id = id,
                            title = doc.getString("title") ?: "",
                            content = doc.getString("content") ?: "",
                            category = doc.getString("category") ?: "عمومی",
                            colorIndex = (doc.getLong("colorIndex") ?: 0L).toInt(),
                            isPinned = doc.getBoolean("isPinned") ?: false,
                            tags = doc.getString("tags") ?: "",
                            isCloudSynced = true,
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                        )
                    }
                }

                for (deletedId in deletedNoteIds) {
                    noteRepository.deleteNoteById(deletedId)
                }

                for ((_, remoteNote) in remoteNotesMap) {
                    noteRepository.insertNote(remoteNote)
                }

                val localNotes = noteRepository.getAllNotesSnapshot()
                for (localNote in localNotes) {
                    if (!remoteNotesMap.containsKey(localNote.id) && !deletedNoteIds.contains(localNote.id)) {
                        pushNote(context, syncId, localNote)
                    }
                }
            }

            val now = System.currentTimeMillis()
            settings.lastCloudSync = now
            _syncState.value = SyncState.Synced(now, "همگام‌سازی ابری تسک‌ها و یادداشت‌ها با موفقیت انجام شد.")
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "syncAllBidirectional failed", e)
            _syncState.value = SyncState.Error("خطا در همگام‌سازی: ${e.localizedMessage ?: "قطع اینترنت"}")
            false
        }
    }
}
