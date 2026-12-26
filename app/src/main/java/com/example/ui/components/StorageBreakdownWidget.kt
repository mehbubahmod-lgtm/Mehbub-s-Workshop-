package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SyncStatus
import com.example.ui.i18n.AppLanguage
import com.example.ui.state.AppDestination
import com.example.ui.state.WorkshopUiState
import com.example.ui.theme.LiquidOutline
import com.example.ui.theme.LiquidPrimary
import com.example.ui.theme.LiquidSecondary
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald300
import com.example.ui.theme.MonoEmerald400
import com.example.ui.theme.MonoEmerald500
import com.example.ui.theme.MonoEmerald600
import com.example.ui.theme.MonoEmerald700

private data class ModuleStorageStat(
    val id: String,
    val destination: AppDestination,
    val nameBn: String,
    val nameEn: String,
    val icon: ImageVector,
    val color: Color,
    val localBytes: Long,
    val driveSyncedBytes: Long,
    val totalCount: Int,
    val syncedCount: Int,
)

@Composable
fun StorageBreakdownWidget(
    state: WorkshopUiState,
    language: AppLanguage,
    onOpenMiniApp: (AppDestination) -> Unit,
    onRefreshQuota: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val isSignedIn = !state.googleAccountEmail.isNullOrBlank()

    val notesColor = when {
        isLiquid -> LiquidPrimary
        isDark -> MonoEmerald300
        else -> MonoEmerald700
    }
    val driveColor = when {
        isLiquid -> LiquidSecondary
        isDark -> MonoEmerald400
        else -> MonoEmerald500
    }
    val downloaderColor = when {
        isLiquid -> MaterialTheme.colorScheme.tertiary
        isDark -> MonoEmerald500
        else -> MonoEmerald600
    }
    val scannerColor = when {
        isLiquid -> LiquidOutline
        isDark -> MonoEmerald600
        else -> MonoEmerald400
    }

    val modules = remember(state.notes, state.driveItems, state.scans, isDark, isLiquid) {
        val noteExports = state.driveItems.filter { it.sourceApp == "notes" }
        val notesLocalBytes = state.notes.sumOf {
            (it.title.toByteArray().size + it.content.toByteArray().size).toLong()
        } + noteExports.sumOf { it.sizeBytes }
        val notesDriveBytes = state.notes
            .filter { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED }
            .sumOf { (it.title.toByteArray().size + it.content.toByteArray().size).toLong() } +
            noteExports
                .filter { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED }
                .sumOf { it.sizeBytes }

        val downloaderItems = state.driveItems.filter {
            it.sourceApp == "downloader" || ((it.fileType == "audio" || it.fileType == "video") && it.sourceApp != "drive" && it.sourceApp != "notes")
        }
        val downloaderLocalBytes = downloaderItems.sumOf { it.sizeBytes }
        val downloaderDriveBytes = downloaderItems
            .filter { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED }
            .sumOf { it.sizeBytes }

        val driveOnlyItems = state.driveItems.filter { it !in noteExports && it !in downloaderItems }
        val driveLocalBytes = driveOnlyItems.sumOf { it.sizeBytes }
        val driveSyncedBytes = driveOnlyItems
            .filter { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED }
            .sumOf { it.sizeBytes }

        val scanLocalBytes = state.scans.sumOf { it.pdfSizeBytes }
        val scanDriveBytes = state.scans
            .filter { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED }
            .sumOf { it.pdfSizeBytes }

        listOf(
            ModuleStorageStat(
                id = "notes",
                destination = AppDestination.NOTES,
                nameBn = "নোটস",
                nameEn = "Notes",
                icon = Icons.Outlined.Description,
                color = notesColor,
                localBytes = notesLocalBytes,
                driveSyncedBytes = notesDriveBytes,
                totalCount = state.notes.size + noteExports.size,
                syncedCount = state.notes.count { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED } +
                    noteExports.count { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED },
            ),
            ModuleStorageStat(
                id = "drive",
                destination = AppDestination.DRIVE,
                nameBn = "ড্রাইভ",
                nameEn = "Drive",
                icon = Icons.Outlined.FolderOpen,
                color = driveColor,
                localBytes = driveLocalBytes,
                driveSyncedBytes = driveSyncedBytes,
                totalCount = driveOnlyItems.size,
                syncedCount = driveOnlyItems.count { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED },
            ),
            ModuleStorageStat(
                id = "downloader",
                destination = AppDestination.DOWNLOADER,
                nameBn = "ডাউনলোডার",
                nameEn = "Downloader",
                icon = Icons.Outlined.Download,
                color = downloaderColor,
                localBytes = downloaderLocalBytes,
                driveSyncedBytes = downloaderDriveBytes,
                totalCount = downloaderItems.size,
                syncedCount = downloaderItems.count { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED },
            ),
            ModuleStorageStat(
                id = "scanner",
                destination = AppDestination.SCANNER,
                nameBn = "স্ক্যানার",
                nameEn = "Scanner",
                icon = Icons.Outlined.DocumentScanner,
                color = scannerColor,
                localBytes = scanLocalBytes,
                driveSyncedBytes = scanDriveBytes,
                totalCount = state.scans.size,
                syncedCount = state.scans.count { !it.googleDriveFileId.isNullOrBlank() || it.syncStatus == SyncStatus.SYNCED },
            ),
        )
    }

    val totalLocalBytes = remember(modules) { modules.sumOf { it.localBytes } }
    val totalWorkshopDriveBytes = remember(modules) { modules.sumOf { it.driveSyncedBytes } }
    val maxScaleBytes = remember(totalLocalBytes, totalWorkshopDriveBytes) {
        maxOf(totalLocalBytes, totalWorkshopDriveBytes, 1L)
    }

    HeroGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_storage_widget"),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    GlassIconContainer(
                        icon = Icons.Outlined.Storage,
                        contentDescription = "Storage Usage",
                        size = 36.dp,
                        iconSize = 20.dp,
                        inverted = true,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = if (language == AppLanguage.BN) "স্টোরেজ ব্যবহার (লোকাল বনাম ড্রাইভ)" else "Storage Usage (Local vs Drive)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "মডিউলভিত্তিক ডিভাইস ও গুগল ড্রাইভ স্পেস"
                            } else {
                                "Device & Google Drive space by module"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isSignedIn) {
                    IconButton(
                        onClick = onRefreshQuota,
                        enabled = !state.isLoadingQuota,
                        modifier = Modifier.testTag("dashboard_storage_refresh_btn"),
                    ) {
                        if (state.isLoadingQuota) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Drive Quota",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Local vs. Google Drive Summary Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.94f),
                    border = glassBorder(),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhoneAndroid,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "ডিভাইসে (লোকাল)" else "Device (Local)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = formatStorageBytes(totalLocalBytes, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.88f),
                    border = glassBorder(highlighted = isSignedIn),
                    onClick = { onOpenMiniApp(AppDestination.SETTINGS) },
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "গুগল ড্রাইভ (সিঙ্কড)" else "Google Drive (Synced)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (isSignedIn) {
                                formatStorageBytes(totalWorkshopDriveBytes, language)
                            } else {
                                if (language == AppLanguage.BN) "সংযুক্ত নয়" else "Not signed in"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Combined Multi-Module Proportion Bar (Local)
            if (totalLocalBytes > 0L) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(50),
                    border = glassBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        modules.filter { it.localBytes > 0L }.forEach { mod ->
                            val frac = (mod.localBytes.toFloat() / totalLocalBytes.toFloat()).coerceAtLeast(0.04f)
                            Box(
                                modifier = Modifier
                                    .weight(frac)
                                    .fillMaxHeight()
                                    .background(mod.color),
                            )
                        }
                    }
                }
            }

            // Per-Module Local vs. Drive Rows
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                modules.forEach { mod ->
                    ModuleStorageBreakdownRow(
                        stat = mod,
                        maxScaleBytes = maxScaleBytes,
                        isSignedIn = isSignedIn,
                        language = language,
                        onClick = { onOpenMiniApp(mod.destination) },
                    )
                }
            }

            // Google Drive Account Quota Summary Bar (when quota is fetched)
            val quota = state.driveQuota
            if (isSignedIn && quota != null && (quota.limitBytes ?: 0L) > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f),
                    border = glassBorder(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) "ড্রাইভ অ্যাকাউন্ট কোটা" else "Drive Account Quota",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${formatStorageBytes(quota.usageBytes, language)} / ${formatStorageBytes(quota.limitBytes ?: 0L, language)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(quota.usedFraction.coerceIn(0.02f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleStorageBreakdownRow(
    stat: ModuleStorageStat,
    maxScaleBytes: Long,
    isSignedIn: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
) {
    val localFrac = (stat.localBytes.toFloat() / maxScaleBytes.toFloat()).coerceIn(0f, 1f)
    val driveFrac = (stat.driveSyncedBytes.toFloat() / maxScaleBytes.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDarkAppearance()) 0.72f else 0.96f),
        border = glassBorder(),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_module_row_${stat.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(stat.color),
                    )
                    Icon(
                        imageVector = stat.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (language == AppLanguage.BN) stat.nameBn else stat.nameEn,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${if (language == AppLanguage.BN) "লোকাল" else "Local"}: ${formatStorageBytes(stat.localBytes, language)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (isSignedIn) {
                            "${if (language == AppLanguage.BN) "ড্রাইভ" else "Drive"}: ${formatStorageBytes(stat.driveSyncedBytes, language)}"
                        } else {
                            "${if (language == AppLanguage.BN) "ড্রাইভ" else "Drive"}: —"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Dual bar: Local (top thin bar) vs Drive synced (bottom thin bar)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    if (localFrac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(localFrac.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(stat.color),
                        )
                    }
                }
                if (isSignedIn && driveFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(driveFrac.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        }
    }
}

private fun formatStorageBytes(bytes: Long, language: AppLanguage): String {
    val formatted = formatSizeBengali(bytes)
    return if (language == AppLanguage.BN) {
        formatted
    } else {
        formatted
            .replace('০', '0').replace('১', '1').replace('২', '2')
            .replace('৩', '3').replace('৪', '4').replace('৫', '5')
            .replace('৬', '6').replace('৭', '7').replace('৮', '8').replace('৯', '9')
            .replace("বাইট", "B")
            .replace("কেবি", "KB")
            .replace("এমবি", "MB")
            .replace("জিবি", "GB")
    }
}
