package com.example.drivesync.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED,
    QUOTA_FULL,
    CONFLICT,
}

@Entity(
    tableName = "drive_sync_queue",
    indices = [
        Index(value = ["localPath"], unique = true),
        Index(value = ["status"]),
    ],
)
data class SyncEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val localPath: String,
    val fileName: String,
    val mimeType: String,
    val sha256: String,
    val sizeBytes: Long,
    val driveFileId: String? = null,
    val status: SyncStatus = SyncStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class SyncStatusCounts(
    val pending: Int = 0,
    val synced: Int = 0,
    val failed: Int = 0,
    val quotaFull: Int = 0,
    val conflict: Int = 0,
) {
    val total: Int get() = pending + synced + failed + quotaFull + conflict
}

class SyncConverters {
    @TypeConverter
    fun fromStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toStatus(raw: String): SyncStatus =
        SyncStatus.entries.firstOrNull { it.name == raw } ?: SyncStatus.PENDING
}
