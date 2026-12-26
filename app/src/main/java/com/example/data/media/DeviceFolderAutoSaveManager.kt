package com.example.data.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class WatchedMediaFolder(
    val treeUri: String,
    val displayName: String,
    val autoSaveEnabled: Boolean = true,
    val lastSyncedAt: Long? = null,
    val savedCount: Int = 0,
    val deviceItemCount: Int = 0,
)

data class DeviceMediaDocument(
    val docId: String,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
)

data class AutoSaveSyncResult(
    val newlySavedCount: Int = 0,
    val totalDeviceMediaCount: Int = 0,
    val foldersSynced: Int = 0,
    val failedFolders: Int = 0,
)

object DeviceFolderAutoSaveManager {

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "dng")
    private val videoExtensions = setOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi", "ts")

    fun tryTakePersistableReadPermission(context: Context, treeUri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    fun tryReleasePersistableReadPermission(context: Context, treeUri: Uri) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    fun extractFolderDisplayName(context: Context, treeUri: Uri): String {
        val fromProvider = runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
        if (!fromProvider.isNullOrBlank()) return fromProvider

        return fallbackFolderNameFromDocId(
            runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: treeUri.lastPathSegment
                ?: "Device Folder"
        )
    }

    fun fallbackFolderNameFromDocId(rawId: String): String {
        val cleaned = Uri.decode(rawId).substringAfter(':').trim('/')
        return cleaned.substringAfterLast('/').ifBlank { "Device Folder" }
    }

    fun listMediaDocuments(
        context: Context,
        treeUri: Uri,
        maxDepth: Int = 2,
    ): List<DeviceMediaDocument> {
        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()

        val result = ArrayList<DeviceMediaDocument>()
        val queue = ArrayDeque<Pair<String, Int>>()
        val visited = HashSet<String>()
        queue.add(rootDocId to 0)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        while (queue.isNotEmpty()) {
            val (currentDocId, depth) = queue.removeFirst()
            if (!visited.add(currentDocId)) continue

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        if (childId.isNullOrBlank()) continue
                        val displayName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                            ?.takeIf { it.isNotBlank() } ?: "media_${childId.hashCode()}"
                        val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null).orEmpty()
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < maxDepth) {
                                queue.add(childId to (depth + 1))
                            }
                        } else if (isMediaDocument(displayName, mime)) {
                            val resolvedMime = resolveMediaMimeType(displayName, mime)
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            result.add(
                                DeviceMediaDocument(
                                    docId = childId,
                                    uri = docUri,
                                    displayName = displayName,
                                    mimeType = resolvedMime,
                                    sizeBytes = size,
                                    lastModified = lastMod,
                                )
                            )
                        }
                    }
                }
            }
        }

        return result.sortedByDescending { it.lastModified }
    }

    fun isMediaDocument(displayName: String, mimeType: String): Boolean {
        val m = mimeType.lowercase(Locale.ROOT)
        if (m.startsWith("image/") || m.startsWith("video/")) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in imageExtensions || ext in videoExtensions
    }

    fun resolveMediaMimeType(displayName: String, mimeType: String): String {
        val m = mimeType.lowercase(Locale.ROOT)
        if (m.startsWith("image/") || m.startsWith("video/")) return m
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"
            "bmp" -> "image/bmp"
            "dng" -> "image/x-adobe-dng"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "avi" -> "video/x-msvideo"
            in videoExtensions -> "video/mp4"
            else -> "image/jpeg"
        }
    }

    fun buildSourceKey(doc: DeviceMediaDocument): String =
        buildSourceKey(doc.docId, doc.sizeBytes, doc.lastModified)

    fun buildSourceKey(docId: String, sizeBytes: Long, lastModified: Long): String =
        "$docId|$sizeBytes|$lastModified"

    fun encodeFoldersJson(folders: List<WatchedMediaFolder>): String {
        val arr = JSONArray()
        for (folder in folders) {
            arr.put(
                JSONObject().apply {
                    put("treeUri", folder.treeUri)
                    put("displayName", folder.displayName)
                    put("autoSaveEnabled", folder.autoSaveEnabled)
                    put("lastSyncedAt", folder.lastSyncedAt ?: 0L)
                    put("savedCount", folder.savedCount)
                    put("deviceItemCount", folder.deviceItemCount)
                }
            )
        }
        return arr.toString()
    }

    fun decodeFoldersJson(raw: String?): List<WatchedMediaFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("treeUri").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("displayName").ifBlank { "Device Folder" }
                    val lastSynced = obj.optLong("lastSyncedAt", 0L).takeIf { it > 0L }
                    add(
                        WatchedMediaFolder(
                            treeUri = uri,
                            displayName = name,
                            autoSaveEnabled = obj.optBoolean("autoSaveEnabled", true),
                            lastSyncedAt = lastSynced,
                            savedCount = obj.optInt("savedCount", 0),
                            deviceItemCount = obj.optInt("deviceItemCount", 0),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
