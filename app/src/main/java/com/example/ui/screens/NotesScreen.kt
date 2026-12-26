package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DriveFolderEntity
import com.example.data.local.NoteEntity
import com.example.ui.components.AnimatedSyncPulseDot
import com.example.ui.components.ConfirmEmptyTrashDialog
import com.example.ui.components.FolderFormDialog
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.KeepNoteCard
import com.example.ui.components.KeepNoteEditorScreen
import com.example.ui.components.NotesFolderDrawerContent
import com.example.ui.components.collectDescendantFolderIds
import com.example.ui.components.folderBreadcrumbPath
import com.example.ui.components.glassBorder
import com.example.ui.components.isDarkAppearance
import com.example.ui.components.looksLikeChecklist
import com.example.ui.components.softNeumorphicShadow
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.state.NotesSectionFilter
import com.example.ui.state.WorkshopUiState
import com.example.ui.theme.LocalIsLiquidTheme
import kotlinx.coroutines.launch

import android.net.Uri
import com.example.ui.components.FolderColorPickerDialog
import com.example.ui.components.FolderPickerSheet
import com.example.ui.components.effectiveFolderColor
import com.example.ui.components.effectiveFolderColorKey

@Composable
fun NotesScreen(
    state: WorkshopUiState,
    onQueryChange: (String) -> Unit,
    onSelectSectionFilter: (NotesSectionFilter) -> Unit,
    onToggleGridView: () -> Unit,
    onNewNote: (isChecklist: Boolean) -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onCloseEditor: () -> Unit,
    onImportNotePhotos: (uris: List<Uri>, onImported: (List<String>) -> Unit) -> Unit,
    onSaveNote: (
        id: Long,
        title: String,
        content: String,
        category: String,
        colorKey: String,
        isPinned: Boolean,
        linkedDriveItemId: Long?,
        isChecklist: Boolean,
        folderId: Long?,
        photoPaths: String,
        closeAfter: Boolean,
        silent: Boolean,
    ) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onToggleChecklistLine: (NoteEntity, Int) -> Unit,
    onMoveNoteToFolder: (noteId: Long, folderId: Long?) -> Unit,
    onCopyNoteToFolder: (noteId: Long, folderId: Long?) -> Unit,
    onTrashNote: (Long) -> Unit,
    onRestoreNote: (Long) -> Unit,
    onDeleteNoteForever: (Long) -> Unit,
    onEmptyAllTrash: () -> Unit,
    onCreateFolder: (name: String, parentId: Long?, colorKey: String) -> Unit,
    onRenameFolder: (DriveFolderEntity, String) -> Unit,
    onUpdateFolderColor: (folderId: Long, colorKey: String) -> Unit,
    onTrashFolder: (Long) -> Unit,
    onRestoreFolder: (Long) -> Unit,
    onDeleteFolderForever: (Long) -> Unit,
    onSendToDrive: (NoteEntity) -> Unit,
    onShareNote: (NoteEntity) -> Unit,
    onOpenLinkedDriveItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = state.editingNote,
        contentKey = { it?.id },
        label = "notes_keep_editor_switch",
        modifier = modifier.fillMaxSize(),
    ) { activeNote ->
        if (activeNote != null) {
            KeepNoteEditorScreen(
                note = activeNote,
                folders = state.folders,
                onImportPhotos = onImportNotePhotos,
                onBackAndAutoSave = { title, content, category, colorKey, isPinned, isChecklist, folderId, photoPaths ->
                    if (activeNote.isTrashed) {
                        onCloseEditor()
                    } else {
                        val hasChanges = activeNote.id == 0L ||
                            title != activeNote.title ||
                            content != activeNote.content ||
                            category != activeNote.category ||
                            colorKey != activeNote.colorKey ||
                            isPinned != activeNote.isPinned ||
                            isChecklist != activeNote.isChecklist ||
                            folderId != activeNote.folderId ||
                            photoPaths != activeNote.photoPaths
                        if (hasChanges) {
                            onSaveNote(
                                activeNote.id,
                                title,
                                content,
                                category,
                                colorKey,
                                isPinned,
                                activeNote.linkedDriveItemId,
                                isChecklist,
                                folderId,
                                photoPaths,
                                true,
                                true,
                            )
                        } else {
                            onCloseEditor()
                        }
                    }
                },
                onRestore = {
                    if (activeNote.id != 0L) onRestoreNote(activeNote.id)
                },
                onDeleteForever = {
                    if (activeNote.id != 0L) onDeleteNoteForever(activeNote.id)
                },
            )
        } else {
            KeepNotesWorkspace(
                state = state,
                onQueryChange = onQueryChange,
                onSelectSectionFilter = onSelectSectionFilter,
                onToggleGridView = onToggleGridView,
                onNewNote = onNewNote,
                onOpenNote = onOpenNote,
                onTogglePin = onTogglePin,
                onToggleChecklistLine = onToggleChecklistLine,
                onMoveNoteToFolder = onMoveNoteToFolder,
                onCopyNoteToFolder = onCopyNoteToFolder,
                onTrashNote = onTrashNote,
                onRestoreNote = onRestoreNote,
                onDeleteNoteForever = onDeleteNoteForever,
                onEmptyAllTrash = onEmptyAllTrash,
                onCreateFolder = onCreateFolder,
                onRenameFolder = onRenameFolder,
                onUpdateFolderColor = onUpdateFolderColor,
                onTrashFolder = onTrashFolder,
                onRestoreFolder = onRestoreFolder,
                onDeleteFolderForever = onDeleteFolderForever,
            )
        }
    }
}

@Composable
private fun KeepNotesWorkspace(
    state: WorkshopUiState,
    onQueryChange: (String) -> Unit,
    onSelectSectionFilter: (NotesSectionFilter) -> Unit,
    onToggleGridView: () -> Unit,
    onNewNote: (isChecklist: Boolean) -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onToggleChecklistLine: (NoteEntity, Int) -> Unit,
    onMoveNoteToFolder: (noteId: Long, folderId: Long?) -> Unit,
    onCopyNoteToFolder: (noteId: Long, folderId: Long?) -> Unit,
    onTrashNote: (Long) -> Unit,
    onRestoreNote: (Long) -> Unit,
    onDeleteNoteForever: (Long) -> Unit,
    onEmptyAllTrash: () -> Unit,
    onCreateFolder: (name: String, parentId: Long?, colorKey: String) -> Unit,
    onRenameFolder: (DriveFolderEntity, String) -> Unit,
    onUpdateFolderColor: (folderId: Long, colorKey: String) -> Unit,
    onTrashFolder: (Long) -> Unit,
    onRestoreFolder: (Long) -> Unit,
    onDeleteFolderForever: (Long) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var createFolderParent by remember { mutableStateOf<Pair<Boolean, DriveFolderEntity?>?>(null) }
    var renameTarget by remember { mutableStateOf<DriveFolderEntity?>(null) }
    var colorTarget by remember { mutableStateOf<DriveFolderEntity?>(null) }
    var moveOrCopyTarget by remember { mutableStateOf<Pair<NoteEntity, Boolean>?>(null) } // Boolean = isCopy
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val isTrash = state.notesSectionFilter is NotesSectionFilter.Trash
    val trashCount = state.trashedNotes.size + state.trashedFolders.size

    val baseNotes = remember(
        state.notes,
        state.trashedNotes,
        state.folders,
        state.notesSectionFilter,
    ) {
        when (val f = state.notesSectionFilter) {
            NotesSectionFilter.All -> state.notes
            NotesSectionFilter.Pinned -> state.notes.filter { it.isPinned }
            NotesSectionFilter.Checklists -> state.notes.filter { looksLikeChecklist(it) }
            is NotesSectionFilter.Folder -> {
                val allowedIds = collectDescendantFolderIds(f.folderId, state.folders)
                state.notes.filter { it.folderId != null && it.folderId in allowedIds }
            }
            NotesSectionFilter.Trash -> state.trashedNotes
        }
    }

    val filtered = remember(baseNotes, state.noteQuery) {
        val q = state.noteQuery.trim()
        if (q.isEmpty()) baseNotes else baseNotes.filter { n ->
            n.title.contains(q, ignoreCase = true) ||
                n.content.contains(q, ignoreCase = true) ||
                n.category.contains(q, ignoreCase = true)
        }
    }

    val pinnedNotes = remember(filtered, isTrash) {
        if (isTrash) emptyList() else filtered.filter { it.isPinned }
    }
    val otherNotes = remember(filtered, isTrash) {
        if (isTrash) filtered else filtered.filterNot { it.isPinned }
    }

    val activeFilterTitle = remember(state.notesSectionFilter, state.folders, lang) {
        when (val f = state.notesSectionFilter) {
            NotesSectionFilter.All -> null
            NotesSectionFilter.Pinned -> if (lang == AppLanguage.BN) "পিন করা নোট" else "Pinned"
            NotesSectionFilter.Checklists -> if (lang == AppLanguage.BN) "চেকলিস্ট" else "Checklists"
            is NotesSectionFilter.Folder -> folderBreadcrumbPath(f.folderId, state.folders)
            NotesSectionFilter.Trash -> if (lang == AppLanguage.BN) "ট্র্যাশ" else "Trash"
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NotesFolderDrawerContent(
                activeFilter = state.notesSectionFilter,
                notes = state.notes,
                folders = state.folders,
                trashCount = trashCount,
                onSelectFilter = { chosen ->
                    onSelectSectionFilter(chosen)
                    scope.launch { drawerState.close() }
                },
                onCreateRootFolder = {
                    scope.launch { drawerState.close() }
                    createFolderParent = true to null
                },
                onCreateSubFolder = { parent ->
                    scope.launch { drawerState.close() }
                    createFolderParent = true to parent
                },
                onRenameFolder = { folder ->
                    scope.launch { drawerState.close() }
                    renameTarget = folder
                },
                onChangeFolderColor = { folder ->
                    scope.launch { drawerState.close() }
                    colorTarget = folder
                },
                onTrashFolder = { folder ->
                    onTrashFolder(folder.id)
                },
            )
        },
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                if (!isTrash) {
                    FloatingActionButton(
                        onClick = { onNewNote(false) },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .testTag("notes_add_fab"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New note")
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Google Keep floating pill search bar
                KeepSearchPillBar(
                    query = state.noteQuery,
                    isGridView = state.notesGridView,
                    isSyncing = state.isSyncing,
                    pendingCount = state.pendingSyncCount,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onQueryChange = onQueryChange,
                    onToggleGridView = onToggleGridView,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )

                // Active drawer filter chip or Trash notice bar
                if (activeFilterTitle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            border = glassBorder(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeFilterTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(onClick = { onSelectSectionFilter(NotesSectionFilter.All) }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear filter",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        if (isTrash && trashCount > 0) {
                            TextButton(
                                onClick = { showEmptyTrashDialog = true },
                                modifier = Modifier.testTag("notes_empty_trash_btn"),
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.BN) "খালি করুন" else "Empty",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Body: 2-column Staggered Grid (Google Keep default) OR single-column List
                val isEmptyAll = filtered.isEmpty() &&
                    (!isTrash || state.trashedFolders.isEmpty())

                if (isEmptyAll) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 24.dp),
                    ) {
                        IllustratedEmptyState(
                            title = when {
                                isTrash && lang == AppLanguage.BN -> "ট্র্যাশ খালি আছে"
                                isTrash -> "Trash is empty"
                                lang == AppLanguage.BN -> "কোনো নোট পাওয়া যায়নি"
                                else -> "No notes yet"
                            },
                            subtitle = when {
                                isTrash && lang == AppLanguage.BN -> "মুছে ফেলা নোট ও ফোল্ডার এখানে জমা থাকবে।"
                                isTrash -> "Deleted notes and folders appear here."
                                lang == AppLanguage.BN -> "নিচের + বাটনে চাপ দিয়ে নোট বা চেকলিস্ট তৈরি করুন।"
                                else -> "Tap + to create a note or checklist."
                            },
                            actionLabel = if (!isTrash) {
                                if (lang == AppLanguage.BN) "নতুন নোট লিখুন" else "New Note"
                            } else null,
                            onAction = if (!isTrash) ({ onNewNote(false) }) else null,
                            testTag = "notes_empty_add_button",
                        )
                    }
                } else if (state.notesGridView && !isTrash) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                KeepSectionLabel(if (lang == AppLanguage.BN) "পিন করা" else "PINNED")
                            }
                            staggeredItems(pinnedNotes, key = { "pin_${it.id}" }) { note ->
                                KeepNoteCard(
                                    note = note,
                                    folderLabel = folderBreadcrumbPath(note.folderId, state.folders),
                                    folderColor = note.folderId?.let { effectiveFolderColor(it, state.folders) },
                                    inTrash = false,
                                    onClick = { onOpenNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleChecklistLine = { line -> onToggleChecklistLine(note, line) },
                                    onMoveToFolder = { moveOrCopyTarget = note to false },
                                    onCopyToFolder = { moveOrCopyTarget = note to true },
                                    onTrash = { onTrashNote(note.id) },
                                    onRestore = { onRestoreNote(note.id) },
                                    onDeleteForever = { onDeleteNoteForever(note.id) },
                                )
                            }
                        }
                        if (otherNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    KeepSectionLabel(
                                        if (lang == AppLanguage.BN) "অন্যান্য" else "OTHERS",
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                            staggeredItems(otherNotes, key = { "note_${it.id}" }) { note ->
                                KeepNoteCard(
                                    note = note,
                                    folderLabel = folderBreadcrumbPath(note.folderId, state.folders),
                                    folderColor = note.folderId?.let { effectiveFolderColor(it, state.folders) },
                                    inTrash = false,
                                    onClick = { onOpenNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleChecklistLine = { line -> onToggleChecklistLine(note, line) },
                                    onMoveToFolder = { moveOrCopyTarget = note to false },
                                    onCopyToFolder = { moveOrCopyTarget = note to true },
                                    onTrash = { onTrashNote(note.id) },
                                    onRestore = { onRestoreNote(note.id) },
                                    onDeleteForever = { onDeleteNoteForever(note.id) },
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isTrash && state.trashedFolders.isNotEmpty()) {
                            item {
                                KeepSectionLabel(if (lang == AppLanguage.BN) "মুছে ফেলা ফোল্ডার" else "TRASHED FOLDERS")
                            }
                            items(state.trashedFolders, key = { "tf_${it.id}" }) { folder ->
                                TrashMetaRow(
                                    icon = Icons.Outlined.Folder,
                                    title = folder.name,
                                    subtitle = if (lang == AppLanguage.BN) "ফোল্ডার" else "Folder",
                                    onRestore = { onRestoreFolder(folder.id) },
                                    onDeleteForever = { onDeleteFolderForever(folder.id) },
                                )
                            }
                        }
                        if (pinnedNotes.isNotEmpty()) {
                            item {
                                KeepSectionLabel(if (lang == AppLanguage.BN) "পিন করা" else "PINNED")
                            }
                            items(pinnedNotes, key = { "lpin_${it.id}" }) { note ->
                                KeepNoteCard(
                                    note = note,
                                    folderLabel = folderBreadcrumbPath(note.folderId, state.folders),
                                    folderColor = note.folderId?.let { effectiveFolderColor(it, state.folders) },
                                    inTrash = false,
                                    onClick = { onOpenNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleChecklistLine = { line -> onToggleChecklistLine(note, line) },
                                    onMoveToFolder = { moveOrCopyTarget = note to false },
                                    onCopyToFolder = { moveOrCopyTarget = note to true },
                                    onTrash = { onTrashNote(note.id) },
                                    onRestore = { onRestoreNote(note.id) },
                                    onDeleteForever = { onDeleteNoteForever(note.id) },
                                )
                            }
                        }
                        if (otherNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty() || (isTrash && state.trashedFolders.isNotEmpty())) {
                                item {
                                    KeepSectionLabel(
                                        when {
                                            isTrash && lang == AppLanguage.BN -> "মুছে ফেলা নোট"
                                            isTrash -> "TRASHED NOTES"
                                            lang == AppLanguage.BN -> "অন্যান্য"
                                            else -> "OTHERS"
                                        },
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                            items(otherNotes, key = { "lnote_${it.id}" }) { note ->
                                KeepNoteCard(
                                    note = note,
                                    folderLabel = folderBreadcrumbPath(note.folderId, state.folders),
                                    folderColor = note.folderId?.let { effectiveFolderColor(it, state.folders) },
                                    inTrash = isTrash,
                                    onClick = { onOpenNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleChecklistLine = { line -> onToggleChecklistLine(note, line) },
                                    onMoveToFolder = { moveOrCopyTarget = note to false },
                                    onCopyToFolder = { moveOrCopyTarget = note to true },
                                    onTrash = { onTrashNote(note.id) },
                                    onRestore = { onRestoreNote(note.id) },
                                    onDeleteForever = { onDeleteNoteForever(note.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    createFolderParent?.let { (_, parent) ->
        val inheritedKey = parent?.let { effectiveFolderColorKey(it.id, state.folders) } ?: "teal"
        FolderFormDialog(
            title = if (parent != null) {
                if (lang == AppLanguage.BN) "‘${parent.name}’-এ নতুন সাবফোল্ডার" else "New subfolder in ${parent.name}"
            } else {
                if (lang == AppLanguage.BN) "নতুন ফোল্ডার তৈরি করুন" else "Create folder"
            },
            initialColorKey = inheritedKey,
            showColorPicker = parent == null,
            inheritedNote = if (parent != null) {
                if (lang == AppLanguage.BN) {
                    "সাবফোল্ডারটি স্বয়ংক্রিয়ভাবে ‘${parent.name}’-এর রঙ ধারণ করবে"
                } else {
                    "Inherits ${parent.name}'s solid color"
                }
            } else null,
            confirmLabel = if (lang == AppLanguage.BN) "তৈরি করুন" else "Create",
            onDismiss = { createFolderParent = null },
            onConfirm = { name, chosenColor ->
                onCreateFolder(name, parent?.id, if (parent != null) inheritedKey else chosenColor)
                createFolderParent = null
            },
        )
    }

    renameTarget?.let { target ->
        FolderFormDialog(
            title = if (lang == AppLanguage.BN) "ফোল্ডারের নাম বদলান" else "Rename folder",
            initialName = target.name,
            initialColorKey = effectiveFolderColorKey(target.id, state.folders),
            showColorPicker = false,
            confirmLabel = if (lang == AppLanguage.BN) "সংরক্ষণ" else "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { newName, _ ->
                onRenameFolder(target, newName)
                renameTarget = null
            },
        )
    }

    colorTarget?.let { target ->
        FolderColorPickerDialog(
            folderName = target.name,
            initialColorKey = effectiveFolderColorKey(target.id, state.folders),
            onDismiss = { colorTarget = null },
            onConfirm = { newColor ->
                onUpdateFolderColor(target.id, newColor)
                colorTarget = null
            },
        )
    }

    moveOrCopyTarget?.let { (targetNote, isCopy) ->
        FolderPickerSheet(
            folders = state.folders,
            selectedFolderId = targetNote.folderId,
            title = when {
                isCopy && lang == AppLanguage.BN -> "কোন ফোল্ডারে কপি করবেন?"
                isCopy -> "Copy note to folder"
                lang == AppLanguage.BN -> "কোন ফোল্ডারে মুভ করবেন?"
                else -> "Move note to folder"
            },
            onDismiss = { moveOrCopyTarget = null },
            onSelect = { chosenFolderId ->
                if (isCopy) {
                    onCopyNoteToFolder(targetNote.id, chosenFolderId)
                } else {
                    onMoveNoteToFolder(targetNote.id, chosenFolderId)
                }
                moveOrCopyTarget = null
            },
        )
    }

    if (showEmptyTrashDialog) {
        ConfirmEmptyTrashDialog(
            onDismiss = { showEmptyTrashDialog = false },
            onConfirm = {
                showEmptyTrashDialog = false
                onEmptyAllTrash()
            },
        )
    }
}

@Composable
private fun KeepSearchPillBar(
    query: String,
    isGridView: Boolean,
    isSyncing: Boolean,
    pendingCount: Int,
    onMenuClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleGridView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    val placeholderText = when (lang) {
        AppLanguage.BN -> "নোট খুঁজুন…"
        AppLanguage.FR -> "Rechercher…"
        AppLanguage.EN -> "Search your notes"
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = glassBorder(highlighted = true),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .softNeumorphicShadow(
                cornerRadius = 26.dp,
                depth = 3.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("notes_drawer_button"),
            ) {
                Icon(
                    Icons.Rounded.Menu,
                    contentDescription = "Folders menu",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholderText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notes_search_input"),
                )
            }

            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }

            IconButton(
                onClick = onToggleGridView,
                modifier = Modifier.testTag("notes_view_toggle"),
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                    contentDescription = if (isGridView) "List view" else "Grid view",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedSyncPulseDot(
                    color = if (isSyncing || pendingCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    active = isSyncing,
                    size = 8.dp,
                )
            }
        }
    }
}

@Composable
private fun KeepSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun TrashMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = glassBorder(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRestore) {
                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDeleteForever) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete forever", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
