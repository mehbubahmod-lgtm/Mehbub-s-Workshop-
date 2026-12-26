package com.example.data.music

import com.yushosei.newpipe.extractor.MediaFormat
import com.yushosei.newpipe.extractor.NewPipe
import com.yushosei.newpipe.extractor.ServiceList
import com.yushosei.newpipe.extractor.search.SearchInfo
import com.yushosei.newpipe.extractor.stream.AudioStream
import com.yushosei.newpipe.extractor.stream.DeliveryMethod
import com.yushosei.newpipe.extractor.stream.StreamInfo
import com.yushosei.newpipe.extractor.stream.StreamInfoItem
import com.yushosei.newpipe.util.DefaultDownloaderImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class YouTubeAudioCandidate(
    val streamUrl: String,
    val extension: String,
    val mimeType: String,
    val bitrateBps: Int,
    val headers: Map<String, String> = emptyMap(),
    val clientName: String = "unknown",
    val isMuxedVideo: Boolean = false,
    val contentLengthBytes: Long = -1L,
)

data class ResolvedYouTubeAudio(
    val videoId: String,
    val title: String,
    val candidates: List<YouTubeAudioCandidate>,
)

class YouTubeAudioExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val initMutex = Mutex()
    @Volatile
    private var newPipeInitialized = false

    @Volatile
    private var cachedVisitorData: String? = null
    @Volatile
    private var visitorDataFetchedAtMs: Long = 0L

    suspend fun resolveAudio(rawInput: String): ResolvedYouTubeAudio = withContext(Dispatchers.IO) {
        val extractedUrl = extractFirstUrl(rawInput)
        val videoId = extractYouTubeVideoId(extractedUrl)
            ?: throw IllegalArgumentException("সঠিক YouTube লিংক পাওয়া যায়নি")
        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"

        var title: String? = null
        val candidates = mutableListOf<YouTubeAudioCandidate>()

        // Strategy 1: Modern InnerTube clients with fresh visitorData (VISIONOS, ANDROID_VR, ANDROID)
        val primaryInnerTube = resolveViaInnerTube(videoId, primaryBatch = true)
        if (title.isNullOrBlank()) title = primaryInnerTube.first
        candidates += primaryInnerTube.second

        // Strategy 2: NewPipeExtractor-KMP (signature & n-param deciphering)
        if (candidates.none { !it.isMuxedVideo }) {
            runCatching {
                ensureNewPipeInitialized()
                val info = StreamInfo.getInfo(ServiceList.YouTube, canonicalUrl)
                if (title.isNullOrBlank()) {
                    title = info.name.trim().takeIf { it.isNotBlank() }
                }
                candidates += mapNewPipeAudioStreams(info.audioStreams)
            }
        }

        // Strategy 3: Secondary InnerTube clients (TV_EMBEDDED, IOS, MWEB) if we still lack audio-only links
        if (candidates.none { !it.isMuxedVideo }) {
            val secondaryInnerTube = resolveViaInnerTube(videoId, primaryBatch = false)
            if (title.isNullOrBlank()) title = secondaryInnerTube.first
            candidates += secondaryInnerTube.second
        }

        if (title.isNullOrBlank()) {
            title = fetchOEmbedTitle(canonicalUrl)
        }

        val cleanTitle = sanitizeFileName(title ?: "YouTube Audio $videoId")
        val deduped = rankAndDedupe(candidates)
        if (deduped.isEmpty()) {
            throw IllegalStateException("YouTube থেকে অডিও স্ট্রিম পাওয়া যায়নি — অনুগ্রহ করে অন্য লিংক বা পরে আবার চেষ্টা করুন")
        }

        ResolvedYouTubeAudio(
            videoId = videoId,
            title = cleanTitle,
            candidates = deduped,
        )
    }

    suspend fun resolveFallbackCandidates(videoId: String): List<YouTubeAudioCandidate> = withContext(Dispatchers.IO) {
        val all = mutableListOf<YouTubeAudioCandidate>()
        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"

        runCatching { all += resolveViaInnerTube(videoId, primaryBatch = false).second }
        runCatching {
            ensureNewPipeInitialized()
            val info = StreamInfo.getInfo(ServiceList.YouTube, canonicalUrl)
            all += mapNewPipeAudioStreams(info.audioStreams)
        }
        // Retry primary clients once with a refreshed visitorData token if needed.
        runCatching {
            cachedVisitorData = null
            all += resolveViaInnerTube(videoId, primaryBatch = true).second
        }

        rankAndDedupe(all)
    }

    suspend fun searchTracks(query: String, limit: Int = 12): List<MusicSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        // Strategy 1: NewPipeExtractor-KMP search
        val viaNewPipe = runCatching {
            ensureNewPipeInitialized()
            val qh = ServiceList.YouTube.searchQHFactory.fromQuery(trimmed)
            val info = SearchInfo.getInfo(ServiceList.YouTube, qh)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item ->
                    val videoId = extractYouTubeVideoId(item.url) ?: return@mapNotNull null
                    val title = item.name?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val artist = item.uploaderName?.trim()?.takeIf { it.isNotBlank() } ?: "YouTube"
                    val durationSec = item.duration.takeIf { it > 0L }?.toInt()
                    val thumb = item.thumbnails.firstOrNull()?.url?.takeIf { it.startsWith("http") }
                    val watchUrl = "https://www.youtube.com/watch?v=$videoId"
                    MusicSearchResult(
                        id = "yt_$videoId",
                        title = title,
                        artist = artist,
                        source = MusicSource.YOUTUBE,
                        durationSec = durationSec,
                        artworkUrl = thumb,
                        streamUrl = null,
                        downloadUrl = watchUrl,
                        canDownload = true,
                        fileExtension = "mp3",
                        mimeType = "audio/mpeg",
                        remoteIdentifier = videoId,
                        isPreviewOnly = false,
                    )
                }
                .distinctBy { it.id }
                .take(limit)
        }.getOrDefault(emptyList())

        if (viaNewPipe.isNotEmpty()) return@withContext viaNewPipe

        // Strategy 2: Direct YouTube InnerTube search fallback
        searchViaInnerTube(trimmed, limit)
    }

    private fun searchViaInnerTube(query: String, limit: Int): List<MusicSearchResult> {
        return runCatching {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject().apply {
                            put("clientName", "WEB")
                            put("clientVersion", "2.20250214.01.00")
                            put("hl", "en")
                            put("gl", "US")
                        }
                    )
                )
                put("query", query)
                put("params", "EgIQAQ==") // Videos only
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .header("Content-Type", "application/json")
                .header("User-Agent", DEFAULT_BROWSER_UA)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val root = JSONObject(body)
                val out = mutableListOf<MusicSearchResult>()
                collectVideoRenderers(root, out, limit)
                out.distinctBy { it.id }.take(limit)
            }
        }.getOrDefault(emptyList())
    }

    private fun collectVideoRenderers(node: Any?, out: MutableList<MusicSearchResult>, limit: Int) {
        if (out.size >= limit || node == null) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("videoRenderer")
                if (renderer != null) {
                    val videoId = renderer.optString("videoId").takeIf { VIDEO_ID_REGEX.matches(it) }
                    val title = readRunsOrSimpleText(renderer.optJSONObject("title"))
                    if (videoId != null && !title.isNullOrBlank()) {
                        val artist = readRunsOrSimpleText(renderer.optJSONObject("ownerText"))
                            ?: readRunsOrSimpleText(renderer.optJSONObject("longBylineText"))
                            ?: "YouTube"
                        val durationSec = parseDurationText(readRunsOrSimpleText(renderer.optJSONObject("lengthText")))
                        val thumbArr = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val thumb = thumbArr?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
                        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
                        out.add(
                            MusicSearchResult(
                                id = "yt_$videoId",
                                title = title,
                                artist = artist,
                                source = MusicSource.YOUTUBE,
                                durationSec = durationSec,
                                artworkUrl = thumb,
                                streamUrl = null,
                                downloadUrl = watchUrl,
                                canDownload = true,
                                fileExtension = "mp3",
                                mimeType = "audio/mpeg",
                                remoteIdentifier = videoId,
                                isPreviewOnly = false,
                            )
                        )
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    collectVideoRenderers(node.opt(keys.next()), out, limit)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= limit) break
                    collectVideoRenderers(node.opt(i), out, limit)
                }
            }
        }
    }

    private fun readRunsOrSimpleText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun parseDurationText(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val parts = text.trim().split(':').mapNotNull { it.toIntOrNull() }
        if (parts.isEmpty()) return null
        var total = 0
        for (p in parts) {
            total = total * 60 + p
        }
        return total.takeIf { it > 0 }
    }

    private suspend fun ensureNewPipeInitialized() {
        if (newPipeInitialized) return
        initMutex.withLock {
            if (!newPipeInitialized) {
                val downloader = DefaultDownloaderImpl.initDefault()
                NewPipe.init(downloader)
                newPipeInitialized = true
            }
        }
    }

    private fun mapNewPipeAudioStreams(streams: List<AudioStream>): List<YouTubeAudioCandidate> {
        return streams.mapNotNull { stream ->
            val streamUrl = stream.content.takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            } ?: return@mapNotNull null

            val isProgressive = stream.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
            if (!isProgressive) return@mapNotNull null

            val (ext, mime) = when (stream.format) {
                MediaFormat.M4A, MediaFormat.MPEG_4 -> "m4a" to "audio/mp4"
                MediaFormat.MP3 -> "mp3" to "audio/mpeg"
                MediaFormat.OPUS -> "opus" to "audio/opus"
                MediaFormat.OGG -> "ogg" to "audio/ogg"
                MediaFormat.WEBMA, MediaFormat.WEBMA_OPUS, MediaFormat.WEBM -> "webm" to "audio/webm"
                else -> "m4a" to "audio/mp4"
            }
            val bitrate = stream.averageBitrate.takeIf { it > 0 } ?: stream.bitrate.coerceAtLeast(0)
            // Keep headers minimal/empty so NewPipe's extracted client URL doesn't clash with a mismatched browser UA.
            YouTubeAudioCandidate(
                streamUrl = streamUrl,
                extension = ext,
                mimeType = mime,
                bitrateBps = bitrate,
                headers = emptyMap(),
                clientName = "NEWPIPE",
                isMuxedVideo = false,
                contentLengthBytes = extractContentLengthFromUrl(streamUrl),
            )
        }
    }

    private fun resolveViaInnerTube(
        videoId: String,
        primaryBatch: Boolean,
    ): Pair<String?, List<YouTubeAudioCandidate>> {
        var foundTitle: String? = null
        val collected = mutableListOf<YouTubeAudioCandidate>()
        val visitorData = fetchVisitorData()

        val clients = if (primaryBatch) {
            listOf(
                InnerTubeClientSpec(
                    clientName = "VISIONOS",
                    clientVersion = "1.02",
                    clientIdHeader = "101",
                    userAgent = VISIONOS_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "VISIONOS")
                        put("clientVersion", "1.02")
                        put("deviceMake", "Apple")
                        put("deviceModel", "RealityDevice17,1")
                        put("osName", "visionOS")
                        put("osVersion", "26.5.23O471")
                        put("hl", "en")
                        put("gl", "US")
                    },
                    streamHeaders = mapOf(
                        "User-Agent" to VISIONOS_UA,
                        "Accept" to "*/*",
                    ),
                ),
                InnerTubeClientSpec(
                    clientName = "ANDROID_VR",
                    clientVersion = "1.62.27",
                    clientIdHeader = "28",
                    userAgent = ANDROID_VR_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "ANDROID_VR")
                        put("clientVersion", "1.62.27")
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                        put("hl", "en")
                        put("gl", "US")
                    },
                    streamHeaders = mapOf(
                        "User-Agent" to ANDROID_VR_UA,
                        "Accept" to "*/*",
                    ),
                ),
                InnerTubeClientSpec(
                    clientName = "ANDROID",
                    clientVersion = "20.10.38",
                    clientIdHeader = "3",
                    userAgent = ANDROID_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "ANDROID")
                        put("clientVersion", "20.10.38")
                        put("deviceMake", "Google")
                        put("deviceModel", "Pixel 9")
                        put("osName", "Android")
                        put("osVersion", "15")
                        put("androidSdkVersion", 35)
                        put("hl", "en")
                        put("gl", "US")
                    },
                    streamHeaders = mapOf(
                        "User-Agent" to ANDROID_UA,
                        "Accept" to "*/*",
                    ),
                ),
            )
        } else {
            listOf(
                InnerTubeClientSpec(
                    clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                    clientVersion = "2.0",
                    clientIdHeader = "85",
                    userAgent = DESKTOP_BROWSER_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "TVHTML5_SIMPLY_EMBEDDED_PLAYER")
                        put("clientVersion", "2.0")
                        put("hl", "en")
                        put("gl", "US")
                    },
                    thirdPartyEmbedUrl = "https://www.youtube.com/",
                    streamHeaders = mapOf(
                        "User-Agent" to DESKTOP_BROWSER_UA,
                        "Origin" to "https://www.youtube.com",
                        "Referer" to "https://www.youtube.com/",
                    ),
                ),
                InnerTubeClientSpec(
                    clientName = "IOS",
                    clientVersion = "20.10.4",
                    clientIdHeader = "5",
                    userAgent = IOS_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "IOS")
                        put("clientVersion", "20.10.4")
                        put("deviceMake", "Apple")
                        put("deviceModel", "iPhone16,2")
                        put("osName", "iPhone")
                        put("osVersion", "18.3.0.22D63")
                        put("hl", "en")
                        put("gl", "US")
                    },
                    streamHeaders = mapOf(
                        "User-Agent" to IOS_UA,
                        "Accept" to "*/*",
                    ),
                ),
                InnerTubeClientSpec(
                    clientName = "MWEB",
                    clientVersion = "2.20250214.01.00",
                    clientIdHeader = "2",
                    userAgent = DEFAULT_BROWSER_UA,
                    payloadClient = JSONObject().apply {
                        put("clientName", "MWEB")
                        put("clientVersion", "2.20250214.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    },
                    streamHeaders = mapOf(
                        "User-Agent" to DEFAULT_BROWSER_UA,
                        "Origin" to "https://m.youtube.com",
                        "Referer" to "https://m.youtube.com/",
                    ),
                ),
            )
        }

        // Collect candidates across ALL clients in this batch so if one client's googlevideo URL returns 403,
        // the downloader automatically falls through to a different client's URL.
        for (spec in clients) {
            runCatching {
                val clientObj = JSONObject(spec.payloadClient.toString())
                if (!visitorData.isNullOrBlank()) {
                    clientObj.put("visitorData", visitorData)
                }
                val contextObj = JSONObject().put("client", clientObj)
                if (!spec.thirdPartyEmbedUrl.isNullOrBlank()) {
                    contextObj.put(
                        "thirdParty",
                        JSONObject().put("embedUrl", spec.thirdPartyEmbedUrl)
                    )
                }

                val payload = JSONObject().apply {
                    put("context", contextObj)
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }.toString()

                val reqBuilder = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .header("Content-Type", "application/json")
                    .header("User-Agent", spec.userAgent)
                    .header("X-YouTube-Client-Name", spec.clientIdHeader)
                    .header("X-YouTube-Client-Version", spec.clientVersion)
                    .header("Origin", "https://www.youtube.com")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

                if (!visitorData.isNullOrBlank()) {
                    reqBuilder.header("X-Goog-Visitor-Id", visitorData)
                }

                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val root = JSONObject(body)
                    if (foundTitle.isNullOrBlank()) {
                        foundTitle = root.optJSONObject("videoDetails")
                            ?.optString("title")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                    }
                    val streamingData = root.optJSONObject("streamingData") ?: return@use

                    // 1) Adaptive audio-only formats
                    val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
                    for (i in 0 until adaptive.length()) {
                        val fmt = adaptive.optJSONObject(i) ?: continue
                        val streamUrl = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                        val mimeRaw = fmt.optString("mimeType").substringBefore(';').trim().lowercase(Locale.ROOT)
                        if (!mimeRaw.startsWith("audio/")) continue
                        val ext = when {
                            mimeRaw.contains("mpeg") || mimeRaw.contains("mp3") -> "mp3"
                            mimeRaw.contains("mp4") || mimeRaw.contains("m4a") -> "m4a"
                            mimeRaw.contains("opus") -> "opus"
                            mimeRaw.contains("webm") -> "webm"
                            mimeRaw.contains("ogg") -> "ogg"
                            else -> "m4a"
                        }
                        val bitrate = fmt.optInt("averageBitrate", fmt.optInt("bitrate", 0))
                        val contentLength = fmt.optString("contentLength").toLongOrNull()
                            ?.takeIf { it > 0L }
                            ?: extractContentLengthFromUrl(streamUrl)

                        collected.add(
                            YouTubeAudioCandidate(
                                streamUrl = streamUrl,
                                extension = ext,
                                mimeType = mimeRaw,
                                bitrateBps = bitrate,
                                headers = spec.streamHeaders,
                                clientName = spec.clientName,
                                isMuxedVideo = false,
                                contentLengthBytes = contentLength,
                            )
                        )
                    }

                    // 2) Progressive muxed formats (fallback: e.g. MP4 360p itag 18 → extracted & converted to MP3)
                    val formats = streamingData.optJSONArray("formats") ?: JSONArray()
                    for (i in 0 until formats.length()) {
                        val fmt = formats.optJSONObject(i) ?: continue
                        val streamUrl = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                        val mimeRaw = fmt.optString("mimeType").substringBefore(';').trim().lowercase(Locale.ROOT)
                        if (!mimeRaw.startsWith("video/")) continue
                        val ext = if (mimeRaw.contains("webm")) "webm" else "mp4"
                        val bitrate = fmt.optInt("averageBitrate", fmt.optInt("bitrate", 0))
                        val contentLength = fmt.optString("contentLength").toLongOrNull()
                            ?.takeIf { it > 0L }
                            ?: extractContentLengthFromUrl(streamUrl)

                        collected.add(
                            YouTubeAudioCandidate(
                                streamUrl = streamUrl,
                                extension = ext,
                                mimeType = mimeRaw,
                                bitrateBps = bitrate,
                                headers = spec.streamHeaders,
                                clientName = spec.clientName,
                                isMuxedVideo = true,
                                contentLengthBytes = contentLength,
                            )
                        )
                    }
                }
            }
        }

        return foundTitle to collected
    }

    private fun fetchVisitorData(): String? {
        val now = System.currentTimeMillis()
        val cached = cachedVisitorData
        if (!cached.isNullOrBlank() && (now - visitorDataFetchedAtMs) < VISITOR_TTL_MS) {
            return cached
        }

        // Endpoint 1: InnerTube visitor_id
        val fromApi = runCatching {
            val payload = JSONObject().put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20250214.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    }
                )
            ).toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                .header("Content-Type", "application/json")
                .header("User-Agent", DESKTOP_BROWSER_UA)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optJSONObject("responseContext")
                    ?.optString("visitorData")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()

        if (!fromApi.isNullOrBlank()) {
            cachedVisitorData = fromApi
            visitorDataFetchedAtMs = now
            return fromApi
        }

        // Endpoint 2: sw.js_data
        val fromSw = runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/sw.js_data")
                .header("User-Agent", DESKTOP_BROWSER_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty().removePrefix(")]}'").trim()
                if (raw.isBlank()) return@use null
                val match = VISITOR_DATA_REGEX.find(raw)
                match?.groupValues?.getOrNull(1)?.takeIf { it.length >= 16 }
            }
        }.getOrNull()

        if (!fromSw.isNullOrBlank()) {
            cachedVisitorData = fromSw
            visitorDataFetchedAtMs = now
            return fromSw
        }

        return cached
    }

    private fun rankAndDedupe(candidates: List<YouTubeAudioCandidate>): List<YouTubeAudioCandidate> {
        return candidates
            .distinctBy { it.streamUrl }
            .sortedWith(
                compareBy<YouTubeAudioCandidate>(
                    // Audio-only streams first, muxed video fallback last (still converts cleanly to MP3)
                    { if (it.isMuxedVideo) 1 else 0 },
                    // Prefer clients least prone to 403 / PO-token gating
                    { clientPriority(it.clientName) },
                    // Prefer M4A/MP3 (universally hardware-decoded by Android MediaCodec) over Opus/WebM
                    { formatPriority(it.extension, it.isMuxedVideo) },
                ).thenBy {
                    // For muxed video fallbacks, prefer smaller file size (lowest bitrate) so MP3 conversion is fast
                    if (it.isMuxedVideo) it.bitrateBps else -it.bitrateBps
                }
            )
    }

    private fun clientPriority(clientName: String): Int = when (clientName) {
        "VISIONOS" -> 0
        "ANDROID_VR" -> 1
        "ANDROID" -> 2
        "NEWPIPE" -> 3
        "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> 4
        "IOS" -> 5
        "MWEB" -> 6
        else -> 7
    }

    private fun formatPriority(ext: String, isMuxedVideo: Boolean): Int {
        if (isMuxedVideo) return if (ext == "mp4") 0 else 1
        return when (ext.lowercase(Locale.ROOT)) {
            "mp3" -> 0
            "m4a" -> 1
            "ogg" -> 2
            "opus" -> 3
            "webm" -> 4
            else -> 5
        }
    }

    private fun fetchOEmbedTitle(canonicalUrl: String): String? {
        return runCatching {
            val encoded = URLEncoder.encode(canonicalUrl, "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .header("User-Agent", DEFAULT_BROWSER_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optString("title").trim().takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private data class InnerTubeClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientIdHeader: String,
        val userAgent: String,
        val payloadClient: JSONObject,
        val streamHeaders: Map<String, String> = emptyMap(),
        val thirdPartyEmbedUrl: String? = null,
    )

    companion object {
        private const val VISITOR_TTL_MS = 20 * 60 * 1000L

        const val DEFAULT_BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
        const val DESKTOP_BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
        private const val VISIONOS_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
        private const val ANDROID_VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        private const val ANDROID_UA =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip"
        private const val IOS_UA =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_0 like Mac OS X;)"

        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val URL_EXTRACT_REGEX = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
        private val CLEN_REGEX = Regex("[?&]clen=(\\d+)")
        private val VISITOR_DATA_REGEX = Regex("\"(Cg[A-Za-z0-9_%\\-]{18,})\"")

        fun extractContentLengthFromUrl(url: String): Long {
            return CLEN_REGEX.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
        }

        fun extractFirstUrl(rawInput: String): String {
            val trimmed = rawInput.trim()
            val match = URL_EXTRACT_REGEX.find(trimmed)?.value ?: trimmed
            return match.trimEnd('.', ',', ';', ')', ']', '>', '"', '\'')
        }

        fun isYouTubeUrl(rawInput: String): Boolean {
            return extractYouTubeVideoId(rawInput) != null
        }

        fun extractYouTubeVideoId(rawInput: String): String? {
            val urlStr = extractFirstUrl(rawInput)
            if (urlStr.isBlank()) return null
            val uri = runCatching { URI(urlStr) }.getOrNull() ?: return null
            val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null

            val pathSegments = uri.path.orEmpty()
                .split('/')
                .filter { it.isNotBlank() }

            if (host == "youtu.be") {
                val id = pathSegments.firstOrNull()?.substringBefore('?')
                return id?.takeIf { VIDEO_ID_REGEX.matches(it) }
            }

            val isYouTubeHost = host == "youtube.com" ||
                host == "m.youtube.com" ||
                host == "music.youtube.com" ||
                host == "youtube-nocookie.com" ||
                host.endsWith(".youtube.com")
            if (!isYouTubeHost) return null

            val queryParams = parseQueryParams(uri.rawQuery.orEmpty())
            val vParam = queryParams["v"]
            if (vParam != null && VIDEO_ID_REGEX.matches(vParam)) {
                return vParam
            }

            if (pathSegments.size >= 2 && pathSegments[0].lowercase(Locale.ROOT) in setOf("shorts", "embed", "live", "v")) {
                val id = pathSegments[1]
                if (VIDEO_ID_REGEX.matches(id)) return id
            }

            return null
        }

        private fun parseQueryParams(rawQuery: String): Map<String, String> {
            if (rawQuery.isBlank()) return emptyMap()
            return rawQuery.split('&')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val key = runCatching { URLDecoder.decode(part.substring(0, idx), "UTF-8") }.getOrNull() ?: return@mapNotNull null
                    val value = runCatching { URLDecoder.decode(part.substring(idx + 1), "UTF-8") }.getOrNull().orEmpty()
                    key to value
                }
                .toMap()
        }

        fun sanitizeFileName(raw: String): String {
            return raw
                .replace(Regex("[\\\\/:*?\"<>|]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(80)
                .ifBlank { "youtube_audio" }
        }
    }
}
