package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prayer.PrayerCalculationMethod
import com.example.data.prayer.PrayerLocation
import com.example.data.prayer.PrayerLocationSearchService
import com.example.data.prayer.PrayerTimesCalculator
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerLocationSheet(
    useAutoLocation: Boolean,
    liveDeviceLocation: PrayerLocation?,
    manualLocation: PrayerLocation?,
    selectedMethod: PrayerCalculationMethod,
    effectiveMethod: PrayerCalculationMethod,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelectAutoLocation: () -> Unit,
    onSelectManualLocation: (PrayerLocation) -> Unit,
    onSelectMethod: (PrayerCalculationMethod) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PrayerLocation>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchCompleted by remember { mutableStateOf(false) }

    var showMethodPicker by remember { mutableStateOf(false) }
    var showCustomCoords by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf(manualLocation?.nameEn.orEmpty()) }
    var customLat by remember {
        mutableStateOf(
            manualLocation?.let { String.format(Locale.US, "%.4f", it.latitude) }.orEmpty()
        )
    }
    var customLon by remember {
        mutableStateOf(
            manualLocation?.let { String.format(Locale.US, "%.4f", it.longitude) }.orEmpty()
        )
    }
    var customTz by remember { mutableStateOf(manualLocation?.timeZoneId ?: TimeZone.getDefault().id) }
    var customError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            isSearching = false
            searchCompleted = false
            return@LaunchedEffect
        }
        isSearching = true
        searchCompleted = false
        delay(350L)
        searchResults = PrayerLocationSearchService.searchLocations(context, trimmed)
        isSearching = false
        searchCompleted = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (language == AppLanguage.BN) "নামাজের স্থান নির্ধারণ করুন" else "Set Prayer Location",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("prayer_location_sheet_close_btn"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // 1. Live / Running GPS Option
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (useAutoLocation) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = glassBorder(highlighted = useAutoLocation),
                onClick = {
                    onSelectAutoLocation()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_location_auto_gps_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconContainer(
                        icon = Icons.Outlined.MyLocation,
                        contentDescription = null,
                        size = 38.dp,
                        iconSize = 20.dp,
                        inverted = useAutoLocation,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "রানিং লোকেশন (অটো GPS)"
                            } else {
                                "Running Location (Auto GPS)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = liveDeviceLocation?.let { loc ->
                                if (language == AppLanguage.BN) loc.nameBn else loc.nameEn
                            } ?: if (language == AppLanguage.BN) {
                                "ফোনের বর্তমান অবস্থান অনুযায়ী স্বয়ংক্রিয়ভাবে আপডেট হবে"
                            } else {
                                "Updates automatically wherever you are"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (useAutoLocation) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // 1b. Calculation Method Selector (UOIF France, MWL, IFB/Karachi, ISNA, Umm al-Qura, etc.)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = glassBorder(highlighted = showMethodPicker),
                onClick = { showMethodPicker = !showMethodPicker },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_method_picker_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (language == AppLanguage.BN) "হিসাব পদ্ধতি" else "Calculation Method",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (selectedMethod == PrayerCalculationMethod.AUTO) {
                                "${if (language == AppLanguage.BN) "অটো" else "Auto"} (${effectiveMethod.shortLabel} • ${effectiveMethod.detailLabel})"
                            } else {
                                "${selectedMethod.shortLabel} • ${selectedMethod.detailLabel}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = if (showMethodPicker) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                    )
                }
            }

            AnimatedVisibility(visible = showMethodPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrayerCalculationMethod.entries.forEach { method ->
                        val isSelected = selectedMethod == method
                        val subtitle = if (method == PrayerCalculationMethod.AUTO) {
                            "${if (language == AppLanguage.BN) "বর্তমান অঞ্চলে:" else "Current region:"} ${effectiveMethod.shortLabel} (${effectiveMethod.detailLabel})"
                        } else {
                            method.detailLabel
                        }
                        ManualCityRow(
                            location = liveDeviceLocation ?: manualLocation ?: PrayerTimesCalculator.defaultLocation,
                            displayName = if (language == AppLanguage.BN) method.labelBn else method.labelEn,
                            subtitle = subtitle,
                            isSelected = isSelected,
                            onClick = {
                                onSelectMethod(method)
                                showMethodPicker = false
                            },
                        )
                    }
                }
            }

            // 2. Manual Global City Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        if (language == AppLanguage.BN) {
                            "যেকোনো শহর বা এলাকা খুঁজুন (যেমন: Paris, Dhaka)"
                        } else {
                            "Search any city worldwide (e.g. Paris, Toronto)"
                        }
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                trailingIcon = {
                    when {
                        isSearching -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        searchQuery.isNotEmpty() -> IconButton(
                            onClick = { searchQuery = "" },
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_location_search_input"),
            )

            // Search Results
            if (searchQuery.trim().length >= 2) {
                when {
                    isSearching -> Unit
                    searchResults.isEmpty() && searchCompleted -> {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "কোনো স্থান পাওয়া যায়নি। নিচে ম্যানুয়াল অক্ষাংশ/দ্রাঘিমাংশ ব্যবহার করতে পারেন।"
                            } else {
                                "No matching place found. You can enter coordinates manually below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    searchResults.isNotEmpty() -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            searchResults.forEach { loc ->
                                val isSelected = !useAutoLocation && manualLocation?.id == loc.id
                                ManualCityRow(
                                    location = loc,
                                    displayName = loc.nameEn,
                                    subtitle = "${loc.timeZoneId} • ${
                                        String.format(Locale.US, "%.2f, %.2f", loc.latitude, loc.longitude)
                                    }",
                                    isSelected = isSelected,
                                    onClick = {
                                        onSelectManualLocation(loc)
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 3. Expandable Custom Coordinates Section
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = glassBorder(highlighted = showCustomCoords),
                onClick = { showCustomCoords = !showCustomCoords },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_location_custom_coords_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditLocationAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "কাস্টম স্থানাঙ্ক দিয়ে সেট করুন"
                            } else {
                                "Set Custom Coordinates"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "অক্ষাংশ, দ্রাঘিমাংশ ও টাইমজোন মেন্যুয়ালি দিন"
                            } else {
                                "Enter latitude, longitude & timezone manually"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (showCustomCoords) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                    )
                }
            }

            AnimatedVisibility(visible = showCustomCoords) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it; customError = null },
                        singleLine = true,
                        label = { Text(if (language == AppLanguage.BN) "স্থানের নাম (ঐচ্ছিক)" else "Place name (optional)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customLat,
                            onValueChange = { customLat = it; customError = null },
                            singleLine = true,
                            label = { Text(if (language == AppLanguage.BN) "অক্ষাংশ (Lat)" else "Latitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = customLon,
                            onValueChange = { customLon = it; customError = null },
                            singleLine = true,
                            label = { Text(if (language == AppLanguage.BN) "দ্রাঘিমাংশ (Lon)" else "Longitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = customTz,
                        onValueChange = { customTz = it; customError = null },
                        singleLine = true,
                        label = { Text(if (language == AppLanguage.BN) "টাইমজোন (যেমন: Europe/Paris)" else "Timezone (e.g. Europe/Paris)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    customError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = {
                            val built = PrayerLocationSearchService.buildCustomLocation(
                                name = customName,
                                latitudeText = customLat,
                                longitudeText = customLon,
                                timeZoneId = customTz,
                            )
                            if (built != null) {
                                onSelectManualLocation(built)
                                onDismiss()
                            } else {
                                customError = if (language == AppLanguage.BN) {
                                    "সঠিক অক্ষাংশ (-90 থেকে 90) এবং দ্রাঘিমাংশ (-180 থেকে 180) দিন।"
                                } else {
                                    "Please enter valid latitude (-90..90) and longitude (-180..180)."
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_location_custom_save_btn"),
                    ) {
                        Text(if (language == AppLanguage.BN) "মেন্যুয়াল লোকেশন সেভ করুন" else "Save Manual Location")
                    }
                }
            }

            // 4. Current Saved Manual Location (if set and not in search mode)
            if (searchQuery.trim().length < 2 && manualLocation != null && !useAutoLocation) {
                Text(
                    text = if (language == AppLanguage.BN) "নির্বাচিত মেন্যুয়াল স্থান" else "Saved Manual Location",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ManualCityRow(
                    location = manualLocation,
                    displayName = if (language == AppLanguage.BN) manualLocation.nameBn else manualLocation.nameEn,
                    subtitle = "${manualLocation.timeZoneId} • ${
                        String.format(Locale.US, "%.2f, %.2f", manualLocation.latitude, manualLocation.longitude)
                    }",
                    isSelected = true,
                    onClick = onDismiss,
                )
            }

            // 5. Optional Quick Cities (only when search is empty)
            if (searchQuery.trim().length < 2) {
                Text(
                    text = if (language == AppLanguage.BN) "দ্রুত বাছাই (ঐচ্ছিক)" else "Quick Select (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrayerTimesCalculator.predefinedLocations.forEach { loc ->
                        val isSelected = !useAutoLocation && manualLocation?.id == loc.id
                        ManualCityRow(
                            location = loc,
                            displayName = if (language == AppLanguage.BN) loc.nameBn else loc.nameEn,
                            subtitle = loc.timeZoneId,
                            isSelected = isSelected,
                            onClick = {
                                onSelectManualLocation(loc)
                                onDismiss()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ManualCityRow(
    location: PrayerLocation,
    displayName: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = glassBorder(highlighted = isSelected),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
