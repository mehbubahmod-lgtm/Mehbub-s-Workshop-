package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.local.SyncStatus
import com.example.data.scan.ScanPdfPipeline
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun scanFolderBreadcrumbChain(
    folderId: Long?,
    folders: List<ScanFolderEntity>,
): List<ScanFolderEntity> {
    if (folderId == null) return emptyList()
    val byId = folders.associateBy { it.id }
    val chain = mutableListOf<ScanFolderEntity>()
    val seen = mutableSetOf<Long>()
    var cur = byId[folderId]
    while (cur != null && seen.add(cur.id)) {
        chain.add(cur)
        cur = cur.parentId?.let { byId[it] }
    }
    return chain.reversed()
}

fun scanFolderBreadcrumbLabel(
    folderId: Long?,
    folders: List<ScanFolderEntity>,
): String? {
    val chain = scanFolderBreadcrumbChain(folderId, folders)
    return if (chain.isEmpty()) null else chain.joinToString(" / ") { it.name }
}

@Composable
fun ScansBreadcrumbBar(
    currentFolderId: Long?,
    folders: List<ScanFolderEntity>,
    showTrash: Boolean,
    trashCount: Int,
    onSelectFolder: (Long?) -> Unit,
    onToggleTrash: (Boolean) -> Unit,
    onNewFolder: () -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    val chain = remember(currentFolderId, folders) { scanFolderBreadcrumbChain(currentFolderId, folders) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = !showTrash && currentFolderId == null,
                    onClick = {
                        onToggleTrash(false)
                        onSelectFolder(null)
                    },
                    label = { Text(s.scansAllRootLabel, maxLines = 1) },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("scans_breadcrumb_root"),
                )
                if (!showTrash) {
                    chain.forEach { folder ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        FilterChip(
                            selected = folder.id == currentFolderId,
                            onClick = { onSelectFolder(folder.id) },
                            label = { Text(folder.name, maxLines = 1) },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("scans_breadcrumb_${folder.id}"),
                        )
                    }
                }
            }

            if (!showTrash) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = glassBorder(highlighted = true),
                    modifier = Modifier.size(48.dp),
                ) {
                    IconButton(
                        onClick = onNewFolder,
                        modifier = Modifier.testTag("scans_new_folder_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = s.scansNewFolderBtn,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (showTrash) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = glassBorder(highlighted = showTrash),
                modifier = Modifier.size(48.dp),
            ) {
                IconButton(
                    onClick = { onToggleTrash(!showTrash) },
                    modifier = Modifier.testTag("scans_trash_toggle_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = s.scansTrashLabel,
                        tint = if (showTrash) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (showTrash && trashCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val countLabel = if (lang == AppLanguage.BN) trashCount.toBengali() else trashCount.toString()
                Text(
                    text = "${s.scansTrashLabel} ($countLabel)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = onEmptyTrash,
                    modifier = Modifier.testTag("scans_empty_trash_btn"),
                ) {
                    Text(s.scansEmptyTrashBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ScanFolderCard(
    folder: ScanFolderEntity,
    subfolderCount: Int,
    pdfCount: Int,
    inTrash: Boolean,
    onOpen: () -> Unit,
    onCreateSubfolder: () -> Unit,
    onRename: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val accent = folderAccentColor(folder.colorKey)
    var menuOpen by remember { mutableStateOf(false) }

    val summaryText = remember(subfolderCount, pdfCount, lang) {
        if (lang == AppLanguage.BN) {
            "${subfolderCount.toBengali()} ফোল্ডার • ${pdfCount.toBengali()} PDF"
        } else {
            "$subfolderCount folders • $pdfCount PDFs"
        }
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_folder_card_${folder.id}"),
        shape = RoundedCornerShape(20.dp),
        onClick = { if (!inTrash) onOpen() },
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
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (!inTrash) {
                        SyncStatusBadge(syncStatus = folder.syncStatus)
                    }
                }
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("scan_folder_more_${folder.id}"),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Folder actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (inTrash) {
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "পুনরুদ্ধার" else "Restore") },
                            leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                            onClick = { menuOpen = false; onRestore() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "স্থায়ীভাবে মুছুন" else "Delete forever") },
                            leadingIcon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null) },
                            onClick = { menuOpen = false; onDeleteForever() },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "নতুন সাবফোল্ডার" else "New subfolder") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = { menuOpen = false; onCreateSubfolder() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "নাম বদলান" else "Rename") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                            onClick = { menuOpen = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "ট্র্যাশে পাঠান" else "Move to trash") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; onTrash() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScanPdfCard(
    scan: ScanDocumentEntity,
    folderLabel: String?,
    inTrash: Boolean,
    onOpenViewer: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onResolveKeepLocal: () -> Unit,
    onResolveUseCloud: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    var menuOpen by remember { mutableStateOf(false) }
    var thumbBitmap by remember(scan.pdfPath, scan.updatedAt) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(scan.pdfPath, scan.updatedAt) {
        thumbBitmap = withContext(Dispatchers.IO) {
            ScanPdfPipeline.renderPdfPageBitmap(scan.pdfPath, pageIndex = 0, targetWidth = 260)
        }
    }

    GlassCard(
        shape = RoundedCornerShape(20.dp),
        highlighted = scan.syncStatus == SyncStatus.CONFLICT,
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_item_${scan.id}"),
        onClick = { if (!inTrash) onOpenViewer() },
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 50.dp, height = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = thumbBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = scan.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = scan.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val pgStr = if (lang == AppLanguage.BN) {
                        "${scan.pageCount.toBengali()} পৃষ্ঠা"
                    } else {
                        "${scan.pageCount} pg"
                    }
                    Text(
                        text = "$pgStr • ${formatSizeBengali(scan.pdfSizeBytes)} • ${formatRelativeDate(scan.updatedAt, lang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!inTrash) {
                            SyncStatusBadge(syncStatus = scan.syncStatus)
                        }
                        if (!folderLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Text(
                                    text = folderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                if (!inTrash) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("scan_share_${scan.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = s.scansSharePdfBtn,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.testTag("scan_more_${scan.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "PDF actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (inTrash) {
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "পুনরুদ্ধার" else "Restore") },
                                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                                onClick = { menuOpen = false; onRestore() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "স্থায়ীভাবে মুছুন" else "Delete forever") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null) },
                                onClick = { menuOpen = false; onDeleteForever() },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(s.scansDownloadPdfBtn) },
                                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                onClick = { menuOpen = false; onDownload() },
                            )
                            DropdownMenuItem(
                                text = { Text(s.scansOpenExternalBtn) },
                                leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                                onClick = { menuOpen = false; onOpenExternal() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "নাম বদলান" else "Rename") },
                                leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                                onClick = { menuOpen = false; onRename() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "ফোল্ডারে নিন" else "Move to folder") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
                                onClick = { menuOpen = false; onMove() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "ট্র্যাশে পাঠান" else "Move to trash") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                onClick = { menuOpen = false; onTrash() },
                            )
                        }
                    }
                }
            }

            if (!inTrash && scan.syncStatus == SyncStatus.CONFLICT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onResolveKeepLocal,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_conflict_keep_local_${scan.id}"),
                    ) {
                        Text(s.scansConflictKeepLocal, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onResolveUseCloud,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_conflict_use_cloud_${scan.id}"),
                    ) {
                        Text(s.scansConflictUseCloud, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ScanFolderNameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scan_folder_name_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("scan_folder_confirm_btn"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ScanRenameDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val lang = LocalAppLanguage.current
    var name by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lang == AppLanguage.BN) "PDF নাম বদলান" else "Rename PDF", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scan_rename_pdf_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(if (lang == AppLanguage.BN) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel") }
        },
    )
}

@Composable
fun ScanMoveFolderDialog(
    folders: List<ScanFolderEntity>,
    selectedFolderId: Long?,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (lang == AppLanguage.BN) "কোন স্ক্যান ফোল্ডারে নেবেন?" else "Move PDF to folder",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedFolderId == null) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(null) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Folder, contentDescription = null)
                            Text(s.scansAllRootLabel, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                items(folders, key = { it.id }) { folder ->
                    val path = scanFolderBreadcrumbLabel(folder.id, folders) ?: folder.name
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedFolderId == folder.id) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(folder.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = folderAccentColor(folder.colorKey))
                            Text(path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
