package com.example.drivesync.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class DriveQuotaExceededException(message: String) : IllegalStateException(message)
class DriveAuthException(message: String) : IllegalStateException(message)

class AppFolderManager(
    private val tokenProvider: TokenProvider,
    private val folderName: String = DEFAULT_APP_FOLDER_NAME,
    private val client: OkHttpClient = defaultClient(),
) {

    private val mutex = Mutex()
    @Volatile
    private var cachedFolderId: String? = null

    fun invalidateCache() {
        cachedFolderId = null
    }

    suspend fun getOrCreateAppFolderId(): String = withContext(Dispatchers.IO) {
        cachedFolderId?.let { return@withContext it }
        mutex.withLock {
            cachedFolderId?.let { return@withContext it }
            var token = tokenProvider.getAccessToken()
            require(token.isNotBlank()) { "Google Drive access token is empty." }

            val foundId = findFolderId(token) ?: run {
                createFolder(token)
            }
            if (foundId != null) {
                cachedFolderId = foundId
                return@withContext foundId
            }

            // Refresh once if token was expired/invalid
            token = tokenProvider.refreshAccessToken()
                ?: throw DriveAuthException("Google Drive authorization expired.")
            val retriedId = findFolderId(token) ?: createFolder(token)
                ?: throw IllegalStateException("Failed to find or create app folder '$folderName' in Google Drive.")
            cachedFolderId = retriedId
            retriedId
        }
    }

    private fun findFolderId(accessToken: String): String? {
        val escapedName = folderName.replace("\\", "\\\\").replace("'", "\\'")
        val query = "name = '$escapedName' and mimeType = '$FOLDER_MIME' and trashed = false"
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val url = "$FILES_ENDPOINT?q=$encodedQ&spaces=drive&fields=files(id,name)&pageSize=5"

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401) return null
            if (response.code == 403 && DriveErrorParser.isStorageQuotaExceeded(body)) {
                throw DriveQuotaExceededException(DriveErrorParser.extractMessage(body))
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Drive folder lookup failed (HTTP ${response.code}): ${DriveErrorParser.extractMessage(body)}")
            }
            val files = JSONObject(body).optJSONArray("files") ?: return null
            if (files.length() == 0) return null
            return files.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
        }
    }

    private fun createFolder(accessToken: String): String? {
        val payload = JSONObject().apply {
            put("name", folderName)
            put("mimeType", FOLDER_MIME)
        }.toString()

        val request = Request.Builder()
            .url("$FILES_ENDPOINT?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401) return null
            if (response.code == 403 && DriveErrorParser.isStorageQuotaExceeded(body)) {
                throw DriveQuotaExceededException(DriveErrorParser.extractMessage(body))
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Drive folder creation failed (HTTP ${response.code}): ${DriveErrorParser.extractMessage(body)}")
            }
            return JSONObject(body).optString("id").takeIf { it.isNotBlank() }
        }
    }

    companion object {
        const val DEFAULT_APP_FOLDER_NAME = "মেহবুবের কর্মশালাDriveSync"
        private const val FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

internal object DriveErrorParser {
    fun isStorageQuotaExceeded(rawBody: String): Boolean {
        if (rawBody.isBlank()) return false
        val json = runCatching { JSONObject(rawBody) }.getOrNull()
        val errorObj = json?.optJSONObject("error")
        val errorsArray = errorObj?.optJSONArray("errors")
        if (errorsArray != null) {
            for (i in 0 until errorsArray.length()) {
                val reason = errorsArray.optJSONObject(i)?.optString("reason").orEmpty()
                if (reason.equals("storageQuotaExceeded", ignoreCase = true) ||
                    reason.equals("teamDriveFileLimitExceeded", ignoreCase = true)
                ) {
                    return true
                }
            }
        }
        val msg = errorObj?.optString("message").orEmpty()
        return rawBody.contains("storageQuotaExceeded", ignoreCase = true) ||
            msg.contains("storage quota", ignoreCase = true)
    }

    fun extractMessage(rawBody: String): String {
        if (rawBody.isBlank()) return "Empty response"
        val json = runCatching { JSONObject(rawBody) }.getOrNull() ?: return rawBody.take(200)
        return json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: rawBody.take(200)
    }
}
