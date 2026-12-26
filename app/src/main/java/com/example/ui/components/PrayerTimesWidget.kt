package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prayer.PrayerCalculationMethod
import com.example.data.prayer.PrayerLocation
import com.example.data.prayer.PrayerTimesCalculator
import com.example.ui.i18n.AppLanguage
import java.util.Calendar
import java.util.TimeZone

@Composable
fun PrayerTimesWidget(
    useAutoLocation: Boolean,
    liveDeviceLocation: PrayerLocation?,
    manualLocation: PrayerLocation?,
    isHanafiAsr: Boolean,
    calculationMethodId: String = "AUTO",
    language: AppLanguage,
    nowMillis: Long = System.currentTimeMillis(),
    onEnableAutoLocation: () -> Unit = {},
    onSelectManualLocation: (PrayerLocation) -> Unit = {},
    onToggleMadhab: (Boolean) -> Unit = {},
    onSelectCalculationMethod: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    var showLocationSheet by remember { mutableStateOf(false) }

    // Never silently fall back to a hardcoded city or country!
    val activeLocation = if (useAutoLocation) liveDeviceLocation else manualLocation
    val selectedMethod = remember(calculationMethodId) {
        PrayerCalculationMethod.fromId(calculationMethodId)
    }

    val prayerResult = remember(activeLocation, isHanafiAsr, selectedMethod, language, nowMillis / 60_000L) {
        activeLocation?.let { loc ->
            val tzId = if (loc.isAutoGps) TimeZone.getDefault().id else loc.timeZoneId
            val tz = TimeZone.getTimeZone(tzId)
            val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
            PrayerTimesCalculator.calculate(
                location = loc.copy(timeZoneId = tzId),
                calendar = cal,
                isHanafiAsr = isHanafiAsr,
                language = language,
                method = selectedMethod,
            )
        }
    }

    HeroGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_prayer_times_widget"),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // Header: Mosque Icon, Title, Method/Madhab Toggle, Location Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    GlassIconContainer(
                        icon = Icons.Outlined.Mosque,
                        contentDescription = "Prayer Times",
                        size = 30.dp,
                        iconSize = 16.dp,
                        inverted = true,
                    )
                    Text(
                        text = if (language == AppLanguage.BN) "নামাজের সময়সূচী" else "Prayer Times",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    // Asr Madhab Toggle
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        onClick = { onToggleMadhab(!isHanafiAsr) },
                        modifier = Modifier.testTag("prayer_madhab_toggle_btn"),
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                if (isHanafiAsr) "হানাফী" else "শাফেঈ"
                            } else {
                                if (isHanafiAsr) "Hanafi" else "Shafi'i"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }

                    // Clickable Location & Method Badge
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        border = glassBorder(highlighted = true),
                        onClick = { showLocationSheet = true },
                        modifier = Modifier.testTag("prayer_location_selector_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (useAutoLocation) {
                                    Icons.Outlined.MyLocation
                                } else {
                                    Icons.Outlined.LocationOn
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = when {
                                    activeLocation != null -> if (language == AppLanguage.BN) {
                                        activeLocation.nameBn
                                    } else {
                                        activeLocation.nameEn.substringBefore(',')
                                    }
                                    else -> if (language == AppLanguage.BN) "স্থান সেট করুন" else "Set Location"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (prayerResult == null) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.72f),
                    border = glassBorder(highlighted = true),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "রানিং লোকেশন পাওয়া যায়নি। সঠিক সময়সূচীর জন্য লোকেশন চালু করুন অথবা মেন্যুয়ালি স্থান সেট করুন।"
                            } else {
                                "Live location is not available yet. Enable GPS or set your location manually for accurate prayer times."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onEnableAutoLocation,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("prayer_enable_gps_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) "রানিং লোকেশন" else "Use Live GPS",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            OutlinedButton(
                                onClick = { showLocationSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("prayer_manual_setup_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EditLocationAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) "মেন্যুয়াল সেট" else "Set Manually",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                // Show CURRENT active wakt when in a prayer window (e.g. Isha at 7:31 PM),
                // and fall back to NEXT upcoming wakt only between Sunrise and Dhuhr.
                val spotlight = prayerResult.currentWakt ?: prayerResult.nextWakt
                val isShowingActive = prayerResult.currentWakt != null
                val next = prayerResult.nextWakt

                if (spotlight != null) {
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.38f else 0.85f),
                        border = glassBorder(highlighted = true),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    val waktIcon = when (spotlight.id) {
                                        "fajr" -> Icons.Rounded.WbTwilight
                                        "dhuhr" -> Icons.Rounded.WbSunny
                                        "asr" -> Icons.Rounded.WbSunny
                                        "maghrib" -> Icons.Rounded.WbTwilight
                                        "isha" -> Icons.Rounded.NightsStay
                                        else -> Icons.Outlined.Mosque
                                    }
                                    Icon(
                                        imageVector = waktIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BN) {
                                            spotlight.nameBn.substringBefore(' ')
                                        } else {
                                            spotlight.nameEn.substringBefore(' ')
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = spotlight.arabicName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                    if (isShowingActive) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = if (language == AppLanguage.BN) "চলছে" else "Now",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (isShowingActive) {
                                            if (language == AppLanguage.BN) prayerResult.currentRemainingBn else prayerResult.currentRemainingEn
                                        } else {
                                            if (language == AppLanguage.BN) prayerResult.nextStartsInBn else prayerResult.nextStartsInEn
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TimeTile(
                                    label = if (language == AppLanguage.BN) "শুরু" else "Starts",
                                    time = if (language == AppLanguage.BN) spotlight.formattedTime12hBn else spotlight.formattedTime12hEn,
                                    isDark = isDark,
                                    modifier = Modifier.weight(1f),
                                )
                                TimeTile(
                                    label = if (language == AppLanguage.BN) "শেষ" else "Ends",
                                    time = if (language == AppLanguage.BN) spotlight.formattedEndTime12hBn else spotlight.formattedEndTime12hEn,
                                    isDark = isDark,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // Subtle next-prayer info strip when showing active wakt
                            if (isShowingActive && next != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val nextLabel = if (language == AppLanguage.BN) {
                                        "পরবর্তী: ${next.nameBn.substringBefore(' ')} • ${next.formattedTime12hBn}"
                                    } else {
                                        "Next: ${next.nameEn.substringBefore(' ')} • ${next.formattedTime12hEn}"
                                    }
                                    Text(
                                        text = nextLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = prayerResult.effectiveMethod.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact 5 Daily Prayers Strip (highlights active wakt)
                val primaryItems = prayerResult.items.filter { it.isPrimaryWakt }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    primaryItems.forEach { item ->
                        val active = item.isCurrent
                        val shortTime = compactPrayerTime(item.timeMinutes, language)
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.4f else 0.9f)
                            },
                            border = glassBorder(highlighted = active),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BN) {
                                        item.nameBn.substringBefore(' ')
                                    } else {
                                        item.nameEn.substringBefore(' ')
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = shortTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Compact Sehri & Iftar Side-by-Side Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FastTile(
                        icon = Icons.Rounded.NightsStay,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        label = if (language == AppLanguage.BN) "সেহরি শেষ" else "Sahri Ends",
                        time = if (language == AppLanguage.BN) prayerResult.sahrEndTimeBn else prayerResult.sahrEndTimeEn,
                        timeColor = MaterialTheme.colorScheme.onSurface,
                        remainingMinutes = prayerResult.minutesUntilSahri,
                        language = language,
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                    )
                    FastTile(
                        icon = Icons.Rounded.WbTwilight,
                        iconTint = MaterialTheme.colorScheme.primary,
                        label = if (language == AppLanguage.BN) "ইফতার" else "Iftar",
                        time = if (language == AppLanguage.BN) prayerResult.iftarTimeBn else prayerResult.iftarTimeEn,
                        timeColor = MaterialTheme.colorScheme.primary,
                        remainingMinutes = prayerResult.minutesUntilIftar,
                        language = language,
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showLocationSheet) {
        PrayerLocationSheet(
            useAutoLocation = useAutoLocation,
            liveDeviceLocation = liveDeviceLocation,
            manualLocation = manualLocation,
            selectedMethod = selectedMethod,
            effectiveMethod = prayerResult?.effectiveMethod
                ?: PrayerCalculationMethod.resolveFor(
                    activeLocation?.timeZoneId ?: TimeZone.getDefault().id
                ),
            language = language,
            onDismiss = { showLocationSheet = false },
            onSelectAutoLocation = onEnableAutoLocation,
            onSelectManualLocation = onSelectManualLocation,
            onSelectMethod = { method -> onSelectCalculationMethod(method.id) },
        )
    }
}

private fun compactPrayerTime(totalMinutes: Int, language: AppLanguage): String {
    val norm = ((totalMinutes % 1440) + 1440) % 1440
    val h24 = norm / 60
    val m = norm % 60
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    val mStr = m.toString().padStart(2, '0')
    return if (language == AppLanguage.BN) {
        "${h12.toBengali()}:${mStr.toBengaliDigits()}"
    } else {
        "$h12:$mStr"
    }
}

@Composable
private fun TimeTile(
    label: String,
    time: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.7f else 0.96f),
        border = glassBorder(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = time,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun FastTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    label: String,
    time: String,
    timeColor: androidx.compose.ui.graphics.Color,
    remainingMinutes: Int?,
    language: AppLanguage,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.45f else 0.95f),
        border = glassBorder(),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                remainingMinutes?.let { mins ->
                    val h = mins / 60
                    val m = mins % 60
                    val badge = if (language == AppLanguage.BN) {
                        if (h > 0) "${h.toBengali()}ঘ.${m.toBengali()}মি." else "${m.toBengali()}মি."
                    } else {
                        if (h > 0) "${h}h ${m}m" else "${m}m"
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = time,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = timeColor,
            )
        }
    }
}
