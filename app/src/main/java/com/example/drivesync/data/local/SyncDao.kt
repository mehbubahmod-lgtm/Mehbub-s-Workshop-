package com.example.drivesync.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class StatusCountRow(
    val status: SyncStatus,
    val count: Int,
)

@Dao
interface SyncDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SyncEntity): Long

    @Query("SELECT * FROM drive_sync_queue WHERE localPath = :localPath LIMIT 1")
    suspend fun findByLocalPath(localPath: String): SyncEntity?

    @Query("SELECT * FROM drive_sync_queue WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): SyncEntity?

    @Query(
        """
        SELECT * FROM drive_sync_queue
        WHERE status IN ('PENDING', 'FAILED')
        ORDER BY updatedAt ASC
        LIMIT :limit
        """
    )
    suspend fun getPendingBatch(limit: Int): List<SyncEntity>

    @Query("SELECT * FROM drive_sync_queue ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SyncEntity>>

    @Query("SELECT status, COUNT(*) AS count FROM drive_sync_queue GROUP BY status")
    fun observeStatusRows(): Flow<List<StatusCountRow>>

    @Query(
        """
        UPDATE drive_sync_queue
        SET status = 'SYNCED',
            driveFileId = :driveFileId,
            sha256 = :sha256,
            sizeBytes = :sizeBytes,
            retryCount = 0,
            lastError = NULL,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun markSynced(
        id: Long,
        driveFileId: String,
        sha256: String,
        sizeBytes: Long,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query(
        """
        UPDATE drive_sync_queue
        SET status = 'FAILED',
            retryCount = :retryCount,
            lastError = :error,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun markFailed(
        id: Long,
        retryCount: Int,
        error: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query(
        """
        UPDATE drive_sync_queue
        SET status = 'QUOTA_FULL',
            lastError = :error,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun markQuotaFull(
        id: Long,
        error: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query(
        """
        UPDATE drive_sync_queue
        SET status = 'CONFLICT',
            lastError = :error,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun markConflict(
        id: Long,
        error: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query(
        """
        UPDATE drive_sync_queue
        SET status = 'PENDING',
            lastError = NULL,
            updatedAt = :updatedAt
        WHERE status = 'QUOTA_FULL'
        """
    )
    suspend fun resetQuotaFullToPending(updatedAt: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM drive_sync_queue WHERE id = :id")
    suspend fun deleteById(id: Long)
}
