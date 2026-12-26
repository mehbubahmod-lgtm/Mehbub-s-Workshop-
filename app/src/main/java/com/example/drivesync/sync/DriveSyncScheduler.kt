package com.example.drivesync.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

class DriveSyncScheduler(context: Context) {

    private val workManager: WorkManager = WorkManager.getInstance(context.applicationContext)

    fun triggerImmediateSync(
        wifiOnly: Boolean,
        batchSize: Int = DriveSyncWorker.DEFAULT_BATCH_SIZE,
    ) {
        val constraints = buildConstraints(wifiOnly)
        val request = OneTimeWorkRequestBuilder<DriveSyncWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(DriveSyncWorker.KEY_BATCH_SIZE to batchSize))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG_DRIVE_SYNC)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun schedulePeriodicSync(
        wifiOnly: Boolean,
        repeatIntervalHours: Long = 6L,
        batchSize: Int = DriveSyncWorker.DEFAULT_BATCH_SIZE,
    ) {
        val constraints = buildConstraints(wifiOnly)
        val request = PeriodicWorkRequestBuilder<DriveSyncWorker>(
            repeatIntervalHours.coerceAtLeast(1L),
            TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .setInputData(workDataOf(DriveSyncWorker.KEY_BATCH_SIZE to batchSize))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(TAG_DRIVE_SYNC)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun observeImmediateSyncRunning(): Flow<Boolean> {
        return workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_IMMEDIATE_WORK_NAME)
            .map { infos ->
                infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
            }
    }

    fun cancelAllSync() {
        workManager.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK_NAME)
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
    }

    private fun buildConstraints(wifiOnly: Boolean): Constraints {
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        return Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()
    }

    companion object {
        const val UNIQUE_IMMEDIATE_WORK_NAME = "drive_sync_immediate"
        const val UNIQUE_PERIODIC_WORK_NAME = "drive_sync_periodic"
        const val TAG_DRIVE_SYNC = "drive_sync_tag"
    }
}
