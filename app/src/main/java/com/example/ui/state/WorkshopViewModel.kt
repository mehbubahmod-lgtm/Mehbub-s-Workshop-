package com.example.ui.state

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.local.SyncStatus
import com.example.data.music.MusicSearchRepository
import com.example.data.music.MusicSearchResult
import com.example.data.music.MusicSource
import com.example.data.music.SearchSourceFilter
import com.example.data.music.StreamingAudioController
import com.example.data.music.YouTubeAudioExtractor
import com.example.data.repository.WorkshopRepository
import com.example.data.scan.ScanPageDraft
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WorkshopViewModel(
    private val repository: WorkshopRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorkshopUiState())
    val uiState: StateFlow<WorkshopUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _requestAutoSyncEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val requestAutoSyncEvent: SharedFlow<Unit> = _requestAutoSyncEvent.asSharedFlow()

    @Volatile
    private var cachedDriveToken: String? = null

    @Volatile
    private var pendingForceResync: Boolean = false

    @Volatile
    private var pendingAllowMeteredMp3: Boolean = false

    private var activeDownloadJob: Job? = null
    private var activeMusicSearchJob: Job? = null
    private var activeStreamResolveJob: Job? = null
    private val musicSearchRepository = MusicSearchRepository()
    private val audioController = StreamingAudioController(repository.appContext, viewModelScope)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            audioController.state.collect { playerState ->
                _uiState.update { it.copy(streamingPlayer = playerState) }
            }
        }
        viewModelScope.launch {
            repository.watchedMediaFolders.collect { folders ->
                _uiState.update { it.copy(watchedMediaFolders = folders) }
            }
        }
        viewModelScope.launch {
            combine(
                repository.prayerUseAutoLocation,
                repository.prayerManualLocation,
                repository.prayerLastAutoLocation,
                repository.prayerIsHanafiAsr,
                repository.prayerCalculationMethodId,
            ) { useAuto, manualLoc, lastAutoLoc, isHanafi, methodId ->
                Penta(useAuto, manualLoc, lastAutoLoc, isHanafi, methodId)
            }.collect { (useAuto, manualLoc, lastAutoLoc, isHanafi, methodId) ->
                _uiState.update { state ->
                    state.copy(
                        prayerUseAutoLocation = useAuto,
                        prayerManualLocation = manualLoc,
                        prayerLastAutoLocation = lastAutoLoc,
                        prayerIsHanafiAsr = isHanafi,
                        prayerCalculationMethodId = methodId,
                    )
                }
            }
        }
        repository.syncCoordinator.startNetworkMonitoring {
            viewModelScope.launch {
                val state = _uiState.value
                if (!state.googleAccountEmail.isNullOrBlank() && state.autoSyncEnabled) {
                    triggerAutoSyncIfConnected()
                }
            }
        }
        viewModelScope.launch {
            combine(
                repository.mp3WifiOnly,
                repository.pendingSyncCount,
                repository.networkStatus,
                repository.restoreProgress,
            ) { wifiOnly, pendingCount, net, restore ->
                Quad(wifiOnly, pendingCount, net, restore)
            }.collect { (wifiOnly, pendingCount, net, restore) ->
                _uiState.update { state ->
                    state.copy(
                        mp3WifiOnly = wifiOnly,
                        pendingSyncCount = pendingCount,
                        isNetworkOnline = net.isOnline,
                        isUnmeteredWifi = net.isUnmeteredWifi,
                        isRestoring = restore.isRestoring,
                        restoreStageLabel = restore.stageLabel,
                        restoreCompletedCount = restore.completedCount,
                        restoreTotalCount = restore.totalCount,
                        restoreCurrentFileName = restore.currentFileName,
                        restoreCurrentProgress = restore.currentFileProgress,
                        deferredMp3Count = restore.deferredMp3Count,
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                repository.trashedNotes,
                repository.trashedFolders,
                repository.trashedScans,
                repository.trashedScanFolders,
                repository.notesGridView,
            ) { tNotes, tFolders, tScans, tScanFolders, notesGrid ->
                Penta(tNotes, tFolders, tScans, tScanFolders, notesGrid)
            }.collect { (tNotes, tFolders, tScans, tScanFolders, notesGrid) ->
                _uiState.update { state ->
                    state.copy(
                        trashedNotes = tNotes,
                        trashedFolders = tFolders,
                        trashedScans = tScans,
                        trashedScanFolders = tScanFolders,
                        notesGridView = notesGrid,
                    )
                }
            }
        }
        viewModelScope.launch {
            val dataFlow = combine(
                repository.notes,
                repository.folders,
                repository.driveItems,
                repository.scanFolders,
                repository.scans,
            ) { notes, folders, items, scanFolders, scans ->
                Penta(notes, folders, items, scanFolders, scans)
            }

            val prefsFlow = combine(
                repository.displayName,
                repository.themeMode,
                repository.driveGridView,
                repository.appLanguage,
            ) { name, theme, grid, lang -> Quad(name, theme, grid, lang) }

            val syncPrefsFlow = combine(
                repository.googleEmail,
                repository.autoSyncEnabled,
                repository.lastSyncAt,
                repository.worldClockIds,
            ) { email, autoSync, lastSync, clockIds -> Quad(email, autoSync, lastSync, clockIds) }

            combine(dataFlow, prefsFlow, syncPrefsFlow) { data, prefs, syncPrefs ->
                Triple(data, prefs, syncPrefs)
            }.collect { (data, prefs, syncPrefs) ->
                val notes = data.first
                val folders = data.second
                val items = data.third
                val scanFolders = data.fourth
                val scans = data.fifth

                val scanBytes = scans.sumOf { it.pdfSizeBytes }
                val noteFileBytes = items.filter { it.sourceApp == "notes" }.sumOf { it.sizeBytes }
                val rawDriveBytes = items.filter { it.sourceApp != "notes" }.sumOf { it.sizeBytes }
                val totalBytes = items.sumOf { it.sizeBytes } + scanBytes

                val activities = buildList {
                    notes.take(5).forEach { n ->
                        add(
                            ActivityEntry(
                                id = "note_${n.id}",
                                title = n.title,
                                subtitle = "Notes • ${n.category}",
                                timestamp = n.updatedAt,
                                source = ActivitySource.Notes,
                                targetId = n.id,
                            )
                        )
                    }
                    scans.take(5).forEach { s ->
                        add(
                            ActivityEntry(
                                id = "scan_${s.id}",
                                title = s.title,
                                subtitle = "Scans • ${s.pageCount} pg PDF",
                                timestamp = s.updatedAt,
                                source = ActivitySource.Scanner,
                                targetId = s.id,
                            )
                        )
                    }
                    items.take(5).forEach { i ->
                        val label = if (i.sourceApp == "notes") "Note export" else "Drive file"
                        add(
                            ActivityEntry(
                                id = "drive_${i.id}",
                                title = i.name,
                                subtitle = label,
                                timestamp = i.updatedAt,
                                source = ActivitySource.Drive,
                                targetId = i.id,
                            )
                        )
                    }
                }.sortedByDescending { it.timestamp }.take(8)

                val syncedNotes = notes.count { it.syncStatus == SyncStatus.SYNCED }
                val syncedFiles = items.count { it.syncStatus == SyncStatus.SYNCED }
                val syncedScans = scans.count { it.syncStatus == SyncStatus.SYNCED }
                val pendingScans = scans.count { it.syncStatus == SyncStatus.PENDING } +
                    scanFolders.count { it.syncStatus == SyncStatus.PENDING }
                val totalConflicts = notes.count { it.syncStatus == SyncStatus.CONFLICT } +
                    items.count { it.syncStatus == SyncStatus.CONFLICT } +
                    scans.count { it.syncStatus == SyncStatus.CONFLICT }

                _uiState.update { state ->
                    state.copy(
                        displayName = prefs.first,
                        themeMode = ThemeMode.fromKey(prefs.second),
                        driveGridView = prefs.third,
                        appLanguage = com.example.ui.i18n.AppLanguage.fromCode(prefs.fourth),
                        notes = notes,
                        folders = folders,
                        driveItems = items,
                        scanFolders = scanFolders,
                        scans = scans,
                        previewScanPdf = state.previewScanPdf?.let { cur ->
                            scans.firstOrNull { it.id == cur.id } ?: cur
                        },
                        recentActivity = activities,
                        totalStorageBytes = totalBytes,
                        notesStorageBytes = noteFileBytes,
                        driveStorageBytes = rawDriveBytes,
                        scanStorageBytes = scanBytes,
                        googleAccountEmail = syncPrefs.first,
                        autoSyncEnabled = syncPrefs.second,
                        lastSyncAt = syncPrefs.third,
                        selectedWorldClockIds = syncPrefs.fourth,
                        syncedNotesCount = syncedNotes,
                        syncedFilesCount = syncedFiles,
                        syncedScansCount = syncedScans,
                        pendingScansCount = pendingScans,
                        conflictCount = totalConflicts,
                    )
                }
                if (!startupAutoSyncChecked && !syncPrefs.first.isNullOrBlank() && syncPrefs.second) {
                    startupAutoSyncChecked = true
                    launchSilentSyncIfAuthorized()
                }
            }
        }
    }

    @Volatile
    private var startupAutoSyncChecked = false

    private fun launchSilentSyncIfAuthorized() {
        viewModelScope.launch {
            val net = repository.networkStatus.value
            if (!net.isOnline) return@launch
            when (val silent = repository.driveSync.trySilentDriveAuthorization()) {
                is com.example.data.sync.DriveAuthOutcome.Authorized -> {
                    cachedDriveToken = silent.accessToken
                    runSyncWithToken(silent.accessToken, showEmptyMessage = false)
                }
                else -> Unit
            }
        }
    }

    fun setWorldClockIds(ids: List<String>) {
        viewModelScope.launch {
            repository.setWorldClockIds(ids)
        }
    }

    // Sync & Google Account helpers
    fun onGoogleSignedIn(email: String, displayName: String?) {
        viewModelScope.launch {
            repository.saveGoogleAccount(email, displayName)
            _uiState.update { it.copy(syncError = null) }
            _messages.tryEmit("গুগল অ্যাকাউন্ট সংযুক্ত হয়েছে: $email")
        }
    }

    fun onDriveAccessTokenReady(token: String, triggerSync: Boolean = true) {
        cachedDriveToken = token
        _uiState.update { it.copy(syncError = null) }
        fetchQuotaWithToken(token)
        if (triggerSync) {
            val force = pendingForceResync
            val meteredMp3 = pendingAllowMeteredMp3
            pendingForceResync = false
            pendingAllowMeteredMp3 = false
            runSyncWithToken(
                token = token,
                showEmptyMessage = true,
                forceResync = force,
                allowMeteredMp3 = meteredMp3,
            )
        }
    }

    fun refreshDriveQuotaOrRequestAuth() {
        val token = cachedDriveToken
        if (!token.isNullOrBlank()) {
            fetchQuotaWithToken(token)
        } else if (!_uiState.value.googleAccountEmail.isNullOrBlank()) {
            _requestAutoSyncEvent.tryEmit(Unit)
        }
    }

    private fun fetchQuotaWithToken(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingQuota = true, quotaError = null) }
            val result = repository.driveSync.fetchStorageQuota(token)
            result.onSuccess { quota ->
                _uiState.update { it.copy(driveQuota = quota, isLoadingQuota = false, quotaError = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingQuota = false,
                        quotaError = err.message ?: "স্টোরেজ তথ্য আনা যায়নি",
                    )
                }
            }
        }
    }

    fun setSyncError(message: String?) {
        _uiState.update { it.copy(isSyncing = false, syncError = message) }
        if (!message.isNullOrBlank()) {
            _messages.tryEmit(message)
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncEnabled(enabled)
            if (enabled) triggerAutoSyncIfConnected()
        }
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            cachedDriveToken = null
            repository.driveSync.clearGoogleSession()
            repository.clearGoogleAccount()
            _uiState.update {
                it.copy(
                    syncError = null,
                    isSyncing = false,
                    driveQuota = null,
                    isLoadingQuota = false,
                    quotaError = null,
                )
            }
            _messages.tryEmit("গুগল অ্যাকাউন্ট থেকে সাইন-আউট হয়েছে")
        }
    }

    fun toggleMp3WifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMp3WifiOnly(enabled)
            if (!enabled && _uiState.value.deferredMp3Count > 0) {
                triggerAutoSyncIfConnected()
            }
        }
    }

    fun forceResync() {
        val state = _uiState.value
        if (state.googleAccountEmail.isNullOrBlank()) {
            _messages.tryEmit("আগে Google অ্যাকাউন্টে সাইন-ইন করুন")
            return
        }
        _uiState.update { it.copy(syncError = null) }
        val token = cachedDriveToken
        if (!token.isNullOrBlank()) {
            runSyncWithToken(token, showEmptyMessage = true, forceResync = true)
        } else {
            pendingForceResync = true
            _requestAutoSyncEvent.tryEmit(Unit)
        }
    }

    fun resumeMp3OverMobileData() {
        val state = _uiState.value
        if (state.googleAccountEmail.isNullOrBlank()) return
        val token = cachedDriveToken
        if (!token.isNullOrBlank()) {
            runSyncWithToken(token, showEmptyMessage = true, forceResync = false, allowMeteredMp3 = true)
        } else {
            pendingAllowMeteredMp3 = true
            _requestAutoSyncEvent.tryEmit(Unit)
        }
    }

    private fun triggerAutoSyncIfConnected() {
        val state = _uiState.value
        if (state.googleAccountEmail.isNullOrBlank() || !state.autoSyncEnabled) return
        val token = cachedDriveToken
        if (!token.isNullOrBlank()) {
            runSyncWithToken(token, showEmptyMessage = false)
        } else {
            viewModelScope.launch {
                when (val silent = repository.driveSync.trySilentDriveAuthorization()) {
                    is com.example.data.sync.DriveAuthOutcome.Authorized -> {
                        cachedDriveToken = silent.accessToken
                        runSyncWithToken(silent.accessToken, showEmptyMessage = false)
                    }
                    is com.example.data.sync.DriveAuthOutcome.NeedsResolution -> {
                        _requestAutoSyncEvent.tryEmit(Unit)
                    }
                    is com.example.data.sync.DriveAuthOutcome.Failed -> {
                        // Offline or unauthenticated; items stay safely queued in sync_queue
                    }
                }
            }
        }
    }

    private fun runSyncWithToken(
        token: String,
        showEmptyMessage: Boolean,
        forceResync: Boolean = false,
        allowMeteredMp3: Boolean = false,
    ) {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncError = null) }
            var effectiveToken = token
            var result = repository.syncAllToGoogleDrive(
                accessToken = effectiveToken,
                forceResync = forceResync,
                allowMeteredMp3 = allowMeteredMp3,
            )

            // Silent token refresh on 401 Unauthorized
            val firstError = result.exceptionOrNull()
            if (firstError is com.example.data.sync.DriveUnauthorizedException) {
                when (val refreshed = repository.driveSync.trySilentDriveAuthorization()) {
                    is com.example.data.sync.DriveAuthOutcome.Authorized -> {
                        effectiveToken = refreshed.accessToken
                        cachedDriveToken = effectiveToken
                        result = repository.syncAllToGoogleDrive(
                            accessToken = effectiveToken,
                            forceResync = forceResync,
                            allowMeteredMp3 = allowMeteredMp3,
                        )
                    }
                    is com.example.data.sync.DriveAuthOutcome.NeedsResolution -> {
                        cachedDriveToken = null
                        _uiState.update { it.copy(isSyncing = false) }
                        if (forceResync) pendingForceResync = true
                        if (allowMeteredMp3) pendingAllowMeteredMp3 = true
                        _requestAutoSyncEvent.tryEmit(Unit)
                        return@launch
                    }
                    is com.example.data.sync.DriveAuthOutcome.Failed -> {
                        cachedDriveToken = null
                    }
                }
            }

            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncError = null,
                        deferredMp3Count = summary.deferredMp3Count,
                    )
                }
                fetchQuotaWithToken(effectiveToken)
                val uploadedTotal = summary.syncedNotes + summary.syncedFiles + summary.syncedScans + summary.syncedMp3s
                val restoredTotal = summary.restoredItems
                when {
                    restoredTotal > 0 && uploadedTotal > 0 -> {
                        _messages.tryEmit("রিস্টোর ($restoredTotal টি) ও সিঙ্ক ($uploadedTotal টি) সম্পন্ন")
                    }
                    restoredTotal > 0 -> {
                        _messages.tryEmit("Google Drive থেকে $restoredTotal টি আইটেম রিস্টোর হয়েছে")
                    }
                    uploadedTotal > 0 -> {
                        _messages.tryEmit("Google Drive-এ সিঙ্ক সম্পন্ন ($uploadedTotal টি আপডেট)")
                    }
                    summary.deferredMp3Count > 0 -> {
                        _messages.tryEmit("Wi-Fi-এর জন্য ${summary.deferredMp3Count}টি বড় MP3 অপেক্ষমান")
                    }
                    showEmptyMessage -> {
                        _messages.tryEmit("সবকিছু আগে থেকেই Google Drive-এ সংরক্ষিত আছে")
                    }
                }
            }.onFailure { err ->
                if (err is com.example.data.sync.DriveUnauthorizedException) {
                    cachedDriveToken = null
                }
                val msg = err.message ?: "Google Drive সিঙ্ক ব্যর্থ হয়েছে"
                _uiState.update { it.copy(isSyncing = false, syncError = msg) }
                _messages.tryEmit(msg)
            }
        }
    }

    fun getDriveSyncManager() = repository.driveSync

    fun selectTab(destination: AppDestination) {
        _uiState.update {
            it.copy(
                activeTab = destination,
                isCreatingNote = false,
                editingNote = null,
            )
        }
    }

    fun openProfileSheet(show: Boolean) {
        _uiState.update { it.copy(showProfileSheet = show) }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.setDisplayName(name)
            _messages.tryEmit("নাম হালনাগাদ হয়েছে")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode.key)
        }
    }

    fun setAppLanguage(language: com.example.ui.i18n.AppLanguage) {
        viewModelScope.launch {
            repository.setAppLanguage(language.code)
        }
    }

    fun toggleDriveViewMode() {
        viewModelScope.launch {
            repository.setDriveGridView(!_uiState.value.driveGridView)
        }
    }

    fun toggleNotesViewMode() {
        viewModelScope.launch {
            repository.setNotesGridView(!_uiState.value.notesGridView)
        }
    }

    // Notes actions (Google Keep style)
    fun updateNoteQuery(query: String) {
        _uiState.update { it.copy(noteQuery = query) }
    }

    fun selectNoteCategory(category: String) {
        _uiState.update { it.copy(selectedNoteCategory = category) }
    }

    fun setNotesSectionFilter(filter: NotesSectionFilter) {
        _uiState.update { it.copy(notesSectionFilter = filter) }
    }

    fun startNewNote(isChecklist: Boolean = false) {
        val currentFolder = (_uiState.value.notesSectionFilter as? NotesSectionFilter.Folder)?.folderId
        val startPinned = _uiState.value.notesSectionFilter is NotesSectionFilter.Pinned
        _uiState.update {
            it.copy(
                activeTab = AppDestination.NOTES,
                isCreatingNote = true,
                editingNote = NoteEntity(
                    title = "",
                    content = if (isChecklist) "☐ " else "",
                    category = "সাধারণ",
                    colorKey = "ivory",
                    isPinned = startPinned,
                    isChecklist = isChecklist,
                    folderId = currentFolder,
                ),
            )
        }
    }

    fun openNoteForEdit(note: NoteEntity) {
        _uiState.update {
            it.copy(
                activeTab = AppDestination.NOTES,
                isCreatingNote = false,
                editingNote = note,
            )
        }
    }

    fun closeNoteEditor() {
        _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
    }

    fun saveNote(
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
        closeAfter: Boolean = true,
        silent: Boolean = false,
    ) {
        viewModelScope.launch {
            if (id == 0L &&
                title.isBlank() &&
                content.replace("☐", "").replace("☑", "").isBlank() &&
                photoPaths.isBlank()
            ) {
                if (closeAfter) {
                    _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
                }
                return@launch
            }
            repository.saveNote(
                id = id,
                title = title,
                content = content,
                category = category,
                colorKey = colorKey,
                isPinned = isPinned,
                linkedDriveItemId = linkedDriveItemId,
                isChecklist = isChecklist,
                folderId = folderId,
                photoPaths = photoPaths,
            )
            if (closeAfter) {
                _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
            }
            if (!silent) {
                _messages.tryEmit("নোট সংরক্ষিত হয়েছে")
            }
            triggerAutoSyncIfConnected()
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            repository.toggleNotePin(note)
            triggerAutoSyncIfConnected()
        }
    }

    fun toggleChecklistLine(note: NoteEntity, lineIndex: Int) {
        viewModelScope.launch {
            repository.toggleNoteChecklistLine(note, lineIndex)
            triggerAutoSyncIfConnected()
        }
    }

    fun moveNoteToFolder(noteId: Long, folderId: Long?) {
        viewModelScope.launch {
            repository.moveNoteToFolder(noteId, folderId)
            if (_uiState.value.editingNote?.id == noteId) {
                _uiState.update { it.copy(editingNote = it.editingNote?.copy(folderId = folderId)) }
            }
            _messages.tryEmit("নোট ফোল্ডারে মুভ করা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun copyNoteToFolder(noteId: Long, folderId: Long?) {
        viewModelScope.launch {
            val copiedId = repository.copyNoteToFolder(noteId, folderId)
            if (copiedId != null) {
                _messages.tryEmit("নোট ফোল্ডারে কপি করা হয়েছে")
                triggerAutoSyncIfConnected()
            }
        }
    }

    fun importNotePhotoUris(uris: List<Uri>, onImported: (List<String>) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val savedPaths = uris.mapNotNull { uri ->
                repository.importNotePhotoUri(uri)
            }
            if (savedPaths.isNotEmpty()) {
                onImported(savedPaths)
            } else {
                _messages.tryEmit("ফটো যুক্ত করা যায়নি")
            }
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.trashNote(id)
            if (_uiState.value.editingNote?.id == id) {
                _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
            }
            _messages.tryEmit("নোট ট্র্যাশে রাখা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun restoreNote(id: Long) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(id)
            if (_uiState.value.editingNote?.id == id) {
                _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
            }
            _messages.tryEmit("নোট রিস্টোর হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun permanentlyDeleteNote(id: Long) {
        viewModelScope.launch {
            repository.permanentlyDeleteNote(id)
            if (_uiState.value.editingNote?.id == id) {
                _uiState.update { it.copy(editingNote = null, isCreatingNote = false) }
            }
            _messages.tryEmit("নোট স্থায়ীভাবে মুছে ফেলা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun emptyAllTrash() {
        viewModelScope.launch {
            repository.emptyTrashAll()
            _messages.tryEmit("ট্র্যাশ খালি করা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun sendNoteToDrive(note: NoteEntity) {
        viewModelScope.launch {
            val savedId = if (note.id == 0L) {
                repository.saveNote(
                    0L, note.title, note.content, note.category, note.colorKey, note.isPinned,
                    note.linkedDriveItemId, note.isChecklist, note.folderId, note.photoPaths,
                )
            } else note.id
            val item = repository.exportNoteToDrive(note.copy(id = savedId))
            _uiState.update { state ->
                if (state.editingNote?.id == note.id || state.editingNote?.id == savedId) {
                    state.copy(editingNote = note.copy(id = savedId, linkedDriveItemId = item.id))
                } else state
            }
            _messages.tryEmit("‘${item.name}’ ড্রাইভে সংরক্ষিত হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun shareNote(note: NoteEntity) {
        repository.shareText(note.title.ifBlank { "মেহবুবের নথি" }, note.content)
    }

    // Drive actions
    fun updateDriveQuery(query: String) {
        _uiState.update { it.copy(driveQuery = query) }
    }

    fun setDriveTypeFilter(filter: DriveTypeFilter) {
        _uiState.update { it.copy(driveTypeFilter = filter) }
    }

    fun openFolder(folderId: Long?) {
        _uiState.update {
            it.copy(
                activeTab = AppDestination.DRIVE,
                currentFolderId = folderId,
                driveTypeFilter = DriveTypeFilter.ALL,
            )
        }
    }

    fun navigateUpFolder() {
        val currentId = _uiState.value.currentFolderId ?: return
        val currentFolder = _uiState.value.folders.firstOrNull { it.id == currentId }
        _uiState.update { it.copy(currentFolderId = currentFolder?.parentId) }
    }

    fun createFolder(name: String, colorKey: String = "teal") {
        viewModelScope.launch {
            repository.createFolder(name, _uiState.value.currentFolderId, colorKey)
            _messages.tryEmit("ফোল্ডার তৈরি হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun createFolderWithParent(name: String, parentId: Long?, colorKey: String = "teal") {
        viewModelScope.launch {
            repository.createFolder(name, parentId, colorKey)
            _messages.tryEmit(if (parentId != null) "সাবফোল্ডার তৈরি হয়েছে" else "ফোল্ডার তৈরি হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun renameFolder(folder: DriveFolderEntity, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folder, newName)
            _messages.tryEmit("ফোল্ডারের নাম বদলানো হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun updateFolderColor(folderId: Long, colorKey: String) {
        viewModelScope.launch {
            repository.updateFolderColorCascade(folderId, colorKey)
            _messages.tryEmit("ফোল্ডার ও সব সাবফোল্ডারের রঙ হালনাগাদ হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            repository.trashFolder(folderId)
            if (_uiState.value.currentFolderId == folderId) {
                _uiState.update { it.copy(currentFolderId = null) }
            }
            val activeNoteFilter = _uiState.value.notesSectionFilter
            if (activeNoteFilter is NotesSectionFilter.Folder && activeNoteFilter.folderId == folderId) {
                _uiState.update { it.copy(notesSectionFilter = NotesSectionFilter.All) }
            }
            _messages.tryEmit("ফোল্ডার ট্র্যাশে রাখা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun restoreFolder(folderId: Long) {
        viewModelScope.launch {
            repository.restoreFolderFromTrash(folderId)
            _messages.tryEmit("ফোল্ডার রিস্টোর হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun permanentlyDeleteFolder(folderId: Long) {
        viewModelScope.launch {
            repository.permanentlyDeleteFolder(folderId)
            _messages.tryEmit("ফোল্ডার স্থায়ীভাবে মুছে ফেলা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun importFileToDrive(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importUriToDrive(uri, _uiState.value.currentFolderId)
            result.onSuccess { item ->
                _messages.tryEmit("‘${item.name}’ ড্রাইভে যুক্ত হয়েছে")
                triggerAutoSyncIfConnected()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "ফাইল যুক্ত করা যায়নি")
            }
        }
    }

    fun importMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val mediaFolder = repository.ensureMediaFolder()
            var addedCount = 0
            var duplicateCount = 0
            uris.forEach { uri ->
                val result = repository.importUriToDrive(uri, mediaFolder.id)
                if (result.isSuccess) {
                    addedCount++
                } else if (result.exceptionOrNull() is WorkshopRepository.DuplicateMediaException) {
                    duplicateCount++
                }
            }
            when {
                addedCount > 0 && duplicateCount > 0 -> {
                    _messages.tryEmit("$addedCount টি যুক্ত হয়েছে ($duplicateCount টি ডুপ্লিকেট বাদ দেওয়া হয়েছে)")
                    triggerAutoSyncIfConnected()
                }
                addedCount > 0 -> {
                    _messages.tryEmit("$addedCount টি মিডিয়া ফাইল My Media-তে যুক্ত হয়েছে")
                    triggerAutoSyncIfConnected()
                }
                duplicateCount > 0 -> {
                    _messages.tryEmit("সব নির্বাচিত ছবি/ভিডিও আগে থেকেই আছে (ডুপ্লিকেট এড়ানো হয়েছে)")
                }
                else -> {
                    _messages.tryEmit("মিডিয়া ফাইল যুক্ত করা যায়নি")
                }
            }
        }
    }

    fun deleteMediaItem(item: DriveItemEntity) {
        viewModelScope.launch {
            repository.deleteDriveItem(item)
            if (_uiState.value.previewDriveItem?.id == item.id) {
                _uiState.update { it.copy(previewDriveItem = null, previewTextContent = null) }
            }
            _messages.tryEmit("মাই মিডিয়া থেকে মুছে ফেলা হয়েছে — ডিভাইসের মূল ফাইল অক্ষত আছে")
        }
    }

    fun deleteMediaItems(items: List<DriveItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            repository.deleteDriveItems(items)
            _messages.tryEmit("${items.size} টি ডুপ্লিকেট মুছে ফেলা হয়েছে — ডিভাইসের মূল ফাইল অক্ষত আছে")
        }
    }

    fun addWatchedMediaFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoSavingMediaFolders = true) }
            val result = repository.addOrUpdateWatchedMediaFolder(treeUri)
            _uiState.update { it.copy(isAutoSavingMediaFolders = false) }
            result.onSuccess { (folder, newlySaved) ->
                if (newlySaved > 0) {
                    _messages.tryEmit("‘${folder.displayName}’ থেকে $newlySaved টি ছবি/ভিডিও অটো-সেভ হয়েছে")
                    triggerAutoSyncIfConnected()
                } else {
                    _messages.tryEmit("‘${folder.displayName}’ ফোল্ডার অটো-সেভ তালিকায় যুক্ত হয়েছে")
                }
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "ফোল্ডার যুক্ত করা যায়নি")
            }
        }
    }

    fun toggleWatchedFolderAutoSave(treeUri: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleWatchedFolderAutoSave(treeUri, enabled)
            if (enabled) {
                _messages.tryEmit("অটো-সেভ চালু হয়েছে")
            } else {
                _messages.tryEmit("অটো-সেভ বন্ধ করা হয়েছে (সেভ করা ফাইল সুরক্ষিত থাকবে)")
            }
        }
    }

    fun removeWatchedMediaFolder(treeUri: String) {
        viewModelScope.launch {
            repository.removeWatchedMediaFolder(treeUri)
            _messages.tryEmit("ফোল্ডার তালিকা থেকে সরানো হয়েছে — সেভ করা ছবি/ভিডিও অক্ষত থাকবে")
        }
    }

    fun syncWatchedMediaFolders(silent: Boolean = false, targetTreeUri: String? = null) {
        viewModelScope.launch {
            if (_uiState.value.watchedMediaFolders.isEmpty()) return@launch
            if (!silent) {
                _uiState.update { it.copy(isAutoSavingMediaFolders = true) }
            }
            val result = repository.syncWatchedMediaFolders(targetTreeUri = targetTreeUri)
            if (!silent) {
                _uiState.update { it.copy(isAutoSavingMediaFolders = false) }
            }
            if (result.newlySavedCount > 0) {
                _messages.tryEmit("${result.newlySavedCount} টি নতুন ছবি/ভিডিও অটো-সেভ হয়েছে")
                triggerAutoSyncIfConnected()
            } else if (!silent) {
                if (result.failedFolders > 0) {
                    _messages.tryEmit("কিছু ফোল্ডারে অ্যাক্সেস পাওয়া যায়নি, আবার সিলেক্ট করুন")
                } else {
                    _messages.tryEmit("সব ছবি ও ভিডিও আগে থেকেই সেভ করা আছে")
                }
            }
        }
    }

    fun startUrlDownload(rawUrl: String, customName: String?, targetFolderId: Long? = null) {
        val url = YouTubeAudioExtractor.extractFirstUrl(rawUrl)
        if (url.isBlank()) return
        activeDownloadJob?.cancel()
        val isYouTube = YouTubeAudioExtractor.isYouTubeUrl(url)
        val destinationFolder = targetFolderId ?: _uiState.value.downloadDestinationFolderId
        val displayGuess = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: if (isYouTube) {
                "YouTube অডিও খোঁজা হচ্ছে…"
            } else {
                url.substringBefore('?').substringAfterLast('/').takeIf { it.isNotBlank() } ?: "ফাইল"
            }
        activeDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = if (isYouTube) null else 0f,
                    downloadingFileName = displayGuess,
                    downloadError = null,
                )
            }
            val result = repository.downloadUrlToDrive(
                rawUrl = url,
                customName = customName,
                targetFolderId = destinationFolder,
                audioVideoOnly = true,
                onResolvedName = { resolvedName ->
                    _uiState.update { it.copy(downloadingFileName = resolvedName) }
                },
                onProgress = { downloaded, total ->
                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _uiState.update { it.copy(downloadProgress = progress) }
                },
            )
            result.onSuccess { item ->
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadingFileName = null,
                        downloadError = null,
                    )
                }
                _messages.tryEmit("‘${item.name}’ ডাউনলোড সম্পন্ন হয়েছে")
                triggerAutoSyncIfConnected()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadingFileName = null,
                        downloadError = err.message ?: "ডাউনলোড করা যায়নি",
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        _uiState.update {
            it.copy(
                isDownloading = false,
                downloadProgress = null,
                downloadingFileName = null,
                downloadingTrackId = null,
            )
        }
    }

    fun updateMusicSearchQuery(query: String) {
        _uiState.update {
            it.copy(
                musicSearchQuery = query,
                musicSearchError = null,
            )
        }
    }

    fun setMusicSearchFilter(filter: SearchSourceFilter) {
        _uiState.update { it.copy(musicSearchFilter = filter) }
    }

    fun clearMusicSearch() {
        activeMusicSearchJob?.cancel()
        activeMusicSearchJob = null
        _uiState.update {
            it.copy(
                musicSearchQuery = "",
                isSearchingMusic = false,
                musicSearchHasSearched = false,
                musicSearchResults = emptyList(),
                musicSearchSucceededSources = emptySet(),
                musicSearchFailedSources = emptySet(),
                musicSearchFilter = SearchSourceFilter.ALL,
                musicSearchError = null,
            )
        }
    }

    fun searchMusic(rawQuery: String = _uiState.value.musicSearchQuery) {
        val query = rawQuery.trim()
        if (query.isBlank()) return
        if (YouTubeAudioExtractor.isYouTubeUrl(query)) {
            startUrlDownload(query, customName = null)
            return
        }
        activeMusicSearchJob?.cancel()
        activeMusicSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    musicSearchQuery = query,
                    isSearchingMusic = true,
                    musicSearchHasSearched = true,
                    musicSearchError = null,
                )
            }
            runCatching {
                musicSearchRepository.search(query)
            }.onSuccess { response ->
                val errorText = if (response.results.isEmpty() && response.succeededSources.isEmpty()) {
                    "ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন"
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        isSearchingMusic = false,
                        musicSearchResults = response.results,
                        musicSearchSucceededSources = response.succeededSources,
                        musicSearchFailedSources = response.failedSources,
                        musicSearchError = errorText,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingMusic = false,
                        musicSearchError = err.message ?: "গান খুঁজতে সমস্যা হয়েছে",
                    )
                }
            }
        }
    }

    fun playMusicTrack(track: MusicSearchResult) {
        val current = _uiState.value.streamingPlayer
        if (current.track?.id == track.id && !current.isPreparing && current.error == null) {
            audioController.togglePlayPause()
            return
        }

        activeStreamResolveJob?.cancel()
        audioController.showPreparing(track)
        activeStreamResolveJob = viewModelScope.launch {
            val resolved = runCatching { musicSearchRepository.resolveTrackUrls(track) }
                .getOrDefault(track)
            if (resolved != track) {
                replaceResolvedTrack(resolved)
            }
            val url = resolved.streamUrl
            if (url.isNullOrBlank()) {
                audioController.showError(resolved, "এই গানের জন্য স্ট্রিমিং লিংক পাওয়া যায়নি")
                return@launch
            }
            audioController.playSource(resolved, url, resolved.streamHeaders)
        }
    }

    fun playDownloadedAudio(item: DriveItemEntity) {
        val file = java.io.File(item.localPath)
        if (!file.exists()) {
            _messages.tryEmit("ফাইলটি ডিভাইসে পাওয়া যায়নি")
            return
        }
        val localTrack = MusicSearchResult(
            id = "local_${item.id}",
            title = item.name.substringBeforeLast('.'),
            artist = "সংরক্ষিত অডিও",
            source = MusicSource.ARCHIVE_ORG,
            sizeBytes = item.sizeBytes,
            streamUrl = file.absolutePath,
            downloadUrl = null,
            canDownload = false,
            fileExtension = item.name.substringAfterLast('.', "mp3"),
            mimeType = item.mimeType,
            localDriveItemId = item.id,
        )
        audioController.playSource(localTrack, file.absolutePath)
    }

    fun toggleStreamPlayPause() {
        audioController.togglePlayPause()
    }

    fun seekStreamTo(positionMs: Long) {
        audioController.seekTo(positionMs)
    }

    fun stopStreaming() {
        activeStreamResolveJob?.cancel()
        audioController.stop()
    }

    fun downloadMusicTrack(track: MusicSearchResult, targetFolderId: Long? = null) {
        if (!track.canDownload) {
            _messages.tryEmit("এই গানটি শুধু স্ট্রিমিং করে শোনা যাবে")
            return
        }
        activeDownloadJob?.cancel()
        val destinationFolder = targetFolderId ?: _uiState.value.downloadDestinationFolderId
        activeDownloadJob = viewModelScope.launch {
            val cleanBase = "${track.title} - ${track.artist}"
                .replace(Regex("[\\\\/:*?\"<>|]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(72)
                .ifBlank { "audio_track" }
            val ext = track.fileExtension.lowercase().trimStart('.').ifBlank { "mp3" }
            val displayName = "$cleanBase.$ext"

            _uiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadingFileName = displayName,
                    downloadingTrackId = track.id,
                    downloadError = null,
                )
            }

            val resolved = if (track.source == MusicSource.YOUTUBE && !track.downloadUrl.isNullOrBlank()) {
                track
            } else {
                runCatching { musicSearchRepository.resolveTrackUrls(track) }
                    .getOrElse { err ->
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
                                downloadProgress = null,
                                downloadingFileName = null,
                                downloadingTrackId = null,
                                downloadError = err.message ?: "ডাউনলোড লিংক তৈরি করা যায়নি",
                            )
                        }
                        return@launch
                    }
            }

            if (resolved != track) {
                replaceResolvedTrack(resolved)
            }

            val url = resolved.downloadUrl
            if (url.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadingFileName = null,
                        downloadingTrackId = null,
                        downloadError = "ডাউনলোডযোগ্য অডিও ফাইল পাওয়া যায়নি — স্ট্রিমিং করে শুনতে পারেন",
                    )
                }
                return@launch
            }

            val finalExt = resolved.fileExtension.lowercase().trimStart('.').ifBlank { ext }
            val finalName = "$cleanBase.$finalExt"
            val result = repository.downloadUrlToDrive(
                rawUrl = url,
                customName = finalName,
                targetFolderId = destinationFolder,
                fallbackExtension = finalExt,
                fallbackMimeType = resolved.mimeType,
                audioVideoOnly = true,
                onResolvedName = { resolvedName ->
                    _uiState.update { it.copy(downloadingFileName = resolvedName) }
                },
                onProgress = { downloaded, total ->
                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                    _uiState.update { it.copy(downloadProgress = progress) }
                },
            )
            result.onSuccess { item ->
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadingFileName = null,
                        downloadingTrackId = null,
                        downloadError = null,
                    )
                }
                _messages.tryEmit("‘${item.name}’ ডাউনলোড সম্পন্ন হয়েছে")
                triggerAutoSyncIfConnected()
            }.onFailure { err ->
                // Some Audius/open hosts restrict /download while still streaming cleanly.
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadingFileName = null,
                        downloadingTrackId = null,
                        downloadError = err.message ?: "ডাউনলোড করা যায়নি — স্ট্রিমিং করে শুনতে পারেন",
                    )
                }
            }
        }
    }

    fun setDownloadDestinationFolderId(folderId: Long?) {
        _uiState.update { it.copy(downloadDestinationFolderId = folderId) }
    }

    fun copyDriveItem(item: DriveItemEntity, targetFolderId: Long?) {
        viewModelScope.launch {
            val copied = repository.copyDriveItem(item, targetFolderId)
            if (copied != null) {
                _messages.tryEmit("‘${copied.name}’ কপি সম্পন্ন হয়েছে")
                triggerAutoSyncIfConnected()
            } else {
                _messages.tryEmit("ফাইলটি কপি করা যায়নি")
            }
        }
    }

    private fun replaceResolvedTrack(resolved: MusicSearchResult) {
        _uiState.update { state ->
            state.copy(
                musicSearchResults = state.musicSearchResults.map { item ->
                    if (item.id == resolved.id) resolved else item
                },
            )
        }
    }

    override fun onCleared() {
        audioController.release()
        super.onCleared()
    }

    fun clearDownloadError() {
        _uiState.update { it.copy(downloadError = null) }
    }

    fun openDrivePreview(item: DriveItemEntity) {
        viewModelScope.launch {
            val text = if (item.fileType == "text") repository.readTextPreview(item.localPath) else null
            _uiState.update { it.copy(previewDriveItem = item, previewTextContent = text) }
        }
    }

    fun closeDrivePreview() {
        _uiState.update { it.copy(previewDriveItem = null, previewTextContent = null) }
    }

    fun toggleStar(item: DriveItemEntity) {
        viewModelScope.launch {
            repository.toggleItemStar(item)
            if (_uiState.value.previewDriveItem?.id == item.id) {
                _uiState.update { it.copy(previewDriveItem = item.copy(isStarred = !item.isStarred)) }
            }
        }
    }

    fun renameDriveItem(item: DriveItemEntity, newName: String) {
        viewModelScope.launch {
            repository.renameDriveItem(item, newName)
            if (_uiState.value.previewDriveItem?.id == item.id) {
                _uiState.update { it.copy(previewDriveItem = item.copy(name = newName.trim())) }
            }
            _messages.tryEmit("নাম পরিবর্তন হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun moveDriveItem(item: DriveItemEntity, folderId: Long?) {
        viewModelScope.launch {
            repository.moveDriveItem(item, folderId)
            if (_uiState.value.previewDriveItem?.id == item.id) {
                _uiState.update { it.copy(previewDriveItem = item.copy(folderId = folderId)) }
            }
            _messages.tryEmit("ফাইল সরানো হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun deleteDriveItem(item: DriveItemEntity) {
        viewModelScope.launch {
            repository.deleteDriveItem(item)
            if (_uiState.value.previewDriveItem?.id == item.id) {
                _uiState.update { it.copy(previewDriveItem = null, previewTextContent = null) }
            }
            _messages.tryEmit("ফাইল মুছে ফেলা হয়েছে")
        }
    }

    fun shareDriveItem(item: DriveItemEntity) {
        val ok = repository.shareFile(item.localPath, item.mimeType, item.name)
        if (!ok) _messages.tryEmit("ফাইলটি শেয়ার করা যায়নি")
    }

    fun downloadDriveItem(item: DriveItemEntity) {
        viewModelScope.launch {
            repository.saveDriveItemToDeviceDownloads(item, cachedDriveToken)
                .onSuccess { dest ->
                    _messages.tryEmit("ডাউনলোড সম্পন্ন: $dest")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "ডাউনলোড করা যায়নি")
                }
        }
    }

    fun openOrCreateNoteFromDrive(item: DriveItemEntity) {
        viewModelScope.launch {
            val existing = item.linkedNoteId?.let { id -> _uiState.value.notes.firstOrNull { it.id == id } }
            val noteId = existing?.id ?: repository.createNoteFromDriveItem(item)
            val note = existing ?: _uiState.value.notes.firstOrNull { it.id == noteId }
            closeDrivePreview()
            _uiState.update {
                it.copy(
                    activeTab = AppDestination.NOTES,
                    editingNote = note,
                    isCreatingNote = false,
                )
            }
            if (existing == null) {
                _messages.tryEmit("নতুন নথি তৈরি হয়েছে")
                triggerAutoSyncIfConnected()
            }
        }
    }

    // Scanner actions (100% decoupled & strict PDF-only)
    suspend fun loadBitmapFromUri(uri: Uri): Bitmap? = repository.loadBitmapFromUri(uri)
    suspend fun loadBitmapFromPath(path: String): Bitmap? = repository.loadBitmapFromPath(path)
    fun previewFilter(source: Bitmap, filterKey: String): Bitmap = repository.applyScanFilter(source, filterKey)
    fun autoCropBitmap(source: Bitmap): Bitmap = repository.autoCropBitmap(source)
    fun rotateBitmap(source: Bitmap): Bitmap = repository.rotateBitmap(source, 90f)
    suspend fun detectScanHeading(bitmap: Bitmap): String? = repository.detectScanPageHeading(bitmap)

    fun updateScanQuery(query: String) {
        _uiState.update { it.copy(scanQuery = query) }
    }

    fun openScanFolder(folderId: Long?) {
        _uiState.update {
            it.copy(
                activeTab = AppDestination.SCANNER,
                currentScanFolderId = folderId,
                showScansTrash = false,
            )
        }
    }

    fun navigateUpScanFolder() {
        val currentId = _uiState.value.currentScanFolderId ?: return
        val parent = _uiState.value.scanFolders.firstOrNull { it.id == currentId }?.parentId
        _uiState.update { it.copy(currentScanFolderId = parent) }
    }

    fun setShowScansTrash(show: Boolean) {
        _uiState.update { it.copy(showScansTrash = show) }
    }

    fun createScanFolder(name: String, parentId: Long? = _uiState.value.currentScanFolderId, colorKey: String = "indigo") {
        viewModelScope.launch {
            repository.createScanFolder(name, parentId, colorKey)
            _messages.tryEmit("স্ক্যান ফোল্ডার তৈরি হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun renameScanFolder(folder: ScanFolderEntity, newName: String) {
        viewModelScope.launch {
            repository.renameScanFolder(folder, newName)
            _messages.tryEmit("ফোল্ডারের নাম বদলানো হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun trashScanFolder(folderId: Long) {
        viewModelScope.launch {
            repository.trashScanFolder(folderId)
            if (_uiState.value.currentScanFolderId == folderId) {
                _uiState.update { it.copy(currentScanFolderId = null) }
            }
            _messages.tryEmit("স্ক্যান ফোল্ডার ট্র্যাশে রাখা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun restoreScanFolder(folderId: Long) {
        viewModelScope.launch {
            repository.restoreScanFolder(folderId)
            _messages.tryEmit("স্ক্যান ফোল্ডার রিস্টোর হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun permanentlyDeleteScanFolder(folderId: Long) {
        viewModelScope.launch {
            repository.permanentlyDeleteScanFolder(folderId)
            _messages.tryEmit("স্ক্যান ফোল্ডার স্থায়ীভাবে মুছে ফেলা হয়েছে")
        }
    }

    fun saveMultiPageScanPdf(
        pages: List<ScanPageDraft>,
        title: String,
        filterKey: String,
        autoCrop: Boolean,
        targetFolderId: Long?,
        detectedTitle: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveMultiPageScanPdf(
                pages = pages,
                title = title,
                filterMode = filterKey,
                autoCrop = autoCrop,
                folderId = targetFolderId,
                detectedTitle = detectedTitle,
            )
            res.onSuccess { scan ->
                _messages.tryEmit("‘${scan.title}’ PDF সংরক্ষিত হয়েছে")
                triggerAutoSyncIfConnected()
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "PDF সংরক্ষণ করা যায়নি")
            }
        }
    }

    fun importPdfToScans(
        uri: Uri,
        targetFolderId: Long? = _uiState.value.currentScanFolderId,
    ) {
        viewModelScope.launch {
            repository.importPdfToScans(uri, targetFolderId)
                .onSuccess { scan ->
                    _messages.tryEmit("‘${scan.title}’ স্ক্যানে আপলোড হয়েছে")
                    triggerAutoSyncIfConnected()
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "PDF আপলোড করা যায়নি")
                }
        }
    }

    fun renameScan(scan: ScanDocumentEntity, newName: String) {
        viewModelScope.launch {
            repository.renameScan(scan, newName)
            _messages.tryEmit("PDF নাম পরিবর্তন হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun moveScanToFolder(scan: ScanDocumentEntity, targetFolderId: Long?) {
        viewModelScope.launch {
            repository.moveScanToFolder(scan, targetFolderId)
            _messages.tryEmit("PDF ফোল্ডারে সরানো হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun deleteScan(scan: ScanDocumentEntity) {
        viewModelScope.launch {
            repository.trashScan(scan)
            if (_uiState.value.previewScanPdf?.id == scan.id) {
                _uiState.update { it.copy(previewScanPdf = null) }
            }
            _messages.tryEmit("স্ক্যান ট্র্যাশে রাখা হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun restoreScan(scan: ScanDocumentEntity) {
        viewModelScope.launch {
            repository.restoreScanFromTrash(scan)
            _messages.tryEmit("স্ক্যান রিস্টোর হয়েছে")
            triggerAutoSyncIfConnected()
        }
    }

    fun permanentlyDeleteScan(scan: ScanDocumentEntity) {
        viewModelScope.launch {
            repository.permanentlyDeleteScan(scan)
            if (_uiState.value.previewScanPdf?.id == scan.id) {
                _uiState.update { it.copy(previewScanPdf = null) }
            }
            _messages.tryEmit("স্ক্যান স্থায়ীভাবে মুছে ফেলা হয়েছে")
        }
    }

    fun emptyScansTrash() {
        viewModelScope.launch {
            repository.emptyScansTrash()
            _messages.tryEmit("স্ক্যান ট্র্যাশ খালি করা হয়েছে")
        }
    }

    fun openScanPdfPreview(scan: ScanDocumentEntity) {
        _uiState.update { it.copy(previewScanPdf = scan) }
    }

    fun closeScanPdfPreview() {
        _uiState.update { it.copy(previewScanPdf = null) }
    }

    fun downloadScanPdf(scan: ScanDocumentEntity) {
        viewModelScope.launch {
            repository.downloadScanPdfToDevice(scan)
                .onSuccess { path ->
                    _messages.tryEmit("ডাউনলোড সম্পন্ন: $path")
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "PDF ডাউনলোড করা যায়নি")
                }
        }
    }

    fun shareScanPdf(scan: ScanDocumentEntity) {
        if (!repository.shareScanPdf(scan)) {
            _messages.tryEmit("PDF ফাইলটি শেয়ার করা যায়নি")
        }
    }

    fun openScanPdfExternal(scan: ScanDocumentEntity) {
        if (!repository.openScanPdfExternal(scan)) {
            _messages.tryEmit("ডিভাইসে কোনো PDF ভিউয়ার অ্যাপ পাওয়া যায়নি")
        }
    }

    fun resolveScanConflictKeepLocal(scanId: Long) {
        viewModelScope.launch {
            repository.resolveScanConflictKeepLocal(scanId)
            _messages.tryEmit("লোকাল সংস্করণ সিঙ্কের জন্য প্রস্তুত")
            triggerAutoSyncIfConnected()
        }
    }

    fun resolveScanConflictUseCloud(scanId: Long) {
        val token = cachedDriveToken
        if (token.isNullOrBlank()) {
            _messages.tryEmit("ক্লাউড সংস্করণ আনতে সাইন-ইন / সিঙ্ক টোকেন প্রয়োজন")
            _requestAutoSyncEvent.tryEmit(Unit)
            return
        }
        viewModelScope.launch {
            repository.resolveScanConflictUseCloud(scanId, token)
                .onSuccess {
                    _messages.tryEmit("ক্লাউড PDF ডাউনলোড ও আপডেট হয়েছে")
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "ক্লাউড সংস্করণ আনা যায়নি")
                }
        }
    }

    fun openActivityItem(entry: ActivityEntry) {
        when (entry.source) {
            ActivitySource.Notes -> {
                val note = _uiState.value.notes.firstOrNull { it.id == entry.targetId }
                if (note != null) openNoteForEdit(note) else selectTab(AppDestination.NOTES)
            }
            ActivitySource.Drive -> {
                val item = _uiState.value.driveItems.firstOrNull { it.id == entry.targetId }
                if (item != null) {
                    _uiState.update { it.copy(activeTab = AppDestination.DRIVE) }
                    openDrivePreview(item)
                } else {
                    selectTab(AppDestination.DRIVE)
                }
            }
            ActivitySource.Scanner -> {
                val scan = _uiState.value.scans.firstOrNull { it.id == entry.targetId }
                _uiState.update {
                    it.copy(
                        activeTab = AppDestination.SCANNER,
                        previewScanPdf = scan,
                    )
                }
            }
        }
    }

    fun exportAndShareBackup() {
        viewModelScope.launch {
            runCatching {
                val file = repository.exportBackupJson()
                repository.shareFile(file.absolutePath, "application/json", "মেহবুবের কর্মশালা ব্যাকআপ")
            }.onFailure {
                _messages.tryEmit("ব্যাকআপ তৈরি করা যায়নি")
            }
        }
    }

    fun refreshWeatherFromDeviceLocation(context: android.content.Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            if (!com.example.data.weather.DeviceLocationHelper.hasLocationPermission(appContext)) {
                _uiState.update {
                    it.copy(
                        dhakaWeather = null,
                        isLoadingWeather = false,
                        weatherUnavailable = false,
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(isLoadingWeather = true, weatherUnavailable = false) }
            val resolved = com.example.data.weather.DeviceLocationHelper.getCurrentDeviceLocation(appContext)
            if (resolved == null) {
                _uiState.update { state ->
                    state.copy(
                        isLoadingWeather = false,
                        weatherUnavailable = state.dhakaWeather == null,
                    )
                }
                return@launch
            }

            val livePrayerLoc = com.example.data.prayer.PrayerLocation(
                id = "device_auto",
                nameBn = resolved.placeName,
                nameEn = resolved.placeName,
                latitude = resolved.latitude,
                longitude = resolved.longitude,
                timeZoneId = java.util.TimeZone.getDefault().id,
                isAutoGps = true,
            )
            repository.setPrayerLastAutoLocation(livePrayerLoc)

            val result = com.example.data.weather.DhakaWeatherService.fetchCurrentWeather(
                latitude = resolved.latitude,
                longitude = resolved.longitude,
                locationName = resolved.placeName,
            )
            _uiState.update { state ->
                if (result != null) {
                    state.copy(
                        dhakaWeather = result,
                        isLoadingWeather = false,
                        weatherUnavailable = false,
                        prayerLastAutoLocation = livePrayerLoc,
                    )
                } else {
                    state.copy(
                        isLoadingWeather = false,
                        weatherUnavailable = state.dhakaWeather == null,
                        prayerLastAutoLocation = livePrayerLoc,
                    )
                }
            }
        }
    }

    fun refreshWeatherForCoordinates(
        context: android.content.Context,
        latitude: Double,
        longitude: Double,
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val placeName = com.example.data.weather.DeviceLocationHelper.reverseGeocodeName(
                context = appContext,
                latitude = latitude,
                longitude = longitude,
            )
            val livePrayerLoc = com.example.data.prayer.PrayerLocation(
                id = "device_auto",
                nameBn = placeName,
                nameEn = placeName,
                latitude = latitude,
                longitude = longitude,
                timeZoneId = java.util.TimeZone.getDefault().id,
                isAutoGps = true,
            )
            repository.setPrayerLastAutoLocation(livePrayerLoc)

            val result = com.example.data.weather.DhakaWeatherService.fetchCurrentWeather(
                latitude = latitude,
                longitude = longitude,
                locationName = placeName,
            )
            _uiState.update { state ->
                if (result != null) {
                    state.copy(
                        dhakaWeather = result,
                        isLoadingWeather = false,
                        weatherUnavailable = false,
                        prayerLastAutoLocation = livePrayerLoc,
                    )
                } else {
                    state.copy(prayerLastAutoLocation = livePrayerLoc)
                }
            }
        }
    }

    fun enablePrayerAutoLocation(context: android.content.Context) {
        viewModelScope.launch {
            repository.setPrayerUseAutoLocation(true)
        }
        refreshWeatherFromDeviceLocation(context)
    }

    fun setPrayerManualLocation(location: com.example.data.prayer.PrayerLocation) {
        viewModelScope.launch {
            repository.setPrayerManualLocation(location)
        }
    }

    fun setPrayerHanafiAsr(isHanafi: Boolean) {
        viewModelScope.launch {
            repository.setPrayerIsHanafiAsr(isHanafi)
        }
    }

    fun setPrayerCalculationMethod(methodId: String) {
        viewModelScope.launch {
            repository.setPrayerCalculationMethodId(methodId)
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
    private data class Penta<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)

    class Factory(private val repository: WorkshopRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkshopViewModel(repository) as T
        }
    }
}
