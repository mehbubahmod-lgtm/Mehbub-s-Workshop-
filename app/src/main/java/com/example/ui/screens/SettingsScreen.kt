package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.util.DisplayRefreshRateHelper
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.PremiumActionButton
import com.example.ui.components.StorageBreakdownBar
import com.example.ui.components.StorageBreakdownWidget
import com.example.ui.components.WorkshopScreenHeader
import com.example.ui.components.formatRelativeDate
import com.example.ui.components.formatSizeBengali
import com.example.ui.components.frostedTopRim
import com.example.ui.components.glassBorder
import com.example.ui.components.isDarkAppearance
import com.example.ui.components.softNeumorphicShadow
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.ThemeMode
import com.example.ui.state.WorkshopUiState
import com.example.ui.theme.DarkGlassFrostedRim
import com.example.ui.theme.LightGlassFrostedRim
import com.example.ui.theme.LiquidGlassFrostedRim
import com.example.ui.theme.LocalIsLiquidTheme

@Composable
fun SettingsScreen(
    state: WorkshopUiState,
    onBack: () -> Unit = {},
    onUpdateName: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onExportBackup: () -> Unit,
    onGoogleSignInAndSync: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleMp3WifiOnly: (Boolean) -> Unit = {},
    onForceResync: () -> Unit = {},
    onResumeMp3OverMobileData: () -> Unit = {},
    onSignOutGoogle: () -> Unit,
    onRefreshQuota: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val s = appStrings()
    val lang = LocalAppLanguage.current
    var nameInput by remember(state.displayName) { mutableStateOf(state.displayName) }
    val isSignedIn = !state.googleAccountEmail.isNullOrBlank()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                WorkshopScreenHeader(
                    title = s.settingsTitle,
                    subtitle = s.settingsSubtitle,
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Brand identity frosted glass header
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = glassBorder(highlighted = true),
                        modifier = Modifier.size(56.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_kormoshala_logo),
                            contentDescription = s.appTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = s.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isSignedIn) {
                                state.googleAccountEmail.orEmpty()
                            } else {
                                "${s.userPrefix} ${state.displayName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Google Sign-In & Google Drive Auto-Sync glass card
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                containerColor = if (isSignedIn) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    null
                },
                highlighted = isSignedIn,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        GlassIconContainer(
                            icon = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            size = 44.dp,
                            iconSize = 22.dp,
                            inverted = isSignedIn,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isSignedIn) s.driveSyncConnected else s.signInToGoogleTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isSignedIn) {
                                    val lastText = state.lastSyncAt?.let { formatRelativeDate(it, lang) } ?: "—"
                                    val syncedN = if (lang == AppLanguage.BN) state.syncedNotesCount.toBengali() else state.syncedNotesCount.toString()
                                    val totalN = if (lang == AppLanguage.BN) state.notes.size.toBengali() else state.notes.size.toString()
                                    val totalFiles = state.driveItems.size
                                    val syncedF = if (lang == AppLanguage.BN) state.syncedFilesCount.toBengali() else state.syncedFilesCount.toString()
                                    val totalF = if (lang == AppLanguage.BN) totalFiles.toBengali() else totalFiles.toString()
                                    val syncedS = if (lang == AppLanguage.BN) state.syncedScansCount.toBengali() else state.syncedScansCount.toString()
                                    val totalS = if (lang == AppLanguage.BN) state.scans.size.toBengali() else state.scans.size.toString()
                                    val baseLine = "${s.totalNotesStat}: $syncedN/$totalN • ${s.driveFilesStat}: $syncedF/$totalF • ${s.scansStat}: $syncedS/$totalS • $lastText"
                                    if (state.conflictCount > 0) "$baseLine • ${s.syncStatusConflict}: ${state.conflictCount}" else baseLine
                                } else {
                                    s.signInToGoogleDesc
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (state.isRestoring || (!state.restoreStageLabel.isNullOrBlank() && state.isSyncing)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = glassBorder(highlighted = true),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_restore_progress_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = state.restoreStageLabel ?: s.restoringProgressTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.restoreTotalCount > 0) {
                                        Text(
                                            text = "${state.restoreCompletedCount}/${state.restoreTotalCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!state.restoreCurrentFileName.isNullOrBlank()) {
                                    Text(
                                        text = state.restoreCurrentFileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                val progressFraction = when {
                                    state.restoreTotalCount > 0 -> {
                                        val base = state.restoreCompletedCount.toFloat() / state.restoreTotalCount.toFloat()
                                        val step = (state.restoreCurrentProgress ?: 0f) / state.restoreTotalCount.toFloat()
                                        (base + step).coerceIn(0f, 1f)
                                    }
                                    else -> null
                                }
                                if (progressFraction != null) {
                                    LinearProgressIndicator(
                                        progress = { progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                }
                            }
                        }
                    }

                    if (state.pendingSyncCount > 0) {
                        val queueCountStr = if (lang == AppLanguage.BN) {
                            state.pendingSyncCount.toBengali()
                        } else {
                            state.pendingSyncCount.toString()
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = glassBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_pending_queue_banner"),
                        ) {
                            Text(
                                text = "${s.queuedOfflineLabel}: $queueCountStr",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    if (!state.syncError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = glassBorder(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.syncError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (!isSignedIn) {
                        Button(
                            onClick = onGoogleSignInAndSync,
                            enabled = !state.isSyncing,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_google_signin_button"),
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.signInWithGoogleBtn)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.autoSyncToggleLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Switch(
                                checked = state.autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync,
                                modifier = Modifier.testTag("settings_auto_sync_switch"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = s.mp3WifiOnlyLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = s.mp3WifiOnlyDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.mp3WifiOnly,
                                onCheckedChange = onToggleMp3WifiOnly,
                                modifier = Modifier.testTag("settings_mp3_wifi_only_switch"),
                            )
                        }
                        if (state.deferredMp3Count > 0) {
                            OutlinedButton(
                                onClick = onResumeMp3OverMobileData,
                                enabled = !state.isSyncing,
                                shape = RoundedCornerShape(16.dp),
                                border = glassBorder(highlighted = true),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_resume_mp3_btn"),
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${s.resumeMp3MobileBtn} (${state.deferredMp3Count})", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !state.isSyncing,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sync_now_button"),
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.syncNowBtn, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onSignOutGoogle,
                                shape = RoundedCornerShape(16.dp),
                                border = glassBorder(),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_signout_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = s.signOutBtn,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.signOutBtn, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onForceResync,
                            enabled = !state.isSyncing,
                            shape = RoundedCornerShape(16.dp),
                            border = glassBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_force_resync_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.forceResyncBtn, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Language selector glass card
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassIconContainer(
                            icon = Icons.Rounded.Translate,
                            contentDescription = null,
                            size = 36.dp,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = s.languageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLanguage.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AppLanguage.entries.size,
                                ),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                onClick = { onSelectLanguage(option) },
                                selected = state.appLanguage == option,
                                modifier = Modifier.testTag("settings_lang_${option.code}"),
                            ) {
                                Text(option.nativeLabel, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Theme mode selector glass card (Light & Dark)
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = s.themeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.chunked(2).forEach { rowModes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowModes.forEach { mode ->
                                    val icon = when (mode) {
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    }
                                    FilterChip(
                                        selected = state.themeMode == mode,
                                        onClick = { onSelectTheme(mode) },
                                        leadingIcon = {
                                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        label = {
                                            Text(s.themeLabel(mode), maxLines = 1)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_theme_${mode.key.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Display & 120Hz dynamic refresh rate card
        item {
            val context = LocalContext.current
            val refreshInfo = remember(context) {
                DisplayRefreshRateHelper.getDisplayRefreshRateInfo(context)
            }
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                highlighted = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_display_refresh_rate_card"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            GlassIconContainer(
                                icon = Icons.Rounded.Speed,
                                contentDescription = null,
                                size = 36.dp,
                                iconSize = 20.dp,
                                inverted = true,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (lang == AppLanguage.BN) "ডিসপ্লে রিফ্রেশ রেট" else "Display Refresh Rate",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (lang == AppLanguage.BN) "১২০ Hz স্বয়ংক্রিয় মসৃণ অ্যানিমেশন" else "Smooth animations up to 120 Hz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            border = glassBorder(highlighted = true),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (lang == AppLanguage.BN) "১২০ Hz সক্রিয়" else "120 Hz Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = glassBorder(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (lang == AppLanguage.BN) "বর্তমান গতি" else "Current VSYNC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${refreshInfo.currentRefreshRate.toInt()} Hz",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (lang == AppLanguage.BN) "পদ্ধতি" else "Mode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (lang == AppLanguage.BN) "অ্যাডাপ্টিভ (ARR)" else "Adaptive (ARR)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (lang == AppLanguage.BN) "সর্বোচ্চ সমর্থন" else "Max Supported",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${refreshInfo.maxSupportedRefreshRate.toInt().coerceAtLeast(60)} Hz",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Text(
                        text = if (lang == AppLanguage.BN) {
                            "স্ক্রোলিং এবং অ্যানিমেশনের সময় সিস্টেম স্বয়ংক্রিয়ভাবে রিফ্রেশ রেট ১২০ Hz পর্যন্ত বৃদ্ধি করে মসৃণ অভিজ্ঞতা প্রদান করে, এবং অলস অবস্থায় ব্যাটারি বাঁচাতে গতি কমিয়ে আনে।"
                        } else {
                            "The app automatically adjusts display refresh rate up to 120 Hz during touch gestures and scrolling for buttery smooth visuals, conserving battery when idle."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Profile name card
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = s.profileNameTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            placeholder = { Text(s.namePlaceholder) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_name_input"),
                        )
                        Button(
                            onClick = { onUpdateName(nameInput) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("settings_name_save"),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Save")
                        }
                    }
                }
            }
        }

        // Storage Usage & Breakdown Widget
        item {
            StorageBreakdownWidget(
                state = state,
                language = lang,
                onOpenMiniApp = {},
                onRefreshQuota = onRefreshQuota,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Storage & Backup card with Google Drive remaining storage quota
        item {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.storageAndBackupTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${s.usedOnDevicePrefix} ${formatSizeBengali(state.totalStorageBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // Google Drive Remaining Storage Quota frosted panel
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = glassBorder(highlighted = isSignedIn),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_drive_quota_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    GlassIconContainer(
                                        icon = Icons.Rounded.CloudQueue,
                                        contentDescription = null,
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                    )
                                    Text(
                                        text = s.googleDriveStorageTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (isSignedIn) {
                                    IconButton(
                                        onClick = onRefreshQuota,
                                        enabled = !state.isLoadingQuota,
                                        modifier = Modifier.testTag("settings_refresh_quota_btn"),
                                    ) {
                                        if (state.isLoadingQuota) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.Refresh,
                                                contentDescription = "Refresh",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            val quota = state.driveQuota
                            when {
                                !isSignedIn -> {
                                    Text(
                                        text = s.signInForQuotaHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                state.isLoadingQuota && quota == null -> {
                                    Text(
                                        text = s.loadingQuota,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                quota != null -> {
                                    val remainingText = quota.remainingBytes?.let { formatSizeBengali(it) } ?: s.unlimitedLabel
                                    val totalText = quota.limitBytes?.let { formatSizeBengali(it) } ?: s.unlimitedLabel
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Column {
                                            Text(
                                                text = s.remainingLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = remainingText,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = "${s.usedLabel} ${formatSizeBengali(quota.usageBytes)} / $totalText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (quota.limitBytes != null && quota.limitBytes > 0L) {
                                        LinearProgressIndicator(
                                            progress = { quota.usedFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                    }
                                }
                                !state.quotaError.isNullOrBlank() -> {
                                    Text(
                                        text = state.quotaError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = s.refreshToViewQuota,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    StorageBreakdownBar(
                        notesBytes = state.notesStorageBytes,
                        driveBytes = state.driveStorageBytes,
                        scanBytes = state.scanStorageBytes,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val nCount = if (lang == AppLanguage.BN) state.notes.size.toBengali() else state.notes.size.toString()
                        val dCount = if (lang == AppLanguage.BN) state.driveItems.size.toBengali() else state.driveItems.size.toString()
                        val sCount = if (lang == AppLanguage.BN) state.scans.size.toBengali() else state.scans.size.toString()
                        SettingsStatPill(s.totalNotesStat, nCount, modifier = Modifier.weight(1f))
                        SettingsStatPill(s.driveFilesStat, dCount, modifier = Modifier.weight(1f))
                        SettingsStatPill(s.scansStat, sCount, modifier = Modifier.weight(1f))
                    }
                    PremiumActionButton(
                        label = s.exportBackupBtn,
                        icon = Icons.Outlined.Download,
                        onClick = onExportBackup,
                        testTag = "settings_export_backup_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Copyright Footer Widget
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "MD MEHBUB HOSSIN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Contact: mehbub.ahmod@gmail.com",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("settings_copyright_footer"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val rimColor = when {
        isLiquid -> LiquidGlassFrostedRim.copy(alpha = 0.34f)
        isDark -> DarkGlassFrostedRim.copy(alpha = 0.28f)
        else -> LightGlassFrostedRim.copy(alpha = 0.90f)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = glassBorder(),
        modifier = modifier
            .softNeumorphicShadow(
                cornerRadius = 18.dp,
                depth = 2.5.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .frostedTopRim(cornerInset = 12.dp, color = rimColor, strokeWidth = 0.9.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
