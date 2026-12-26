package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

object SyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val CONFLICT = "CONFLICT"
}

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "সাধারণ",
    val colorKey: String = "ivory",
    val isPinned: Boolean = false,
    val isChecklist: Boolean = false,
    val folderId: Long? = null,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val photoPaths: String = "",
    val linkedDriveItemId: Long? = null,
    val googleDriveFileId: String? = null,
    val syncedAt: Long? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val syncUuid: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "drive_folders")
data class DriveFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val colorKey: String = "teal",
    val syncUuid: String = UUID.randomUUID().toString(),
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val googleDriveFileId: String? = null,
    val syncedAt: Long? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "drive_items")
data class DriveItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mimeType: String,
    val fileType: String, // image, pdf, text, audio, other
    val sizeBytes: Long,
    val localPath: String,
    val folderId: Long? = null,
    val sourceApp: String = "drive", // drive, notes, downloader
    val isStarred: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val linkedNoteId: Long? = null,
    val googleDriveFileId: String? = null,
    val syncedAt: Long? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val syncUuid: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "scan_folders")
data class ScanFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val colorKey: String = "indigo",
    val syncUuid: String = UUID.randomUUID().toString(),
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val googleDriveFileId: String? = null,
    val syncedAt: Long? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "scan_documents")
data class ScanDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, // PDF filename such as Example.pdf
    val pdfPath: String,
    val pdfSizeBytes: Long = 0L,
    val filterMode: String = "enhanced", // original, bw, enhanced, warm
    val pageCount: Int = 1,
    val folderId: Long? = null,
    val detectedTitle: String = "",
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val syncUuid: String = UUID.randomUUID().toString(),
    val googleDriveFileId: String? = null,
    val syncedAt: Long? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey val syncKey: String, // "note:uuid", "item:uuid", "scan:uuid", "folder:uuid", "scan_folder:uuid"
    val itemType: String, // note, drive_file, scan_pdf, mp3, folder, scan_folder
    val localId: Long,
    val syncUuid: String,
    val action: String = "UPLOAD", // UPLOAD, DOWNLOAD
    val fileSizeBytes: Long = 0L,
    val retryCount: Int = 0,
    val nextRetryAt: Long = 0L,
    val lastError: String? = null,
    val enqueuedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
