package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.location.Address
import android.location.Geocoder
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import com.example.data.local.DriveItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

data class MediaMetadata(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val captureTimestampMs: Long? = null,
    val durationMs: Long? = null,
    val durationLabel: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

object MediaMetadataHelper {
    private val metadataCache = ConcurrentHashMap<String, MediaMetadata>()
    private val geocodeCache = ConcurrentHashMap<String, String>()

    // Cache decoded video frames (approx ~20 MB max) so timeline scrolling stays silky smooth
    private val videoThumbCache = object : LruCache<String, Bitmap>(20 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun extractMediaMetadata(
        context: Context,
        item: DriveItemEntity,
    ): MediaMetadata {
        val cacheKey = "${item.id}:${item.localPath}:${item.updatedAt}"
        metadataCache[cacheKey]?.let { return it }

        val computed = withContext(Dispatchers.IO) {
            val file = File(item.localPath)
            if (!file.exists() || file.length() == 0L) {
                return@withContext MediaMetadata(captureTimestampMs = item.createdAt.takeIf { it > 0L } ?: item.updatedAt)
            }

            var lat: Double? = null
            var lon: Double? = null
            var captureMs: Long? = null
            var durationMs: Long? = null
            var width: Int? = null
            var height: Int? = null

            if (item.fileType == "image" || item.fileType == "scan") {
                runCatching {
                    val exif = ExifInterface(file.absolutePath)
                    val latRaw = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
                    val latRef = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF)
                    val lonRaw = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
                    val lonRef = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF)
                    val parsedLat = parseExifRationalCoordinate(latRaw, latRef)
                    val parsedLon = parseExifRationalCoordinate(lonRaw, lonRef)
                    if (parsedLat != null && parsedLon != null) {
                        lat = parsedLat
                        lon = parsedLon
                    } else {
                        @Suppress("DEPRECATION")
                        val latLong = FloatArray(2)
                        @Suppress("DEPRECATION")
                        if (exif.getLatLong(latLong)) {
                            lat = latLong[0].toDouble()
                            lon = latLong[1].toDouble()
                        }
                    }

                    val dateRaw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                    captureMs = parseExifDateTime(dateRaw)

                    val w = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                    val h = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                    if (w > 0 && h > 0) {
                        width = w
                        height = h
                    }
                }
            } else if (item.fileType == "video") {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val locRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                    parseIso6709Location(locRaw)?.let { (parsedLat, parsedLon) ->
                        lat = parsedLat
                        lon = parsedLon
                    }
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                        ?.takeIf { it > 0L }
                    captureMs = parseVideoDate(
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                    )
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                } catch (_: Throwable) {
                    // Ignore malformed container metadata
                } finally {
                    runCatching { retriever.release() }
                }
            }

            val resolvedLocation = if (lat != null && lon != null && isValidCoordinate(lat!!, lon!!)) {
                resolvePlaceName(context, lat!!, lon!!) ?: formatCoordinates(lat!!, lon!!)
            } else {
                null
            }

            MediaMetadata(
                latitude = lat,
                longitude = lon,
                locationLabel = resolvedLocation,
                captureTimestampMs = captureMs ?: file.lastModified().takeIf { it > 0L } ?: item.updatedAt,
                durationMs = durationMs,
                durationLabel = durationMs?.let(::formatDuration),
                width = width,
                height = height,
            )
        }

        metadataCache[cacheKey] = computed
        return computed
    }

    suspend fun extractVideoThumbnail(
        localPath: String,
        updatedAt: Long,
    ): Bitmap? {
        val key = "$localPath:$updatedAt"
        videoThumbCache.get(key)?.let { return it }

        val bitmap = withContext(Dispatchers.IO) {
            val file = File(localPath)
            if (!file.exists() || file.length() == 0L) return@withContext null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val durationUs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L) * 1000L
                val targetTimeUs = if (durationUs > 1_000_000L) 1_000_000L else (durationUs / 3L).coerceAtLeast(0L)

                val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        targetTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        420,
                        420,
                    ) ?: retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } else {
                    retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                rawFrame?.let { bmp -> scaleDownIfNeeded(bmp, 420) }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        if (bitmap != null) {
            videoThumbCache.put(key, bitmap)
        }
        return bitmap
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).roundToInt().coerceAtLeast(1)
        val nh = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private suspend fun resolvePlaceName(
        context: Context,
        lat: Double,
        lon: Double,
    ): String? {
        val key = String.format(Locale.US, "%.3f,%.3f", lat, lon)
        geocodeCache[key]?.let { return it }

        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        val address: Address? = withTimeoutOrNull(2500L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(
                            lat,
                            lon,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            },
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
            }
        }

        val formatted = formatAddressLabel(address)
        if (!formatted.isNullOrBlank()) {
            geocodeCache[key] = formatted
        }
        return formatted
    }

    fun formatAddressLabel(address: Address?): String? {
        if (address == null) return null
        val primary = listOfNotNull(
            address.subLocality?.trim()?.takeIf { it.isNotEmpty() },
            address.locality?.trim()?.takeIf { it.isNotEmpty() },
            address.subAdminArea?.trim()?.takeIf { it.isNotEmpty() },
            address.adminArea?.trim()?.takeIf { it.isNotEmpty() },
        ).firstOrNull()
        val secondary = listOfNotNull(
            address.adminArea?.trim()?.takeIf { it.isNotEmpty() && it != primary },
            address.countryName?.trim()?.takeIf { it.isNotEmpty() && it != primary },
        ).firstOrNull()

        return when {
            primary != null && secondary != null -> "$primary, $secondary"
            primary != null -> primary
            secondary != null -> secondary
            else -> address.featureName?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    fun parseExifRationalCoordinate(raw: String?, ref: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        fun parseRational(token: String): Double? {
            val split = token.split('/')
            return if (split.size == 2) {
                val num = split[0].toDoubleOrNull() ?: return null
                val den = split[1].toDoubleOrNull() ?: return null
                if (den == 0.0) null else num / den
            } else {
                token.toDoubleOrNull()
            }
        }

        val deg = parseRational(parts[0]) ?: return null
        val min = if (parts.size > 1) parseRational(parts[1]) ?: 0.0 else 0.0
        val sec = if (parts.size > 2) parseRational(parts[2]) ?: 0.0 else 0.0
        var decimal = abs(deg) + (abs(min) / 60.0) + (abs(sec) / 3600.0)
        if (ref.equals("S", ignoreCase = true) || ref.equals("W", ignoreCase = true) || deg < 0) {
            decimal = -decimal
        }
        return decimal.takeIf { it != 0.0 && !it.isNaN() && !it.isInfinite() }
    }

    fun parseIso6709Location(raw: String?): Pair<Double, Double>? {
        if (raw.isNullOrBlank()) return null
        val regex = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)(?:[+-]\d+(?:\.\d+)?)?/?$""")
        val match = regex.find(raw.trim()) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        return if (isValidCoordinate(lat, lon)) lat to lon else null
    }

    fun isValidCoordinate(lat: Double, lon: Double): Boolean {
        if (lat.isNaN() || lon.isNaN() || lat.isInfinite() || lon.isInfinite()) return false
        if (lat == 0.0 && lon == 0.0) return false
        return lat in -90.0..90.0 && lon in -180.0..180.0
    }

    fun formatCoordinates(lat: Double, lon: Double): String {
        val latHem = if (lat >= 0) "N" else "S"
        val lonHem = if (lon >= 0) "E" else "W"
        return String.format(Locale.US, "%.4f° %s, %.4f° %s", abs(lat), latHem, abs(lon), lonHem)
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun parseExifDateTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim()
        val formats = listOf("yyyy:MM:dd HH:mm:ss", "yyyy-MM-dd HH:mm:ss")
        for (pattern in formats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }

    fun parseVideoDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim()
        val utcFormats = listOf(
            "yyyyMMdd'T'HHmmss.SSS'Z'",
            "yyyyMMdd'T'HHmmss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyyMMdd HHmmss",
        )
        for (pattern in utcFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }
}
