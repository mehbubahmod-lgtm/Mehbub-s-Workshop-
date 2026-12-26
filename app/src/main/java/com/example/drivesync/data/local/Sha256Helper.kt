package com.example.drivesync.data.local

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object Sha256Helper {

    fun computeSha256(file: File): String {
        require(file.exists() && file.isFile) {
            "File does not exist: ${file.absolutePath}"
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte)
        }
    }

    /**
     * Returns true when [existing] already represents the exact file content on disk
     * and has been synced to Google Drive, so uploading can be skipped.
     */
    fun isUnchangedSynced(
        file: File,
        computedSha256: String,
        existing: SyncEntity?,
    ): Boolean {
        if (existing == null) return false
        return existing.status == SyncStatus.SYNCED &&
            !existing.driveFileId.isNullOrBlank() &&
            existing.sizeBytes == file.length() &&
            existing.sha256.equals(computedSha256, ignoreCase = true)
    }
}
