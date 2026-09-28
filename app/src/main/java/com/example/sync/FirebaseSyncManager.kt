package com.example.sync

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.*
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.*

private val Context.dataStore by preferencesDataStore(name = "firebase_sync_prefs")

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
    val syncCode: String = "",
    val isAutoSyncActive: Boolean = false,
    val syncedTasksCount: Int = 0
)

class FirebaseSyncManager private constructor(
    private val context: Context,
    private val taskDao: TaskDao,
    private val noteDao: NoteDao
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var realtimeListener: ListenerRegistration? = null

    private val KEY_SYNC_CODE = stringPreferencesKey("sync_code")
    private val KEY_LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
    private val KEY_AUTO_SYNC = stringPreferencesKey("auto_sync_enabled")

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val firestore: FirebaseFirestore? by lazy {
        try {
            FirebaseFirestore.getInstance()
        } catch (e: Throwable) {
            Log.e(TAG, "Firestore init warning", e)
            null
        }
    }

    init {
        scope.launch {
            context.dataStore.data.collect { prefs ->
                val code = prefs[KEY_SYNC_CODE] ?: ""
                val lastTime = prefs[KEY_LAST_SYNC_TIME] ?: 0L
                val autoSync = (prefs[KEY_AUTO_SYNC] ?: "true") == "true"

                _syncStatus.update {
                    it.copy(
                        syncCode = code,
                        lastSyncTimestamp = lastTime,
                        isAutoSyncActive = autoSync && code.isNotBlank()
                    )
                }

                if (autoSync && code.isNotBlank() && realtimeListener == null) {
                    startRealtimeListener(code)
                }
            }
        }
    }

    companion object {
        private const val TAG = "FirebaseSyncManager"

        @Volatile
        private var INSTANCE: FirebaseSyncManager? = null

        fun getInstance(context: Context, taskDao: TaskDao, noteDao: NoteDao): FirebaseSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirebaseSyncManager(context.applicationContext, taskDao, noteDao).also {
                    INSTANCE = it
                }
            }
        }

        fun generateSyncCode(): String {
            val allowedChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ" // Easy to read, avoids 0/O, 1/I
            val random = SecureRandom()
            val sb = StringBuilder(6)
            for (i in 0 until 6) {
                sb.append(allowedChars[random.nextInt(allowedChars.length)])
            }
            return sb.toString()
        }
    }

    /**
     * Initializes a new unique Sync Code for this device / account.
     */
    suspend fun createNewSyncSpace(): String {
        val newCode = generateSyncCode()
        context.dataStore.edit { prefs ->
            prefs[KEY_SYNC_CODE] = newCode
            prefs[KEY_LAST_SYNC_TIME] = 0L
        }
        _syncStatus.update { it.copy(syncCode = newCode) }
        startRealtimeListener(newCode)
        return newCode
    }

    /**
     * Connects to an existing Sync Code (e.g. shared from another device).
     */
    suspend fun setSyncCode(code: String) {
        joinSyncSpace(code)
    }

    suspend fun joinSyncSpace(code: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val cleanCode = code.trim().uppercase(Locale.ROOT)
        if (cleanCode.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("کد همگام‌سازی نامعتبر است"))
        }

        val fs = firestore ?: return@withContext Result.failure(IllegalStateException("سرویس ابری در دسترس نیست"))
        try {
            _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال بررسی کد...") }
            // Verify if space exists or create entry
            val doc = fs.collection("sync_spaces").document(cleanCode).get().await()
            context.dataStore.edit { prefs ->
                prefs[KEY_SYNC_CODE] = cleanCode
            }
            _syncStatus.update { it.copy(syncCode = cleanCode) }
            startRealtimeListener(cleanCode)

            // Trigger immediate sync
            syncNow()
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to join space $cleanCode", e)
            _syncStatus.update { it.copy(state = SyncState.ERROR, message = "خطا در اتصال به کد") }
            Result.failure(e)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[KEY_AUTO_SYNC] = enabled.toString()
            }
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

        val fs = firestore ?: return@withContext Result.failure(IllegalStateException("سرویس ابری در دسترس نیست"))
        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال اتصال به پایگاه ابری...") }

        try {
            val rootRef = fs.collection("sync_spaces").document(code)
            val tasksRef = rootRef.collection("tasks")
            val notesRef = rootRef.collection("notes")

            // 1. Upload local tasks
            val localTasks = taskDao.getAllTasksSync()
            val localNotes = noteDao.getAllNotesSync()

            _syncStatus.update { it.copy(message = "ارسال ${localTasks.size} وظیفه به سرور...") }

            val batch = fs.batch()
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
                    "recurrenceInterval" to task.recurrenceInterval,
                    "recurrenceDaysOfWeek" to task.recurrenceDaysOfWeek,
                    "recurrenceEndDateJalali" to task.recurrenceEndDateJalali,
                    "recurrenceCount" to task.recurrenceCount,
                    "recurrenceCurrentIndex" to task.recurrenceCurrentIndex,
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
                val recurrenceInterval = (doc.getLong("recurrenceInterval") ?: 1L).toInt()
                val recurrenceDaysOfWeek = doc.getString("recurrenceDaysOfWeek")
                val recurrenceEndDateJalali = doc.getString("recurrenceEndDateJalali")
                val recurrenceCount = doc.getLong("recurrenceCount")?.toInt()
                val recurrenceCurrentIndex = (doc.getLong("recurrenceCurrentIndex") ?: 1L).toInt()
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
                        recurrenceInterval = recurrenceInterval,
                        recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                        recurrenceEndDateJalali = recurrenceEndDateJalali,
                        recurrenceCount = recurrenceCount,
                        recurrenceCurrentIndex = recurrenceCurrentIndex,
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
        val fs = firestore ?: return@withContext Result.failure(IllegalStateException("سرویس ابری در دسترس نیست"))
        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال ایجاد نسخه پشتیبان در ابر...") }
        try {
            val rootRef = fs.collection("sync_spaces").document(code)
            val tasksRef = rootRef.collection("tasks")
            val notesRef = rootRef.collection("notes")

            val localTasks = taskDao.getAllTasksSync()
            val localNotes = noteDao.getAllNotesSync()

            val batch = fs.batch()
            for (task in localTasks) {
                val doc = tasksRef.document(task.id.toString())
                batch.set(
                    doc,
                    hashMapOf(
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
                        "recurrenceInterval" to task.recurrenceInterval,
                        "recurrenceDaysOfWeek" to task.recurrenceDaysOfWeek,
                        "recurrenceEndDateJalali" to task.recurrenceEndDateJalali,
                        "recurrenceCount" to task.recurrenceCount,
                        "recurrenceCurrentIndex" to task.recurrenceCurrentIndex,
                        "parentRecurringTaskId" to task.parentRecurringTaskId,
                        "updatedAt" to System.currentTimeMillis(),
                        "isDeleted" to false
                    ),
                    SetOptions.merge()
                )
            }

            for (note in localNotes) {
                val doc = notesRef.document(note.id.toString())
                batch.set(
                    doc,
                    hashMapOf(
                        "id" to note.id,
                        "dateJalali" to note.dateJalali,
                        "content" to note.content,
                        "tags" to note.tags,
                        "updatedAt" to note.updatedAt,
                        "isDeleted" to false
                    ),
                    SetOptions.merge()
                )
            }

            batch.commit().await()

            val now = System.currentTimeMillis()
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
        val fs = firestore ?: return@withContext Result.failure(IllegalStateException("سرویس ابری در دسترس نیست"))
        _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال بازیابی اطلاعات از ابر...") }
        try {
            val rootRef = fs.collection("sync_spaces").document(code)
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
                val recurrenceInterval = (doc.getLong("recurrenceInterval") ?: 1L).toInt()
                val recurrenceDaysOfWeek = doc.getString("recurrenceDaysOfWeek")
                val recurrenceEndDateJalali = doc.getString("recurrenceEndDateJalali")
                val recurrenceCount = doc.getLong("recurrenceCount")?.toInt()
                val recurrenceCurrentIndex = (doc.getLong("recurrenceCurrentIndex") ?: 1L).toInt()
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
                        recurrenceInterval = recurrenceInterval,
                        recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                        recurrenceEndDateJalali = recurrenceEndDateJalali,
                        recurrenceCount = recurrenceCount,
                        recurrenceCurrentIndex = recurrenceCurrentIndex,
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
        val fs = firestore ?: return
        stopRealtimeListener()
        try {
            val tasksRef = fs.collection("sync_spaces").document(code).collection("tasks")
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
                        val recurrenceInterval = (doc.getLong("recurrenceInterval") ?: 1L).toInt()
                        val recurrenceDaysOfWeek = doc.getString("recurrenceDaysOfWeek")
                        val recurrenceEndDateJalali = doc.getString("recurrenceEndDateJalali")
                        val recurrenceCount = doc.getLong("recurrenceCount")?.toInt()
                        val recurrenceCurrentIndex = (doc.getLong("recurrenceCurrentIndex") ?: 1L).toInt()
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
                                recurrenceInterval = recurrenceInterval,
                                recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                                recurrenceEndDateJalali = recurrenceEndDateJalali,
                                recurrenceCount = recurrenceCount,
                                recurrenceCurrentIndex = recurrenceCurrentIndex,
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
        val fs = firestore ?: return
        scope.launch {
            try {
                fs.collection("sync_spaces")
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
        val fs = firestore ?: return
        scope.launch {
            try {
                val doc = fs.collection("sync_spaces")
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
                    "recurrenceInterval" to task.recurrenceInterval,
                    "recurrenceDaysOfWeek" to task.recurrenceDaysOfWeek,
                    "recurrenceEndDateJalali" to task.recurrenceEndDateJalali,
                    "recurrenceCount" to task.recurrenceCount,
                    "recurrenceCurrentIndex" to task.recurrenceCurrentIndex,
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
