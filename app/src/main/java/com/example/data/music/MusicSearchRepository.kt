package com.example.data.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MusicSearchRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val youTubeExtractor = YouTubeAudioExtractor()

    suspend fun search(rawQuery: String): MusicSearchResponse = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return@withContext MusicSearchResponse(emptyList(), emptySet(), emptySet())
        }
        coroutineScope {
            val youtube = async { runCatching { youTubeExtractor.searchTracks(query, limit = 12) } }
            val archive = async { runCatching { searchArchiveOrg(query) } }
            val audius = async { runCatching { searchAudius(query) } }
            val wikimedia = async { runCatching { searchWikimedia(query) } }
            val itunes = async { runCatching { searchItunes(query) } }

            val succeeded = mutableSetOf<MusicSource>()
            val failed = mutableSetOf<MusicSource>()
            val fullDownloadable = mutableListOf<MusicSearchResult>()
            val fullStreamOnly = mutableListOf<MusicSearchResult>()
            val previews = mutableListOf<MusicSearchResult>()

            listOf(
                MusicSource.YOUTUBE to youtube.await(),
                MusicSource.ARCHIVE_ORG to archive.await(),
                MusicSource.AUDIUS to audius.await(),
                MusicSource.WIKIMEDIA to wikimedia.await(),
                MusicSource.ITUNES to itunes.await(),
            ).forEach { (source, res) ->
                res.onSuccess { list ->
                    if (list.isNotEmpty() || source != MusicSource.YOUTUBE) {
                        succeeded.add(source)
                    }
                    list.forEach { item ->
                        when {
                            item.isPreviewOnly -> previews.add(item)
                            item.canDownload -> fullDownloadable.add(item)
                            else -> fullStreamOnly.add(item)
                        }
                    }
                }.onFailure {
                    failed.add(source)
                }
            }

            // Always put full-length downloadable songs first, followed by full streams, and keep
            // 30-second preview-only clips at the very end so users get complete playable & downloadable tracks.
            val combined = (fullDownloadable + fullStreamOnly + previews).distinctBy { it.id }

            MusicSearchResponse(
                results = combined,
                succeededSources = succeeded,
                failedSources = failed,
            )
        }
    }

    suspend fun resolveTrackUrls(track: MusicSearchResult): MusicSearchResult =
        withContext(Dispatchers.IO) {
            if (track.source == MusicSource.YOUTUBE) {
                val watchUrl = track.downloadUrl
                    ?: track.remoteIdentifier?.let { "https://www.youtube.com/watch?v=$it" }
                    ?: return@withContext track
                val resolved = runCatching { youTubeExtractor.resolveAudio(watchUrl) }.getOrNull()
                    ?: return@withContext track
                val best = resolved.candidates.firstOrNull() ?: return@withContext track
                return@withContext track.copy(
                    streamUrl = best.streamUrl,
                    streamHeaders = best.headers,
                    downloadUrl = watchUrl,
                    canDownload = true,
                    fileExtension = best.extension,
                    mimeType = best.mimeType,
                    isPreviewOnly = false,
                )
            }

            if (track.source != MusicSource.ARCHIVE_ORG || !track.streamUrl.isNullOrBlank()) {
                return@withContext track
            }
            val identifier = track.remoteIdentifier ?: return@withContext track
            val encodedId = URLEncoder.encode(identifier, "UTF-8").replace("+", "%20")
            val req = Request.Builder()
                .url("https://archive.org/metadata/$encodedId")
                .header("User-Agent", "MehbuberKormoshala/1.0")
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext track
                    val body = resp.body?.string().orEmpty()
                    val files = JSONObject(body).optJSONArray("files") ?: return@withContext track
                    for (i in 0 until files.length()) {
                        val obj = files.optJSONObject(i) ?: continue
                        val name = obj.optString("name")
                        val lower = name.lowercase()
                        if (lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".ogg") || lower.endsWith(".flac")) {
                            // Encode path segments individually so nested '/' separators stay valid (avoids HTTP 404).
                            val encodedName = name.split('/').joinToString("/") { segment ->
                                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                            }
                            val url = "https://archive.org/download/$encodedId/$encodedName"
                            val ext = lower.substringAfterLast('.')
                            val mime = when (ext) {
                                "m4a" -> "audio/mp4"
                                "ogg" -> "audio/ogg"
                                "flac" -> "audio/flac"
                                else -> "audio/mpeg"
                            }
                            return@withContext track.copy(
                                streamUrl = url,
                                downloadUrl = url,
                                canDownload = true,
                                fileExtension = ext,
                                mimeType = mime,
                                sizeBytes = obj.optLong("size").takeIf { it > 0L } ?: track.sizeBytes,
                            )
                        }
                    }
                    track
                }
            }.getOrDefault(track)
        }

    private fun searchArchiveOrg(query: String): List<MusicSearchResult> {
        val q = URLEncoder.encode("($query) AND mediatype:audio", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier&fl[]=title&fl[]=creator&rows=8&output=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MehbuberKormoshala/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Archive HTTP ${resp.code}")
            val docs = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("response")
                ?.optJSONArray("docs") ?: return emptyList()
            val out = mutableListOf<MusicSearchResult>()
            for (i in 0 until docs.length()) {
                val obj = docs.optJSONObject(i) ?: continue
                val id = obj.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                val title = obj.optString("title").ifBlank { id }
                val artist = obj.optString("creator").ifBlank { "Internet Archive" }
                out.add(
                    MusicSearchResult(
                        id = "archive_$id",
                        title = title,
                        artist = artist,
                        source = MusicSource.ARCHIVE_ORG,
                        canDownload = true,
                        fileExtension = "mp3",
                        mimeType = "audio/mpeg",
                        remoteIdentifier = id,
                    )
                )
            }
            return out
        }
    }

    private fun searchAudius(query: String): List<MusicSearchResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://discoveryprovider.audius.co/v1/tracks/search?query=$q&app_name=MehbuberKormoshala&limit=8"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MehbuberKormoshala/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Audius HTTP ${resp.code}")
            val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return emptyList()
            val out = mutableListOf<MusicSearchResult>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = obj.optString("title").ifBlank { continue }
                val artist = obj.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Audius Artist" }
                val duration = obj.optInt("duration").takeIf { it > 0 }
                val streamUrl = "https://discoveryprovider.audius.co/v1/tracks/$id/stream?app_name=MehbuberKormoshala"
                val downloadable = obj.optBoolean("is_downloadable", false)
                out.add(
                    MusicSearchResult(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        source = MusicSource.AUDIUS,
                        durationSec = duration,
                        streamUrl = streamUrl,
                        downloadUrl = if (downloadable) streamUrl else null,
                        canDownload = downloadable,
                        fileExtension = "mp3",
                        mimeType = "audio/mpeg",
                    )
                )
            }
            return out
        }
    }

    private fun searchItunes(query: String): List<MusicSearchResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$q&media=music&entity=song&limit=6"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MehbuberKormoshala/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("iTunes HTTP ${resp.code}")
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<MusicSearchResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val trackId = obj.optLong("trackId").takeIf { it > 0L } ?: continue
                val title = obj.optString("trackName").ifBlank { continue }
                val artist = obj.optString("artistName").ifBlank { "Unknown Artist" }
                val preview = obj.optString("previewUrl").takeIf { it.isNotBlank() } ?: continue
                val duration = (obj.optLong("trackTimeMillis") / 1000L).toInt().takeIf { it > 0 }
                out.add(
                    MusicSearchResult(
                        id = "itunes_$trackId",
                        title = title,
                        artist = artist,
                        album = obj.optString("collectionName").takeIf { it.isNotBlank() },
                        source = MusicSource.ITUNES,
                        durationSec = duration,
                        artworkUrl = obj.optString("artworkUrl100").takeIf { it.isNotBlank() },
                        streamUrl = preview,
                        downloadUrl = null,
                        canDownload = false,
                        isPreviewOnly = true,
                        fileExtension = "m4a",
                        mimeType = "audio/mp4",
                    )
                )
            }
            return out
        }
    }

    private fun searchWikimedia(query: String): List<MusicSearchResult> {
        val q = URLEncoder.encode("$query filetype:audio", "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$q&gsrlimit=6&prop=imageinfo&iiprop=url|size|mime&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MehbuberKormoshala/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Wikimedia HTTP ${resp.code}")
            val pages = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("query")
                ?.optJSONObject("pages") ?: return emptyList()
            val out = mutableListOf<MusicSearchResult>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val obj = pages.optJSONObject(keys.next()) ?: continue
                val pageId = obj.optLong("pageid").takeIf { it > 0L } ?: continue
                val info = obj.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val fileUrl = info.optString("url").takeIf { it.isNotBlank() } ?: continue
                val mime = info.optString("mime").ifBlank { "audio/ogg" }
                if (!mime.startsWith("audio/")) continue
                val title = obj.optString("title").removePrefix("File:").substringBeforeLast('.')
                val ext = fileUrl.substringAfterLast('.', "ogg").substringBefore('?').lowercase()
                out.add(
                    MusicSearchResult(
                        id = "commons_$pageId",
                        title = title,
                        artist = "Wikimedia Commons",
                        source = MusicSource.WIKIMEDIA,
                        sizeBytes = info.optLong("size").takeIf { it > 0L },
                        streamUrl = fileUrl,
                        downloadUrl = fileUrl,
                        canDownload = true,
                        fileExtension = ext,
                        mimeType = mime,
                    )
                )
            }
            return out
        }
    }
}
