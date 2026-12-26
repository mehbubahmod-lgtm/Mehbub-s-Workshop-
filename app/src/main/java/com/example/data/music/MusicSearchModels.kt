package com.example.data.music

enum class MusicSource(val labelEn: String, val labelBn: String) {
    YOUTUBE("YouTube", "ইউটিউব"),
    ARCHIVE_ORG("Archive.org", "আর্কাইভ"),
    AUDIUS("Audius", "অডিয়াস"),
    WIKIMEDIA("Commons", "কমন্স"),
    ITUNES("iTunes", "আইটিউনস"),
}

enum class SearchSourceFilter(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    DOWNLOADABLE("Download", "ডাউনলোড"),
    YOUTUBE("YouTube", "ইউটিউব"),
    ARCHIVE("Archive", "আর্কাইভ"),
    AUDIUS("Audius", "অডিয়াস"),
    COMMONS("Commons", "কমন্স"),
    STREAM_ONLY("Stream", "স্ট্রিম"),
    ITUNES("iTunes", "আইটিউনস"),
}

data class MusicSearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val source: MusicSource,
    val album: String? = null,
    val durationSec: Int? = null,
    val sizeBytes: Long? = null,
    val artworkUrl: String? = null,
    val streamUrl: String? = null,
    val streamHeaders: Map<String, String> = emptyMap(),
    val downloadUrl: String? = null,
    val canDownload: Boolean = false,
    val fileExtension: String = "mp3",
    val mimeType: String = "audio/mpeg",
    val remoteIdentifier: String? = null,
    val isPreviewOnly: Boolean = false,
    val localDriveItemId: Long? = null,
)

data class MusicSearchResponse(
    val results: List<MusicSearchResult>,
    val succeededSources: Set<MusicSource>,
    val failedSources: Set<MusicSource>,
)

data class StreamingPlayerState(
    val track: MusicSearchResult? = null,
    val isPreparing: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
)
