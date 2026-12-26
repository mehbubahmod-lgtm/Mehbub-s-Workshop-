package com.example.data.sync

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.local.NoteEntity
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class DriveUnauthorizedException(message: String) : IllegalStateException(message)
class DriveNotFoundException(message: String) : IllegalStateException(message)

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsResolution(val result: AuthorizationResult) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

sealed interface GoogleSignInOutcome {
    data class Success(val email: String, val displayName: String?) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failed(val message: String) : GoogleSignInOutcome
}

data class SyncSummary(
    val syncedNotes: Int,
    val syncedFiles: Int,
    val syncedScans: Int = 0,
    val syncedMp3s: Int = 0,
    val restoredItems: Int = 0,
    val deferredMp3Count: Int = 0,
    val rootFolderId: String,
    val timestamp: Long,
)

data class DriveRemoteFileMeta(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
    val trashed: Boolean,
    val appProperties: Map<String, String>,
)

data class DriveStorageQuota(
    val limitBytes: Long?,
    val usageBytes: Long,
    val usageInDriveBytes: Long,
) {
    val remainingBytes: Long?
        get() = limitBytes?.let { (it - usageBytes).coerceAtLeast(0L) }

    val usedFraction: Float
        get() = if (limitBytes != null && limitBytes > 0L) {
            (usageBytes.toDouble() / limitBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else 0f
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class GoogleDriveSyncManager(
    private val context: Context,
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {

    private val credentialManager by lazy { CredentialManager.create(context) }

    suspend fun signInWithGoogle(hostContext: Context): GoogleSignInOutcome {
        val activity = hostContext.findActivity()
            ?: return GoogleSignInOutcome.Failed("অ্যাক্টিভিটি কনটেক্সট পাওয়া যায়নি।")

        val clientId = try {
            context.getString(R.string.google_oauth_client_id)
        } catch (_: Exception) {
            return GoogleSignInOutcome.Failed("OAuth Client ID পাওয়া যায়নি।")
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                GoogleSignInOutcome.Success(
                    email = googleCred.id,
                    displayName = googleCred.displayName,
                )
            } else {
                GoogleSignInOutcome.Failed("অপ্রত্যাশিত গুগল ক্রেডেনশিয়াল ধরন।")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("DriveAuth", "Google Sign-In cancelled: ${e.message}", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("DriveAuth", "Google Sign-In failed", e)
            GoogleSignInOutcome.Failed(
                e.localizedMessage ?: "গুগল সাইন-ইন সম্পন্ন করা যায়নি।"
            )
        }
    }

    suspend fun clearGoogleSession() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    suspend fun requestDriveAuthorization(hostContext: Context): DriveAuthOutcome {
        val activity = hostContext.findActivity()
            ?: return trySilentDriveAuthorization()

        val driveScope = Scope(Scopes.DRIVE_FILE)
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

        return try {
            val result = suspendCancellableCoroutine<AuthorizationResult> { cont ->
                Identity.getAuthorizationClient(activity)
                    .authorize(authRequest)
                    .addOnSuccessListener { res ->
                        if (cont.isActive) cont.resume(res)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            if (result.hasResolution()) {
                DriveAuthOutcome.NeedsResolution(result)
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    DriveAuthOutcome.Authorized(token)
                } else {
                    DriveAuthOutcome.Failed("গুগল ড্রাইভ অ্যাক্সেস টোকেন পাওয়া যায়নি।")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("DriveAuth", "Drive authorization error", e)
            DriveAuthOutcome.Failed(
                e.localizedMessage ?: "Google Drive অনুমতি নেওয়া যায়নি।"
            )
        }
    }

    /**
     * Attempts silent token refresh via Identity AuthorizationClient using application context.
     * Returns fresh access token if already consented, or null if interactive resolution is needed.
     */
    suspend fun trySilentDriveAuthorization(): DriveAuthOutcome {
        val driveScope = Scope(Scopes.DRIVE_FILE)
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

        return try {
            val result = suspendCancellableCoroutine<AuthorizationResult> { cont ->
                Identity.getAuthorizationClient(context.applicationContext)
                    .authorize(authRequest)
                    .addOnSuccessListener { res ->
                        if (cont.isActive) cont.resume(res)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            if (result.hasResolution()) {
                DriveAuthOutcome.NeedsResolution(result)
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    DriveAuthOutcome.Authorized(token)
                } else {
                    DriveAuthOutcome.Failed("টোকেন রিফ্রেশ করা যায়নি।")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DriveAuthOutcome.Failed(e.localizedMessage ?: "টোকেন রিফ্রেশ ব্যর্থ হয়েছে।")
        }
    }

    suspend fun ensureWorkshopFolder(accessToken: String, cachedId: String?): String =
        withContext(Dispatchers.IO) {
            if (!cachedId.isNullOrBlank() && folderExists(accessToken, cachedId)) {
                return@withContext cachedId
            }
            findFolderByName(accessToken, ROOT_FOLDER_NAME, null)
                ?: createFolder(accessToken, ROOT_FOLDER_NAME, null)
        }

    /**
     * Legacy Folder Conflict Guard:
     * 1. Reuse validated cachedId if still live on Drive.
     * 2. Else query Drive by exact folder name under rootFolderId (reusing any existing Scans/Notes/Drive ID).
     * 3. Only create if absent, guaranteeing zero duplicate section folders.
     */
    suspend fun ensureSectionFolder(
        accessToken: String,
        rootFolderId: String,
        folderName: String,
        cachedId: String?,
    ): String = withContext(Dispatchers.IO) {
        if (!cachedId.isNullOrBlank() && folderExists(accessToken, cachedId)) {
            return@withContext cachedId
        }
        findFolderByName(accessToken, folderName, rootFolderId)
            ?: createFolder(accessToken, folderName, rootFolderId)
    }

    suspend fun ensureSubFolder(accessToken: String, name: String, parentId: String): String =
        withContext(Dispatchers.IO) {
            findFolderByName(accessToken, name, parentId)
                ?: createFolder(accessToken, name, parentId)
        }

    suspend fun ensureSyncFolder(
        accessToken: String,
        name: String,
        parentId: String,
        existingRemoteId: String?,
        syncUuid: String,
        trashed: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val safeName = sanitizeSegment(name).ifBlank { "Folder" }
        val resolvedId = existingRemoteId?.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
            ?: findFileByAppProperty(accessToken, parentId, PROP_ITEM_ID, syncUuid)?.id
            ?: findFolderByName(accessToken, safeName, parentId)

        if (!resolvedId.isNullOrBlank()) {
            patchFileMetadata(
                accessToken = accessToken,
                fileId = resolvedId,
                name = safeName,
                trashed = trashed,
                appProperties = mapOf(
                    PROP_ITEM_ID to syncUuid,
                    PROP_ITEM_TYPE to "folder",
                ),
            )
            return@withContext resolvedId
        }

        createFolder(
            accessToken = accessToken,
            name = safeName,
            parentId = parentId,
            appProperties = mapOf(
                PROP_ITEM_ID to syncUuid,
                PROP_ITEM_TYPE to "folder",
            ),
        )
    }

    suspend fun patchFileMetadata(
        accessToken: String,
        fileId: String,
        name: String? = null,
        trashed: Boolean? = null,
        appProperties: Map<String, String> = emptyMap(),
    ): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            if (!name.isNullOrBlank()) put("name", sanitizeFileName(name))
            if (trashed != null) put("trashed", trashed)
            if (appProperties.isNotEmpty()) put("appProperties", JSONObject(appProperties))
        }
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
            .header("Authorization", "Bearer $accessToken")
            .patch(bodyJson.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()
        httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (res.code == 404 || !res.isSuccessful) return@use null
            parseRemoteMeta(JSONObject(raw))
        }
    }

    suspend fun ensureFolderPath(
        accessToken: String,
        baseParentId: String,
        relativePath: String,
        cache: MutableMap<String, String>,
    ): String = withContext(Dispatchers.IO) {
        val segments = relativePath
            .split('/')
            .map { sanitizeSegment(it) }
            .filter { it.isNotBlank() }
        if (segments.isEmpty()) return@withContext baseParentId

        var currentParent = baseParentId
        val builtPath = StringBuilder()
        for (segment in segments) {
            if (builtPath.isNotEmpty()) builtPath.append('/')
            builtPath.append(segment)
            val key = "$baseParentId::$builtPath"
            currentParent = cache[key] ?: run {
                val resolved = ensureSubFolder(accessToken, segment, currentParent)
                cache[key] = resolved
                resolved
            }
        }
        currentParent
    }

    suspend fun uploadOrUpdateNote(
        accessToken: String,
        notesFolderId: String,
        note: NoteEntity,
        relativeFolderPath: String = "",
    ): DriveRemoteFileMeta = withContext(Dispatchers.IO) {
        val safeTitle = sanitizeFileName(note.title.take(50).ifBlank { "note_${note.syncUuid.take(8)}" })
        val fileName = "$safeTitle.txt"
        val bodyText = buildString {
            appendLine(note.title)
            appendLine("বিভাগ: ${note.category}")
            appendLine("────────────────────")
            appendLine(note.content)
        }
        val manifestFolderPath = if (relativeFolderPath.isNotBlank()) {
            "$NOTES_FOLDER_NAME/$relativeFolderPath"
        } else {
            NOTES_FOLDER_NAME
        }
        val props = mapOf(
            PROP_ITEM_ID to note.syncUuid,
            PROP_ITEM_TYPE to "note",
            PROP_FOLDER_PATH to manifestFolderPath,
            PROP_UPDATED_AT to note.updatedAt.toString(),
            "isTrashed" to note.isTrashed.toString(),
            "isChecklist" to note.isChecklist.toString(),
        )
        uploadOrUpdateText(
            accessToken = accessToken,
            existingFileId = note.googleDriveFileId,
            fileName = fileName,
            content = bodyText,
            parentFolderId = notesFolderId,
            appProperties = props,
        )
    }

    suspend fun uploadOrUpdateBinaryFile(
        accessToken: String,
        targetFolderId: String,
        existingFileId: String?,
        fileName: String,
        mimeType: String,
        localFile: File,
        appProperties: Map<String, String>,
    ): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        if (!localFile.exists() || !localFile.isFile) return@withContext null

        val safeName = sanitizeFileName(fileName).ifBlank { localFile.name }
        val resolvedExistingId = existingFileId?.takeIf { it.isNotBlank() }
            ?: appProperties[PROP_ITEM_ID]?.let { itemUuid ->
                findFileByAppProperty(accessToken, targetFolderId, PROP_ITEM_ID, itemUuid)?.id
            }

        val mediaType = mimeType.ifBlank { "application/octet-stream" }.toMediaType()
        val performUpload: (String?) -> DriveRemoteFileMeta = { fileIdForPatch ->
            val metadata = JSONObject().apply {
                put("name", safeName)
                put("mimeType", mimeType.ifBlank { "application/octet-stream" })
                if (fileIdForPatch.isNullOrBlank()) {
                    put("parents", JSONArray().put(targetFolderId))
                }
                if (appProperties.isNotEmpty()) {
                    put("appProperties", JSONObject(appProperties))
                }
            }
            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadata.toString().toRequestBody("application/json; charset=UTF-8".toMediaType())
                )
                .addPart(localFile.asRequestBody(mediaType))
                .build()

            val request = if (fileIdForPatch.isNullOrBlank()) {
                Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartBody)
                    .build()
            } else {
                Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$fileIdForPatch?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(multipartBody)
                    .build()
            }

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                checkAuthOrThrow(response.code, raw)
                if (response.code == 404 && !fileIdForPatch.isNullOrBlank()) {
                    throw DriveNotFoundException("রিমোট ফাইল পাওয়া যায়নি")
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("ড্রাইভ আপলোড ব্যর্থ (${response.code}): ${raw.take(120)}")
                }
                parseRemoteMeta(JSONObject(raw))
            }
        }

        try {
            performUpload(resolvedExistingId)
        } catch (_: DriveNotFoundException) {
            performUpload(null)
        }
    }

    suspend fun uploadOrUpdateText(
        accessToken: String,
        existingFileId: String?,
        fileName: String,
        content: String,
        parentFolderId: String,
        mimeType: String = "text/plain",
        appProperties: Map<String, String> = emptyMap(),
    ): DriveRemoteFileMeta = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        val resolvedExistingId = existingFileId?.takeIf { it.isNotBlank() }
            ?: appProperties[PROP_ITEM_ID]?.let { itemUuid ->
                findFileByAppProperty(accessToken, parentFolderId, PROP_ITEM_ID, itemUuid)?.id
            }

        val performUpload: (String?) -> DriveRemoteFileMeta = { fileIdForPatch ->
            val metadata = JSONObject().apply {
                put("name", safeName)
                put("mimeType", mimeType)
                if (fileIdForPatch.isNullOrBlank()) {
                    put("parents", JSONArray().put(parentFolderId))
                }
                if (appProperties.isNotEmpty()) {
                    put("appProperties", JSONObject(appProperties))
                }
            }
            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadata.toString().toRequestBody("application/json; charset=UTF-8".toMediaType())
                )
                .addPart(content.toRequestBody("$mimeType; charset=UTF-8".toMediaType()))
                .build()

            val request = if (fileIdForPatch.isNullOrBlank()) {
                Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartBody)
                    .build()
            } else {
                Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$fileIdForPatch?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(multipartBody)
                    .build()
            }

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                checkAuthOrThrow(response.code, raw)
                if (response.code == 404 && !fileIdForPatch.isNullOrBlank()) {
                    throw DriveNotFoundException("রিমোট নথি পাওয়া যায়নি")
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("নথি আপলোড ব্যর্থ (${response.code})")
                }
                parseRemoteMeta(JSONObject(raw))
            }
        }

        try {
            performUpload(resolvedExistingId)
        } catch (_: DriveNotFoundException) {
            performUpload(null)
        }
    }

    suspend fun uploadOrUpdateJsonFile(
        accessToken: String,
        parentFolderId: String,
        existingFileId: String?,
        fileName: String,
        jsonBody: String,
    ): DriveRemoteFileMeta = withContext(Dispatchers.IO) {
        val resolvedId = existingFileId?.takeIf { it.isNotBlank() }
            ?: findFileByName(accessToken, fileName, parentFolderId)?.id
        uploadOrUpdateText(
            accessToken = accessToken,
            existingFileId = resolvedId,
            fileName = fileName,
            content = jsonBody,
            parentFolderId = parentFolderId,
            mimeType = "application/json",
            appProperties = mapOf(PROP_ITEM_TYPE to "manifest"),
        )
    }

    suspend fun findFileByName(
        accessToken: String,
        name: String,
        parentId: String?,
    ): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        val escaped = name.replace("'", "\\'")
        val parentClause = if (parentId != null) " and '$parentId' in parents" else ""
        val query = "name='$escaped' and mimeType!='application/vnd.google-apps.folder' and trashed=false$parentClause"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$encoded&fields=files(id,name,mimeType,size,modifiedTime,trashed,appProperties)&pageSize=1")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (!res.isSuccessful) return@use null
            val files = JSONObject(raw).optJSONArray("files")
            if (files != null && files.length() > 0) parseRemoteMeta(files.getJSONObject(0)) else null
        }
    }

    suspend fun findFileByAppProperty(
        accessToken: String,
        parentId: String?,
        key: String,
        value: String,
    ): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        val escapedKey = key.replace("'", "\\'")
        val escapedVal = value.replace("'", "\\'")
        val parentClause = if (parentId != null) " and '$parentId' in parents" else ""
        val query = "appProperties has { key='$escapedKey' and value='$escapedVal' } and trashed=false$parentClause"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$encoded&fields=files(id,name,mimeType,size,modifiedTime,trashed,appProperties)&pageSize=1")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (!res.isSuccessful) return@use null
            val files = JSONObject(raw).optJSONArray("files")
            if (files != null && files.length() > 0) parseRemoteMeta(files.getJSONObject(0)) else null
        }
    }

    suspend fun getFileMetadata(
        accessToken: String,
        fileId: String,
    ): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (res.code == 404) return@use null
            if (!res.isSuccessful) return@use null
            parseRemoteMeta(JSONObject(raw))
        }
    }

    suspend fun downloadTextContent(
        accessToken: String,
        fileId: String,
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (res.code == 404) throw DriveNotFoundException("ফাইল পাওয়া যায়নি")
            if (!res.isSuccessful) throw IllegalStateException("ফাইল পড়া যায়নি (${res.code})")
            raw
        }
    }

    suspend fun downloadFileToLocal(
        accessToken: String,
        fileId: String,
        destinationFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Long = withContext(Dispatchers.IO) {
        destinationFile.parentFile?.mkdirs()
        val tempPart = File(destinationFile.parentFile, "${destinationFile.name}.part")
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { res ->
            if (res.code == 401) throw DriveUnauthorizedException("অ্যাক্সেস টোকেন মেয়াদোত্তীর্ণ")
            if (res.code == 404) throw DriveNotFoundException("ড্রাইভে ফাইলটি পাওয়া যায়নি")
            if (!res.isSuccessful) throw IllegalStateException("ডাউনলোড ব্যর্থ (${res.code})")
            val body = res.body ?: throw IllegalStateException("খালি রেসপন্স")
            val total = body.contentLength()
            var downloaded = 0L
            body.byteStream().use { input ->
                FileOutputStream(tempPart).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
            if (destinationFile.exists()) destinationFile.delete()
            if (!tempPart.renameTo(destinationFile)) {
                tempPart.copyTo(destinationFile, overwrite = true)
                tempPart.delete()
            }
            destinationFile.length()
        }
    }

    private fun folderExists(accessToken: String, folderId: String): Boolean {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$folderId?fields=id,trashed")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (!res.isSuccessful) return@use false
            val obj = JSONObject(raw)
            !obj.optBoolean("trashed", false)
        }
    }

    suspend fun findExistingWorkshopRootId(accessToken: String): String? =
        withContext(Dispatchers.IO) {
            findFolderByName(accessToken, ROOT_FOLDER_NAME, null)
        }

    private fun findFolderByName(accessToken: String, name: String, parentId: String?): String? {
        val escaped = name.replace("'", "\\'")
        val parentClause = if (parentId != null) " and '$parentId' in parents" else ""
        val query = "name='$escaped' and mimeType='application/vnd.google-apps.folder' and trashed=false$parentClause"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$encoded&fields=files(id,name)&pageSize=1")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (!res.isSuccessful) return@use null
            val files = JSONObject(raw).optJSONArray("files")
            if (files != null && files.length() > 0) files.getJSONObject(0).getString("id") else null
        }
    }

    suspend fun fetchStorageQuota(accessToken: String): Result<DriveStorageQuota> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/about?fields=storageQuota")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    checkAuthOrThrow(res.code, raw)
                    if (!res.isSuccessful) {
                        throw IllegalStateException("স্টোরেজ তথ্য আনা যায়নি (${res.code})")
                    }
                    val quotaObj = JSONObject(raw).optJSONObject("storageQuota")
                        ?: throw IllegalStateException("স্টোরেজ তথ্য পাওয়া যায়নি")
                    val limit = quotaObj.optString("limit").toLongOrNull()
                    val usage = quotaObj.optString("usage").toLongOrNull() ?: 0L
                    val inDrive = quotaObj.optString("usageInDrive").toLongOrNull() ?: 0L
                    DriveStorageQuota(
                        limitBytes = limit,
                        usageBytes = usage,
                        usageInDriveBytes = inDrive,
                    )
                }
            }
        }

    private fun createFolder(
        accessToken: String,
        name: String,
        parentId: String?,
        appProperties: Map<String, String> = emptyMap(),
    ): String {
        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", "application/vnd.google-apps.folder")
            if (parentId != null) put("parents", JSONArray().put(parentId))
            if (appProperties.isNotEmpty()) put("appProperties", JSONObject(appProperties))
        }
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(metadata.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()
        return httpClient.newCall(request).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            checkAuthOrThrow(res.code, raw)
            if (!res.isSuccessful) {
                throw IllegalStateException("ফোল্ডার তৈরি ব্যর্থ (${res.code})")
            }
            JSONObject(raw).getString("id")
        }
    }

    private fun checkAuthOrThrow(code: Int, raw: String) {
        if (code == 401) {
            throw DriveUnauthorizedException("Google Drive টোকেনের মেয়াদ শেষ হয়েছে")
        }
    }

    private fun parseRemoteMeta(obj: JSONObject): DriveRemoteFileMeta {
        val propsObj = obj.optJSONObject("appProperties")
        val props = buildMap {
            if (propsObj != null) {
                val keys = propsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, propsObj.optString(k, ""))
                }
            }
        }
        return DriveRemoteFileMeta(
            id = obj.getString("id"),
            name = obj.optString("name", ""),
            mimeType = obj.optString("mimeType", "application/octet-stream"),
            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
            modifiedAtMillis = parseIsoUtcMillis(obj.optString("modifiedTime", "")),
            trashed = obj.optBoolean("trashed", false),
            appProperties = props,
        )
    }

    private fun parseIsoUtcMillis(iso: String): Long {
        if (iso.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(iso)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    private fun sanitizeSegment(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trim('.').take(60)

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").replace("..", "_").trim().take(90)

    companion object {
        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build()

        const val ROOT_FOLDER_NAME = "MehbuberKormoshala"
        const val NOTES_FOLDER_NAME = "Notes"
        const val DRIVE_FOLDER_NAME = "Drive"
        const val SCANS_FOLDER_NAME = "Scans"
        const val MP3_FOLDER_NAME = "MP3"
        const val MANIFEST_FILE_NAME = "manifest.json"

        const val PROP_ITEM_ID = "kormoshalaId"
        const val PROP_ITEM_TYPE = "kormoshalaType"
        const val PROP_FOLDER_PATH = "folderPath"
        const val PROP_UPDATED_AT = "updatedAt"
    }
}
