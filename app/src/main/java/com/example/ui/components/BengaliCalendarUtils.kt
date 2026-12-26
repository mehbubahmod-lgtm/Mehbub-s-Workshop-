package com.example.ui.components

import com.example.ui.i18n.AppLanguage
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class BanglaDateInfo(
    val day: Int,
    val monthName: String,
    val year: Int,
    val season: String,
    val weekdayName: String,
    val gregorianLabel: String,
)

data class HijriDateInfo(
    val day: Int,
    val monthName: String,
    val year: Int,
)

data class SunTimesInfo(
    val sunriseLabel: String,
    val sunsetLabel: String,
    val locationLabel: String,
)

data class WorldClockCity(
    val id: String,
    val code: String,
    val flag: String,
    val timeZoneId: String,
    val countryBn: String,
    val cityBn: String,
    val countryEn: String,
    val cityEn: String,
    val countryFr: String,
    val cityFr: String,
) {
    fun countryName(language: AppLanguage): String = when (language) {
        AppLanguage.BN -> countryBn
        AppLanguage.EN -> countryEn
        AppLanguage.FR -> countryFr
    }

    fun cityName(language: AppLanguage): String = when (language) {
        AppLanguage.BN -> cityBn
        AppLanguage.EN -> cityEn
        AppLanguage.FR -> cityFr
    }
}

data class WorldClockSnapshot(
    val city: WorldClockCity,
    val timeMain: String,
    val secondsText: String,
    val periodText: String,
    val offsetLabel: String,
    val dayDiffLabel: String?,
    val isDaytime: Boolean,
)

object BengaliCalendarUtils {

    private val banglaMonths = arrayOf(
        "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
        "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র",
    )

    private val banglaSeasons = arrayOf(
        "গ্রীষ্মকাল", "গ্রীষ্মকাল",
        "বর্ষাকাল", "বর্ষাকাল",
        "শরৎকাল", "শরৎকাল",
        "হেমন্তকাল", "হেমন্তকাল",
        "শীতকাল", "শীতকাল",
        "বসন্তকাল", "বসন্তকাল",
    )

    private val banglaWeekdays = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার",
    )

    private val gregorianMonthsBn = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )

    private val banglaMonthsEn = arrayOf(
        "Boishakh", "Jyoishtho", "Asharh", "Shrabon", "Bhadro", "Ashwin",
        "Kartik", "Agrahayan", "Poush", "Magh", "Falgun", "Chaitra",
    )

    private val banglaSeasonsEn = arrayOf(
        "Summer", "Summer",
        "Monsoon", "Monsoon",
        "Autumn", "Autumn",
        "Late Autumn", "Late Autumn",
        "Winter", "Winter",
        "Spring", "Spring",
    )

    private val banglaSeasonsFr = arrayOf(
        "Été", "Été",
        "Mousson", "Mousson",
        "Automne", "Automne",
        "Fin d'automne", "Fin d'automne",
        "Hiver", "Hiver",
        "Printemps", "Printemps",
    )

    private val weekdaysEn = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday",
    )

    private val weekdaysFr = arrayOf(
        "Dimanche", "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi",
    )

    private val gregorianMonthsEn = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private val gregorianMonthsFr = arrayOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre",
    )

    private fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    /**
     * Computes Bangabda according to the revised Bangla Academy calendar (Bangladesh, 2019).
     * First 6 months = 31 days; Kartik–Magh = 30 days; Falgun = 29 (30 in leap year); Chaitra = 30.
     * Pohela Boishakh falls on April 14.
     */
    fun getBanglaDate(
        calendar: Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")),
        language: AppLanguage = AppLanguage.EN,
    ): BanglaDateInfo {
        val gYear = calendar.get(Calendar.YEAR)
        val gMonth = calendar.get(Calendar.MONTH) // 0-indexed (April = 3)
        val gDay = calendar.get(Calendar.DAY_OF_MONTH)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // Sunday = 1

        val isAfterOrOnBoishakh = (gMonth > 3) || (gMonth == 3 && gDay >= 14)
        val boishakhYear = if (isAfterOrOnBoishakh) gYear else gYear - 1
        val banglaYear = boishakhYear - 593

        val startCal = Calendar.getInstance(calendar.timeZone).apply {
            clear()
            set(boishakhYear, Calendar.APRIL, 14, 0, 0, 0)
        }
        val currentMidnight = Calendar.getInstance(calendar.timeZone).apply {
            clear()
            set(gYear, gMonth, gDay, 0, 0, 0)
        }
        var daysElapsed = ((currentMidnight.timeInMillis - startCal.timeInMillis) / 86_400_000L).toInt()
        if (daysElapsed < 0) daysElapsed = 0

        val falgunYear = boishakhYear + 1
        val monthLengths = intArrayOf(
            31, 31, 31, 31, 31, 31,
            30, 30, 30, 30,
            if (isLeapYear(falgunYear)) 30 else 29,
            30,
        )

        var monthIndex = 0
        while (monthIndex < 11 && daysElapsed >= monthLengths[monthIndex]) {
            daysElapsed -= monthLengths[monthIndex]
            monthIndex++
        }
        val banglaDay = daysElapsed + 1

        val gregLabel = when (language) {
            AppLanguage.BN -> "${gDay.toBengali()} ${gregorianMonthsBn[gMonth]} ${gYear.toBengali()}"
            AppLanguage.FR -> "$gDay ${gregorianMonthsFr[gMonth]} $gYear"
            AppLanguage.EN -> "$gDay ${gregorianMonthsEn[gMonth]} $gYear"
        }
        val monthName = when (language) {
            AppLanguage.BN -> banglaMonths[monthIndex]
            else -> banglaMonthsEn[monthIndex]
        }
        val seasonName = when (language) {
            AppLanguage.BN -> banglaSeasons[monthIndex]
            AppLanguage.FR -> banglaSeasonsFr[monthIndex]
            AppLanguage.EN -> banglaSeasonsEn[monthIndex]
        }
        val weekday = when (language) {
            AppLanguage.BN -> banglaWeekdays[(dayOfWeek - 1).coerceIn(0, 6)]
            AppLanguage.FR -> weekdaysFr[(dayOfWeek - 1).coerceIn(0, 6)]
            AppLanguage.EN -> weekdaysEn[(dayOfWeek - 1).coerceIn(0, 6)]
        }
        return BanglaDateInfo(
            day = banglaDay,
            monthName = monthName,
            year = banglaYear,
            season = seasonName,
            weekdayName = weekday,
            gregorianLabel = gregLabel,
        )
    }

    /**
     * Computes astronomical sunrise & sunset using NOAA solar equations.
     * Defaults to Dhaka (23.8103° N, 90.4125° E, UTC+6).
     */
    fun getSunTimes(
        calendar: Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")),
        latitude: Double = 23.8103,
        longitude: Double = 90.4125,
        tzOffsetHours: Double = 6.0,
        locationLabel: String = "Dhaka",
        language: AppLanguage = AppLanguage.EN,
    ): SunTimesInfo {
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val sunriseMinutes = calculateSolarEventMinutes(dayOfYear, latitude, longitude, tzOffsetHours, isSunrise = true)
        val sunsetMinutes = calculateSolarEventMinutes(dayOfYear, latitude, longitude, tzOffsetHours, isSunrise = false)

        return SunTimesInfo(
            sunriseLabel = formatSolarClock(sunriseMinutes, language),
            sunsetLabel = formatSolarClock(sunsetMinutes, language),
            locationLabel = locationLabel,
        )
    }

    private fun calculateSolarEventMinutes(
        dayOfYear: Int,
        latDeg: Double,
        lonDeg: Double,
        tzHours: Double,
        isSunrise: Boolean,
    ): Int {
        // Fractional year (radians) at noon
        val gamma = (2.0 * PI / 365.0) * (dayOfYear - 1)
        // Equation of time (minutes)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        // Solar declination (radians)
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latDeg)
        val zenithRad = Math.toRadians(90.833)
        val cosHa = (cos(zenithRad) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
        val clamped = cosHa.coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(clamped))

        val solarNoonMinutes = 720.0 - (4.0 * lonDeg) - eqTime + (tzHours * 60.0)
        val eventMinutes = if (isSunrise) {
            solarNoonMinutes - (4.0 * haDeg)
        } else {
            solarNoonMinutes + (4.0 * haDeg)
        }
        return ((eventMinutes % 1440.0) + 1440.0).toInt() % 1440
    }

    private fun formatSolarClock(totalMinutes: Int, language: AppLanguage): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        val hour24 = floor(normalized / 60.0).toInt()
        val minute = normalized % 60
        val minStr = minute.toString().padStart(2, '0')
        if (language == AppLanguage.FR) {
            return "${hour24.toString().padStart(2, '0')}:$minStr"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        if (language == AppLanguage.EN) {
            val amPm = if (hour24 < 12) "AM" else "PM"
            return "$hour12:$minStr $amPm"
        }
        val period = when {
            hour24 < 6 -> "ভোর"
            hour24 < 12 -> "সকাল"
            hour24 < 15 -> "দুপুর"
            hour24 < 18 -> "বিকাল"
            hour24 < 20 -> "সন্ধ্যা"
            else -> "রাত"
        }
        return "$period ${hour12.toBengali()}:${minStr.toBengaliDigits()}"
    }

    private val hijriMonthsBn = arrayOf(
        "মহরম", "সফর", "রবিউল আউয়াল", "রবিউস সানি",
        "জমাদিউল আউয়াল", "জমাদিউস সানি", "রজব", "শাবান",
        "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ",
    )

    private val hijriMonthsEn = arrayOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
        "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah",
    )

    private val hijriMonthsFr = arrayOf(
        "Mouharram", "Safar", "Rabia al-Awal", "Rabia al-Thani",
        "Joumada al-Oula", "Joumada al-Thania", "Rajab", "Chaabane",
        "Ramadan", "Chawwal", "Dhou al-Qi'da", "Dhou al-Hijja",
    )

    /**
     * Converts Gregorian date to Hijri (Arabic / Islamic) date using the Kuwaiti tabular algorithm.
     * Works consistently across Android API 24+ with zero desugaring dependencies.
     */
    fun getHijriDate(
        calendar: Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")),
        language: AppLanguage = AppLanguage.EN,
    ): HijriDateInfo {
        val gYear = calendar.get(Calendar.YEAR)
        val gMonth = calendar.get(Calendar.MONTH) + 1 // 1..12
        val gDay = calendar.get(Calendar.DAY_OF_MONTH)

        val a = (14 - gMonth) / 12
        val yy = gYear + 4800 - a
        val mm = gMonth + 12 * a - 3
        val jd = gDay + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045

        var l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = (((10985 - l) / 5316) * ((50 * l) / 17719)) +
            ((l / 5670) * ((43 * l) / 15238))
        l = l - (((30 - j) / 15) * ((17719 * j) / 50)) -
            ((j / 16) * ((15238 * j) / 43)) + 29
        val hMonth = ((24 * l) / 709).coerceIn(1, 12)
        val hDay = l - (709 * hMonth) / 24
        val hYear = 30 * n + j - 30

        val monthNames = when (language) {
            AppLanguage.BN -> hijriMonthsBn
            AppLanguage.EN -> hijriMonthsEn
            AppLanguage.FR -> hijriMonthsFr
        }
        return HijriDateInfo(
            day = hDay,
            monthName = monthNames[hMonth - 1],
            year = hYear,
        )
    }

    val allWorldClocks: List<WorldClockCity> = listOf(
        WorldClockCity("bd", "BD", "🇧🇩", "Asia/Dhaka", "বাংলাদেশ", "ঢাকা", "Bangladesh", "Dhaka", "Bangladesh", "Dacca"),
        WorldClockCity("sa", "SA", "🇸🇦", "Asia/Riyadh", "সৌদি আরব", "রিয়াদ", "Saudi Arabia", "Riyadh", "Arabie saoudite", "Riyad"),
        WorldClockCity("gb", "UK", "🇬🇧", "Europe/London", "যুক্তরাজ্য", "লন্ডন", "United Kingdom", "London", "Royaume-Uni", "Londres"),
        WorldClockCity("us", "US", "🇺🇸", "America/New_York", "যুক্তরাষ্ট্র", "নিউ ইয়র্ক", "United States", "New York", "États-Unis", "New York"),
        WorldClockCity("my", "MY", "🇲🇾", "Asia/Kuala_Lumpur", "মালয়েশিয়া", "কুয়ালালামপুর", "Malaysia", "Kuala Lumpur", "Malaisie", "Kuala Lumpur"),
        WorldClockCity("ae", "AE", "🇦🇪", "Asia/Dubai", "সংযুক্ত আরব আমিরাত", "দুবাই", "UAE", "Dubai", "Émirats arabes unis", "Dubaï"),
        WorldClockCity("qa", "QA", "🇶🇦", "Asia/Qatar", "কাতার", "দোহা", "Qatar", "Doha", "Qatar", "Doha"),
        WorldClockCity("kw", "KW", "🇰🇼", "Asia/Kuwait", "কুয়েত", "কুয়েত সিটি", "Kuwait", "Kuwait City", "Koweït", "Koweït"),
        WorldClockCity("om", "OM", "🇴🇲", "Asia/Muscat", "ওমান", "মাস্কাট", "Oman", "Muscat", "Oman", "Mascate"),
        WorldClockCity("in", "IN", "🇮🇳", "Asia/Kolkata", "ভারত", "কলকাতা", "India", "Kolkata", "Inde", "Calcutta"),
        WorldClockCity("pk", "PK", "🇵🇰", "Asia/Karachi", "পাকিস্তান", "করাচি", "Pakistan", "Karachi", "Pakistan", "Karachi"),
        WorldClockCity("sg", "SG", "🇸🇬", "Asia/Singapore", "সিঙ্গাপুর", "সিঙ্গাপুর", "Singapore", "Singapore", "Singapour", "Singapour"),
        WorldClockCity("jp", "JP", "🇯🇵", "Asia/Tokyo", "জাপান", "টোকিও", "Japan", "Tokyo", "Japon", "Tokyo"),
        WorldClockCity("kr", "KR", "🇰🇷", "Asia/Seoul", "দক্ষিণ কোরিয়া", "সিউল", "South Korea", "Seoul", "Corée du Sud", "Séoul"),
        WorldClockCity("cn", "CN", "🇨🇳", "Asia/Shanghai", "চীন", "বেইজিং", "China", "Beijing", "Chine", "Pékin"),
        WorldClockCity("tr", "TR", "🇹🇷", "Europe/Istanbul", "তুরস্ক", "ইস্তাম্বুল", "Turkey", "Istanbul", "Turquie", "Istanbul"),
        WorldClockCity("fr", "FR", "🇫🇷", "Europe/Paris", "ফ্রান্স", "প্যারিস", "France", "Paris", "France", "Paris"),
        WorldClockCity("de", "DE", "🇩🇪", "Europe/Berlin", "জার্মানি", "বার্লিন", "Germany", "Berlin", "Allemagne", "Berlin"),
        WorldClockCity("it", "IT", "🇮🇹", "Europe/Rome", "ইতালি", "রোম", "Italy", "Rome", "Italie", "Rome"),
        WorldClockCity("ca", "CA", "🇨🇦", "America/Toronto", "কানাডা", "টরন্টো", "Canada", "Toronto", "Canada", "Toronto"),
        WorldClockCity("au", "AU", "🇦🇺", "Australia/Sydney", "অস্ট্রেলিয়া", "সিডনি", "Australia", "Sydney", "Australie", "Sydney"),
    )

    val defaultWorldClockIds: List<String> = listOf("bd", "sa", "gb", "us", "my")

    val defaultWorldClocks: List<WorldClockCity> = allWorldClocks.take(5)

    fun resolveWorldClocks(selectedIds: List<String>): List<WorldClockCity> {
        val byId = allWorldClocks.associateBy { it.id }
        val resolved = selectedIds.mapNotNull { byId[it] }.distinctBy { it.id }.take(5)
        return resolved.ifEmpty { defaultWorldClocks }
    }

    fun formatWorldClockSnapshots(
        nowMillis: Long,
        language: AppLanguage,
        baseTimeZoneId: String = "Asia/Dhaka",
        cities: List<WorldClockCity> = defaultWorldClocks,
        localTimeLabel: String = "স্থানীয়",
        prevDayLabel: String = "আগের দিন",
        nextDayLabel: String = "পরের দিন",
    ): List<WorldClockSnapshot> {
        val baseTz = TimeZone.getTimeZone(baseTimeZoneId)
        val baseCal = Calendar.getInstance(baseTz).apply { timeInMillis = nowMillis }
        val baseOffsetMin = baseTz.getOffset(nowMillis) / 60_000
        val baseYearDay = baseCal.get(Calendar.YEAR) * 400 + baseCal.get(Calendar.DAY_OF_YEAR)

        return cities.map { city ->
            val tz = TimeZone.getTimeZone(city.timeZoneId)
            val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
            val hour24 = cal.get(Calendar.HOUR_OF_DAY)
            val minute = cal.get(Calendar.MINUTE)
            val second = cal.get(Calendar.SECOND)
            val isAm = hour24 < 12
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }

            val rawHour = hour12.toString()
            val rawMin = minute.toString().padStart(2, '0')
            val rawSec = second.toString().padStart(2, '0')

            val timeMain = if (language == AppLanguage.BN) {
                "${rawHour.toBengaliDigits()}:${rawMin.toBengaliDigits()}"
            } else {
                "$rawHour:$rawMin"
            }
            val secondsText = if (language == AppLanguage.BN) rawSec.toBengaliDigits() else rawSec
            val periodText = when (language) {
                AppLanguage.BN -> when {
                    hour24 < 6 -> "ভোর"
                    hour24 < 12 -> "সকাল"
                    hour24 < 15 -> "দুপুর"
                    hour24 < 18 -> "বিকাল"
                    hour24 < 20 -> "সন্ধ্যা"
                    else -> "রাত"
                }
                AppLanguage.EN -> if (isAm) "AM" else "PM"
                AppLanguage.FR -> if (isAm) "AM" else "PM"
            }

            val offsetDiffMin = (tz.getOffset(nowMillis) / 60_000) - baseOffsetMin
            val offsetLabel = if (offsetDiffMin == 0) {
                localTimeLabel
            } else {
                val sign = if (offsetDiffMin > 0) "+" else "−"
                val absMin = kotlin.math.abs(offsetDiffMin)
                val hrs = absMin / 60
                val mins = absMin % 60
                val hrPart = if (language == AppLanguage.BN) "${hrs.toBengali()} ঘ." else "${hrs}h"
                val minPart = if (mins == 0) {
                    ""
                } else if (language == AppLanguage.BN) {
                    " ${mins.toBengali()} মি."
                } else {
                    " ${mins}m"
                }
                "$sign$hrPart$minPart"
            }

            val cityYearDay = cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR)
            val dayDiffLabel = when {
                cityYearDay < baseYearDay -> prevDayLabel
                cityYearDay > baseYearDay -> nextDayLabel
                else -> null
            }

            WorldClockSnapshot(
                city = city,
                timeMain = timeMain,
                secondsText = secondsText,
                periodText = periodText,
                offsetLabel = offsetLabel,
                dayDiffLabel = dayDiffLabel,
                isDaytime = hour24 in 6..17,
            )
        }
    }
}
