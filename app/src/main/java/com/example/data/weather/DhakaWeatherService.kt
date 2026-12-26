package com.example.data.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class WeatherConditionKind {
    CLEAR,
    PARTLY_CLOUDY,
    OVERCAST,
    FOG,
    DRIZZLE,
    RAIN,
    STORM,
    SNOW,
}

data class DhakaWeather(
    val temperatureCelsius: Int,
    val apparentCelsius: Int,
    val condition: WeatherConditionKind,
    val isDaytime: Boolean,
    val locationName: String,
    val isAutoLocated: Boolean = true,
    val rainForecastBn: String = "আগামী ২৪ ঘণ্টায় বৃষ্টির সম্ভাবনা নেই",
    val isRainExpectedSoon: Boolean = false,
    val humidityPercent: Int? = null,
    val windSpeedKmh: Int? = null,
    val sunriseLabel: String? = null,
    val sunsetLabel: String? = null,
    val fetchedAtMillis: Long,
) {
    fun bengaliConditionLabel(): String = when (condition) {
        WeatherConditionKind.CLEAR -> if (isDaytime) "পরিষ্কার আকাশ" else "পরিষ্কার রাত"
        WeatherConditionKind.PARTLY_CLOUDY -> "আংশিক মেঘলা"
        WeatherConditionKind.OVERCAST -> "মেঘলা আকাশ"
        WeatherConditionKind.FOG -> "কুয়াশাচ্ছন্ন"
        WeatherConditionKind.DRIZZLE -> "গুঁড়ি গুঁড়ি বৃষ্টি"
        WeatherConditionKind.RAIN -> "বৃষ্টিপাত"
        WeatherConditionKind.STORM -> "বজ্রসহ বৃষ্টি"
        WeatherConditionKind.SNOW -> "তুষারপাত"
    }
}

object DhakaWeatherService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchCurrentWeather(
        latitude: Double,
        longitude: Double,
        locationName: String,
    ): DhakaWeather? = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=%.5f&longitude=%.5f" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,showers,weather_code,wind_speed_10m" +
                    "&minutely_15=precipitation,weather_code" +
                    "&forecast_minutely_15=24" +
                    "&hourly=precipitation_probability,precipitation,weather_code" +
                    "&forecast_hours=24" +
                    "&daily=sunrise,sunset" +
                    "&forecast_days=1" +
                    "&timezone=auto",
                latitude,
                longitude,
            )
            val request = Request.Builder()
                .url(endpoint)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string() ?: return@runCatching null
                val root = JSONObject(body)
                val current = root.optJSONObject("current") ?: return@runCatching null
                val temp = current.optDouble("temperature_2m", Double.NaN)
                if (temp.isNaN()) return@runCatching null
                val apparent = current.optDouble("apparent_temperature", temp)
                val humidity = current.optDouble("relative_humidity_2m", Double.NaN)
                    .takeIf { !it.isNaN() }?.roundToInt()?.coerceIn(0, 100)
                val windSpeed = current.optDouble("wind_speed_10m", Double.NaN)
                    .takeIf { !it.isNaN() }?.roundToInt()?.coerceAtLeast(0)
                val currentPrecip = current.optDouble("precipitation", 0.0)
                val currentRain = current.optDouble("rain", 0.0)
                val currentShowers = current.optDouble("showers", 0.0)
                val activeLiquidRain = maxOf(currentPrecip, currentRain, currentShowers)
                val code = current.optInt("weather_code", 0)
                val isDay = current.optInt("is_day", 1) == 1
                var condition = mapWmoCode(code)
                if (condition !in setOf(
                        WeatherConditionKind.DRIZZLE,
                        WeatherConditionKind.RAIN,
                        WeatherConditionKind.STORM,
                        WeatherConditionKind.SNOW,
                    ) && activeLiquidRain >= 0.1
                ) {
                    condition = if (activeLiquidRain >= 1.0) {
                        WeatherConditionKind.RAIN
                    } else {
                        WeatherConditionKind.DRIZZLE
                    }
                }

                val currentIsoTime = current.optString("time", "")
                val minutely15 = root.optJSONObject("minutely_15")
                val hourly = root.optJSONObject("hourly")
                val (rainLabel, expectedSoon) = buildRainForecastSummary(
                    condition = condition,
                    currentIsoTime = currentIsoTime,
                    minutely15 = minutely15,
                    hourly = hourly,
                )

                val daily = root.optJSONObject("daily")
                val sunriseLabel = daily?.optJSONArray("sunrise")?.optString(0, "")
                    ?.let(::formatSolarIsoToBengali)
                val sunsetLabel = daily?.optJSONArray("sunset")?.optString(0, "")
                    ?.let(::formatSolarIsoToBengali)

                DhakaWeather(
                    temperatureCelsius = temp.roundToInt(),
                    apparentCelsius = apparent.roundToInt(),
                    condition = condition,
                    isDaytime = isDay,
                    locationName = locationName.ifBlank { "বর্তমান অবস্থান" },
                    isAutoLocated = true,
                    rainForecastBn = rainLabel,
                    isRainExpectedSoon = expectedSoon,
                    humidityPercent = humidity,
                    windSpeedKmh = windSpeed,
                    sunriseLabel = sunriseLabel,
                    sunsetLabel = sunsetLabel,
                    fetchedAtMillis = System.currentTimeMillis(),
                )
            }
        }.getOrNull()
    }

    private fun buildRainForecastSummary(
        condition: WeatherConditionKind,
        currentIsoTime: String,
        minutely15: JSONObject?,
        hourly: JSONObject?,
    ): Pair<String, Boolean> {
        if (condition == WeatherConditionKind.DRIZZLE ||
            condition == WeatherConditionKind.RAIN ||
            condition == WeatherConditionKind.STORM
        ) {
            return "এখন বৃষ্টি হচ্ছে" to true
        }

        val currentDate = currentIsoTime.substringBefore('T', "")
        val currentMinuteKey = currentIsoTime.take(16)
        val currentHourPrefix = currentIsoTime.take(13)

        // 1. High-resolution 15-minute nowcast for the next 6 hours
        val mTimes = minutely15?.optJSONArray("time")
        val mPrecips = minutely15?.optJSONArray("precipitation")
        val mCodes = minutely15?.optJSONArray("weather_code")
        if (mTimes != null) {
            for (i in 0 until mTimes.length()) {
                val iso = mTimes.optString(i, "")
                if (iso.length < 16) continue
                if (currentMinuteKey.isNotEmpty() && iso.take(16) <= currentMinuteKey) continue

                val precip = mPrecips?.optDouble(i, 0.0) ?: 0.0
                val wCode = mCodes?.optInt(i, 0) ?: 0
                if (isRainWmoCode(wCode) || precip >= 0.08) {
                    val targetDate = iso.substringBefore('T', "")
                    val hour24 = iso.substringAfter('T', "").take(2).toIntOrNull() ?: 0
                    val minute = iso.substringAfter(':', "").take(2).toIntOrNull() ?: 0
                    val dayWord = if (currentDate.isNotEmpty() && targetDate != currentDate) "আগামীকাল" else "আজ"
                    val timeWord = formatBengaliExactTimeLabel(hour24, minute)
                    val prob = findMatchingHourlyProbability(hourly, iso.take(13))
                    val probSuffix = if (prob > 0) " (${toBengaliDigits(prob)}%)" else ""
                    return "সম্ভাব্য বৃষ্টি: $dayWord $timeWord$probSuffix" to true
                }
            }
        }

        // 2. Fallback to 24-hour hourly forecast
        if (hourly == null) {
            return "আগামী ২৪ ঘণ্টায় বৃষ্টির সম্ভাবনা নেই" to false
        }

        val times = hourly.optJSONArray("time") ?: return "আগামী ২৪ ঘণ্টায় বৃষ্টির সম্ভাবনা নেই" to false
        val probs = hourly.optJSONArray("precipitation_probability")
        val precips = hourly.optJSONArray("precipitation")
        val codes = hourly.optJSONArray("weather_code")

        for (i in 0 until times.length()) {
            val iso = times.optString(i, "")
            if (iso.length < 13) continue
            if (currentHourPrefix.isNotEmpty() && iso.take(13) <= currentHourPrefix) continue

            val prob = probs?.optInt(i, 0) ?: 0
            val precip = precips?.optDouble(i, 0.0) ?: 0.0
            val wCode = codes?.optInt(i, 0) ?: 0

            if (isRainWmoCode(wCode) || precip >= 0.1 || prob >= 35) {
                val targetDate = iso.substringBefore('T', "")
                val hour24 = iso.substringAfter('T', "").take(2).toIntOrNull() ?: 0
                val dayWord = if (currentDate.isNotEmpty() && targetDate != currentDate) "আগামীকাল" else "আজ"
                val timeWord = formatBengaliExactTimeLabel(hour24, 0)
                val probSuffix = if (prob > 0) " (${toBengaliDigits(prob)}%)" else ""
                return "সম্ভাব্য বৃষ্টি: $dayWord $timeWord$probSuffix" to true
            }
        }

        return "আগামী ২৪ ঘণ্টায় বৃষ্টির সম্ভাবনা নেই" to false
    }

    private fun isRainWmoCode(code: Int): Boolean =
        code in 51..67 || code in 80..82 || code in 95..99

    private fun findMatchingHourlyProbability(hourly: JSONObject?, hourPrefix: String): Int {
        if (hourly == null || hourPrefix.isEmpty()) return 0
        val times: JSONArray = hourly.optJSONArray("time") ?: return 0
        val probs: JSONArray = hourly.optJSONArray("precipitation_probability") ?: return 0
        for (i in 0 until times.length()) {
            if (times.optString(i, "").startsWith(hourPrefix)) {
                return probs.optInt(i, 0)
            }
        }
        return 0
    }

    private fun formatSolarIsoToBengali(iso: String): String? {
        val timePart = iso.substringAfter('T', "")
        if (timePart.length < 5) return null
        val hour24 = timePart.take(2).toIntOrNull() ?: return null
        val minute = timePart.substring(3, 5).toIntOrNull() ?: return null
        val period = bengaliPeriodLabel(hour24)
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minStr = minute.toString().padStart(2, '0')
        return "$period ${toBengaliDigits(hour12)}:${toBengaliDigitString(minStr)}"
    }

    private fun formatBengaliExactTimeLabel(hour24: Int, minute: Int): String {
        val period = bengaliPeriodLabel(hour24)
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return if (minute == 0) {
            "$period ${toBengaliDigits(hour12)}টায়"
        } else {
            val minStr = minute.toString().padStart(2, '0')
            "$period ${toBengaliDigits(hour12)}:${toBengaliDigitString(minStr)}টায়"
        }
    }

    private fun bengaliPeriodLabel(hour24: Int): String = when (hour24) {
        in 4..5 -> "ভোর"
        in 6..11 -> "সকাল"
        in 12..15 -> "দুপুর"
        in 16..17 -> "বিকেল"
        in 18..19 -> "সন্ধ্যা"
        else -> "রাত"
    }

    private fun toBengaliDigits(value: Int): String = toBengaliDigitString(value.toString())

    private fun toBengaliDigitString(raw: String): String {
        val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return raw.map { ch ->
            if (ch in '0'..'9') map[ch - '0'] else ch
        }.joinToString("")
    }

    private fun mapWmoCode(code: Int): WeatherConditionKind = when (code) {
        0 -> WeatherConditionKind.CLEAR
        1, 2 -> WeatherConditionKind.PARTLY_CLOUDY
        3 -> WeatherConditionKind.OVERCAST
        45, 48 -> WeatherConditionKind.FOG
        51, 53, 55, 56, 57 -> WeatherConditionKind.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherConditionKind.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherConditionKind.SNOW
        95, 96, 99 -> WeatherConditionKind.STORM
        else -> WeatherConditionKind.PARTLY_CLOUDY
    }
}
