package com.example.data.media

import com.example.data.local.DriveItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class DuplicateMediaGroup(
    val sha256: String,
    val sizeBytes: Long,
    val items: List<DriveItemEntity>,
) {
    val extraCopiesCount: Int get() = (items.size - 1).coerceAtLeast(0)
    val reclaimableBytes: Long get() = sizeBytes * extraCopiesCount
    val recommendedKeepId: Long get() = items.firstOrNull()?.id ?: -1L
}

object MediaDeduplicator {
    private val hashCache = ConcurrentHashMap<String, String>()

    fun computeSha256(file: File): String? {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val cacheKey = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        hashCache[cacheKey]?.let { return it }

        val digestHex = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()

        if (digestHex != null) {
            hashCache[cacheKey] = digestHex
        }
        return digestHex
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    fun findExistingDuplicate(
        candidateFile: File,
        existingItems: List<DriveItemEntity>,
    ): DriveItemEntity? {
        val candidateSize = candidateFile.length()
        if (candidateSize <= 0L) return null
        val sameSizeCandidates = existingItems.filter { it.sizeBytes == candidateSize }
        if (sameSizeCandidates.isEmpty()) return null

        val candidateHash = computeSha256(candidateFile) ?: return null
        for (existing in sameSizeCandidates) {
            val existingFile = File(existing.localPath)
            if (!existingFile.exists()) continue
            val existingHash = computeSha256(existingFile)
            if (existingHash == candidateHash) return existing
        }
        return null
    }

    suspend fun findDuplicateGroups(
        mediaItems: List<DriveItemEntity>,
    ): List<DuplicateMediaGroup> = withContext(Dispatchers.IO) {
        val validItems = mediaItems.filter { item ->
            (item.fileType == "image" || item.fileType == "video" || item.fileType == "scan") &&
                item.sizeBytes > 0L
        }
        if (validItems.size < 2) return@withContext emptyList()

        // Fast pre-filter: only hash files that share the exact same byte size
        val bySize = validItems.groupBy { item ->
            val file = File(item.localPath)
            if (file.exists() && file.isFile) file.length() else item.sizeBytes
        }

        val groups = ArrayList<DuplicateMediaGroup>()
        for ((size, sameSizeList) in bySize) {
            if (sameSizeList.size < 2 || size <= 0L) continue
            val byHash = LinkedHashMap<String, MutableList<DriveItemEntity>>()
            for (item in sameSizeList) {
                val hash = computeSha256(File(item.localPath)) ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(item)
            }
            for ((hash, duplicates) in byHash) {
                if (duplicates.size >= 2) {
                    val sorted = duplicates.sortedWith(
                        compareByDescending<DriveItemEntity> { it.isStarred }
                            .thenBy { it.createdAt }
                            .thenBy { it.id }
                    )
                    groups.add(
                        DuplicateMediaGroup(
                            sha256 = hash,
                            sizeBytes = size,
                            items = sorted,
                        )
                    )
                }
            }
        }

        groups.sortedByDescending { it.reclaimableBytes }
    }

    fun clearCache() {
        hashCache.clear()
    }
}
