package com.example.data.prayer

import com.example.ui.components.BengaliCalendarUtils
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.components.toBengaliDigits
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

enum class PrayerCalculationMethod(
    val id: String,
    val shortLabel: String,
    val labelEn: String,
    val labelBn: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaOffsetMinutes: Int? = null,
    val detailLabel: String,
) {
    AUTO("AUTO", "Auto", "Auto (By Region)", "অটো (অঞ্চল অনুযায়ী)", 18.0, 17.0, null, "Matches local standard"),
    MWL("MWL", "MWL", "Muslim World League", "মুসলিম ওয়ার্ল্ড লিগ (MWL)", 18.0, 17.0, null, "Fajr 18° • Isha 17°"),
    KARACHI("KARACHI", "IFB/Karachi", "Karachi / Islamic Foundation BD", "ইসলামিক ফাউন্ডেশন / করাচি", 18.0, 18.0, null, "Fajr 18° • Isha 18°"),
    UOIF("UOIF", "UOIF", "UOIF (France / Europe)", "UOIF (ফ্রান্স / ইউরোপ)", 12.0, 12.0, null, "Fajr 12° • Isha 12°"),
    ISNA("ISNA", "ISNA", "ISNA (North America)", "ISNA (উত্তর আমেরিকা)", 15.0, 15.0, null, "Fajr 15° • Isha 15°"),
    UMM_AL_QURA("UMM_AL_QURA", "Makkah", "Umm al-Qura (Makkah)", "উম্মুল কুরা (মক্কা)", 18.5, 0.0, 90, "Fajr 18.5° • Isha +90m"),
    EGYPT("EGYPT", "Egypt", "Egyptian General Authority", "মিশরীয় কর্তৃপক্ষ", 19.5, 17.5, null, "Fajr 19.5° • Isha 17.5°"),
    DIYANET("DIYANET", "Diyanet", "Diyanet (Turkey)", "দিয়ানাত (তুরস্ক)", 18.0, 17.0, null, "Fajr 18° • Isha 17°");

    companion object {
        fun fromId(id: String?): PrayerCalculationMethod {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
        }

        fun resolveFor(timeZoneId: String): PrayerCalculationMethod {
            return when {
                timeZoneId.startsWith("Europe/Paris") ||
                    timeZoneId.startsWith("Europe/Brussels") ||
                    timeZoneId.startsWith("Europe/Luxembourg") ||
                    timeZoneId.startsWith("Europe/Monaco") -> UOIF
                timeZoneId.startsWith("Asia/Dhaka") ||
                    timeZoneId.startsWith("Asia/Kolkata") ||
                    timeZoneId.startsWith("Asia/Karachi") ||
                    timeZoneId.startsWith("Asia/Colombo") ||
                    timeZoneId.startsWith("Asia/Kathmandu") -> KARACHI
                timeZoneId.startsWith("Asia/Riyadh") ||
                    timeZoneId.startsWith("Asia/Qatar") ||
                    timeZoneId.startsWith("Asia/Kuwait") ||
                    timeZoneId.startsWith("Asia/Bahrain") -> UMM_AL_QURA
                timeZoneId.startsWith("Europe/Istanbul") -> DIYANET
                timeZoneId.startsWith("Africa/Cairo") -> EGYPT
                timeZoneId.startsWith("America/") -> ISNA
                else -> MWL
            }
        }
    }
}

data class PrayerLocation(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String = "Asia/Dhaka",
    val isAutoGps: Boolean = false,
)

data class PrayerTimeItem(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val arabicName: String,
    val timeMinutes: Int,
    val formattedTime12hBn: String,
    val formattedTime12hEn: String,
    val isPrimaryWakt: Boolean = true,
    val isCurrent: Boolean = false,
    val isNext: Boolean = false,
    val endTimeMinutes: Int = 0,
    val formattedEndTime12hBn: String = "",
    val formattedEndTime12hEn: String = "",
)

data class PrayerTimesResult(
    val location: PrayerLocation,
    val items: List<PrayerTimeItem>,
    val currentWakt: PrayerTimeItem?,
    val nextWakt: PrayerTimeItem?,
    val minutesUntilNext: Int,
    val countdownTextBn: String,
    val countdownTextEn: String,
    val progressFraction: Float,
    val isHanafiAsr: Boolean = false,
    val dateLabelBn: String,
    val hijriDateLabel: String,
    val sahrEndTimeBn: String = "",
    val sahrEndTimeEn: String = "",
    val iftarTimeBn: String = "",
    val iftarTimeEn: String = "",
    val minutesUntilIftar: Int? = null,
    val minutesUntilSahri: Int? = null,
    val isCurrentlyInWakt: Boolean = false,
    val currentWaktRemainingMinutes: Int = 0,
    val currentRemainingBn: String = "",
    val currentRemainingEn: String = "",
    val nextStartsInBn: String = "",
    val nextStartsInEn: String = "",
    val effectiveMethod: PrayerCalculationMethod = PrayerCalculationMethod.MWL,
)

object PrayerTimesCalculator {

    val predefinedLocations: List<PrayerLocation> = listOf(
        PrayerLocation("dhaka", "ঢাকা", "Dhaka", 23.8103, 90.4125),
        PrayerLocation("chittagong", "চট্টগ্রাম", "Chittagong", 22.3569, 91.7832),
        PrayerLocation("sylhet", "সিলেট", "Sylhet", 24.8949, 91.8687),
        PrayerLocation("rajshahi", "রাজশাহী", "Rajshahi", 24.3745, 88.6042),
        PrayerLocation("khulna", "খুলনা", "Khulna", 22.8456, 89.5403),
        PrayerLocation("barisal", "বরিশাল", "Barisal", 22.7010, 90.3535),
        PrayerLocation("rangpur", "রংপুর", "Rangpur", 25.7439, 89.2752),
        PrayerLocation("mymensingh", "ময়মনসিংহ", "Mymensingh", 24.7471, 90.4203),
        PrayerLocation("cumilla", "কুমিল্লা", "Cumilla", 23.4607, 91.1809),
        PrayerLocation("coxsbazar", "কক্সবাজার", "Cox's Bazar", 21.4272, 92.0058),
        PrayerLocation("makkah", "মক্কা মুকাররমা", "Makkah", 21.3891, 39.8579, timeZoneId = "Asia/Riyadh"),
        PrayerLocation("madinah", "মদিনা মুনাওয়ারা", "Madinah", 24.5247, 39.5692, timeZoneId = "Asia/Riyadh"),
        PrayerLocation("dubai", "দুবাই", "Dubai", 25.2048, 55.2708, timeZoneId = "Asia/Dubai"),
        PrayerLocation("kualalumpur", "কুয়ালালামপুর", "Kuala Lumpur", 3.1390, 101.6869, timeZoneId = "Asia/Kuala_Lumpur"),
        PrayerLocation("london", "লন্ডন", "London", 51.5074, -0.1278, timeZoneId = "Europe/London"),
        PrayerLocation("newyork", "নিউ ইয়র্ক", "New York", 40.7128, -74.0060, timeZoneId = "America/New_York"),
    )

    val defaultLocation: PrayerLocation = predefinedLocations.first()

    /**
     * Calculates the prayer times for the given location, date, and juristic method (Hanafi vs Shafi'i).
     */
    fun calculate(
        location: PrayerLocation,
        calendar: Calendar = Calendar.getInstance(TimeZone.getTimeZone(location.timeZoneId)),
        isHanafiAsr: Boolean = false,
        language: AppLanguage = AppLanguage.BN,
        method: PrayerCalculationMethod = PrayerCalculationMethod.AUTO,
    ): PrayerTimesResult {
        val tz = TimeZone.getTimeZone(location.timeZoneId)
        val localCal = Calendar.getInstance(tz).apply {
            timeInMillis = calendar.timeInMillis
        }

        val effectiveMethod = if (method == PrayerCalculationMethod.AUTO) {
            PrayerCalculationMethod.resolveFor(location.timeZoneId)
        } else {
            method
        }

        val year = localCal.get(Calendar.YEAR)
        val month = localCal.get(Calendar.MONTH) + 1 // 1..12
        val day = localCal.get(Calendar.DAY_OF_MONTH)
        val tzHours = tz.getOffset(localCal.timeInMillis).toDouble() / (1000.0 * 3600.0)
        val lat = location.latitude
        val lon = location.longitude

        // 1. High-precision Meeus Julian Day solar position (evaluated at local solar noon ~ 12:00)
        val jd = julianDate(year, month, day) + (12.0 - tzHours) / 24.0
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2.0 * g)))
        val e = 23.439 - 0.00000036 * d

        val raDeg = fixAngle(
            Math.toDegrees(
                atan2(
                    cos(Math.toRadians(e)) * sin(Math.toRadians(l)),
                    cos(Math.toRadians(l)),
                )
            )
        )
        var eqTimeDeg = q - raDeg
        if (eqTimeDeg > 180.0) eqTimeDeg -= 360.0
        if (eqTimeDeg < -180.0) eqTimeDeg += 360.0
        val eqTime = eqTimeDeg * 4.0 // minutes

        val decl = asin(sin(Math.toRadians(e)) * sin(Math.toRadians(l))) // radians
        val latRad = Math.toRadians(lat)
        val solarNoonMinutes = 720.0 - (4.0 * lon) - eqTime + (tzHours * 60.0)

        // Sunrise & Sunset zenith: 90.833 degrees
        val zenithSun = Math.toRadians(90.833)
        val cosHaSun = (cos(zenithSun) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
        val haSunDeg = Math.toDegrees(acos(cosHaSun.coerceIn(-1.0, 1.0)))

        val sunriseMinutes = normalizeMinutes(solarNoonMinutes - 4.0 * haSunDeg)
        val sunsetMinutes = normalizeMinutes(solarNoonMinutes + 4.0 * haSunDeg)

        // Fajr angle based on selected calculation method
        val zenithFajr = Math.toRadians(90.0 + effectiveMethod.fajrAngle)
        val cosHaFajr = (cos(zenithFajr) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
        val haFajrDeg = Math.toDegrees(acos(cosHaFajr.coerceIn(-1.0, 1.0)))
        val fajrMinutes = normalizeMinutes(solarNoonMinutes - 4.0 * haFajrDeg)

        // Dhuhr: solar noon + 2 min precaution
        val dhuhrMinutes = normalizeMinutes(solarNoonMinutes + 2.0)

        // Asr: shadow factor t (Hanafi = 2, Standard = 1)
        val shadowFactor = if (isHanafiAsr) 2.0 else 1.0
        val diffLatDecl = kotlin.math.abs(latRad - decl)
        val asrAngle = atan(1.0 / (shadowFactor + tan(diffLatDecl)))
        val cosHaAsr = (sin(asrAngle) - sin(latRad) * sin(decl)) / (cos(latRad) * cos(decl))
        val haAsrDeg = Math.toDegrees(acos(cosHaAsr.coerceIn(-1.0, 1.0)))
        val asrMinutes = normalizeMinutes(solarNoonMinutes + 4.0 * haAsrDeg)

        // Maghrib: sunset + 1 min precaution (Iftar)
        val maghribMinutes = (sunsetMinutes + 1) % 1440

        // Isha: either fixed offset after Maghrib (Umm al-Qura) or depression angle
        val ishaMinutes = if (effectiveMethod.ishaOffsetMinutes != null) {
            (maghribMinutes + effectiveMethod.ishaOffsetMinutes) % 1440
        } else {
            val zenithIsha = Math.toRadians(90.0 + effectiveMethod.ishaAngle)
            val cosHaIsha = (cos(zenithIsha) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
            val haIshaDeg = Math.toDegrees(acos(cosHaIsha.coerceIn(-1.0, 1.0)))
            normalizeMinutes(solarNoonMinutes + 4.0 * haIshaDeg)
        }

        // Additional helpful sun milestones
        val sahrEndMinutes = ((fajrMinutes - 8) % 1440 + 1440) % 1440
        val ishraqMinutes = (sunriseMinutes + 15) % 1440

        // Current clock time in minutes
        val nowHour = localCal.get(Calendar.HOUR_OF_DAY)
        val nowMin = localCal.get(Calendar.MINUTE)
        val currentMinutes = nowHour * 60 + nowMin

        // Find current and next wakt
        var activeCurrentId: String? = null
        var activeNextId: String? = null
        var minutesToNext = 0
        var isCurrentlyInWakt = false
        var currentWaktRemainingMinutes = 0

        when {
            currentMinutes < fajrMinutes -> {
                activeCurrentId = "isha" // Isha from previous night extends until Fajr
                activeNextId = "fajr"
                minutesToNext = fajrMinutes - currentMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = fajrMinutes - currentMinutes
            }
            currentMinutes < sunriseMinutes -> {
                activeCurrentId = "fajr"
                activeNextId = "dhuhr"
                minutesToNext = dhuhrMinutes - currentMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = sunriseMinutes - currentMinutes
            }
            currentMinutes < dhuhrMinutes -> {
                activeCurrentId = null // Fajr ended at sunrise; next is Dhuhr
                activeNextId = "dhuhr"
                minutesToNext = dhuhrMinutes - currentMinutes
                isCurrentlyInWakt = false
                currentWaktRemainingMinutes = 0
            }
            currentMinutes < asrMinutes -> {
                activeCurrentId = "dhuhr"
                activeNextId = "asr"
                minutesToNext = asrMinutes - currentMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = asrMinutes - currentMinutes
            }
            currentMinutes < maghribMinutes -> {
                activeCurrentId = "asr"
                activeNextId = "maghrib"
                minutesToNext = maghribMinutes - currentMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = maghribMinutes - currentMinutes
            }
            currentMinutes < ishaMinutes -> {
                activeCurrentId = "maghrib"
                activeNextId = "isha"
                minutesToNext = ishaMinutes - currentMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = ishaMinutes - currentMinutes
            }
            else -> {
                activeCurrentId = "isha"
                activeNextId = "fajr"
                minutesToNext = (1440 - currentMinutes) + fajrMinutes
                isCurrentlyInWakt = true
                currentWaktRemainingMinutes = (1440 - currentMinutes) + fajrMinutes
            }
        }

        val items = listOf(
            PrayerTimeItem(
                id = "sahri",
                nameBn = "সেহরি শেষ",
                nameEn = "Sahri Ends",
                arabicName = "الإمساك",
                timeMinutes = sahrEndMinutes,
                formattedTime12hBn = formatMinutes12h(sahrEndMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(sahrEndMinutes, AppLanguage.EN),
                isPrimaryWakt = false,
                endTimeMinutes = fajrMinutes,
                formattedEndTime12hBn = formatMinutes12h(fajrMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(fajrMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "fajr",
                nameBn = "ফজর",
                nameEn = "Fajr",
                arabicName = "الفجر",
                timeMinutes = fajrMinutes,
                formattedTime12hBn = formatMinutes12h(fajrMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(fajrMinutes, AppLanguage.EN),
                isPrimaryWakt = true,
                isCurrent = activeCurrentId == "fajr",
                isNext = activeNextId == "fajr",
                endTimeMinutes = sunriseMinutes,
                formattedEndTime12hBn = formatMinutes12h(sunriseMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(sunriseMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "sunrise",
                nameBn = "সূর্যোদয়",
                nameEn = "Sunrise",
                arabicName = "الشروق",
                timeMinutes = sunriseMinutes,
                formattedTime12hBn = formatMinutes12h(sunriseMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(sunriseMinutes, AppLanguage.EN),
                isPrimaryWakt = false,
                endTimeMinutes = ishraqMinutes,
                formattedEndTime12hBn = formatMinutes12h(ishraqMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(ishraqMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "ishraq",
                nameBn = "ইশরাক",
                nameEn = "Ishraq",
                arabicName = "الإشراق",
                timeMinutes = ishraqMinutes,
                formattedTime12hBn = formatMinutes12h(ishraqMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(ishraqMinutes, AppLanguage.EN),
                isPrimaryWakt = false,
                endTimeMinutes = dhuhrMinutes,
                formattedEndTime12hBn = formatMinutes12h(dhuhrMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(dhuhrMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "dhuhr",
                nameBn = "যোহর",
                nameEn = "Dhuhr",
                arabicName = "الظهر",
                timeMinutes = dhuhrMinutes,
                formattedTime12hBn = formatMinutes12h(dhuhrMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(dhuhrMinutes, AppLanguage.EN),
                isPrimaryWakt = true,
                isCurrent = activeCurrentId == "dhuhr",
                isNext = activeNextId == "dhuhr",
                endTimeMinutes = asrMinutes,
                formattedEndTime12hBn = formatMinutes12h(asrMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(asrMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "asr",
                nameBn = if (isHanafiAsr) "আসর (হানাফী)" else "আসর (শাফেঈ)",
                nameEn = if (isHanafiAsr) "Asr (Hanafi)" else "Asr (Shafi'i)",
                arabicName = "العصر",
                timeMinutes = asrMinutes,
                formattedTime12hBn = formatMinutes12h(asrMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(asrMinutes, AppLanguage.EN),
                isPrimaryWakt = true,
                isCurrent = activeCurrentId == "asr",
                isNext = activeNextId == "asr",
                endTimeMinutes = maghribMinutes,
                formattedEndTime12hBn = formatMinutes12h(maghribMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(maghribMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "maghrib",
                nameBn = "মাগরিব",
                nameEn = "Maghrib",
                arabicName = "المغرب",
                timeMinutes = maghribMinutes,
                formattedTime12hBn = formatMinutes12h(maghribMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(maghribMinutes, AppLanguage.EN),
                isPrimaryWakt = true,
                isCurrent = activeCurrentId == "maghrib",
                isNext = activeNextId == "maghrib",
                endTimeMinutes = ishaMinutes,
                formattedEndTime12hBn = formatMinutes12h(ishaMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(ishaMinutes, AppLanguage.EN),
            ),
            PrayerTimeItem(
                id = "isha",
                nameBn = "এশা",
                nameEn = "Isha",
                arabicName = "العشاء",
                timeMinutes = ishaMinutes,
                formattedTime12hBn = formatMinutes12h(ishaMinutes, AppLanguage.BN),
                formattedTime12hEn = formatMinutes12h(ishaMinutes, AppLanguage.EN),
                isPrimaryWakt = true,
                isCurrent = activeCurrentId == "isha",
                isNext = activeNextId == "isha",
                endTimeMinutes = fajrMinutes,
                formattedEndTime12hBn = formatMinutes12h(fajrMinutes, AppLanguage.BN),
                formattedEndTime12hEn = formatMinutes12h(fajrMinutes, AppLanguage.EN),
            ),
        )

        val currentWakt = items.firstOrNull { it.id == activeCurrentId && it.isPrimaryWakt }
        val nextWakt = items.firstOrNull { it.id == activeNextId && it.isPrimaryWakt }

        // Interval progress
        val curStartMinutes = currentWakt?.timeMinutes ?: 0
        val nextTargetMinutes = if ((nextWakt?.timeMinutes ?: 0) < curStartMinutes) {
            (nextWakt?.timeMinutes ?: 0) + 1440
        } else {
            nextWakt?.timeMinutes ?: 1440
        }
        val effectiveCurrent = if (currentMinutes < curStartMinutes) currentMinutes + 1440 else currentMinutes
        val elapsed = (effectiveCurrent - curStartMinutes).coerceAtLeast(0)
        val totalSpan = (nextTargetMinutes - curStartMinutes).coerceAtLeast(1)
        val progressFraction = (elapsed.toFloat() / totalSpan.toFloat()).coerceIn(0f, 1f)

        val hoursRemaining = minutesToNext / 60
        val minsRemaining = minutesToNext % 60
        val nextNameBn = nextWakt?.nameBn?.substringBefore(' ') ?: "নামাজ"
        val nextNameEn = nextWakt?.nameEn?.substringBefore(' ') ?: "Prayer"

        val curHoursLeft = currentWaktRemainingMinutes / 60
        val curMinsLeft = currentWaktRemainingMinutes % 60
        val currentRemainingBn = when {
            !isCurrentlyInWakt -> ""
            curHoursLeft > 0 -> "${curHoursLeft.toBengali()}ঘ ${curMinsLeft.toBengali()}মি বাকি"
            else -> "${curMinsLeft.toBengali()}মি বাকি"
        }
        val currentRemainingEn = when {
            !isCurrentlyInWakt -> ""
            curHoursLeft > 0 -> "${curHoursLeft}h ${curMinsLeft}m left"
            else -> "${curMinsLeft}m left"
        }

        val nextStartsInBn = when {
            hoursRemaining > 0 -> "আর ${hoursRemaining.toBengali()} ঘণ্টা ${minsRemaining.toBengali()} মিনিট পর শুরু হবে"
            else -> "আর ${minsRemaining.toBengali()} মিনিট পর শুরু হবে"
        }
        val nextStartsInEn = when {
            hoursRemaining > 0 -> "Starts in ${hoursRemaining}h ${minsRemaining}m"
            else -> "Starts in ${minsRemaining}m"
        }

        val countdownBn = "পরবর্তী নামাজ $nextNameBn — $nextStartsInBn"
        val countdownEn = "Next prayer: $nextNameEn — $nextStartsInEn"

        // Sehri and Iftar calculations
        val sahrEndTimeBn = formatMinutes12h(sahrEndMinutes, AppLanguage.BN)
        val sahrEndTimeEn = formatMinutes12h(sahrEndMinutes, AppLanguage.EN)
        val iftarTimeBn = formatMinutes12h(maghribMinutes, AppLanguage.BN)
        val iftarTimeEn = formatMinutes12h(maghribMinutes, AppLanguage.EN)

        val isFastingHours = currentMinutes in sahrEndMinutes until maghribMinutes
        val minutesUntilIftar = if (isFastingHours) maghribMinutes - currentMinutes else null
        val minutesUntilSahri = if (!isFastingHours) {
            if (currentMinutes <= sahrEndMinutes) {
                sahrEndMinutes - currentMinutes
            } else {
                (1440 - currentMinutes) + sahrEndMinutes
            }
        } else null

        val banglaDate = BengaliCalendarUtils.getBanglaDate(calendar, language)
        val hijriDate = BengaliCalendarUtils.getHijriDate(calendar, language)
        val dateLabelBn = if (language == AppLanguage.BN) {
            "${banglaDate.day.toBengali()} ${banglaDate.monthName}, ${banglaDate.weekdayName}"
        } else {
            "${banglaDate.day} ${banglaDate.monthName}, ${banglaDate.weekdayName}"
        }
        val hijriLabel = if (language == AppLanguage.BN) {
            "${hijriDate.day.toBengali()} ${hijriDate.monthName} ${hijriDate.year.toBengali()} হিজরি"
        } else {
            "${hijriDate.day} ${hijriDate.monthName} ${hijriDate.year} AH"
        }

        return PrayerTimesResult(
            location = location,
            items = items,
            currentWakt = currentWakt,
            nextWakt = nextWakt,
            minutesUntilNext = minutesToNext,
            countdownTextBn = countdownBn,
            countdownTextEn = countdownEn,
            progressFraction = progressFraction,
            isHanafiAsr = isHanafiAsr,
            dateLabelBn = dateLabelBn,
            hijriDateLabel = hijriLabel,
            sahrEndTimeBn = sahrEndTimeBn,
            sahrEndTimeEn = sahrEndTimeEn,
            iftarTimeBn = iftarTimeBn,
            iftarTimeEn = iftarTimeEn,
            minutesUntilIftar = minutesUntilIftar,
            minutesUntilSahri = minutesUntilSahri,
            isCurrentlyInWakt = isCurrentlyInWakt,
            currentWaktRemainingMinutes = currentWaktRemainingMinutes,
            currentRemainingBn = currentRemainingBn,
            currentRemainingEn = currentRemainingEn,
            nextStartsInBn = nextStartsInBn,
            nextStartsInEn = nextStartsInEn,
            effectiveMethod = effectiveMethod,
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun fixAngle(angle: Double): Double {
        var a = angle % 360.0
        if (a < 0) a += 360.0
        return a
    }

    private fun normalizeMinutes(minutes: Double): Int {
        val rounded = kotlin.math.round(minutes).toInt()
        return ((rounded % 1440) + 1440) % 1440
    }

    private fun formatMinutes12h(totalMinutes: Int, language: AppLanguage): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        val hour24 = floor(normalized / 60.0).toInt()
        val minute = normalized % 60
        val minStr = minute.toString().padStart(2, '0')

        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        if (language == AppLanguage.EN || language == AppLanguage.FR) {
            val amPm = if (hour24 < 12) "AM" else "PM"
            return "$hour12:$minStr $amPm"
        }
        val period = when {
            hour24 < 5 -> "রাত"
            hour24 < 6 -> "ভোর"
            hour24 < 12 -> "সকাল"
            hour24 < 15 -> "দুপুর"
            hour24 < 18 -> "বিকাল"
            hour24 < 20 -> "সন্ধ্যা"
            else -> "রাত"
        }
        return "$period ${hour12.toBengali()}:${minStr.toBengaliDigits()}"
    }
}
