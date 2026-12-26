package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesManager
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.ScanFolderEntity
import com.example.data.local.SyncStatus
import com.example.data.local.WorkshopDatabase
import com.example.data.repository.WorkshopRepository
import com.example.data.scan.PageTitleDetector
import com.example.data.scan.RecognizedLineBox
import com.example.data.scan.ScanPageDraft
import com.example.data.scan.ScanPdfPipeline
import com.example.data.sync.GoogleDriveSyncManager
import com.example.data.sync.ManifestScanDoc
import com.example.data.sync.ManifestScanFolder
import com.example.data.sync.SyncManifestCodec
import com.example.data.sync.SyncManifestSnapshot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScansPipelineAndSyncTest {

    private lateinit var context: Context
    private lateinit var db: WorkshopDatabase
    private lateinit var prefs: PreferencesManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "scans").deleteRecursively()
        db = Room.inMemoryDatabaseBuilder(context, WorkshopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context)
    }

    @After
    fun tearDown() {
        db.close()
        File(context.filesDir, "scans").deleteRecursively()
    }

    private fun createSyntheticPageBitmap(width: Int = 400, height: Int = 560): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val borderColor = Color.rgb(25, 25, 25)
        val pixels = IntArray(width * height) { borderColor }
        for (y in 44 until (height - 44)) {
            val rowOffset = y * width
            for (x in 36 until (width - 36)) {
                pixels[rowOffset + x] = Color.WHITE
            }
        }
        for (y in 108..113) {
            val rowOffset = y * width
            for (x in 68 until (width - 68)) pixels[rowOffset + x] = Color.BLACK
        }
        for (y in 158..163) {
            val rowOffset = y * width
            for (x in 68 until (width - 110)) pixels[rowOffset + x] = Color.BLACK
        }
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    private fun buildSamplePdfBytes(pageCount: Int = 2): ByteArray {
        return ScanPdfPipeline.buildMinimalPdf14Bytes(
            pageWidths = List(pageCount) { 300 },
            pageHeights = List(pageCount) { 420 },
        )
    }

    @Test
    fun `multi-page scan pipeline outputs compressed PDF only with auto-crop and heading auto-naming and stays decoupled`() = runBlocking {
        val fakeDetector = object : PageTitleDetector {
            override suspend fun detectHeading(bitmap: Bitmap): String = "Quarterly Financial Statement"
        }
        val repo = WorkshopRepository(
            context = context,
            db = db,
            prefs = prefs,
            titleDetector = fakeDetector,
        )

        val cropped = ScanPdfPipeline.detectDocumentBoundsAndCrop(createSyntheticPageBitmap())
        assertTrue("Expected auto-crop to trim uniform dark borders", cropped.width < 400 && cropped.height < 560)

        val detectedFromLines = ScanPdfPipeline.extractBestHeadingFromRecognizedLines(
            listOf(
                RecognizedLineBox("2026-12-24", topPx = 10, bottomPx = 28, heightPx = 18),
                RecognizedLineBox("Example Receipt Heading", topPx = 50, bottomPx = 92, heightPx = 42),
                RecognizedLineBox("Subtotal 42.00", topPx = 140, bottomPx = 162, heightPx = 22),
            )
        )
        assertEquals("Example Receipt Heading", detectedFromLines)
        assertEquals("Example.pdf", ScanPdfPipeline.normalizePdfFileName("Example"))

        val drafts = listOf(
            ScanPageDraft(id = "p1", bitmap = createSyntheticPageBitmap()),
            ScanPageDraft(id = "p2", bitmap = createSyntheticPageBitmap()),
            ScanPageDraft(id = "p3", bitmap = createSyntheticPageBitmap()),
        )

        val savedResult = repo.saveMultiPageScanPdf(
            pages = drafts,
            title = "",
            filterMode = "enhanced",
            autoCrop = true,
            folderId = null,
        )
        assertTrue("Expected PDF save to succeed", savedResult.isSuccess)
        val saved = savedResult.getOrThrow()

        assertEquals("Quarterly Financial Statement.pdf", saved.title)
        assertEquals("Quarterly Financial Statement", saved.detectedTitle)
        assertEquals(3, saved.pageCount)
        assertEquals(SyncStatus.PENDING, saved.syncStatus)

        val pdfFile = File(saved.pdfPath)
        assertTrue("PDF file must exist", pdfFile.exists())
        assertEquals("pdf", pdfFile.extension.lowercase())
        assertTrue("PDF byte size must be positive", pdfFile.length() > 0L)
        assertEquals(3, ScanPdfPipeline.readPdfPageCount(saved.pdfPath))
        assertNotNull(ScanPdfPipeline.renderPdfPageBitmap(saved.pdfPath, pageIndex = 0, targetWidth = 320))

        // Strict PDF-only check inside filesDir/scans
        val scansFiles = File(context.filesDir, "scans").listFiles().orEmpty()
        assertTrue(scansFiles.all { it.extension.equals("pdf", ignoreCase = true) })

        // Decoupling check: zero records in Notes or Drive items
        assertTrue("Notes must remain untouched by Scans", db.noteDao().getAllOnce().isEmpty())
        assertTrue("Drive items must remain untouched by Scans", db.driveItemDao().getAllOnce().isEmpty())
        assertNotNull("Scan must enqueue in sync_queue", db.syncQueueDao().getByKey("scan:${saved.syncUuid}"))
    }

    @Test
    fun `scan folder hierarchy rename move trash restore and delete stay completely decoupled`() = runBlocking {
        val repo = WorkshopRepository(context, db, prefs)

        val rootFolderId = repo.createScanFolder("Receipts", parentId = null, colorKey = "indigo")
        val subFolderId = repo.createScanFolder("2026", parentId = rootFolderId, colorKey = "indigo")
        val subFolder = db.scanFolderDao().getById(subFolderId)!!
        assertEquals(rootFolderId, subFolder.parentId)

        val scan = repo.saveMultiPageScanPdf(
            pages = listOf(ScanPageDraft("p1", createSyntheticPageBitmap())),
            title = "TaxSummary",
            filterMode = "bw",
            autoCrop = false,
            folderId = subFolderId,
            detectedTitle = "TaxSummary",
        ).getOrThrow()

        assertEquals("TaxSummary.pdf", scan.title)
        assertEquals(subFolderId, scan.folderId)

        repo.renameScan(scan, "AnnualTax2026")
        val renamed = db.scanDocumentDao().getById(scan.id)!!
        assertEquals("AnnualTax2026.pdf", renamed.title)

        repo.moveScanToFolder(renamed, rootFolderId)
        assertEquals(rootFolderId, db.scanDocumentDao().getById(scan.id)!!.folderId)

        repo.trashScan(renamed)
        assertTrue(db.scanDocumentDao().getById(scan.id)!!.isTrashed)

        repo.restoreScanFromTrash(db.scanDocumentDao().getById(scan.id)!!)
        assertFalse(db.scanDocumentDao().getById(scan.id)!!.isTrashed)

        repo.permanentlyDeleteScan(db.scanDocumentDao().getById(scan.id)!!)
        assertFalse(File(scan.pdfPath).exists())
        assertTrue(db.noteDao().getAllOnce().isEmpty())
        assertTrue(db.driveItemDao().getAllOnce().isEmpty())
    }

    @Test
    fun `legacy folder conflict guard reuses existing Scans ID, uploads PDF only, and recovers with Force Re-sync`() = runBlocking {
        prefs.saveGoogleAccount("mehbub@example.com", "Mehbub")

        val createdFolders = mutableListOf<Pair<String, String>>() // name to parentId
        val uploadedMimeTypes = mutableListOf<String>()
        val uploadedParents = mutableListOf<String>()
        var failFirstPdfUpload = true

        val fakeDriveClient = buildFakeDriveHttpClient(
            existingFolders = mutableListOf(
                FakeFolder(id = "root-ws", name = GoogleDriveSyncManager.ROOT_FOLDER_NAME, parentId = null),
                FakeFolder(id = "legacy-scans-99", name = GoogleDriveSyncManager.SCANS_FOLDER_NAME, parentId = "root-ws"),
            ),
            onFolderCreated = { name, parent -> createdFolders.add(name to parent) },
            onMultipartUpload = { metaJson, _ ->
                val mime = metaJson.optString("mimeType")
                val parentsArr = metaJson.optJSONArray("parents")
                val parentId = if (parentsArr != null && parentsArr.length() > 0) parentsArr.getString(0) else ""
                if (metaJson.optString("name").endsWith(".pdf", ignoreCase = true)) {
                    uploadedMimeTypes.add(mime)
                    uploadedParents.add(parentId)
                    if (failFirstPdfUpload) {
                        failFirstPdfUpload = false
                        return@buildFakeDriveHttpClient 500
                    }
                }
                200
            },
        )

        val driveManager = GoogleDriveSyncManager(context, fakeDriveClient)
        val repo = WorkshopRepository(context, db, prefs, driveSync = driveManager)

        val scan = repo.saveMultiPageScanPdf(
            pages = listOf(ScanPageDraft("p1", createSyntheticPageBitmap())),
            title = "Example.pdf",
            filterMode = "original",
            autoCrop = true,
            folderId = null,
            detectedTitle = "Example",
        ).getOrThrow()

        // First sync: simulates transient failure on PDF upload
        val firstSync = repo.syncAllToGoogleDrive(accessToken = "fake-token", forceResync = false)
        assertTrue(firstSync.isSuccess)

        // Legacy folder conflict guard: "Scans" must NOT be created again; Drive root must be "Drive"
        assertFalse(
            "Duplicate Scans folder must never be created",
            createdFolders.any { it.first.equals(GoogleDriveSyncManager.SCANS_FOLDER_NAME, ignoreCase = true) },
        )
        assertTrue(
            "Drive root section folder must be 'Drive'",
            createdFolders.any { it.first == GoogleDriveSyncManager.DRIVE_FOLDER_NAME },
        )
        assertEquals("legacy-scans-99", prefs.driveScansFolderId.first())

        // Verify queue kept retryCount == 1 after transient 500 failure
        val queued = db.syncQueueDao().getByKey("scan:${scan.syncUuid}")
        assertNotNull(queued)
        assertEquals(1, queued!!.retryCount)
        assertEquals(SyncStatus.PENDING, db.scanDocumentDao().getById(scan.id)!!.syncStatus)

        // Force Re-sync clears retry wait and succeeds
        val secondSync = repo.syncAllToGoogleDrive(accessToken = "fake-token", forceResync = true)
        assertTrue(secondSync.isSuccess)

        val syncedScan = db.scanDocumentDao().getById(scan.id)!!
        assertEquals(SyncStatus.SYNCED, syncedScan.syncStatus)
        assertNotNull(syncedScan.googleDriveFileId)
        assertEquals(null, db.syncQueueDao().getByKey("scan:${scan.syncUuid}"))
        assertTrue("All scan uploads must use application/pdf", uploadedMimeTypes.isNotEmpty() && uploadedMimeTypes.all { it == "application/pdf" })
        assertTrue("Scan must upload directly into legacy Scans folder ID", uploadedParents.all { it == "legacy-scans-99" })
    }

    @Test
    fun `first login manifest restore rebuilds scan folders and PDFs cleanly without duplicates`() = runBlocking {
        val samplePdf = buildSamplePdfBytes(pageCount = 2)
        val folderReceiptsUuid = UUID.randomUUID().toString()
        val folder2026Uuid = UUID.randomUUID().toString()
        val scanUuid = UUID.randomUUID().toString()

        val snapshot = SyncManifestSnapshot(
            version = 2,
            exportedAt = 1_750_000_000_000L,
            scanFolders = listOf(
                ManifestScanFolder(
                    syncUuid = folderReceiptsUuid,
                    name = "Receipts",
                    parentUuid = null,
                    colorKey = "indigo",
                    isTrashed = false,
                    trashedAt = null,
                    googleDriveFileId = "drive-sf-receipts",
                    updatedAt = 1_750_000_000_000L,
                ),
                ManifestScanFolder(
                    syncUuid = folder2026Uuid,
                    name = "2026",
                    parentUuid = folderReceiptsUuid,
                    colorKey = "indigo",
                    isTrashed = false,
                    trashedAt = null,
                    googleDriveFileId = "drive-sf-2026",
                    updatedAt = 1_750_000_001_000L,
                ),
            ),
            scans = listOf(
                ManifestScanDoc(
                    syncUuid = scanUuid,
                    title = "Invoice_2026.pdf",
                    detectedTitle = "Invoice 2026",
                    filterMode = "enhanced",
                    pageCount = 2,
                    pdfSizeBytes = samplePdf.size.toLong(),
                    folderUuid = folder2026Uuid,
                    isTrashed = false,
                    trashedAt = null,
                    googleDriveFileId = "drive-pdf-101",
                    updatedAt = 1_750_000_002_000L,
                ),
            ),
        )
        val manifestJson = SyncManifestCodec.encode(
            scanFolders = listOf(
                ScanFolderEntity(
                    id = 1L,
                    name = "Receipts",
                    parentId = null,
                    colorKey = "indigo",
                    syncUuid = folderReceiptsUuid,
                    googleDriveFileId = "drive-sf-receipts",
                    updatedAt = 1_750_000_000_000L,
                ),
                ScanFolderEntity(
                    id = 2L,
                    name = "2026",
                    parentId = 1L,
                    colorKey = "indigo",
                    syncUuid = folder2026Uuid,
                    googleDriveFileId = "drive-sf-2026",
                    updatedAt = 1_750_000_001_000L,
                ),
            ),
            scans = listOf(
                ScanDocumentEntity(
                    id = 1L,
                    title = "Invoice_2026.pdf",
                    pdfPath = "/tmp/Invoice_2026.pdf",
                    pdfSizeBytes = samplePdf.size.toLong(),
                    filterMode = "enhanced",
                    pageCount = 2,
                    folderId = 2L,
                    detectedTitle = "Invoice 2026",
                    syncUuid = scanUuid,
                    googleDriveFileId = "drive-pdf-101",
                    updatedAt = 1_750_000_002_000L,
                ),
            ),
            driveFolders = emptyList(),
            notes = emptyList(),
            driveItems = emptyList(),
        )

        val fakeClient = buildFakeDriveHttpClient(
            existingFolders = mutableListOf(
                FakeFolder(id = "root-ws", name = GoogleDriveSyncManager.ROOT_FOLDER_NAME, parentId = null),
                FakeFolder(id = "scans-root", name = GoogleDriveSyncManager.SCANS_FOLDER_NAME, parentId = "root-ws"),
            ),
            existingFiles = mutableListOf(
                FakeFile(
                    id = "manifest-id-1",
                    name = GoogleDriveSyncManager.MANIFEST_FILE_NAME,
                    parentId = "root-ws",
                    mimeType = "application/json",
                    bytes = manifestJson.toByteArray(Charsets.UTF_8),
                ),
                FakeFile(
                    id = "drive-pdf-101",
                    name = "Invoice_2026.pdf",
                    parentId = "drive-sf-2026",
                    mimeType = "application/pdf",
                    bytes = samplePdf,
                ),
            ),
        )

        val driveManager = GoogleDriveSyncManager(context, fakeClient)
        val repo = WorkshopRepository(context, db, prefs, driveSync = driveManager)

        // First login restore
        prefs.saveGoogleAccount("mehbub@example.com", "Mehbub")
        val sync1 = repo.syncAllToGoogleDrive("fake-token")
        assertTrue(sync1.isSuccess)

        val restoredFolders1 = db.scanFolderDao().getAllOnce()
        val restoredScans1 = db.scanDocumentDao().getAllOnce()
        assertEquals(2, restoredFolders1.size)
        assertEquals(1, restoredScans1.size)

        val receiptsFolder = restoredFolders1.first { it.name == "Receipts" }
        val yearFolder = restoredFolders1.first { it.name == "2026" }
        assertEquals(receiptsFolder.id, yearFolder.parentId)

        val restoredPdf = restoredScans1.first()
        assertEquals("Invoice_2026.pdf", restoredPdf.title)
        assertEquals(yearFolder.id, restoredPdf.folderId)
        assertEquals(SyncStatus.SYNCED, restoredPdf.syncStatus)
        assertTrue(File(restoredPdf.pdfPath).exists())
        assertEquals(2, ScanPdfPipeline.readPdfPageCount(restoredPdf.pdfPath))

        // Simulate second restore run (e.g., manifest re-applied after account re-login) -> ZERO duplicates
        val restoredSecondRun = repo.syncCoordinator.restoreFromManifestSnapshot(
            snapshot = snapshot,
            downloadRemoteFile = { remoteId, dest ->
                driveManager.downloadFileToLocal("fake-token", remoteId, dest)
            },
        )
        assertEquals(0, restoredSecondRun)
        assertEquals(2, db.scanFolderDao().getAllOnce().size)
        assertEquals(1, db.scanDocumentDao().getAllOnce().size)
    }

    @Test
    fun `remote newer edit while local scan modified marks CONFLICT and KeepLocal re-queues`() = runBlocking {
        prefs.saveGoogleAccount("mehbub@example.com", "Mehbub")
        val remoteFiles = mutableListOf(
            FakeFile(
                id = "remote-scan-55",
                name = "Contract.pdf",
                parentId = "legacy-scans-1",
                mimeType = "application/pdf",
                bytes = buildSamplePdfBytes(1),
                modifiedTimeIso = "2099-01-01T00:00:00.000Z", // Future remote edit
            ),
        )
        val fakeClient = buildFakeDriveHttpClient(
            existingFolders = mutableListOf(
                FakeFolder(id = "root-ws", name = GoogleDriveSyncManager.ROOT_FOLDER_NAME, parentId = null),
                FakeFolder(id = "legacy-scans-1", name = GoogleDriveSyncManager.SCANS_FOLDER_NAME, parentId = "root-ws"),
            ),
            existingFiles = remoteFiles,
        )
        val driveManager = GoogleDriveSyncManager(context, fakeClient)
        val repo = WorkshopRepository(context, db, prefs, driveSync = driveManager)

        val scan = repo.saveMultiPageScanPdf(
            pages = listOf(ScanPageDraft("p1", createSyntheticPageBitmap())),
            title = "Contract.pdf",
            filterMode = "enhanced",
            autoCrop = false,
            folderId = null,
            detectedTitle = "Contract",
        ).getOrThrow()

        // Simulate previously synced scan edited locally while remote was also updated
        val earlierSyncTime = System.currentTimeMillis() - 60_000L
        db.scanDocumentDao().update(
            scan.copy(
                googleDriveFileId = "remote-scan-55",
                syncedAt = earlierSyncTime,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING,
            )
        )
        repo.syncCoordinator.enqueueScan(db.scanDocumentDao().getById(scan.id)!!)

        val syncRes = repo.syncAllToGoogleDrive("fake-token")
        assertTrue(syncRes.isSuccess)
        val conflicted = db.scanDocumentDao().getById(scan.id)!!
        assertEquals(SyncStatus.CONFLICT, conflicted.syncStatus)

        repo.resolveScanConflictKeepLocal(conflicted.id)
        val resolvedLocal = db.scanDocumentDao().getById(conflicted.id)!!
        assertEquals(SyncStatus.PENDING, resolvedLocal.syncStatus)
        assertNotNull(db.syncQueueDao().getByKey("scan:${resolvedLocal.syncUuid}"))
    }

    private data class FakeFolder(
        val id: String,
        val name: String,
        val parentId: String?,
        val appProperties: Map<String, String> = emptyMap(),
    )

    private data class FakeFile(
        val id: String,
        val name: String,
        val parentId: String,
        val mimeType: String,
        val bytes: ByteArray,
        val modifiedTimeIso: String = "2026-12-24T04:00:00.000Z",
        val appProperties: Map<String, String> = emptyMap(),
    )

    private fun buildFakeDriveHttpClient(
        existingFolders: MutableList<FakeFolder> = mutableListOf(),
        existingFiles: MutableList<FakeFile> = mutableListOf(),
        onFolderCreated: (name: String, parentId: String) -> Unit = { _, _ -> },
        onMultipartUpload: (metaJson: JSONObject, payloadBytes: ByteArray) -> Int = { _, _ -> 200 },
    ): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val method = request.method

            fun jsonResponse(code: Int, body: String): Response = Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()

            fun bytesResponse(code: Int, bytes: ByteArray, mime: String): Response = Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("OK")
                .body(bytes.toResponseBody(mime.toMediaType()))
                .build()

            when {
                // Quota
                path == "/drive/v3/about" -> {
                    jsonResponse(200, """{"storageQuota":{"limit":"16106127360","usage":"1024","usageInDrive":"512"}}""")
                }
                // List query
                method == "GET" && path == "/drive/v3/files" -> {
                    val q = request.url.queryParameter("q").orEmpty()
                    val arr = JSONArray()
                    val isFolderQuery = q.contains("mimeType='application/vnd.google-apps.folder'")
                    val nameMatch = Regex("name\\s*=\\s*'([^']*)'").find(q)?.groupValues?.get(1)
                    val parentMatch = Regex("'([^']*)'\\s+in\\s+parents").find(q)?.groupValues?.get(1)
                    val appPropMatch = Regex("key='([^']*)'\\s+and\\s+value='([^']*)'").find(q)
                    if (isFolderQuery) {
                        existingFolders.filter { f ->
                            val okName = nameMatch == null || f.name == nameMatch
                            val okParent = parentMatch == null || f.parentId == parentMatch
                            val okProp = appPropMatch == null || f.appProperties[appPropMatch.groupValues[1]] == appPropMatch.groupValues[2]
                            okName && okParent && okProp
                        }.forEach { f ->
                            arr.put(JSONObject().put("id", f.id).put("name", f.name))
                        }
                    } else {
                        existingFiles.filter { file ->
                            val okName = nameMatch == null || file.name == nameMatch
                            val okParent = parentMatch == null || file.parentId == parentMatch
                            val okProp = appPropMatch == null || file.appProperties[appPropMatch.groupValues[1]] == appPropMatch.groupValues[2]
                            okName && okParent && okProp
                        }.forEach { file ->
                            arr.put(
                                JSONObject()
                                    .put("id", file.id)
                                    .put("name", file.name)
                                    .put("mimeType", file.mimeType)
                                    .put("size", file.bytes.size.toString())
                                    .put("modifiedTime", file.modifiedTimeIso)
                                    .put("trashed", false)
                            )
                        }
                    }
                    jsonResponse(200, JSONObject().put("files", arr).toString())
                }
                // Get metadata or download media
                method == "GET" && path.startsWith("/drive/v3/files/") -> {
                    val fileId = path.removePrefix("/drive/v3/files/")
                    val alt = request.url.queryParameter("alt")
                    if (alt == "media") {
                        val file = existingFiles.firstOrNull { it.id == fileId }
                        if (file != null) {
                            bytesResponse(200, file.bytes, file.mimeType)
                        } else {
                            jsonResponse(404, """{"error":"Not found"}""")
                        }
                    } else {
                        val folder = existingFolders.firstOrNull { it.id == fileId }
                        val file = existingFiles.firstOrNull { it.id == fileId }
                        when {
                            folder != null -> jsonResponse(
                                200,
                                JSONObject()
                                    .put("id", folder.id)
                                    .put("name", folder.name)
                                    .put("mimeType", "application/vnd.google-apps.folder")
                                    .put("trashed", false)
                                    .toString(),
                            )
                            file != null -> jsonResponse(
                                200,
                                JSONObject()
                                    .put("id", file.id)
                                    .put("name", file.name)
                                    .put("mimeType", file.mimeType)
                                    .put("size", file.bytes.size.toString())
                                    .put("modifiedTime", file.modifiedTimeIso)
                                    .put("trashed", false)
                                    .toString(),
                            )
                            else -> jsonResponse(404, """{"error":"Not found"}""")
                        }
                    }
                }
                // Create folder
                method == "POST" && path == "/drive/v3/files" -> {
                    val buf = Buffer()
                    request.body?.writeTo(buf)
                    val json = JSONObject(buf.readUtf8())
                    val name = json.optString("name")
                    val parents = json.optJSONArray("parents")
                    val parentId = if (parents != null && parents.length() > 0) parents.getString(0) else ""
                    val id = "created-${UUID.randomUUID().toString().take(8)}"
                    existingFolders.add(FakeFolder(id = id, name = name, parentId = parentId.ifBlank { null }))
                    onFolderCreated(name, parentId)
                    jsonResponse(200, JSONObject().put("id", id).put("name", name).toString())
                }
                // Multipart upload (new or update)
                (method == "POST" || method == "PATCH") && path.startsWith("/upload/drive/v3/files") -> {
                    val buf = Buffer()
                    request.body?.writeTo(buf)
                    val raw = buf.readUtf8()
                    val jsonPartMatch = Regex("\\{[^\\r\\n]*\"name\"[^\\r\\n]*\\}").find(raw)?.value ?: "{}"
                    val metaJson = runCatching { JSONObject(jsonPartMatch) }.getOrDefault(JSONObject())
                    val statusCode = onMultipartUpload(metaJson, raw.toByteArray())
                    if (statusCode !in 200..299) {
                        jsonResponse(statusCode, """{"error":"Simulated upload failure"}""")
                    } else {
                        val existingId = path.removePrefix("/upload/drive/v3/files").trimStart('/')
                        val id = existingId.ifBlank { "file-${UUID.randomUUID().toString().take(8)}" }
                        val name = metaJson.optString("name", "uploaded")
                        val mime = metaJson.optString("mimeType", "application/octet-stream")
                        val parents = metaJson.optJSONArray("parents")
                        val parentId = if (parents != null && parents.length() > 0) parents.getString(0) else ""
                        existingFiles.removeAll { it.id == id }
                        existingFiles.add(FakeFile(id, name, parentId, mime, raw.toByteArray()))
                        jsonResponse(
                            200,
                            JSONObject()
                                .put("id", id)
                                .put("name", name)
                                .put("mimeType", mime)
                                .toString(),
                        )
                    }
                }
                method == "PATCH" && path.startsWith("/drive/v3/files/") -> {
                    val id = path.removePrefix("/drive/v3/files/")
                    jsonResponse(200, JSONObject().put("id", id).toString())
                }
                else -> jsonResponse(404, """{"error":"Unhandled path $method $path"}""")
            }
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }
}
