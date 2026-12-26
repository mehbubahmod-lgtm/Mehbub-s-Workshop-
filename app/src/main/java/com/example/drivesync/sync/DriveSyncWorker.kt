package com.example.drivesync.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf

class DriveSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val syncManager: DriveSyncManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val batchSize = inputData.getInt(KEY_BATCH_SIZE, DEFAULT_BATCH_SIZE)
        return when (val outcome = syncManager.syncPendingBatch(batchSize = batchSize)) {
            is BatchSyncOutcome.Completed -> {
                Result.success(
                    workDataOf(
                        KEY_SYNCED_COUNT to outcome.syncedCount,
                        KEY_SKIPPED_COUNT to outcome.skippedCount,
                    )
                )
            }
            is BatchSyncOutcome.QuotaFullStop -> {
                // Do NOT return Result.retry() when Drive storage is full; stop immediately.
                Result.failure(
                    workDataOf(
                        KEY_SYNCED_COUNT to outcome.syncedCount,
                        KEY_ERROR_MESSAGE to outcome.message,
                        KEY_QUOTA_FULL to true,
                    )
                )
            }
            is BatchSyncOutcome.AuthError -> {
                Result.failure(
                    workDataOf(KEY_ERROR_MESSAGE to outcome.message)
                )
            }
            is BatchSyncOutcome.RetryNeeded -> {
                if (runAttemptCount < MAX_WORK_ATTEMPTS) {
                    Result.retry()
                } else {
                    Result.failure(
                        workDataOf(
                            KEY_SYNCED_COUNT to outcome.syncedCount,
                            KEY_ERROR_MESSAGE to outcome.reason,
                        )
                    )
                }
            }
        }
    }

    companion object {
        const val KEY_BATCH_SIZE = "batch_size"
        const val KEY_SYNCED_COUNT = "synced_count"
        const val KEY_SKIPPED_COUNT = "skipped_count"
        const val KEY_ERROR_MESSAGE = "error_message"
        const val KEY_QUOTA_FULL = "quota_full"
        const val DEFAULT_BATCH_SIZE = 10
        private const val MAX_WORK_ATTEMPTS = 5
    }
}
