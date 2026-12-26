package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiquidOutline
import com.example.ui.theme.LiquidPrimary
import com.example.ui.theme.LiquidSecondary
import com.example.ui.theme.LiquidTertiary
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald200
import com.example.ui.theme.MonoEmerald300
import com.example.ui.theme.MonoEmerald400
import com.example.ui.theme.MonoEmerald500
import com.example.ui.theme.MonoEmerald600
import com.example.ui.theme.MonoEmerald700
import com.example.ui.theme.MonoEmerald800
import com.example.ui.theme.NoteTintAmberDark
import com.example.ui.theme.NoteTintAmberLight
import com.example.ui.theme.NoteTintAmberLiquid
import com.example.ui.theme.NoteTintIvoryDark
import com.example.ui.theme.NoteTintIvoryLight
import com.example.ui.theme.NoteTintIvoryLiquid
import com.example.ui.theme.NoteTintLavenderDark
import com.example.ui.theme.NoteTintLavenderLight
import com.example.ui.theme.NoteTintLavenderLiquid
import com.example.ui.theme.NoteTintMintDark
import com.example.ui.theme.NoteTintMintLight
import com.example.ui.theme.NoteTintMintLiquid
import com.example.ui.theme.NoteTintRoseDark
import com.example.ui.theme.NoteTintRoseLight
import com.example.ui.theme.NoteTintRoseLiquid
import com.example.ui.theme.NoteTintSkyDark
import com.example.ui.theme.NoteTintSkyLight
import com.example.ui.theme.NoteTintSkyLiquid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun String.toBengaliDigits(): String {
    val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return buildString(length) {
        for (ch in this@toBengaliDigits) {
            if (ch in '0'..'9') append(map[ch - '0']) else append(ch)
        }
    }
}

fun Int.toBengali(): String = toString().toBengaliDigits()

fun formatSizeBengali(bytes: Long): String {
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes < 1024L -> "${bytes} B".toBengaliDigits()
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / kb).toBengaliDigits()
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / mb).toBengaliDigits()
        else -> String.format(Locale.US, "%.2f GB", bytes / gb).toBengaliDigits()
    }
}

fun formatRelativeDateBengali(timestamp: Long): String =
    formatRelativeDate(timestamp, com.example.ui.i18n.AppLanguage.BN)

fun formatRelativeDate(timestamp: Long, language: com.example.ui.i18n.AppLanguage): String {
    val diff = System.currentTimeMillis() - timestamp
    return when (language) {
        com.example.ui.i18n.AppLanguage.BN -> when {
            diff < 60_000L -> "এইমাত্র"
            diff < 3_600_000L -> "${(diff / 60_000L)} মিনিট আগে".toBengaliDigits()
            diff < 86_400_000L -> "${(diff / 3_600_000L)} ঘণ্টা আগে".toBengaliDigits()
            diff < 7 * 86_400_000L -> "${(diff / 86_400_000L)} দিন আগে".toBengaliDigits()
            else -> SimpleDateFormat("d MMM", Locale("bn", "BD")).format(Date(timestamp))
        }
        com.example.ui.i18n.AppLanguage.FR -> when {
            diff < 60_000L -> "À l'instant"
            diff < 3_600_000L -> "Il y a ${diff / 60_000L} min"
            diff < 86_400_000L -> "Il y a ${diff / 3_600_000L} h"
            diff < 7 * 86_400_000L -> "Il y a ${diff / 86_400_000L} j"
            else -> SimpleDateFormat("d MMM", Locale.FRENCH).format(Date(timestamp))
        }
        com.example.ui.i18n.AppLanguage.EN -> when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            diff < 7 * 86_400_000L -> "${diff / 86_400_000L}d ago"
            else -> SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(timestamp))
        }
    }
}

@Composable
fun noteTintColor(colorKey: String, isDark: Boolean = isDarkAppearance()): Color {
    if (LocalIsLiquidTheme.current) {
        return when (colorKey) {
            "mint" -> NoteTintMintLiquid
            "amber" -> NoteTintAmberLiquid
            "sky" -> NoteTintSkyLiquid
            "lavender" -> NoteTintLavenderLiquid
            "rose" -> NoteTintRoseLiquid
            else -> NoteTintIvoryLiquid
        }
    }
    return if (isDark) {
        when (colorKey) {
            "mint" -> NoteTintMintDark
            "amber" -> NoteTintAmberDark
            "sky" -> NoteTintSkyDark
            "lavender" -> NoteTintLavenderDark
            "rose" -> NoteTintRoseDark
            else -> NoteTintIvoryDark
        }
    } else {
        when (colorKey) {
            "mint" -> NoteTintMintLight
            "amber" -> NoteTintAmberLight
            "sky" -> NoteTintSkyLight
            "lavender" -> NoteTintLavenderLight
            "rose" -> NoteTintRoseLight
            else -> NoteTintIvoryLight
        }
    }
}

@Composable
fun folderAccentColor(colorKey: String): Color = solidFolderColor(colorKey)

@Composable
fun LocalSyncStatusPill(
    isSignedIn: Boolean = false,
    isSyncing: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = com.example.ui.i18n.appStrings()
    val interactionSource = remember { MutableInteractionSource() }
    val (bg, fg, label, icon) = when {
        isSyncing -> QuadPill(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            s.syncSyncing,
            Icons.Outlined.CloudOff,
        )
        isSignedIn -> QuadPill(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            s.syncActive,
            Icons.Rounded.CloudDone,
        )
        else -> QuadPill(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurface,
            s.syncEnable,
            Icons.Outlined.CloudOff,
        )
    }

    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val pillBg = if (!isDark && !isSignedIn && !isSyncing) {
        Color(0xFFF8FAFC).copy(alpha = 0.84f)
    } else if (!isDark && isSignedIn) {
        Color.White.copy(alpha = 0.90f)
    } else {
        bg
    }
    Surface(
        modifier = modifier
            .softNeumorphicShadow(
                cornerRadius = 50.dp,
                depth = 6.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .pressSpringFeedback(interactionSource)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .frostedTopRim(
                cornerInset = 18.dp,
                color = if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.95f),
                strokeWidth = 1.dp,
            )
            .testTag("sync_status_pill"),
        color = pillBg,
        contentColor = fg,
        shape = RoundedCornerShape(50),
        border = glassBorder(highlighted = true),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (isSyncing) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = fg,
                )
            } else if (isSignedIn) {
                AnimatedSyncPulseDot(
                    color = MaterialTheme.colorScheme.primary,
                    active = true,
                    size = 7.dp,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class QuadPill(
    val bg: Color,
    val fg: Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun StorageBreakdownBar(
    notesBytes: Long,
    driveBytes: Long,
    scanBytes: Long,
    modifier: Modifier = Modifier,
) {
    val s = com.example.ui.i18n.appStrings()
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val notesShade = when {
        isLiquid -> LiquidPrimary
        isDark -> MonoEmerald300
        else -> MonoEmerald700
    }
    val driveShade = when {
        isLiquid -> LiquidSecondary
        isDark -> MonoEmerald400
        else -> MonoEmerald500
    }
    val scanShade = when {
        isLiquid -> LiquidOutline
        isDark -> MonoEmerald600
        else -> MonoEmerald300
    }

    val total = (notesBytes + driveBytes + scanBytes).coerceAtLeast(1L)
    val notesFrac = notesBytes.toFloat() / total.toFloat()
    val driveFrac = driveBytes.toFloat() / total.toFloat()
    val scanFrac = scanBytes.toFloat() / total.toFloat()
    val hasData = notesBytes + driveBytes + scanBytes > 0L

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(50),
            border = glassBorder(),
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
            if (hasData) {
                if (notesFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(notesFrac.coerceAtLeast(0.04f))
                            .height(10.dp)
                            .background(notesShade)
                    )
                }
                if (driveFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(driveFrac.coerceAtLeast(0.04f))
                            .height(10.dp)
                            .background(driveShade)
                    )
                }
                if (scanFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(scanFrac.coerceAtLeast(0.04f))
                            .height(10.dp)
                            .background(scanShade)
                    )
                }
            }
        }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StorageLegendDot(color = notesShade, label = "${s.notesLegend} ${formatSizeBengali(notesBytes)}")
            StorageLegendDot(color = driveShade, label = "${s.driveLegend} ${formatSizeBengali(driveBytes)}")
            StorageLegendDot(color = scanShade, label = "${s.scanLegend} ${formatSizeBengali(scanBytes)}")
        }
    }
}

@Composable
private fun StorageLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun IllustratedEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state_action",
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlassIconContainer(
                icon = Icons.Rounded.FolderOpen,
                contentDescription = title,
                size = 64.dp,
                iconSize = 30.dp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(testTag),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun SyncStatusBadge(
    syncStatus: String,
    modifier: Modifier = Modifier,
) {
    val s = com.example.ui.i18n.appStrings()
    val (container, content, label, icon) = when (syncStatus) {
        com.example.data.local.SyncStatus.SYNCED -> QuadPill(
            bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            fg = MaterialTheme.colorScheme.primary,
            label = s.syncStatusSynced,
            icon = Icons.Rounded.CloudDone,
        )
        com.example.data.local.SyncStatus.CONFLICT -> QuadPill(
            bg = MaterialTheme.colorScheme.errorContainer,
            fg = MaterialTheme.colorScheme.error,
            label = s.syncStatusConflict,
            icon = Icons.Rounded.WarningAmber,
        )
        else -> QuadPill(
            bg = MaterialTheme.colorScheme.surfaceContainerHigh,
            fg = MaterialTheme.colorScheme.onSurfaceVariant,
            label = s.syncStatusPending,
            icon = Icons.Rounded.CloudUpload,
        )
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
        border = glassBorder(highlighted = syncStatus == com.example.data.local.SyncStatus.CONFLICT),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
            )
        }
    }
}

