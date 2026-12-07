package com.deardecoder.decoderstream.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deardecoder.decoderstream.model.ResolutionPreset
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.StreamOrientation
import com.deardecoder.decoderstream.model.StreamRuntimeState
import com.deardecoder.decoderstream.model.StreamSourceType
import com.deardecoder.decoderstream.model.StreamStatus
import com.deardecoder.decoderstream.model.VideoItem
import com.deardecoder.decoderstream.model.VideoPlaylist
import com.deardecoder.decoderstream.ui.FormatUtils
import com.deardecoder.decoderstream.ui.theme.AmoledColors
import kotlin.math.roundToInt

@Composable
fun StreamsScreen(
    streams: List<StreamConfig>,
    runtimeStates: Map<String, StreamRuntimeState>,
    resolveSourceLabel: (StreamConfig) -> String,
    getMaskedKey: (String) -> String,
    onStartAll: () -> Unit,
    onStopAll: () -> Unit,
    onStartStream: (String) -> Unit,
    onStopStream: (String) -> Unit,
    onCreateStream: () -> Unit,
    onEditStream: (StreamConfig) -> Unit,
    onDeleteStream: (String) -> Unit
) {
    val activeCount = runtimeStates.values.count { it.status.isActive }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.PureBlack)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Active Streams",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AmoledColors.TextPrimary
                )
                Text(
                    text = "$activeCount live • ${streams.size} independent channel${if (streams.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
            }
            Button(
                onClick = onCreateStream,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Channel", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (streams.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartAll,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Start All")
                }
                OutlinedButton(
                    onClick = onStopAll,
                    modifier = Modifier.weight(1f),
                    enabled = activeCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (activeCount > 0) AmoledColors.DangerRose else AmoledColors.BorderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (activeCount > 0) AmoledColors.DangerRose else AmoledColors.TextMuted
                    )
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop All")
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (streams.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
                border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Configure Multiple Simultaneous Streams",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmoledColors.TextPrimary
                    )
                    Text(
                        text = "Each stream channel runs its own isolated RootEncoder instance with dedicated video/playlist, YouTube RTMPS key, resolution, orientation, and bitrate.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmoledColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onCreateStream,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
                    ) {
                        Text("Create Channel")
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(streams, key = { it.id }) { stream ->
                    val state = runtimeStates[stream.id] ?: StreamRuntimeState(streamId = stream.id)
                    DetailedStreamCard(
                        config = stream,
                        state = state,
                        sourceLabel = resolveSourceLabel(stream),
                        maskedKey = getMaskedKey(stream.id),
                        onStart = { onStartStream(stream.id) },
                        onStop = { onStopStream(stream.id) },
                        onEdit = { onEditStream(stream) },
                        onDelete = { onDeleteStream(stream.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailedStreamCard(
    config: StreamConfig,
    state: StreamRuntimeState,
    sourceLabel: String,
    maskedKey: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val active = state.status.isActive
    val border by animateColorAsState(
        targetValue = when (state.status) {
            StreamStatus.LIVE -> AmoledColors.LiveEmerald.copy(alpha = 0.6f)
            StreamStatus.RECONNECTING, StreamStatus.THROTTLED -> AmoledColors.WarningAmber.copy(alpha = 0.6f)
            StreamStatus.ERROR -> AmoledColors.DangerRose.copy(alpha = 0.6f)
            else -> AmoledColors.BorderSubtle
        },
        label = "streamCardBorder"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LivePulseDot(active = state.status == StreamStatus.LIVE || state.status == StreamStatus.THROTTLED)
                    Text(
                        text = config.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = AmoledColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(status = state.status)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (active && state.totalTracks > 1) {
                    "Track ${state.currentTrackIndex + 1}/${state.totalTracks}: ${state.currentTrackTitle}"
                } else {
                    sourceLabel
                },
                style = MaterialTheme.typography.bodyMedium,
                color = AmoledColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Spec Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpecTag("${config.resolution.label}")
                SpecTag(if (config.orientation == StreamOrientation.PORTRAIT) "9:16 Portrait" else "16:9 Landscape")
                SpecTag("${config.videoBitrateKbps} kbps")
                if (config.infiniteLoop) {
                    SpecTag("Loop")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Telemetry Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmoledColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("DURATION", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextMuted)
                        Text(
                            text = FormatUtils.formatDurationSec(state.durationSec),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) AmoledColors.LiveEmerald else AmoledColors.TextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("LIVE BITRATE", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextMuted)
                        Text(
                            text = if (active) "${state.currentBitrateKbps} kbps" else "—",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmoledColors.IndigoBright
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("STREAM KEY", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextMuted)
                        Text(
                            text = maskedKey,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmoledColors.TextSecondary
                        )
                    }
                }
            }

            if (state.statusDetail.isNotBlank() && state.statusDetail != "Ready") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.statusDetail,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (state.status) {
                        StreamStatus.ERROR -> AmoledColors.DangerRose
                        StreamStatus.RECONNECTING, StreamStatus.THROTTLED -> AmoledColors.WarningAmber
                        else -> AmoledColors.TextSecondary
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = AmoledColors.BorderSubtle)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEdit, enabled = !active) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit channel",
                            tint = if (active) AmoledColors.TextMuted else AmoledColors.IndigoBright
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete channel",
                            tint = AmoledColors.TextMuted
                        )
                    }
                }

                Button(
                    onClick = if (active) onStop else onStart,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) AmoledColors.DangerRose else AmoledColors.IndigoPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (active) "Stop Stream" else "Go Live", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SpecTag(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AmoledColors.SurfaceElevated,
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AmoledColors.TextSecondary
        )
    }
}

@Composable
fun StreamEditorDialog(
    existing: StreamConfig?,
    existingDecryptedKey: String,
    defaultIngestUrl: String,
    videos: List<VideoItem>,
    playlists: List<VideoPlaylist>,
    onDismiss: () -> Unit,
    onSave: (StreamConfig, String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "YouTube Channel") }
    var sourceType by remember { mutableStateOf(existing?.sourceType ?: StreamSourceType.SINGLE_VIDEO) }
    var selectedVideoId by remember { mutableStateOf(existing?.videoId ?: videos.firstOrNull()?.id) }
    var selectedPlaylistId by remember { mutableStateOf(existing?.playlistId ?: playlists.firstOrNull()?.id) }
    var ingestUrl by remember { mutableStateOf(existing?.ingestUrl ?: defaultIngestUrl) }
    var streamKey by remember { mutableStateOf(existingDecryptedKey) }
    var showKey by remember { mutableStateOf(false) }
    var resolution by remember { mutableStateOf(existing?.resolution ?: ResolutionPreset.P720) }
    var orientation by remember { mutableStateOf(existing?.orientation ?: StreamOrientation.LANDSCAPE) }
    var bitrateSlider by remember { mutableFloatStateOf((existing?.videoBitrateKbps ?: 3500).toFloat()) }
    var audioBitrate by remember { mutableStateOf(existing?.audioBitrateKbps ?: 128) }
    var infiniteLoop by remember { mutableStateOf(existing?.infiniteLoop ?: true) }
    var autoReconnect by remember { mutableStateOf(existing?.autoReconnect ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmoledColors.SurfaceCard,
        title = {
            Text(
                text = if (existing == null) "New Stream Channel" else "Edit Stream Channel",
                style = MaterialTheme.typography.titleLarge,
                color = AmoledColors.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Channel Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // YouTube RTMPS Stream Key (stored via Android Keystore AES-256-GCM)
                OutlinedTextField(
                    value = streamKey,
                    onValueChange = { streamKey = it },
                    label = { Text("YouTube Stream Key (Encrypted locally)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "Hide key" else "Show key"
                            )
                        }
                    },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                // RTMPS Ingest Server
                OutlinedTextField(
                    value = ingestUrl,
                    onValueChange = { ingestUrl = it },
                    label = { Text("YouTube RTMPS Ingest URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ingestUrl == StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL,
                        onClick = { ingestUrl = StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL },
                        label = { Text("Primary RTMPS") }
                    )
                    FilterChip(
                        selected = ingestUrl == StreamConfig.BACKUP_YOUTUBE_RTMPS_URL,
                        onClick = { ingestUrl = StreamConfig.BACKUP_YOUTUBE_RTMPS_URL },
                        label = { Text("Backup RTMPS") }
                    )
                }

                // Source Type: Single Video vs Playlist
                Text("Source", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sourceType == StreamSourceType.SINGLE_VIDEO,
                        onClick = { sourceType = StreamSourceType.SINGLE_VIDEO },
                        label = { Text("Single Video") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmoledColors.IndigoMuted)
                    )
                    FilterChip(
                        selected = sourceType == StreamSourceType.PLAYLIST,
                        onClick = { sourceType = StreamSourceType.PLAYLIST },
                        label = { Text("Playlist") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmoledColors.IndigoMuted)
                    )
                }

                if (sourceType == StreamSourceType.SINGLE_VIDEO) {
                    if (videos.isEmpty()) {
                        Text(
                            text = "No videos imported yet. Go to Library to import from gallery.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmoledColors.WarningAmber
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            videos.forEach { vid ->
                                val picked = vid.id == selectedVideoId
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (picked) AmoledColors.IndigoMuted else AmoledColors.SurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (picked) AmoledColors.IndigoPrimary else AmoledColors.BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedVideoId = vid.id }
                                ) {
                                    Text(
                                        text = vid.title,
                                        modifier = Modifier.padding(10.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmoledColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (playlists.isEmpty()) {
                        Text(
                            text = "No playlists created yet. Create one in Library > Playlists.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmoledColors.WarningAmber
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            playlists.forEach { pl ->
                                val picked = pl.id == selectedPlaylistId
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (picked) AmoledColors.IndigoMuted else AmoledColors.SurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (picked) AmoledColors.IndigoPrimary else AmoledColors.BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedPlaylistId = pl.id }
                                ) {
                                    Text(
                                        text = "${pl.name} (${pl.videoIds.size} videos)",
                                        modifier = Modifier.padding(10.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmoledColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Resolution: 480p / 720p / 1080p
                Text("Resolution", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResolutionPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = resolution == preset,
                            onClick = {
                                resolution = preset
                                bitrateSlider = preset.recommendedBitrateKbps.toFloat()
                            },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmoledColors.IndigoMuted)
                        )
                    }
                }

                // Orientation: Landscape / Portrait
                Text("Orientation", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreamOrientation.entries.forEach { orient ->
                        FilterChip(
                            selected = orientation == orient,
                            onClick = { orientation = orient },
                            leadingIcon = { Icon(Icons.Rounded.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (orient == StreamOrientation.LANDSCAPE) "Landscape" else "Portrait") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmoledColors.IndigoMuted)
                        )
                    }
                }

                // Video Bitrate Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Video Bitrate", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                        Text("${bitrateSlider.roundToInt()} kbps", style = MaterialTheme.typography.labelLarge, color = AmoledColors.IndigoBright)
                    }
                    Slider(
                        value = bitrateSlider,
                        onValueChange = { bitrateSlider = (it / 250f).roundToInt() * 250f },
                        valueRange = 1000f..9000f,
                        colors = SliderDefaults.colors(
                            thumbColor = AmoledColors.IndigoBright,
                            activeTrackColor = AmoledColors.IndigoPrimary
                        )
                    )
                }

                // Audio Bitrate
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AAC Audio", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192).forEach { kbps ->
                            FilterChip(
                                selected = audioBitrate == kbps,
                                onClick = { audioBitrate = kbps },
                                label = { Text("${kbps}k") }
                            )
                        }
                    }
                }

                // Infinite Loop Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AllInclusive, contentDescription = null, tint = AmoledColors.IndigoBright, modifier = Modifier.size(18.dp))
                        Text("Infinite Loop", style = MaterialTheme.typography.bodyLarge, color = AmoledColors.TextPrimary)
                    }
                    Switch(
                        checked = infiniteLoop,
                        onCheckedChange = { infiniteLoop = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = AmoledColors.IndigoPrimary)
                    )
                }

                // Auto Reconnect Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = AmoledColors.IndigoBright, modifier = Modifier.size(18.dp))
                        Text("Auto Reconnect", style = MaterialTheme.typography.bodyLarge, color = AmoledColors.TextPrimary)
                    }
                    Switch(
                        checked = autoReconnect,
                        onCheckedChange = { autoReconnect = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = AmoledColors.IndigoPrimary)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.trim().ifEmpty { "YouTube Channel" }
                    val safeUrl = ingestUrl.trim().ifEmpty { StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL }
                    val updated = (existing ?: StreamConfig(name = safeName)).copy(
                        name = safeName,
                        sourceType = sourceType,
                        videoId = selectedVideoId,
                        playlistId = selectedPlaylistId,
                        ingestUrl = safeUrl,
                        resolution = resolution,
                        orientation = orientation,
                        videoBitrateKbps = bitrateSlider.roundToInt(),
                        audioBitrateKbps = audioBitrate,
                        infiniteLoop = infiniteLoop,
                        autoReconnect = autoReconnect
                    )
                    onSave(updated, streamKey.trim().ifEmpty { null })
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
            ) {
                Text("Save Channel")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AmoledColors.TextSecondary)
            }
        }
    )
}
