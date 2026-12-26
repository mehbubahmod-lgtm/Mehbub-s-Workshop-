package com.example.data.prayer

import android.content.Context
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

object PrayerLocationSearchService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun encodeLocationJson(location: PrayerLocation?): String {
        if (location == null) return ""
        return JSONObject().apply {
            put("id", location.id)
            put("nameBn", location.nameBn)
            put("nameEn", location.nameEn)
            put("latitude", location.latitude)
            put("longitude", location.longitude)
            put("timeZoneId", location.timeZoneId)
            put("isAutoGps", location.isAutoGps)
        }.toString()
    }

    fun decodeLocationJson(raw: String?): PrayerLocation? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return@runCatching null
            }
            val tz = obj.optString("timeZoneId").takeIf { it.isNotBlank() } ?: TimeZone.getDefault().id
            val nameEn = obj.optString("nameEn").ifBlank { obj.optString("nameBn") }
            val nameBn = obj.optString("nameBn").ifBlank { nameEn }
            if (nameEn.isBlank()) return@runCatching null
            PrayerLocation(
                id = obj.optString("id").ifBlank { "manual_${lat}_${lon}" },
                nameBn = nameBn,
                nameEn = nameEn,
                latitude = lat,
                longitude = lon,
                timeZoneId = tz,
                isAutoGps = obj.optBoolean("isAutoGps", false),
            )
        }.getOrNull()
    }

    fun buildCustomLocation(
        name: String,
        latitudeText: String,
        longitudeText: String,
        timeZoneId: String,
    ): PrayerLocation? {
        val lat = latitudeText.trim().replace(',', '.').toDoubleOrNull() ?: return null
        val lon = longitudeText.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val cleanedTz = timeZoneId.trim().takeIf { id ->
            id.isNotEmpty() && TimeZone.getAvailableIDs().contains(id)
        } ?: TimeZone.getDefault().id
        val fallbackLabel = String.format(Locale.US, "%.2f, %.2f", lat, lon)
        val display = name.trim().ifEmpty { fallbackLabel }
        return PrayerLocation(
            id = "custom_${String.format(Locale.US, "%.4f_%.4f", lat, lon)}",
            nameBn = display,
            nameEn = display,
            latitude = lat,
            longitude = lon,
            timeZoneId = cleanedTz,
            isAutoGps = false,
        )
    }

    suspend fun searchLocations(
        context: Context,
        query: String,
    ): List<PrayerLocation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val remote = searchViaOpenMeteo(trimmed)
        if (remote.isNotEmpty()) return@withContext remote

        searchViaGeocoder(context, trimmed)
    }

    private fun searchViaOpenMeteo(query: String): List<PrayerLocation> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=12&language=en&format=json"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching emptyList()
                val body = response.body?.string() ?: return@runCatching emptyList()
                val root = JSONObject(body)
                val results = root.optJSONArray("results") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val obj = results.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        val lat = obj.optDouble("latitude", Double.NaN)
                        val lon = obj.optDouble("longitude", Double.NaN)
                        if (name.isEmpty() || lat.isNaN() || lon.isNaN()) continue
                        val admin1 = obj.optString("admin1").trim()
                        val country = obj.optString("country").trim()
                        val tz = obj.optString("timezone").trim().ifEmpty { TimeZone.getDefault().id }
                        val idVal = obj.optLong("id", i.toLong())
                        val parts = buildList {
                            add(name)
                            if (admin1.isNotEmpty() && !admin1.equals(name, ignoreCase = true)) {
                                add(admin1)
                            }
                            if (country.isNotEmpty() && !country.equals(admin1, ignoreCase = true)) {
                                add(country)
                            }
                        }
                        val fullName = parts.joinToString(", ")
                        add(
                            PrayerLocation(
                                id = "om_$idVal",
                                nameBn = name,
                                nameEn = fullName,
                                latitude = lat,
                                longitude = lon,
                                timeZoneId = tz,
                                isAutoGps = false,
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun searchViaGeocoder(
        context: Context,
        query: String,
    ): List<PrayerLocation> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_500L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocationName(query, 8) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            }.orEmpty()
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 8).orEmpty()
            }.getOrDefault(emptyList())
        }

        val defaultTz = TimeZone.getDefault().id
        return addresses.mapIndexedNotNull { index, addr ->
            val lat = addr.latitude
            val lon = addr.longitude
            val primary = addr.locality?.trim()?.takeIf { it.isNotEmpty() }
                ?: addr.subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
                ?: addr.featureName?.trim()?.takeIf { it.isNotEmpty() }
                ?: addr.adminArea?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapIndexedNotNull null
            val parts = listOfNotNull(
                primary,
                addr.adminArea?.trim()?.takeIf { it.isNotEmpty() && !it.equals(primary, ignoreCase = true) },
                addr.countryName?.trim()?.takeIf { it.isNotEmpty() },
            )
            PrayerLocation(
                id = "geo_${index}_${String.format(Locale.US, "%.3f_%.3f", lat, lon)}",
                nameBn = primary,
                nameEn = parts.joinToString(", "),
                latitude = lat,
                longitude = lon,
                timeZoneId = defaultTz,
                isAutoGps = false,
            )
        }
    }
}
