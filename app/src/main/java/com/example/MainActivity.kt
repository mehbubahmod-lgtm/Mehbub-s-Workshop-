package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.PreferencesManager
import com.example.data.local.WorkshopDatabase
import com.example.data.repository.WorkshopRepository
import com.example.data.sync.DriveAuthOutcome
import com.example.data.sync.GoogleSignInOutcome
import com.example.ui.components.NavGradientIcon
import com.example.ui.components.ProfileSyncSheet
import com.example.ui.components.frostedTopRim
import com.example.ui.components.glassBorder
import com.example.ui.components.isDarkAppearance
import com.example.ui.components.pressSpringFeedback
import com.example.ui.components.softNeumorphicShadow
import com.example.ui.theme.DarkGlassFrostedRim
import com.example.ui.theme.LightGlassFrostedRim
import com.example.ui.theme.LiquidGlassFrostedRim
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DownloaderScreen
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.MediaScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.ThemeMode
import com.example.ui.state.WorkshopViewModel
import com.example.ui.theme.IridescentGlassBackdrop
import com.example.ui.theme.IridescentIcePill
import com.example.ui.theme.KormoshalaTheme
import com.example.ui.theme.LiquidAuroraBackdrop
import com.example.ui.theme.LiquidNavSurface
import com.example.ui.util.DisplayRefreshRateHelper
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DisplayRefreshRateHelper.applyDynamicHighRefreshRate(this)

        val db = WorkshopDatabase.getInstance(applicationContext)
        val prefs = PreferencesManager(applicationContext)
        val repository = WorkshopRepository(applicationContext, db, prefs)

        setContent {
            val vm: WorkshopViewModel = viewModel(
                factory = WorkshopViewModel.Factory(repository)
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val context = LocalContext.current

            val driveAuthLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                    runCatching {
                        val authResult = Identity.getAuthorizationClient(this@MainActivity)
                            .getAuthorizationResultFromIntent(result.data!!)
                        val token = authResult.accessToken
                        if (!token.isNullOrBlank()) {
                            vm.onDriveAccessTokenReady(token, triggerSync = true)
                        } else {
                            vm.setSyncError("Google Drive অ্যাক্সেস টোকেন পাওয়া যায়নি।")
                        }
                    }.onFailure { err ->
                        vm.setSyncError(err.localizedMessage ?: "ড্রাইভ অনুমোদন ব্যর্থ হয়েছে।")
                    }
                } else {
                    vm.setSyncError("Google Drive অনুমতি বাতিল করা হয়েছে।")
                }
            }

            fun requestDriveTokenAndSync() {
                scope.launch {
                    when (val outcome = vm.getDriveSyncManager().requestDriveAuthorization(context)) {
                        is DriveAuthOutcome.Authorized -> {
                            vm.onDriveAccessTokenReady(outcome.accessToken, triggerSync = true)
                        }
                        is DriveAuthOutcome.NeedsResolution -> {
                            val pending = outcome.result.pendingIntent
                            if (pending != null) {
                                driveAuthLauncher.launch(IntentSenderRequest.Builder(pending).build())
                            } else {
                                vm.setSyncError("ড্রাইভ অনুমতির পর্দা খোলা যায়নি।")
                            }
                        }
                        is DriveAuthOutcome.Failed -> {
                            vm.setSyncError(outcome.message)
                        }
                    }
                }
            }

            fun startGoogleSignInAndDriveSync() {
                scope.launch {
                    when (val res = vm.getDriveSyncManager().signInWithGoogle(context)) {
                        is GoogleSignInOutcome.Success -> {
                            vm.onGoogleSignedIn(res.email, res.displayName)
                            requestDriveTokenAndSync()
                        }
                        GoogleSignInOutcome.Cancelled -> {
                            vm.setSyncError(null)
                        }
                        is GoogleSignInOutcome.Failed -> {
                            vm.setSyncError(res.message)
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                vm.messages.collect { message ->
                    snackbarHostState.showSnackbar(message)
                }
            }

            LaunchedEffect(Unit) {
                vm.requestAutoSyncEvent.collect {
                    requestDriveTokenAndSync()
                }
            }

            val isLiquid = false

            val quickImportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    vm.selectTab(AppDestination.DRIVE)
                    vm.importFileToDrive(uri)
                }
            }

            KormoshalaTheme(themeMode = state.themeMode, appLanguage = state.appLanguage) {
                val strings = com.example.ui.i18n.appStrings()
                val isDarkTheme = state.themeMode == ThemeMode.DARK
                val hostView = LocalView.current
                LaunchedEffect(isDarkTheme) {
                    val controller = WindowCompat.getInsetsController(window, hostView)
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    IridescentGlassBackdrop(isDark = isDarkTheme)
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useRail && state.editingNote == null) {
                                    val isDarkNow = isDarkAppearance()
                                    val barBg = if (isDarkNow) Color(0xFF0E1729) else Color.White
                                    val topDividerColor = if (isDarkNow) {
                                        Color.White.copy(alpha = 0.08f)
                                    } else {
                                        Color(0xFFE5EAF2)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(barBg)
                                            .navigationBarsPadding(),
                                    ) {
                                        HorizontalDivider(thickness = 1.dp, color = topDividerColor)
                                        val tabs = AppDestination.entries.filter { it != AppDestination.SETTINGS }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            tabs.forEach { dest ->
                                                val selected = state.activeTab == dest
                                                val label = strings.navLabel(dest)
                                                val itemInteraction = remember { MutableInteractionSource() }
                                                val labelColor by animateColorAsState(
                                                    targetValue = if (isDarkNow) {
                                                        if (selected) Color.White else Color(0xFF94A3B8)
                                                    } else {
                                                        if (selected) Color(0xFF0F172A) else Color(0xFF64748B)
                                                    },
                                                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                                                    label = "nav_card_label_color",
                                                )
                                                val cardBg = if (isDarkNow) {
                                                    if (selected) Color(0xFF1E293B) else Color(0xFF131C2E)
                                                } else {
                                                    Color.White
                                                }
                                                val cardBorderColor = if (isDarkNow) {
                                                    if (selected) Color(0xFF475569) else Color(0xFF233046)
                                                } else {
                                                    if (selected) Color(0xFFB6C2D4) else Color(0xFFD6DEE9)
                                                }
                                                val iconScale by animateFloatAsState(
                                                    targetValue = if (selected) 1.07f else 1f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.65f,
                                                        stiffness = Spring.StiffnessMedium,
                                                    ),
                                                    label = "nav_card_icon_scale",
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = cardBg,
                                                    border = BorderStroke(
                                                        width = if (selected) 1.25.dp else 1.dp,
                                                        color = cardBorderColor,
                                                    ),
                                                    shadowElevation = if (selected) 1.5.dp else 0.dp,
                                                    tonalElevation = 0.dp,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 58.dp)
                                                        .pressSpringFeedback(
                                                            interactionSource = itemInteraction,
                                                            pressedScale = 0.94f,
                                                            enableTilt = false,
                                                        )
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable(
                                                            interactionSource = itemInteraction,
                                                            indication = androidx.compose.material3.ripple(),
                                                            onClick = { vm.selectTab(dest) },
                                                        )
                                                        .testTag(dest.testTag),
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 2.dp, vertical = 6.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                                                    ) {
                                                        NavGradientIcon(
                                                            destination = dest,
                                                            contentDescription = label,
                                                            modifier = Modifier.size((25f * iconScale).dp),
                                                        )
                                                        Text(
                                                            text = label,
                                                            fontSize = 9.5.sp,
                                                            lineHeight = 11.sp,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                            color = labelColor,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .consumeWindowInsets(innerPadding),
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = if (isLiquid) {
                                            LiquidNavSurface
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        modifier = Modifier.fillMaxHeight(),
                                    ) {
                                        AppDestination.entries.filter { it != AppDestination.SETTINGS }.forEach { dest ->
                                            val selected = state.activeTab == dest
                                            val label = strings.navLabel(dest)
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { vm.selectTab(dest) },
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                ),
                                                icon = {
                                                    Icon(
                                                        imageVector = destinationIcon(dest, selected),
                                                        contentDescription = label,
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = label,
                                                        fontSize = 9.sp,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                modifier = Modifier.testTag(dest.testTag),
                                            )
                                        }
                                    }
                                }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                AnimatedContent(
                                    targetState = state.activeTab,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                            slideInVertically(
                                                animationSpec = spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                                initialOffsetY = { it / 32 },
                                            )) togetherWith
                                            fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                                    },
                                    label = "main_tab_transition",
                                    modifier = if (state.editingNote != null) {
                                        Modifier.fillMaxSize()
                                    } else {
                                        Modifier
                                            .fillMaxSize()
                                            .widthIn(max = 760.dp)
                                    },
                                ) { destination ->
                                    when (destination) {
                                        AppDestination.DASHBOARD -> DashboardScreen(
                                            state = state,
                                            onOpenMiniApp = vm::selectTab,
                                            onNewNote = { vm.startNewNote(false) },
                                            onOpenProfile = { vm.selectTab(AppDestination.SETTINGS) },
                                            onQuickImportToDrive = {
                                                quickImportLauncher.launch(arrayOf("*/*"))
                                            },
                                            onAutoSenseWeather = vm::refreshWeatherFromDeviceLocation,
                                            onUpdateWeatherAtCoordinates = vm::refreshWeatherForCoordinates,
                                            onUpdateWorldClockCountries = vm::setWorldClockIds,
                                            onResumeMp3OverMobileData = vm::resumeMp3OverMobileData,
                                            onRefreshQuota = vm::refreshDriveQuotaOrRequestAuth,
                                            onEnablePrayerAutoLocation = vm::enablePrayerAutoLocation,
                                            onSelectPrayerManualLocation = vm::setPrayerManualLocation,
                                            onTogglePrayerMadhab = vm::setPrayerHanafiAsr,
                                            onSelectPrayerCalculationMethod = vm::setPrayerCalculationMethod,
                                        )

                                        AppDestination.NOTES -> NotesScreen(
                                            state = state,
                                            onQueryChange = vm::updateNoteQuery,
                                            onSelectSectionFilter = vm::setNotesSectionFilter,
                                            onToggleGridView = vm::toggleNotesViewMode,
                                            onNewNote = vm::startNewNote,
                                            onOpenNote = vm::openNoteForEdit,
                                            onCloseEditor = vm::closeNoteEditor,
                                            onImportNotePhotos = vm::importNotePhotoUris,
                                            onSaveNote = { id, title, content, category, colorKey, isPinned, linkedId, isChecklist, folderId, photoPaths, closeAfter, silent ->
                                                vm.saveNote(
                                                    id = id,
                                                    title = title,
                                                    content = content,
                                                    category = category,
                                                    colorKey = colorKey,
                                                    isPinned = isPinned,
                                                    linkedDriveItemId = linkedId,
                                                    isChecklist = isChecklist,
                                                    folderId = folderId,
                                                    photoPaths = photoPaths,
                                                    closeAfter = closeAfter,
                                                    silent = silent,
                                                )
                                            },
                                            onTogglePin = vm::togglePin,
                                            onToggleChecklistLine = vm::toggleChecklistLine,
                                            onMoveNoteToFolder = vm::moveNoteToFolder,
                                            onCopyNoteToFolder = vm::copyNoteToFolder,
                                            onTrashNote = vm::deleteNote,
                                            onRestoreNote = vm::restoreNote,
                                            onDeleteNoteForever = vm::permanentlyDeleteNote,
                                            onEmptyAllTrash = vm::emptyAllTrash,
                                            onCreateFolder = { name, parentId, colorKey ->
                                                vm.createFolderWithParent(name, parentId, colorKey)
                                            },
                                            onRenameFolder = vm::renameFolder,
                                            onUpdateFolderColor = vm::updateFolderColor,
                                            onTrashFolder = vm::deleteFolder,
                                            onRestoreFolder = vm::restoreFolder,
                                            onDeleteFolderForever = vm::permanentlyDeleteFolder,
                                            onSendToDrive = vm::sendNoteToDrive,
                                            onShareNote = vm::shareNote,
                                            onOpenLinkedDriveItem = { driveItemId ->
                                                state.driveItems.firstOrNull { it.id == driveItemId }?.let { item ->
                                                    vm.selectTab(AppDestination.DRIVE)
                                                    vm.openDrivePreview(item)
                                                }
                                            },
                                        )

                                        AppDestination.DRIVE -> DriveScreen(
                                            state = state,
                                            onOpenFolder = vm::openFolder,
                                            onNavigateUp = vm::navigateUpFolder,
                                            onCreateFolder = vm::createFolder,
                                            onDeleteFolder = vm::deleteFolder,
                                            onImportUri = vm::importFileToDrive,
                                            onDownloadItem = vm::downloadDriveItem,
                                            onDownloadFromCloud = { requestDriveTokenAndSync() },
                                            onOpenItemPreview = vm::openDrivePreview,
                                            onCloseItemPreview = vm::closeDrivePreview,
                                            onRenameItem = vm::renameDriveItem,
                                            onMoveItem = vm::moveDriveItem,
                                            onDeleteItem = vm::deleteDriveItem,
                                            onShareItem = vm::shareDriveItem,
                                        )

                                        AppDestination.SCANNER -> ScannerScreen(
                                            state = state,
                                            onLoadBitmapFromUri = vm::loadBitmapFromUri,
                                            onLoadBitmapFromPath = vm::loadBitmapFromPath,
                                            onApplyFilter = vm::previewFilter,
                                            onAutoCropBitmap = vm::autoCropBitmap,
                                            onRotateBitmap = vm::rotateBitmap,
                                            onDetectHeading = vm::detectScanHeading,
                                            onSaveMultiPagePdf = vm::saveMultiPageScanPdf,
                                            onQueryChange = vm::updateScanQuery,
                                            onOpenFolder = vm::openScanFolder,
                                            onToggleTrash = vm::setShowScansTrash,
                                            onCreateFolder = { name, parentId ->
                                                vm.createScanFolder(name, parentId)
                                            },
                                            onRenameFolder = vm::renameScanFolder,
                                            onTrashFolder = vm::trashScanFolder,
                                            onRestoreFolder = vm::restoreScanFolder,
                                            onDeleteFolderForever = vm::permanentlyDeleteScanFolder,
                                            onOpenPdfViewer = vm::openScanPdfPreview,
                                            onClosePdfViewer = vm::closeScanPdfPreview,
                                            onDownloadPdf = vm::downloadScanPdf,
                                            onSharePdf = vm::shareScanPdf,
                                            onOpenExternalPdf = vm::openScanPdfExternal,
                                            onRenameScan = vm::renameScan,
                                            onMoveScanToFolder = vm::moveScanToFolder,
                                            onTrashScan = vm::deleteScan,
                                            onRestoreScan = vm::restoreScan,
                                            onDeleteScanForever = vm::permanentlyDeleteScan,
                                            onEmptyTrash = vm::emptyScansTrash,
                                            onResolveConflictKeepLocal = vm::resolveScanConflictKeepLocal,
                                            onResolveConflictUseCloud = vm::resolveScanConflictUseCloud,
                                            onForceResync = vm::forceResync,
                                            onImportPdfUri = { uri -> vm.importPdfToScans(uri) },
                                        )

                                        AppDestination.MEDIA -> MediaScreen(
                                            state = state,
                                            onImportMediaUris = vm::importMediaUris,
                                            onAddWatchedFolder = vm::addWatchedMediaFolder,
                                            onToggleWatchedFolderAutoSave = vm::toggleWatchedFolderAutoSave,
                                            onRemoveWatchedFolder = vm::removeWatchedMediaFolder,
                                            onSyncWatchedFolders = vm::syncWatchedMediaFolders,
                                            onToggleStar = vm::toggleStar,
                                            onRenameItem = vm::renameDriveItem,
                                            onDeleteItem = vm::deleteMediaItem,
                                            onDeleteItems = vm::deleteMediaItems,
                                            onShareItem = vm::shareDriveItem,
                                            onOpenProfile = { vm.openProfileSheet(true) },
                                        )

                                        AppDestination.DOWNLOADER -> DownloaderScreen(
                                            state = state,
                                            onStartDownload = { url, name, folderId -> vm.startUrlDownload(url, name, folderId) },
                                            onCancelDownload = vm::cancelDownload,
                                            onClearError = vm::clearDownloadError,
                                            onMusicQueryChange = vm::updateMusicSearchQuery,
                                            onSearchMusic = vm::searchMusic,
                                            onClearMusicSearch = vm::clearMusicSearch,
                                            onSelectMusicFilter = vm::setMusicSearchFilter,
                                            onPlayMusicTrack = vm::playMusicTrack,
                                            onPlayDownloadedAudio = vm::playDownloadedAudio,
                                            onDownloadMusicTrack = { track, folderId -> vm.downloadMusicTrack(track, folderId) },
                                            onToggleStreamPlayPause = vm::toggleStreamPlayPause,
                                            onSeekStreamTo = vm::seekStreamTo,
                                            onStopStreaming = vm::stopStreaming,
                                            onOpenDownloadedItem = { item ->
                                                vm.selectTab(AppDestination.DRIVE)
                                                vm.openDrivePreview(item)
                                            },
                                            onToggleStar = vm::toggleStar,
                                            onShareItem = vm::shareDriveItem,
                                            onDeleteItem = vm::deleteDriveItem,
                                            onRenameItem = vm::renameDriveItem,
                                            onCopyItem = vm::copyDriveItem,
                                            onMoveItem = vm::moveDriveItem,
                                            onCreateFolder = { name, parentId, colorKey -> vm.createFolderWithParent(name, parentId, colorKey) },
                                            onRenameFolder = vm::renameFolder,
                                            onSetDownloadDestinationFolderId = vm::setDownloadDestinationFolderId,
                                            onOpenProfile = { vm.openProfileSheet(true) },
                                        )

                                        AppDestination.SETTINGS -> SettingsScreen(
                                            state = state,
                                            onBack = { vm.selectTab(AppDestination.DASHBOARD) },
                                            onUpdateName = vm::updateDisplayName,
                                            onSelectTheme = vm::setThemeMode,
                                            onSelectLanguage = vm::setAppLanguage,
                                            onExportBackup = vm::exportAndShareBackup,
                                            onGoogleSignInAndSync = { startGoogleSignInAndDriveSync() },
                                            onSyncNow = { requestDriveTokenAndSync() },
                                            onToggleAutoSync = vm::toggleAutoSync,
                                            onToggleMp3WifiOnly = vm::toggleMp3WifiOnly,
                                            onForceResync = vm::forceResync,
                                            onResumeMp3OverMobileData = vm::resumeMp3OverMobileData,
                                            onSignOutGoogle = vm::signOutGoogle,
                                            onRefreshQuota = vm::refreshDriveQuotaOrRequestAuth,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.showProfileSheet) {
                            ProfileSyncSheet(
                                state = state,
                                onDismiss = { vm.openProfileSheet(false) },
                                onUpdateName = vm::updateDisplayName,
                                onSelectTheme = vm::setThemeMode,
                                onExportBackup = vm::exportAndShareBackup,
                                onGoogleSignInAndSync = { startGoogleSignInAndDriveSync() },
                                onSyncNow = { requestDriveTokenAndSync() },
                                onToggleAutoSync = vm::toggleAutoSync,
                                onToggleMp3WifiOnly = vm::toggleMp3WifiOnly,
                                onForceResync = vm::forceResync,
                                onResumeMp3OverMobileData = vm::resumeMp3OverMobileData,
                                onSignOutGoogle = vm::signOutGoogle,
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DisplayRefreshRateHelper.applyDynamicHighRefreshRate(this)
    }
}

private fun destinationIcon(destination: AppDestination, selected: Boolean): ImageVector {
    return when (destination) {
        AppDestination.DASHBOARD -> Icons.Rounded.Dashboard
        AppDestination.NOTES -> Icons.Rounded.EditNote
        AppDestination.DRIVE -> Icons.Rounded.Cloud
        AppDestination.SCANNER -> Icons.Rounded.DocumentScanner
        AppDestination.MEDIA -> Icons.Rounded.PermMedia
        AppDestination.DOWNLOADER -> Icons.Rounded.Download
        AppDestination.SETTINGS -> Icons.Rounded.Settings
    }
}
