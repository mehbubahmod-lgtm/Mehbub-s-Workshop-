package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.music.MusicSearchResult
import com.example.data.music.MusicSource
import com.example.data.music.SearchSourceFilter
import com.example.data.music.YouTubeAudioExtractor
import com.example.ui.components.DownloaderMode
import com.example.ui.components.DownloaderModeSwitcher
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.InAppVideoPlayerSheet
import com.example.ui.components.LocalSyncStatusPill
import com.example.ui.components.MusicFilterChipsRow
import com.example.ui.components.MusicSearchPanel
import com.example.ui.components.MusicTrackCard
import com.example.ui.components.PremiumActionButton
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.StreamingMiniPlayerBar
import com.example.ui.components.WorkshopScreenHeader
import com.example.ui.components.formatRelativeDate
import com.example.ui.components.formatSizeBengali
import com.example.ui.components.glassBorder
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.WorkshopUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloaderScreen(
    state: WorkshopUiState,
    onStartDownload: (url: String, customName: String?, targetFolderId: Long?) -> Unit,
    onCancelDownload: () -> Unit,
    onClearError: () -> Unit,
    onMusicQueryChange: (String) -> Unit,
    onSearchMusic: (String) -> Unit,
    onClearMusicSearch: () -> Unit,
    onSelectMusicFilter: (SearchSourceFilter) -> Unit,
    onPlayMusicTrack: (MusicSearchResult) -> Unit,
    onPlayDownloadedAudio: (DriveItemEntity) -> Unit,
    onDownloadMusicTrack: (MusicSearchResult, targetFolderId: Long?) -> Unit,
    onToggleStreamPlayPause: () -> Unit,
    onSeekStreamTo: (Long) -> Unit,
    onStopStreaming: () -> Unit,
    onOpenDownloadedItem: (DriveItemEntity) -> Unit,
    onToggleStar: (DriveItemEntity) -> Unit,
    onShareItem: (DriveItemEntity) -> Unit,
    onDeleteItem: (DriveItemEntity) -> Unit,
    onRenameItem: (DriveItemEntity, String) -> Unit = { _, _ -> },
    onCopyItem: (DriveItemEntity, Long?) -> Unit = { _, _ -> },
    onMoveItem: (DriveItemEntity, Long?) -> Unit = { _, _ -> },
    onCreateFolder: (name: String, parentId: Long?, colorKey: String) -> Unit = { _, _, _ -> },
    onRenameFolder: (DriveFolderEntity, String) -> Unit = { _, _ -> },
    onSetDownloadDestinationFolderId: (Long?) -> Unit = {},
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    val clipboard = LocalClipboardManager.current

    var mode by rememberSaveable { mutableStateOf(DownloaderMode.SEARCH) }
    var urlInput by remember { mutableStateOf("") }
    var customNameInput by remember { mutableStateOf("") }

    // Exclude My Media, My Note, and Note Backup folders from Downloader view.
    val downloaderFolders = remember(state.folders) {
        filterDownloaderFolders(state.folders)
    }
    val foldersById = remember(downloaderFolders) {
        downloaderFolders.associateBy { it.id }
    }

    // Currently active destination folder for incoming downloads
    var selectedDownloadFolderId by remember(state.downloadDestinationFolderId, downloaderFolders) {
        val preferred = state.downloadDestinationFolderId?.takeIf { id -> foldersById.containsKey(id) }
        val resolved = preferred
            ?: downloaderFolders.firstOrNull {
                it.name.equals("Downloads", ignoreCase = true) || it.name.equals("ডাউনলোডস", ignoreCase = true)
            }?.id
            ?: downloaderFolders.firstOrNull()?.id
        mutableStateOf(resolved)
    }

    val selectedTargetFolder = remember(selectedDownloadFolderId, foldersById) {
        selectedDownloadFolderId?.let { foldersById[it] }
    }
    val targetFolderName = remember(selectedTargetFolder, foldersById, lang) {
        selectedTargetFolder?.let { buildFolderPathLabel(it, foldersById) }
            ?: if (lang == AppLanguage.BN) "ডাউনলোডস" else "Downloads"
    }

    // Active folder filter for viewing downloaded files (null = all downloads)
    var activeFolderFilterId by rememberSaveable { mutableStateOf<Long?>(null) }
    val currentViewingFolder = remember(activeFolderFilterId, foldersById) {
        activeFolderFilterId?.let { foldersById[it] }
    }
    LaunchedEffect(activeFolderFilterId, currentViewingFolder) {
        if (activeFolderFilterId != null && currentViewingFolder == null) {
            activeFolderFilterId = null
        }
    }
    BackHandler(enabled = currentViewingFolder != null) {
        activeFolderFilterId = currentViewingFolder?.parentId?.takeIf { foldersById.containsKey(it) }
    }

    // Copy / Cut Clipboard State for pasting between folders
    var clipboardItem by remember { mutableStateOf<DriveItemEntity?>(null) }
    var isCutOperation by remember { mutableStateOf(false) }

    // Modals & sheets state
    var showFolderSelectSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderParentId by remember { mutableStateOf<Long?>(null) }
    var newFolderNameText by remember { mutableStateOf("") }
    var folderToRename by remember { mutableStateOf<DriveFolderEntity?>(null) }
    var folderRenameText by remember { mutableStateOf("") }
    var itemToRename by remember { mutableStateOf<DriveItemEntity?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var videoItemToPlay by remember { mutableStateOf<DriveItemEntity?>(null) }

    // Downloader section manages audio and video files only.
    val allDownloadedMedia = remember(state.driveItems) {
        state.driveItems.filter { item ->
            (item.sourceApp == "downloader" || item.fileType == "audio" || item.fileType == "video") &&
                (item.fileType == "audio" || item.fileType == "video")
        }
    }

    val folderMediaCounts = remember(allDownloadedMedia) {
        allDownloadedMedia.groupingBy { it.folderId }.eachCount()
    }
    val subfolderCounts = remember(downloaderFolders) {
        downloaderFolders.groupingBy { it.parentId }.eachCount()
    }
    val rootFolderTree = remember(downloaderFolders) {
        buildFolderTree(downloaderFolders, rootParentId = null)
    }
    val visibleFolderNodes = remember(downloaderFolders, currentViewingFolder) {
        if (currentViewingFolder == null) {
            rootFolderTree
        } else {
            buildFolderTree(downloaderFolders, rootParentId = currentViewingFolder.id)
        }
    }

    // Filter displayed items by currently selected folder (or show all if null)
    val displayedDownloadedItems = remember(allDownloadedMedia, currentViewingFolder) {
        if (currentViewingFolder != null) {
            allDownloadedMedia.filter { it.folderId == currentViewingFolder.id }
        } else {
            allDownloadedMedia
        }
    }

    val totalDownloadBytes = remember(allDownloadedMedia) {
        allDownloadedMedia.sumOf { it.sizeBytes }
    }

    val filteredSearchResults = remember(state.musicSearchResults, state.musicSearchFilter) {
        when (state.musicSearchFilter) {
            SearchSourceFilter.ALL -> {
                val fullTracks = state.musicSearchResults.filter { !it.isPreviewOnly }
                fullTracks.ifEmpty { state.musicSearchResults }
            }
            SearchSourceFilter.DOWNLOADABLE -> state.musicSearchResults.filter { it.canDownload }
            SearchSourceFilter.YOUTUBE -> state.musicSearchResults.filter { it.source == MusicSource.YOUTUBE }
            SearchSourceFilter.ARCHIVE -> state.musicSearchResults.filter { it.source == MusicSource.ARCHIVE_ORG }
            SearchSourceFilter.AUDIUS -> state.musicSearchResults.filter { it.source == MusicSource.AUDIUS }
            SearchSourceFilter.COMMONS -> state.musicSearchResults.filter { it.source == MusicSource.WIKIMEDIA }
            SearchSourceFilter.STREAM_ONLY -> state.musicSearchResults.filter { !it.canDownload }
            SearchSourceFilter.ITUNES -> state.musicSearchResults.filter { it.source == MusicSource.ITUNES }
        }
    }

    val hasMiniPlayer = state.streamingPlayer.track != null
    val hasClipboard = clipboardItem != null
    val listBottomPadding = when {
        hasMiniPlayer && hasClipboard -> 264.dp
        hasMiniPlayer || hasClipboard -> 190.dp
        else -> 108.dp
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                val countStr = if (lang == AppLanguage.BN) {
                    allDownloadedMedia.size.toBengali()
                } else {
                    allDownloadedMedia.size.toString()
                }
                WorkshopScreenHeader(
                    title = s.downloaderTitle,
                    subtitle = "$countStr ${s.filesLabel} • ${formatSizeBengali(totalDownloadBytes)}",
                    icon = Icons.Rounded.Download,
                    trailingContent = {
                        LocalSyncStatusPill(
                            isSignedIn = !state.googleAccountEmail.isNullOrBlank(),
                            isSyncing = state.isSyncing,
                            onClick = onOpenProfile,
                        )
                    },
                )
            }

            // Destination Folder Indicator & Selector Banner (Always visible so user knows where downloads save)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                    border = glassBorder(highlighted = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showFolderSelectSheet = true }
                        .testTag("downloader_target_folder_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            GlassIconContainer(
                                icon = Icons.Outlined.Folder,
                                contentDescription = null,
                                size = 32.dp,
                                iconSize = 18.dp,
                                inverted = true,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = if (lang == AppLanguage.BN) "সংরক্ষণ ফোল্ডার:" else "Save Folder:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = targetFolderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BN) "পরিবর্তন করুন" else "Change",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Segmented mode switcher: Song Search vs Direct Audio/Video URL
            item {
                DownloaderModeSwitcher(
                    activeMode = mode,
                    lang = lang,
                    onSelectMode = { next ->
                        mode = next
                        if (state.downloadError != null) onClearError()
                    },
                )
            }

            if (mode == DownloaderMode.SEARCH) {
                // Multi-source song search panel
                item {
                    MusicSearchPanel(
                        query = state.musicSearchQuery,
                        isSearching = state.isSearchingMusic,
                        hasSearched = state.musicSearchHasSearched,
                        succeededSources = state.musicSearchSucceededSources,
                        lang = lang,
                        onQueryChange = onMusicQueryChange,
                        onSearch = onSearchMusic,
                        onClear = onClearMusicSearch,
                    )
                }

                // Active download progress banner (when downloading from search)
                if (state.isDownloading) {
                    item {
                        DownloadProgressBanner(
                            fileName = state.downloadingFileName,
                            progress = state.downloadProgress,
                            cancelLabel = s.downloaderCancelBtn,
                            onCancel = onCancelDownload,
                        )
                    }
                }

                // Download error banner
                state.downloadError?.let { err ->
                    item {
                        DownloaderMessageBanner(text = err, onDismiss = onClearError)
                    }
                }

                // Search loading state
                if (state.isSearchingMusic) {
                    item {
                        GlassCard(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = if (lang == AppLanguage.BN) {
                                        "Audius, Archive, iTunes ও Commons-এ খোঁজা হচ্ছে..."
                                    } else {
                                        "Searching Audius, Archive, iTunes & Commons..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (state.musicSearchError != null && state.musicSearchResults.isEmpty()) {
                    item {
                        DownloaderMessageBanner(text = state.musicSearchError, onDismiss = null)
                    }
                } else if (state.musicSearchHasSearched && state.musicSearchResults.isEmpty()) {
                    item {
                        IllustratedEmptyState(
                            title = if (lang == AppLanguage.BN) "কোনো গান পাওয়া যায়নি" else "No tracks found",
                            subtitle = if (lang == AppLanguage.BN) {
                                "অন্য নাম বা ইংরেজি বানান দিয়ে আবার খুঁজে দেখুন।"
                            } else {
                                "Try another song title, artist name, or spelling."
                            },
                        )
                    }
                } else if (state.musicSearchResults.isNotEmpty()) {
                    item {
                        MusicFilterChipsRow(
                            selectedFilter = state.musicSearchFilter,
                            results = state.musicSearchResults,
                            lang = lang,
                            onSelectFilter = onSelectMusicFilter,
                        )
                    }
                    item {
                        val badge = if (lang == AppLanguage.BN) {
                            filteredSearchResults.size.toBengali()
                        } else {
                            filteredSearchResults.size.toString()
                        }
                        PremiumSectionHeader(
                            title = if (lang == AppLanguage.BN) "সার্চ ফলাফল" else "Search Results",
                            badgeText = badge,
                        )
                    }
                    items(filteredSearchResults, key = { "sr_${it.id}" }) { track ->
                        val isActive = state.streamingPlayer.track?.id == track.id
                        MusicTrackCard(
                            track = track,
                            isActiveTrack = isActive,
                            isPlaying = isActive && state.streamingPlayer.isPlaying,
                            isPreparing = isActive && state.streamingPlayer.isPreparing,
                            isDownloadingThis = state.isDownloading && state.downloadingTrackId == track.id,
                            lang = lang,
                            onPlayClick = { onPlayMusicTrack(track) },
                            onDownloadClick = { onDownloadMusicTrack(track, selectedDownloadFolderId) },
                        )
                    }
                }
            } else {
                // Direct Audio / Video Link Downloader card
                item {
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GlassIconContainer(
                                    icon = Icons.Rounded.Download,
                                    contentDescription = s.downloaderTitle,
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    inverted = true,
                                )
                                Text(
                                    text = s.downloaderSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = {
                                    urlInput = it
                                    if (state.downloadError != null) onClearError()
                                },
                                placeholder = {
                                    Text(s.downloaderUrlHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                trailingIcon = {
                                    if (urlInput.isNotEmpty()) {
                                        IconButton(onClick = { urlInput = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                val clipped = clipboard.getText()?.text?.trim()
                                                if (!clipped.isNullOrBlank()) {
                                                    urlInput = clipped
                                                    if (state.downloadError != null) onClearError()
                                                }
                                            },
                                            modifier = Modifier.testTag("downloader_paste_btn"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentPaste,
                                                contentDescription = s.downloaderPasteBtn,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("downloader_url_input"),
                            )

                            val isYouTubeLink = remember(urlInput) {
                                YouTubeAudioExtractor.isYouTubeUrl(urlInput)
                            }
                            if (isYouTubeLink) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    border = glassBorder(highlighted = true),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("youtube_audio_detected_badge"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = if (lang == AppLanguage.BN) {
                                                "YouTube লিংক শনাক্ত হয়েছে — MP3 অডিও হিসেবে ডাউনলোড হবে"
                                            } else {
                                                "YouTube link detected — will download as MP3"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = customNameInput,
                                onValueChange = { customNameInput = it },
                                placeholder = {
                                    Text(s.downloaderNameHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("downloader_filename_input"),
                            )

                            // Show Target Destination Folder explicitly inside download card
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f))
                                    .clickable { showFolderSelectSheet = true }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${if (lang == AppLanguage.BN) "ফোল্ডারে সেভ হবে:" else "Saving to:"} $targetFolderName",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = if (lang == AppLanguage.BN) "পরিবর্তন" else "Change",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            if (state.isDownloading) {
                                DownloadProgressBanner(
                                    fileName = state.downloadingFileName,
                                    progress = state.downloadProgress,
                                    cancelLabel = s.downloaderCancelBtn,
                                    onCancel = onCancelDownload,
                                    targetFolderName = targetFolderName,
                                )
                            } else {
                                PremiumActionButton(
                                    label = if (isYouTubeLink) {
                                        if (lang == AppLanguage.BN) "MP3 ডাউনলোড করুন" else "Download MP3"
                                    } else {
                                        s.downloaderStartBtn
                                    },
                                    icon = Icons.Rounded.Download,
                                    onClick = {
                                        if (urlInput.isNotBlank()) {
                                            onStartDownload(
                                                urlInput,
                                                customNameInput.takeIf { it.isNotBlank() },
                                                selectedDownloadFolderId,
                                            )
                                        }
                                    },
                                    testTag = "downloader_start_btn",
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            state.downloadError?.let { err ->
                                DownloaderMessageBanner(text = err, onDismiss = onClearError)
                            }
                        }
                    }
                }
            }

            // Vertical Folders & Subfolders Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (currentViewingFolder != null) {
                            if (lang == AppLanguage.BN) "সাবফোল্ডারসমূহ" else "Subfolders"
                        } else {
                            if (lang == AppLanguage.BN) "ফোল্ডারসমূহ" else "Folders"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = {
                            newFolderParentId = currentViewingFolder?.id
                            newFolderNameText = ""
                            showNewFolderDialog = true
                        },
                        modifier = Modifier.testTag("downloader_new_folder_btn"),
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (currentViewingFolder != null) {
                                if (lang == AppLanguage.BN) "+ সাবফোল্ডার" else "+ Subfolder"
                            } else {
                                if (lang == AppLanguage.BN) "+ নতুন ফোল্ডার" else "+ New Folder"
                            },
                        )
                    }
                }
            }

            // Breadcrumb Banner if inside a specific folder or subfolder
            if (currentViewingFolder != null) {
                item {
                    val parentFolderId = currentViewingFolder.parentId?.takeIf { foldersById.containsKey(it) }
                    val pathText = buildFolderPathLabel(currentViewingFolder, foldersById)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = glassBorder(highlighted = true),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = { activeFolderFilterId = parentFolderId },
                                    modifier = Modifier.testTag("downloader_folder_back_btn"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = if (lang == AppLanguage.BN) "পেছনে যান" else "Back",
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = pathText,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (parentFolderId != null) {
                                            if (lang == AppLanguage.BN) "সাবফোল্ডার খোলা আছে" else "Inside subfolder"
                                        } else {
                                            if (lang == AppLanguage.BN) "ফোল্ডার খোলা আছে" else "Inside folder"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TextButton(
                                onClick = { activeFolderFilterId = null },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text(if (lang == AppLanguage.BN) "সব ফাইল" else "All Files")
                            }
                        }
                    }
                }
            } else {
                // "All Files" Vertical Row at Root
                item {
                    val allCountLabel = if (lang == AppLanguage.BN) {
                        "${allDownloadedMedia.size.toBengali()} টি ফাইল"
                    } else {
                        "${allDownloadedMedia.size} files"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = glassBorder(highlighted = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clickable { activeFolderFilterId = null }
                            .testTag("downloader_all_files_row"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = if (lang == AppLanguage.BN) "সব ফাইল" else "All Files",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = allCountLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Vertically Stacked Folders & Subfolders (উপর-নিচ)
            if (visibleFolderNodes.isEmpty() && currentViewingFolder == null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = glassBorder(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BN) {
                                "এখনো কোনো ফোল্ডার তৈরি করা হয়নি। উপরে '+ নতুন ফোল্ডার' চাপুন।"
                            } else {
                                "No folders yet. Tap '+ New Folder' above to create one."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        )
                    }
                }
            } else if (visibleFolderNodes.isNotEmpty()) {
                items(visibleFolderNodes, key = { "dl_folder_${it.folder.id}" }) { node ->
                    DownloaderFolderRow(
                        node = node,
                        lang = lang,
                        fileCount = folderMediaCounts[node.folder.id] ?: 0,
                        subfolderCount = subfolderCounts[node.folder.id] ?: 0,
                        isSaveTarget = selectedDownloadFolderId == node.folder.id,
                        onOpen = { activeFolderFilterId = node.folder.id },
                        onCreateSubfolder = {
                            newFolderParentId = node.folder.id
                            newFolderNameText = ""
                            showNewFolderDialog = true
                        },
                        onRename = {
                            folderToRename = node.folder
                            folderRenameText = node.folder.name
                        },
                        onSetAsDownloadTarget = {
                            selectedDownloadFolderId = node.folder.id
                            onSetDownloadDestinationFolderId(node.folder.id)
                        },
                    )
                }
            }

            // Downloaded Audio & Video History Section Header
            item {
                val badge = if (lang == AppLanguage.BN) {
                    displayedDownloadedItems.size.toBengali()
                } else {
                    displayedDownloadedItems.size.toString()
                }
                PremiumSectionHeader(
                    title = if (currentViewingFolder != null) {
                        currentViewingFolder.name
                    } else {
                        s.downloaderHistoryTitle
                    },
                    badgeText = badge,
                )
            }

            if (displayedDownloadedItems.isEmpty()) {
                item {
                    IllustratedEmptyState(
                        title = if (currentViewingFolder != null) {
                            if (lang == AppLanguage.BN) "এই ফোল্ডারে কোনো অডিও/ভিডিও নেই" else "No files in this folder"
                        } else {
                            s.downloaderEmptyTitle
                        },
                        subtitle = if (currentViewingFolder != null) {
                            if (lang == AppLanguage.BN) "উপরে ডাউনলোড করার সময় এই ফোল্ডার সিলেক্ট করুন অথবা অন্য ফোল্ডার থেকে ফাইল কপি করে এখানে পেস্ট করুন।" else "Download to this folder or copy files from other folders and paste here."
                        } else {
                            s.downloaderEmptySubtitle
                        },
                    )
                }
            } else {
                items(displayedDownloadedItems, key = { "dl_${it.id}" }) { item ->
                    val isAudioPlaying = state.streamingPlayer.track?.localDriveItemId == item.id &&
                        state.streamingPlayer.isPlaying

                    DownloadedMediaRow(
                        item = item,
                        folderName = item.folderId?.let { foldersById[it] }?.let { buildFolderPathLabel(it, foldersById) }
                            ?: state.folders.firstOrNull { it.id == item.folderId }?.name,
                        isPlayingThis = isAudioPlaying,
                        lang = lang,
                        onClick = {
                            if (item.fileType == "audio") {
                                onPlayDownloadedAudio(item)
                            } else if (item.fileType == "video") {
                                videoItemToPlay = item
                            } else {
                                onOpenDownloadedItem(item)
                            }
                        },
                        onPlayAudio = { onPlayDownloadedAudio(item) },
                        onPlayVideo = { videoItemToPlay = item },
                        onCopy = {
                            clipboardItem = item
                            isCutOperation = false
                        },
                        onMove = {
                            clipboardItem = item
                            isCutOperation = true
                        },
                        onRename = {
                            itemToRename = item
                            renameInputText = item.name
                        },
                        onToggleStar = { onToggleStar(item) },
                        onShare = { onShareItem(item) },
                        onDelete = { onDeleteItem(item) },
                    )
                }
            }
        }

        // Floating Paste Bar (Appears when user copied/cut a file)
        if (clipboardItem != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = glassBorder(highlighted = true),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (hasMiniPlayer) 176.dp else 96.dp,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isCutOperation) Icons.Outlined.ContentCut else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "‘${clipboardItem?.name}’ ${if (isCutOperation) "মুভ" else "কপি"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (activeFolderFilterId != null) {
                                    "${currentViewingFolder?.name ?: "ফোল্ডারে"} পেস্ট করুন"
                                } else {
                                    "যেকোনো ফোল্ডারে গিয়ে পেস্ট করুন"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                clipboardItem?.let { itm ->
                                    if (isCutOperation) {
                                        onMoveItem(itm, activeFolderFilterId)
                                    } else {
                                        onCopyItem(itm, activeFolderFilterId)
                                    }
                                }
                                clipboardItem = null
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(if (lang == AppLanguage.BN) "পেস্ট করুন" else "Paste Here")
                        }
                        IconButton(onClick = { clipboardItem = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                        }
                    }
                }
            }
        }

        // Docked floating streaming mini player
        StreamingMiniPlayerBar(
            playerState = state.streamingPlayer,
            isDownloadingThis = state.isDownloading &&
                state.downloadingTrackId != null &&
                state.downloadingTrackId == state.streamingPlayer.track?.id,
            lang = lang,
            onTogglePlayPause = onToggleStreamPlayPause,
            onSeekTo = onSeekStreamTo,
            onDownloadClick = { trk -> onDownloadMusicTrack(trk, selectedDownloadFolderId) },
            onClose = onStopStreaming,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 92.dp),
        )

        // Native In-App Video Player Sheet
        if (videoItemToPlay != null) {
            InAppVideoPlayerSheet(
                item = videoItemToPlay!!,
                onDismiss = { videoItemToPlay = null },
                onShare = { onShareItem(videoItemToPlay!!) },
            )
        }

        // Rename Dialog
        if (itemToRename != null) {
            AlertDialog(
                onDismissRequest = { itemToRename = null },
                title = {
                    Text(
                        text = if (lang == AppLanguage.BN) "ফাইলের নাম পরিবর্তন করুন" else "Rename File",
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    OutlinedTextField(
                        value = renameInputText,
                        onValueChange = { renameInputText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (renameInputText.isNotBlank()) {
                                onRenameItem(itemToRename!!, renameInputText.trim())
                            }
                            itemToRename = null
                        },
                    ) {
                        Text(if (lang == AppLanguage.BN) "সংরক্ষণ" else "Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { itemToRename = null }) {
                        Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel")
                    }
                },
            )
        }

        // New Folder / Subfolder Dialog
        if (showNewFolderDialog) {
            val parentFolder = newFolderParentId?.let { foldersById[it] }
            AlertDialog(
                onDismissRequest = {
                    showNewFolderDialog = false
                    newFolderParentId = null
                },
                title = {
                    Text(
                        text = if (parentFolder != null) {
                            if (lang == AppLanguage.BN) "নতুন সাবফোল্ডার তৈরি করুন" else "Create Subfolder"
                        } else {
                            if (lang == AppLanguage.BN) "নতুন ফোল্ডার তৈরি করুন" else "Create New Folder"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (parentFolder != null) {
                            Text(
                                text = if (lang == AppLanguage.BN) {
                                    "মূল ফোল্ডার: ${buildFolderPathLabel(parentFolder, foldersById)}"
                                } else {
                                    "Parent: ${buildFolderPathLabel(parentFolder, foldersById)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedTextField(
                            value = newFolderNameText,
                            onValueChange = { newFolderNameText = it },
                            placeholder = {
                                Text(
                                    if (parentFolder != null) {
                                        if (lang == AppLanguage.BN) "সাবফোল্ডারের নাম" else "Subfolder Name"
                                    } else {
                                        if (lang == AppLanguage.BN) "ফোল্ডারের নাম" else "Folder Name"
                                    },
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("downloader_new_folder_input"),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newFolderNameText.isNotBlank()) {
                                onCreateFolder(newFolderNameText.trim(), newFolderParentId, "teal")
                                newFolderNameText = ""
                            }
                            showNewFolderDialog = false
                            newFolderParentId = null
                        },
                        modifier = Modifier.testTag("downloader_create_folder_confirm_btn"),
                    ) {
                        Text(if (lang == AppLanguage.BN) "তৈরি করুন" else "Create")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showNewFolderDialog = false
                            newFolderParentId = null
                        },
                    ) {
                        Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel")
                    }
                },
            )
        }

        // Rename Folder Dialog
        folderToRename?.let { targetFolder ->
            AlertDialog(
                onDismissRequest = { folderToRename = null },
                title = {
                    Text(
                        text = if (lang == AppLanguage.BN) "ফোল্ডারের নাম পরিবর্তন করুন" else "Rename Folder",
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    OutlinedTextField(
                        value = folderRenameText,
                        onValueChange = { folderRenameText = it },
                        placeholder = { Text(if (lang == AppLanguage.BN) "নতুন নাম লিখুন" else "Enter new name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("downloader_rename_folder_input"),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (folderRenameText.isNotBlank()) {
                                onRenameFolder(targetFolder, folderRenameText.trim())
                            }
                            folderToRename = null
                        },
                        modifier = Modifier.testTag("downloader_rename_folder_confirm_btn"),
                    ) {
                        Text(if (lang == AppLanguage.BN) "সংরক্ষণ" else "Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { folderToRename = null }) {
                        Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel")
                    }
                },
            )
        }

        // Target Folder Selection Sheet
        if (showFolderSelectSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showFolderSelectSheet = false },
                sheetState = sheetState,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BN) "ডাউনলোড সংরক্ষণ ফোল্ডার বেছে নিন" else "Select Download Destination Folder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = { showFolderSelectSheet = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showFolderSelectSheet = false
                                newFolderParentId = null
                                newFolderNameText = ""
                                showNewFolderDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (lang == AppLanguage.BN) "+ নতুন ফোল্ডার" else "+ New Folder", maxLines = 1)
                        }
                        if (selectedTargetFolder != null) {
                            OutlinedButton(
                                onClick = {
                                    showFolderSelectSheet = false
                                    newFolderParentId = selectedTargetFolder.id
                                    newFolderNameText = ""
                                    showNewFolderDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (lang == AppLanguage.BN) "+ সাবফোল্ডার" else "+ Subfolder", maxLines = 1)
                            }
                        }
                    }

                    if (rootFolderTree.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BN) {
                                    "কোনো ফোল্ডার নেই — ডাউনলোড করলে স্বয়ংক্রিয়ভাবে 'ডাউনলোডস' তৈরি হবে অথবা উপরে '+ নতুন ফোল্ডার' চাপুন।"
                                } else {
                                    "No folders yet — downloading will auto-create 'Downloads' or tap '+ New Folder' above."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(rootFolderTree, key = { "sheet_${it.folder.id}" }) { node ->
                                val folder = node.folder
                                val isSelected = selectedDownloadFolderId == folder.id
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = glassBorder(highlighted = isSelected),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = (node.depth * 18).dp)
                                        .clickable {
                                            selectedDownloadFolderId = folder.id
                                            onSetDownloadDestinationFolderId(folder.id)
                                            showFolderSelectSheet = false
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                if (node.depth > 0) Icons.Outlined.Folder else Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (isSelected) {
                                            Text(
                                                text = if (lang == AppLanguage.BN) "নির্বাচিত" else "Selected",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressBanner(
    fileName: String?,
    progress: Float?,
    cancelLabel: String,
    onCancel: () -> Unit,
    targetFolderName: String? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        border = glassBorder(highlighted = true),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileName ?: "Downloading…",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (targetFolderName != null) {
                        Text(
                            text = "📁 $targetFolderName ফোল্ডারে সেভ হচ্ছে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
                TextButton(onClick = onCancel) {
                    Text(cancelLabel)
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                )
            } else {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }
        }
    }
}

@Composable
private fun DownloaderMessageBanner(
    text: String,
    onDismiss: (() -> Unit)?,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = glassBorder(highlighted = true),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadedMediaRow(
    item: DriveItemEntity,
    folderName: String?,
    isPlayingThis: Boolean,
    lang: AppLanguage,
    onClick: () -> Unit,
    onPlayAudio: () -> Unit,
    onPlayVideo: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val isAudio = item.fileType == "audio"
    val isVideo = item.fileType == "video"
    var showMenu by remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("downloaded_item_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        highlighted = item.isStarred || isPlayingThis,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isPlayingThis) 0.2f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        isVideo -> Icons.Rounded.Videocam
                        isAudio -> Icons.Outlined.MusicNote
                        else -> Icons.Outlined.AudioFile
                    },
                    contentDescription = item.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isPlayingThis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val folderTag = folderName?.let { " • 📁 $it" }.orEmpty()
                Text(
                    text = "${if (isAudio) "Audio" else "Video"} • ${formatSizeBengali(item.sizeBytes)}$folderTag • ${formatRelativeDate(item.updatedAt, lang)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Quick Play Button for Audio or Video
            if (isAudio) {
                IconButton(onClick = onPlayAudio) {
                    Icon(
                        imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlayingThis) "Pause audio" else "Play audio",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else if (isVideo) {
                IconButton(onClick = onPlayVideo) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Star toggle
            IconButton(onClick = onToggleStar) {
                Icon(
                    imageVector = if (item.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Star",
                    tint = if (item.isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }

            // More Options Dropdown (Rename, Copy, Move, Share, Delete)
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "প্লে করুন" else "Play") },
                        leadingIcon = {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            if (isAudio) onPlayAudio() else if (isVideo) onPlayVideo() else onClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "কপি করুন" else "Copy") },
                        leadingIcon = {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onCopy()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "অন্য ফোল্ডারে মুভ করুন" else "Move to Folder") },
                        leadingIcon = {
                            Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onMove()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "নাম পরিবর্তন" else "Rename") },
                        leadingIcon = {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "শেয়ার করুন" else "Share") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onShare()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "মুছে ফেলুন" else "Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

private val EXCLUDED_DOWNLOADER_FOLDER_NAMES = setOf(
    "my media",
    "my note",
    "my notes",
    "note backup",
    "note backups",
    "আমার নথিপত্র",
    "আমার নোট",
    "নথি ব্যাকআপ",
    "নোট ব্যাকআপ",
)

private data class DownloaderFolderNode(
    val folder: DriveFolderEntity,
    val depth: Int,
)

private fun filterDownloaderFolders(allFolders: List<DriveFolderEntity>): List<DriveFolderEntity> {
    val byId = allFolders.associateBy { it.id }
    fun hasExcludedAncestor(folder: DriveFolderEntity): Boolean {
        var current: DriveFolderEntity? = folder
        val visited = HashSet<Long>()
        while (current != null) {
            if (current.name.trim().lowercase() in EXCLUDED_DOWNLOADER_FOLDER_NAMES) {
                return true
            }
            if (!visited.add(current.id)) break
            current = current.parentId?.let { byId[it] }
        }
        return false
    }
    return allFolders.filterNot { hasExcludedAncestor(it) }
}

private fun buildFolderTree(
    folders: List<DriveFolderEntity>,
    rootParentId: Long? = null,
): List<DownloaderFolderNode> {
    val ids = folders.map { it.id }.toSet()
    val grouped = folders.groupBy { folder ->
        val pid = folder.parentId
        if (pid != null && pid !in ids) null else pid
    }
    val result = mutableListOf<DownloaderFolderNode>()
    val visited = HashSet<Long>()

    fun visit(parentId: Long?, depth: Int) {
        val children = grouped[parentId].orEmpty()
        for (child in children) {
            if (!visited.add(child.id)) continue
            result.add(DownloaderFolderNode(folder = child, depth = depth))
            visit(child.id, (depth + 1).coerceAtMost(5))
        }
    }

    visit(rootParentId, 0)
    return result
}

private fun buildFolderPathLabel(
    folder: DriveFolderEntity,
    foldersById: Map<Long, DriveFolderEntity>,
): String {
    val parts = mutableListOf<String>()
    var current: DriveFolderEntity? = folder
    val visited = HashSet<Long>()
    while (current != null && visited.add(current.id)) {
        parts.add(0, current.name)
        current = current.parentId?.let { foldersById[it] }
    }
    return parts.joinToString(" / ")
}

@Composable
private fun DownloaderFolderRow(
    node: DownloaderFolderNode,
    lang: AppLanguage,
    fileCount: Int,
    subfolderCount: Int,
    isSaveTarget: Boolean,
    onOpen: () -> Unit,
    onCreateSubfolder: () -> Unit,
    onRename: () -> Unit,
    onSetAsDownloadTarget: () -> Unit,
) {
    val folder = node.folder
    var showMenu by remember { mutableStateOf(false) }

    val subtitleText = buildString {
        if (lang == AppLanguage.BN) {
            if (subfolderCount > 0) {
                append("${subfolderCount.toBengali()} সাবফোল্ডার • ")
            }
            append("${fileCount.toBengali()} ফাইল")
        } else {
            if (subfolderCount > 0) {
                append("$subfolderCount subfolders • ")
            }
            append("$fileCount files")
        }
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (node.depth * 18).dp)
            .testTag("downloader_folder_row_${folder.id}"),
        shape = RoundedCornerShape(16.dp),
        highlighted = isSaveTarget,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isSaveTarget) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (node.depth > 0) Icons.Outlined.Folder else Icons.Rounded.Folder,
                    contentDescription = folder.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isSaveTarget) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BN) "সেভ" else "Save",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onRename,
                modifier = Modifier.testTag("downloader_rename_folder_btn_${folder.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DriveFileRenameOutline,
                    contentDescription = if (lang == AppLanguage.BN) "নাম পরিবর্তন" else "Rename folder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("downloader_folder_menu_btn_${folder.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = if (lang == AppLanguage.BN) "ফোল্ডার মেনু" else "Folder actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "সাবফোল্ডার তৈরি করুন" else "Create Subfolder") },
                        leadingIcon = {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onCreateSubfolder()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "নাম পরিবর্তন করুন" else "Rename Folder") },
                        leadingIcon = {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (lang == AppLanguage.BN) "ডাউনলোড ফোল্ডার করুন" else "Set as Download Folder") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onSetAsDownloadTarget()
                        },
                    )
                }
            }
        }
    }
}
