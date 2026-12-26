package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DriveItemEntity
import com.example.data.media.DuplicateMediaGroup
import com.example.data.media.MediaDeduplicator
import com.example.data.media.MediaMetadataHelper
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateMediaSheet(
    mediaItems: List<DriveItemEntity>,
    onDeleteItems: (List<DriveItemEntity>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lang = LocalAppLanguage.current
    var scanToken by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var groups by remember { mutableStateOf<List<DuplicateMediaGroup>>(emptyList()) }
    // Track which item IDs the user marked to keep per group hash
    val selectedKeepIds = remember { mutableStateMapOf<String, Long>() }

    LaunchedEffect(mediaItems, scanToken) {
        isScanning = true
        val found = MediaDeduplicator.findDuplicateGroups(mediaItems)
        groups = found
        found.forEach { group ->
            val currentKeep = selectedKeepIds[group.sha256]
            if (currentKeep == null || group.items.none { it.id == currentKeep }) {
                selectedKeepIds[group.sha256] = group.recommendedKeepId
            }
        }
        isScanning = false
    }

    val totalExtraCopies = remember(groups) { groups.sumOf { it.extraCopiesCount } }
    val totalReclaimableBytes = remember(groups) { groups.sumOf { it.reclaimableBytes } }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "ডুপ্লিকেট চেক"
                                AppLanguage.FR -> "Vérifier doublons"
                                AppLanguage.EN -> "Duplicate Check"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "একই ছবি ও ভিডিও খুঁজে রাখুন বা মুছুন"
                                AppLanguage.FR -> "Garder ou supprimer les copies identiques"
                                AppLanguage.EN -> "Keep or remove identical photos & videos"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(
                    onClick = { scanToken++ },
                    enabled = !isScanning,
                    modifier = Modifier.testTag("duplicate_rescan_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Re-scan duplicates",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Safety Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                border = glassBorder(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "নতুন ছবি/ভিডিও যুক্ত করলে ডুপ্লিকেট স্বয়ংক্রিয়ভাবে এড়ানো হয়। এখান থেকে ডিলিট করলে শুধুমাত্র মাই মিডিয়া থেকে মুছবে — ডিভাইসের মূল ফাইল অক্ষত থাকবে।"
                            AppLanguage.FR -> "Les nouveaux doublons sont bloqués automatiquement. Supprimer ici ne touche jamais aux fichiers de l'appareil."
                            AppLanguage.EN -> "New duplicates are automatically prevented on import. Deleting here only removes copies from My Media — original device files stay untouched."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (isScanning) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "সব ছবি ও ভিডিও যাচাই হচ্ছে..."
                                AppLanguage.FR -> "Analyse des médias..."
                                AppLanguage.EN -> "Scanning photos & videos..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (groups.isEmpty()) {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_clean_state"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "কোনো ডুপ্লিকেট পাওয়া যায়নি!"
                                AppLanguage.FR -> "Aucun doublon trouvé !"
                                AppLanguage.EN -> "No duplicates found!"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "আপনার মাই মিডিয়ার সব ছবি ও ভিডিও সম্পূর্ণ ইউনিক।"
                                AppLanguage.FR -> "Toutes vos photos et vidéos sont uniques."
                                AppLanguage.EN -> "Every photo and video in My Media is unique."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                // Summary & Bulk Clean Action
                val groupCountStr = if (lang == AppLanguage.BN) groups.size.toBengali() else groups.size.toString()
                val extraCountStr = if (lang == AppLanguage.BN) totalExtraCopies.toBengali() else totalExtraCopies.toString()

                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    highlighted = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "$groupCountStr টি ডুপ্লিকেট গ্রুপ • $extraCountStr টি অতিরিক্ত কপি (${formatSizeBengali(totalReclaimableBytes)} খালি হবে)"
                                AppLanguage.FR -> "$groupCountStr groupes • $extraCountStr copies (${formatSizeBengali(totalReclaimableBytes)})"
                                AppLanguage.EN -> "$groupCountStr duplicate groups • $extraCountStr extra copies (${formatSizeBengali(totalReclaimableBytes)} reclaimable)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = {
                                val toDelete = groups.flatMap { group ->
                                    val keepId = selectedKeepIds[group.sha256] ?: group.recommendedKeepId
                                    group.items.filter { it.id != keepId }
                                }
                                if (toDelete.isNotEmpty()) {
                                    onDeleteItems(toDelete)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("duplicate_clean_all_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (lang) {
                                    AppLanguage.BN -> "নির্বাচিত কপি রেখে বাকিগুলো মুছুন ($extraCountStr)"
                                    AppLanguage.FR -> "Garder 1 copie et supprimer le reste ($extraCountStr)"
                                    AppLanguage.EN -> "Keep selected & delete extras ($extraCountStr)"
                                }
                            )
                        }
                    }
                }

                // Individual Duplicate Groups
                groups.forEach { group ->
                    val keepId = selectedKeepIds[group.sha256] ?: group.recommendedKeepId
                    val copyCountStr = if (lang == AppLanguage.BN) group.items.size.toBengali() else group.items.size.toString()

                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.BN -> "একই ফাইল • $copyCountStr কপি • ${formatSizeBengali(group.sizeBytes)}"
                                        AppLanguage.FR -> "Identique • $copyCountStr copies • ${formatSizeBengali(group.sizeBytes)}"
                                        AppLanguage.EN -> "Identical • $copyCountStr copies • ${formatSizeBengali(group.sizeBytes)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                TextButton(
                                    onClick = {
                                        val extras = group.items.filter { it.id != keepId }
                                        if (extras.isNotEmpty()) {
                                            onDeleteItems(extras)
                                        }
                                    },
                                ) {
                                    Text(
                                        when (lang) {
                                            AppLanguage.BN -> "শুধু ১টি রাখুন"
                                            AppLanguage.FR -> "Garder 1"
                                            AppLanguage.EN -> "Keep 1"
                                        }
                                    )
                                }
                            }

                            group.items.forEachIndexed { index, item ->
                                val isKept = item.id == keepId
                                DuplicateCopyRow(
                                    item = item,
                                    isKept = isKept,
                                    lang = lang,
                                    onSelectKeep = { selectedKeepIds[group.sha256] = item.id },
                                    onDeleteSingle = { onDeleteItems(listOf(item)) },
                                )
                                if (index < group.items.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateCopyRow(
    item: DriveItemEntity,
    isKept: Boolean,
    lang: AppLanguage,
    onSelectKeep: () -> Unit,
    onDeleteSingle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Mini Thumbnail
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (item.fileType == "video") {
                val thumb by produceState<Bitmap?>(initialValue = null, item.localPath, item.updatedAt) {
                    value = MediaMetadataHelper.extractVideoThumbnail(item.localPath, item.updatedAt)
                }
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = item.name,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                AsyncImage(
                    model = File(item.localPath),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (item.isStarred) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isKept) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${formatSizeBengali(item.sizeBytes)} • ${formatRelativeDate(item.createdAt, lang)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Keep button
        FilledTonalButton(
            onClick = onSelectKeep,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.height(48.dp),
        ) {
            Text(
                text = when (lang) {
                    AppLanguage.BN -> if (isKept) "✓ রাখা" else "রাখুন"
                    AppLanguage.FR -> if (isKept) "✓ Gardé" else "Garder"
                    AppLanguage.EN -> if (isKept) "✓ Keep" else "Keep"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isKept) FontWeight.Bold else FontWeight.Normal,
                color = if (isKept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Single Delete button (removes only from My Media)
        IconButton(onClick = onDeleteSingle) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete copy from My Media",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
