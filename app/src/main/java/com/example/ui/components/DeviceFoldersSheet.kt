package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.WatchedMediaFolder
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceFoldersSheet(
    folders: List<WatchedMediaFolder>,
    isSyncing: Boolean,
    onPickFolder: () -> Unit,
    onToggleAutoSave: (treeUri: String, enabled: Boolean) -> Unit,
    onSyncFolder: (treeUri: String) -> Unit,
    onSyncAllFolders: () -> Unit,
    onRemoveFolder: (treeUri: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            imageVector = Icons.Rounded.FolderSpecial,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "ডিভাইস ফোল্ডার (অটো-সেভ)"
                            AppLanguage.FR -> "Dossiers de l'appareil"
                            AppLanguage.EN -> "Device Folders (Auto-Save)"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> "সিলেক্ট করা ফোল্ডারের ছবি ও ভিডিও নিরাপদে কপি হবে"
                            AppLanguage.FR -> "Copie auto des photos et vidéos sélectionnées"
                            AppLanguage.EN -> "Selected folders auto-save independent copies here"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Protection notice banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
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
                            AppLanguage.BN -> "ফোল্ডার সিলেক্ট করলে ঐ ফোল্ডারের সব ছবি ও ভিডিও এখানে অটো সেভ হবে। পরে ডিভাইস থেকে ডিলিট করলেও এখানে সেভ করা কপি ডিলিট হবে না।"
                            AppLanguage.FR -> "Tout média importé est copié indépendamment : le supprimer de l'appareil ne le supprime pas ici."
                            AppLanguage.EN -> "All photos & videos from selected folders are saved as separate copies. Deleting them from your device will NOT delete them here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Add Device Folder button
            Button(
                onClick = onPickFolder,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("media_add_device_folder_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (lang) {
                        AppLanguage.BN -> "ডিভাইস ফোল্ডার সিলেক্ট করুন"
                        AppLanguage.FR -> "Sélectionner un dossier"
                        AppLanguage.EN -> "Select Device Folder"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Empty or List of Watched Folders
            if (folders.isEmpty()) {
                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "এখনও কোনো ডিভাইস ফোল্ডার যুক্ত নেই"
                                AppLanguage.FR -> "Aucun dossier sélectionné"
                                AppLanguage.EN -> "No device folders selected yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "উপরের বাটনে ট্যাপ করে Camera, WhatsApp, Download বা আপনার পছন্দের যেকোনো ফোল্ডার বেছে নিন।"
                                AppLanguage.FR -> "Choisissez Camera, Téléchargements ou tout autre dossier à sauvegarder automatiquement."
                                AppLanguage.EN -> "Tap above to choose Camera, WhatsApp, Download, or any folder on your device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    folders.forEach { folder ->
                        WatchedFolderRowCard(
                            folder = folder,
                            isSyncing = isSyncing,
                            lang = lang,
                            onToggleAutoSave = { enabled -> onToggleAutoSave(folder.treeUri, enabled) },
                            onSyncNow = { onSyncFolder(folder.treeUri) },
                            onRemove = { onRemoveFolder(folder.treeUri) },
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onSyncAllFolders,
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("media_sync_all_folders_btn"),
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BN -> if (isSyncing) "অটো-সেভ হচ্ছে..." else "সব ফোল্ডার এখনই চেক ও সেভ করুন"
                            AppLanguage.FR -> if (isSyncing) "Sauvegarde..." else "Vérifier et sauvegarder tout"
                            AppLanguage.EN -> if (isSyncing) "Auto-saving..." else "Check & Save All Folders Now"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchedFolderRowCard(
    folder: WatchedMediaFolder,
    isSyncing: Boolean,
    lang: AppLanguage,
    onToggleAutoSave: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onRemove: () -> Unit,
) {
    val savedCountText = if (lang == AppLanguage.BN) folder.savedCount.toBengali() else folder.savedCount.toString()
    val deviceCountText = if (lang == AppLanguage.BN) folder.deviceItemCount.toBengali() else folder.deviceItemCount.toString()
    val syncedTimeText = folder.lastSyncedAt?.let { formatRelativeDate(it, lang) }

    GlassCard(
        shape = RoundedCornerShape(18.dp),
        highlighted = folder.autoSaveEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("watched_folder_card_${folder.displayName}"),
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (folder.autoSaveEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FolderSpecial,
                                contentDescription = null,
                                tint = if (folder.autoSaveEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.BN -> "ডিভাইসে: $deviceCountText • অটো-সেভড: $savedCountText"
                                AppLanguage.FR -> "Appareil : $deviceCountText • Sauvés : $savedCountText"
                                AppLanguage.EN -> "Device: $deviceCountText • Auto-saved: $savedCountText"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Switch(
                    checked = folder.autoSaveEnabled,
                    onCheckedChange = onToggleAutoSave,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (syncedTimeText != null) {
                        when (lang) {
                            AppLanguage.BN -> "শেষ চেক: $syncedTimeText"
                            AppLanguage.FR -> "Dernière vérif. : $syncedTimeText"
                            AppLanguage.EN -> "Last checked: $syncedTimeText"
                        }
                    } else {
                        when (lang) {
                            AppLanguage.BN -> "এখনও চেক হয়নি"
                            AppLanguage.FR -> "Pas encore vérifié"
                            AppLanguage.EN -> "Not checked yet"
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sync folder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove folder from watch list",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
