package com.example.sync

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.R
import com.example.data.*
import com.example.ui.dataStore
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

enum class SyncState {
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR
}

data class SyncStatus(
    val state: SyncState = SyncState.IDLE,
    val message: String = "",
    val lastSyncTimestamp: Long = 0L,
    val syncedTasksCount: Int = 0,
    val syncCode: String = "",
    val isAutoSyncActive: Boolean = false
)

/**
 * Manages Firebase Firestore cloud synchronization for multi-device task management and backup.
 * Provides two-way synchronization, cloud backup, cloud restore, and real-time live synchronization.
 */
class FirebaseSyncManager(
    private val context: Context,
    private val taskDao: TaskDao,
    private val noteDao: NoteDao
) {
    companion object {
        private const val TAG = "FirebaseSyncManager"
        private val KEY_SYNC_CODE = stringPreferencesKey("firebase_sync_code")
        private val KEY_LAST_SYNC_TIME = longPreferencesKey("firebase_last_sync_timestamp")
        private val KEY_AUTO_SYNC = booleanPreferencesKey("firebase_auto_sync_enabled")

        @Volatile
        private var INSTANCE: FirebaseSyncManager? = null

        fun getInstance(context: Context, taskDao: TaskDao, noteDao: NoteDao): FirebaseSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirebaseSyncManager(context.applicationContext, taskDao, noteDao).also {
                    INSTANCE = it
                }
            }
        }

        fun generateRandomSyncCode(): String {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val random = SecureRandom()
            val code = (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
            return "SYNC-$code"
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var realtimeListener: ListenerRegistration? = null

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val firestore: FirebaseFirestore by lazy {
        try {
            val databaseId = try {
                context.getString(R.string.firestore_database_id)
            } catch (e: Exception) {
                ""
            }
            if (databaseId.isNotBlank()) {
                FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firestore with custom database ID, falling back to default", e)
            FirebaseFirestore.getInstance()
        }
    }

    init {
        scope.launch {
            context.dataStore.data.collectLatest { prefs ->
                var code = prefs[KEY_SYNC_CODE]
                if (code.isNullOrBlank()) {
                    code = generateRandomSyncCode()
                    context.dataStore.edit { it[KEY_SYNC_CODE] = code }
                }
                val lastTime = prefs[KEY_LAST_SYNC_TIME] ?: 0L
                val autoSync = prefs[KEY_AUTO_SYNC] ?: true

                _syncStatus.update { current ->
                    current.copy(
                        syncCode = code,
                        lastSyncTimestamp = lastTime,
                        isAutoSyncActive = autoSync
                    )
                }

                if (autoSync && realtimeListener == null) {
                    startRealtimeListener(code)
                }
            }
        }
    }

    /**
     * Updates the sync code to connect to another device's task space.
     */
    suspend fun setSyncCode(newCode: String) {
        val cleanCode = newCode.trim().uppercase()
        if (cleanCode.isNotBlank()) {
            context.dataStore.edit { prefs ->
                prefs[KEY_SYNC_CODE] = cleanCode
            }
            _syncStatus.update { it.copy(syncCode = cleanCode) }
            stopRealtimeListener()
            startRealtimeListener(cleanCode)
            // Immediately sync with the new workspace
            syncNow()
        }
    }

    /**
     * Toggles auto-sync in real-time.
     */
    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTO_SYNC] = enabled
        }
        _syncStatus.update { it.copy(isAutoSyncActive = enabled) }
        if (enabled) {
            startRealtimeListener(_syncStatus.value.syncCode)
        } else {
            stopRealtimeListener()
        }
    }

    /**
     * Performs a two-way synchronization:
     * 1. Pushes local tasks and notes to Firestore.
     * 2. Pulls remote tasks and notes from Firestore and merges into local Room DB.
     */
    suspend fun syncNow(): Result<Int> = withContext(Dispatchers.IO) {
        val code = _syncStatus.value.syncCode
        if (code.isBlank()) {
            return@withContext Result.failure(IllegalStateException("کد همگام‌سازی نامعتبر است"))
        }

        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال اتصال به پایگاه ابری...") }

        try {
            val rootRef = firestore.collection("sync_spaces").document(code)
            val tasksRef = rootRef.collection("tasks")
            val notesRef = rootRef.collection("notes")

            // 1. Upload local tasks
            val localTasks = taskDao.getAllTasksSync()
            val localNotes = noteDao.getAllNotesSync()

            _syncStatus.update { it.copy(message = "ارسال ${localTasks.size} وظیفه به سرور...") }

            val batch = firestore.batch()
            for (task in localTasks) {
                val doc = tasksRef.document(task.id.toString())
                val data = hashMapOf(
                    "id" to task.id,
                    "title" to task.title,
                    "description" to task.description,
                    "category" to task.category,
                    "categoryColor" to (task.categoryColor ?: TaskCategories.getColorHex(task.category)),
                    "priority" to task.priority.name,
                    "dueDateJalali" to task.dueDateJalali,
                    "dueTime" to task.dueTime,
                    "isCompleted" to task.isCompleted,
                    "completedTimestamp" to task.completedTimestamp,
                    "hasAlarm" to task.hasAlarm,
                    "recurrence" to task.recurrence.name,
                    "parentRecurringTaskId" to task.parentRecurringTaskId,
                    "updatedAt" to System.currentTimeMillis(),
                    "isDeleted" to false
                )
                batch.set(doc, data, SetOptions.merge())
            }

            for (note in localNotes) {
                val doc = notesRef.document(note.id.toString())
                val data = hashMapOf(
                    "id" to note.id,
                    "dateJalali" to note.dateJalali,
                    "content" to note.content,
                    "tags" to note.tags,
                    "updatedAt" to note.updatedAt,
                    "isDeleted" to false
                )
                batch.set(doc, data, SetOptions.merge())
            }

            batch.commit().await()

            // 2. Fetch remote tasks and merge
            _syncStatus.update { it.copy(message = "دریافت تغییرات جدید از سایر دستگاه‌ها...") }

            val remoteTasksSnapshot = tasksRef.get().await()
            val remoteTasks = mutableListOf<TaskEntity>()
            for (doc in remoteTasksSnapshot.documents) {
                val isDeleted = doc.getBoolean("isDeleted") ?: false
                val id = doc.getLong("id") ?: continue
                if (isDeleted) {
                    val existing = taskDao.getTaskById(id)
                    if (existing != null) {
                        taskDao.deleteTask(existing)
                    }
                    continue
                }

                val title = doc.getString("title") ?: ""
                val description = doc.getString("description") ?: ""
                val category = doc.getString("category") ?: "عمومی"
                val categoryColor = doc.getString("categoryColor") ?: TaskCategories.getColorHex(category)
                val priorityStr = doc.getString("priority") ?: "MEDIUM"
                val priority = try { TaskPriority.valueOf(priorityStr) } catch (e: Exception) { TaskPriority.MEDIUM }
                val dueDateJalali = doc.getString("dueDateJalali") ?: ""
                val dueTime = doc.getString("dueTime")
                val isCompleted = doc.getBoolean("isCompleted") ?: false
                val completedTimestamp = doc.getLong("completedTimestamp")
                val hasAlarm = doc.getBoolean("hasAlarm") ?: false
                val recurrenceStr = doc.getString("recurrence") ?: "NONE"
                val recurrence = try { TaskRecurrence.valueOf(recurrenceStr) } catch (e: Exception) { TaskRecurrence.NONE }
                val parentRecurringTaskId = doc.getLong("parentRecurringTaskId")

                remoteTasks.add(
                    TaskEntity(
                        id = id,
                        title = title,
                        description = description,
                        category = category,
                        categoryColor = categoryColor,
                        priority = priority,
                        dueDateJalali = dueDateJalali,
                        dueTime = dueTime,
                        isCompleted = isCompleted,
                        completedTimestamp = completedTimestamp,
                        hasAlarm = hasAlarm,
                        recurrence = recurrence,
                        parentRecurringTaskId = parentRecurringTaskId
                    )
                )
            }

            if (remoteTasks.isNotEmpty()) {
                taskDao.insertTasks(remoteTasks)
            }

            // Merge remote notes
            val remoteNotesSnapshot = notesRef.get().await()
            for (doc in remoteNotesSnapshot.documents) {
                val isDeleted = doc.getBoolean("isDeleted") ?: false
                val id = doc.getLong("id") ?: continue
                if (isDeleted) {
                    noteDao.deleteNoteById(id)
                    continue
                }
                val dateJalali = doc.getString("dateJalali") ?: continue
                val content = doc.getString("content") ?: ""
                val tags = doc.getString("tags") ?: ""
                val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()

                noteDao.insertOrUpdateNote(
                    NoteEntity(
                        id = id,
                        dateJalali = dateJalali,
                        content = content,
                        tags = tags,
                        updatedAt = updatedAt
                    )
                )
            }

            val now = System.currentTimeMillis()
            context.dataStore.edit { prefs ->
                prefs[KEY_LAST_SYNC_TIME] = now
            }

            // Update metadata
            rootRef.set(
                hashMapOf(
                    "syncCode" to code,
                    "lastSyncTimestamp" to now,
                    "totalTasks" to remoteTasks.size
                ),
                SetOptions.merge()
            )

            _syncStatus.update {
                it.copy(
                    state = SyncState.SUCCESS,
                    message = "همگام‌سازی موفق با سرور ابری",
                    lastSyncTimestamp = now,
                    syncedTasksCount = remoteTasks.size
                )
            }

            Result.success(remoteTasks.size)
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed: ${e.message}", e)
            _syncStatus.update {
                it.copy(
                    state = SyncState.ERROR,
                    message = "خطا در همگام‌سازی: ${e.localizedMessage ?: "عدم دسترسی به شبکه"}"
                )
            }
            Result.failure(e)
        }
    }

    /**
     * Backs up all local tasks and notes to Firestore.
     */
    suspend fun backupToCloud(): Result<Int> = withContext(Dispatchers.IO) {
        val code = _syncStatus.value.syncCode
        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال ایجاد نسخه پشتیبان در ابر...") }
        try {
            val rootRef = firestore.collection("sync_spaces").document(code)
            val tasksRef = rootRef.collection("tasks")
            val notesRef = rootRef.collection("notes")

            val localTasks = taskDao.getAllTasksSync()
            val localNotes = noteDao.getAllNotesSync()

            val batch = firestore.batch()
            for (task in localTasks) {
                val doc = tasksRef.document(task.id.toString())
                val data = hashMapOf(
                    "id" to task.id,
                    "title" to task.title,
                    "description" to task.description,
                    "category" to task.category,
                    "categoryColor" to (task.categoryColor ?: TaskCategories.getColorHex(task.category)),
                    "priority" to task.priority.name,
                    "dueDateJalali" to task.dueDateJalali,
                    "dueTime" to task.dueTime,
                    "isCompleted" to task.isCompleted,
                    "completedTimestamp" to task.completedTimestamp,
                    "hasAlarm" to task.hasAlarm,
                    "recurrence" to task.recurrence.name,
                    "parentRecurringTaskId" to task.parentRecurringTaskId,
                    "updatedAt" to System.currentTimeMillis(),
                    "isDeleted" to false
                )
                batch.set(doc, data, SetOptions.merge())
            }

            for (note in localNotes) {
                val doc = notesRef.document(note.id.toString())
                val data = hashMapOf(
                    "id" to note.id,
                    "dateJalali" to note.dateJalali,
                    "content" to note.content,
                    "tags" to note.tags,
                    "updatedAt" to note.updatedAt,
                    "isDeleted" to false
                )
                batch.set(doc, data, SetOptions.merge())
            }

            val now = System.currentTimeMillis()
            val metaDoc = rootRef
            batch.set(
                metaDoc,
                hashMapOf(
                    "syncCode" to code,
                    "lastBackupTimestamp" to now,
                    "taskCount" to localTasks.size,
                    "noteCount" to localNotes.size
                ),
                SetOptions.merge()
            )

            batch.commit().await()

            context.dataStore.edit { it[KEY_LAST_SYNC_TIME] = now }

            _syncStatus.update {
                it.copy(
                    state = SyncState.SUCCESS,
                    message = "پشتیبان‌گیری ابری با موفقیت انجام شد (${localTasks.size} وظیفه)",
                    lastSyncTimestamp = now,
                    syncedTasksCount = localTasks.size
                )
            }
            Result.success(localTasks.size)
        } catch (e: Exception) {
            Log.e(TAG, "Cloud backup failed", e)
            _syncStatus.update {
                it.copy(
                    state = SyncState.ERROR,
                    message = "خطا در پشتیبان‌گیری: ${e.localizedMessage ?: "عدم ارتباط"}"
                )
            }
            Result.failure(e)
        }
    }

    /**
     * Restores tasks and notes from Firestore into local Room database.
     */
    suspend fun restoreFromCloud(): Result<Int> = withContext(Dispatchers.IO) {
        val code = _syncStatus.value.syncCode
        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال بازیابی اطلاعات از فضای ابری...") }
        try {
            val rootRef = firestore.collection("sync_spaces").document(code)
            val tasksSnapshot = rootRef.collection("tasks").get().await()

            val restoredTasks = mutableListOf<TaskEntity>()
            for (doc in tasksSnapshot.documents) {
                val isDeleted = doc.getBoolean("isDeleted") ?: false
                if (isDeleted) continue
                val id = doc.getLong("id") ?: continue
                val title = doc.getString("title") ?: ""
                val description = doc.getString("description") ?: ""
                val category = doc.getString("category") ?: "عمومی"
                val categoryColor = doc.getString("categoryColor") ?: TaskCategories.getColorHex(category)
                val priorityStr = doc.getString("priority") ?: "MEDIUM"
                val priority = try { TaskPriority.valueOf(priorityStr) } catch (e: Exception) { TaskPriority.MEDIUM }
                val dueDateJalali = doc.getString("dueDateJalali") ?: ""
                val dueTime = doc.getString("dueTime")
                val isCompleted = doc.getBoolean("isCompleted") ?: false
                val completedTimestamp = doc.getLong("completedTimestamp")
                val hasAlarm = doc.getBoolean("hasAlarm") ?: false
                val recurrenceStr = doc.getString("recurrence") ?: "NONE"
                val recurrence = try { TaskRecurrence.valueOf(recurrenceStr) } catch (e: Exception) { TaskRecurrence.NONE }
                val parentRecurringTaskId = doc.getLong("parentRecurringTaskId")

                restoredTasks.add(
                    TaskEntity(
                        id = id,
                        title = title,
                        description = description,
                        category = category,
                        categoryColor = categoryColor,
                        priority = priority,
                        dueDateJalali = dueDateJalali,
                        dueTime = dueTime,
                        isCompleted = isCompleted,
                        completedTimestamp = completedTimestamp,
                        hasAlarm = hasAlarm,
                        recurrence = recurrence,
                        parentRecurringTaskId = parentRecurringTaskId
                    )
                )
            }

            if (restoredTasks.isNotEmpty()) {
                taskDao.insertTasks(restoredTasks)
            }

            // Restore notes
            val notesSnapshot = rootRef.collection("notes").get().await()
            for (doc in notesSnapshot.documents) {
                val isDeleted = doc.getBoolean("isDeleted") ?: false
                if (isDeleted) continue
                val id = doc.getLong("id") ?: continue
                val dateJalali = doc.getString("dateJalali") ?: continue
                val content = doc.getString("content") ?: ""
                val tags = doc.getString("tags") ?: ""
                val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()

                noteDao.insertOrUpdateNote(
                    NoteEntity(
                        id = id,
                        dateJalali = dateJalali,
                        content = content,
                        tags = tags,
                        updatedAt = updatedAt
                    )
                )
            }

            val now = System.currentTimeMillis()
            context.dataStore.edit { it[KEY_LAST_SYNC_TIME] = now }

            _syncStatus.update {
                it.copy(
                    state = SyncState.SUCCESS,
                    message = "بازیابی با موفقیت انجام شد (${restoredTasks.size} وظیفه دریافت شد)",
                    lastSyncTimestamp = now,
                    syncedTasksCount = restoredTasks.size
                )
            }
            Result.success(restoredTasks.size)
        } catch (e: Exception) {
            Log.e(TAG, "Cloud restore failed", e)
            _syncStatus.update {
                it.copy(
                    state = SyncState.ERROR,
                    message = "خطا در بازیابی: ${e.localizedMessage ?: "عدم ارتباط"}"
                )
            }
            Result.failure(e)
        }
    }

    /**
     * Listens for real-time changes from other devices in the same sync space.
     */
    private fun startRealtimeListener(code: String) {
        if (code.isBlank()) return
        stopRealtimeListener()
        try {
            val tasksRef = firestore.collection("sync_spaces").document(code).collection("tasks")
            realtimeListener = tasksRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Realtime listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null || snapshot.isEmpty) return@addSnapshotListener

                scope.launch {
                    val incomingTasks = mutableListOf<TaskEntity>()
                    for (doc in snapshot.documents) {
                        val isDeleted = doc.getBoolean("isDeleted") ?: false
                        val id = doc.getLong("id") ?: continue
                        if (isDeleted) {
                            val local = taskDao.getTaskById(id)
                            if (local != null) {
                                taskDao.deleteTask(local)
                            }
                            continue
                        }

                        val title = doc.getString("title") ?: ""
                        val description = doc.getString("description") ?: ""
                        val category = doc.getString("category") ?: "عمومی"
                        val categoryColor = doc.getString("categoryColor") ?: TaskCategories.getColorHex(category)
                        val priorityStr = doc.getString("priority") ?: "MEDIUM"
                        val priority = try { TaskPriority.valueOf(priorityStr) } catch (e: Exception) { TaskPriority.MEDIUM }
                        val dueDateJalali = doc.getString("dueDateJalali") ?: ""
                        val dueTime = doc.getString("dueTime")
                        val isCompleted = doc.getBoolean("isCompleted") ?: false
                        val completedTimestamp = doc.getLong("completedTimestamp")
                        val hasAlarm = doc.getBoolean("hasAlarm") ?: false
                        val recurrenceStr = doc.getString("recurrence") ?: "NONE"
                        val recurrence = try { TaskRecurrence.valueOf(recurrenceStr) } catch (e: Exception) { TaskRecurrence.NONE }
                        val parentRecurringTaskId = doc.getLong("parentRecurringTaskId")

                        incomingTasks.add(
                            TaskEntity(
                                id = id,
                                title = title,
                                description = description,
                                category = category,
                                categoryColor = categoryColor,
                                priority = priority,
                                dueDateJalali = dueDateJalali,
                                dueTime = dueTime,
                                isCompleted = isCompleted,
                                completedTimestamp = completedTimestamp,
                                hasAlarm = hasAlarm,
                                recurrence = recurrence,
                                parentRecurringTaskId = parentRecurringTaskId
                            )
                        )
                    }

                    if (incomingTasks.isNotEmpty()) {
                        taskDao.insertTasks(incomingTasks)
                        _syncStatus.update {
                            it.copy(
                                lastSyncTimestamp = System.currentTimeMillis(),
                                syncedTasksCount = incomingTasks.size
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting realtime listener", e)
        }
    }

    private fun stopRealtimeListener() {
        realtimeListener?.remove()
        realtimeListener = null
    }

    /**
     * Mark a task as deleted in the cloud so other devices sync the deletion.
     */
    fun deleteTaskFromCloud(taskId: Long) {
        val code = _syncStatus.value.syncCode
        if (code.isBlank()) return
        scope.launch {
            try {
                firestore.collection("sync_spaces")
                    .document(code)
                    .collection("tasks")
                    .document(taskId.toString())
                    .set(hashMapOf("isDeleted" to true, "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to mark task $taskId as deleted in cloud", e)
            }
        }
    }

    /**
     * Sync single task immediately to the cloud.
     */
    fun pushTaskToCloud(task: TaskEntity) {
        val code = _syncStatus.value.syncCode
        if (code.isBlank()) return
        scope.launch {
            try {
                val doc = firestore.collection("sync_spaces")
                    .document(code)
                    .collection("tasks")
                    .document(task.id.toString())
                val data = hashMapOf(
                    "id" to task.id,
                    "title" to task.title,
                    "description" to task.description,
                    "category" to task.category,
                    "categoryColor" to (task.categoryColor ?: TaskCategories.getColorHex(task.category)),
                    "priority" to task.priority.name,
                    "dueDateJalali" to task.dueDateJalali,
                    "dueTime" to task.dueTime,
                    "isCompleted" to task.isCompleted,
                    "completedTimestamp" to task.completedTimestamp,
                    "hasAlarm" to task.hasAlarm,
                    "recurrence" to task.recurrence.name,
                    "parentRecurringTaskId" to task.parentRecurringTaskId,
                    "updatedAt" to System.currentTimeMillis(),
                    "isDeleted" to false
                )
                doc.set(data, SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to push task ${task.id} to cloud", e)
            }
        }
    }
}
