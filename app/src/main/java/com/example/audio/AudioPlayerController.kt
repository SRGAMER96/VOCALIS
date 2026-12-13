package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackState(
    val activeClipId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val filePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val isLooping: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
)

class AudioPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun loadAndPlay(
        clipId: String,
        title: String,
        subtitle: String,
        filePath: String,
        waveformPeaks: List<Float>,
        autoPlay: Boolean = true
    ) {
        val file = File(filePath)
        if (!file.exists()) return

        if (_state.value.activeClipId == clipId && mediaPlayer != null) {
            if (autoPlay) togglePlayPause()
            return
        }

        releasePlayer()

        val player = try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(filePath)
                prepare()
                isLooping = _state.value.isLooping
                val vol = _state.value.volume
                setVolume(vol, vol)
                runCatching {
                    playbackParams = PlaybackParams().setSpeed(_state.value.speed)
                }

                setOnCompletionListener { mp ->
                    if (!mp.isLooping) {
                        stopTicker()
                        _state.update {
                            it.copy(isPlaying = false, positionMs = it.durationMs)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            return
        }

        mediaPlayer = player
        val duration = player.duration.toLong().coerceAtLeast(0L)
        _state.update {
            it.copy(
                activeClipId = clipId,
                title = title,
                subtitle = subtitle,
                filePath = filePath,
                isPlaying = autoPlay,
                positionMs = 0L,
                durationMs = duration,
                waveformPeaks = if (waveformPeaks.isNotEmpty()) waveformPeaks else List(48) { 0.35f }
            )
        }

        if (autoPlay) {
            runCatching { player.start() }
            startTicker()
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            stopTicker()
            _state.update { it.copy(isPlaying = false, positionMs = player.currentPosition.toLong()) }
        } else {
            if (player.currentPosition >= player.duration - 40 && !player.isLooping) {
                player.seekTo(0)
            }
            runCatching {
                player.playbackParams = PlaybackParams().setSpeed(_state.value.speed)
            }
            runCatching { player.start() }
            startTicker()
            _state.update { it.copy(isPlaying = true) }
        }
    }

    fun pause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            stopTicker()
            _state.update { it.copy(isPlaying = false, positionMs = player.currentPosition.toLong()) }
        }
    }

    fun seekToFraction(fraction: Float) {
        val duration = _state.value.durationMs
        if (duration <= 0L) return
        seekToMs((duration * fraction.coerceIn(0f, 1f)).toLong())
    }

    fun seekToMs(targetMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = targetMs.coerceIn(0L, _state.value.durationMs)
        player.seekTo(clamped.toInt())
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipByMs(deltaMs: Long) {
        val player = mediaPlayer ?: return
        seekToMs(player.currentPosition.toLong() + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        _state.update { it.copy(speed = clamped) }
        mediaPlayer?.let { player ->
            try {
                val wasPlaying = player.isPlaying
                player.playbackParams = PlaybackParams().setSpeed(clamped)
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        mediaPlayer?.setVolume(clamped, clamped)
    }

    fun toggleLoop() {
        val nextLoop = !_state.value.isLooping
        _state.update { it.copy(isLooping = nextLoop) }
        mediaPlayer?.isLooping = nextLoop
    }

    fun stopAndClear() {
        releasePlayer()
        _state.value = PlaybackState(
            speed = _state.value.speed,
            volume = _state.value.volume,
            isLooping = _state.value.isLooping
        )
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.toLong(),
                            durationMs = player.duration.toLong().coerceAtLeast(it.durationMs)
                        )
                    }
                }
                delay(50L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun releasePlayer() {
        stopTicker()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }
}
