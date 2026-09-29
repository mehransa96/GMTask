package com.example.sync

import android.content.Context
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
import com.example.AppContainer
import java.util.concurrent.TimeUnit

/**
 * Schedules sync rounds through WorkManager so they survive process death, reboots and
 * connectivity loss: the work waits for a network, retries with exponential backoff, and
 * duplicate requests collapse into one unique job.
 */
class SyncScheduler(context: Context) {
    private val appContext = context.applicationContext

    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Debounced one-off sync; repeated calls within the delay are coalesced. */
    fun requestSync() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraint)
            .setInitialDelay(DEBOUNCE_SECONDS, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(appContext)
            .enqueueUniqueWork(UNIQUE_ONE_OFF, ExistingWorkPolicy.REPLACE, request)
    }

    /** Background pull so other devices' changes arrive even if the app is not opened. */
    fun schedulePeriodicSync() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(appContext)
            .enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        private const val UNIQUE_ONE_OFF = "gmtask-sync"
        private const val UNIQUE_PERIODIC = "gmtask-sync-periodic"
        private const val DEBOUNCE_SECONDS = 3L
    }
}

class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val manager = AppContainer.from(applicationContext).syncManager
        val result = manager.syncNow()
        val error = result.exceptionOrNull() as? FirebaseSyncManager.SyncException
        return when {
            result.isSuccess -> Result.success()
            error != null && !error.retryable -> Result.success() // not signed in / not configured
            runAttemptCount >= MAX_ATTEMPTS -> Result.failure()
            else -> Result.retry()
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 8
    }
}
