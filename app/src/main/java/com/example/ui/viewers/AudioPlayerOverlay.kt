package com.example.ui.viewers

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.database.PlaylistEntity
import com.example.media.AudioPlaybackManager
import com.example.media.AudioPlaybackState
import com.example.media.RepeatMode
import com.example.models.AudioTrack
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.theme.LocalGlassPalette
import com.example.utils.FileUtils
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioPlayerOverlay(
    initialPath: String?,
    initialTitle: String?,
    audioManager: AudioPlaybackManager,
    state: AudioPlaybackState,
    playlists: List<PlaylistEntity>,
    onAddToPlaylist: (playlistId: Long, filePath: String, title: String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val palette = LocalGlassPalette.current
    var showEq by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialPath) {
        if (!initialPath.isNullOrBlank() && state.currentTrack?.path != initialPath) {
            audioManager.playTrack(
                AudioTrack(
                    id = initialPath,
                    title = initialTitle ?: initialPath.substringAfterLast('/'),
                    artist = "Local Audio · NexFileO",
                    path = initialPath
                )
            )
        }
    }

    val phaseTransition = rememberInfiniteTransition(label = "visualizer")
    val phase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "viz_phase"
    )

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("audio_player_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    Text("NexFileO Audio", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                }
                IconButton(onClick = { showPlaylistDialog = true }) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = palette.textPrimary)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Glowing album art
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .border(1.5.dp, palette.glassBorder, RoundedCornerShape(32.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_album_placeholder),
                    contentDescription = "Album artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(18.dp))

            // Reactive Audio Visualizer bars
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                cornerRadius = 18.dp
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val bars = 28
                    val gap = 4.dp.toPx()
                    val barWidth = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(3f)
                    val bassFactor = 1f + (state.bassBoostStrength / 1000f) * 0.45f
                    for (i in 0 until bars) {
                        val amp = if (state.isPlaying) {
                            val wave = abs(sin(phase + i * 0.42f)) * 0.7f + abs(sin(phase * 1.7f - i * 0.25f)) * 0.3f
                            val lowBoost = if (i < 6) bassFactor else 1f
                            (wave * lowBoost).coerceIn(0.15f, 1f)
                        } else {
                            0.14f
                        }
                        val barH = size.height * amp
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(palette.accentTertiary, palette.accent, palette.accentSecondary)),
                            topLeft = Offset(i * (barWidth + gap), (size.height - barH) / 2f),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = state.currentTrack?.title ?: initialTitle ?: "No track loaded",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.currentTrack?.artist ?: "Select an audio file to play",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            if (state.sleepTimerRemainingSec > 0) {
                Spacer(Modifier.height(6.dp))
                PillTag(
                    label = "Sleep in ${state.sleepTimerRemainingSec / 60}:${(state.sleepTimerRemainingSec % 60).toString().padStart(2, '0')}",
                    tint = palette.accentTertiary
                )
            }

            Spacer(Modifier.height(16.dp))

            // Seek slider
            val duration = state.durationMs.coerceAtLeast(1L)
            Slider(
                value = state.positionMs.coerceIn(0L, duration).toFloat(),
                onValueChange = { audioManager.seekTo(it.toLong()) },
                valueRange = 0f..duration.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(FileUtils.formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text(FileUtils.formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }

            Spacer(Modifier.height(12.dp))

            // Playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { audioManager.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) palette.accent else palette.textSecondary
                    )
                }
                IconButton(onClick = { audioManager.skipPrevious() }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(32.dp))
                }
                Surface(
                    onClick = { audioManager.togglePlayPause() },
                    shape = CircleShape,
                    color = palette.accent,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("audio_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(onClick = { audioManager.skipNext() }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { audioManager.cycleRepeat() }) {
                    Icon(
                        if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode != RepeatMode.OFF) palette.accent else palette.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Speed, Sleep Timer, EQ chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                FilterChip(
                    selected = showEq,
                    onClick = { showEq = !showEq },
                    label = { Text("EQ & Bass") },
                    leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = state.sleepTimerRemainingSec > 0,
                    onClick = { showSleepDialog = true },
                    label = { Text("Sleep") },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = state.playbackSpeed != 1.0f,
                    onClick = {
                        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        val next = speeds[(speeds.indexOf(state.playbackSpeed) + 1) % speeds.size]
                        audioManager.setPlaybackSpeed(next)
                    },
                    label = { Text("${state.playbackSpeed}x") }
                )
            }

            if (showEq) {
                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, strong = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Equalizer & Bass Boost", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            if (state.eqAvailable) "Hardware AudioFX active" else "Software preview (attaches on audio ready)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        // Presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            audioManager.presets.take(4).forEachIndexed { idx, preset ->
                                FilterChip(
                                    selected = state.selectedPresetIndex == idx,
                                    onClick = { audioManager.applyPreset(idx) },
                                    label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Bass Boost: ${(state.bassBoostStrength / 10)}%", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        Slider(
                            value = state.bassBoostStrength.toFloat(),
                            onValueChange = { audioManager.setBassBoost(it.toInt().toShort()) },
                            valueRange = 0f..1000f
                        )
                        HorizontalDivider(color = palette.glassBorder.copy(alpha = 0.3f))
                        Spacer(Modifier.height(6.dp))
                        val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                        bandLabels.forEachIndexed { idx, label ->
                            val currentVal = state.eqBandsMb.getOrElse(idx) { 0 }.toFloat()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, modifier = Modifier.width(50.dp))
                                Slider(
                                    value = currentVal,
                                    onValueChange = { audioManager.setBandLevel(idx, it.toInt().toShort()) },
                                    valueRange = -1000f..1000f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 5 to "5 minutes", 15 to "15 minutes", 30 to "30 minutes", 60 to "60 minutes").forEach { (mins, label) ->
                        Surface(
                            onClick = {
                                audioManager.setSleepTimerMinutes(mins)
                                showSleepDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.glassCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(label, modifier = Modifier.padding(14.dp), color = palette.textPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } }
        )
    }

    if (showPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = { Text("Add to Playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist inside the Audio tab first.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { pl ->
                            Surface(
                                onClick = {
                                    val t = state.currentTrack
                                    if (t != null) onAddToPlaylist(pl.id, t.path, t.title)
                                    showPlaylistDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.glassCard,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(pl.name, modifier = Modifier.padding(14.dp), color = palette.textPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text("Done") } }
        )
    }
}
