package com.hereliesaz.smartfolders.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Keeps smart folders stocked. Android 8+ delivers no manifest broadcast for installs, so this runs when the
 * app is opened, whenever a folder or the manager opens, and every 6 hours.
 */
class SmartSyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = runCatching { Graph.syncSmart(applicationContext) }.fold({ Result.success() }, { Result.retry() })

    companion object {
        private const val PERIODIC = "smart-sync"
        private const val NOW = "smart-sync-now"
        fun schedule(c: Context) {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<SmartSyncWorker>(6, TimeUnit.HOURS).build())
        }
        fun now(c: Context) = WorkManager.getInstance(c).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SmartSyncWorker>().build())
    }
}
