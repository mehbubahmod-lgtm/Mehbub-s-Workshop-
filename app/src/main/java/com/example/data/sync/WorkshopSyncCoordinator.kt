package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.SyncStatus
import com.example.data.local.WorkshopDatabase
import com.example.data.scan.ScanPdfPipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

data class NetworkStatus(
    val isOnline: Boolean = true,
    val isUnmeteredWifi: Boolean = true,
)

data class RestoreProgressState(
    val isRestoring: Boolean = false,
    val stageLabel: String? = null,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val currentFileName: String? = null,
    val currentFileProgress: Float? = null,
    val deferredMp3Count: Int = 0,
)

class WorkshopSyncCoordinator(
    private val context: Context,
    private val db: WorkshopDatabase,
    private val prefs: PreferencesManager,
    private val driveSync: GoogleDriveSyncManager,
) {
    private val noteDao = db.noteDao()
    private val folderDao = db.driveFolderDao()
    private val itemDao = db.driveItemDao()
    private val scanFolderDao = db.scanFolderDao()
    private val scanDao = db.scanDocumentDao()
    private val queueDao = db.syncQueueDao()

    private val scansDir: File by lazy { File(context.filesDir, "scans").apply { mkdirs() } }

    private val _networkStatus = MutableStateFlow(readCurrentNetworkStatus())
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    private val _restoreProgress = MutableStateFlow(RestoreProgressState())
    val restoreProgress: StateFlow<RestoreProgressState> = _restoreProgress.asStateFlow()

    private var networkCallbackRegistered = false

    fun startNetworkMonitoring(onBackOnline: () -> Unit = {}) {
        refreshNetworkStatus()
        if (networkCallbackRegistered) return
        val cm = runCatching { context.getSystemService(ConnectivityManager::class.java) }.getOrNull() ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                val prevOnline = _networkStatus.value.isOnline
                val updated = refreshNetworkStatus()
                if (!prevOnline && updated.isOnline) {
                    onBackOnline()
                }
            }

            override fun onLost(network: android.net.Network) {
                refreshNetworkStatus()
            }

            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                refreshNetworkStatus()
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallbackRegistered = true
        }
    }

    fun refreshNetworkStatus(): NetworkStatus {
        val status = readCurrentNetworkStatus()
        _networkStatus.value = status
        return status
    }

    private fun readCurrentNetworkStatus(): NetworkStatus = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return@runCatching NetworkStatus(true, true)
        val network = cm.activeNetwork ?: return@runCatching NetworkStatus(false, false)
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching NetworkStatus(false, false)
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        NetworkStatus(online, wifi)
    }.getOrDefault(NetworkStatus(true, true))

    suspend fun enqueueNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = "note:${note.syncUuid}",
                itemType = "note",
                localId = note.id,
                syncUuid = note.syncUuid,
                updatedAt = note.updatedAt,
            )
        )
    }

    suspend fun enqueueFolder(folder: DriveFolderEntity) = withContext(Dispatchers.IO) {
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = "folder:${folder.syncUuid}",
                itemType = "folder",
                localId = folder.id,
                syncUuid = folder.syncUuid,
                updatedAt = folder.updatedAt,
            )
        )
    }

    suspend fun enqueueDriveItem(item: DriveItemEntity) = withContext(Dispatchers.IO) {
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = "item:${item.syncUuid}",
                itemType = if (item.fileType == "audio") "mp3" else "drive_file",
                localId = item.id,
                syncUuid = item.syncUuid,
                fileSizeBytes = item.sizeBytes,
                updatedAt = item.updatedAt,
            )
        )
    }

    suspend fun enqueueScanFolder(folder: ScanFolderEntity) = withContext(Dispatchers.IO) {
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = "scan_folder:${folder.syncUuid}",
                itemType = "scan_folder",
                localId = folder.id,
                syncUuid = folder.syncUuid,
                updatedAt = folder.updatedAt,
            )
        )
    }

    suspend fun enqueueScan(scan: ScanDocumentEntity) = withContext(Dispatchers.IO) {
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = "scan:${scan.syncUuid}",
                itemType = "scan_pdf",
                localId = scan.id,
                syncUuid = scan.syncUuid,
                fileSizeBytes = scan.pdfSizeBytes,
                updatedAt = scan.updatedAt,
            )
        )
    }

    suspend fun resolveScanConflictKeepLocal(scanId: Long) = withContext(Dispatchers.IO) {
        val scan = scanDao.getById(scanId) ?: return@withContext
        val now = System.currentTimeMillis()
        val updated = scan.copy(
            syncStatus = SyncStatus.PENDING,
            syncedAt = null,
            updatedAt = now,
        )
        scanDao.update(updated)
        enqueueScan(updated)
    }

    suspend fun resolveScanConflictUseCloud(scanId: Long, accessToken: String): Result<ScanDocumentEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val scan = scanDao.getById(scanId) ?: error("Scan not found")
                val remoteId = scan.googleDriveFileId ?: error("No cloud file linked")
                val dest = File(scan.pdfPath).takeIf { it.parentFile?.exists() == true }
                    ?: File(scansDir, "scan_${scan.syncUuid.take(12)}.pdf")
                val bytes = driveSync.downloadFileToLocal(accessToken, remoteId, dest)
                val pages = ScanPdfPipeline.readPdfPageCount(dest.absolutePath).coerceAtLeast(1)
                val meta = driveSync.getFileMetadata(accessToken, remoteId)
                val now = System.currentTimeMillis()
                val resolved = scan.copy(
                    title = meta?.name?.let { ScanPdfPipeline.normalizePdfFileName(it) } ?: scan.title,
                    pdfPath = dest.absolutePath,
                    pdfSizeBytes = bytes,
                    pageCount = pages,
                    syncedAt = meta?.modifiedAtMillis?.takeIf { it > 0L } ?: now,
                    syncStatus = SyncStatus.SYNCED,
                    updatedAt = meta?.modifiedAtMillis?.takeIf { it > 0L } ?: now,
                )
                scanDao.update(resolved)
                queueDao.deleteByKey("scan:${resolved.syncUuid}")
                resolved
            }
        }

    suspend fun syncAndRestore(
        accessToken: String,
        forceResync: Boolean = false,
        allowMeteredMp3: Boolean = false,
    ): Result<SyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val net = refreshNetworkStatus()
            val wifiOnly = prefs.mp3WifiOnly.first()
            val cachedRootId = prefs.driveRootFolderId.first()
            val rootFolderId = driveSync.ensureWorkshopFolder(accessToken, cachedRootId)
            prefs.setDriveRootFolderId(rootFolderId)

            // Isolated folders with Legacy Folder Conflict Guard
            val notesFolderId = driveSync.ensureSectionFolder(
                accessToken = accessToken,
                rootFolderId = rootFolderId,
                folderName = GoogleDriveSyncManager.NOTES_FOLDER_NAME,
                cachedId = prefs.driveNotesFolderId.first(),
            )
            prefs.setDriveNotesFolderId(notesFolderId)

            val driveFolderId = driveSync.ensureSectionFolder(
                accessToken = accessToken,
                rootFolderId = rootFolderId,
                folderName = GoogleDriveSyncManager.DRIVE_FOLDER_NAME,
                cachedId = prefs.driveDriveFolderId.first(),
            )
            prefs.setDriveDriveFolderId(driveFolderId)

            val scansFolderId = driveSync.ensureSectionFolder(
                accessToken = accessToken,
                rootFolderId = rootFolderId,
                folderName = GoogleDriveSyncManager.SCANS_FOLDER_NAME,
                cachedId = prefs.driveScansFolderId.first(),
            )
            prefs.setDriveScansFolderId(scansFolderId)

            // First-login / empty-device manifest.json restore (deduplicated)
            var restoredCount = 0
            val currentEmail = prefs.googleEmail.first()
            val lastRestoredEmail = prefs.lastRestoredEmail.first()
            val needsInitialRestore = (currentEmail != null && lastRestoredEmail != currentEmail) ||
                (noteDao.count() == 0 && scanDao.getAllOnce().isEmpty() && itemDao.getAllOnce().isEmpty())

            val manifestRemoteId = prefs.driveManifestFileId.first()
                ?: driveSync.findFileByName(accessToken, GoogleDriveSyncManager.MANIFEST_FILE_NAME, rootFolderId)?.id

            if (needsInitialRestore && !manifestRemoteId.isNullOrBlank()) {
                prefs.setDriveManifestFileId(manifestRemoteId)
                _restoreProgress.value = RestoreProgressState(
                    isRestoring = true,
                    stageLabel = "Google Drive থেকে ব্যাকআপ রিস্টোর হচ্ছে…",
                    completedCount = 0,
                    totalCount = 1,
                )
                val rawManifest = runCatching {
                    driveSync.downloadTextContent(accessToken, manifestRemoteId)
                }.getOrNull()
                val snapshot = rawManifest?.let { SyncManifestCodec.decode(it) }
                if (snapshot != null) {
                    restoredCount = restoreFromManifestSnapshot(
                        snapshot = snapshot,
                        downloadRemoteFile = { remoteId, destFile ->
                            driveSync.downloadFileToLocal(accessToken, remoteId, destFile)
                        },
                    )
                }
                if (!currentEmail.isNullOrBlank()) {
                    prefs.setLastRestoredEmail(currentEmail)
                }
            }

            if (forceResync) {
                queueDao.resetRetriesForForceResync()
            }

            val allScanFolders = scanFolderDao.getAllOnce()
            val allScans = scanDao.getAllOnce()
            val allDriveFolders = folderDao.getAllOnce()
            val allNotes = noteDao.getAllOnce()
            val allFiles = itemDao.getAllOnce()

            val totalWork = allScanFolders.size + allScans.size + allDriveFolders.size + allNotes.size + allFiles.size
            _restoreProgress.value = RestoreProgressState(
                isRestoring = true,
                stageLabel = "Google Drive-এ সিঙ্ক হচ্ছে...",
                totalCount = totalWork,
                completedCount = 0,
            )

            var syncedNotes = 0
            var syncedFiles = 0
            var syncedScans = 0
            var deferredMp3 = 0
            var done = 0
            val now = System.currentTimeMillis()

            // 1. Sync Scan Folders topologically under MehbuberKormoshala/Scans
            val sortedScanFolders = SyncManifestCodec.topologicalSortFolders(
                folders = allScanFolders,
                keySelector = { it.syncUuid },
                parentKeySelector = { f -> f.parentId?.let { pid -> allScanFolders.firstOrNull { it.id == pid }?.syncUuid } },
            )
            val scanFolderRemoteIdByLocalId = allScanFolders
                .mapNotNull { sf -> sf.googleDriveFileId?.let { sf.id to it } }
                .toMap()
                .toMutableMap()

            for (sf in sortedScanFolders) {
                val queueEntry = queueDao.getByKey("scan_folder:${sf.syncUuid}")
                if (shouldAttemptQueueItem(queueEntry, forceResync, now) &&
                    (forceResync || sf.googleDriveFileId == null || sf.updatedAt > (sf.syncedAt ?: 0L) || sf.syncStatus == SyncStatus.PENDING)
                ) {
                    val parentRemoteId = sf.parentId?.let { scanFolderRemoteIdByLocalId[it] } ?: scansFolderId
                    runCatching {
                        val remoteId = driveSync.ensureSyncFolder(
                            accessToken = accessToken,
                            name = sf.name,
                            parentId = parentRemoteId,
                            existingRemoteId = sf.googleDriveFileId,
                            syncUuid = sf.syncUuid,
                            trashed = sf.isTrashed,
                        )
                        scanFolderRemoteIdByLocalId[sf.id] = remoteId
                        scanFolderDao.markSynced(sf.id, remoteId, now)
                        queueDao.deleteByKey("scan_folder:${sf.syncUuid}")
                    }.onFailure { err ->
                        handleQueueFailure("scan_folder:${sf.syncUuid}", "scan_folder", sf.id, sf.syncUuid, 0L, err, queueEntry, now)
                    }
                }
                done++
                _restoreProgress.value = _restoreProgress.value.copy(completedCount = done, currentFileName = sf.name)
            }

            // 2. Sync Drive/Notes Folders topologically under MehbuberKormoshala/Drive
            val sortedDriveFolders = SyncManifestCodec.topologicalSortFolders(
                folders = allDriveFolders,
                keySelector = { it.syncUuid },
                parentKeySelector = { f -> f.parentId?.let { pid -> allDriveFolders.firstOrNull { it.id == pid }?.syncUuid } },
            )
            val driveFolderRemoteIdByLocalId = allDriveFolders
                .mapNotNull { df -> df.googleDriveFileId?.let { df.id to it } }
                .toMap()
                .toMutableMap()

            for (df in sortedDriveFolders) {
                val queueEntry = queueDao.getByKey("folder:${df.syncUuid}")
                if (shouldAttemptQueueItem(queueEntry, forceResync, now) &&
                    (forceResync || df.googleDriveFileId == null || df.updatedAt > (df.syncedAt ?: 0L) || df.syncStatus == SyncStatus.PENDING)
                ) {
                    val parentRemoteId = df.parentId?.let { driveFolderRemoteIdByLocalId[it] } ?: driveFolderId
                    runCatching {
                        val remoteId = driveSync.ensureSyncFolder(
                            accessToken = accessToken,
                            name = df.name,
                            parentId = parentRemoteId,
                            existingRemoteId = df.googleDriveFileId,
                            syncUuid = df.syncUuid,
                            trashed = df.isTrashed,
                        )
                        driveFolderRemoteIdByLocalId[df.id] = remoteId
                        folderDao.markSynced(df.id, remoteId, now)
                        queueDao.deleteByKey("folder:${df.syncUuid}")
                    }.onFailure { err ->
                        handleQueueFailure("folder:${df.syncUuid}", "folder", df.id, df.syncUuid, 0L, err, queueEntry, now)
                    }
                }
                done++
                _restoreProgress.value = _restoreProgress.value.copy(completedCount = done, currentFileName = df.name)
            }

            // 3. Sync Notes under MehbuberKormoshala/Notes
            for (note in allNotes) {
                val queueEntry = queueDao.getByKey("note:${note.syncUuid}")
                val needsPush = forceResync || note.googleDriveFileId == null || note.updatedAt > (note.syncedAt ?: 0L) || note.syncStatus == SyncStatus.PENDING
                if (note.syncStatus != SyncStatus.CONFLICT || forceResync) {
                    if (needsPush && shouldAttemptQueueItem(queueEntry, forceResync, now)) {
                        runCatching {
                            val conflictDetected = !forceResync && hasRemoteConflict(
                                accessToken = accessToken,
                                remoteId = note.googleDriveFileId,
                                localSyncedAt = note.syncedAt,
                                localUpdatedAt = note.updatedAt,
                            )
                            if (conflictDetected) {
                                noteDao.updateSyncStatus(note.id, SyncStatus.CONFLICT)
                                queueDao.deleteByKey("note:${note.syncUuid}")
                            } else {
                                val meta = driveSync.uploadOrUpdateNote(
                                    accessToken = accessToken,
                                    notesFolderId = notesFolderId,
                                    note = note,
                                )
                                noteDao.markSynced(note.id, meta.id, meta.modifiedAtMillis.takeIf { it > 0L } ?: now)
                                queueDao.deleteByKey("note:${note.syncUuid}")
                                syncedNotes++
                            }
                        }.onFailure { err ->
                            handleQueueFailure("note:${note.syncUuid}", "note", note.id, note.syncUuid, note.content.length.toLong(), err, queueEntry, now)
                        }
                    }
                }
                done++
                _restoreProgress.value = _restoreProgress.value.copy(
                    completedCount = done,
                    currentFileName = note.title.ifBlank { "Note" },
                )
            }

            // 4. Sync Drive items under MehbuberKormoshala/Drive
            for (item in allFiles) {
                val file = File(item.localPath)
                if (!file.exists()) {
                    done++
                    continue
                }
                if (item.fileType == "audio" && wifiOnly && !net.isUnmeteredWifi && !allowMeteredMp3 && item.sizeBytes > 2_000_000L) {
                    deferredMp3++
                    done++
                    continue
                }
                val queueEntry = queueDao.getByKey("item:${item.syncUuid}")
                val needsPush = forceResync || item.googleDriveFileId == null || item.updatedAt > (item.syncedAt ?: 0L) || item.syncStatus == SyncStatus.PENDING
                if (item.syncStatus != SyncStatus.CONFLICT || forceResync) {
                    if (needsPush && shouldAttemptQueueItem(queueEntry, forceResync, now)) {
                        runCatching {
                            val conflictDetected = !forceResync && hasRemoteConflict(
                                accessToken = accessToken,
                                remoteId = item.googleDriveFileId,
                                localSyncedAt = item.syncedAt,
                                localUpdatedAt = item.updatedAt,
                            )
                            if (conflictDetected) {
                                itemDao.updateSyncStatus(item.id, SyncStatus.CONFLICT)
                                queueDao.deleteByKey("item:${item.syncUuid}")
                            } else {
                                val targetFolder = item.folderId?.let { driveFolderRemoteIdByLocalId[it] } ?: driveFolderId
                                val meta = driveSync.uploadOrUpdateBinaryFile(
                                    accessToken = accessToken,
                                    targetFolderId = targetFolder,
                                    existingFileId = item.googleDriveFileId,
                                    fileName = item.name,
                                    mimeType = item.mimeType,
                                    localFile = file,
                                    appProperties = mapOf(
                                        GoogleDriveSyncManager.PROP_ITEM_ID to item.syncUuid,
                                        GoogleDriveSyncManager.PROP_ITEM_TYPE to item.fileType,
                                        GoogleDriveSyncManager.PROP_UPDATED_AT to item.updatedAt.toString(),
                                    ),
                                )
                                if (meta != null) {
                                    itemDao.markSynced(item.id, meta.id, meta.modifiedAtMillis.takeIf { it > 0L } ?: now)
                                    queueDao.deleteByKey("item:${item.syncUuid}")
                                    syncedFiles++
                                }
                            }
                        }.onFailure { err ->
                            handleQueueFailure(
                                "item:${item.syncUuid}",
                                if (item.fileType == "audio") "mp3" else "drive_file",
                                item.id,
                                item.syncUuid,
                                item.sizeBytes,
                                err,
                                queueEntry,
                                now,
                            )
                        }
                    }
                }
                done++
                _restoreProgress.value = _restoreProgress.value.copy(
                    completedCount = done,
                    currentFileName = item.name,
                )
            }

            // 5. Sync Scans strictly as PDFs under MehbuberKormoshala/Scans (and its subfolders)
            for (scan in allScans) {
                val pdfFile = File(scan.pdfPath)
                if (!pdfFile.exists() || !pdfFile.isFile || !pdfFile.name.endsWith(".pdf", ignoreCase = true)) {
                    done++
                    continue
                }
                val queueEntry = queueDao.getByKey("scan:${scan.syncUuid}")
                val needsPush = forceResync || scan.googleDriveFileId == null || scan.updatedAt > (scan.syncedAt ?: 0L) || scan.syncStatus == SyncStatus.PENDING
                if (scan.syncStatus != SyncStatus.CONFLICT || forceResync) {
                    if (needsPush && shouldAttemptQueueItem(queueEntry, forceResync, now)) {
                        runCatching {
                            val conflictDetected = !forceResync && hasRemoteConflict(
                                accessToken = accessToken,
                                remoteId = scan.googleDriveFileId,
                                localSyncedAt = scan.syncedAt,
                                localUpdatedAt = scan.updatedAt,
                            )
                            if (conflictDetected) {
                                scanDao.updateSyncStatus(scan.id, SyncStatus.CONFLICT)
                                queueDao.deleteByKey("scan:${scan.syncUuid}")
                            } else {
                                val targetFolderId = scan.folderId?.let { scanFolderRemoteIdByLocalId[it] } ?: scansFolderId
                                val pdfName = ScanPdfPipeline.normalizePdfFileName(scan.title)
                                val meta = driveSync.uploadOrUpdateBinaryFile(
                                    accessToken = accessToken,
                                    targetFolderId = targetFolderId,
                                    existingFileId = scan.googleDriveFileId,
                                    fileName = pdfName,
                                    mimeType = "application/pdf",
                                    localFile = pdfFile,
                                    appProperties = mapOf(
                                        GoogleDriveSyncManager.PROP_ITEM_ID to scan.syncUuid,
                                        GoogleDriveSyncManager.PROP_ITEM_TYPE to "scan_pdf",
                                        GoogleDriveSyncManager.PROP_UPDATED_AT to scan.updatedAt.toString(),
                                    ),
                                )
                                if (meta != null) {
                                    if (scan.isTrashed != meta.trashed) {
                                        driveSync.patchFileMetadata(accessToken, meta.id, trashed = scan.isTrashed)
                                    }
                                    scanDao.markSynced(scan.id, meta.id, meta.modifiedAtMillis.takeIf { it > 0L } ?: now)
                                    queueDao.deleteByKey("scan:${scan.syncUuid}")
                                    syncedScans++
                                }
                            }
                        }.onFailure { err ->
                            handleQueueFailure(
                                "scan:${scan.syncUuid}",
                                "scan_pdf",
                                scan.id,
                                scan.syncUuid,
                                scan.pdfSizeBytes,
                                err,
                                queueEntry,
                                now,
                            )
                        }
                    }
                }
                done++
                _restoreProgress.value = _restoreProgress.value.copy(
                    completedCount = done,
                    currentFileName = scan.title,
                )
            }

            // 6. Publish latest manifest.json to MehbuberKormoshala root
            val latestScanFolders = scanFolderDao.getAllOnce()
            val latestScans = scanDao.getAllOnce()
            val latestDriveFolders = folderDao.getAllOnce()
            val latestNotes = noteDao.getAllOnce()
            val latestItems = itemDao.getAllOnce()
            val manifestBody = SyncManifestCodec.encode(
                scanFolders = latestScanFolders,
                scans = latestScans,
                driveFolders = latestDriveFolders,
                notes = latestNotes,
                driveItems = latestItems,
                exportedAt = now,
            )
            val manifestMeta = driveSync.uploadOrUpdateJsonFile(
                accessToken = accessToken,
                parentFolderId = rootFolderId,
                existingFileId = manifestRemoteId,
                fileName = GoogleDriveSyncManager.MANIFEST_FILE_NAME,
                jsonBody = manifestBody,
            )
            prefs.setDriveManifestFileId(manifestMeta.id)
            if (!currentEmail.isNullOrBlank()) {
                prefs.setLastRestoredEmail(currentEmail)
            }

            prefs.setLastSyncAt(now)
            _restoreProgress.value = RestoreProgressState(deferredMp3Count = deferredMp3)

            SyncSummary(
                syncedNotes = syncedNotes,
                syncedFiles = syncedFiles,
                syncedScans = syncedScans,
                restoredItems = restoredCount,
                deferredMp3Count = deferredMp3,
                rootFolderId = rootFolderId,
                timestamp = now,
            )
        }.onFailure {
            _restoreProgress.value = RestoreProgressState()
        }
    }

    /**
     * Deduplicated restore from decoded manifest.json snapshot.
     * Can run on first login or after clearing app data without producing duplicate folders or PDFs.
     */
    suspend fun restoreFromManifestSnapshot(
        snapshot: SyncManifestSnapshot,
        downloadRemoteFile: suspend (remoteId: String, destFile: File) -> Long,
    ): Int = withContext(Dispatchers.IO) {
        var restored = 0
        val now = System.currentTimeMillis()

        // 1. Restore Scan Folders topologically (deduplicate by syncUuid, googleDriveFileId, or parentId + name)
        val sortedScanFolders = SyncManifestCodec.topologicalSortFolders(
            folders = snapshot.scanFolders,
            keySelector = { it.syncUuid },
            parentKeySelector = { it.parentUuid },
        )
        val existingScanFolders = scanFolderDao.getAllOnce().toMutableList()
        val scanFolderIdByUuid = existingScanFolders.associate { it.syncUuid to it.id }.toMutableMap()

        for (mf in sortedScanFolders) {
            val resolvedParentId = mf.parentUuid?.let { scanFolderIdByUuid[it] }
            val existing = existingScanFolders.firstOrNull {
                it.syncUuid == mf.syncUuid ||
                    (!mf.googleDriveFileId.isNullOrBlank() && it.googleDriveFileId == mf.googleDriveFileId) ||
                    (it.parentId == resolvedParentId && it.name.equals(mf.name, ignoreCase = true))
            }
            if (existing == null) {
                val entity = ScanFolderEntity(
                    name = mf.name,
                    parentId = resolvedParentId,
                    colorKey = mf.colorKey,
                    syncUuid = mf.syncUuid,
                    isTrashed = mf.isTrashed,
                    trashedAt = mf.trashedAt,
                    googleDriveFileId = mf.googleDriveFileId,
                    syncedAt = now,
                    syncStatus = SyncStatus.SYNCED,
                    createdAt = mf.updatedAt.takeIf { it > 0L } ?: now,
                    updatedAt = mf.updatedAt.takeIf { it > 0L } ?: now,
                )
                val id = scanFolderDao.insert(entity)
                val saved = entity.copy(id = id)
                existingScanFolders.add(saved)
                scanFolderIdByUuid[mf.syncUuid] = id
                restored++
            } else {
                scanFolderIdByUuid[mf.syncUuid] = existing.id
                scanFolderIdByUuid[existing.syncUuid] = existing.id
            }
        }

        // 2. Restore Drive/Notes Folders topologically (deduplicate by syncUuid, googleDriveFileId, or parentId + name)
        val sortedDriveFolders = SyncManifestCodec.topologicalSortFolders(
            folders = snapshot.driveFolders,
            keySelector = { it.syncUuid },
            parentKeySelector = { it.parentUuid },
        )
        val existingDriveFolders = folderDao.getAllOnce().toMutableList()
        val driveFolderIdByUuid = existingDriveFolders.associate { it.syncUuid to it.id }.toMutableMap()

        for (mf in sortedDriveFolders) {
            val resolvedParentId = mf.parentUuid?.let { driveFolderIdByUuid[it] }
            val existing = existingDriveFolders.firstOrNull {
                it.syncUuid == mf.syncUuid ||
                    (!mf.googleDriveFileId.isNullOrBlank() && it.googleDriveFileId == mf.googleDriveFileId) ||
                    (it.parentId == resolvedParentId && it.name.equals(mf.name, ignoreCase = true))
            }
            if (existing == null) {
                val entity = DriveFolderEntity(
                    name = mf.name,
                    parentId = resolvedParentId,
                    colorKey = mf.colorKey,
                    syncUuid = mf.syncUuid,
                    isTrashed = mf.isTrashed,
                    trashedAt = mf.trashedAt,
                    googleDriveFileId = mf.googleDriveFileId,
                    syncedAt = now,
                    syncStatus = SyncStatus.SYNCED,
                    createdAt = mf.updatedAt.takeIf { it > 0L } ?: now,
                    updatedAt = mf.updatedAt.takeIf { it > 0L } ?: now,
                )
                val id = folderDao.insert(entity)
                val saved = entity.copy(id = id)
                existingDriveFolders.add(saved)
                driveFolderIdByUuid[mf.syncUuid] = id
                restored++
            } else {
                driveFolderIdByUuid[mf.syncUuid] = existing.id
                driveFolderIdByUuid[existing.syncUuid] = existing.id
            }
        }

        // 3. Restore Scan PDFs (deduplicate by syncUuid, googleDriveFileId, or folderId + normalized title)
        val existingScans = scanDao.getAllOnce().toMutableList()
        for (ms in snapshot.scans) {
            val resolvedFolderId = ms.folderUuid?.let { scanFolderIdByUuid[it] }
            val normalizedTitle = ScanPdfPipeline.normalizePdfFileName(ms.title)
            val existing = existingScans.firstOrNull {
                it.syncUuid == ms.syncUuid ||
                    (!ms.googleDriveFileId.isNullOrBlank() && it.googleDriveFileId == ms.googleDriveFileId) ||
                    (it.folderId == resolvedFolderId && it.title.equals(normalizedTitle, ignoreCase = true))
            }
            val destFile = existing?.pdfPath?.let { File(it) }
                ?: File(scansDir, "scan_${ms.syncUuid.take(12)}.pdf")
            val hasLocalFile = destFile.exists() && destFile.length() > 0L

            if (existing == null) {
                var downloadedBytes = ms.pdfSizeBytes
                if (!hasLocalFile && !ms.googleDriveFileId.isNullOrBlank()) {
                    downloadedBytes = runCatching {
                        downloadRemoteFile(ms.googleDriveFileId, destFile)
                    }.getOrDefault(ms.pdfSizeBytes)
                }
                val actualSize = if (destFile.exists() && destFile.length() > 0L) destFile.length() else downloadedBytes
                val entity = ScanDocumentEntity(
                    title = normalizedTitle,
                    pdfPath = destFile.absolutePath,
                    pdfSizeBytes = actualSize,
                    filterMode = ms.filterMode,
                    pageCount = ms.pageCount,
                    folderId = resolvedFolderId,
                    detectedTitle = ms.detectedTitle,
                    isTrashed = ms.isTrashed,
                    trashedAt = ms.trashedAt,
                    syncUuid = ms.syncUuid,
                    googleDriveFileId = ms.googleDriveFileId,
                    syncedAt = now,
                    syncStatus = SyncStatus.SYNCED,
                    createdAt = ms.updatedAt.takeIf { it > 0L } ?: now,
                    updatedAt = ms.updatedAt.takeIf { it > 0L } ?: now,
                )
                val insertedId = scanDao.insert(entity)
                existingScans.add(entity.copy(id = insertedId))
                restored++
            } else if (!hasLocalFile && !ms.googleDriveFileId.isNullOrBlank()) {
                val downloaded = runCatching { downloadRemoteFile(ms.googleDriveFileId, destFile) }.getOrNull()
                if (downloaded != null && downloaded > 0L) {
                    scanDao.update(
                        existing.copy(
                            pdfPath = destFile.absolutePath,
                            pdfSizeBytes = downloaded,
                            syncedAt = now,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    )
                    restored++
                }
            }
        }

        // 4. Restore Notes (deduplicated by syncUuid or googleDriveFileId)
        val existingNotes = noteDao.getAllOnce().toMutableList()
        for (mn in snapshot.notes) {
            val resolvedFolderId = mn.folderUuid?.let { driveFolderIdByUuid[it] }
            val existing = existingNotes.firstOrNull {
                it.syncUuid == mn.syncUuid ||
                    (!mn.googleDriveFileId.isNullOrBlank() && it.googleDriveFileId == mn.googleDriveFileId)
            }
            if (existing == null) {
                val entity = NoteEntity(
                    title = mn.title,
                    content = mn.content,
                    category = mn.category,
                    colorKey = mn.colorKey,
                    isPinned = mn.isPinned,
                    isChecklist = mn.isChecklist,
                    folderId = resolvedFolderId,
                    isTrashed = mn.isTrashed,
                    trashedAt = mn.trashedAt,
                    googleDriveFileId = mn.googleDriveFileId,
                    syncedAt = now,
                    syncStatus = SyncStatus.SYNCED,
                    syncUuid = mn.syncUuid,
                    createdAt = mn.updatedAt.takeIf { it > 0L } ?: now,
                    updatedAt = mn.updatedAt.takeIf { it > 0L } ?: now,
                )
                val id = noteDao.insert(entity)
                existingNotes.add(entity.copy(id = id))
                restored++
            }
        }

        restored
    }

    private suspend fun hasRemoteConflict(
        accessToken: String,
        remoteId: String?,
        localSyncedAt: Long?,
        localUpdatedAt: Long,
    ): Boolean {
        if (remoteId.isNullOrBlank() || localSyncedAt == null || localSyncedAt <= 0L) return false
        if (localUpdatedAt <= localSyncedAt + 1000L) return false
        val remote = runCatching { driveSync.getFileMetadata(accessToken, remoteId) }.getOrNull() ?: return false
        return remote.modifiedAtMillis > localSyncedAt + 3000L
    }

    private fun shouldAttemptQueueItem(
        entry: SyncQueueEntity?,
        forceResync: Boolean,
        now: Long,
    ): Boolean {
        if (forceResync || entry == null) return true
        return entry.nextRetryAt <= now
    }

    private suspend fun handleQueueFailure(
        syncKey: String,
        itemType: String,
        localId: Long,
        syncUuid: String,
        fileSizeBytes: Long,
        err: Throwable,
        existingEntry: SyncQueueEntity?,
        now: Long,
    ) {
        if (err is CancellationException || err is DriveUnauthorizedException) throw err
        val nextRetries = (existingEntry?.retryCount ?: 0) + 1
        val backoffSeconds = min(300L, 5L * (1L shl min(nextRetries - 1, 5)))
        queueDao.upsert(
            SyncQueueEntity(
                syncKey = syncKey,
                itemType = itemType,
                localId = localId,
                syncUuid = syncUuid,
                fileSizeBytes = fileSizeBytes,
                retryCount = nextRetries,
                nextRetryAt = now + backoffSeconds * 1000L,
                lastError = err.message?.take(140) ?: "Sync failed",
                enqueuedAt = existingEntry?.enqueuedAt ?: now,
                updatedAt = now,
            )
        )
    }
}
