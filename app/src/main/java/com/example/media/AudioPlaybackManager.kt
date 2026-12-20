package com.example.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.models.AudioTrack
import com.example.models.EqualizerPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class RepeatMode { OFF, ALL, ONE }

data class AudioPlaybackState(
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val bassBoostStrength: Short = 0,
    val selectedPresetIndex: Int = 0,
    val eqBandsMb: List<Short> = listOf(0, 0, 0, 0, 0),
    val eqAvailable: Boolean = false,
    val errorMessage: String? = null
) {
    val currentTrack: AudioTrack?
        get() = queue.getOrNull(currentIndex)
}

/**
 * Single centralized audio playback manager wrapping Media3 ExoPlayer,
 * AudioFocus, noisy headphone unplug detection, Equalizer, BassBoost, and Sleep Timer.
 */
class AudioPlaybackManager(private val context: Context) {

    val presets = listOf(
        EqualizerPreset("Flat", listOf(0, 0, 0, 0, 0)),
        EqualizerPreset("Bass Boost", listOf(500, 350, 0, -50, 100)),
        EqualizerPreset("Rock", listOf(350, 200, -100, 250, 400)),
        EqualizerPreset("Pop", listOf(-100, 200, 350, 200, -50)),
        EqualizerPreset("Jazz", listOf(200, 150, -50, 150, 300)),
        EqualizerPreset("Vocal", listOf(-200, 0, 350, 300, 100))
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }
    private var receiverRegistered = false

    private val player: ExoPlayer by lazy {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true // Automatic audio focus handling
            )
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) {
                            startProgressTicker()
                            registerNoisyReceiver()
                            AudioPlaybackService.startOrUpdate(context)
                        } else {
                            progressJob?.cancel()
                            if (_state.value.currentTrack != null) {
                                AudioPlaybackService.startOrUpdate(context)
                            }
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            attachAudioEffects(audioSessionId)
                            _state.update { it.copy(durationMs = duration.coerceAtLeast(0L)) }
                        } else if (playbackState == Player.STATE_ENDED) {
                            handleTrackEnded()
                        }
                    }
                })
            }
    }

    fun playTrack(track: AudioTrack, queue: List<AudioTrack> = listOf(track)) {
        val idx = queue.indexOfFirst { it.path == track.path }.takeIf { it >= 0 } ?: 0
        _state.update { it.copy(queue = queue, currentIndex = idx, errorMessage = null) }
        loadAndPlay(track)
    }

    private fun loadAndPlay(track: AudioTrack) {
        val file = File(track.path)
        if (!file.exists()) {
            _state.update { it.copy(errorMessage = "Audio file not found: ${track.title}") }
            return
        }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.prepare()
        player.play()
        _state.update { it.copy(positionMs = 0L, durationMs = track.durationMs) }
    }

    fun togglePlayPause() {
        if (_state.value.currentTrack == null) return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun pause() {
        if (player.isPlaying) player.pause()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val nextIdx = if (st.shuffleEnabled && st.queue.size > 1) {
            st.queue.indices.filter { it != st.currentIndex }.random()
        } else {
            (st.currentIndex + 1) % st.queue.size
        }
        _state.update { it.copy(currentIndex = nextIdx) }
        loadAndPlay(st.queue[nextIdx])
    }

    fun skipPrevious() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        if (player.currentPosition > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (st.currentIndex - 1 < 0) st.queue.lastIndex else st.currentIndex - 1
        _state.update { it.copy(currentIndex = prevIdx) }
        loadAndPlay(st.queue[prevIdx])
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeat() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        var remaining = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = remaining) }
        sleepTimerJob = scope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            pause()
        }
    }

    fun applyPreset(index: Int) {
        val preset = presets.getOrNull(index) ?: return
        _state.update { it.copy(selectedPresetIndex = index, eqBandsMb = preset.bandOffsetsMb) }
        runCatching {
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                val bandCount = eq.numberOfBands.toInt()
                for (b in 0 until bandCount) {
                    val raw = preset.bandOffsetsMb.getOrElse(b) { 0 }
                    eq.setBandLevel(b.toShort(), raw.coerceIn(range[0], range[1]))
                }
            }
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Short) {
        val updated = _state.value.eqBandsMb.toMutableList()
        while (updated.size <= bandIndex) updated.add(0)
        updated[bandIndex] = levelMb
        _state.update { it.copy(eqBandsMb = updated, selectedPresetIndex = -1) }
        runCatching {
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                eq.setBandLevel(bandIndex.toShort(), levelMb.coerceIn(range[0], range[1]))
            }
        }
    }

    fun setBassBoost(strength: Short) {
        val clamped = strength.coerceIn(0, 1000)
        _state.update { it.copy(bassBoostStrength = clamped) }
        runCatching { bassBoost?.setStrength(clamped) }
    }

    fun stopPlayback() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        player.stop()
        unregisterNoisyReceiver()
        _state.update { it.copy(isPlaying = false, positionMs = 0L, currentIndex = -1) }
        AudioPlaybackService.stop(context)
    }

    private fun handleTrackEnded() {
        val st = _state.value
        when (st.repeatMode) {
            RepeatMode.ONE -> {
                seekTo(0L)
                player.play()
            }
            RepeatMode.ALL -> skipNext()
            RepeatMode.OFF -> {
                if (st.currentIndex < st.queue.lastIndex) {
                    skipNext()
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
        }
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        runCatching {
            if (equalizer == null) {
                equalizer = Equalizer(0, sessionId).apply { enabled = true }
            }
            if (bassBoost == null) {
                bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            }
            _state.update { it.copy(eqAvailable = true) }
        }.onFailure {
            _state.update { it.copy(eqAvailable = false) }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (player.isPlaying) {
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(it.durationMs)
                    )
                }
                delay(250L)
            }
        }
    }

    private fun registerNoisyReceiver() {
        if (receiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                context,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
    }
}
