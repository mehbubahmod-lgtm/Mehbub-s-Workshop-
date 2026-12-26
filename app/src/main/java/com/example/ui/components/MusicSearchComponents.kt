package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.music.MusicSearchResult
import com.example.data.music.MusicSource
import com.example.data.music.SearchSourceFilter
import com.example.data.music.StreamingPlayerState
import com.example.ui.i18n.AppLanguage
import com.example.ui.theme.LocalIsLiquidTheme

enum class DownloaderMode { SEARCH, DIRECT_URL }

@Composable
fun DownloaderModeSwitcher(
    activeMode: DownloaderMode,
    lang: AppLanguage,
    onSelectMode: (DownloaderMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = glassBorder(highlighted = true),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                Triple(
                    DownloaderMode.SEARCH,
                    if (lang == AppLanguage.BN) "গান খুঁজুন" else "Search Songs",
                    Icons.Rounded.Search,
                ),
                Triple(
                    DownloaderMode.DIRECT_URL,
                    if (lang == AppLanguage.BN) "লিংক থেকে" else "Direct Link",
                    Icons.Rounded.Link,
                ),
            ).forEach { (mode, label, icon) ->
                val selected = activeMode == mode
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { onSelectMode(mode) }
                        .testTag("downloader_mode_${mode.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun MusicSearchPanel(
    query: String,
    isSearching: Boolean,
    hasSearched: Boolean,
    succeededSources: Set<MusicSource>,
    lang: AppLanguage,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(shape = RoundedCornerShape(24.dp), modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        if (lang == AppLanguage.BN) "গানের নাম বা শিল্পী লিখুন..." else "Search song or artist...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("music_search_input"),
            )
            PremiumActionButton(
                label = if (isSearching) {
                    if (lang == AppLanguage.BN) "খোঁজা হচ্ছে..." else "Searching..."
                } else {
                    if (lang == AppLanguage.BN) "সার্চ করুন" else "Search"
                },
                icon = Icons.Rounded.Search,
                onClick = { if (!isSearching && query.isNotBlank()) onSearch(query) },
                testTag = "music_search_submit_btn",
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (hasSearched && succeededSources.isNotEmpty()) {
                val names = succeededSources.joinToString(" • ") { if (lang == AppLanguage.BN) it.labelBn else it.labelEn }
                Text(
                    text = names,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MusicFilterChipsRow(
    selectedFilter: SearchSourceFilter,
    results: List<MusicSearchResult>,
    lang: AppLanguage,
    onSelectFilter: (SearchSourceFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchSourceFilter.entries.forEach { filter ->
            val label = if (lang == AppLanguage.BN) filter.labelBn else filter.labelEn
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = { Text(label, maxLines = 1) },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
fun MusicTrackCard(
    track: MusicSearchResult,
    isActiveTrack: Boolean,
    isPlaying: Boolean,
    isPreparing: Boolean,
    isDownloadingThis: Boolean,
    lang: AppLanguage,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        shape = RoundedCornerShape(18.dp),
        highlighted = isActiveTrack,
        onClick = onPlayClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassIconContainer(
                icon = Icons.Outlined.MusicNote,
                contentDescription = track.title,
                size = 44.dp,
                iconSize = 20.dp,
                inverted = isActiveTrack,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sourceLabel = if (lang == AppLanguage.BN) track.source.labelBn else track.source.labelEn
                val modeLabel = when {
                    track.isPreviewOnly -> if (lang == AppLanguage.BN) "৩০ সে. প্রিভিউ" else "30s Preview"
                    track.canDownload -> if (lang == AppLanguage.BN) "ডাউনলোডযোগ্য" else "Download"
                    else -> if (lang == AppLanguage.BN) "পূর্ণ স্ট্রিম" else "Full Stream"
                }
                val durationLabel = track.durationSec?.takeIf { it > 0 }?.let { sec ->
                    val m = sec / 60
                    val s = sec % 60
                    " • $m:${s.toString().padStart(2, '0')}"
                }.orEmpty()
                Text(
                    text = "${track.artist} • $sourceLabel • $modeLabel$durationLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onPlayClick) {
                if (isPreparing) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (track.canDownload) {
                IconButton(onClick = onDownloadClick, enabled = !isDownloadingThis) {
                    if (isDownloadingThis) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StreamingMiniPlayerBar(
    playerState: StreamingPlayerState,
    isDownloadingThis: Boolean,
    lang: AppLanguage,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadClick: (MusicSearchResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playerState.track ?: return
    val isLiquid = LocalIsLiquidTheme.current
    val isDark = isDarkAppearance()
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = glassBorder(highlighted = true),
        modifier = modifier
            .fillMaxWidth()
            .softNeumorphicShadow(
                cornerRadius = 24.dp,
                depth = 5.dp,
                isLiquid = isLiquid,
                isDark = isDark,
            ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                ) {
                    IconButton(onClick = onTogglePlayPause) {
                        if (playerState.isPreparing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = playerState.error ?: track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (track.canDownload) {
                    IconButton(onClick = { onDownloadClick(track) }, enabled = !isDownloadingThis) {
                        if (isDownloadingThis) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = "Download")
                        }
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close player")
                }
            }
            if (playerState.durationMs > 0L) {
                Slider(
                    value = playerState.positionMs.toFloat().coerceIn(0f, playerState.durationMs.toFloat()),
                    onValueChange = { onSeekTo(it.toLong()) },
                    valueRange = 0f..playerState.durationMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier.height(24.dp),
                )
            }
        }
    }
}
