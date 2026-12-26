package com.example.data.sync

import com.example.data.local.DriveFolderEntity
import com.example.data.local.DriveItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.scan.ScanPdfPipeline
import org.json.JSONArray
import org.json.JSONObject

data class ManifestScanFolder(
    val syncUuid: String,
    val name: String,
    val parentUuid: String?,
    val colorKey: String,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val googleDriveFileId: String?,
    val updatedAt: Long,
)

data class ManifestScanDoc(
    val syncUuid: String,
    val title: String,
    val detectedTitle: String,
    val filterMode: String,
    val pageCount: Int,
    val pdfSizeBytes: Long,
    val folderUuid: String?,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val googleDriveFileId: String?,
    val updatedAt: Long,
)

data class ManifestDriveFolder(
    val syncUuid: String,
    val name: String,
    val parentUuid: String?,
    val colorKey: String,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val googleDriveFileId: String?,
    val updatedAt: Long,
)

data class ManifestNote(
    val syncUuid: String,
    val title: String,
    val content: String,
    val category: String,
    val colorKey: String,
    val isPinned: Boolean,
    val isChecklist: Boolean,
    val folderUuid: String?,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val googleDriveFileId: String?,
    val updatedAt: Long,
)

data class ManifestDriveItem(
    val syncUuid: String,
    val name: String,
    val mimeType: String,
    val fileType: String,
    val sizeBytes: Long,
    val folderUuid: String?,
    val sourceApp: String,
    val isStarred: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val googleDriveFileId: String?,
    val updatedAt: Long,
)

data class SyncManifestSnapshot(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val scanFolders: List<ManifestScanFolder> = emptyList(),
    val scans: List<ManifestScanDoc> = emptyList(),
    val driveFolders: List<ManifestDriveFolder> = emptyList(),
    val notes: List<ManifestNote> = emptyList(),
    val driveItems: List<ManifestDriveItem> = emptyList(),
)

object SyncManifestCodec {

    fun encode(
        scanFolders: List<ScanFolderEntity>,
        scans: List<ScanDocumentEntity>,
        driveFolders: List<DriveFolderEntity>,
        notes: List<NoteEntity>,
        driveItems: List<DriveItemEntity>,
        exportedAt: Long = System.currentTimeMillis(),
    ): String {
        val scanFolderUuidById = scanFolders.associate { it.id to it.syncUuid }
        val driveFolderUuidById = driveFolders.associate { it.id to it.syncUuid }

        val root = JSONObject().apply {
            put("version", 2)
            put("app", GoogleDriveSyncManager.ROOT_FOLDER_NAME)
            put("exportedAt", exportedAt)
            put("scanFolders", JSONArray().apply {
                scanFolders.forEach { sf ->
                    put(JSONObject().apply {
                        put("syncUuid", sf.syncUuid)
                        put("name", sf.name)
                        put("parentUuid", sf.parentId?.let { scanFolderUuidById[it] } ?: JSONObject.NULL)
                        put("colorKey", sf.colorKey)
                        put("isTrashed", sf.isTrashed)
                        put("trashedAt", sf.trashedAt ?: JSONObject.NULL)
                        put("googleDriveFileId", sf.googleDriveFileId ?: JSONObject.NULL)
                        put("updatedAt", sf.updatedAt)
                    })
                }
            })
            put("scans", JSONArray().apply {
                scans.forEach { sc ->
                    put(JSONObject().apply {
                        put("syncUuid", sc.syncUuid)
                        put("title", ScanPdfPipeline.normalizePdfFileName(sc.title))
                        put("detectedTitle", sc.detectedTitle)
                        put("filterMode", sc.filterMode)
                        put("pageCount", sc.pageCount)
                        put("pdfSizeBytes", sc.pdfSizeBytes)
                        put("folderUuid", sc.folderId?.let { scanFolderUuidById[it] } ?: JSONObject.NULL)
                        put("isTrashed", sc.isTrashed)
                        put("trashedAt", sc.trashedAt ?: JSONObject.NULL)
                        put("googleDriveFileId", sc.googleDriveFileId ?: JSONObject.NULL)
                        put("updatedAt", sc.updatedAt)
                    })
                }
            })
            put("driveFolders", JSONArray().apply {
                driveFolders.forEach { df ->
                    put(JSONObject().apply {
                        put("syncUuid", df.syncUuid)
                        put("name", df.name)
                        put("parentUuid", df.parentId?.let { driveFolderUuidById[it] } ?: JSONObject.NULL)
                        put("colorKey", df.colorKey)
                        put("isTrashed", df.isTrashed)
                        put("trashedAt", df.trashedAt ?: JSONObject.NULL)
                        put("googleDriveFileId", df.googleDriveFileId ?: JSONObject.NULL)
                        put("updatedAt", df.updatedAt)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("syncUuid", n.syncUuid)
                        put("title", n.title)
                        put("content", n.content)
                        put("category", n.category)
                        put("colorKey", n.colorKey)
                        put("isPinned", n.isPinned)
                        put("isChecklist", n.isChecklist)
                        put("folderUuid", n.folderId?.let { driveFolderUuidById[it] } ?: JSONObject.NULL)
                        put("isTrashed", n.isTrashed)
                        put("trashedAt", n.trashedAt ?: JSONObject.NULL)
                        put("googleDriveFileId", n.googleDriveFileId ?: JSONObject.NULL)
                        put("updatedAt", n.updatedAt)
                    })
                }
            })
            put("driveItems", JSONArray().apply {
                driveItems.forEach { di ->
                    put(JSONObject().apply {
                        put("syncUuid", di.syncUuid)
                        put("name", di.name)
                        put("mimeType", di.mimeType)
                        put("fileType", di.fileType)
                        put("sizeBytes", di.sizeBytes)
                        put("folderUuid", di.folderId?.let { driveFolderUuidById[it] } ?: JSONObject.NULL)
                        put("sourceApp", di.sourceApp)
                        put("isStarred", di.isStarred)
                        put("isTrashed", di.isTrashed)
                        put("trashedAt", di.trashedAt ?: JSONObject.NULL)
                        put("googleDriveFileId", di.googleDriveFileId ?: JSONObject.NULL)
                        put("updatedAt", di.updatedAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): SyncManifestSnapshot? = runCatching {
        val obj = JSONObject(rawJson)
        val scanFoldersArr = obj.optJSONArray("scanFolders") ?: JSONArray()
        val scansArr = obj.optJSONArray("scans") ?: JSONArray()
        val driveFoldersArr = obj.optJSONArray("driveFolders") ?: JSONArray()
        val notesArr = obj.optJSONArray("notes") ?: JSONArray()
        val driveItemsArr = obj.optJSONArray("driveItems") ?: JSONArray()

        val scanFolders = buildList {
            for (i in 0 until scanFoldersArr.length()) {
                val it = scanFoldersArr.optJSONObject(i) ?: continue
                val uuid = it.optString("syncUuid").takeIf { s -> s.isNotBlank() } ?: continue
                add(
                    ManifestScanFolder(
                        syncUuid = uuid,
                        name = it.optString("name", "Scans"),
                        parentUuid = it.optNullableString("parentUuid"),
                        colorKey = it.optString("colorKey", "indigo"),
                        isTrashed = it.optBoolean("isTrashed", false),
                        trashedAt = it.optNullableLong("trashedAt"),
                        googleDriveFileId = it.optNullableString("googleDriveFileId"),
                        updatedAt = it.optLong("updatedAt", 0L),
                    )
                )
            }
        }

        val scans = buildList {
            for (i in 0 until scansArr.length()) {
                val it = scansArr.optJSONObject(i) ?: continue
                val uuid = it.optString("syncUuid").takeIf { s -> s.isNotBlank() } ?: continue
                add(
                    ManifestScanDoc(
                        syncUuid = uuid,
                        title = ScanPdfPipeline.normalizePdfFileName(it.optString("title", "Scan.pdf")),
                        detectedTitle = it.optString("detectedTitle", ""),
                        filterMode = it.optString("filterMode", "enhanced"),
                        pageCount = it.optInt("pageCount", 1).coerceAtLeast(1),
                        pdfSizeBytes = it.optLong("pdfSizeBytes", 0L),
                        folderUuid = it.optNullableString("folderUuid"),
                        isTrashed = it.optBoolean("isTrashed", false),
                        trashedAt = it.optNullableLong("trashedAt"),
                        googleDriveFileId = it.optNullableString("googleDriveFileId"),
                        updatedAt = it.optLong("updatedAt", 0L),
                    )
                )
            }
        }

        val driveFolders = buildList {
            for (i in 0 until driveFoldersArr.length()) {
                val it = driveFoldersArr.optJSONObject(i) ?: continue
                val uuid = it.optString("syncUuid").takeIf { s -> s.isNotBlank() } ?: continue
                add(
                    ManifestDriveFolder(
                        syncUuid = uuid,
                        name = it.optString("name", "Folder"),
                        parentUuid = it.optNullableString("parentUuid"),
                        colorKey = it.optString("colorKey", "teal"),
                        isTrashed = it.optBoolean("isTrashed", false),
                        trashedAt = it.optNullableLong("trashedAt"),
                        googleDriveFileId = it.optNullableString("googleDriveFileId"),
                        updatedAt = it.optLong("updatedAt", 0L),
                    )
                )
            }
        }

        val notes = buildList {
            for (i in 0 until notesArr.length()) {
                val it = notesArr.optJSONObject(i) ?: continue
                val uuid = it.optString("syncUuid").takeIf { s -> s.isNotBlank() } ?: continue
                add(
                    ManifestNote(
                        syncUuid = uuid,
                        title = it.optString("title", ""),
                        content = it.optString("content", ""),
                        category = it.optString("category", "সাধারণ"),
                        colorKey = it.optString("colorKey", "ivory"),
                        isPinned = it.optBoolean("isPinned", false),
                        isChecklist = it.optBoolean("isChecklist", false),
                        folderUuid = it.optNullableString("folderUuid"),
                        isTrashed = it.optBoolean("isTrashed", false),
                        trashedAt = it.optNullableLong("trashedAt"),
                        googleDriveFileId = it.optNullableString("googleDriveFileId"),
                        updatedAt = it.optLong("updatedAt", 0L),
                    )
                )
            }
        }

        val driveItems = buildList {
            for (i in 0 until driveItemsArr.length()) {
                val it = driveItemsArr.optJSONObject(i) ?: continue
                val uuid = it.optString("syncUuid").takeIf { s -> s.isNotBlank() } ?: continue
                add(
                    ManifestDriveItem(
                        syncUuid = uuid,
                        name = it.optString("name", "File"),
                        mimeType = it.optString("mimeType", "application/octet-stream"),
                        fileType = it.optString("fileType", "other"),
                        sizeBytes = it.optLong("sizeBytes", 0L),
                        folderUuid = it.optNullableString("folderUuid"),
                        sourceApp = it.optString("sourceApp", "drive"),
                        isStarred = it.optBoolean("isStarred", false),
                        isTrashed = it.optBoolean("isTrashed", false),
                        trashedAt = it.optNullableLong("trashedAt"),
                        googleDriveFileId = it.optNullableString("googleDriveFileId"),
                        updatedAt = it.optLong("updatedAt", 0L),
                    )
                )
            }
        }

        SyncManifestSnapshot(
            version = obj.optInt("version", 1),
            exportedAt = obj.optLong("exportedAt", 0L),
            scanFolders = scanFolders,
            scans = scans,
            driveFolders = driveFolders,
            notes = notes,
            driveItems = driveItems,
        )
    }.getOrNull()

    fun <T> topologicalSortFolders(
        folders: List<T>,
        keySelector: (T) -> String,
        parentKeySelector: (T) -> String?,
    ): List<T> {
        val remaining = folders.toMutableList()
        val resolved = mutableSetOf<String>()
        val result = mutableListOf<T>()
        val allKeys = folders.map(keySelector).toSet()

        while (remaining.isNotEmpty()) {
            val iter = remaining.iterator()
            var progressed = false
            while (iter.hasNext()) {
                val item = iter.next()
                val parent = parentKeySelector(item)
                if (parent == null || parent in resolved || parent !in allKeys) {
                    result.add(item)
                    resolved.add(keySelector(item))
                    iter.remove()
                    progressed = true
                }
            }
            if (!progressed) {
                result.addAll(remaining)
                break
            }
        }
        return result
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (isNull(key)) return null
        return optLong(key, -1L).takeIf { it >= 0L }
    }
}
