package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DriveItemEntity
import com.example.data.media.MediaDeduplicator
import com.example.data.media.MediaMetadata
import com.example.data.media.MediaMetadataHelper
import com.example.ui.components.DeviceFoldersSheet
import com.example.ui.components.DuplicateMediaSheet
import com.example.ui.components.GlassCard
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.InAppVideoPlayerSheet
import com.example.ui.components.LocalSyncStatusPill
import com.example.ui.components.PremiumSearchBar
import com.example.ui.components.formatSizeBengali
import com.example.ui.components.glassBorder
import com.example.ui.components.toBengali
import com.example.ui.components.toBengaliDigits
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.WorkshopUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class MediaFilterTab(val key: String) {
    ALL("all"),
    PHOTOS("photos"),
    VIDEOS("videos"),
    FAVORITES("favorites"),
    WITH_LOCATION("location"),
}

private data class MediaDaySection(
    val dayKey: String,
    val dateLabel: String,
    val locationSummary: String?,
    val items: List<DriveItemEntity>,
)

@Composable
fun MediaScreen(
    state: WorkshopUiState,
    onImportMediaUris: (List<Uri>) -> Unit,
    onAddWatchedFolder: (Uri) -> Unit = {},
    onToggleWatchedFolderAutoSave: (String, Boolean) -> Unit = { _, _ -> },
    onRemoveWatchedFolder: (String) -> Unit = {},
    onSyncWatchedFolders: (Boolean, String?) -> Unit = { _, _ -> },
    onToggleStar: (DriveItemEntity) -> Unit,
    onRenameItem: (DriveItemEntity, String) -> Unit,
    onDeleteItem: (DriveItemEntity) -> Unit,
    onDeleteItems: (List<DriveItemEntity>) -> Unit = { items -> items.forEach(onDeleteItem) },
    onShareItem: (DriveItemEntity) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(MediaFilterTab.ALL) }
    var selectedDetailsItemId by remember { mutableStateOf<Long?>(null) }
    var activeVideoItemId by remember { mutableStateOf<Long?>(null) }
    var showDeviceFoldersSheet by remember { mutableStateOf(false) }
    var showDuplicatesSheet by remember { mutableStateOf(false) }
    var duplicateExtraCount by remember { mutableStateOf(0) }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportMediaUris(uris)
        }
    }

    val deviceFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onAddWatchedFolder(treeUri)
        }
    }

    // Automatically check selected device folders whenever My Media opens
    LaunchedEffect(Unit) {
        onSyncWatchedFolders(true, null)
    }

    val mediaItems = remember(state.driveItems) {
        state.driveItems.filter {
            it.fileType == "image" || it.fileType == "video" || it.fileType == "scan"
        }
    }

    var metadataMap by remember { mutableStateOf<Map<Long, MediaMetadata>>(emptyMap()) }
    LaunchedEffect(mediaItems) {
        val loaded = LinkedHashMap<Long, MediaMetadata>(mediaItems.size)
        for (item in mediaItems) {
            loaded[item.id] = MediaMetadataHelper.extractMediaMetadata(context, item)
        }
        metadataMap = loaded
        duplicateExtraCount = MediaDeduplicator.findDuplicateGroups(mediaItems).sumOf { it.extraCopiesCount }
    }

    val photoCount = remember(mediaItems) { mediaItems.count { it.fileType == "image" || it.fileType == "scan" } }
    val videoCount = remember(mediaItems) { mediaItems.count { it.fileType == "video" } }
    val starredCount = remember(mediaItems) { mediaItems.count { it.isStarred } }
    val locationCount = remember(mediaItems, metadataMap) {
        mediaItems.count { metadataMap[it.id]?.locationLabel != null }
    }
    val totalMediaBytes = remember(mediaItems) { mediaItems.sumOf { it.sizeBytes } }

    val filteredMedia = remember(mediaItems, metadataMap, query, selectedTab) {
        val q = query.trim()
        mediaItems
            .filter { item ->
                val meta = metadataMap[item.id]
                val matchesQuery = q.isEmpty() ||
                    item.name.contains(q, ignoreCase = true) ||
                    (meta?.locationLabel?.contains(q, ignoreCase = true) == true)
                val matchesTab = when (selectedTab) {
                    MediaFilterTab.ALL -> true
                    MediaFilterTab.PHOTOS -> item.fileType == "image" || item.fileType == "scan"
                    MediaFilterTab.VIDEOS -> item.fileType == "video"
                    MediaFilterTab.FAVORITES -> item.isStarred
                    MediaFilterTab.WITH_LOCATION -> meta?.locationLabel != null
                }
                matchesQuery && matchesTab
            }
            .sortedByDescending { item ->
                metadataMap[item.id]?.captureTimestampMs ?: item.updatedAt
            }
    }

    val daySections = remember(filteredMedia, metadataMap, lang) {
        buildDaySections(
            items = filteredMedia,
            metadataMap = metadataMap,
            lang = lang,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = if (maxWidth >= 600.dp) {
            (maxWidth / 128.dp).toInt().coerceIn(4, 6)
        } else {
            3
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Google Photos-style Top App Bar
            item {
                GooglePhotosTopBar(
                    title = s.mediaTitle,
                    itemCount = mediaItems.size,
                    totalBytes = totalMediaBytes,
                    lang = lang,
                    isSignedIn = !state.googleAccountEmail.isNullOrBlank(),
                    isSyncing = state.isSyncing,
                    onAddClick = {
                        visualMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onOpenProfile = onOpenProfile,
                )
            }

            // Google Photos-style Search Pill (searches name or location)
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    PremiumSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = when (lang) {
                            AppLanguage.BN -> "নাম বা লোকেশন দিয়ে খুঁজুন..."
                            AppLanguage.FR -> "Rechercher par nom ou lieu..."
                            AppLanguage.EN -> "Search by name or location..."
                        },
                        testTag = "media_search_input",
                    )
                }
            }

            // Quick Utilities Row: Device Folders (Auto-Save) & Duplicate Check
            item {
                val activeFolders = state.watchedMediaFolders
                val enabledCount = activeFolders.count { it.autoSaveEnabled }
                val enabledCountText = if (lang == AppLanguage.BN) enabledCount.toBengali() else enabledCount.toString()
                val dupCountText = if (lang == AppLanguage.BN) duplicateExtraCount.toBengali() else duplicateExtraCount.toString()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Device Folders Card
                    GlassCard(
                        shape = RoundedCornerShape(16.dp),
                        highlighted = activeFolders.isNotEmpty(),
                        onClick = { showDeviceFoldersSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("media_device_folders_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.isAutoSavingMediaFolders) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderSpecial,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.BN -> "ডিভাইস ফোল্ডার"
                                        AppLanguage.FR -> "Dossiers"
                                        AppLanguage.EN -> "Device Folders"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (activeFolders.isEmpty()) {
                                        when (lang) {
                                            AppLanguage.BN -> "অটো-সেভ চালু"
                                            AppLanguage.FR -> "Sauvegarde auto"
                                            AppLanguage.EN -> "Auto-save"
                                        }
                                    } else {
                                        when (lang) {
                                            AppLanguage.BN -> "$enabledCountText টি চালু"
                                            AppLanguage.FR -> "$enabledCountText actif(s)"
                                            AppLanguage.EN -> "$enabledCountText active"
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Duplicate Check Card
                    GlassCard(
                        shape = RoundedCornerShape(16.dp),
                        highlighted = duplicateExtraCount > 0,
                        onClick = { showDuplicatesSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("media_duplicate_check_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (duplicateExtraCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = if (duplicateExtraCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.BN -> "ডুপ্লিকেট চেক"
                                        AppLanguage.FR -> "Doublons"
                                        AppLanguage.EN -> "Duplicates"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (duplicateExtraCount > 0) {
                                        when (lang) {
                                            AppLanguage.BN -> "$dupCountText টি পাওয়া গেছে"
                                            AppLanguage.FR -> "$dupCountText trouvé(s)"
                                            AppLanguage.EN -> "$dupCountText found"
                                        }
                                    } else {
                                        when (lang) {
                                            AppLanguage.BN -> "সব ইউনিক"
                                            AppLanguage.FR -> "Aucun doublon"
                                            AppLanguage.EN -> "All unique"
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (duplicateExtraCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Compact Filter Pills Row (Google Photos collections strip)
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(MediaFilterTab.entries) { tab ->
                        val count = when (tab) {
                            MediaFilterTab.ALL -> mediaItems.size
                            MediaFilterTab.PHOTOS -> photoCount
                            MediaFilterTab.VIDEOS -> videoCount
                            MediaFilterTab.FAVORITES -> starredCount
                            MediaFilterTab.WITH_LOCATION -> locationCount
                        }
                        val baseLabel = when (tab) {
                            MediaFilterTab.ALL -> s.mediaAllLabel
                            MediaFilterTab.PHOTOS -> s.mediaPhotosLabel
                            MediaFilterTab.VIDEOS -> s.mediaVideosLabel
                            MediaFilterTab.FAVORITES -> when (lang) {
                                AppLanguage.BN -> "প্রিয়"
                                AppLanguage.FR -> "Favoris"
                                AppLanguage.EN -> "Favorites"
                            }
                            MediaFilterTab.WITH_LOCATION -> when (lang) {
                                AppLanguage.BN -> "লোকেশন"
                                AppLanguage.FR -> "Lieux"
                                AppLanguage.EN -> "Places"
                            }
                        }
                        val countStr = if (lang == AppLanguage.BN) count.toBengali() else count.toString()
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            leadingIcon = if (tab == MediaFilterTab.WITH_LOCATION) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else if (tab == MediaFilterTab.FAVORITES) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = if (count > 0) "$baseLabel ($countStr)" else baseLabel,
                                    maxLines = 1,
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("media_filter_${tab.key}"),
                        )
                    }
                }
            }

            // Google Photos Date-Grouped Media Grid or Empty State
            if (filteredMedia.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        IllustratedEmptyState(
                            title = s.mediaEmptyTitle,
                            subtitle = s.mediaEmptySubtitle,
                            actionLabel = s.mediaAddVisualBtn,
                            onAction = {
                                visualMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            testTag = "media_empty_add_btn",
                        )
                    }
                }
            } else {
                daySections.forEach { section ->
                    item(key = "header_${section.dayKey}") {
                        GooglePhotosDateHeader(
                            dateLabel = section.dateLabel,
                            locationSummary = section.locationSummary,
                            itemCount = section.items.size,
                            lang = lang,
                        )
                    }

                    val rows = section.items.chunked(columnCount)
                    items(
                        items = rows,
                        key = { row -> "${section.dayKey}_${row.joinToString("_") { it.id.toString() }}" },
                    ) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            rowItems.forEach { item ->
                                GooglePhotosGridTile(
                                    item = item,
                                    metadata = metadataMap[item.id],
                                    onClick = {
                                        if (item.fileType == "video") {
                                            activeVideoItemId = item.id
                                        } else {
                                            selectedDetailsItemId = item.id
                                        }
                                    },
                                    onLongClick = {
                                        selectedDetailsItemId = item.id
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columnCount - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    val activeVideoItem = activeVideoItemId?.let { id -> mediaItems.firstOrNull { it.id == id } }
    if (activeVideoItem != null) {
        val videoMeta = metadataMap[activeVideoItem.id]
        InAppVideoPlayerSheet(
            item = activeVideoItem,
            locationLabel = videoMeta?.locationLabel,
            onShowDetails = {
                activeVideoItemId = null
                selectedDetailsItemId = activeVideoItem.id
            },
            onDismiss = { activeVideoItemId = null },
            onShare = { onShareItem(activeVideoItem) },
        )
    }

    val previewItem = selectedDetailsItemId?.let { id -> mediaItems.firstOrNull { it.id == id } }
    if (previewItem != null) {
        MediaPreviewSheet(
            item = previewItem,
            metadata = metadataMap[previewItem.id],
            onPlayVideo = {
                selectedDetailsItemId = null
                activeVideoItemId = previewItem.id
            },
            onDismiss = { selectedDetailsItemId = null },
            onToggleStar = { onToggleStar(previewItem) },
            onShare = { onShareItem(previewItem) },
            onRename = { newName -> onRenameItem(previewItem, newName) },
            onDelete = {
                onDeleteItem(previewItem)
                selectedDetailsItemId = null
            },
        )
    }

    if (showDeviceFoldersSheet) {
        DeviceFoldersSheet(
            folders = state.watchedMediaFolders,
            isSyncing = state.isAutoSavingMediaFolders,
            onPickFolder = { deviceFolderPicker.launch(null) },
            onToggleAutoSave = onToggleWatchedFolderAutoSave,
            onSyncFolder = { uri -> onSyncWatchedFolders(false, uri) },
            onSyncAllFolders = { onSyncWatchedFolders(false, null) },
            onRemoveFolder = onRemoveWatchedFolder,
            onDismiss = { showDeviceFoldersSheet = false },
        )
    }

    if (showDuplicatesSheet) {
        DuplicateMediaSheet(
            mediaItems = mediaItems,
            onDeleteItems = onDeleteItems,
            onDismiss = { showDuplicatesSheet = false },
        )
    }
}

@Composable
private fun GooglePhotosTopBar(
    title: String,
    itemCount: Int,
    totalBytes: Long,
    lang: AppLanguage,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    onAddClick: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val s = appStrings()
    val countText = if (lang == AppLanguage.BN) itemCount.toBengali() else itemCount.toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PermMedia,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$countText ${s.filesLabel} • ${formatSizeBengali(totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onAddClick,
                modifier = Modifier.testTag("media_add_visual_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = s.mediaAddVisualBtn,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            LocalSyncStatusPill(
                isSignedIn = isSignedIn,
                isSyncing = isSyncing,
                onClick = onOpenProfile,
            )
        }
    }
}

@Composable
private fun GooglePhotosDateHeader(
    dateLabel: String,
    locationSummary: String?,
    itemCount: Int,
    lang: AppLanguage,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!locationSummary.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = locationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val countLabel = if (lang == AppLanguage.BN) itemCount.toBengali() else itemCount.toString()
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = glassBorder(),
        ) {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GooglePhotosGridTile(
    item: DriveItemEntity,
    metadata: MediaMetadata?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVideo = item.fileType == "video"
    val lang = LocalAppLanguage.current

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("media_grid_item_${item.id}"),
    ) {
        if (isVideo) {
            VideoThumbnailImage(
                localPath = item.localPath,
                updatedAt = item.updatedAt,
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = File(item.localPath),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle bottom scrim so duration/location overlays stay crisp over bright photos
        if (isVideo || metadata?.locationLabel != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
                        )
                    )
            )
        }

        // Starred indicator (top-left)
        if (item.isStarred) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Starred",
                    tint = Color(0xFFFACC15),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Video duration + play badge (top-right, just like Google Photos)
        if (isVideo) {
            val rawDuration = metadata?.durationLabel
            val durationText = if (rawDuration != null && lang == AppLanguage.BN) {
                rawDuration.toBengaliDigits()
            } else {
                rawDuration
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!durationText.isNullOrBlank()) {
                    Text(
                        text = durationText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.PlayCircleFilled,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Location pin badge (bottom-left) when location is embedded
        val locLabel = metadata?.locationLabel
        if (!locLabel.isNullOrBlank()) {
            val shortPlace = locLabel.substringBefore(',').trim().ifEmpty { locLabel }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = locLabel,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = shortPlace,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VideoThumbnailImage(
    localPath: String,
    updatedAt: Long,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val thumbBitmap by produceState<Bitmap?>(initialValue = null, localPath, updatedAt) {
        value = MediaMetadataHelper.extractVideoThumbnail(localPath, updatedAt)
    }

    if (thumbBitmap != null) {
        Image(
            bitmap = thumbBitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaPreviewSheet(
    item: DriveItemEntity,
    metadata: MediaMetadata?,
    onPlayVideo: () -> Unit,
    onDismiss: () -> Unit,
    onToggleStar: () -> Unit,
    onShare: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renameText by remember(item.id) { mutableStateOf(item.name) }
    var showRename by remember { mutableStateOf(false) }
    val lang = LocalAppLanguage.current
    val context = LocalContext.current

    val capturedMs = metadata?.captureTimestampMs ?: item.updatedAt
    val formattedDateTime = remember(capturedMs, lang) {
        val locale = when (lang) {
            AppLanguage.BN -> Locale("bn", "BD")
            AppLanguage.FR -> Locale.FRENCH
            AppLanguage.EN -> Locale.ENGLISH
        }
        val raw = SimpleDateFormat("d MMM yyyy, h:mm a", locale).format(Date(capturedMs))
        if (lang == AppLanguage.BN) raw.toBengaliDigits() else raw
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header with title & favorite toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(formatSizeBengali(item.sizeBytes))
                            if (!metadata?.durationLabel.isNullOrBlank()) {
                                val dur = if (lang == AppLanguage.BN) metadata!!.durationLabel!!.toBengaliDigits() else metadata!!.durationLabel!!
                                append(" • ")
                                append(dur)
                            }
                            if (metadata?.width != null && metadata.height != null) {
                                val dims = "${metadata.width} × ${metadata.height}"
                                append(" • ")
                                append(if (lang == AppLanguage.BN) dims.toBengaliDigits() else dims)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (item.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Star",
                        tint = if (item.isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Visual Preview (Photo or playable Video thumbnail)
            if (item.fileType == "image" || item.fileType == "scan") {
                AsyncImage(
                    model = File(item.localPath),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    VideoThumbnailImage(
                        localPath = item.localPath,
                        updatedAt = item.updatedAt,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f))
                    )
                    Surface(
                        onClick = onPlayVideo,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("media_preview_play_video_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
            }

            // Location & Details Card (Google Photos info sheet style)
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("media_details_location_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // GPS Location Row
                    val lat = metadata?.latitude
                    val lon = metadata?.longitude
                    val locLabel = metadata?.locationLabel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (locLabel != null) Icons.Rounded.LocationOn else Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (locLabel != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.BN -> "লোকেশন"
                                    AppLanguage.FR -> "Lieu"
                                    AppLanguage.EN -> "Location"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = locLabel ?: when (lang) {
                                    AppLanguage.BN -> "মিডিয়া ফাইলে GPS লোকেশন যুক্ত নেই"
                                    AppLanguage.FR -> "Aucune donnée GPS intégrée"
                                    AppLanguage.EN -> "No GPS location embedded in file"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (locLabel != null) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (lat != null && lon != null) {
                                Text(
                                    text = MediaMetadataHelper.formatCoordinates(lat, lon),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (lat != null && lon != null) {
                            FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        val encodedLabel = Uri.encode(locLabel ?: item.name)
                                        val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedLabel)")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when (lang) {
                                        AppLanguage.BN -> "ম্যাপ"
                                        AppLanguage.FR -> "Carte"
                                        AppLanguage.EN -> "Map"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Date / Time Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.BN -> "তারিখ ও সময়"
                                    AppLanguage.FR -> "Date et heure"
                                    AppLanguage.EN -> "Date & time"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formattedDateTime,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Local Folder / Storage Location Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.BN -> "সংরক্ষণ স্থান"
                                    AppLanguage.FR -> "Emplacement"
                                    AppLanguage.EN -> "Saved folder"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "My Media • ${File(item.localPath).name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "শেয়ার"
                            AppLanguage.FR -> "Partager"
                            AppLanguage.EN -> "Share"
                        },
                        maxLines = 1,
                    )
                }
                FilledTonalButton(
                    onClick = { showRename = !showRename },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "রিনেম"
                            AppLanguage.FR -> "Renommer"
                            AppLanguage.EN -> "Rename"
                        },
                        maxLines = 1,
                    )
                }
            }

            if (showRename) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onRename(renameText)
                            showRename = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(
                            when (lang) {
                                AppLanguage.BN -> "সেভ"
                                AppLanguage.FR -> "Enregistrer"
                                AppLanguage.EN -> "Save"
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("media_preview_delete"),
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "মাই মিডিয়া থেকে মুছুন"
                            AppLanguage.FR -> "Supprimer de My Media"
                            AppLanguage.EN -> "Delete from My Media"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = when (lang) {
                        AppLanguage.BN -> "ডিভাইসের মূল ছবি/ভিডিও ডিলিট হবে না"
                        AppLanguage.FR -> "Le fichier original sur l'appareil reste intact"
                        AppLanguage.EN -> "Original file on your device will not be deleted"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun buildDaySections(
    items: List<DriveItemEntity>,
    metadataMap: Map<Long, MediaMetadata>,
    lang: AppLanguage,
): List<MediaDaySection> {
    if (items.isEmpty()) return emptyList()

    val todayCal = Calendar.getInstance()
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val currentYear = todayCal.get(Calendar.YEAR)

    val dayFormatKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val locale = when (lang) {
        AppLanguage.BN -> Locale("bn", "BD")
        AppLanguage.FR -> Locale.FRENCH
        AppLanguage.EN -> Locale.ENGLISH
    }
    val sameYearFmt = SimpleDateFormat("d MMMM", locale)
    val diffYearFmt = SimpleDateFormat("d MMM yyyy", locale)

    val grouped = LinkedHashMap<String, MutableList<DriveItemEntity>>()
    val dayTimestamps = HashMap<String, Long>()

    for (item in items) {
        val ts = metadataMap[item.id]?.captureTimestampMs ?: item.updatedAt
        val key = dayFormatKey.format(Date(ts))
        grouped.getOrPut(key) { mutableListOf() }.add(item)
        if (!dayTimestamps.containsKey(key)) {
            dayTimestamps[key] = ts
        }
    }

    return grouped.entries.map { (key, dayItems) ->
        val sampleTs = dayTimestamps[key] ?: dayItems.first().updatedAt
        val cal = Calendar.getInstance().apply { timeInMillis = sampleTs }
        val isToday = cal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        val isYesterday = cal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

        val dateLabel = when {
            isToday -> when (lang) {
                AppLanguage.BN -> "আজ"
                AppLanguage.FR -> "Aujourd'hui"
                AppLanguage.EN -> "Today"
            }
            isYesterday -> when (lang) {
                AppLanguage.BN -> "গতকাল"
                AppLanguage.FR -> "Hier"
                AppLanguage.EN -> "Yesterday"
            }
            cal.get(Calendar.YEAR) == currentYear -> {
                val raw = sameYearFmt.format(Date(sampleTs))
                if (lang == AppLanguage.BN) raw.toBengaliDigits() else raw
            }
            else -> {
                val raw = diffYearFmt.format(Date(sampleTs))
                if (lang == AppLanguage.BN) raw.toBengaliDigits() else raw
            }
        }

        val uniqueLocations = dayItems
            .mapNotNull { metadataMap[it.id]?.locationLabel }
            .distinct()
        val locationSummary = when {
            uniqueLocations.isEmpty() -> null
            uniqueLocations.size == 1 -> uniqueLocations.first()
            else -> uniqueLocations.take(2).joinToString(" • ") { it.substringBefore(',').trim() }
        }

        MediaDaySection(
            dayKey = key,
            dateLabel = dateLabel,
            locationSummary = locationSummary,
            items = dayItems,
        )
    }
}
