package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DriveFolderEntity
import com.example.data.local.NoteEntity
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.state.NotesSectionFilter
import com.example.ui.theme.FolderColorAmber
import com.example.ui.theme.FolderColorBlue
import com.example.ui.theme.FolderColorCoral
import com.example.ui.theme.FolderColorIndigo
import com.example.ui.theme.FolderColorOlive
import com.example.ui.theme.FolderColorPlum
import com.example.ui.theme.FolderColorSlate
import com.example.ui.theme.FolderColorTeal
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald10
import java.io.File

data class FolderColorOption(val key: String, val labelEn: String, val labelBn: String, val color: Color)

val SOLID_FOLDER_COLORS = listOf(
    FolderColorOption("teal", "Teal", "টিল", FolderColorTeal),
    FolderColorOption("blue", "Blue", "নীল", FolderColorBlue),
    FolderColorOption("indigo", "Indigo", "ইন্ডিগো", FolderColorIndigo),
    FolderColorOption("plum", "Plum", "বেগুনি", FolderColorPlum),
    FolderColorOption("coral", "Coral", "কোরাল", FolderColorCoral),
    FolderColorOption("amber", "Amber", "অ্যাম্বার", FolderColorAmber),
    FolderColorOption("olive", "Olive", "জলপাই", FolderColorOlive),
    FolderColorOption("slate", "Slate", "স্লেট", FolderColorSlate),
)

fun solidFolderColor(colorKey: String): Color =
    SOLID_FOLDER_COLORS.firstOrNull { it.key.equals(colorKey, ignoreCase = true) }?.color ?: FolderColorSlate

fun effectiveFolderColorKey(folderId: Long, folders: List<DriveFolderEntity>): String {
    val byId = folders.associateBy { it.id }
    var current = byId[folderId]
    val visited = mutableSetOf<Long>()
    while (current != null && current.id !in visited) {
        visited.add(current.id)
        val parent = current.parentId?.let { byId[it] }
        if (parent == null) return current.colorKey
        current = parent
    }
    return byId[folderId]?.colorKey ?: "slate"
}

fun effectiveFolderColor(folderId: Long, folders: List<DriveFolderEntity>): Color =
    solidFolderColor(effectiveFolderColorKey(folderId, folders))

fun parseNotePhotoPaths(raw: String): List<String> =
    raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

fun serializeNotePhotoPaths(paths: List<String>): String =
    paths.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")

fun looksLikeChecklist(note: NoteEntity): Boolean =
    note.isChecklist || note.content.lineSequence().any {
        val t = it.trimStart()
        t.startsWith("☐") || t.startsWith("☑")
    }

fun collectDescendantFolderIds(rootId: Long, folders: List<DriveFolderEntity>): Set<Long> {
    val result = mutableSetOf(rootId)
    val children = folders.groupBy { it.parentId }
    val queue = ArrayDeque<Long>()
    queue.add(rootId)
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        children[id].orEmpty().forEach { child ->
            if (result.add(child.id)) queue.add(child.id)
        }
    }
    return result
}

fun folderBreadcrumbPath(folderId: Long?, folders: List<DriveFolderEntity>): String? {
    if (folderId == null) return null
    val byId = folders.associateBy { it.id }
    val parts = mutableListOf<String>()
    var cur = byId[folderId]
    val seen = mutableSetOf<Long>()
    while (cur != null && cur.id !in seen) {
        seen.add(cur.id)
        parts.add(cur.name)
        cur = cur.parentId?.let { byId[it] }
    }
    return parts.reversed().joinToString(" / ").ifBlank { null }
}

@Composable
fun KeepNoteCard(
    note: NoteEntity,
    folderLabel: String?,
    folderColor: Color?,
    inTrash: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleChecklistLine: (Int) -> Unit,
    onMoveToFolder: () -> Unit,
    onCopyToFolder: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    var menuExpanded by remember { mutableStateOf(false) }
    val photos = remember(note.photoPaths) { parseNotePhotoPaths(note.photoPaths) }
    val bgColor = noteTintColor(note.colorKey, isDark)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = glassBorder(highlighted = note.isPinned),
        modifier = modifier
            .fillMaxWidth()
            .softNeumorphicShadow(
                cornerRadius = 18.dp,
                depth = 3.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            )
            .clickable(onClick = onClick)
            .testTag("keep_note_card_${note.id}"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val lines = remember(note.content) { note.content.lines().take(8) }
                    if (looksLikeChecklist(note)) {
                        lines.forEachIndexed { idx, line ->
                            val trimmed = line.trimStart()
                            when {
                                trimmed.startsWith("☐") || trimmed.startsWith("☑") -> {
                                    val checked = trimmed.startsWith("☑")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { if (!inTrash) onToggleChecklistLine(idx) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = trimmed.drop(1).trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            textDecoration = if (checked) TextDecoration.LineThrough else null,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                trimmed.isNotEmpty() -> {
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else if (note.content.isNotBlank()) {
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (inTrash) {
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "পুনরুদ্ধার" else "Restore") },
                                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                                onClick = { menuExpanded = false; onRestore() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "স্থায়ীভাবে মুছুন" else "Delete forever") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null) },
                                onClick = { menuExpanded = false; onDeleteForever() },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(if (note.isPinned) (if (lang == AppLanguage.BN) "আনপিন" else "Unpin") else (if (lang == AppLanguage.BN) "পিন" else "Pin")) },
                                leadingIcon = { Icon(if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin, contentDescription = null) },
                                onClick = { menuExpanded = false; onTogglePin() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "মুভ করুন" else "Move to folder") },
                                leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
                                onClick = { menuExpanded = false; onMoveToFolder() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "কপি করুন" else "Copy to folder") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                onClick = { menuExpanded = false; onCopyToFolder() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) "ট্র্যাশে পাঠান" else "Move to trash") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                onClick = { menuExpanded = false; onTrash() },
                            )
                        }
                    }
                }
            }

            // Photos strictly rendered BELOW note text
            if (photos.isNotEmpty()) {
                val firstFile = remember(photos.first()) { File(photos.first()) }
                val bmp = remember(firstFile.absolutePath) {
                    if (firstFile.exists()) runCatching { BitmapFactory.decodeFile(firstFile.absolutePath) }.getOrNull() else null
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Note photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!folderLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = folderColor ?: MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = if (folderColor != null) MonoEmerald10 else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = folderLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (folderColor != null) MonoEmerald10 else MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (!inTrash) {
                    SyncStatusBadge(syncStatus = note.syncStatus)
                }
            }
        }
    }
}

@Composable
fun NotesFolderDrawerContent(
    activeFilter: NotesSectionFilter,
    notes: List<NoteEntity>,
    folders: List<DriveFolderEntity>,
    trashCount: Int,
    onSelectFilter: (NotesSectionFilter) -> Unit,
    onCreateRootFolder: () -> Unit,
    onCreateSubFolder: (DriveFolderEntity) -> Unit,
    onRenameFolder: (DriveFolderEntity) -> Unit,
    onChangeFolderColor: (DriveFolderEntity) -> Unit,
    onTrashFolder: (DriveFolderEntity) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val grouped = remember(folders) { folders.groupBy { it.parentId } }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (lang == AppLanguage.BN) "মেহবুবের নথি" else "Notes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            DrawerItemRow(
                icon = Icons.Outlined.Lightbulb,
                label = if (lang == AppLanguage.BN) "সব নোট" else "All Notes",
                selected = activeFilter is NotesSectionFilter.All,
                count = notes.size,
                onClick = { onSelectFilter(NotesSectionFilter.All) },
            )
            DrawerItemRow(
                icon = Icons.Outlined.PushPin,
                label = if (lang == AppLanguage.BN) "পিন করা" else "Pinned",
                selected = activeFilter is NotesSectionFilter.Pinned,
                count = notes.count { it.isPinned },
                onClick = { onSelectFilter(NotesSectionFilter.Pinned) },
            )
            DrawerItemRow(
                icon = Icons.Outlined.CheckBox,
                label = if (lang == AppLanguage.BN) "চেকলিস্ট" else "Checklists",
                selected = activeFilter is NotesSectionFilter.Checklists,
                count = notes.count { looksLikeChecklist(it) },
                onClick = { onSelectFilter(NotesSectionFilter.Checklists) },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (lang == AppLanguage.BN) "ফোল্ডার" else "FOLDERS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onCreateRootFolder) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create folder")
                }
            }
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                val roots = grouped[null].orEmpty()
                items(roots, key = { it.id }) { folder ->
                    FolderTreeRows(
                        folder = folder,
                        depth = 0,
                        grouped = grouped,
                        allFolders = folders,
                        activeFilter = activeFilter,
                        onSelectFilter = onSelectFilter,
                        onCreateSubFolder = onCreateSubFolder,
                        onRenameFolder = onRenameFolder,
                        onChangeFolderColor = onChangeFolderColor,
                        onTrashFolder = onTrashFolder,
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            DrawerItemRow(
                icon = Icons.Outlined.Delete,
                label = if (lang == AppLanguage.BN) "ট্র্যাশ" else "Trash",
                selected = activeFilter is NotesSectionFilter.Trash,
                count = trashCount,
                onClick = { onSelectFilter(NotesSectionFilter.Trash) },
            )
        }
    }
}

@Composable
private fun DrawerItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    count: Int,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, modifier = Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            if (count > 0) {
                Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FolderTreeRows(
    folder: DriveFolderEntity,
    depth: Int,
    grouped: Map<Long?, List<DriveFolderEntity>>,
    allFolders: List<DriveFolderEntity>,
    activeFilter: NotesSectionFilter,
    onSelectFilter: (NotesSectionFilter) -> Unit,
    onCreateSubFolder: (DriveFolderEntity) -> Unit,
    onRenameFolder: (DriveFolderEntity) -> Unit,
    onChangeFolderColor: (DriveFolderEntity) -> Unit,
    onTrashFolder: (DriveFolderEntity) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val selected = activeFilter is NotesSectionFilter.Folder && activeFilter.folderId == folder.id
    val solidColor = effectiveFolderColor(folder.id, allFolders)
    var menuOpen by remember { mutableStateOf(false) }

    Column {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (depth * 16).dp)
                .heightIn(min = 48.dp)
                .clickable { onSelectFilter(NotesSectionFilter.Folder(folder.id)) },
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = solidColor, modifier = Modifier.size(20.dp))
                Text(folder.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Folder actions", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "নতুন সাবফোল্ডার" else "Add subfolder") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = { menuOpen = false; onCreateSubFolder(folder) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "রঙ বদলান" else "Change color") },
                            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                            onClick = { menuOpen = false; onChangeFolderColor(folder) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "নাম বদলান" else "Rename") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = { menuOpen = false; onRenameFolder(folder) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (lang == AppLanguage.BN) "ট্র্যাশে পাঠান" else "Move to trash") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; onTrashFolder(folder) },
                        )
                    }
                }
            }
        }
        grouped[folder.id].orEmpty().forEach { child ->
            FolderTreeRows(
                folder = child,
                depth = (depth + 1).coerceAtMost(4),
                grouped = grouped,
                allFolders = allFolders,
                activeFilter = activeFilter,
                onSelectFilter = onSelectFilter,
                onCreateSubFolder = onCreateSubFolder,
                onRenameFolder = onRenameFolder,
                onChangeFolderColor = onChangeFolderColor,
                onTrashFolder = onTrashFolder,
            )
        }
    }
}

@Composable
fun FolderFormDialog(
    title: String,
    initialName: String = "",
    initialColorKey: String = "teal",
    showColorPicker: Boolean = true,
    inheritedNote: String? = null,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorKey: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var colorKey by remember { mutableStateOf(initialColorKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showColorPicker) {
                    ColorSwatchRow(selectedKey = colorKey, onSelect = { colorKey = it })
                } else if (!inheritedNote.isNullOrBlank()) {
                    Text(inheritedNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), colorKey) },
                enabled = name.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun FolderColorPickerDialog(
    folderName: String,
    initialColorKey: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var chosen by remember { mutableStateOf(initialColorKey) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(folderName, fontWeight = FontWeight.Bold) },
        text = { ColorSwatchRow(selectedKey = chosen, onSelect = { chosen = it }) },
        confirmButton = { Button(onClick = { onConfirm(chosen) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ColorSwatchRow(selectedKey: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SOLID_FOLDER_COLORS.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { opt ->
                    val selected = opt.key.equals(selectedKey, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(opt.color)
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier
                            )
                            .clickable { onSelect(opt.key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = opt.labelEn, tint = MonoEmerald10, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FolderPickerSheet(
    folders: List<DriveFolderEntity>,
    selectedFolderId: Long?,
    title: String,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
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
                            Text("No folder", fontWeight = FontWeight.Medium)
                        }
                    }
                }
                items(folders, key = { it.id }) { folder ->
                    val solidColor = effectiveFolderColor(folder.id, folders)
                    val path = folderBreadcrumbPath(folder.id, folders) ?: folder.name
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
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = solidColor)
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

@Composable
fun ConfirmEmptyTrashDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lang == AppLanguage.BN) "ট্র্যাশ খালি করবেন?" else "Empty trash?") },
        text = {
            Text(
                if (lang == AppLanguage.BN) {
                    "ট্র্যাশের সব নোট ও ফোল্ডার স্থায়ীভাবে মুছে যাবে।"
                } else {
                    "All trashed notes and folders will be permanently deleted."
                }
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(if (lang == AppLanguage.BN) "মুছুন" else "Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (lang == AppLanguage.BN) "বাতিল" else "Cancel")
            }
        },
    )
}
