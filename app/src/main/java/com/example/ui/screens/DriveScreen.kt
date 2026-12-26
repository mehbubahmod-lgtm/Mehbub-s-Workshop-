package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.PremiumActionButton
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.SyncStatusBadge
import com.example.ui.components.WorkshopScreenHeader
import com.example.ui.components.folderAccentColor
import com.example.ui.components.formatRelativeDate
import com.example.ui.components.formatSizeBengali
import com.example.ui.components.glassBorder
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.WorkshopUiState
import java.io.File

@Composable
fun DriveScreen(
    state: WorkshopUiState,
    onOpenFolder: (Long?) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (String, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onImportUri: (android.net.Uri) -> Unit,
    onDownloadItem: (DriveItemEntity) -> Unit,
    onDownloadFromCloud: () -> Unit,
    onOpenItemPreview: (DriveItemEntity) -> Unit,
    onCloseItemPreview: () -> Unit,
    onRenameItem: (DriveItemEntity, String) -> Unit,
    onMoveItem: (DriveItemEntity, Long?) -> Unit,
    onDeleteItem: (DriveItemEntity) -> Unit,
    onShareItem: (DriveItemEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleFolders = remember(state.folders) {
        filterDriveVisibleFolders(state.folders)
    }

    val currentFolder = remember(visibleFolders, state.currentFolderId) {
        visibleFolders.firstOrNull { it.id == state.currentFolderId }
    }
    BackHandler(enabled = state.currentFolderId != null) { onNavigateUp() }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showUploadMenu by remember { mutableStateOf(false) }
    var showDownloadMenu by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportUri(uri) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportUri(uri) }

    val childFolders = remember(visibleFolders, state.currentFolderId) {
        visibleFolders.filter { it.parentId == state.currentFolderId }
    }

    val folderItems = remember(state.driveItems, state.currentFolderId) {
        state.driveItems.filter { it.folderId == state.currentFolderId }
    }

    val s = appStrings()
    val lang = LocalAppLanguage.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            WorkshopScreenHeader(
                title = currentFolder?.name ?: s.driveTitle,
                subtitle = if (currentFolder != null) s.driveTitle else "${s.foldersLabel} ও ${s.filesLabel}",
                icon = Icons.Rounded.CloudQueue,
                leadingContent = if (currentFolder != null) {
                    {
                        IconButton(
                            onClick = onNavigateUp,
                            modifier = Modifier.testTag("drive_back_folder"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                } else {
                    null
                },
                trailingContent = {
                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier.testTag("drive_header_menu_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Drive Menu",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("ফাইল আপলোড") },
                                leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    openDocLauncher.launch(arrayOf("*/*"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("ছবি আপলোড") },
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    pickImageLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("ফাইল ডাউনলোড (ক্লাউড সিঙ্ক)") },
                                leadingIcon = { Icon(Icons.Rounded.CloudDownload, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    onDownloadFromCloud()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("নতুন ফোল্ডার") },
                                leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    showCreateFolderDialog = true
                                },
                            )
                        }
                    }
                },
            )
        }

        // Upload / Download / New Folder menu card
        item {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drive_action_menu_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PremiumActionButton(
                            label = "আপলোড",
                            icon = Icons.Rounded.UploadFile,
                            onClick = { showUploadMenu = true },
                            testTag = "drive_upload_menu_btn",
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DropdownMenu(
                            expanded = showUploadMenu,
                            onDismissRequest = { showUploadMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("যেকোনো ফাইল আপলোড") },
                                leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    openDocLauncher.launch(arrayOf("*/*"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("ছবি আপলোড") },
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    pickImageLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val downloadableItems = remember(folderItems, state.driveItems) {
                            if (folderItems.isNotEmpty()) folderItems else state.driveItems
                        }
                        val folderNameMap = remember(visibleFolders) {
                            visibleFolders.associate { it.id to it.name }
                        }
                        PremiumActionButton(
                            label = "ডাউনলোড",
                            icon = Icons.Outlined.Download,
                            onClick = { showDownloadMenu = true },
                            testTag = "drive_download_menu_btn",
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DropdownMenu(
                            expanded = showDownloadMenu,
                            onDismissRequest = { showDownloadMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Google Drive থেকে সিঙ্ক করুন") },
                                leadingIcon = { Icon(Icons.Rounded.CloudDownload, contentDescription = null) },
                                onClick = {
                                    showDownloadMenu = false
                                    onDownloadFromCloud()
                                },
                            )
                            downloadableItems.forEach { fileItem ->
                                val parentName = fileItem.folderId?.let { folderNameMap[it] }
                                val displayName = if (folderItems.isEmpty() && !parentName.isNullOrBlank()) {
                                    "$parentName / ${fileItem.name}"
                                } else {
                                    fileItem.name
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "ডাউনলোড: $displayName",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        onDownloadItem(fileItem)
                                    },
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = glassBorder(highlighted = true),
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.testTag("drive_new_folder_btn"),
                        ) {
                            Icon(
                                Icons.Outlined.CreateNewFolder,
                                contentDescription = s.foldersLabel,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // Folders list
        if (childFolders.isNotEmpty()) {
            item {
                PremiumSectionHeader(title = s.foldersLabel)
            }
            items(childFolders, key = { "folder_${it.id}" }) { folder ->
                val count = state.driveItems.count { it.folderId == folder.id }
                FolderRowCard(
                    folder = folder,
                    fileCount = count,
                    onClick = { onOpenFolder(folder.id) },
                    onDelete = { onDeleteFolder(folder.id) },
                )
            }
        }

        // Files inside current folder
        if (folderItems.isNotEmpty()) {
            item {
                val countStr = if (lang == AppLanguage.BN) folderItems.size.toBengali() else folderItems.size.toString()
                PremiumSectionHeader(title = s.filesLabel, badgeText = countStr)
            }
            items(folderItems, key = { "item_${it.id}" }) { item ->
                DriveListCard(
                    item = item,
                    onClick = { onOpenItemPreview(item) },
                    onDownload = { onDownloadItem(item) },
                    onShare = { onShareItem(item) },
                    onDelete = { onDeleteItem(item) },
                )
            }
        }

        if (childFolders.isEmpty() && folderItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "কোনো ফোল্ডার বা ফাইল নেই",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, color ->
                onCreateFolder(name, color)
                showCreateFolderDialog = false
            },
        )
    }

    state.previewDriveItem?.let { item ->
        DrivePreviewSheet(
            item = item,
            textPreview = state.previewTextContent,
            folders = visibleFolders,
            onDismiss = onCloseItemPreview,
            onDownload = { onDownloadItem(item) },
            onShare = { onShareItem(item) },
            onDelete = { onDeleteItem(item) },
            onRename = { newName -> onRenameItem(item, newName) },
            onMove = { folderId -> onMoveItem(item, folderId) },
        )
    }
}

@Composable
private fun FolderRowCard(
    folder: DriveFolderEntity,
    fileCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = folderAccentColor(folder.colorKey)
    val lang = LocalAppLanguage.current
    val countStr = if (lang == AppLanguage.BN) "${fileCount.toBengali()}টি ফাইল" else "$fileCount files"
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_folder_${folder.id}"),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = countStr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SyncStatusBadge(syncStatus = folder.syncStatus)
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_folder_${folder.id}"),
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete Folder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun DriveListCard(
    item: DriveItemEntity,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    var showItemMenu by remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_item_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DriveThumbnail(item = item, modifier = Modifier.size(48.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${formatSizeBengali(item.sizeBytes)} • ${formatRelativeDate(item.updatedAt, lang)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        SyncStatusBadge(syncStatus = item.syncStatus)
                    }
                }
                Box {
                    IconButton(
                        onClick = { showItemMenu = true },
                        modifier = Modifier.testTag("drive_item_menu_${item.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "File Options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showItemMenu,
                        onDismissRequest = { showItemMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("ডাউনলোড করুন") },
                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                onDownload()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("বিস্তারিত / রিনেম / মুভ") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                onClick()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("শেয়ার করুন") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("মুছুন") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = glassBorder(highlighted = true),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDownload)
                        .testTag("drive_download_item_${item.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Download,
                            contentDescription = "Download",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "ডাউনলোড করুন",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveThumbnail(item: DriveItemEntity, modifier: Modifier = Modifier) {
    if (item.fileType == "image") {
        AsyncImage(
            model = File(item.localPath),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
        )
    } else {
        val icon = when (item.fileType) {
            "pdf" -> Icons.Outlined.PictureAsPdf
            "text" -> Icons.Outlined.Description
            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
        val tint = MaterialTheme.colorScheme.primary
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var folderName by remember { mutableStateOf("") }
    var colorKey by remember { mutableStateOf("teal") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("নতুন ফোল্ডার", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text("ফোল্ডারের নাম") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("new_folder_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("teal" to "গাঢ়", "blue" to "মাঝারি", "amber" to "হালকা", "purple" to "সতেজ").forEach { (key, label) ->
                        FilterChip(
                            selected = colorKey == key,
                            onClick = { colorKey = key },
                            label = { Text(label) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(folderName, colorKey) },
                enabled = folderName.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("confirm_create_folder"),
            ) {
                Text("তৈরি করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrivePreviewSheet(
    item: DriveItemEntity,
    textPreview: String?,
    folders: List<DriveFolderEntity>,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    onMove: (Long?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renameText by remember(item.id) { mutableStateOf(item.name) }
    var showRename by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    val lang = LocalAppLanguage.current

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${formatSizeBengali(item.sizeBytes)} • ${formatRelativeDate(item.updatedAt, lang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SyncStatusBadge(syncStatus = item.syncStatus)
                }
            }

            val visualPath = if (item.fileType == "image") item.localPath else null
            if (visualPath != null && File(visualPath).exists()) {
                AsyncImage(
                    model = File(visualPath),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            } else if (textPreview != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = glassBorder(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = textPreview,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Button(
                onClick = onDownload,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("drive_preview_download"),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ডিভাইসে ডাউনলোড করুন")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("শেয়ার", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { showRename = !showRename; showMove = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("রিনেম", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { showMove = !showMove; showRename = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("মুভ", maxLines = 1)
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
                        onClick = { onRename(renameText); showRename = false },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("সেভ")
                    }
                }
            }

            if (showMove) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = item.folderId == null,
                            onClick = { onMove(null); showMove = false },
                            label = { Text("রুট ড্রাইভ") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                    items(folders) { folder ->
                        FilterChip(
                            selected = item.folderId == folder.id,
                            onClick = { onMove(folder.id); showMove = false },
                            label = { Text(folder.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }

            TextButton(
                onClick = onDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("drive_preview_delete"),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(6.dp))
                Text("ড্রাইভ থেকে মুছুন", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val EXCLUDED_DRIVE_FOLDER_NAMES = setOf(
    "my media",
    "মাই মিডিয়া",
    "my note",
    "my notes",
    "note backup",
    "note backups",
    "আমার নথিপত্র",
    "আমার নোট",
    "নথি ব্যাকআপ",
    "নোট ব্যাকআপ",
)

private fun filterDriveVisibleFolders(allFolders: List<DriveFolderEntity>): List<DriveFolderEntity> {
    val byId = allFolders.associateBy { it.id }
    fun hasExcludedAncestor(folder: DriveFolderEntity): Boolean {
        var current: DriveFolderEntity? = folder
        val visited = HashSet<Long>()
        while (current != null) {
            if (current.name.trim().lowercase() in EXCLUDED_DRIVE_FOLDER_NAMES) {
                return true
            }
            if (!visited.add(current.id)) break
            current = current.parentId?.let { byId[it] }
        }
        return false
    }
    return allFolders.filterNot { hasExcludedAncestor(it) }
}
