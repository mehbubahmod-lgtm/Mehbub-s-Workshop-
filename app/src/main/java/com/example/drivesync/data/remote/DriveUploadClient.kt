package com.example.drivesync.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface UploadResult {
    data class Success(val driveFileId: String) : UploadResult
    data class QuotaExceeded(val message: String) : UploadResult
    data class Conflict(val message: String) : UploadResult
    data class Unauthorized(val message: String) : UploadResult
    data class RetryableFailure(val httpCode: Int?, val message: String) : UploadResult
    data class PermanentFailure(val httpCode: Int?, val message: String) : UploadResult
}

class DriveUploadClient(
    private val tokenProvider: TokenProvider,
    private val client: OkHttpClient = defaultClient(),
    private val resumableThresholdBytes: Long = DEFAULT_RESUMABLE_THRESHOLD_BYTES,
    private val chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE_BYTES,
    private val maxRetryAttempts: Int = DEFAULT_MAX_RETRIES,
    private val baseBackoffMillis: Long = DEFAULT_BASE_BACKOFF_MS,
) {

    suspend fun uploadFile(
        file: File,
        fileName: String,
        mimeType: String,
        sha256: String,
        parentFolderId: String,
        existingDriveFileId: String? = null,
    ): UploadResult = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) {
            return@withContext UploadResult.PermanentFailure(null, "Local file missing: ${file.absolutePath}")
        }

        var accessToken = runCatching { tokenProvider.getAccessToken() }.getOrElse { err ->
            return@withContext UploadResult.Unauthorized(err.message ?: "Failed to acquire OAuth token")
        }
        var didRefreshToken = false
        var attempt = 0

        while (true) {
            val outcome = runCatching {
                if (file.length() > resumableThresholdBytes) {
                    uploadResumable(
                        accessToken = accessToken,
                        file = file,
                        fileName = fileName,
                        mimeType = mimeType,
                        sha256 = sha256,
                        parentFolderId = parentFolderId,
                        existingDriveFileId = existingDriveFileId,
                    )
                } else {
                    uploadMultipart(
                        accessToken = accessToken,
                        file = file,
                        fileName = fileName,
                        mimeType = mimeType,
                        sha256 = sha256,
                        parentFolderId = parentFolderId,
                        existingDriveFileId = existingDriveFileId,
                    )
                }
            }.getOrElse { err ->
                if (err is IOException) {
                    AttemptOutcome.Retryable(null, null, err.message ?: "Network error during upload")
                } else {
                    AttemptOutcome.Result(UploadResult.PermanentFailure(null, err.message ?: "Unexpected upload error"))
                }
            }

            when (outcome) {
                is AttemptOutcome.Result -> return@withContext outcome.value
                is AttemptOutcome.NeedsTokenRefresh -> {
                    if (!didRefreshToken) {
                        didRefreshToken = true
                        val refreshed = runCatching { tokenProvider.refreshAccessToken() }.getOrNull()
                        if (!refreshed.isNullOrBlank()) {
                            accessToken = refreshed
                            continue
                        }
                    }
                    return@withContext UploadResult.Unauthorized("Google Drive authorization expired (HTTP 401).")
                }
                is AttemptOutcome.Retryable -> {
                    if (attempt >= maxRetryAttempts) {
                        return@withContext UploadResult.RetryableFailure(outcome.httpCode, outcome.message)
                    }
                    val delayMs = outcome.retryAfterMillis ?: (baseBackoffMillis * (1L shl attempt))
                    attempt++
                    delay(delayMs)
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        UploadResult.PermanentFailure(null, "Unreachable")
    }

    private fun uploadMultipart(
        accessToken: String,
        file: File,
        fileName: String,
        mimeType: String,
        sha256: String,
        parentFolderId: String,
        existingDriveFileId: String?,
    ): AttemptOutcome {
        val metadataJson = buildMetadataJson(
            fileName = fileName,
            mimeType = mimeType,
            sha256 = sha256,
            parentFolderId = parentFolderId,
            includeParents = existingDriveFileId.isNullOrBlank(),
        )
        val multipartBody = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addPart(file.asRequestBody((mimeType.ifBlank { "application/octet-stream" }).toMediaTypeOrNull()))
            .build()

        val url = if (existingDriveFileId.isNullOrBlank()) {
            "$UPLOAD_ENDPOINT?uploadType=multipart&fields=id"
        } else {
            "$UPLOAD_ENDPOINT/$existingDriveFileId?uploadType=multipart&fields=id"
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
        if (existingDriveFileId.isNullOrBlank()) {
            reqBuilder.post(multipartBody)
        } else {
            reqBuilder.patch(multipartBody)
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            return mapHttpResponse(
                code = response.code,
                body = response.body?.string().orEmpty(),
                retryAfterHeader = response.header("Retry-After"),
                isUpdateExisting = !existingDriveFileId.isNullOrBlank(),
            )
        }
    }

    private fun uploadResumable(
        accessToken: String,
        file: File,
        fileName: String,
        mimeType: String,
        sha256: String,
        parentFolderId: String,
        existingDriveFileId: String?,
    ): AttemptOutcome {
        val totalBytes = file.length()
        val effectiveMime = mimeType.ifBlank { "application/octet-stream" }
        val metadataJson = buildMetadataJson(
            fileName = fileName,
            mimeType = effectiveMime,
            sha256 = sha256,
            parentFolderId = parentFolderId,
            includeParents = existingDriveFileId.isNullOrBlank(),
        )

        val initUrl = if (existingDriveFileId.isNullOrBlank()) {
            "$UPLOAD_ENDPOINT?uploadType=resumable&fields=id"
        } else {
            "$UPLOAD_ENDPOINT/$existingDriveFileId?uploadType=resumable&fields=id"
        }

        val initReqBuilder = Request.Builder()
            .url(initUrl)
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Type", effectiveMime)
            .header("X-Upload-Content-Length", totalBytes.toString())

        val metadataBody = metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
        if (existingDriveFileId.isNullOrBlank()) {
            initReqBuilder.post(metadataBody)
        } else {
            initReqBuilder.patch(metadataBody)
        }

        val sessionUri: String = client.newCall(initReqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return mapHttpResponse(
                    code = resp.code,
                    body = body,
                    retryAfterHeader = resp.header("Retry-After"),
                    isUpdateExisting = !existingDriveFileId.isNullOrBlank(),
                )
            }
            resp.header("Location")
                ?: return AttemptOutcome.Result(
                    UploadResult.PermanentFailure(resp.code, "Missing resumable session Location header.")
                )
        }

        val alignedChunk = ((chunkSizeBytes / CHUNK_ALIGNMENT_BYTES).coerceAtLeast(1)) * CHUNK_ALIGNMENT_BYTES
        var offset = 0L

        while (offset < totalBytes) {
            val remaining = totalBytes - offset
            val length = minOf(alignedChunk.toLong(), remaining).toInt()
            val endByte = offset + length - 1

            val chunkBody = object : RequestBody() {
                override fun contentType() = effectiveMime.toMediaTypeOrNull()
                override fun contentLength(): Long = length.toLong()
                override fun writeTo(sink: BufferedSink) {
                    FileInputStream(file).use { fis ->
                        var skipped = 0L
                        while (skipped < offset) {
                            val s = fis.skip(offset - skipped)
                            if (s <= 0L) break
                            skipped += s
                        }
                        val buffer = ByteArray(16 * 1024)
                        var remainingToWrite = length
                        while (remainingToWrite > 0) {
                            val read = fis.read(buffer, 0, minOf(buffer.size, remainingToWrite))
                            if (read == -1) break
                            sink.write(buffer, 0, read)
                            remainingToWrite -= read
                        }
                    }
                }
            }

            val putRequest = Request.Builder()
                .url(sessionUri)
                .header("Content-Range", "bytes $offset-$endByte/$totalBytes")
                .put(chunkBody)
                .build()

            client.newCall(putRequest).execute().use { chunkResp ->
                val chunkBodyText = chunkResp.body?.string().orEmpty()
                when (chunkResp.code) {
                    308 -> {
                        val rangeHeader = chunkResp.header("Range")
                        val confirmedEnd = rangeHeader
                            ?.substringAfterLast('-', "")
                            ?.toLongOrNull()
                        offset = if (confirmedEnd != null && confirmedEnd >= offset) {
                            confirmedEnd + 1
                        } else {
                            endByte + 1
                        }
                    }
                    in 200..299 -> {
                        val driveId = runCatching { JSONObject(chunkBodyText).optString("id") }.getOrNull()
                        return if (!driveId.isNullOrBlank()) {
                            AttemptOutcome.Result(UploadResult.Success(driveId))
                        } else {
                            AttemptOutcome.Result(UploadResult.PermanentFailure(chunkResp.code, "Upload completed without Drive file ID."))
                        }
                    }
                    else -> {
                        return mapHttpResponse(
                            code = chunkResp.code,
                            body = chunkBodyText,
                            retryAfterHeader = chunkResp.header("Retry-After"),
                            isUpdateExisting = !existingDriveFileId.isNullOrBlank(),
                        )
                    }
                }
            }
        }

        return AttemptOutcome.Result(UploadResult.PermanentFailure(null, "Resumable upload ended without final confirmation."))
    }

    private fun mapHttpResponse(
        code: Int,
        body: String,
        retryAfterHeader: String?,
        isUpdateExisting: Boolean,
    ): AttemptOutcome {
        return when {
            code in 200..299 -> {
                val id = runCatching { JSONObject(body).optString("id") }.getOrNull()
                if (!id.isNullOrBlank()) {
                    AttemptOutcome.Result(UploadResult.Success(id))
                } else {
                    AttemptOutcome.Result(UploadResult.PermanentFailure(code, "Missing Drive file id in response."))
                }
            }
            code == 401 -> AttemptOutcome.NeedsTokenRefresh
            code == 403 && DriveErrorParser.isStorageQuotaExceeded(body) -> {
                AttemptOutcome.Result(UploadResult.QuotaExceeded(DriveErrorParser.extractMessage(body)))
            }
            code == 404 && isUpdateExisting -> {
                AttemptOutcome.Result(UploadResult.Conflict("Remote Drive file no longer exists (HTTP 404)."))
            }
            code == 409 || code == 412 -> {
                AttemptOutcome.Result(UploadResult.Conflict(DriveErrorParser.extractMessage(body)))
            }
            code == 429 || code in 500..599 -> {
                val retryAfterMs = retryAfterHeader?.toLongOrNull()?.let { it * 1000L }
                AttemptOutcome.Retryable(
                    httpCode = code,
                    retryAfterMillis = retryAfterMs,
                    message = "Transient Drive error HTTP $code: ${DriveErrorParser.extractMessage(body)}",
                )
            }
            else -> {
                AttemptOutcome.Result(
                    UploadResult.PermanentFailure(code, "Drive HTTP $code: ${DriveErrorParser.extractMessage(body)}")
                )
            }
        }
    }

    private fun buildMetadataJson(
        fileName: String,
        mimeType: String,
        sha256: String,
        parentFolderId: String,
        includeParents: Boolean,
    ): String {
        return JSONObject().apply {
            put("name", fileName)
            put("mimeType", mimeType)
            if (includeParents) {
                put("parents", JSONArray(listOf(parentFolderId)))
            }
            put("appProperties", JSONObject().apply {
                put("localSha256", sha256)
            })
        }.toString()
    }

    private sealed interface AttemptOutcome {
        data class Result(val value: UploadResult) : AttemptOutcome
        data object NeedsTokenRefresh : AttemptOutcome
        data class Retryable(val httpCode: Int?, val retryAfterMillis: Long?, val message: String) : AttemptOutcome
    }

    companion object {
        const val DEFAULT_RESUMABLE_THRESHOLD_BYTES: Long = 5L * 1024L * 1024L
        private const val CHUNK_ALIGNMENT_BYTES: Int = 256 * 1024
        const val DEFAULT_CHUNK_SIZE_BYTES: Int = 1024 * 1024 // 1 MB (4 x 256 KB)
        private const val DEFAULT_MAX_RETRIES = 3
        private const val DEFAULT_BASE_BACKOFF_MS = 1_000L
        private const val UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
