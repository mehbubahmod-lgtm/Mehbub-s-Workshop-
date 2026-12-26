package com.example.data.music

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StreamingAudioController(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(StreamingPlayerState())
    val state: StateFlow<StreamingPlayerState> = _state.asStateFlow()

    fun showPreparing(track: MusicSearchResult) {
        releasePlayerOnly()
        _state.value = StreamingPlayerState(track = track, isPreparing = true)
    }

    fun showError(track: MusicSearchResult, message: String) {
        releasePlayerOnly()
        _state.value = StreamingPlayerState(track = track, isPreparing = false, error = message)
    }

    fun playSource(
        track: MusicSearchResult,
        source: String,
        headers: Map<String, String> = emptyMap(),
    ) {
        releasePlayerOnly()
        _state.value = StreamingPlayerState(track = track, isPreparing = true)
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { mp ->
                mp.start()
                _state.value = StreamingPlayerState(
                    track = track,
                    isPreparing = false,
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = mp.duration.coerceAtLeast(0).toLong(),
                )
                startTicker()
            }
            setOnCompletionListener {
                stopTicker()
                _state.value = _state.value.copy(isPlaying = false, positionMs = _state.value.durationMs)
            }
            setOnErrorListener { _, _, _ ->
                stopTicker()
                _state.value = _state.value.copy(
                    isPreparing = false,
                    isPlaying = false,
                    error = "স্ট্রিমিং প্লেব্যাক শুরু করা যায়নি",
                )
                true
            }
        }
        mediaPlayer = player
        runCatching {
            if (headers.isNotEmpty() && (source.startsWith("http://") || source.startsWith("https://"))) {
                player.setDataSource(context, Uri.parse(source), headers)
            } else {
                player.setDataSource(source)
            }
            player.prepareAsync()
        }.onFailure {
            showError(track, "অডিও সোর্স লোড করা যায়নি")
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                player.pause()
                stopTicker()
                _state.value = _state.value.copy(isPlaying = false)
            } else {
                player.start()
                _state.value = _state.value.copy(isPlaying = true)
                startTicker()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching {
            player.seekTo(clamped.toInt())
            _state.value = _state.value.copy(positionMs = clamped)
        }
    }

    fun stop() {
        releasePlayerOnly()
        _state.value = StreamingPlayerState()
    }

    fun release() {
        releasePlayerOnly()
    }

    private fun releasePlayerOnly() {
        stopTicker()
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.reset()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && runCatching { player.isPlaying }.getOrDefault(false)) {
                    val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                    val dur = runCatching { player.duration.toLong() }.getOrDefault(_state.value.durationMs)
                    _state.value = _state.value.copy(
                        positionMs = pos.coerceAtLeast(0L),
                        durationMs = dur.coerceAtLeast(0L),
                    )
                }
                delay(400L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}
