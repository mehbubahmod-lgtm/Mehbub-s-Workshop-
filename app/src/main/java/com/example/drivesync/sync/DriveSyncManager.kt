package com.example.drivesync.sync

import com.example.drivesync.data.local.Sha256Helper
import com.example.drivesync.data.local.SyncDao
import com.example.drivesync.data.local.SyncEntity
import com.example.drivesync.data.local.SyncStatus
import com.example.drivesync.data.local.SyncStatusCounts
import com.example.drivesync.data.remote.AppFolderManager
import com.example.drivesync.data.remote.DriveAuthException
import com.example.drivesync.data.remote.DriveQuotaExceededException
import com.example.drivesync.data.remote.DriveUploadClient
import com.example.drivesync.data.remote.UploadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

sealed interface EnqueueOutcome {
    data class Enqueued(val entityId: Long) : EnqueueOutcome
    data class SkippedUnchanged(val existingDriveFileId: String) : EnqueueOutcome
    data class MissingFile(val localPath: String) : EnqueueOutcome
}

sealed interface BatchSyncOutcome {
    data class Completed(val syncedCount: Int, val skippedCount: Int) : BatchSyncOutcome
    data class RetryNeeded(val syncedCount: Int, val failedCount: Int, val reason: String) : BatchSyncOutcome
    data class QuotaFullStop(val syncedCount: Int, val message: String) : BatchSyncOutcome
    data class AuthError(val message: String) : BatchSyncOutcome
}

/**
 * Reusable module facade isolating all Google Drive sync logic.
 * Can be attached to Notes, Invoices, or Shop Backup workflows.
 */
class DriveSyncManager(
    private val syncDao: SyncDao,
    private val folderManager: AppFolderManager,
    private val uploadClient: DriveUploadClient,
    private val maxItemRetries: Int = 5,
) {

    fun observeCounts(): Flow<SyncStatusCounts> = syncDao.observeStatusRows().map { rows ->
        val byStatus = rows.associate { it.status to it.count }
        SyncStatusCounts(
            pending = byStatus[SyncStatus.PENDING] ?: 0,
            synced = byStatus[SyncStatus.SYNCED] ?: 0,
            failed = byStatus[SyncStatus.FAILED] ?: 0,
            quotaFull = byStatus[SyncStatus.QUOTA_FULL] ?: 0,
            conflict = byStatus[SyncStatus.CONFLICT] ?: 0,
        )
    }

    fun observeAllItems(): Flow<List<SyncEntity>> = syncDao.observeAll()

    suspend fun enqueueFile(
        file: File,
        mimeType: String,
        fileName: String = file.name,
    ): EnqueueOutcome = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) {
            return@withContext EnqueueOutcome.MissingFile(file.absolutePath)
        }
        val sha256 = Sha256Helper.computeSha256(file)
        val existing = syncDao.findByLocalPath(file.absolutePath)

        if (Sha256Helper.isUnchangedSynced(file, sha256, existing)) {
            return@withContext EnqueueOutcome.SkippedUnchanged(existing!!.driveFileId!!)
        }

        val now = System.currentTimeMillis()
        val entity = SyncEntity(
            id = existing?.id ?: 0L,
            localPath = file.absolutePath,
            fileName = fileName,
            mimeType = mimeType,
            sha256 = sha256,
            sizeBytes = file.length(),
            driveFileId = existing?.driveFileId,
            status = SyncStatus.PENDING,
            retryCount = 0,
            lastError = null,
            updatedAt = now,
        )
        val savedId = syncDao.upsert(entity)
        EnqueueOutcome.Enqueued(savedId)
    }

    suspend fun resetQuotaFullToPending(): Int = withContext(Dispatchers.IO) {
        syncDao.resetQuotaFullToPending()
    }

    suspend fun syncPendingBatch(batchSize: Int = 10): BatchSyncOutcome = withContext(Dispatchers.IO) {
        val batch = syncDao.getPendingBatch(batchSize)
        if (batch.isEmpty()) {
            return@withContext BatchSyncOutcome.Completed(syncedCount = 0, skippedCount = 0)
        }

        val folderId = try {
            folderManager.getOrCreateAppFolderId()
        } catch (quota: DriveQuotaExceededException) {
            batch.firstOrNull()?.let { first ->
                syncDao.markQuotaFull(first.id, quota.message ?: "Google Drive storage quota exceeded.")
            }
            return@withContext BatchSyncOutcome.QuotaFullStop(
                syncedCount = 0,
                message = quota.message ?: "Google Drive storage quota exceeded.",
            )
        } catch (auth: DriveAuthException) {
            return@withContext BatchSyncOutcome.AuthError(auth.message ?: "Google Drive authorization required.")
        } catch (e: Exception) {
            return@withContext BatchSyncOutcome.RetryNeeded(
                syncedCount = 0,
                failedCount = batch.size,
                reason = e.message ?: "Unable to resolve Drive app folder.",
            )
        }

        var syncedCount = 0
        var skippedCount = 0
        var retryableFailedCount = 0
        var lastRetryReason = ""

        for (item in batch) {
            if (item.retryCount >= maxItemRetries) {
                continue
            }
            val file = File(item.localPath)
            if (!file.exists() || !file.isFile) {
                syncDao.markFailed(
                    id = item.id,
                    retryCount = maxItemRetries,
                    error = "Local file not found: ${item.localPath}",
                )
                continue
            }

            val currentSha = Sha256Helper.computeSha256(file)
            if (item.status == SyncStatus.SYNCED &&
                !item.driveFileId.isNullOrBlank() &&
                currentSha.equals(item.sha256, ignoreCase = true)
            ) {
                skippedCount++
                continue
            }

            when (
                val result = uploadClient.uploadFile(
                    file = file,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    sha256 = currentSha,
                    parentFolderId = folderId,
                    existingDriveFileId = item.driveFileId,
                )
            ) {
                is UploadResult.Success -> {
                    syncDao.markSynced(
                        id = item.id,
                        driveFileId = result.driveFileId,
                        sha256 = currentSha,
                        sizeBytes = file.length(),
                    )
                    syncedCount++
                }
                is UploadResult.QuotaExceeded -> {
                    syncDao.markQuotaFull(item.id, result.message)
                    // Stop the entire batch immediately instead of retrying infinitely.
                    return@withContext BatchSyncOutcome.QuotaFullStop(
                        syncedCount = syncedCount,
                        message = result.message,
                    )
                }
                is UploadResult.Conflict -> {
                    syncDao.markConflict(item.id, result.message)
                }
                is UploadResult.Unauthorized -> {
                    return@withContext BatchSyncOutcome.AuthError(result.message)
                }
                is UploadResult.RetryableFailure -> {
                    syncDao.markFailed(
                        id = item.id,
                        retryCount = item.retryCount + 1,
                        error = result.message,
                    )
                    retryableFailedCount++
                    lastRetryReason = result.message
                }
                is UploadResult.PermanentFailure -> {
                    syncDao.markFailed(
                        id = item.id,
                        retryCount = maxItemRetries,
                        error = result.message,
                    )
                }
            }
        }

        if (retryableFailedCount > 0) {
            BatchSyncOutcome.RetryNeeded(
                syncedCount = syncedCount,
                failedCount = retryableFailedCount,
                reason = lastRetryReason,
            )
        } else {
            BatchSyncOutcome.Completed(
                syncedCount = syncedCount,
                skippedCount = skippedCount,
            )
        }
    }
}
