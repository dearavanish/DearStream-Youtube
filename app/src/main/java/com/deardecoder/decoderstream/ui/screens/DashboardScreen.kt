package com.deardecoder.decoderstream.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.StreamRuntimeState
import com.deardecoder.decoderstream.model.StreamStatus
import com.deardecoder.decoderstream.model.ThermalLevel
import com.deardecoder.decoderstream.model.ThermalSnapshot
import com.deardecoder.decoderstream.ui.FormatUtils
import com.deardecoder.decoderstream.ui.theme.AmoledColors

@Composable
fun DashboardScreen(
    streams: List<StreamConfig>,
    runtimeStates: Map<String, StreamRuntimeState>,
    videoCount: Int,
    playlistCount: Int,
    thermal: ThermalSnapshot,
    resolveSourceLabel: (StreamConfig) -> String,
    onStartAll: () -> Unit,
    onStopAll: () -> Unit,
    onStartStream: (String) -> Unit,
    onStopStream: (String) -> Unit,
    onCreateStream: () -> Unit,
    onImportVideos: () -> Unit,
    onOpenStreamsTab: () -> Unit
) {
    val activeStates = runtimeStates.values.filter { it.status.isActive }
    val liveCount = activeStates.size
    val totalKbps = activeStates.sumOf { it.currentBitrateKbps }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.PureBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header + Thermal Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Decoder Stream",
                        style = MaterialTheme.typography.headlineLarge,
                        color = AmoledColors.TextPrimary
                    )
                    Text(
                        text = "by Dear Decoder • Direct YouTube RTMPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmoledColors.IndigoBright
                    )
                }
                ThermalBadge(thermal = thermal)
            }
        }

        // Hero Master Broadcast Control Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            AmoledColors.IndigoPrimary.copy(alpha = 0.65f),
                            AmoledColors.BorderSubtle
                        )
                    )
                )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (liveCount > 0) "$liveCount Live Stream${if (liveCount > 1) "s" else ""}" else "Ready to Broadcast",
                                style = MaterialTheme.typography.titleLarge,
                                color = AmoledColors.TextPrimary
                            )
                            Text(
                                text = if (liveCount > 0) {
                                    "Combined upload: $totalKbps kbps • Background service active"
                                } else {
                                    "${streams.size} channel${if (streams.size == 1) "" else "s"} configured • Hardware encoding"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmoledColors.TextSecondary
                            )
                        }
                        LivePulseDot(active = liveCount > 0)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartAll,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            enabled = streams.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmoledColors.IndigoPrimary,
                                contentColor = Color.White,
                                disabledContainerColor = AmoledColors.SurfaceElevated
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start All", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = onStopAll,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            enabled = liveCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (liveCount > 0) AmoledColors.DangerRose else AmoledColors.BorderSubtle
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (liveCount > 0) AmoledColors.DangerRose else AmoledColors.TextMuted
                            )
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop All", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Compact Telemetry Summary Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    modifier = Modifier.weight(1f),
                    label = "Active",
                    value = "$liveCount / ${streams.size}",
                    accent = if (liveCount > 0) AmoledColors.LiveEmerald else AmoledColors.IndigoBright
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    label = "Output",
                    value = if (totalKbps >= 1000) "${"%.1f".format(totalKbps / 1000f)}M" else "${totalKbps}k",
                    accent = AmoledColors.IndigoBright
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    label = "Library",
                    value = "$videoCount vid • $playlistCount pl",
                    accent = AmoledColors.TextPrimary
                )
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onImportVideos,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = AmoledColors.SurfaceCard,
                    border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = AmoledColors.IndigoBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text("Import Videos", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                            Text("From gallery", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextSecondary)
                        }
                    }
                }

                Surface(
                    onClick = onCreateStream,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = AmoledColors.SurfaceCard,
                    border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = AmoledColors.IndigoBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text("New Channel", style = MaterialTheme.typography.labelLarge, color = AmoledColors.TextPrimary)
                            Text("Add RTMPS key", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextSecondary)
                        }
                    }
                }
            }
        }

        // Section Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stream Channels",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmoledColors.TextPrimary
                )
                if (streams.isNotEmpty()) {
                    Surface(
                        onClick = onOpenStreamsTab,
                        color = Color.Transparent
                    ) {
                        Text(
                            text = "Manage all",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmoledColors.IndigoBright
                        )
                    }
                }
            }
        }

        if (streams.isEmpty()) {
            item {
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
                        Icon(
                            Icons.Rounded.Sensors,
                            contentDescription = null,
                            tint = AmoledColors.IndigoBright,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No RTMPS Channels Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmoledColors.TextPrimary
                        )
                        Text(
                            text = "Import local gallery videos, create one or more independent channels with YouTube Stream Keys, and broadcast 24/7 with screen off.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmoledColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onCreateStream,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create First Channel")
                        }
                    }
                }
            }
        } else {
            items(streams, key = { it.id }) { stream ->
                val state = runtimeStates[stream.id] ?: StreamRuntimeState(streamId = stream.id)
                DashboardChannelRow(
                    config = stream,
                    state = state,
                    sourceLabel = resolveSourceLabel(stream),
                    onStart = { onStartStream(stream.id) },
                    onStop = { onStopStream(stream.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun DashboardChannelRow(
    config: StreamConfig,
    state: StreamRuntimeState,
    sourceLabel: String,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val active = state.status.isActive
    val borderColor by animateColorAsState(
        targetValue = when (state.status) {
            StreamStatus.LIVE -> AmoledColors.LiveEmerald.copy(alpha = 0.55f)
            StreamStatus.RECONNECTING, StreamStatus.THROTTLED -> AmoledColors.WarningAmber.copy(alpha = 0.55f)
            StreamStatus.ERROR -> AmoledColors.DangerRose.copy(alpha = 0.55f)
            else -> AmoledColors.BorderSubtle
        },
        label = "channelBorder"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = config.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = AmoledColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(status = state.status)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmoledColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${config.resolution.label} • ${if (active) "${state.currentBitrateKbps}" else "${config.videoBitrateKbps}"} kbps",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmoledColors.IndigoBright
                    )
                    if (active) {
                        Text(
                            text = FormatUtils.formatDurationSec(state.durationSec),
                            style = MaterialTheme.typography.labelMedium,
                            color = AmoledColors.LiveEmerald
                        )
                    } else if (config.infiniteLoop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                tint = AmoledColors.TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Loop", style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextMuted)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                onClick = if (active) onStop else onStart,
                shape = RoundedCornerShape(12.dp),
                color = if (active) AmoledColors.DangerRoseBg else AmoledColors.IndigoMuted,
                border = BorderStroke(
                    1.dp,
                    if (active) AmoledColors.DangerRose.copy(alpha = 0.6f) else AmoledColors.IndigoPrimary
                )
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (active) "Stop" else "Start",
                        tint = if (active) AmoledColors.DangerRose else AmoledColors.IndigoBright
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = AmoledColors.SurfaceCard,
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = AmoledColors.TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ThermalBadge(thermal: ThermalSnapshot) {
    val (bg, fg) = when (thermal.level) {
        ThermalLevel.NORMAL -> AmoledColors.SurfaceElevated to AmoledColors.LiveEmerald
        ThermalLevel.WARM -> AmoledColors.SurfaceElevated to AmoledColors.IndigoBright
        ThermalLevel.MODERATE -> AmoledColors.WarningAmberBg to AmoledColors.WarningAmber
        ThermalLevel.SEVERE, ThermalLevel.CRITICAL -> AmoledColors.DangerRoseBg to AmoledColors.DangerRose
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Rounded.Thermostat,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (thermal.batteryTempC > 0f) {
                    "${"%.0f".format(thermal.batteryTempC)}°C • ${thermal.level.label}"
                } else {
                    thermal.level.label
                },
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun StatusPill(status: StreamStatus) {
    val (bg, fg) = when (status) {
        StreamStatus.LIVE -> AmoledColors.LiveEmeraldBg to AmoledColors.LiveEmerald
        StreamStatus.PREPARING, StreamStatus.CONNECTING -> AmoledColors.IndigoMuted to AmoledColors.IndigoBright
        StreamStatus.RECONNECTING, StreamStatus.THROTTLED -> AmoledColors.WarningAmberBg to AmoledColors.WarningAmber
        StreamStatus.ERROR -> AmoledColors.DangerRoseBg to AmoledColors.DangerRose
        StreamStatus.IDLE, StreamStatus.STOPPED -> AmoledColors.SurfaceElevated to AmoledColors.TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = status.label.uppercase(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun LivePulseDot(active: Boolean) {
    if (!active) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(AmoledColors.BorderSubtle)
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "livePulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(14.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(AmoledColors.LiveEmerald)
    )
}
