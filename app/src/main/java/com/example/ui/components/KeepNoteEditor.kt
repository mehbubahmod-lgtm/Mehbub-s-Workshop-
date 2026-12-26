package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DriveFolderEntity
import com.example.data.local.NoteEntity
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.MonoEmerald10
import java.io.File

private fun normalizeLineBreaks(text: String): String {
    if (!text.contains('\r') && !text.contains('\u2028') && !text.contains('\u2029')) {
        return text
    }
    return text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace('\u2028', '\n')
        .replace('\u2029', '\n')
}

private fun mappedOffset(raw: String, originalOffset: Int): Int {
    val clamped = originalOffset.coerceIn(0, raw.length)
    var out = 0
    var i = 0
    while (i < clamped) {
        if (raw[i] == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') {
            out++
            i += 2
        } else {
            out++
            i++
        }
    }
    return out
}

/**
 * Normalizes external pasted line separators (\r\n, \r, \u2028, \u2029) to \n in O(n)
 * only when needed, keeping normal typing zero-allocation and cursor offsets accurate.
 */
private val NormalizeLineBreaksTransformation = InputTransformation {
    val current = asCharSequence()
    var needsNormalize = false
    for (idx in 0 until current.length) {
        val ch = current[idx]
        if (ch == '\r' || ch == '\u2028' || ch == '\u2029') {
            needsNormalize = true
            break
        }
    }
    if (needsNormalize) {
        val raw = current.toString()
        val normalized = normalizeLineBreaks(raw)
        val newStart = mappedOffset(raw, selection.start).coerceIn(0, normalized.length)
        val newEnd = mappedOffset(raw, selection.end).coerceIn(0, normalized.length)
        replace(0, length, normalized)
        selection = TextRange(newStart, newEnd)
    }
}

@Composable
fun KeepNoteEditorScreen(
    note: NoteEntity,
    folders: List<DriveFolderEntity>,
    onImportPhotos: (uris: List<Uri>, onImported: (List<String>) -> Unit) -> Unit,
    onBackAndAutoSave: (
        title: String,
        content: String,
        category: String,
        colorKey: String,
        isPinned: Boolean,
        isChecklist: Boolean,
        folderId: Long?,
        photoPaths: String,
    ) -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    val lang = LocalAppLanguage.current

    // Separate Title and Body TextFieldState instances with native internal scrolling:
    // - Eliminates VisualTransformation relayout/clipping bugs on large external pastes
    // - Keeps the body editor bounded to screen height (avoids huge HWUI layer overflow)
    // - Avoids outer verticalScroll fighting IME BringIntoView/cursor relocation
    val initialTitle = remember(note.id) { normalizeLineBreaks(note.title) }
    val initialBody = remember(note.id) { normalizeLineBreaks(note.content) }

    val titleState = rememberTextFieldState(initialText = initialTitle)
    val bodyState = rememberTextFieldState(initialText = initialBody)
    val bodyScrollState = rememberScrollState()
    val bodyFocusRequester = remember { FocusRequester() }

    // If the user pastes multi-line text into the title field, seamlessly split line 1
    // as the title and move the remaining lines into the scrollable body editor.
    LaunchedEffect(titleState, bodyState) {
        snapshotFlow { titleState.text.toString() }.collect { currentTitle ->
            val nlIndex = currentTitle.indexOf('\n')
            if (nlIndex >= 0) {
                val firstLine = currentTitle.substring(0, nlIndex).trimEnd()
                val overflow = currentTitle.substring(nlIndex + 1)
                titleState.edit {
                    replace(0, length, firstLine)
                    selection = TextRange(firstLine.length)
                }
                if (overflow.isNotEmpty()) {
                    bodyState.edit {
                        val prefix = if (length > 0 && !overflow.endsWith('\n')) "$overflow\n" else overflow
                        replace(0, 0, prefix)
                        selection = TextRange(prefix.length)
                    }
                }
                bodyFocusRequester.requestFocus()
            }
        }
    }

    var photoPaths by remember(note.id) { mutableStateOf(parseNotePhotoPaths(note.photoPaths)) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    val folderLabel = remember(note.folderId, folders, lang) {
        folderBreadcrumbPath(note.folderId, folders) ?: if (lang == AppLanguage.BN) "সব নোট" else "All Notes"
    }
    val folderColor = remember(note.folderId, folders) {
        note.folderId?.let { effectiveFolderColor(it, folders) }
    }

    val saveAndBack = {
        val rawTitle = normalizeLineBreaks(titleState.text.toString()).trimEnd()
        val rawBody = normalizeLineBreaks(bodyState.text.toString())
        val (resolvedTitle, resolvedBody) = if (rawTitle.isBlank() && rawBody.isNotBlank()) {
            val parts = rawBody.split('\n', limit = 2)
            parts.firstOrNull().orEmpty().trimEnd() to if (parts.size > 1) parts[1] else ""
        } else {
            rawTitle to rawBody
        }
        onBackAndAutoSave(
            resolvedTitle,
            resolvedBody,
            note.category,
            note.colorKey,
            note.isPinned,
            note.isChecklist,
            note.folderId,
            serializeNotePhotoPaths(photoPaths),
        )
    }

    BackHandler { saveAndBack() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPhotos(uris) { imported ->
                if (imported.isNotEmpty()) {
                    photoPaths = (photoPaths + imported).distinct()
                }
            }
        }
    }

    // Full-screen edge-to-edge borderless canvas (IME & system bar insets are handled by parent Scaffold)
    Surface(
        shape = RectangleShape,
        color = noteTintColor(note.colorKey),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal top bar: ONLY Back button + saving folder indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = saveAndBack,
                    modifier = Modifier.testTag("keep_editor_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = folderColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = folderLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Title input (capped visually to 3 lines so long headings never starve the body viewport)
            BasicTextField(
                state = titleState,
                readOnly = note.isTrashed,
                inputTransformation = NormalizeLineBreaksTransformation,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        if (titleState.text.isEmpty()) {
                            Text(
                                text = if (lang == AppLanguage.BN) "শিরোনাম" else "Title",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("keep_editor_title_input"),
            )

            // Body editor: owns its own bounded viewport and native TextFieldState scrollState
            // for silky-smooth rendering and scrolling of arbitrarily large pasted text blocks.
            BasicTextField(
                state = bodyState,
                readOnly = note.isTrashed,
                scrollState = bodyScrollState,
                inputTransformation = NormalizeLineBreaksTransformation,
                lineLimits = TextFieldLineLimits.MultiLine(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 25.sp,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        if (bodyState.text.isEmpty()) {
                            Text(
                                text = if (lang == AppLanguage.BN) "নোট লিখুন বা পেস্ট করুন..." else "Write or paste your note...",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 25.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .focusRequester(bodyFocusRequester)
                    .testTag("keep_editor_unified_input"),
            )

            // Attached photo strip pinned below the bounded body editor so photos never break text scrolling
            if (photoPaths.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(photoPaths, key = { it }) { path ->
                        val bmp = remember(path) {
                            val f = File(path)
                            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
                        }
                        if (bmp != null) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { previewPhotoPath = path },
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Attached photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (!note.isTrashed) {
                                    IconButton(
                                        onClick = { photoPaths = photoPaths - path },
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove photo",
                                                tint = MonoEmerald10,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Minimal bottom strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                if (note.isTrashed) {
                    IconButton(onClick = onRestore) {
                        Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDeleteForever) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete forever", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("keep_editor_add_photo_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = "Add photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    previewPhotoPath?.let { path ->
        val bmp = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
        if (bmp != null) {
            Dialog(
                onDismissRequest = { previewPhotoPath = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f))
                        .clickable { previewPhotoPath = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    IconButton(
                        onClick = { previewPhotoPath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = MonoEmerald10)
                    }
                }
            }
        }
    }
}
