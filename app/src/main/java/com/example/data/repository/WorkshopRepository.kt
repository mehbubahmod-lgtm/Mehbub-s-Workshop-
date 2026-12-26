package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.local.SyncStatus
import com.example.data.local.WorkshopDatabase
import com.example.data.media.AutoSaveSyncResult
import com.example.data.media.DeviceFolderAutoSaveManager
import com.example.data.media.MediaDeduplicator
import com.example.data.media.WatchedMediaFolder
import com.example.data.music.AudioToMp3Converter
import com.example.data.music.YouTubeAudioCandidate
import com.example.data.music.YouTubeAudioExtractor
import com.example.data.scan.MlKitPageTitleDetector
import com.example.data.scan.PageTitleDetector
import com.example.data.scan.ScanPageDraft
import com.example.data.scan.ScanPdfPipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max

class WorkshopRepository(
    private val context: Context,
    private val db: WorkshopDatabase,
    private val prefs: PreferencesManager,
    val driveSync: com.example.data.sync.GoogleDriveSyncManager = com.example.data.sync.GoogleDriveSyncManager(context),
    private val titleDetector: PageTitleDetector = MlKitPageTitleDetector(),
) {
    private val noteDao = db.noteDao()
    private val folderDao = db.driveFolderDao()
    private val itemDao = db.driveItemDao()
    private val scanFolderDao = db.scanFolderDao()
    private val scanDao = db.scanDocumentDao()
    val syncCoordinator = com.example.data.sync.WorkshopSyncCoordinator(context, db, prefs, driveSync)

    val appContext: Context get() = context.applicationContext

    private val driveDir: File by lazy { File(context.filesDir, "drive").apply { mkdirs() } }
    private val scansDir: File by lazy { File(context.filesDir, "scans").apply { mkdirs() } }
    private val exportDir: File by lazy { File(context.cacheDir, "exports").apply { mkdirs() } }
    private val youTubeExtractor = YouTubeAudioExtractor()

    val notes: Flow<List<NoteEntity>> = noteDao.observeActive()
    val trashedNotes: Flow<List<NoteEntity>> = noteDao.observeTrashed()
    val folders: Flow<List<DriveFolderEntity>> = folderDao.observeActive()
    val trashedFolders: Flow<List<DriveFolderEntity>> = folderDao.observeTrashed()
    val driveItems: Flow<List<DriveItemEntity>> = itemDao.observeActive()
    val scanFolders: Flow<List<ScanFolderEntity>> = scanFolderDao.observeActive()
    val trashedScanFolders: Flow<List<ScanFolderEntity>> = scanFolderDao.observeTrashed()
    val scans: Flow<List<ScanDocumentEntity>> = scanDao.observeActive()
    val trashedScans: Flow<List<ScanDocumentEntity>> = scanDao.observeTrashed()

    val displayName: Flow<String> = prefs.displayName
    val themeMode: Flow<String> = prefs.themeMode
    val appLanguage: Flow<String> = prefs.appLanguage
    val driveGridView: Flow<Boolean> = prefs.driveGridView
    val notesGridView: Flow<Boolean> = prefs.notesGridView
    val googleEmail: Flow<String?> = prefs.googleEmail
    val googleName: Flow<String?> = prefs.googleName
    val autoSyncEnabled: Flow<Boolean> = prefs.autoSyncEnabled
    val lastSyncAt: Flow<Long?> = prefs.lastSyncAt
    val worldClockIds: Flow<List<String>> = prefs.worldClockIds
    val mp3WifiOnly: Flow<Boolean> = prefs.mp3WifiOnly
    val watchedMediaFolders: Flow<List<WatchedMediaFolder>> = prefs.watchedMediaFolders
    val prayerUseAutoLocation: Flow<Boolean> = prefs.prayerUseAutoLocation
    val prayerManualLocation: Flow<com.example.data.prayer.PrayerLocation?> = prefs.prayerManualLocation
    val prayerLastAutoLocation: Flow<com.example.data.prayer.PrayerLocation?> = prefs.prayerLastAutoLocation
    val prayerIsHanafiAsr: Flow<Boolean> = prefs.prayerIsHanafiAsr
    val prayerCalculationMethodId: Flow<String> = prefs.prayerCalculationMethodId
    val pendingSyncCount: Flow<Int> = db.syncQueueDao().observePendingCount()
    val networkStatus = syncCoordinator.networkStatus
    val restoreProgress = syncCoordinator.restoreProgress
    private val autoSaveMutex = Mutex()

    suspend fun setAppLanguage(code: String) = prefs.setAppLanguage(code)
    suspend fun setWorldClockIds(ids: List<String>) = prefs.setWorldClockIds(ids)
    suspend fun saveGoogleAccount(email: String, name: String?) = prefs.saveGoogleAccount(email, name)
    suspend fun clearGoogleAccount() {
        prefs.clearGoogleAccount()
        db.syncQueueDao().clearAll()
    }
    suspend fun setAutoSyncEnabled(enabled: Boolean) = prefs.setAutoSyncEnabled(enabled)
    suspend fun setMp3WifiOnly(enabled: Boolean) = prefs.setMp3WifiOnly(enabled)
    suspend fun setPrayerUseAutoLocation(useAuto: Boolean) = prefs.setPrayerUseAutoLocation(useAuto)
    suspend fun setPrayerManualLocation(location: com.example.data.prayer.PrayerLocation) = prefs.setPrayerManualLocation(location)
    suspend fun setPrayerLastAutoLocation(location: com.example.data.prayer.PrayerLocation) = prefs.setPrayerLastAutoLocation(location)
    suspend fun setPrayerIsHanafiAsr(isHanafi: Boolean) = prefs.setPrayerIsHanafiAsr(isHanafi)
    suspend fun setPrayerCalculationMethodId(methodId: String) = prefs.setPrayerCalculationMethodId(methodId)

    suspend fun syncAllToGoogleDrive(
        accessToken: String,
        forceResync: Boolean = false,
        allowMeteredMp3: Boolean = false,
    ): Result<com.example.data.sync.SyncSummary> =
        syncCoordinator.syncAndRestore(
            accessToken = accessToken,
            forceResync = forceResync,
            allowMeteredMp3 = allowMeteredMp3,
        )

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (prefs.isSeeded.first()) return@withContext
        if (folderDao.count() == 0) {
            folderDao.insert(DriveFolderEntity(name = "আমার নথিপত্র", colorKey = "teal"))
            folderDao.insert(DriveFolderEntity(name = "My Media", colorKey = "blue"))
            folderDao.insert(DriveFolderEntity(name = "নথি ব্যাকআপ", colorKey = "amber"))
        } else if (folderDao.findByName("My Media") == null) {
            folderDao.insert(DriveFolderEntity(name = "My Media", colorKey = "blue"))
        }
        if (noteDao.count() == 0) {
            noteDao.insert(
                NoteEntity(
                    title = "মেহবুবের কর্মশালায় স্বাগতম",
                    content = "এখান থেকেই আপনার তিনটি মিনি-অ্যাপ একসাথে কাজ করে:\n" +
                        "☐ মেহবুবের নথি: দ্রুত নোট ও চেকলিস্ট লিখুন\n" +
                        "☐ ড্রাইভ: ফাইল ও ফোল্ডার গুছিয়ে রাখুন\n" +
                        "☐ স্ক্যানার: কাগজের নথি স্ক্যান করে সরাসরি ড্রাইভে পাঠান\n\n" +
                        "টিপ: যেকোনো নোট খুলে 'ড্রাইভে পাঠান' চাপলে সেটি ফাইল হিসেবে ড্রাইভে সংরক্ষিত হবে।",
                    category = "নির্দেশিকা",
                    colorKey = "mint",
                    isPinned = true,
                )
            )
            noteDao.insert(
                NoteEntity(
                    title = "আজকের কাজের তালিকা",
                    content = "☐ জরুরি নথিপত্র স্ক্যান করা\n☐ ড্রাইভে নতুন ফোল্ডার সাজানো\n☐ সপ্তাহের পরিকল্পনা লিখে রাখা",
                    category = "ব্যক্তিগত",
                    colorKey = "amber",
                    isPinned = false,
                )
            )
        }
        prefs.markSeeded()
    }

    suspend fun ensureMediaFolder(): DriveFolderEntity = withContext(Dispatchers.IO) {
        folderDao.findByName("My Media") ?: DriveFolderEntity(name = "My Media", colorKey = "blue").let {
            val id = folderDao.insert(it)
            it.copy(id = id)
        }
    }

    suspend fun ensureDownloadsFolder(): DriveFolderEntity = withContext(Dispatchers.IO) {
        folderDao.findByName("ডাউনলোডস") ?: DriveFolderEntity(name = "ডাউনলোডস", colorKey = "teal").let {
            val id = folderDao.insert(it)
            it.copy(id = id)
        }
    }

    // Preferences
    suspend fun setDisplayName(name: String) = prefs.setDisplayName(name)
    suspend fun setThemeMode(mode: String) = prefs.setThemeMode(mode)
    suspend fun setDriveGridView(isGrid: Boolean) = prefs.setDriveGridView(isGrid)
    suspend fun setNotesGridView(isGrid: Boolean) = prefs.setNotesGridView(isGrid)

    // Notes
    suspend fun saveNote(
        id: Long,
        title: String,
        content: String,
        category: String,
        colorKey: String,
        isPinned: Boolean,
        linkedDriveItemId: Long?,
        isChecklist: Boolean = false,
        folderId: Long? = null,
        photoPaths: String = "",
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val savedId = if (id == 0L) {
            val newNote = NoteEntity(
                title = title.trim().ifEmpty { if (isChecklist) "নতুন চেকলিস্ট" else "শিরোনামহীন নথি" },
                content = content.trimEnd(),
                category = category.trim().ifEmpty { "সাধারণ" },
                colorKey = colorKey,
                isPinned = isPinned,
                isChecklist = isChecklist,
                folderId = folderId,
                photoPaths = photoPaths,
                linkedDriveItemId = linkedDriveItemId,
                createdAt = now,
                updatedAt = now,
            )
            val newId = noteDao.insert(newNote)
            syncCoordinator.enqueueNote(newNote.copy(id = newId))
            newId
        } else {
            val existing = noteDao.getById(id)
            val updated = (existing ?: NoteEntity(id = id, title = title, content = content)).copy(
                title = title.trim().ifEmpty { if (isChecklist) "নতুন চেকলিস্ট" else "শিরোনামহীন নথি" },
                content = content.trimEnd(),
                category = category.trim().ifEmpty { "সাধারণ" },
                colorKey = colorKey,
                isPinned = isPinned,
                isChecklist = isChecklist,
                folderId = folderId,
                photoPaths = photoPaths,
                linkedDriveItemId = linkedDriveItemId,
                syncStatus = SyncStatus.PENDING,
                updatedAt = now,
            )
            noteDao.update(updated)
            syncCoordinator.enqueueNote(updated)
            id
        }
        savedId
    }

    suspend fun importNotePhotoUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val photoDir = File(context.filesDir, "note_photos").apply { mkdirs() }
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val dest = File(photoDir, "note_img_${System.currentTimeMillis()}_${(100..999).random()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: return@runCatching null
            dest.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        }.getOrNull()
    }

    suspend fun toggleNotePin(note: NoteEntity) = withContext(Dispatchers.IO) {
        val updated = note.copy(
            isPinned = !note.isPinned,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        noteDao.update(updated)
        syncCoordinator.enqueueNote(updated)
    }

    suspend fun toggleNoteChecklistLine(note: NoteEntity, lineIndex: Int) = withContext(Dispatchers.IO) {
        val lines = note.content.split('\n').toMutableList()
        if (lineIndex !in lines.indices) return@withContext
        val line = lines[lineIndex]
        val trimmed = line.trimStart()
        val updatedLine = when {
            trimmed.startsWith("☑ ") -> line.replaceFirst("☑ ", "☐ ")
            trimmed.startsWith("☑") -> line.replaceFirst("☑", "☐ ")
            trimmed.startsWith("☐ ") -> line.replaceFirst("☐ ", "☑ ")
            trimmed.startsWith("☐") -> line.replaceFirst("☐", "☑ ")
            else -> "☑ $trimmed"
        }
        lines[lineIndex] = updatedLine
        val updated = note.copy(
            content = lines.joinToString("\n"),
            isChecklist = true,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        noteDao.update(updated)
        syncCoordinator.enqueueNote(updated)
    }

    suspend fun moveNoteToFolder(noteId: Long, folderId: Long?) = withContext(Dispatchers.IO) {
        val existing = noteDao.getById(noteId) ?: return@withContext
        val updated = existing.copy(
            folderId = folderId,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        noteDao.update(updated)
        syncCoordinator.enqueueNote(updated)
    }

    suspend fun copyNoteToFolder(noteId: Long, targetFolderId: Long?): Long? = withContext(Dispatchers.IO) {
        val existing = noteDao.getById(noteId) ?: return@withContext null
        val now = System.currentTimeMillis()
        val copied = existing.copy(
            id = 0,
            folderId = targetFolderId,
            isPinned = false,
            isTrashed = false,
            trashedAt = null,
            googleDriveFileId = null,
            syncedAt = null,
            syncUuid = java.util.UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
        )
        val newId = noteDao.insert(copied)
        syncCoordinator.enqueueNote(copied.copy(id = newId))
        newId
    }

    suspend fun trashNote(id: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteDao.trashById(id, now)
        noteDao.getById(id)?.let { syncCoordinator.enqueueNote(it) }
    }

    suspend fun restoreNoteFromTrash(id: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteDao.restoreById(id, now)
        noteDao.getById(id)?.let { syncCoordinator.enqueueNote(it) }
    }

    suspend fun permanentlyDeleteNote(id: Long) = withContext(Dispatchers.IO) {
        noteDao.getById(id)?.let { db.syncQueueDao().deleteByKey("note:${it.syncUuid}") }
        noteDao.deleteById(id)
    }

    suspend fun emptyNotesTrash() = withContext(Dispatchers.IO) {
        noteDao.getAllOnce().filter { it.isTrashed }.forEach {
            db.syncQueueDao().deleteByKey("note:${it.syncUuid}")
        }
        noteDao.emptyTrash()
    }

    suspend fun deleteNote(id: Long) = trashNote(id)

    suspend fun exportNoteToDrive(note: NoteEntity): DriveItemEntity = withContext(Dispatchers.IO) {
        val backupFolder = folderDao.findByName("নথি ব্যাকআপ")
            ?: DriveFolderEntity(name = "নথি ব্যাকআপ", colorKey = "amber").let {
                val newId = folderDao.insert(it)
                it.copy(id = newId)
            }

        val safeTitle = note.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(36).ifBlank { "note" }
        val fileName = "${safeTitle}_${System.currentTimeMillis() % 10000}.txt"
        val targetFile = File(driveDir, fileName)
        targetFile.writeText(
            buildString {
                appendLine(note.title)
                appendLine("বিভাগ: ${note.category}")
                appendLine("──────────────────")
                appendLine(note.content)
            }
        )

        val now = System.currentTimeMillis()
        val item = DriveItemEntity(
            name = "$safeTitle.txt",
            mimeType = "text/plain",
            fileType = "text",
            sizeBytes = targetFile.length(),
            localPath = targetFile.absolutePath,
            folderId = backupFolder.id,
            sourceApp = "notes",
            linkedNoteId = note.id,
            createdAt = now,
            updatedAt = now,
        )
        val itemId = itemDao.insert(item)
        val savedItem = item.copy(id = itemId)
        val updatedNote = note.copy(linkedDriveItemId = itemId, updatedAt = now)
        noteDao.update(updatedNote)
        syncCoordinator.enqueueDriveItem(savedItem)
        syncCoordinator.enqueueNote(updatedNote)
        savedItem
    }

    // Drive & Note folders (hierarchical with subfolders + solid color cascade + Trash + syncQueue)
    suspend fun createFolder(name: String, parentId: Long?, colorKey: String = "teal"): Long =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            // Subfolders automatically inherit their parent folder's solid color.
            val effectiveColor = if (parentId != null) {
                folderDao.getById(parentId)?.colorKey ?: colorKey
            } else {
                colorKey
            }
            val entity = DriveFolderEntity(
                name = name.trim().ifEmpty { "নতুন ফোল্ডার" },
                parentId = parentId,
                colorKey = effectiveColor,
                createdAt = now,
                updatedAt = now,
            )
            val newId = folderDao.insert(entity)
            syncCoordinator.enqueueFolder(entity.copy(id = newId))
            newId
        }

    suspend fun renameFolder(folder: DriveFolderEntity, newName: String) =
        withContext(Dispatchers.IO) {
            if (newName.isNotBlank()) {
                val updated = folder.copy(
                    name = newName.trim(),
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = System.currentTimeMillis(),
                )
                folderDao.update(updated)
                syncCoordinator.enqueueFolder(updated)
            }
        }

    suspend fun updateFolderColorCascade(folderId: Long, newColorKey: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val all = folderDao.getAllOnce()
            val toUpdate = mutableSetOf<Long>()
            val stack = ArrayDeque<Long>()
            stack.add(folderId)
            while (stack.isNotEmpty()) {
                val current = stack.removeFirst()
                if (toUpdate.add(current)) {
                    all.filter { it.parentId == current }.forEach { stack.add(it.id) }
                }
            }
            all.filter { it.id in toUpdate }.forEach { target ->
                val updated = target.copy(
                    colorKey = newColorKey,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = now,
                )
                folderDao.update(updated)
                syncCoordinator.enqueueFolder(updated)
            }
        }

    suspend fun trashFolder(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val all = folderDao.getAllOnce()
        val toTrash = mutableSetOf<Long>()
        val stack = ArrayDeque<Long>()
        stack.add(folderId)
        while (stack.isNotEmpty()) {
            val current = stack.removeFirst()
            if (toTrash.add(current)) {
                all.filter { it.parentId == current }.forEach { stack.add(it.id) }
            }
        }
        toTrash.forEach { id ->
            folderDao.trashById(id, now)
            folderDao.getById(id)?.let { syncCoordinator.enqueueFolder(it) }
        }
    }

    suspend fun restoreFolderFromTrash(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        folderDao.restoreById(folderId, now)
        folderDao.getById(folderId)?.let { syncCoordinator.enqueueFolder(it) }
    }

    suspend fun permanentlyDeleteFolder(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        folderDao.getById(folderId)?.let { db.syncQueueDao().deleteByKey("folder:${it.syncUuid}") }
        itemDao.clearFolderFromItems(folderId)
        noteDao.clearFolderFromNotes(folderId, now)
        folderDao.deleteById(folderId)
    }

    suspend fun deleteFolder(folderId: Long) = trashFolder(folderId)

    // Drive items
    suspend fun importUriToDrive(uri: Uri, targetFolderId: Long?): Result<DriveItemEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                val originalName = queryDisplayName(uri) ?: "ফাইল_${System.currentTimeMillis() % 10000}"
                val extension = originalName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
                val storedFileName = "imp_${System.currentTimeMillis()}${if (extension != null) ".$extension" else ""}"
                val destination = File(driveDir, storedFileName)

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destination).use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("ফাইলটি পড়া যায়নি")

                val fileType = when {
                    mimeType.startsWith("image/") -> "image"
                    mimeType.startsWith("video/") -> "video"
                    mimeType.startsWith("audio/") -> "audio"
                    mimeType == "application/pdf" -> "pdf"
                    mimeType.startsWith("text/") -> "text"
                    else -> "other"
                }

                // Prevent saving duplicate photos/videos into My Media
                if (fileType == "image" || fileType == "video") {
                    val existingMedia = itemDao.getAllOnce().filter {
                        !it.isTrashed && (it.fileType == "image" || it.fileType == "video" || it.fileType == "scan")
                    }
                    val dup = MediaDeduplicator.findExistingDuplicate(destination, existingMedia)
                    if (dup != null) {
                        destination.delete()
                        throw DuplicateMediaException(dup.name)
                    }
                }

                val now = System.currentTimeMillis()
                val item = DriveItemEntity(
                    name = originalName,
                    mimeType = mimeType,
                    fileType = fileType,
                    sizeBytes = destination.length(),
                    localPath = destination.absolutePath,
                    folderId = targetFolderId,
                    sourceApp = "drive",
                    createdAt = now,
                    updatedAt = now,
                )
                val insertedId = itemDao.insert(item)
                val savedItem = item.copy(id = insertedId)
                syncCoordinator.enqueueDriveItem(savedItem)
                savedItem
            }
        }

    class DuplicateMediaException(val existingName: String) : IllegalStateException(
        "এই ফাইলটি আগে থেকেই আছে: $existingName"
    )

    suspend fun addOrUpdateWatchedMediaFolder(treeUri: Uri): Result<Pair<WatchedMediaFolder, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                DeviceFolderAutoSaveManager.tryTakePersistableReadPermission(context, treeUri)
                val uriString = treeUri.toString()
                val displayName = DeviceFolderAutoSaveManager.extractFolderDisplayName(context, treeUri)
                val existingList = prefs.watchedMediaFolders.first().toMutableList()
                val existingIdx = existingList.indexOfFirst { it.treeUri == uriString }
                val baseFolder = if (existingIdx >= 0) {
                    existingList[existingIdx].copy(
                        displayName = displayName,
                        autoSaveEnabled = true,
                    )
                } else {
                    WatchedMediaFolder(
                        treeUri = uriString,
                        displayName = displayName,
                        autoSaveEnabled = true,
                    )
                }
                if (existingIdx >= 0) {
                    existingList[existingIdx] = baseFolder
                } else {
                    existingList.add(0, baseFolder)
                }
                prefs.saveWatchedMediaFolders(existingList)
                val syncResult = syncWatchedMediaFolders(targetTreeUri = uriString)
                val refreshed = prefs.watchedMediaFolders.first()
                    .firstOrNull { it.treeUri == uriString } ?: baseFolder
                refreshed to syncResult.newlySavedCount
            }
        }

    suspend fun toggleWatchedFolderAutoSave(treeUri: String, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            val updated = prefs.watchedMediaFolders.first().map { folder ->
                if (folder.treeUri == treeUri) folder.copy(autoSaveEnabled = enabled) else folder
            }
            prefs.saveWatchedMediaFolders(updated)
            if (enabled) {
                syncWatchedMediaFolders(targetTreeUri = treeUri)
            }
        }

    suspend fun removeWatchedMediaFolder(treeUri: String) = withContext(Dispatchers.IO) {
        val current = prefs.watchedMediaFolders.first()
        val remaining = current.filterNot { it.treeUri == treeUri }
        prefs.saveWatchedMediaFolders(remaining)
        runCatching {
            DeviceFolderAutoSaveManager.tryReleasePersistableReadPermission(context, Uri.parse(treeUri))
        }
        // Intentionally NEVER deletes already saved DriveItemEntity copies in My Media.
    }

    suspend fun syncWatchedMediaFolders(targetTreeUri: String? = null): AutoSaveSyncResult =
        autoSaveMutex.withLock {
            withContext(Dispatchers.IO) {
                val folders = prefs.watchedMediaFolders.first()
                if (folders.isEmpty()) return@withContext AutoSaveSyncResult()

                val knownKeys = prefs.autoSavedMediaKeys.first().toMutableSet()
                val newlyRecordedKeys = HashSet<String>()
                val mediaFolder = ensureMediaFolder()
                var totalNewlySaved = 0
                var totalDeviceCount = 0
                var foldersSynced = 0
                var failedFolders = 0

                val updatedFolders = folders.map { folder ->
                    val shouldScan = if (targetTreeUri != null) {
                        folder.treeUri == targetTreeUri
                    } else {
                        folder.autoSaveEnabled
                    }
                    if (!shouldScan) {
                        return@map folder
                    }

                    val uri = runCatching { Uri.parse(folder.treeUri) }.getOrNull()
                        ?: return@map folder.also { failedFolders++ }

                    val docs = runCatching {
                        DeviceFolderAutoSaveManager.listMediaDocuments(context, uri)
                    }.getOrElse {
                        failedFolders++
                        return@map folder
                    }

                    foldersSynced++
                    totalDeviceCount += docs.size
                    var savedInFolderNow = 0

                    for (doc in docs) {
                        val sourceKey = DeviceFolderAutoSaveManager.buildSourceKey(doc)
                        if (sourceKey in knownKeys) continue

                        when (copyDeviceMediaIndependently(doc, mediaFolder.id)) {
                            DeviceMediaCopyOutcome.Saved -> {
                                knownKeys.add(sourceKey)
                                newlyRecordedKeys.add(sourceKey)
                                savedInFolderNow++
                                totalNewlySaved++
                            }
                            DeviceMediaCopyOutcome.Duplicate -> {
                                knownKeys.add(sourceKey)
                                newlyRecordedKeys.add(sourceKey)
                            }
                            DeviceMediaCopyOutcome.Failed -> Unit
                        }
                    }

                    folder.copy(
                        deviceItemCount = docs.size,
                        savedCount = folder.savedCount + savedInFolderNow,
                        lastSyncedAt = System.currentTimeMillis(),
                    )
                }

                prefs.saveWatchedMediaFolders(updatedFolders)
                if (newlyRecordedKeys.isNotEmpty()) {
                    prefs.addAutoSavedMediaKeys(newlyRecordedKeys)
                }

                AutoSaveSyncResult(
                    newlySavedCount = totalNewlySaved,
                    totalDeviceMediaCount = totalDeviceCount,
                    foldersSynced = foldersSynced,
                    failedFolders = failedFolders,
                )
            }
        }

    private sealed interface DeviceMediaCopyOutcome {
        data object Saved : DeviceMediaCopyOutcome
        data object Duplicate : DeviceMediaCopyOutcome
        data object Failed : DeviceMediaCopyOutcome
    }

    private suspend fun copyDeviceMediaIndependently(
        doc: com.example.data.media.DeviceMediaDocument,
        targetFolderId: Long,
    ): DeviceMediaCopyOutcome {
        return runCatching {
            val resolver = context.contentResolver
            val extension = doc.displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
                ?: if (doc.mimeType.startsWith("video/")) "mp4" else "jpg"
            val storedFileName = "vault_${System.currentTimeMillis()}_${doc.docId.hashCode().ushr(1)}.$extension"
            val destination = File(driveDir, storedFileName)

            resolver.openInputStream(doc.uri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: return@runCatching DeviceMediaCopyOutcome.Failed

            if (!destination.exists() || destination.length() == 0L) {
                destination.delete()
                return@runCatching DeviceMediaCopyOutcome.Failed
            }

            // Skip if an identical photo/video (same size & SHA-256) already exists in My Media
            val existingMedia = itemDao.getAllOnce().filter {
                !it.isTrashed && (it.fileType == "image" || it.fileType == "video" || it.fileType == "scan")
            }
            val duplicate = MediaDeduplicator.findExistingDuplicate(destination, existingMedia)
            if (duplicate != null) {
                destination.delete()
                return@runCatching DeviceMediaCopyOutcome.Duplicate
            }

            val fileType = if (doc.mimeType.startsWith("video/")) "video" else "image"
            val now = System.currentTimeMillis()
            val item = DriveItemEntity(
                name = doc.displayName,
                mimeType = doc.mimeType,
                fileType = fileType,
                sizeBytes = destination.length(),
                localPath = destination.absolutePath,
                folderId = targetFolderId,
                sourceApp = "media_autosave",
                createdAt = doc.lastModified.takeIf { it > 0L } ?: now,
                updatedAt = doc.lastModified.takeIf { it > 0L } ?: now,
            )
            val insertedId = itemDao.insert(item)
            val savedItem = item.copy(id = insertedId)
            syncCoordinator.enqueueDriveItem(savedItem)
            DeviceMediaCopyOutcome.Saved
        }.getOrDefault(DeviceMediaCopyOutcome.Failed)
    }

    suspend fun downloadUrlToDrive(
        rawUrl: String,
        customName: String?,
        targetFolderId: Long? = null,
        fallbackExtension: String? = null,
        fallbackMimeType: String? = null,
        audioVideoOnly: Boolean = false,
        onResolvedName: ((String) -> Unit)? = null,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<DriveItemEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = YouTubeAudioExtractor.extractFirstUrl(rawUrl)
            require(cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
                "সঠিক http:// বা https:// লিংক দিন"
            }

            if (YouTubeAudioExtractor.isYouTubeUrl(cleanUrl)) {
                return@runCatching downloadYouTubeAudioToDrive(
                    youtubeUrl = cleanUrl,
                    customName = customName,
                    targetFolderId = targetFolderId,
                    onResolvedName = onResolvedName,
                    onProgress = onProgress,
                )
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()

            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "MehbuberKormoshala/1.0 (Android Downloader)")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("ডাউনলোড ব্যর্থ হয়েছে (HTTP ${response.code})")
                }
                val body = response.body ?: throw IllegalStateException("ফাইলের তথ্য পাওয়া যায়নি")
                val totalBytes = body.contentLength()
                val rawHeaderMime = response.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                    ?.takeIf { it.isNotBlank() }
                val headerMime = when {
                    rawHeaderMime != null && rawHeaderMime != "application/octet-stream" -> rawHeaderMime
                    !fallbackMimeType.isNullOrBlank() -> fallbackMimeType.lowercase(Locale.ROOT)
                    else -> "application/octet-stream"
                }

                val dispositionName = response.header("Content-Disposition")
                    ?.let { disp ->
                        Regex("filename\\*?=(?:UTF-8'')?\"?([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
                            .find(disp)?.groupValues?.getOrNull(1)
                    }
                    ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }

                val urlSegment = cleanUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
                    .takeIf { it.isNotBlank() && it != cleanUrl }

                val inferredExt = when {
                    dispositionName?.contains('.') == true -> dispositionName.substringAfterLast('.')
                    urlSegment?.contains('.') == true -> urlSegment.substringAfterLast('.')
                    headerMime == "application/pdf" -> "pdf"
                    headerMime.startsWith("image/") -> headerMime.substringAfter('/')
                    headerMime.startsWith("video/") -> headerMime.substringAfter('/')
                    headerMime.startsWith("audio/") -> when (val sub = headerMime.substringAfter('/')) {
                        "mpeg", "mp3" -> "mp3"
                        "mp4", "x-m4a" -> "m4a"
                        else -> sub
                    }
                    headerMime.startsWith("text/") -> "txt"
                    !fallbackExtension.isNullOrBlank() -> fallbackExtension.trimStart('.')
                    else -> "bin"
                }.lowercase(Locale.ROOT).take(8)

                val audioExts = setOf("mp3", "m4a", "ogg", "oga", "wav", "flac", "aac", "opus", "wma", "weba")
                val videoExts = setOf("mp4", "webm", "mkv", "mov", "avi", "m4v", "3gp", "ts")
                val isAudio = headerMime.startsWith("audio/") || headerMime == "application/ogg" ||
                    (!headerMime.startsWith("video/") && inferredExt in audioExts)
                val isVideo = !isAudio && (headerMime.startsWith("video/") || inferredExt in videoExts)

                if (audioVideoOnly && !isAudio && !isVideo) {
                    throw IllegalArgumentException("শুধুমাত্র অডিও বা ভিডিও ফাইল ডাউনলোড করা যাবে")
                }

                val baseDisplayName = customName?.trim()?.takeIf { it.isNotBlank() }
                    ?: dispositionName?.trim()?.takeIf { it.isNotBlank() }
                    ?: urlSegment?.trim()?.takeIf { it.isNotBlank() }
                    ?: "download_${System.currentTimeMillis() % 10000}.$inferredExt"

                val finalDisplayName = if (baseDisplayName.contains('.')) {
                    baseDisplayName
                } else {
                    "$baseDisplayName.$inferredExt"
                }
                onResolvedName?.invoke(finalDisplayName)

                val storedFileName = "dl_${System.currentTimeMillis()}.$inferredExt"
                val destination = File(driveDir, storedFileName)

                try {
                    body.byteStream().use { input ->
                        FileOutputStream(destination).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, totalBytes)
                            }
                            output.flush()
                        }
                    }
                } catch (e: Throwable) {
                    destination.delete()
                    throw e
                }

                val fileType = when {
                    isAudio -> "audio"
                    isVideo -> "video"
                    headerMime.startsWith("image/") -> "image"
                    headerMime == "application/pdf" -> "pdf"
                    headerMime.startsWith("text/") -> "text"
                    else -> "other"
                }

                val finalFolderId = targetFolderId ?: ensureDownloadsFolder().id
                val now = System.currentTimeMillis()
                val entity = DriveItemEntity(
                    name = finalDisplayName,
                    mimeType = headerMime,
                    fileType = fileType,
                    sizeBytes = destination.length(),
                    localPath = destination.absolutePath,
                    folderId = finalFolderId,
                    sourceApp = "downloader",
                    createdAt = now,
                    updatedAt = now,
                )
                val insertedId = itemDao.insert(entity)
                val savedItem = entity.copy(id = insertedId)
                syncCoordinator.enqueueDriveItem(savedItem)
                savedItem
            }
        }
    }

    private suspend fun downloadYouTubeAudioToDrive(
        youtubeUrl: String,
        customName: String?,
        targetFolderId: Long?,
        onResolvedName: ((String) -> Unit)?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DriveItemEntity {
        val resolved = youTubeExtractor.resolveAudio(youtubeUrl)
        val rawBaseName = customName?.trim()?.takeIf { it.isNotBlank() } ?: resolved.title
        val cleanBaseName = YouTubeAudioExtractor.sanitizeFileName(rawBaseName)
            .let { stripKnownMediaExtension(it) }
            .ifBlank { "youtube_audio" }

        val streamClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

        val triedUrls = HashSet<String>()
        val allCandidates = resolved.candidates.toMutableList()
        var addedFallback = false
        var lastError: Throwable? = null

        var index = 0
        while (index < allCandidates.size) {
            currentCoroutineContext().ensureActive()
            val candidate = allCandidates[index++]
            if (!triedUrls.add(candidate.streamUrl)) continue

            val attempt = tryDownloadAudioCandidate(
                client = streamClient,
                candidate = candidate,
                baseDisplayName = cleanBaseName,
                targetFolderId = targetFolderId,
                onResolvedName = onResolvedName,
                onProgress = onProgress,
            )
            if (attempt.isSuccess) {
                return attempt.getOrThrow()
            }
            lastError = attempt.exceptionOrNull()

            if (index >= allCandidates.size && !addedFallback) {
                addedFallback = true
                allCandidates += youTubeExtractor.resolveFallbackCandidates(resolved.videoId)
            }
        }

        throw (lastError ?: IllegalStateException("YouTube অডিও ডাউনলোড করা যায়নি"))
    }

    private suspend fun tryDownloadAudioCandidate(
        client: OkHttpClient,
        candidate: YouTubeAudioCandidate,
        baseDisplayName: String,
        targetFolderId: Long?,
        onResolvedName: ((String) -> Unit)?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<DriveItemEntity> = runCatching {
        val tempExt = candidate.extension.lowercase(Locale.ROOT).ifBlank { "m4a" }
        val tempFile = File(driveDir, "yt_raw_${System.currentTimeMillis()}.$tempExt")
        var finalFile: File? = null

        try {
            onResolvedName?.invoke("$baseDisplayName.mp3")

            // Try multiple header variants to overcome client/UA-bound HTTP 403 rejections.
            val headerVariants = buildList {
                if (candidate.headers.isNotEmpty()) add(candidate.headers)
                add(emptyMap())
                add(
                    mapOf(
                        "User-Agent" to YouTubeAudioExtractor.DESKTOP_BROWSER_UA,
                        "Origin" to "https://www.youtube.com",
                        "Referer" to "https://www.youtube.com/",
                        "Accept" to "*/*",
                    )
                )
            }.distinct()

            var downloadedMime: String? = null
            var lastHttpError: Throwable? = null
            var downloadedOk = false

            for (headers in headerVariants) {
                currentCoroutineContext().ensureActive()
                tempFile.delete()
                val res = downloadWithChunkedRange(
                    client = client,
                    url = candidate.streamUrl,
                    destination = tempFile,
                    headers = headers,
                    knownTotalBytes = candidate.contentLengthBytes,
                    onProgress = onProgress,
                )
                if (res.isSuccess) {
                    downloadedMime = res.getOrNull()
                    downloadedOk = true
                    break
                }
                lastHttpError = res.exceptionOrNull()
                tempFile.delete()
            }

            if (!downloadedOk || !tempFile.exists() || tempFile.length() <= 0L) {
                throw (lastHttpError ?: IllegalStateException("YouTube অডিও ডাউনলোড ব্যর্থ হয়েছে"))
            }

            val effectiveMime = downloadedMime?.takeIf { it.isNotBlank() } ?: candidate.mimeType
            val alreadyMp3 = effectiveMime == "audio/mpeg" ||
                effectiveMime == "audio/mp3" ||
                tempExt == "mp3"

            val finalExt: String
            val finalMime: String
            val finalFileType: String
            val savedFile: File

            if (alreadyMp3) {
                val target = File(driveDir, "yt_${System.currentTimeMillis()}.mp3")
                finalFile = target
                if (!tempFile.renameTo(target)) {
                    tempFile.copyTo(target, overwrite = true)
                    tempFile.delete()
                }
                finalExt = "mp3"
                finalMime = "audio/mpeg"
                finalFileType = "audio"
                savedFile = target
            } else {
                // Convert any YouTube audio stream (M4A/Opus/WebM) or muxed long video (MP4) into a real MP3 file.
                val mp3Target = File(driveDir, "yt_${System.currentTimeMillis()}.mp3")
                finalFile = mp3Target
                onResolvedName?.invoke("MP3-এ রূপান্তর হচ্ছে: $baseDisplayName.mp3")
                onProgress(0L, 100L)

                val convertResult = AudioToMp3Converter.convertToMp3(
                    inputFile = tempFile,
                    outputFile = mp3Target,
                    bitrateKbps = 128,
                    onProgress = { pct ->
                        onProgress((pct * 100f).toLong().coerceIn(0L, 100L), 100L)
                    },
                )

                if (convertResult.isSuccess && mp3Target.exists() && mp3Target.length() > 0L) {
                    tempFile.delete()
                    finalExt = "mp3"
                    finalMime = "audio/mpeg"
                    finalFileType = "audio"
                    savedFile = mp3Target
                } else {
                    val convErr = convertResult.exceptionOrNull()
                    if (convErr is kotlinx.coroutines.CancellationException) {
                        mp3Target.delete()
                        throw convErr
                    }
                    // Graceful fallback if device MediaCodec cannot decode the codec (never lose user's download).
                    mp3Target.delete()
                    val fallbackExt = tempExt.ifBlank { if (candidate.isMuxedVideo) "mp4" else "m4a" }
                    val fallbackTarget = File(driveDir, "yt_${System.currentTimeMillis()}.$fallbackExt")
                    finalFile = fallbackTarget
                    if (!tempFile.renameTo(fallbackTarget)) {
                        tempFile.copyTo(fallbackTarget, overwrite = true)
                        tempFile.delete()
                    }
                    finalExt = fallbackExt
                    finalMime = effectiveMime
                    finalFileType = if (candidate.isMuxedVideo && fallbackExt in setOf("mp4", "webm", "mkv")) "video" else "audio"
                    savedFile = fallbackTarget
                }
            }

            val finalDisplayName = "$baseDisplayName.$finalExt"
            onResolvedName?.invoke(finalDisplayName)

            val finalFolderId = targetFolderId ?: ensureDownloadsFolder().id
            val now = System.currentTimeMillis()
            val entity = DriveItemEntity(
                name = finalDisplayName,
                mimeType = finalMime,
                fileType = finalFileType,
                sizeBytes = savedFile.length(),
                localPath = savedFile.absolutePath,
                folderId = finalFolderId,
                sourceApp = "downloader",
                createdAt = now,
                updatedAt = now,
            )
            val insertedId = itemDao.insert(entity)
            val savedItem = entity.copy(id = insertedId)
            syncCoordinator.enqueueDriveItem(savedItem)
            savedItem
        } catch (e: Throwable) {
            tempFile.delete()
            finalFile?.delete()
            throw e
        }
    }

    /**
     * Downloads a YouTube googlevideo.com stream using bounded chunked Range requests (1 MB chunks)
     * with automatic `&range=` query-param fallback to bypass HTTP 403 and ~1 MB/60s caps on long videos.
     */
    private suspend fun downloadWithChunkedRange(
        client: OkHttpClient,
        url: String,
        destination: File,
        headers: Map<String, String>,
        knownTotalBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<String?> = runCatching {
        val chunkSize = 1_048_576L // 1 MiB
        var totalBytes = knownTotalBytes
        var downloaded = 0L
        var detectedMime: String? = null
        var useRangeQueryParam = false

        FileOutputStream(destination).use { output ->
            val buffer = ByteArray(16 * 1024)
            var retriesLeft = 2

            while (true) {
                currentCoroutineContext().ensureActive()
                val start = downloaded
                val end = if (totalBytes > 0L) {
                    minOf(start + chunkSize - 1L, totalBytes - 1L)
                } else {
                    start + chunkSize - 1L
                }

                val targetUrl = if (useRangeQueryParam) {
                    val sep = if (url.contains('?')) '&' else '?'
                    "$url${sep}range=$start-$end"
                } else {
                    url
                }

                val reqBuilder = Request.Builder().url(targetUrl).get()
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                if (!useRangeQueryParam) {
                    reqBuilder.header("Range", "bytes=$start-$end")
                }

                val outcome = runCatching {
                    client.newCall(reqBuilder.build()).execute().use { response ->
                        val code = response.code
                        if (code == 416 && downloaded > 0L) {
                            return@use ChunkOutcome.DONE
                        }
                        if (!response.isSuccessful) {
                            if (code in setOf(400, 403) && !useRangeQueryParam && downloaded == 0L) {
                                return@use ChunkOutcome.SWITCH_TO_QUERY_RANGE
                            }
                            throw IllegalStateException("YouTube অডিও ডাউনলোড ব্যর্থ হয়েছে (HTTP $code)")
                        }

                        val body = response.body ?: throw IllegalStateException("অডিও ডাটা পাওয়া যায়নি")
                        if (detectedMime == null) {
                            detectedMime = response.header("Content-Type")
                                ?.substringBefore(';')
                                ?.trim()
                                ?.lowercase(Locale.ROOT)
                                ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                        }

                        if (code == 206) {
                            val cr = response.header("Content-Range")
                            val parsedTotal = cr?.substringAfterLast('/')?.trim()?.toLongOrNull()
                            if (parsedTotal != null && parsedTotal > 0L) {
                                totalBytes = parsedTotal
                            }
                        } else if (code == 200 && downloaded == 0L) {
                            // Server ignored Range header and sent the whole file in one shot.
                            val len = body.contentLength()
                            if (len > 0L) totalBytes = len
                        }

                        var chunkRead = 0L
                        body.byteStream().use { input ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                chunkRead += read
                                onProgress(downloaded, totalBytes)
                            }
                        }

                        when {
                            code == 200 && !useRangeQueryParam -> ChunkOutcome.DONE
                            chunkRead == 0L -> ChunkOutcome.DONE
                            totalBytes > 0L && downloaded >= totalBytes -> ChunkOutcome.DONE
                            else -> ChunkOutcome.CONTINUE
                        }
                    }
                }

                if (outcome.isSuccess) {
                    retriesLeft = 2
                    when (outcome.getOrThrow()) {
                        ChunkOutcome.SWITCH_TO_QUERY_RANGE -> {
                            useRangeQueryParam = true
                            continue
                        }
                        ChunkOutcome.CONTINUE -> continue
                        ChunkOutcome.DONE -> break
                    }
                } else {
                    val err = outcome.exceptionOrNull()!!
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    val isFatalHttp = err.message?.contains("HTTP 403") == true ||
                        err.message?.contains("HTTP 404") == true ||
                        err.message?.contains("HTTP 410") == true
                    if (isFatalHttp || retriesLeft <= 0) {
                        throw err
                    }
                    retriesLeft--
                }
            }

            output.flush()
        }

        if (destination.length() <= 0L) {
            throw IllegalStateException("খালি অডিও ফাইল পাওয়া গেছে")
        }
        detectedMime
    }

    private enum class ChunkOutcome { CONTINUE, DONE, SWITCH_TO_QUERY_RANGE }

    private fun stripKnownMediaExtension(name: String): String {
        val known = setOf("mp3", "m4a", "opus", "ogg", "oga", "webm", "weba", "aac", "wav", "flac", "mp4", "mkv", "mov")
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext in known && name.contains('.')) {
            name.substringBeforeLast('.')
        } else {
            name
        }
    }

    suspend fun toggleItemStar(item: DriveItemEntity) = withContext(Dispatchers.IO) {
        val updated = item.copy(
            isStarred = !item.isStarred,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        itemDao.update(updated)
        syncCoordinator.enqueueDriveItem(updated)
    }

    suspend fun renameDriveItem(item: DriveItemEntity, newName: String) = withContext(Dispatchers.IO) {
        if (newName.isNotBlank()) {
            val updated = item.copy(
                name = newName.trim(),
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis(),
            )
            itemDao.update(updated)
            syncCoordinator.enqueueDriveItem(updated)
        }
    }

    suspend fun moveDriveItem(item: DriveItemEntity, targetFolderId: Long?) = withContext(Dispatchers.IO) {
        val updated = item.copy(
            folderId = targetFolderId,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        itemDao.update(updated)
        syncCoordinator.enqueueDriveItem(updated)
    }

    suspend fun copyDriveItem(item: DriveItemEntity, targetFolderId: Long?): DriveItemEntity? = withContext(Dispatchers.IO) {
        val srcFile = File(item.localPath)
        if (!srcFile.exists()) return@withContext null

        val ext = item.name.substringAfterLast('.', "")
        val newExt = if (ext.isNotBlank()) ".$ext" else ""
        val newStoredFileName = "dl_copy_${System.currentTimeMillis()}$newExt"
        val destFile = File(driveDir, newStoredFileName)

        runCatching {
            srcFile.copyTo(destFile, overwrite = true)
        }.getOrNull() ?: return@withContext null

        val now = System.currentTimeMillis()
        val newName = if (item.folderId == targetFolderId) "Copy of ${item.name}" else item.name
        val newItem = DriveItemEntity(
            name = newName,
            mimeType = item.mimeType,
            fileType = item.fileType,
            sizeBytes = destFile.length(),
            localPath = destFile.absolutePath,
            folderId = targetFolderId,
            sourceApp = item.sourceApp,
            isStarred = item.isStarred,
            createdAt = now,
            updatedAt = now,
        )
        val insertedId = itemDao.insert(newItem)
        val saved = newItem.copy(id = insertedId)
        syncCoordinator.enqueueDriveItem(saved)
        saved
    }

    suspend fun deleteDriveItem(item: DriveItemEntity) = withContext(Dispatchers.IO) {
        db.syncQueueDao().deleteByKey("item:${item.syncUuid}")
        // Strictly delete ONLY our app-private vault copy inside driveDir; never touch device originals.
        runCatching {
            val target = File(item.localPath).canonicalFile
            val vaultRoot = driveDir.canonicalFile
            if (target.path.startsWith(vaultRoot.path + File.separator)) {
                target.delete()
            }
        }
        itemDao.deleteById(item.id)
    }

    suspend fun deleteDriveItems(items: List<DriveItemEntity>) = withContext(Dispatchers.IO) {
        items.forEach { item ->
            deleteDriveItem(item)
        }
    }

    suspend fun saveDriveItemToDeviceDownloads(
        item: DriveItemEntity,
        accessToken: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            var src = File(item.localPath)
            if (!src.exists() || !src.isFile || src.length() == 0L) {
                val remoteId = item.googleDriveFileId?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("ফাইলটি ডিভাইসে পাওয়া যায়নি। ক্লাউড থেকে ডাউনলোড সিঙ্ক করুন।")
                val token = accessToken?.takeIf { it.isNotBlank() } ?: when (
                    val auth = driveSync.trySilentDriveAuthorization()
                ) {
                    is com.example.data.sync.DriveAuthOutcome.Authorized -> auth.accessToken
                    else -> throw IllegalStateException("Google Drive থেকে ডাউনলোড করতে প্রথমে Sync করুন।")
                }
                val targetLocal = if (item.localPath.isNotBlank()) {
                    File(item.localPath)
                } else {
                    File(driveDir, "dl_${item.syncUuid.take(12)}_${item.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")}")
                }
                val downloadedBytes = driveSync.downloadFileToLocal(token, remoteId, targetLocal)
                src = targetLocal
                itemDao.update(
                    item.copy(
                        localPath = targetLocal.absolutePath,
                        sizeBytes = downloadedBytes,
                        syncedAt = System.currentTimeMillis(),
                        syncStatus = SyncStatus.SYNCED,
                    )
                )
            }
            require(src.exists() && src.isFile && src.length() > 0L) {
                "ফাইলটি ডিভাইসে পাওয়া যায়নি।"
            }
            val safeName = item.name
                .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "_")
                .trim()
                .ifBlank { "drive_file_${item.id}" }
            val mime = item.mimeType.ifBlank { "application/octet-stream" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/MehbuberKormoshala",
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("ডাউনলোড ফোল্ডারে ফাইল তৈরি করা যায়নি")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(src).use { input ->
                            input.copyTo(out)
                            out.flush()
                        }
                    } ?: throw IllegalStateException("ডাউনলোড স্ট্রিম খোলা যায়নি")
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                } catch (err: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw err
                }
                "${Environment.DIRECTORY_DOWNLOADS}/MehbuberKormoshala/$safeName"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    "exports",
                ).apply { mkdirs() }
                val dest = File(dir, safeName)
                src.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }
    }

    suspend fun createNoteFromDriveItem(item: DriveItemEntity): Long = withContext(Dispatchers.IO) {
        val textPreview = if (item.fileType == "text") {
            runCatching { File(item.localPath).readText().take(2000) }.getOrDefault("")
        } else {
            "সংযুক্ত ফাইল: ${item.name}"
        }
        val newNote = NoteEntity(
            title = item.name.substringBeforeLast('.').ifBlank { item.name },
            content = textPreview,
            category = "ফাইল নোট",
            colorKey = "sky",
            linkedDriveItemId = item.id,
        )
        val noteId = noteDao.insert(newNote)
        val updatedItem = item.copy(
            linkedNoteId = noteId,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        itemDao.update(updatedItem)
        syncCoordinator.enqueueNote(newNote.copy(id = noteId))
        noteId
    }

    suspend fun readTextPreview(localPath: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(localPath)
            if (file.exists()) file.readText().take(4000) else "ফাইলটি খুঁজে পাওয়া যায়নি।"
        }.getOrDefault("ফাইলটি পড়া যায়নি।")
    }

    // Scanner processing
    suspend fun loadBitmapFromUri(uri: Uri, maxDim: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, optsBounds)
            }
            var sampleSize = 1
            val longest = max(optsBounds.outWidth, optsBounds.outHeight)
            while (longest / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val optsDecode = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, optsDecode)
            }
        }.getOrNull()
    }

    suspend fun loadBitmapFromPath(path: String, maxDim: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, optsBounds)
            var sampleSize = 1
            val longest = max(optsBounds.outWidth, optsBounds.outHeight)
            while (longest / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val optsDecode = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, optsDecode)
        }.getOrNull()
    }

    fun applyScanFilter(source: Bitmap, filterMode: String): Bitmap =
        ScanPdfPipeline.applyScanFilter(source, filterMode)

    fun autoCropBitmap(source: Bitmap): Bitmap =
        ScanPdfPipeline.detectDocumentBoundsAndCrop(source)

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap =
        ScanPdfPipeline.rotateBitmap(source, degrees)

    suspend fun detectScanPageHeading(bitmap: Bitmap): String? =
        titleDetector.detectHeading(bitmap)

    // Independent Scan Folder management (zero coupling with Notes or Drive folders)
    suspend fun createScanFolder(name: String, parentId: Long?, colorKey: String = "indigo"): Long =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val effectiveColor = if (parentId != null) {
                scanFolderDao.getById(parentId)?.colorKey ?: colorKey
            } else {
                colorKey
            }
            val entity = ScanFolderEntity(
                name = name.trim().ifEmpty { "Scans" },
                parentId = parentId,
                colorKey = effectiveColor,
                syncStatus = SyncStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
            val newId = scanFolderDao.insert(entity)
            syncCoordinator.enqueueScanFolder(entity.copy(id = newId))
            newId
        }

    suspend fun renameScanFolder(folder: ScanFolderEntity, newName: String) =
        withContext(Dispatchers.IO) {
            if (newName.isNotBlank()) {
                val updated = folder.copy(
                    name = newName.trim(),
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = System.currentTimeMillis(),
                )
                scanFolderDao.update(updated)
                syncCoordinator.enqueueScanFolder(updated)
            }
        }

    suspend fun trashScanFolder(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val allFolders = scanFolderDao.getAllOnce()
        val toTrash = mutableSetOf<Long>()
        val stack = ArrayDeque<Long>()
        stack.add(folderId)
        while (stack.isNotEmpty()) {
            val cur = stack.removeFirst()
            if (toTrash.add(cur)) {
                allFolders.filter { it.parentId == cur }.forEach { stack.add(it.id) }
            }
        }
        toTrash.forEach { fid ->
            scanFolderDao.trashById(fid, now)
            scanFolderDao.getById(fid)?.let { syncCoordinator.enqueueScanFolder(it) }
        }
        scanDao.getAllOnce().filter { it.folderId in toTrash && !it.isTrashed }.forEach { scan ->
            scanDao.trashById(scan.id, now)
            scanDao.getById(scan.id)?.let { syncCoordinator.enqueueScan(it) }
        }
    }

    suspend fun restoreScanFolder(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        scanFolderDao.restoreById(folderId, now)
        scanFolderDao.getById(folderId)?.let { syncCoordinator.enqueueScanFolder(it) }
        scanDao.getAllOnce().filter { it.folderId == folderId && it.isTrashed }.forEach { scan ->
            scanDao.restoreById(scan.id, now)
            scanDao.getById(scan.id)?.let { syncCoordinator.enqueueScan(it) }
        }
    }

    suspend fun permanentlyDeleteScanFolder(folderId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        scanFolderDao.getById(folderId)?.let {
            db.syncQueueDao().deleteByKey("scan_folder:${it.syncUuid}")
        }
        scanDao.clearFolderFromScans(folderId, now)
        scanFolderDao.deleteById(folderId)
    }

    /**
     * Strict PDF-only multi-page scan save pipeline.
     * Compresses processed pages directly into a PDF inside filesDir/scans/,
     * never leaving JPG files on disk and never creating linked Notes or Drive items.
     */
    suspend fun saveMultiPageScanPdf(
        pages: List<ScanPageDraft>,
        title: String,
        filterMode: String,
        autoCrop: Boolean,
        folderId: Long?,
        detectedTitle: String = "",
    ): Result<ScanDocumentEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(pages.isNotEmpty()) { "At least one page is required" }
            val resolvedDetectedTitle = detectedTitle.ifBlank {
                if (title.isBlank()) detectScanPageHeading(pages.first().bitmap).orEmpty() else ""
            }
            val syncUuid = UUID.randomUUID().toString()
            val outFile = File(scansDir, "scan_${syncUuid.take(12)}.pdf")
            val built = ScanPdfPipeline.buildCompressedPdf(
                pages = pages,
                filterMode = filterMode,
                autoCrop = autoCrop,
                outFile = outFile,
                desiredTitle = title,
                detectedHeading = resolvedDetectedTitle,
            )

            val now = System.currentTimeMillis()
            val entity = ScanDocumentEntity(
                title = built.normalizedTitle,
                pdfPath = built.pdfFile.absolutePath,
                pdfSizeBytes = built.sizeBytes,
                filterMode = filterMode,
                pageCount = built.pageCount,
                folderId = folderId,
                detectedTitle = built.detectedHeading,
                syncUuid = syncUuid,
                syncStatus = SyncStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
            val id = scanDao.insert(entity)
            val saved = entity.copy(id = id)
            syncCoordinator.enqueueScan(saved)
            saved
        }
    }

    suspend fun importPdfToScans(
        uri: Uri,
        folderId: Long?,
    ): Result<ScanDocumentEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(uri)
            val mimeType = resolver.getType(uri).orEmpty()
            if (mimeType.isNotBlank() &&
                !mimeType.equals("application/pdf", ignoreCase = true) &&
                !mimeType.equals("application/octet-stream", ignoreCase = true) &&
                displayName?.endsWith(".pdf", ignoreCase = true) != true
            ) {
                throw IllegalArgumentException("দয়া করে শুধুমাত্র PDF ফাইল নির্বাচন করুন")
            }

            val syncUuid = UUID.randomUUID().toString()
            scansDir.mkdirs()
            val tmpFile = File(scansDir, "scan_${syncUuid.take(12)}.pdf.tmp")
            val outFile = File(scansDir, "scan_${syncUuid.take(12)}.pdf")
            if (tmpFile.exists()) tmpFile.delete()

            try {
                resolver.openInputStream(uri)?.use { input ->
                    tmpFile.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                } ?: throw IllegalStateException("নির্বাচিত PDF ফাইলটি পড়া যায়নি")

                require(tmpFile.exists() && tmpFile.length() >= 5L) {
                    "ফাইলটি খালি বা বৈধ PDF নয়"
                }

                val header = ByteArray(5)
                tmpFile.inputStream().use { it.read(header) }
                val headerText = String(header, Charsets.US_ASCII)
                require(headerText == "%PDF-") {
                    "দয়া করে একটি বৈধ PDF ফাইল নির্বাচন করুন"
                }

                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
            } catch (err: Throwable) {
                runCatching { tmpFile.delete() }
                throw err
            }

            val pageCount = ScanPdfPipeline.readPdfPageCount(outFile.absolutePath).coerceAtLeast(1)
            val normalizedTitle = ScanPdfPipeline.normalizePdfFileName(displayName.orEmpty())
            val now = System.currentTimeMillis()
            val entity = ScanDocumentEntity(
                title = normalizedTitle,
                pdfPath = outFile.absolutePath,
                pdfSizeBytes = outFile.length(),
                filterMode = "original",
                pageCount = pageCount,
                folderId = folderId,
                detectedTitle = "",
                syncUuid = syncUuid,
                syncStatus = SyncStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
            val id = scanDao.insert(entity)
            val saved = entity.copy(id = id)
            syncCoordinator.enqueueScan(saved)
            saved
        }
    }

    suspend fun renameScan(scan: ScanDocumentEntity, newName: String) = withContext(Dispatchers.IO) {
        if (newName.isNotBlank()) {
            val normalized = ScanPdfPipeline.normalizePdfFileName(newName)
            val updated = scan.copy(
                title = normalized,
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis(),
            )
            scanDao.update(updated)
            syncCoordinator.enqueueScan(updated)
        }
    }

    suspend fun moveScanToFolder(scan: ScanDocumentEntity, targetFolderId: Long?) = withContext(Dispatchers.IO) {
        val updated = scan.copy(
            folderId = targetFolderId,
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        scanDao.update(updated)
        syncCoordinator.enqueueScan(updated)
    }

    suspend fun trashScan(scan: ScanDocumentEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        scanDao.trashById(scan.id, now)
        scanDao.getById(scan.id)?.let { syncCoordinator.enqueueScan(it) }
    }

    suspend fun restoreScanFromTrash(scan: ScanDocumentEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        scanDao.restoreById(scan.id, now)
        scanDao.getById(scan.id)?.let { syncCoordinator.enqueueScan(it) }
    }

    suspend fun permanentlyDeleteScan(scan: ScanDocumentEntity) = withContext(Dispatchers.IO) {
        db.syncQueueDao().deleteByKey("scan:${scan.syncUuid}")
        scanDao.deleteById(scan.id)
        runCatching { File(scan.pdfPath).delete() }
    }

    suspend fun deleteScan(scan: ScanDocumentEntity) = trashScan(scan)

    suspend fun emptyScansTrash() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        scanDao.getAllOnce().filter { it.isTrashed }.forEach {
            db.syncQueueDao().deleteByKey("scan:${it.syncUuid}")
            runCatching { File(it.pdfPath).delete() }
        }
        scanDao.emptyTrash()

        scanFolderDao.getAllOnce().filter { it.isTrashed }.forEach {
            db.syncQueueDao().deleteByKey("scan_folder:${it.syncUuid}")
            scanDao.clearFolderFromScans(it.id, now)
        }
        scanFolderDao.emptyTrash()
    }

    suspend fun downloadScanPdfToDevice(scan: ScanDocumentEntity): Result<String> =
        withContext(Dispatchers.IO) {
            ScanPdfPipeline.savePdfToDeviceDownloads(context, scan)
        }

    fun shareScanPdf(scan: ScanDocumentEntity): Boolean =
        ScanPdfPipeline.sharePdf(context, scan.pdfPath, scan.title)

    fun openScanPdfExternal(scan: ScanDocumentEntity): Boolean =
        ScanPdfPipeline.openPdfExternal(context, scan.pdfPath, scan.title)

    suspend fun resolveScanConflictKeepLocal(scanId: Long) =
        syncCoordinator.resolveScanConflictKeepLocal(scanId)

    suspend fun resolveScanConflictUseCloud(scanId: Long, accessToken: String) =
        syncCoordinator.resolveScanConflictUseCloud(scanId, accessToken)

    suspend fun emptyTrashAll() = withContext(Dispatchers.IO) {
        val trashedNoteRows = noteDao.getAllOnce().filter { it.isTrashed }
        trashedNoteRows.forEach { db.syncQueueDao().deleteByKey("note:${it.syncUuid}") }
        noteDao.emptyTrash()

        val now = System.currentTimeMillis()
        val trashedFolderRows = folderDao.getAllOnce().filter { it.isTrashed }
        trashedFolderRows.forEach {
            db.syncQueueDao().deleteByKey("folder:${it.syncUuid}")
            itemDao.clearFolderFromItems(it.id)
            noteDao.clearFolderFromNotes(it.id, now)
        }
        folderDao.emptyTrash()
    }

    // Sharing helpers
    fun shareText(title: String, body: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n\n$body")
            }
            val chooser = Intent.createChooser(intent, "শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun shareFile(localPath: String, mimeType: String, title: String): Boolean {
        return runCatching {
            val file = File(localPath)
            if (!file.exists()) return@runCatching false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    suspend fun exportBackupJson(): File = withContext(Dispatchers.IO) {
        val allNotes = noteDao.observeAll().first()
        val allFolders = folderDao.observeAll().first()
        val allItems = itemDao.observeAll().first()
        val allScans = scanDao.observeAll().first()

        val root = JSONObject().apply {
            put("app", "মেহবুবের কর্মশালা")
            put("exportedAt", System.currentTimeMillis())
            put("mode", "local_device")
            put("notes", JSONArray().apply {
                allNotes.forEach { n ->
                    put(JSONObject().apply {
                        put("title", n.title)
                        put("content", n.content)
                        put("category", n.category)
                        put("pinned", n.isPinned)
                        put("updatedAt", n.updatedAt)
                    })
                }
            })
            put("folders", JSONArray().apply {
                allFolders.forEach { f -> put(JSONObject().apply { put("name", f.name) }) }
            })
            put("driveItems", JSONArray().apply {
                allItems.forEach { i ->
                    put(JSONObject().apply {
                        put("name", i.name)
                        put("type", i.fileType)
                        put("sizeBytes", i.sizeBytes)
                        put("source", i.sourceApp)
                    })
                }
            })
            put("scans", JSONArray().apply {
                allScans.forEach { s ->
                    put(JSONObject().apply {
                        put("title", s.title)
                        put("pages", s.pageCount)
                        put("pdfSizeBytes", s.pdfSizeBytes)
                        put("filter", s.filterMode)
                    })
                }
            })
        }
        val backupFile = File(exportDir, "mehbub_kormoshala_backup.json")
        backupFile.writeText(root.toString(2))
        backupFile
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
