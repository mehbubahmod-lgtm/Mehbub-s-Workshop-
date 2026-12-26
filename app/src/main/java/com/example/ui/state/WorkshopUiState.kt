package com.example.ui.state

import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity

enum class AppDestination(val label: String, val testTag: String) {
    DASHBOARD("ড্যাশবোর্ড", "nav_dashboard"),
    NOTES("নথি", "nav_notes"),
    DRIVE("ড্রাইভ", "nav_drive"),
    SCANNER("স্ক্যানার", "nav_scanner"),
    MEDIA("My Media", "nav_media"),
    DOWNLOADER("ডাউনলোডার", "nav_downloader"),
    SETTINGS("সেটিংস", "nav_settings"),
}

enum class ThemeMode(val key: String, val label: String) {
    LIGHT("LIGHT", "হালকা"),
    DARK("DARK", "গাঢ়");

    companion object {
        fun fromKey(key: String): ThemeMode = entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

enum class NoteColorOption(val key: String, val label: String) {
    IVORY("ivory", "শেড ১"),
    MINT("mint", "শেড ২"),
    AMBER("amber", "শেড ৩"),
    SKY("sky", "শেড ৪"),
    LAVENDER("lavender", "শেড ৫"),
    ROSE("rose", "শেড ৬"),
}

enum class ScanFilterOption(val key: String, val label: String) {
    ORIGINAL("original", "আসল"),
    ENHANCED("enhanced", "স্পষ্ট"),
    BW("bw", "সাদাকালো"),
    WARM("warm", "উষ্ণ"),
}

enum class DriveTypeFilter(val key: String, val label: String) {
    ALL("all", "সব"),
    IMAGE("image", "ছবি"),
    TEXT("text", "নথি"),
    PDF("pdf", "PDF"),
    STARRED("starred", "তারকাচিহ্নিত"),
}

sealed interface ActivitySource {
    data object Notes : ActivitySource
    data object Drive : ActivitySource
    data object Scanner : ActivitySource
}

sealed interface NotesSectionFilter {
    data object All : NotesSectionFilter
    data object Pinned : NotesSectionFilter
    data object Checklists : NotesSectionFilter
    data class Folder(val folderId: Long) : NotesSectionFilter
    data object Trash : NotesSectionFilter
}

data class ActivityEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val timestamp: Long,
    val source: ActivitySource,
    val targetId: Long,
)

data class WorkshopUiState(
    val activeTab: AppDestination = AppDestination.DASHBOARD,
    val displayName: String = "Mehbub",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val appLanguage: com.example.ui.i18n.AppLanguage = com.example.ui.i18n.AppLanguage.EN,
    val driveGridView: Boolean = false,
    val notesGridView: Boolean = true,
    val notes: List<NoteEntity> = emptyList(),
    val trashedNotes: List<NoteEntity> = emptyList(),
    val folders: List<DriveFolderEntity> = emptyList(),
    val trashedFolders: List<DriveFolderEntity> = emptyList(),
    val driveItems: List<DriveItemEntity> = emptyList(),
    val scanFolders: List<ScanFolderEntity> = emptyList(),
    val trashedScanFolders: List<ScanFolderEntity> = emptyList(),
    val scans: List<ScanDocumentEntity> = emptyList(),
    val trashedScans: List<ScanDocumentEntity> = emptyList(),
    val recentActivity: List<ActivityEntry> = emptyList(),
    val noteQuery: String = "",
    val selectedNoteCategory: String = "সব",
    val notesSectionFilter: NotesSectionFilter = NotesSectionFilter.All,
    val driveQuery: String = "",
    val currentFolderId: Long? = null,
    val driveTypeFilter: DriveTypeFilter = DriveTypeFilter.ALL,
    val scanQuery: String = "",
    val currentScanFolderId: Long? = null,
    val showScansTrash: Boolean = false,
    val totalStorageBytes: Long = 0L,
    val notesStorageBytes: Long = 0L,
    val driveStorageBytes: Long = 0L,
    val scanStorageBytes: Long = 0L,
    val showProfileSheet: Boolean = false,
    val editingNote: NoteEntity? = null,
    val isCreatingNote: Boolean = false,
    val previewDriveItem: DriveItemEntity? = null,
    val previewTextContent: String? = null,
    val previewScanPdf: ScanDocumentEntity? = null,
    val shouldOpenScannerImport: Boolean = false,
    val googleAccountEmail: String? = null,
    val autoSyncEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val lastSyncAt: Long? = null,
    val syncError: String? = null,
    val syncedNotesCount: Int = 0,
    val syncedFilesCount: Int = 0,
    val syncedScansCount: Int = 0,
    val pendingScansCount: Int = 0,
    val conflictCount: Int = 0,
    val isRestoring: Boolean = false,
    val restoreStageLabel: String? = null,
    val restoreCompletedCount: Int = 0,
    val restoreTotalCount: Int = 0,
    val restoreCurrentFileName: String? = null,
    val restoreCurrentProgress: Float? = null,
    val pendingSyncCount: Int = 0,
    val mp3WifiOnly: Boolean = true,
    val deferredMp3Count: Int = 0,
    val isNetworkOnline: Boolean = true,
    val isUnmeteredWifi: Boolean = true,
    val driveQuota: com.example.data.sync.DriveStorageQuota? = null,
    val isLoadingQuota: Boolean = false,
    val quotaError: String? = null,
    val dhakaWeather: com.example.data.weather.DhakaWeather? = null,
    val isLoadingWeather: Boolean = false,
    val weatherUnavailable: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadingFileName: String? = null,
    val downloadError: String? = null,
    val downloadingTrackId: String? = null,
    val musicSearchQuery: String = "",
    val isSearchingMusic: Boolean = false,
    val musicSearchHasSearched: Boolean = false,
    val musicSearchResults: List<com.example.data.music.MusicSearchResult> = emptyList(),
    val musicSearchSucceededSources: Set<com.example.data.music.MusicSource> = emptySet(),
    val musicSearchFailedSources: Set<com.example.data.music.MusicSource> = emptySet(),
    val musicSearchFilter: com.example.data.music.SearchSourceFilter = com.example.data.music.SearchSourceFilter.ALL,
    val musicSearchError: String? = null,
    val streamingPlayer: com.example.data.music.StreamingPlayerState = com.example.data.music.StreamingPlayerState(),
    val selectedWorldClockIds: List<String> = listOf("bd", "sa", "gb", "us", "my"),
    val downloadDestinationFolderId: Long? = null,
    val watchedMediaFolders: List<com.example.data.media.WatchedMediaFolder> = emptyList(),
    val isAutoSavingMediaFolders: Boolean = false,
    val prayerUseAutoLocation: Boolean = true,
    val prayerManualLocation: com.example.data.prayer.PrayerLocation? = null,
    val prayerLastAutoLocation: com.example.data.prayer.PrayerLocation? = null,
    val prayerIsHanafiAsr: Boolean = false,
    val prayerCalculationMethodId: String = "AUTO",
)
