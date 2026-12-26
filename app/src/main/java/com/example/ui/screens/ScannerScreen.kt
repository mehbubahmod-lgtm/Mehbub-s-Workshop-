package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.scan.ScanPageDraft
import com.example.data.scan.ScanPdfPipeline
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.HeroGlassPanel
import com.example.ui.components.InAppPdfViewerSheet
import com.example.ui.components.PremiumActionButton
import com.example.ui.components.PremiumSearchBar
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.ScanFolderCard
import com.example.ui.components.ScanFolderNameDialog
import com.example.ui.components.ScanMoveFolderDialog
import com.example.ui.components.ScanPdfCard
import com.example.ui.components.ScanRenameDialog
import com.example.ui.components.ScansBreadcrumbBar
import com.example.ui.components.WorkshopScreenHeader
import com.example.ui.components.glassBorder
import com.example.ui.components.heroInnerBorder
import com.example.ui.components.heroInnerTileColor
import com.example.ui.components.heroPrimaryInk
import com.example.ui.components.heroSecondaryInk
import com.example.ui.components.scanFolderBreadcrumbLabel
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.ScanFilterOption
import com.example.ui.state.WorkshopUiState
import com.example.ui.theme.LiquidGlassFrostedRim
import com.example.ui.theme.LiquidOnPrimary
import com.example.ui.theme.LiquidOnSurface
import com.example.ui.theme.LiquidPrimary
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald10
import com.example.ui.theme.MonoEmerald700
import com.example.ui.theme.MonoEmerald950
import com.example.ui.theme.ScanBeamGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun ScannerScreen(
    state: WorkshopUiState,
    onLoadBitmapFromUri: suspend (Uri) -> Bitmap?,
    onLoadBitmapFromPath: suspend (String) -> Bitmap?,
    onApplyFilter: (Bitmap, String) -> Bitmap,
    onAutoCropBitmap: (Bitmap) -> Bitmap,
    onRotateBitmap: (Bitmap) -> Bitmap,
    onDetectHeading: suspend (Bitmap) -> String?,
    onSaveMultiPagePdf: (
        pages: List<ScanPageDraft>,
        title: String,
        filterKey: String,
        autoCrop: Boolean,
        targetFolderId: Long?,
        detectedTitle: String,
        onDone: () -> Unit,
    ) -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onToggleTrash: (Boolean) -> Unit,
    onCreateFolder: (name: String, parentId: Long?) -> Unit,
    onRenameFolder: (ScanFolderEntity, String) -> Unit,
    onTrashFolder: (Long) -> Unit,
    onRestoreFolder: (Long) -> Unit,
    onDeleteFolderForever: (Long) -> Unit,
    onOpenPdfViewer: (ScanDocumentEntity) -> Unit,
    onClosePdfViewer: () -> Unit,
    onDownloadPdf: (ScanDocumentEntity) -> Unit,
    onSharePdf: (ScanDocumentEntity) -> Unit,
    onOpenExternalPdf: (ScanDocumentEntity) -> Unit,
    onRenameScan: (ScanDocumentEntity, String) -> Unit,
    onMoveScanToFolder: (ScanDocumentEntity, Long?) -> Unit,
    onTrashScan: (ScanDocumentEntity) -> Unit,
    onRestoreScan: (ScanDocumentEntity) -> Unit,
    onDeleteScanForever: (ScanDocumentEntity) -> Unit,
    onEmptyTrash: () -> Unit,
    onResolveConflictKeepLocal: (Long) -> Unit,
    onResolveConflictUseCloud: (Long) -> Unit,
    onForceResync: () -> Unit,
    onImportPdfUri: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val lang = LocalAppLanguage.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraAvailable by remember { mutableStateOf(true) }
    var torchOn by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var draftPages by remember { mutableStateOf<List<ScanPageDraft>>(emptyList()) }
    var inReviewMode by remember { mutableStateOf(false) }

    var createFolderParentId by remember { mutableStateOf<Pair<Boolean, Long?>?>(null) }
    var renameFolderTarget by remember { mutableStateOf<ScanFolderEntity?>(null) }
    var renameScanTarget by remember { mutableStateOf<ScanDocumentEntity?>(null) }
    var moveScanTarget by remember { mutableStateOf<ScanDocumentEntity?>(null) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportPdfUri(uri)
        }
    }

    val multiGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessing = true
                val loaded = uris.mapNotNull { uri ->
                    onLoadBitmapFromUri(uri)?.let { bmp ->
                        ScanPageDraft(id = UUID.randomUUID().toString(), bitmap = bmp)
                    }
                }
                if (loaded.isNotEmpty()) {
                    draftPages = draftPages + loaded
                    inReviewMode = true
                }
                isProcessing = false
            }
        }
    }

    if (inReviewMode && draftPages.isNotEmpty()) {
        ScanMultiPageReviewScreen(
            pages = draftPages,
            folders = state.scanFolders,
            initialFolderId = state.currentScanFolderId,
            onUpdatePages = { updated ->
                draftPages = updated
                if (updated.isEmpty()) inReviewMode = false
            },
            onAddPageFromCamera = { inReviewMode = false },
            onAddPagesFromGallery = {
                multiGalleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onApplyFilter = onApplyFilter,
            onAutoCropBitmap = onAutoCropBitmap,
            onRotateBitmap = onRotateBitmap,
            onDetectHeading = onDetectHeading,
            onCancel = {
                draftPages = emptyList()
                inReviewMode = false
            },
            onSavePdf = { pages, title, filterKey, autoCrop, folderId, detectedTitle ->
                onSaveMultiPagePdf(pages, title, filterKey, autoCrop, folderId, detectedTitle) {
                    draftPages = emptyList()
                    inReviewMode = false
                }
            },
            modifier = modifier,
        )
        return
    }

    BackHandler(enabled = state.showScansTrash || state.currentScanFolderId != null) {
        if (state.showScansTrash) {
            onToggleTrash(false)
        } else {
            val parent = state.scanFolders.firstOrNull { it.id == state.currentScanFolderId }?.parentId
            onOpenFolder(parent)
        }
    }

    val searching = state.scanQuery.isNotBlank()
    val visibleFolders = remember(state.scanFolders, state.trashedScanFolders, state.currentScanFolderId, state.showScansTrash, searching) {
        when {
            state.showScansTrash -> state.trashedScanFolders
            searching -> emptyList()
            else -> state.scanFolders.filter { it.parentId == state.currentScanFolderId }
        }
    }
    val visibleScans = remember(state.scans, state.trashedScans, state.currentScanFolderId, state.showScansTrash, state.scanQuery) {
        val q = state.scanQuery.trim()
        when {
            state.showScansTrash -> state.trashedScans.filter {
                q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.detectedTitle.contains(q, ignoreCase = true)
            }
            q.isNotEmpty() -> state.scans.filter {
                it.title.contains(q, ignoreCase = true) || it.detectedTitle.contains(q, ignoreCase = true)
            }
            else -> state.scans.filter { it.folderId == state.currentScanFolderId }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            WorkshopScreenHeader(
                title = s.scannerTitle,
                subtitle = s.scannerSubtitle,
                icon = Icons.Rounded.DocumentScanner,
                trailingContent = {
                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier.testTag("scanner_header_menu_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Scan Menu",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.uploadPdfFromDeviceCta) },
                                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    importPdfLauncher.launch(arrayOf("application/pdf"))
                                },
                                modifier = Modifier.testTag("scanner_menu_upload_pdf"),
                            )
                            DropdownMenuItem(
                                text = { Text(s.pickFromGalleryCta) },
                                leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    multiGalleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.scansNewFolderBtn) },
                                leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    createFolderParentId = true to state.currentScanFolderId
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.forceResyncBtn) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    onForceResync()
                                },
                            )
                        }
                    }
                },
            )
        }

        if (draftPages.isNotEmpty()) {
            item {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    highlighted = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { inReviewMode = true },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BN) {
                                "${draftPages.size.toBengali()}টি খসড়া পৃষ্ঠা প্রস্তুত — প্রিভিউ ও PDF সেভ করুন"
                            } else {
                                "${draftPages.size} draft pages ready — tap to review & save PDF"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { inReviewMode = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("scans_resume_draft_btn"),
                        ) {
                            Text(s.openLabel)
                        }
                    }
                }
            }
        }

        // CameraX frosted viewfinder card
        item {
            val primaryInk = heroPrimaryInk()
            val secondaryInk = heroSecondaryInk()

            HeroGlassPanel(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasCameraPermission && cameraAvailable) {
                        CameraScannerPreview(
                            torchEnabled = torchOn,
                            onCameraUnavailable = { cameraAvailable = false },
                            onImageCaptured = { file ->
                                scope.launch {
                                    isProcessing = true
                                    val bmp = onLoadBitmapFromPath(file.absolutePath)
                                    runCatching { file.delete() }
                                    if (bmp != null) {
                                        draftPages = draftPages + ScanPageDraft(id = UUID.randomUUID().toString(), bitmap = bmp)
                                        inReviewMode = true
                                    }
                                    isProcessing = false
                                }
                            },
                            onToggleTorch = { torchOn = !torchOn },
                            onPickGallery = {
                                multiGalleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(heroInnerTileColor()),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.DocumentScanner,
                                    contentDescription = null,
                                    tint = primaryInk,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (!cameraAvailable) s.cameraUnavailable else s.cameraPermissionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = primaryInk,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = s.cameraFallbackHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryInk,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!hasCameraPermission) {
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("scanner_request_camera_btn"),
                                    ) {
                                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(s.enableCamera)
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        multiGalleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("scanner_gallery_fallback_btn"),
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.galleryLabel)
                                }
                            }
                        }
                    }

                    if (isProcessing) {
                        val isLiquidNow = LocalIsLiquidTheme.current
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (isLiquidNow) LiquidOnSurface.copy(alpha = 0.56f) else MonoEmerald950.copy(alpha = 0.72f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = if (isLiquidNow) LiquidGlassFrostedRim else ScanBeamGlow,
                            )
                        }
                    }
                }
            }
        }

        // Gallery scan & Device PDF upload actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumActionButton(
                    label = s.pickFromGalleryCta,
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = {
                        multiGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    testTag = "scanner_pick_image_button",
                    modifier = Modifier.fillMaxWidth(),
                )
                PremiumActionButton(
                    label = s.uploadPdfFromDeviceCta,
                    icon = Icons.Rounded.UploadFile,
                    onClick = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                    testTag = "scanner_upload_pdf_button",
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Sync queue & conflict status bar with Force Re-sync
        item {
            GlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val summary = if (lang == AppLanguage.BN) {
                            "PDF সিঙ্কড: ${state.syncedScansCount.toBengali()} • পেন্ডিং: ${state.pendingScansCount.toBengali()}"
                        } else {
                            "Synced PDFs: ${state.syncedScansCount} • Pending: ${state.pendingScansCount}"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (state.conflictCount > 0) {
                            Text(
                                text = "${s.syncStatusConflict}: ${state.conflictCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onForceResync,
                        enabled = !state.isSyncing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("scans_force_resync_btn"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.forceResyncBtn, maxLines = 1)
                    }
                }
            }
        }

        // Search Scans PDFs
        item {
            PremiumSearchBar(
                query = state.scanQuery,
                onQueryChange = onQueryChange,
                placeholder = if (lang == AppLanguage.BN) "PDF খুঁজুন…" else "Search scanned PDFs…",
                testTag = "scans_search_input",
            )
        }

        // Breadcrumb bar + New Folder + Trash toggle
        item {
            val trashCount = state.trashedScans.size + state.trashedScanFolders.size
            ScansBreadcrumbBar(
                currentFolderId = state.currentScanFolderId,
                folders = state.scanFolders,
                showTrash = state.showScansTrash,
                trashCount = trashCount,
                onSelectFolder = onOpenFolder,
                onToggleTrash = onToggleTrash,
                onNewFolder = { createFolderParentId = true to state.currentScanFolderId },
                onEmptyTrash = { showEmptyTrashDialog = true },
            )
        }

        if (visibleFolders.isNotEmpty()) {
            item {
                PremiumSectionHeader(title = s.foldersLabel)
            }
            items(visibleFolders, key = { "sf_${it.id}" }) { folder ->
                val subCount = state.scanFolders.count { it.parentId == folder.id }
                val pdfCount = state.scans.count { it.folderId == folder.id }
                ScanFolderCard(
                    folder = folder,
                    subfolderCount = subCount,
                    pdfCount = pdfCount,
                    inTrash = state.showScansTrash,
                    onOpen = { onOpenFolder(folder.id) },
                    onCreateSubfolder = { createFolderParentId = true to folder.id },
                    onRename = { renameFolderTarget = folder },
                    onTrash = { onTrashFolder(folder.id) },
                    onRestore = { onRestoreFolder(folder.id) },
                    onDeleteForever = { onDeleteFolderForever(folder.id) },
                )
            }
        }

        item {
            val countStr = if (lang == AppLanguage.BN) visibleScans.size.toBengali() else visibleScans.size.toString()
            PremiumSectionHeader(title = s.recentScansTitle, badgeText = countStr)
        }

        if (visibleScans.isEmpty() && visibleFolders.isEmpty()) {
            item {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassIconContainer(
                            icon = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            size = 42.dp,
                            iconSize = 20.dp,
                        )
                        Text(
                            text = if (state.showScansTrash) {
                                if (lang == AppLanguage.BN) "স্ক্যান ট্র্যাশ খালি আছে।" else "Scans trash is empty."
                            } else {
                                s.noScansYet
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(visibleScans, key = { "scan_${it.id}" }) { scan ->
                val folderLabel = if (searching) scanFolderBreadcrumbLabel(scan.folderId, state.scanFolders) else null
                ScanPdfCard(
                    scan = scan,
                    folderLabel = folderLabel,
                    inTrash = state.showScansTrash,
                    onOpenViewer = { onOpenPdfViewer(scan) },
                    onDownload = { onDownloadPdf(scan) },
                    onShare = { onSharePdf(scan) },
                    onOpenExternal = { onOpenExternalPdf(scan) },
                    onRename = { renameScanTarget = scan },
                    onMove = { moveScanTarget = scan },
                    onResolveKeepLocal = { onResolveConflictKeepLocal(scan.id) },
                    onResolveUseCloud = { onResolveConflictUseCloud(scan.id) },
                    onTrash = { onTrashScan(scan) },
                    onRestore = { onRestoreScan(scan) },
                    onDeleteForever = { onDeleteScanForever(scan) },
                )
            }
        }
    }

    createFolderParentId?.let { (_, parentId) ->
        ScanFolderNameDialog(
            title = if (lang == AppLanguage.BN) "নতুন স্ক্যান ফোল্ডার" else "New Scan Folder",
            confirmLabel = if (lang == AppLanguage.BN) "তৈরি করুন" else "Create",
            onDismiss = { createFolderParentId = null },
            onConfirm = { name ->
                onCreateFolder(name, parentId)
                createFolderParentId = null
            },
        )
    }

    renameFolderTarget?.let { folder ->
        ScanFolderNameDialog(
            title = if (lang == AppLanguage.BN) "ফোল্ডারের নাম বদলান" else "Rename folder",
            initialName = folder.name,
            confirmLabel = if (lang == AppLanguage.BN) "সংরক্ষণ" else "Save",
            onDismiss = { renameFolderTarget = null },
            onConfirm = { newName ->
                onRenameFolder(folder, newName)
                renameFolderTarget = null
            },
        )
    }

    renameScanTarget?.let { scan ->
        ScanRenameDialog(
            initialTitle = scan.title,
            onDismiss = { renameScanTarget = null },
            onConfirm = { newName ->
                onRenameScan(scan, newName)
                renameScanTarget = null
            },
        )
    }

    moveScanTarget?.let { scan ->
        ScanMoveFolderDialog(
            folders = state.scanFolders,
            selectedFolderId = scan.folderId,
            onDismiss = { moveScanTarget = null },
            onSelect = { folderId ->
                onMoveScanToFolder(scan, folderId)
                moveScanTarget = null
            },
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text(if (lang == AppLanguage.BN) "স্ক্যান ট্র্যাশ খালি করবেন?" else "Empty Scans trash?") },
            text = {
                Text(
                    if (lang == AppLanguage.BN) {
                        "ট্র্যাশের সব স্ক্যান PDF ও ফোল্ডার স্থায়ীভাবে মুছে যাবে।"
                    } else {
                        "All trashed scan PDFs and scan folders will be permanently deleted."
                    }
                )
            },
            confirmButton = {
                Button(onClick = { showEmptyTrashDialog = false; onEmptyTrash() }) {
                    Text(if (lang == AppLanguage.BN) "মুছুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) {
                    Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel")
                }
            },
        )
    }

    state.previewScanPdf?.let { pdfScan ->
        InAppPdfViewerSheet(
            scan = pdfScan,
            onDismiss = onClosePdfViewer,
            onOpenExternal = { onOpenExternalPdf(pdfScan) },
            onDownload = { onDownloadPdf(pdfScan) },
            onShare = { onSharePdf(pdfScan) },
            onResolveKeepLocal = { onResolveConflictKeepLocal(pdfScan.id) },
            onResolveUseCloud = { onResolveConflictUseCloud(pdfScan.id) },
        )
    }
}

@Composable
private fun CameraScannerPreview(
    torchEnabled: Boolean,
    onCameraUnavailable: () -> Unit,
    onImageCaptured: (File) -> Unit,
    onToggleTorch: () -> Unit,
    onPickGallery: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        var provider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider?.unbindAll()
                val camera = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                )
                camera?.cameraControl?.enableTorch(torchEnabled)
            } catch (e: Exception) {
                Log.w("Scanner", "Camera unavailable: ${e.message}")
                onCameraUnavailable()
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    val isLiquid = LocalIsLiquidTheme.current
    val beamColor = if (isLiquid) LiquidGlassFrostedRim else ScanBeamGlow
    val scrimColor = if (isLiquid) LiquidOnSurface.copy(alpha = 0.62f) else MonoEmerald950.copy(alpha = 0.72f)
    val controlInk = if (isLiquid) LiquidOnPrimary else MonoEmerald10
    val shutterIconTint = if (isLiquid) LiquidPrimary else MonoEmerald700

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * 0.12f
            val padY = size.height * 0.12f
            val cornerLen = 34.dp.toPx()
            val strokeW = 3.dp.toPx()
            val right = size.width - padX
            val bottom = size.height - padY

            drawLine(beamColor, Offset(padX, padY), Offset(padX + cornerLen, padY), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(padX, padY), Offset(padX, padY + cornerLen), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(right, padY), Offset(right - cornerLen, padY), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(right, padY), Offset(right, padY + cornerLen), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(padX, bottom), Offset(padX + cornerLen, bottom), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(padX, bottom), Offset(padX, bottom - cornerLen), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(right, bottom), Offset(right - cornerLen, bottom), strokeW, StrokeCap.Round)
            drawLine(beamColor, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeW, StrokeCap.Round)
        }

        Surface(
            color = scrimColor,
            border = heroInnerBorder(subtle = true),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onPickGallery,
                    modifier = Modifier.testTag("camera_gallery_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Gallery", tint = controlInk)
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(controlInk)
                        .clickable {
                            val tempFile = File(context.cacheDir, "scan_tmp_${System.currentTimeMillis()}.jpg")
                            val options = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                            imageCapture.takePicture(
                                options,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        onImageCaptured(tempFile)
                                    }
                                    override fun onError(exception: ImageCaptureException) {
                                        Log.w("Scanner", "Capture failed: ${exception.message}")
                                    }
                                },
                            )
                        }
                        .testTag("camera_capture_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Camera, contentDescription = "Capture", tint = shutterIconTint, modifier = Modifier.size(28.dp))
                }
                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier.testTag("camera_torch_button"),
                ) {
                    Icon(
                        if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Flash",
                        tint = if (torchEnabled) beamColor else controlInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanMultiPageReviewScreen(
    pages: List<ScanPageDraft>,
    folders: List<ScanFolderEntity>,
    initialFolderId: Long?,
    onUpdatePages: (List<ScanPageDraft>) -> Unit,
    onAddPageFromCamera: () -> Unit,
    onAddPagesFromGallery: () -> Unit,
    onApplyFilter: (Bitmap, String) -> Bitmap,
    onAutoCropBitmap: (Bitmap) -> Bitmap,
    onRotateBitmap: (Bitmap) -> Bitmap,
    onDetectHeading: suspend (Bitmap) -> String?,
    onCancel: () -> Unit,
    onSavePdf: (
        pages: List<ScanPageDraft>,
        title: String,
        filterKey: String,
        autoCrop: Boolean,
        targetFolderId: Long?,
        detectedTitle: String,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    BackHandler { onCancel() }

    var selectedIndex by remember(pages.size) {
        mutableIntStateOf(0.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
    }
    var selectedFilter by remember { mutableStateOf(ScanFilterOption.ENHANCED) }
    var autoCrop by remember { mutableStateOf(true) }
    var titleEdited by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(ScanPdfPipeline.normalizePdfFileName("")) }
    var detectedHeading by remember { mutableStateOf("") }
    var targetFolderId by remember { mutableStateOf(initialFolderId) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf(pages.first().bitmap) }
    var isSaving by remember { mutableStateOf(false) }

    val firstPageId = pages.firstOrNull()?.id
    LaunchedEffect(firstPageId) {
        val firstBmp = pages.firstOrNull()?.bitmap ?: return@LaunchedEffect
        val heading = onDetectHeading(firstBmp).orEmpty()
        if (heading.isNotBlank()) {
            detectedHeading = heading
            if (!titleEdited) {
                title = ScanPdfPipeline.normalizePdfFileName(heading)
            }
        }
    }

    val currentPage = pages.getOrNull(selectedIndex) ?: pages.first()
    LaunchedEffect(currentPage.id, currentPage.rotationDegrees, selectedFilter, autoCrop) {
        previewBitmap = withContext(Dispatchers.Default) {
            val rotated = if (currentPage.rotationDegrees != 0) {
                onRotateBitmap(currentPage.bitmap)
            } else {
                currentPage.bitmap
            }
            val cropped = if (autoCrop) onAutoCropBitmap(rotated) else rotated
            onApplyFilter(cropped, selectedFilter.key)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel, modifier = Modifier.testTag("scan_review_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = if (lang == AppLanguage.BN) {
                        "PDF প্রিভিউ (${pages.size.toBengali()})"
                    } else {
                        "PDF Preview (${pages.size})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row {
                IconButton(
                    onClick = {
                        val updated = pages.mapIndexed { idx, item ->
                            if (idx == selectedIndex) {
                                item.copy(bitmap = onRotateBitmap(item.bitmap))
                            } else item
                        }
                        onUpdatePages(updated)
                    },
                    modifier = Modifier.testTag("scan_rotate_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate page")
                }
                IconButton(
                    onClick = {
                        val remaining = pages.filterIndexed { idx, _ -> idx != selectedIndex }
                        selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                        onUpdatePages(remaining)
                    },
                    modifier = Modifier.testTag("scan_delete_page_button"),
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove page")
                }
            }
        }

        // Main preview canvas
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = glassBorder(),
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp),
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Scan page preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
            )
        }

        // Page reorder strip + add page buttons
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(pages, key = { _, page -> page.id }) { idx, page ->
                val isSelected = idx == selectedIndex
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 62.dp, height = 78.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { selectedIndex = idx }
                            .testTag("scan_page_thumb_$idx"),
                    ) {
                        Image(
                            bitmap = page.bitmap.asImageBitmap(),
                            contentDescription = "Page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val mutable = pages.toMutableList()
                                    val moved = mutable.removeAt(idx)
                                    mutable.add(idx - 1, moved)
                                    selectedIndex = idx - 1
                                    onUpdatePages(mutable)
                                }
                            },
                            enabled = idx > 0,
                        ) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Move page left", modifier = Modifier.size(16.dp))
                        }
                        Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = {
                                if (idx < pages.lastIndex) {
                                    val mutable = pages.toMutableList()
                                    val moved = mutable.removeAt(idx)
                                    mutable.add(idx + 1, moved)
                                    selectedIndex = idx + 1
                                    onUpdatePages(mutable)
                                }
                            },
                            enabled = idx < pages.lastIndex,
                        ) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Move page right", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onAddPageFromCamera,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("scan_add_camera_page_btn"),
            ) {
                Icon(Icons.Rounded.Camera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.scansAddPagesBtn, maxLines = 1)
            }
            OutlinedButton(
                onClick = onAddPagesFromGallery,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("scan_add_gallery_page_btn"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.galleryLabel, maxLines = 1)
            }
        }

        // Document / Color filter chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ScanFilterOption.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(14.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("scan_filter_${filter.key}"),
                )
            }
        }

        // Auto-crop toggle
        GlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(s.scansAutoCropLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(s.scansAutoCropDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = autoCrop,
                    onCheckedChange = { autoCrop = it },
                    modifier = Modifier.testTag("scan_autocrop_switch"),
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = {
                titleEdited = true
                title = it
            },
            label = { Text("PDF file name") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scan_title_input"),
        )

        // Independent Scan folder picker
        val folderName = scanFolderBreadcrumbLabel(targetFolderId, folders) ?: s.scansAllRootLabel
        OutlinedButton(
            onClick = { showFolderPicker = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("scan_choose_folder_btn"),
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("${s.foldersLabel}: $folderName", maxLines = 1)
        }

        Button(
            onClick = {
                if (!isSaving) {
                    isSaving = true
                    onSavePdf(pages, title, selectedFilter.key, autoCrop, targetFolderId, detectedHeading)
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("scan_save_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(s.scansSavePdfBtn)
        }
        Spacer(modifier = Modifier.height(60.dp))
    }

    if (showFolderPicker) {
        ScanMoveFolderDialog(
            folders = folders,
            selectedFolderId = targetFolderId,
            onDismiss = { showFolderPicker = false },
            onSelect = { chosen ->
                targetFolderId = chosen
                showFolderPicker = false
            },
        )
    }
}
