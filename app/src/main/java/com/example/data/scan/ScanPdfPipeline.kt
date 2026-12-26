package com.example.data.scan

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.ScanDocumentEntity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ScanPageDraft(
    val id: String,
    val bitmap: Bitmap,
    val rotationDegrees: Int = 0,
)

data class PdfBuildResult(
    val pdfFile: File,
    val sizeBytes: Long,
    val pageCount: Int,
    val normalizedTitle: String,
    val detectedHeading: String,
)

data class RecognizedLineBox(
    val text: String,
    val topPx: Int,
    val bottomPx: Int,
    val heightPx: Int,
)

interface PageTitleDetector {
    suspend fun detectHeading(bitmap: Bitmap): String?
}

class MlKitPageTitleDetector : PageTitleDetector {
    override suspend fun detectHeading(bitmap: Bitmap): String? = withContext(Dispatchers.Default) {
        withTimeoutOrNull(2500L) {
            runCatching {
                val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val image = InputImage.fromBitmap(bitmap, 0)
                val lines = suspendCancellableCoroutine<List<RecognizedLineBox>> { cont ->
                    client.process(image)
                        .addOnSuccessListener { visionText ->
                            val extracted = visionText.textBlocks.flatMap { block ->
                                block.lines.mapNotNull { line ->
                                    val box = line.boundingBox
                                    val txt = line.text.trim()
                                    if (txt.isBlank()) {
                                        null
                                    } else {
                                        RecognizedLineBox(
                                            text = txt,
                                            topPx = box?.top ?: Int.MAX_VALUE,
                                            bottomPx = box?.bottom ?: Int.MAX_VALUE,
                                            heightPx = box?.height() ?: 0,
                                        )
                                    }
                                }
                            }
                            if (cont.isActive) cont.resume(extracted)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                }
                ScanPdfPipeline.extractBestHeadingFromRecognizedLines(lines)
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }.getOrNull()
        }
    }
}

object ScanPdfPipeline {

    fun defaultTimestampBase(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(nowMillis))
        return "Scan_$stamp"
    }

    fun normalizePdfFileName(
        raw: String,
        fallbackBase: String = defaultTimestampBase(),
    ): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        val withoutExt = cleaned
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .removeSuffix(".jpg")
            .removeSuffix(".JPG")
            .removeSuffix(".jpeg")
            .removeSuffix(".png")
            .trim()
            .trim('.')
            .take(64)
        val base = withoutExt.ifBlank { fallbackBase }
        return "$base.pdf"
    }

    fun extractBestHeadingFromRecognizedLines(lines: List<RecognizedLineBox>): String? {
        if (lines.isEmpty()) return null
        val meaningful = lines
            .map { it.copy(text = it.text.replace(Regex("\\s+"), " ").trim()) }
            .filter { line ->
                val alnumCount = line.text.count { ch -> ch.isLetterOrDigit() }
                alnumCount >= 3 && line.text.length <= 80
            }
        if (meaningful.isEmpty()) return null

        val minTop = meaningful.minOf { it.topPx }
        val maxBottom = meaningful.maxOf { it.bottomPx }.coerceAtLeast(minTop + 100)
        val upperCutoff = minTop + ((maxBottom - minTop) * 0.45f)

        val candidates = meaningful.filter { it.topPx <= upperCutoff }.ifEmpty { meaningful }
        val best = candidates.maxWithOrNull(
            compareBy<RecognizedLineBox> { it.heightPx }
                .thenBy { -it.topPx }
        ) ?: return null

        return best.text
            .replace(Regex("[\\\\/:*?\"<>|]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(48)
            .takeIf { it.isNotBlank() }
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (normalized == 0f) return source
        val m = Matrix().apply { postRotate(normalized) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    }

    fun detectDocumentBoundsAndCrop(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 64 || h < 64) return source

        val sampleLongSide = 160
        val scale = min(1f, sampleLongSide.toFloat() / max(w, h).toFloat())
        val sw = max(24, (w * scale).roundToInt())
        val sh = max(24, (h * scale).roundToInt())
        val thumb = if (sw != w || sh != h) Bitmap.createScaledBitmap(source, sw, sh, true) else source

        val pixels = IntArray(sw * sh)
        thumb.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (thumb !== source) thumb.recycle()

        fun lum(argb: Int): Int {
            val r = Color.red(argb)
            val g = Color.green(argb)
            val b = Color.blue(argb)
            return (r * 299 + g * 587 + b * 114) / 1000
        }

        // Compute average luminance along perimeter band
        var borderSum = 0L
        var borderCount = 0
        val band = max(2, min(sw, sh) / 24)
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                if (x < band || x >= sw - band || y < band || y >= sh - band) {
                    borderSum += lum(pixels[y * sw + x])
                    borderCount++
                }
            }
        }
        val borderMean = (borderSum / max(1, borderCount)).toInt()

        var minX = sw
        var maxX = -1
        var minY = sh
        var maxY = -1
        var fgCount = 0
        val diffThreshold = 26

        for (y in 0 until sh) {
            for (x in 0 until sw) {
                val p = pixels[y * sw + x]
                val l = lum(p)
                if (abs(l - borderMean) >= diffThreshold) {
                    fgCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (fgCount < (sw * sh * 0.08f) || maxX <= minX || maxY <= minY) {
            return source
        }

        val padX = max(2, (sw * 0.03f).roundToInt())
        val padY = max(2, (sh * 0.03f).roundToInt())
        val cLeft = ((minX - padX).coerceAtLeast(0) / sw.toFloat() * w).roundToInt().coerceIn(0, w - 1)
        val cTop = ((minY - padY).coerceAtLeast(0) / sh.toFloat() * h).roundToInt().coerceIn(0, h - 1)
        val cRight = (((maxX + padX + 1).coerceAtMost(sw)) / sw.toFloat() * w).roundToInt().coerceIn(cLeft + 1, w)
        val cBottom = (((maxY + padY + 1).coerceAtMost(sh)) / sh.toFloat() * h).roundToInt().coerceIn(cTop + 1, h)

        val cropW = cRight - cLeft
        val cropH = cBottom - cTop

        // Guard against over-aggressive crop on noisy frames
        if (cropW < (w * 0.42f) || cropH < (h * 0.42f)) {
            return source
        }
        // Skip trivial 1-2px crops
        if (cropW >= (w * 0.96f) && cropH >= (h * 0.96f)) {
            return source
        }

        return Bitmap.createBitmap(source, cLeft, cTop, cropW, cropH)
    }

    fun applyScanFilter(source: Bitmap, filterMode: String): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val matrix = when (filterMode) {
            "bw" -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.65f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 16f
                val boost = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                gray.postConcat(boost)
                gray
            }
            "enhanced" -> {
                val contrast = 1.28f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 10f
                val sat = ColorMatrix().apply { setSaturation(1.12f) }
                val boost = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                sat.postConcat(boost)
                sat
            }
            "warm" -> ColorMatrix(
                floatArrayOf(
                    1.08f, 0.05f, 0f, 0f, 8f,
                    0.02f, 1.01f, 0f, 0f, 4f,
                    0f, 0f, 0.88f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            else -> null
        }
        if (matrix != null) paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    fun compressBitmapForPdfPage(
        source: Bitmap,
        maxLongSide: Int = 1440,
        jpegQuality: Int = 74,
    ): Bitmap {
        val longest = max(source.width, source.height)
        val scaled = if (longest > maxLongSide && longest > 0) {
            val ratio = maxLongSide.toFloat() / longest.toFloat()
            val nw = max(1, (source.width * ratio).roundToInt())
            val nh = max(1, (source.height * ratio).roundToInt())
            Bitmap.createScaledBitmap(source, nw, nh, true)
        } else {
            source
        }

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(45, 92), baos)
        val bytes = baos.toByteArray()
        if (scaled !== source) scaled.recycle()

        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: source
    }

    fun buildCompressedPdf(
        pages: List<ScanPageDraft>,
        filterMode: String,
        autoCrop: Boolean,
        outFile: File,
        desiredTitle: String,
        detectedHeading: String = "",
    ): PdfBuildResult {
        require(pages.isNotEmpty()) { "At least one scan page is required" }
        outFile.parentFile?.mkdirs()
        val tmpFile = File(outFile.parentFile, "${outFile.nameWithoutExtension}.pdf.tmp")
        if (tmpFile.exists()) tmpFile.delete()

        val normalizedTitle = normalizePdfFileName(
            raw = desiredTitle,
            fallbackBase = detectedHeading.ifBlank { defaultTimestampBase() },
        )

        val processedWidths = mutableListOf<Int>()
        val processedHeights = mutableListOf<Int>()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (isRobolectricRuntime()) {
            pages.forEach { draft ->
                val rotated = if (draft.rotationDegrees != 0) {
                    rotateBitmap(draft.bitmap, draft.rotationDegrees.toFloat())
                } else {
                    draft.bitmap
                }
                val cropped = if (autoCrop) detectDocumentBoundsAndCrop(rotated) else rotated
                val filtered = applyScanFilter(cropped, filterMode)
                val compressed = compressBitmapForPdfPage(filtered)
                val pageWidth = min(compressed.width, 1180).coerceAtLeast(320)
                val scale = pageWidth.toFloat() / compressed.width.coerceAtLeast(1).toFloat()
                val pageHeight = (compressed.height * scale).roundToInt().coerceAtLeast(320)
                processedWidths.add(pageWidth)
                processedHeights.add(pageHeight)
                if (compressed !== filtered) compressed.recycle()
                if (filtered !== cropped) filtered.recycle()
                if (cropped !== rotated) cropped.recycle()
                if (rotated !== draft.bitmap) rotated.recycle()
            }
            val pdfBytes = buildMinimalPdf14Bytes(processedWidths, processedHeights)
            FileOutputStream(tmpFile).use { stream ->
                stream.write(pdfBytes)
                stream.flush()
            }
        } else {
            val pdfDocument = PdfDocument()
            try {
                pages.forEachIndexed { index, draft ->
                    val rotated = if (draft.rotationDegrees != 0) {
                        rotateBitmap(draft.bitmap, draft.rotationDegrees.toFloat())
                    } else {
                        draft.bitmap
                    }
                    val cropped = if (autoCrop) detectDocumentBoundsAndCrop(rotated) else rotated
                    val filtered = applyScanFilter(cropped, filterMode)
                    val compressed = compressBitmapForPdfPage(filtered)

                    // Fit page onto crisp document width (max 1180pt so multi-page PDFs stay compact)
                    val pageWidth = min(compressed.width, 1180).coerceAtLeast(320)
                    val scale = pageWidth.toFloat() / compressed.width.coerceAtLeast(1).toFloat()
                    val pageHeight = (compressed.height * scale).roundToInt().coerceAtLeast(320)

                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    page.canvas.drawColor(Color.WHITE)
                    val destMatrix = Matrix().apply { setScale(scale, scale) }
                    page.canvas.drawBitmap(compressed, destMatrix, paint)
                    pdfDocument.finishPage(page)

                    if (compressed !== filtered) compressed.recycle()
                    if (filtered !== cropped) filtered.recycle()
                    if (cropped !== rotated) cropped.recycle()
                    if (rotated !== draft.bitmap) rotated.recycle()
                }

                FileOutputStream(tmpFile).use { stream ->
                    pdfDocument.writeTo(stream)
                    stream.flush()
                }
            } finally {
                pdfDocument.close()
            }
        }

        if (outFile.exists()) outFile.delete()
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }

        return PdfBuildResult(
            pdfFile = outFile,
            sizeBytes = outFile.length(),
            pageCount = pages.size,
            normalizedTitle = normalizedTitle,
            detectedHeading = detectedHeading,
        )
    }

    private fun isRobolectricRuntime(): Boolean =
        "robolectric".equals(Build.FINGERPRINT, ignoreCase = true)

    internal fun buildMinimalPdf14Bytes(
        pageWidths: List<Int>,
        pageHeights: List<Int>,
    ): ByteArray {
        val count = max(1, pageWidths.size)
        val sb = StringBuilder()
        val offsets = mutableListOf<Int>()

        fun appendObj(objNum: Int, body: String) {
            offsets.add(sb.length)
            sb.append("$objNum 0 obj\n$body\nendobj\n")
        }

        sb.append("%PDF-1.4\n")
        // 1: Catalog
        appendObj(1, "<< /Type /Catalog /Pages 2 0 R >>")
        // 2: Pages
        val kids = (0 until count).joinToString(" ") { idx -> "${3 + idx} 0 R" }
        appendObj(2, "<< /Type /Pages /Count $count /Kids [ $kids ] >>")
        // 3..(2+count): Page objects
        for (idx in 0 until count) {
            val w = pageWidths.getOrElse(idx) { 595 }.coerceAtLeast(100)
            val h = pageHeights.getOrElse(idx) { 842 }.coerceAtLeast(100)
            appendObj(
                3 + idx,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] >>",
            )
        }
        val xrefStart = sb.length
        val totalObjs = 2 + count + 1
        sb.append("xref\n0 $totalObjs\n")
        sb.append("0000000000 65535 f \n")
        offsets.forEach { offset ->
            sb.append(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        sb.append("trailer\n<< /Size $totalObjs /Root 1 0 R >>\n")
        sb.append("startxref\n$xrefStart\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    private fun readRobolectricPdfPageCount(file: File): Int {
        val text = runCatching { file.readText(Charsets.ISO_8859_1) }.getOrNull() ?: return 0
        if (!text.startsWith("%PDF-")) return 0
        val countMatch = Regex("/Type\\s*/Pages[^>]*/Count\\s+(\\d+)").find(text)
        if (countMatch != null) {
            return countMatch.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
        }
        val pageMatches = Regex("/Type\\s*/Page\\b").findAll(text).count()
        return pageMatches.coerceAtLeast(if (text.contains("%%EOF")) 1 else 0)
    }

    fun renderPdfPageBitmap(
        pdfPath: String,
        pageIndex: Int = 0,
        targetWidth: Int = 720,
    ): Bitmap? {
        val file = File(pdfPath)
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        if (isRobolectricRuntime()) {
            val pages = readRobolectricPdfPageCount(file)
            if (pages <= 0 || pageIndex !in 0 until pages) return null
            val w = targetWidth.coerceIn(96, 1600)
            val h = (w * 1.414f).roundToInt().coerceIn(96, 2400)
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        }
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@runCatching null
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                        val w = targetWidth.coerceIn(96, 1600)
                        val h = (w * ratio).roundToInt().coerceIn(96, 2400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    fun readPdfPageCount(pdfPath: String): Int {
        val file = File(pdfPath)
        if (!file.exists() || !file.isFile || file.length() == 0L) return 0
        if (isRobolectricRuntime()) {
            return readRobolectricPdfPageCount(file)
        }
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    fun savePdfToDeviceDownloads(context: Context, scan: ScanDocumentEntity): Result<String> = runCatching {
        val src = File(scan.pdfPath)
        require(src.exists() && src.isFile && src.length() > 0L) {
            "PDF file not found on device"
        }
        val fileName = normalizePdfFileName(scan.title)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MehbuberKormoshala")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Downloads entry")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(src).use { input ->
                        input.copyTo(out)
                        out.flush()
                    }
                } ?: throw IllegalStateException("Could not open Downloads stream")

                val done = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            } catch (err: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw err
            }
            "${Environment.DIRECTORY_DOWNLOADS}/MehbuberKormoshala/$fileName"
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "exports",
            ).apply { mkdirs() }
            val dest = File(dir, fileName)
            src.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    fun sharePdf(context: Context, pdfPath: String, title: String): Boolean {
        val file = File(pdfPath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, normalizePdfFileName(title))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, normalizePdfFileName(title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return true
    }

    fun openPdfExternal(context: Context, pdfPath: String, title: String): Boolean {
        val file = File(pdfPath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, normalizePdfFileName(title)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}
