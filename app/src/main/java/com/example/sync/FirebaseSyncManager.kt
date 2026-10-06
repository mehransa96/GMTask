package com.example.sync

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.example.data.AccountSyncControl
import com.example.data.AppDatabase
import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Date

private val Context.syncDataStore by preferencesDataStore(name = "firebase_sync_prefs")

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
    val isAutoSyncActive: Boolean = true,
    val syncedTasksCount: Int = 0,
    val isCloudAvailable: Boolean = false,
    val isSignedIn: Boolean = false,
    val accountLabel: String = ""
)

/** Hooks the sync engine calls after it changed local rows (reminders, widgets). */
interface SyncLocalChangeListener {
    fun onRemoteTasksApplied(saved: List<TaskEntity>, deleted: List<TaskEntity>)
}

/**
 * Offline-first synchronisation between Room and Cloud Firestore.
 *
 * Data model: `users/{uid}/tasks/{syncId}` and `users/{uid}/notes/{syncId}`; Firestore rules
 * only let a signed-in user touch their own subtree. Room is always the source of truth for
 * the UI; the cloud is a replica.
 *
 * One sync round (serialised by [mutex], safe to call repeatedly):
 *  1. upload pending deletions ([SyncTombstone]) and dirty rows, clearing the dirty flag only
 *     if the row did not change during the upload;
 *  2. download documents changed since the last server-time cursor (with overlap), and merge
 *     each one with [SyncConflictResolver] (last write wins, tombstones respected).
 * Every step is idempotent, so an interrupted round (process death, network loss) is simply
 * completed by the next one. Rounds are scheduled through WorkManager by [SyncScheduler].
 */
class FirebaseSyncManager private constructor(
    private val context: Context,
    private val db: AppDatabase,
    private val scheduler: SyncScheduler,
    private val listener: SyncLocalChangeListener
) : AccountSyncControl {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val mutex = Mutex()
    private var realtimeListeners: List<ListenerRegistration> = emptyList()

    private val taskDao = db.taskDao()
    private val noteDao = db.noteDao()
    private val tombstoneDao = db.syncTombstoneDao()

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val isFirebaseConfigured: Boolean by lazy {
        try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (e: Throwable) {
            false
        }
    }

    private val firestore: FirebaseFirestore? by lazy {
        if (!isFirebaseConfigured) null else runCatching { FirebaseFirestore.getInstance() }
            .onFailure { Log.w(TAG, "Firestore unavailable", it) }
            .getOrNull()
    }

    private val auth: FirebaseAuth? by lazy {
        if (!isFirebaseConfigured) null else runCatching { FirebaseAuth.getInstance() }
            .onFailure { Log.w(TAG, "FirebaseAuth unavailable", it) }
            .getOrNull()
    }

    /** Starts observing auth + preferences. Called once from the application container. */
    fun start() {
        _syncStatus.update { it.copy(isCloudAvailable = firestore != null && auth != null) }
        scope.launch {
            context.syncDataStore.data.collect { prefs ->
                _syncStatus.update {
                    it.copy(
                        lastSyncTimestamp = prefs[KEY_LAST_SYNC_TIME] ?: 0L,
                        isAutoSyncActive = prefs[KEY_AUTO_SYNC] ?: true
                    )
                }
            }
        }
        auth?.addAuthStateListener { fa ->
            val user = fa.currentUser
            _syncStatus.update {
                it.copy(
                    isSignedIn = user != null,
                    accountLabel = user?.email ?: if (user?.isAnonymous == true) "مهمان" else ""
                )
            }
            if (user != null) {
                scope.launch { onSignedIn(user.uid) }
            } else {
                stopRealtimeListeners()
            }
        }
    }

    private suspend fun onSignedIn(uid: String) {
        val prefs = context.syncDataStore.data.first()
        val previousUid = prefs[KEY_LAST_UID].orEmpty()
        when (AccountSwitch.decide(previousUid, uid)) {
            // First account on this device: upload everything that was created offline.
            AccountSwitch.FIRST_ACCOUNT -> {
                db.withTransaction {
                    taskDao.markAllDirty()
                    noteDao.markAllDirty()
                }
                bindAccount(uid)
            }
            AccountSwitch.SAME_ACCOUNT -> Unit
            // The local rows belong to the previous account (its cloud copy stays intact).
            // Keeping them would upload their pending changes, and any later edit, into this
            // account; this account starts from its own full download instead.
            AccountSwitch.OTHER_ACCOUNT -> dropPreviousAccountData(uid)
        }
        if (prefs[KEY_AUTO_SYNC] ?: true) startRealtimeListeners(uid)
        scheduler.requestSync()
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        scope.launch {
            context.syncDataStore.edit { it[KEY_AUTO_SYNC] = enabled }
            val uid = auth?.currentUser?.uid
            if (enabled && uid != null) {
                startRealtimeListeners(uid)
                scheduler.requestSync()
            } else {
                stopRealtimeListeners()
            }
        }
    }

    /** Local data changed; upload soon (debounced, survives process death). */
    override suspend fun <T> withSyncLock(block: suspend () -> T): T = mutex.withLock { block() }

    private suspend fun bindAccount(uid: String) {
        context.syncDataStore.edit {
            it[KEY_LAST_UID] = uid
            it.remove(cursorKey(COLLECTION_TASKS))
            it.remove(cursorKey(COLLECTION_NOTES))
        }
    }

    /**
     * Removes the previous account's rows from this device (not from its cloud space) and binds
     * the device to [uid], both under the sync lock so no round sees the old rows or the old
     * cursors with the new account.
     */
    private suspend fun dropPreviousAccountData(uid: String) = mutex.withLock {
        val tasks = taskDao.getAllTasksSync()
        db.withTransaction {
            taskDao.deleteAllTasks()
            noteDao.deleteAllNotes()
            tombstoneDao.deleteAll()
            db.aiChatDao().clearAllMessages()
            db.aiMemoryDao().clearAllMemories()
        }
        bindAccount(uid)
        _syncStatus.update { it.copy(message = "داده‌های حساب قبلی از این دستگاه برداشته شد؛ اطلاعات این حساب دریافت می‌شود.") }
        // Cancels their reminders and refreshes the widget.
        listener.onRemoteTasksApplied(saved = emptyList(), deleted = tasks)
    }

    /**
     * Forgets which account this device was syncing with. Call inside [withSyncLock] after the
     * local rows are wiped: the next sign-in, to any account, then starts with a full pull
     * instead of an incremental one from a stale cursor.
     */
    override suspend fun forgetAccount() {
        stopRealtimeListeners()
        context.syncDataStore.edit {
            it.remove(KEY_LAST_UID)
            it.remove(KEY_LAST_SYNC_TIME)
            it.remove(cursorKey(COLLECTION_TASKS))
            it.remove(cursorKey(COLLECTION_NOTES))
        }
    }

    fun requestSync() {
        if (_syncStatus.value.isAutoSyncActive) scheduler.requestSync()
    }

    /** Re-uploads every local row (e.g. after the cloud copy was removed). */
    suspend fun backupToCloud(): Result<Int> {
        db.withTransaction {
            taskDao.markAllDirty()
            noteDao.markAllDirty()
        }
        return syncNow()
    }

    /** Downloads the full cloud copy and merges it (never deletes newer local edits). */
    suspend fun restoreFromCloud(): Result<Int> = syncNow(fullPull = true)

    /**
     * Runs one sync round. Returns the number of items uploaded + downloaded.
     * Failures are reported in [syncStatus] with a user-facing Persian message.
     */
    suspend fun syncNow(fullPull: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        val fs = firestore
        val user = auth?.currentUser
        if (fs == null) {
            val msg = "سرویس ابری برای این نسخه پیکربندی نشده است."
            _syncStatus.update { it.copy(state = SyncState.ERROR, message = msg) }
            return@withContext Result.failure(SyncException(msg, retryable = false))
        }
        if (user == null) {
            val msg = "برای همگام‌سازی ابری ابتدا وارد حساب کاربری شوید."
            _syncStatus.update { it.copy(state = SyncState.IDLE, message = msg) }
            return@withContext Result.failure(SyncException(msg, retryable = false))
        }

        mutex.withLock {
            _syncStatus.update { it.copy(state = SyncState.SYNCING, message = "در حال همگام‌سازی…") }
            try {
                val root = fs.collection(COLLECTION_USERS).document(user.uid)
                val tasksCol = root.collection(COLLECTION_TASKS)
                val notesCol = root.collection(COLLECTION_NOTES)

                val uploaded = pushTombstones(fs, tasksCol, notesCol) + pushTasks(fs, tasksCol) + pushNotes(fs, notesCol)
                val downloaded = pullTasks(tasksCol, fullPull) + pullNotes(notesCol, fullPull)

                val now = System.currentTimeMillis()
                context.syncDataStore.edit { it[KEY_LAST_SYNC_TIME] = now }
                _syncStatus.update {
                    it.copy(
                        state = SyncState.SUCCESS,
                        message = "همگام‌سازی کامل شد",
                        lastSyncTimestamp = now,
                        syncedTasksCount = uploaded + downloaded
                    )
                }
                Result.success(uploaded + downloaded)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val (msg, retryable) = describe(e)
                Log.w(TAG, "Sync round failed (${e.javaClass.simpleName})")
                _syncStatus.update { it.copy(state = SyncState.ERROR, message = msg) }
                Result.failure(SyncException(msg, retryable, e))
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Upload
    // ---------------------------------------------------------------------------------------------

    private suspend fun pushTombstones(fs: FirebaseFirestore, tasksCol: CollectionReference, notesCol: CollectionReference): Int {
        val tombstones = tombstoneDao.getAll().filter { it.syncId.isNotBlank() }
        for (chunk in tombstones.chunked(BATCH_LIMIT)) {
            val batch = fs.batch()
            for (t in chunk) {
                val col = if (t.entityType == SyncTombstone.TYPE_NOTE) notesCol else tasksCol
                batch.set(col.document(t.syncId), withServerTime(SyncMapper.tombstoneToRemote(t.syncId, t.deletedAt)), SetOptions.merge())
            }
            batch.commit().await()
            chunk.forEach { tombstoneDao.delete(it.syncId) }
        }
        return tombstones.size
    }

    private suspend fun pushTasks(fs: FirebaseFirestore, col: CollectionReference): Int {
        val dirty = taskDao.getDirtyTasks()
        if (dirty.isEmpty()) return 0
        val parentSyncIds = HashMap<Long, String?>()
        for (chunk in SyncLimits.batches(dirty, SyncLimits::taskBytes, BATCH_LIMIT)) {
            val batch = fs.batch()
            for (task in chunk) {
                val parentSyncId = task.parentRecurringTaskId?.let { pid ->
                    parentSyncIds.getOrPut(pid) { taskDao.getTaskById(pid)?.syncId }
                }
                batch.set(col.document(task.syncId), withServerTime(SyncMapper.taskToRemote(task, parentSyncId)), SetOptions.merge())
            }
            batch.commit().await()
            chunk.forEach { taskDao.markClean(it.syncId, it.updatedAt) }
        }
        return dirty.size
    }

    private suspend fun pushNotes(fs: FirebaseFirestore, col: CollectionReference): Int {
        val dirty = noteDao.getDirtyNotes()
        // A note too large for one cloud document stays dirty, on this device only.
        for (chunk in SyncLimits.batches(dirty, SyncLimits::noteBytes, BATCH_LIMIT)) {
            val batch = fs.batch()
            chunk.forEach { batch.set(col.document(it.syncId), withServerTime(SyncMapper.noteToRemote(it)), SetOptions.merge()) }
            batch.commit().await()
            chunk.forEach { noteDao.markClean(it.syncId, it.updatedAt) }
        }
        return dirty.size
    }

    private fun withServerTime(data: Map<String, Any?>): Map<String, Any?> =
        data + (SyncMapper.FIELD_SERVER_UPDATED_AT to FieldValue.serverTimestamp())

    // ---------------------------------------------------------------------------------------------
    // Download
    // ---------------------------------------------------------------------------------------------

    private suspend fun fetchChanged(col: CollectionReference, collection: String, fullPull: Boolean): List<DocumentSnapshot> {
        val cursor = if (fullPull) 0L else context.syncDataStore.data.first()[cursorKey(collection)] ?: 0L
        val base: Query = if (cursor > 0L) {
            col.whereGreaterThan(SyncMapper.FIELD_SERVER_UPDATED_AT, Timestamp(Date(cursor - CURSOR_OVERLAP_MS)))
        } else {
            col
        }
        val result = ArrayList<DocumentSnapshot>()
        var last: DocumentSnapshot? = null
        do {
            var query = base.orderBy(SyncMapper.FIELD_SERVER_UPDATED_AT).limit(PAGE_SIZE.toLong())
            if (last != null) query = query.startAfter(last)
            val page = query.get().await()
            result += page.documents
            last = page.documents.lastOrNull()
        } while (page.size() == PAGE_SIZE)
        return result
    }

    private suspend fun saveCursor(collection: String, docs: List<DocumentSnapshot>) {
        val maxServerTime = docs.mapNotNull { it.getTimestamp(SyncMapper.FIELD_SERVER_UPDATED_AT)?.toDate()?.time }.maxOrNull()
            ?: return
        context.syncDataStore.edit { prefs ->
            val current = prefs[cursorKey(collection)] ?: 0L
            if (maxServerTime > current) prefs[cursorKey(collection)] = maxServerTime
        }
    }

    private suspend fun pullTasks(col: CollectionReference, fullPull: Boolean): Int {
        val docs = fetchChanged(col, COLLECTION_TASKS, fullPull)
        if (docs.isEmpty()) return 0
        val tombstones = tombstoneDao.getAll().associateBy { it.syncId }
        val saved = ArrayList<TaskEntity>()
        val deleted = ArrayList<TaskEntity>()
        // Series roots first so children can resolve their parent's local id.
        val ordered = docs.sortedBy { (it.data?.get("parentSyncId") as? String) != null }
        db.withTransaction {
            for (doc in ordered) {
                val data = doc.data ?: continue
                val header = SyncMapper.header(doc.id, data)
                val local = taskDao.getTaskBySyncId(header.syncId)
                val tie = local != null && !header.deleted && local.updatedAt == header.updatedAt
                val decision = SyncConflictResolver.decide(
                    local?.updatedAt, tombstones[header.syncId]?.deletedAt, header,
                    localFingerprint = if (tie) SyncMapper.fingerprint(local!!) else null,
                    remoteFingerprint = if (tie) SyncMapper.remoteToTask(doc.id, data, local!!.id, local.parentRecurringTaskId)?.let(SyncMapper::fingerprint) else null
                )
                when (decision) {
                    MergeDecision.APPLY_REMOTE -> {
                        val parentLocalId = (data["parentSyncId"] as? String)?.let { taskDao.getTaskBySyncId(it)?.id }
                        val entity = SyncMapper.remoteToTask(doc.id, data, local?.id ?: 0L, parentLocalId) ?: continue
                        val id = if (local == null) taskDao.insertTask(entity) else entity.id.also { taskDao.updateTask(entity) }
                        tombstoneDao.delete(header.syncId)
                        saved += entity.copy(id = id)
                    }
                    MergeDecision.DELETE_LOCAL -> if (local != null) {
                        taskDao.deleteTask(local)
                        deleted += local
                    }
                    MergeDecision.KEEP_LOCAL, MergeDecision.IGNORE -> Unit
                }
            }
        }
        saveCursor(COLLECTION_TASKS, docs)
        if (saved.isNotEmpty() || deleted.isNotEmpty()) listener.onRemoteTasksApplied(saved, deleted)
        return saved.size + deleted.size
    }

    private suspend fun pullNotes(col: CollectionReference, fullPull: Boolean): Int {
        val docs = fetchChanged(col, COLLECTION_NOTES, fullPull)
        if (docs.isEmpty()) return 0
        val tombstones = tombstoneDao.getAll().associateBy { it.syncId }
        var changed = 0
        db.withTransaction {
            for (doc in docs) {
                val data = doc.data ?: continue
                val header = SyncMapper.header(doc.id, data)
                val local: NoteEntity? = noteDao.getNoteBySyncId(header.syncId)
                val tie = local != null && !header.deleted && local.updatedAt == header.updatedAt
                val decision = SyncConflictResolver.decide(
                    local?.updatedAt, tombstones[header.syncId]?.deletedAt, header,
                    localFingerprint = if (tie) SyncMapper.fingerprint(local!!) else null,
                    remoteFingerprint = if (tie) SyncMapper.remoteToNote(doc.id, data, local!!.id)?.let(SyncMapper::fingerprint) else null
                )
                when (decision) {
                    MergeDecision.APPLY_REMOTE -> {
                        val entity = SyncMapper.remoteToNote(doc.id, data, local?.id ?: 0L) ?: continue
                        noteDao.insertOrUpdateNote(entity)
                        tombstoneDao.delete(header.syncId)
                        changed++
                    }
                    MergeDecision.DELETE_LOCAL -> if (local != null) {
                        noteDao.deleteNote(local)
                        changed++
                    }
                    MergeDecision.KEEP_LOCAL, MergeDecision.IGNORE -> Unit
                }
            }
        }
        saveCursor(COLLECTION_NOTES, docs)
        return changed
    }

    // ---------------------------------------------------------------------------------------------
    // Realtime
    // ---------------------------------------------------------------------------------------------

    /**
     * Listens for changes made by *other* devices and schedules a sync round for them. Merging
     * always happens in [syncNow], so there is exactly one code path that writes remote data.
     */
    private fun startRealtimeListeners(uid: String) {
        val fs = firestore ?: return
        stopRealtimeListeners()
        val since = Timestamp.now()
        val root = fs.collection(COLLECTION_USERS).document(uid)
        realtimeListeners = listOf(COLLECTION_TASKS, COLLECTION_NOTES).map { name ->
            root.collection(name)
                .whereGreaterThan(SyncMapper.FIELD_SERVER_UPDATED_AT, since)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Realtime listener error: ${error.code}")
                        return@addSnapshotListener
                    }
                    if (snapshot == null || snapshot.metadata.hasPendingWrites()) return@addSnapshotListener
                    if (snapshot.documentChanges.isNotEmpty()) scheduler.requestSync()
                }
        }
    }

    private fun stopRealtimeListeners() {
        realtimeListeners.forEach { it.remove() }
        realtimeListeners = emptyList()
    }

    private fun describe(e: Exception): Pair<String, Boolean> = when (e) {
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            FirebaseFirestoreException.Code.INTERNAL -> "اتصال به سرور برقرار نشد؛ بعداً خودکار تلاش می‌شود." to true
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED -> "دسترسی به فضای ابری رد شد؛ دوباره وارد حساب شوید." to false
            else -> "خطا در همگام‌سازی ابری (${e.code.name})" to true
        }
        is IOException -> "اتصال اینترنت در دسترس نیست؛ پس از اتصال خودکار همگام می‌شود." to true
        else -> "خطای غیرمنتظره در همگام‌سازی" to true
    }

    class SyncException(message: String, val retryable: Boolean, cause: Throwable? = null) : Exception(message, cause)

    companion object {
        private const val TAG = "GMTaskSync"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_TASKS = "tasks"
        private const val COLLECTION_NOTES = "notes"

        /** Firestore allows 500 writes per batch; stay well below. */
        private const val BATCH_LIMIT = 400
        private const val PAGE_SIZE = 300
        /** Re-read a small window before the cursor; merging is idempotent. */
        private const val CURSOR_OVERLAP_MS = 60_000L

        private val KEY_LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        private val KEY_AUTO_SYNC = booleanPreferencesKey("auto_sync_enabled_v2")
        private val KEY_LAST_UID = stringPreferencesKey("last_synced_uid")
        private fun cursorKey(collection: String) = longPreferencesKey("pull_cursor_$collection")

        @Volatile
        private var INSTANCE: FirebaseSyncManager? = null

        fun getInstance(
            context: Context,
            db: AppDatabase,
            scheduler: SyncScheduler,
            listener: SyncLocalChangeListener
        ): FirebaseSyncManager = INSTANCE ?: synchronized(this) {
            INSTANCE ?: FirebaseSyncManager(context.applicationContext, db, scheduler, listener).also { INSTANCE = it }
        }
    }
}
