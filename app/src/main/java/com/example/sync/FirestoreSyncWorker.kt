package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.NoteRepository
import com.example.data.TaskRepository
import com.example.ui.settings.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker that periodically or reactively synchronizes
 * local Room database tasks and user settings with Cloud Firestore.
 *
 * Guarantees consistency across multiple devices even when the app is closed,
 * backgrounded, or when network connectivity is intermittently restored.
 */
class FirestoreSyncWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Starting background Firestore sync execution...")
            val settings = AppSettings(context)
            if (!settings.isRealtimeSyncEnabled) {
                Log.d(TAG, "Cloud sync is disabled in settings. Skipping worker execution.")
                return@withContext Result.success()
            }

            val db = AppDatabase.getDatabase(context)
            val repository = TaskRepository(db.taskDao())
            val noteRepository = NoteRepository(db.noteDao())

            val syncSuccess = FirestoreSyncManager.syncAllBidirectional(
                context = context,
                repository = repository,
                noteRepository = noteRepository,
                settings = settings
            )

            if (syncSuccess) {
                Log.d(TAG, "Background Firestore sync succeeded.")
                Result.success()
            } else {
                Log.w(TAG, "Background Firestore sync encountered an issue. Retrying with backoff...")
                if (runAttemptCount < 3) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        } catch (ce: CancellationException) {
            Log.d(TAG, "FirestoreSyncWorker cancelled normally.")
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Error executing FirestoreSyncWorker: ${e.message}", e)
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "FirestoreSyncWorker"
        const val PERIODIC_WORK_NAME = "firestore_periodic_sync_work"
        const val IMMEDIATE_WORK_NAME = "firestore_immediate_sync_work"

        /**
         * Sets up recurring background sync (every 1 hour) with network connectivity constraints.
         */
        fun setupPeriodicSync(context: Context, repeatIntervalHours: Long = 1) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val periodicRequest = PeriodicWorkRequestBuilder<FirestoreSyncWorker>(
                    repeatIntervalHours,
                    TimeUnit.HOURS
                )
                    .setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        15,
                        TimeUnit.MINUTES
                    )
                    .build()

                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    periodicRequest
                )
                Log.d(TAG, "Enqueued periodic Firestore sync work (interval: ${repeatIntervalHours}h)")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule periodic Firestore sync work: ${e.message}")
            }
        }

        /**
         * Enqueues an immediate one-time background sync when changes occur in Room or settings.
         */
        fun enqueueImmediateSync(context: Context) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val immediateRequest = OneTimeWorkRequestBuilder<FirestoreSyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        30,
                        TimeUnit.SECONDS
                    )
                    .build()

                WorkManager.getInstance(context).enqueueUniqueWork(
                    IMMEDIATE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    immediateRequest
                )
                Log.d(TAG, "Enqueued immediate Firestore sync work")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to enqueue immediate Firestore sync work: ${e.message}")
            }
        }

        /**
         * Cancels periodic background sync if disabled.
         */
        fun cancelPeriodicSync(context: Context) {
            try {
                WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
                Log.d(TAG, "Cancelled periodic Firestore sync work")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to cancel periodic Firestore sync work: ${e.message}")
            }
        }
    }
}
