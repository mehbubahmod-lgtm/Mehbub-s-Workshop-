package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.AppLanguage
import com.example.ui.theme.LiquidGlassFrostedRim
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald50
import kotlinx.coroutines.delay

@Composable
fun WorldClockCard(
    language: AppLanguage,
    title: String,
    localTimeLabel: String,
    prevDayLabel: String,
    nextDayLabel: String,
    selectedCountryIds: List<String>,
    onUpdateCountries: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var showCountryPicker by remember { mutableStateOf(false) }

    val selectedCities = remember(selectedCountryIds) {
        BengaliCalendarUtils.resolveWorldClocks(selectedCountryIds)
    }

    val snapshots = remember(
        nowMillis,
        language,
        localTimeLabel,
        prevDayLabel,
        nextDayLabel,
        selectedCities,
    ) {
        BengaliCalendarUtils.formatWorldClockSnapshots(
            nowMillis = nowMillis,
            language = language,
            cities = selectedCities,
            localTimeLabel = localTimeLabel,
            prevDayLabel = prevDayLabel,
            nextDayLabel = nextDayLabel,
        )
    }

    val primaryInk = heroPrimaryInk()

    HeroGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("world_clock_card"),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryInk,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )

            // Up to 5 selected countries displayed side-by-side; tap any country name/tile to select countries
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                snapshots.forEach { snapshot ->
                    WorldClockCountryTile(
                        snapshot = snapshot,
                        language = language,
                        onClick = { showCountryPicker = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showCountryPicker) {
        WorldClockCountryPickerSheet(
            language = language,
            initialSelectedIds = selectedCities.map { it.id },
            nowMillis = nowMillis,
            localTimeLabel = localTimeLabel,
            prevDayLabel = prevDayLabel,
            nextDayLabel = nextDayLabel,
            onDismiss = { showCountryPicker = false },
            onSave = { updatedIds ->
                onUpdateCountries(updatedIds)
                showCountryPicker = false
            },
        )
    }
}

@Composable
private fun WorldClockCountryTile(
    snapshot: WorldClockSnapshot,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayIcon = if (snapshot.isDaytime) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    val primaryInk = heroPrimaryInk()
    val secondaryInk = heroSecondaryInk()
    val isLiquid = LocalIsLiquidTheme.current
    val tileInteraction = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = tileInteraction,
        modifier = modifier
            .pressSpringFeedback(tileInteraction)
            .frostedTopRim(
                cornerInset = 10.dp,
                color = if (isDarkAppearance()) {
                    MonoEmerald50.copy(alpha = if (snapshot.isDaytime) 0.34f else 0.18f)
                } else {
                    LiquidGlassFrostedRim.copy(alpha = if (snapshot.isDaytime) 0.96f else 0.78f)
                },
                strokeWidth = 0.85.dp,
            )
            .testTag("world_clock_${snapshot.city.id}"),
        color = heroInnerTileColor(subtle = !snapshot.isDaytime),
        shape = RoundedCornerShape(12.dp),
        border = heroInnerBorder(subtle = !snapshot.isDaytime),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.5.dp),
        ) {
            // Compact ISO badge + Day/Night indicator
            Surface(
                color = heroInnerTileColor(),
                shape = RoundedCornerShape(7.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                ) {
                    Text(
                        text = snapshot.city.code,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryInk,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = dayIcon,
                        contentDescription = null,
                        tint = primaryInk,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }

            // Compact 1-line Country name
            Text(
                text = snapshot.city.countryName(language),
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryInk,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            // Live clock time + period + offset
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    text = snapshot.timeMain,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        lineHeight = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = snapshot.periodText,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = snapshot.dayDiffLabel ?: snapshot.offsetLabel,
                    fontSize = 8.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = secondaryInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorldClockCountryPickerSheet(
    language: AppLanguage,
    initialSelectedIds: List<String>,
    nowMillis: Long,
    localTimeLabel: String,
    prevDayLabel: String,
    nextDayLabel: String,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var draftIds by remember(initialSelectedIds) {
        mutableStateOf(
            initialSelectedIds
                .distinct()
                .take(5)
                .ifEmpty { BengaliCalendarUtils.defaultWorldClockIds },
        )
    }

    val allSnapshots = remember(nowMillis, language, localTimeLabel, prevDayLabel, nextDayLabel) {
        BengaliCalendarUtils.formatWorldClockSnapshots(
            nowMillis = nowMillis,
            language = language,
            cities = BengaliCalendarUtils.allWorldClocks,
            localTimeLabel = localTimeLabel,
            prevDayLabel = prevDayLabel,
            nextDayLabel = nextDayLabel,
        )
    }

    val filteredSnapshots = remember(allSnapshots, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allSnapshots
        } else {
            allSnapshots.filter { snap ->
                val c = snap.city
                c.countryBn.lowercase().contains(q) ||
                    c.cityBn.lowercase().contains(q) ||
                    c.countryEn.lowercase().contains(q) ||
                    c.cityEn.lowercase().contains(q) ||
                    c.countryFr.lowercase().contains(q) ||
                    c.cityFr.lowercase().contains(q) ||
                    c.code.lowercase().contains(q)
            }
        }
    }

    val sheetTitle = when (language) {
        AppLanguage.BN -> "দেশ নির্বাচন করুন"
        AppLanguage.EN -> "Select Countries"
        AppLanguage.FR -> "Choisir les pays"
    }
    val sheetSubtitle = when (language) {
        AppLanguage.BN -> "ওয়ার্ল্ড ক্লকে ১ থেকে সর্বোচ্চ ৫টি দেশ নির্বাচন করুন"
        AppLanguage.EN -> "Choose 1 to 5 countries for the World Clock"
        AppLanguage.FR -> "Choisissez entre 1 et 5 pays"
    }
    val searchPlaceholder = when (language) {
        AppLanguage.BN -> "দেশ বা শহর খুঁজুন…"
        AppLanguage.EN -> "Search country or city…"
        AppLanguage.FR -> "Rechercher un pays ou une ville…"
    }
    val emptyText = when (language) {
        AppLanguage.BN -> "কোনো দেশ পাওয়া যায়নি"
        AppLanguage.EN -> "No matching countries"
        AppLanguage.FR -> "Aucun pays trouvé"
    }
    val resetLabel = when (language) {
        AppLanguage.BN -> "ডিফল্ট"
        AppLanguage.EN -> "Reset"
        AppLanguage.FR -> "Réinitialiser"
    }
    val saveLabel = when (language) {
        AppLanguage.BN -> "সংরক্ষণ করুন"
        AppLanguage.EN -> "Save"
        AppLanguage.FR -> "Enregistrer"
    }
    val countBadgeText = if (language == AppLanguage.BN) {
        "${draftIds.size.toBengali()}/৫"
    } else {
        "${draftIds.size}/5"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = sheetSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    border = glassBorder(highlighted = true),
                    modifier = Modifier.testTag("world_clock_picker_count"),
                ) {
                    Text(
                        text = countBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            PremiumSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = searchPlaceholder,
                testTag = "world_clock_country_search",
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                if (filteredSnapshots.isEmpty()) {
                    item {
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                        )
                    }
                } else {
                    items(filteredSnapshots, key = { it.city.id }) { snap ->
                        val isSelected = snap.city.id in draftIds
                        val canSelectMore = draftIds.size < 5
                        val canToggle = if (isSelected) draftIds.size > 1 else canSelectMore

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("world_clock_option_${snap.city.id}"),
                            shape = RoundedCornerShape(18.dp),
                            highlighted = isSelected,
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                null
                            },
                            elevation = if (isSelected) 5.dp else 2.dp,
                            onClick = {
                                if (isSelected) {
                                    if (draftIds.size > 1) {
                                        draftIds = draftIds.filterNot { it == snap.city.id }
                                    }
                                } else if (draftIds.size < 5) {
                                    draftIds = draftIds + snap.city.id
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = snap.city.code,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = snap.city.countryName(language),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${snap.city.cityName(language)} • ${snap.timeMain} ${snap.periodText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Icon(
                                    imageVector = if (isSelected) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Outlined.RadioButtonUnchecked
                                    },
                                    contentDescription = snap.city.countryName(language),
                                    tint = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        canToggle -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = { draftIds = BengaliCalendarUtils.defaultWorldClockIds },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("world_clock_reset_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = resetLabel,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = resetLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                PremiumActionButton(
                    label = saveLabel,
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { onSave(draftIds) },
                    testTag = "world_clock_save_btn",
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
