package com.example.ui.screens

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import java.util.Calendar
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.BengaliCalendarUtils
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.HeroGlassPanel
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PrayerTimesWidget
import com.example.ui.components.StorageBreakdownWidget
import com.example.ui.components.WorldClockCard
import com.example.ui.components.frostedTopRim
import com.example.ui.components.glassBorder
import com.example.ui.components.heroInnerBorder
import com.example.ui.components.heroInnerTileColor
import com.example.ui.components.heroPrimaryInk
import com.example.ui.components.heroSecondaryInk
import com.example.ui.components.isDarkAppearance
import com.example.ui.components.liquidGlassTileBackground
import com.example.ui.components.pressSpringFeedback
import com.example.ui.components.softNeumorphicShadow
import com.example.ui.components.subtleEntranceMotion
import com.example.ui.components.toBengali
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.BengaliStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import com.example.ui.state.AppDestination
import com.example.ui.state.WorkshopUiState
import com.example.ui.theme.LightGlassFrostedRim
import com.example.ui.theme.LocalIsLiquidTheme
import com.example.ui.theme.MonoEmerald50
import com.example.ui.theme.MonoEmerald850

@Composable
fun DashboardScreen(
    state: WorkshopUiState,
    onOpenMiniApp: (AppDestination) -> Unit,
    onNewNote: () -> Unit,
    onOpenProfile: () -> Unit,
    onQuickImportToDrive: () -> Unit,
    onAutoSenseWeather: (Context) -> Unit = {},
    onUpdateWeatherAtCoordinates: (Context, Double, Double) -> Unit = { _, _, _ -> },
    onUpdateWorldClockCountries: (List<String>) -> Unit = {},
    onResumeMp3OverMobileData: () -> Unit = {},
    onRefreshQuota: () -> Unit = {},
    onEnablePrayerAutoLocation: (Context) -> Unit = {},
    onSelectPrayerManualLocation: (com.example.data.prayer.PrayerLocation) -> Unit = {},
    onTogglePrayerMadhab: (Boolean) -> Unit = {},
    onSelectPrayerCalculationMethod: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    val isLiquid = LocalIsLiquidTheme.current
    val context = LocalContext.current

    var hasLocationPermission by remember {
        mutableStateOf(com.example.data.weather.DeviceLocationHelper.hasLocationPermission(context))
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasLocationPermission = granted ||
            com.example.data.weather.DeviceLocationHelper.hasLocationPermission(context)
        if (hasLocationPermission) {
            onAutoSenseWeather(context)
        }
    }

    var currentDeviceLocation by remember {
        mutableStateOf<com.example.data.weather.ResolvedDeviceLocation?>(null)
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            val loc = com.example.data.weather.DeviceLocationHelper.getCurrentDeviceLocation(context)
            if (loc != null) {
                currentDeviceLocation = loc
            }
        }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val msUntilNextMinute = (60_000L - (now % 60_000L)) + 150L
            delay(msUntilNextMinute)
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            onAutoSenseWeather(context)
            while (true) {
                delay(10 * 60_000L)
                onAutoSenseWeather(context)
            }
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentWeatherFetchedAt by rememberUpdatedState(state.dhakaWeather?.fetchedAtMillis ?: 0L)
    DisposableEffect(lifecycleOwner, hasLocationPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = System.currentTimeMillis()
                nowMillis = now
                if (hasLocationPermission && (now - currentWeatherFetchedAt) > 5 * 60_000L) {
                    onAutoSenseWeather(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(hasLocationPermission) {
        val unregister = if (hasLocationPermission) {
            com.example.data.weather.DeviceLocationHelper.registerLocationUpdates(context) { loc ->
                currentDeviceLocation = com.example.data.weather.ResolvedDeviceLocation(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    placeName = "",
                )
                onUpdateWeatherAtCoordinates(context, loc.latitude, loc.longitude)
            }
        } else {
            {}
        }
        onDispose { unregister() }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Centered App Title Header acting as Settings trigger
        item {
            val titleInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f),
                    border = glassBorder(highlighted = true),
                    modifier = Modifier
                        .softNeumorphicShadow(
                            cornerRadius = 16.dp,
                            depth = 3.dp,
                            isLiquid = isLiquid,
                            isDark = isDarkAppearance(),
                        )
                        .pressSpringFeedback(titleInteraction)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = titleInteraction,
                            indication = androidx.compose.material3.ripple(),
                            onClick = onOpenProfile,
                        )
                        .testTag("dashboard_title_settings_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = s.settingsTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = s.appTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (state.isRestoring || state.deferredMp3Count > 0 || (!state.isNetworkOnline && state.pendingSyncCount > 0)) {
            item {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    highlighted = state.isRestoring,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_restore_banner"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    state.isRestoring -> state.restoreStageLabel ?: s.restoringProgressTitle
                                    state.deferredMp3Count > 0 -> "${s.mp3WifiOnlyLabel}: ${state.deferredMp3Count}"
                                    else -> "${s.queuedOfflineLabel}: ${state.pendingSyncCount}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.isRestoring && state.restoreTotalCount > 0) {
                                Text(
                                    text = "${state.restoreCompletedCount}/${state.restoreTotalCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!state.restoreCurrentFileName.isNullOrBlank() && state.isRestoring) {
                            Text(
                                text = state.restoreCurrentFileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.isRestoring) {
                            val frac = if (state.restoreTotalCount > 0) {
                                ((state.restoreCompletedCount.toFloat() + (state.restoreCurrentProgress ?: 0f)) /
                                    state.restoreTotalCount.toFloat()).coerceIn(0f, 1f)
                            } else null
                            if (frac != null) {
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outline,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                        if (!state.isRestoring && state.deferredMp3Count > 0) {
                            OutlinedButton(
                                onClick = onResumeMp3OverMobileData,
                                shape = RoundedCornerShape(14.dp),
                                border = glassBorder(highlighted = true),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_resume_mp3_btn"),
                            ) {
                                Text("${s.resumeMp3MobileBtn} (${state.deferredMp3Count})", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Unified Date & Live Weather Bento Widget (compact layout)
        item {
            val bnStrings = BengaliStrings
            val activeCalendar = remember(nowMillis) {
                Calendar.getInstance().apply { timeInMillis = nowMillis }
            }
            val dateKey = remember(activeCalendar) {
                "${activeCalendar.get(Calendar.YEAR)}-${activeCalendar.get(Calendar.DAY_OF_YEAR)}-${activeCalendar.timeZone.id}"
            }
            val banglaDate = remember(dateKey) {
                BengaliCalendarUtils.getBanglaDate(calendar = activeCalendar, language = AppLanguage.BN)
            }
            val englishDate = remember(dateKey) {
                BengaliCalendarUtils.getBanglaDate(calendar = activeCalendar, language = AppLanguage.EN)
            }
            val hijriDate = remember(dateKey) {
                BengaliCalendarUtils.getHijriDate(calendar = activeCalendar, language = AppLanguage.BN)
            }
            val banglaDateLabel = remember(banglaDate) {
                "${banglaDate.day.toBengali()} ${banglaDate.monthName} ${banglaDate.year.toBengali()}"
            }
            val hijriLabel = remember(hijriDate) {
                "${hijriDate.day.toBengali()} ${hijriDate.monthName} ${hijriDate.year.toBengali()}"
            }
            val activeLocationLabel = state.dhakaWeather?.locationName?.takeIf { it.isNotBlank() }

            val triggerWeatherRefresh = {
                if (hasLocationPermission) {
                    onAutoSenseWeather(context)
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }

            HeroGlassPanel(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .subtleEntranceMotion(index = 0)
                    .testTag("dashboard_hero_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 1. Compact single-row Weekday, Season, and Location Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeroMetaChip(
                            icon = Icons.Rounded.Today,
                            text = banglaDate.weekdayName,
                            modifier = Modifier.testTag("hero_weekday_pill"),
                        )
                        HeroMetaChip(
                            icon = Icons.Rounded.Spa,
                            text = banglaDate.season,
                            modifier = Modifier.testTag("hero_season_pill"),
                        )
                        if (activeLocationLabel != null) {
                            HeroMetaChip(
                                icon = Icons.Rounded.MyLocation,
                                text = activeLocationLabel,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("hero_location_pill"),
                            )
                        }
                    }

                    // 2. Compact Bangla, Arabic (Hijri), and English Date Glass Cards side-by-side
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeroDateCard(
                            icon = Icons.Rounded.CalendarToday,
                            eraLabel = "বাংলা",
                            dateLabel = banglaDateLabel,
                            highlighted = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("hero_bangla_date"),
                        )
                        HeroDateCard(
                            icon = Icons.Rounded.NightsStay,
                            eraLabel = "আরবি",
                            dateLabel = hijriLabel,
                            highlighted = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("hero_hijri_date_badge"),
                        )
                        HeroDateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            eraLabel = "ইংরেজি",
                            dateLabel = englishDate.gregorianLabel,
                            highlighted = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("hero_gregorian_date"),
                        )
                    }

                    // 3. Compact Combined Weather & Rain Forecast Glass Card
                    DateWeatherBadge(
                        weather = state.dhakaWeather,
                        isLoading = state.isLoadingWeather,
                        unavailable = state.weatherUnavailable,
                        hasLocationPermission = hasLocationPermission,
                        onClick = triggerWeatherRefresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hero_weather_badge"),
                    )
                }
            }
        }

        // Customizable 5-Country World Clock
        item {
            WorldClockCard(
                language = lang,
                title = s.worldClockTitle,
                localTimeLabel = s.localTimeLabel,
                prevDayLabel = s.prevDayLabel,
                nextDayLabel = s.nextDayLabel,
                selectedCountryIds = state.selectedWorldClockIds,
                onUpdateCountries = onUpdateWorldClockCountries,
                modifier = Modifier.subtleEntranceMotion(index = 1),
            )
        }

        // Location-based Prayer Times Widget (always follows live GPS or saved manual location)
        item {
            val resolvedLivePrayerLocation = when {
                currentDeviceLocation != null && currentDeviceLocation!!.placeName.isNotBlank() -> {
                    val loc = currentDeviceLocation!!
                    com.example.data.prayer.PrayerLocation(
                        id = "device_auto",
                        nameBn = loc.placeName,
                        nameEn = loc.placeName,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        timeZoneId = java.util.TimeZone.getDefault().id,
                        isAutoGps = true,
                    )
                }
                state.prayerLastAutoLocation != null -> state.prayerLastAutoLocation
                currentDeviceLocation != null -> {
                    val loc = currentDeviceLocation!!
                    val fallbackLabel = if (lang == AppLanguage.BN) "বর্তমান অবস্থান" else "Current Location"
                    com.example.data.prayer.PrayerLocation(
                        id = "device_auto",
                        nameBn = fallbackLabel,
                        nameEn = fallbackLabel,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        timeZoneId = java.util.TimeZone.getDefault().id,
                        isAutoGps = true,
                    )
                }
                else -> null
            }

            PrayerTimesWidget(
                useAutoLocation = state.prayerUseAutoLocation,
                liveDeviceLocation = resolvedLivePrayerLocation,
                manualLocation = state.prayerManualLocation,
                isHanafiAsr = state.prayerIsHanafiAsr,
                calculationMethodId = state.prayerCalculationMethodId,
                language = lang,
                nowMillis = nowMillis,
                onEnableAutoLocation = {
                    if (hasLocationPermission) {
                        onEnablePrayerAutoLocation(context)
                    } else {
                        onEnablePrayerAutoLocation(context)
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
                onSelectManualLocation = onSelectPrayerManualLocation,
                onToggleMadhab = onTogglePrayerMadhab,
                onSelectCalculationMethod = onSelectPrayerCalculationMethod,
                modifier = Modifier.subtleEntranceMotion(index = 2),
            )
        }

    }
}



@Composable
private fun HeroMetaChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val pillShape = RoundedCornerShape(12.dp)
    Surface(
        color = if (isDark) heroInnerTileColor() else Color.Transparent,
        shape = pillShape,
        border = heroInnerBorder(subtle = false),
        modifier = modifier
            .clip(pillShape)
            .liquidGlassTileBackground(isDark = isDark)
            .frostedTopRim(
                cornerInset = 10.dp,
                color = if (isDark) MonoEmerald50.copy(alpha = 0.20f) else LightGlassFrostedRim.copy(alpha = 0.96f),
                strokeWidth = 0.9.dp,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = heroPrimaryInk(),
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = heroPrimaryInk(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeroDateCard(
    icon: ImageVector,
    eraLabel: String,
    dateLabel: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val cardShape = RoundedCornerShape(12.dp)
    Surface(
        color = if (isDark) heroInnerTileColor(subtle = !highlighted) else Color.Transparent,
        shape = cardShape,
        border = heroInnerBorder(subtle = false),
        modifier = modifier
            .clip(cardShape)
            .liquidGlassTileBackground(isDark = isDark)
            .frostedTopRim(
                cornerInset = 10.dp,
                color = if (isDark) MonoEmerald50.copy(alpha = 0.24f) else LightGlassFrostedRim.copy(alpha = 0.96f),
                strokeWidth = 1.dp,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = eraLabel,
                    tint = heroSecondaryInk(),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = eraLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = heroSecondaryInk(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = heroPrimaryInk(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DateWeatherBadge(
    weather: com.example.data.weather.DhakaWeather?,
    isLoading: Boolean,
    unavailable: Boolean,
    hasLocationPermission: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryInk = heroPrimaryInk()
    val secondaryInk = heroSecondaryInk()

    val weatherIcon: ImageVector = when (weather?.condition) {
        com.example.data.weather.WeatherConditionKind.CLEAR ->
            if (weather.isDaytime) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
        com.example.data.weather.WeatherConditionKind.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
        com.example.data.weather.WeatherConditionKind.OVERCAST -> Icons.Rounded.Cloud
        com.example.data.weather.WeatherConditionKind.FOG -> Icons.Rounded.Grain
        com.example.data.weather.WeatherConditionKind.DRIZZLE -> Icons.Rounded.Grain
        com.example.data.weather.WeatherConditionKind.RAIN -> Icons.Rounded.WaterDrop
        com.example.data.weather.WeatherConditionKind.STORM -> Icons.Rounded.Thunderstorm
        com.example.data.weather.WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
        null -> Icons.Rounded.FilterDrama
    }

    val conditionLabel = when {
        weather != null -> weather.bengaliConditionLabel()
        !hasLocationPermission -> "লোকেশন অনুমতি দিন (ট্যাপ করুন)"
        isLoading -> "লোকেশন ও আবহাওয়া লোড হচ্ছে…"
        unavailable -> "লোকেশন পাওয়া যায়নি • পুনরায় চেষ্টা করুন"
        else -> "লোকেশন নির্ণয় হচ্ছে…"
    }

    val tempText = weather?.let { "${it.temperatureCelsius.toBengali()}°সে" }
    val feelsLikeText = weather?.let {
        "অনুভূত ${it.apparentCelsius.toBengali()}°সে"
    }
    val detailText = remember(conditionLabel, feelsLikeText, weather?.humidityPercent) {
        buildString {
            append(conditionLabel)
            if (feelsLikeText != null) {
                append(" • ")
                append(feelsLikeText)
            }
            weather?.humidityPercent?.let { hum ->
                append(" • আর্দ্রতা ")
                append(hum.toBengali())
                append("%")
            }
        }
    }
    val headerText = when {
        weather != null && isLoading -> "আজকের আবহাওয়া • ${weather.locationName} (আপডেট হচ্ছে…)"
        weather != null -> "আজকের আবহাওয়া • ${weather.locationName}"
        !hasLocationPermission -> "আজকের আবহাওয়া • লোকেশন বন্ধ"
        else -> "আজকের আবহাওয়া • লোকেশন খুঁজছে…"
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isDark = isDarkAppearance()
    val isLiquid = LocalIsLiquidTheme.current
    val cardShape = RoundedCornerShape(12.dp)
    Surface(
        color = if (isDark) heroInnerTileColor(subtle = true) else Color.Transparent,
        shape = cardShape,
        border = heroInnerBorder(subtle = false),
        modifier = modifier
            .pressSpringFeedback(interactionSource)
            .clip(cardShape)
            .liquidGlassTileBackground(isDark = isDark)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .frostedTopRim(
                cornerInset = 10.dp,
                color = if (isDark) MonoEmerald50.copy(alpha = 0.22f) else LightGlassFrostedRim.copy(alpha = 0.96f),
                strokeWidth = 1.dp,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Icon(
                    imageVector = weatherIcon,
                    contentDescription = "আজকের আবহাওয়া",
                    tint = primaryInk,
                    modifier = Modifier.size(22.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (weather?.isAutoLocated == true || !hasLocationPermission) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = secondaryInk,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (tempText != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 1.6.dp,
                                color = primaryInk,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = tempText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk,
                            maxLines = 1,
                        )
                    }
                } else if (isLoading) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = primaryInk,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "আবহাওয়া রিফ্রেশ",
                        tint = primaryInk,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            if (weather != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            if (isDark) {
                                MonoEmerald50.copy(alpha = 0.14f)
                            } else {
                                Color(0xFF0F172A).copy(alpha = 0.08f)
                            },
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hero_rain_forecast_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Umbrella,
                        contentDescription = "বৃষ্টির পূর্বাভাস",
                        tint = primaryInk,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "বৃষ্টির পূর্বাভাস: ${weather.rainForecastBn}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
