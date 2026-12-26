package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE syncUuid = :uuid LIMIT 1")
    suspend fun findBySyncUuid(uuid: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE googleDriveFileId = :remoteId LIMIT 1")
    suspend fun findByDriveFileId(remoteId: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    @Query("UPDATE notes SET isTrashed = 1, isPinned = 0, trashedAt = :now, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAt = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("DELETE FROM notes WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("UPDATE notes SET folderId = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE folderId = :folderId")
    suspend fun clearFolderFromNotes(folderId: Long, now: Long)

    @Query("UPDATE notes SET googleDriveFileId = :remoteId, syncedAt = :syncedAt, syncStatus = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE notes SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String)
}

@Dao
interface DriveFolderDao {
    @Query("SELECT * FROM drive_folders ORDER BY name ASC")
    fun observeAll(): Flow<List<DriveFolderEntity>>

    @Query("SELECT * FROM drive_folders WHERE isTrashed = 0 ORDER BY name ASC")
    fun observeActive(): Flow<List<DriveFolderEntity>>

    @Query("SELECT * FROM drive_folders WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<DriveFolderEntity>>

    @Query("SELECT * FROM drive_folders")
    suspend fun getAllOnce(): List<DriveFolderEntity>

    @Query("SELECT * FROM drive_folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DriveFolderEntity?

    @Query("SELECT * FROM drive_folders WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): DriveFolderEntity?

    @Query("SELECT * FROM drive_folders WHERE syncUuid = :uuid LIMIT 1")
    suspend fun findBySyncUuid(uuid: String): DriveFolderEntity?

    @Query("SELECT * FROM drive_folders WHERE googleDriveFileId = :remoteId LIMIT 1")
    suspend fun findByDriveFileId(remoteId: String): DriveFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: DriveFolderEntity): Long

    @Update
    suspend fun update(folder: DriveFolderEntity)

    @Query("DELETE FROM drive_folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM drive_folders")
    suspend fun count(): Int

    @Query("UPDATE drive_folders SET isTrashed = 1, trashedAt = :now, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE drive_folders SET isTrashed = 0, trashedAt = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("DELETE FROM drive_folders WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("UPDATE drive_folders SET googleDriveFileId = :remoteId, syncedAt = :syncedAt, syncStatus = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE drive_folders SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String)
}

@Dao
interface DriveItemDao {
    @Query("SELECT * FROM drive_items ORDER BY isStarred DESC, updatedAt DESC")
    fun observeAll(): Flow<List<DriveItemEntity>>

    @Query("SELECT * FROM drive_items WHERE isTrashed = 0 ORDER BY isStarred DESC, updatedAt DESC")
    fun observeActive(): Flow<List<DriveItemEntity>>

    @Query("SELECT * FROM drive_items WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<DriveItemEntity>>

    @Query("SELECT * FROM drive_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DriveItemEntity?

    @Query("SELECT * FROM drive_items WHERE syncUuid = :uuid LIMIT 1")
    suspend fun findBySyncUuid(uuid: String): DriveItemEntity?

    @Query("SELECT * FROM drive_items WHERE googleDriveFileId = :remoteId LIMIT 1")
    suspend fun findByDriveFileId(remoteId: String): DriveItemEntity?

    @Query("SELECT * FROM drive_items")
    suspend fun getAllOnce(): List<DriveItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DriveItemEntity): Long

    @Update
    suspend fun update(item: DriveItemEntity)

    @Query("DELETE FROM drive_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE drive_items SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromItems(folderId: Long)

    @Query("UPDATE drive_items SET isTrashed = 1, trashedAt = :now, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE drive_items SET isTrashed = 0, trashedAt = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("UPDATE drive_items SET googleDriveFileId = :remoteId, syncedAt = :syncedAt, syncStatus = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE drive_items SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String)
}

@Dao
interface ScanFolderDao {
    @Query("SELECT * FROM scan_folders ORDER BY name ASC")
    fun observeAll(): Flow<List<ScanFolderEntity>>

    @Query("SELECT * FROM scan_folders WHERE isTrashed = 0 ORDER BY name ASC")
    fun observeActive(): Flow<List<ScanFolderEntity>>

    @Query("SELECT * FROM scan_folders WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<ScanFolderEntity>>

    @Query("SELECT * FROM scan_folders")
    suspend fun getAllOnce(): List<ScanFolderEntity>

    @Query("SELECT * FROM scan_folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanFolderEntity?

    @Query("SELECT * FROM scan_folders WHERE syncUuid = :uuid LIMIT 1")
    suspend fun findBySyncUuid(uuid: String): ScanFolderEntity?

    @Query("SELECT * FROM scan_folders WHERE googleDriveFileId = :remoteId LIMIT 1")
    suspend fun findByDriveFileId(remoteId: String): ScanFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: ScanFolderEntity): Long

    @Update
    suspend fun update(folder: ScanFolderEntity)

    @Query("DELETE FROM scan_folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE scan_folders SET isTrashed = 1, trashedAt = :now, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE scan_folders SET isTrashed = 0, trashedAt = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("DELETE FROM scan_folders WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("UPDATE scan_folders SET googleDriveFileId = :remoteId, syncedAt = :syncedAt, syncStatus = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE scan_folders SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String)
}

@Dao
interface ScanDocumentDao {
    @Query("SELECT * FROM scan_documents ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<ScanDocumentEntity>>

    @Query("SELECT * FROM scan_documents WHERE isTrashed = 0 ORDER BY updatedAt DESC, createdAt DESC")
    fun observeActive(): Flow<List<ScanDocumentEntity>>

    @Query("SELECT * FROM scan_documents WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<ScanDocumentEntity>>

    @Query("SELECT * FROM scan_documents")
    suspend fun getAllOnce(): List<ScanDocumentEntity>

    @Query("SELECT * FROM scan_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanDocumentEntity?

    @Query("SELECT * FROM scan_documents WHERE syncUuid = :uuid LIMIT 1")
    suspend fun findBySyncUuid(uuid: String): ScanDocumentEntity?

    @Query("SELECT * FROM scan_documents WHERE googleDriveFileId = :remoteId LIMIT 1")
    suspend fun findByDriveFileId(remoteId: String): ScanDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scan: ScanDocumentEntity): Long

    @Update
    suspend fun update(scan: ScanDocumentEntity)

    @Query("DELETE FROM scan_documents WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE scan_documents SET folderId = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE folderId = :folderId")
    suspend fun clearFolderFromScans(folderId: Long, now: Long)

    @Query("UPDATE scan_documents SET isTrashed = 1, trashedAt = :now, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE scan_documents SET isTrashed = 0, trashedAt = NULL, updatedAt = :now, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("DELETE FROM scan_documents WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("UPDATE scan_documents SET googleDriveFileId = :remoteId, syncedAt = :syncedAt, syncStatus = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE scan_documents SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String)
}

@Dao
interface SyncQueueDao {
    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue ORDER BY enqueuedAt ASC")
    suspend fun getAllOnce(): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE syncKey = :syncKey LIMIT 1")
    suspend fun getByKey(syncKey: String): SyncQueueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE syncKey = :syncKey")
    suspend fun deleteByKey(syncKey: String)

    @Query("UPDATE sync_queue SET retryCount = 0, nextRetryAt = 0, lastError = NULL")
    suspend fun resetRetriesForForceResync()

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}
