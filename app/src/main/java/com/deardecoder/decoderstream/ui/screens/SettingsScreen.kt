package com.deardecoder.decoderstream.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.deardecoder.decoderstream.BuildConfig
import com.deardecoder.decoderstream.model.AppSettings
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.ThermalSnapshot
import com.deardecoder.decoderstream.ui.theme.AmoledColors
import kotlin.math.roundToInt

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(
    settings: AppSettings,
    thermal: ThermalSnapshot,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val powerManager = context.getSystemService(PowerManager::class.java)
    val isBatteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.PureBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AmoledColors.TextPrimary
                )
                Text(
                    text = "Hardware encoding, thermal safety & background reliability",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
            }
        }

        // Hardware & Network Encoding Card
        item {
            SettingsCard(title = "Encoder & Network", icon = Icons.Rounded.Memory) {
                SettingsToggleRow(
                    title = "Hardware Acceleration Priority",
                    subtitle = "Use device MediaCodec hardware encoders (auto-fallback if unavailable)",
                    checked = settings.preferHardwareEncoder,
                    onCheckedChange = { onUpdateSettings(settings.copy(preferHardwareEncoder = it)) }
                )

                SettingsToggleRow(
                    title = "High-Performance Wi-Fi Lock",
                    subtitle = "Prevents Wi-Fi sleep while broadcasting with screen locked",
                    checked = settings.keepWifiHighPerf,
                    onCheckedChange = { onUpdateSettings(settings.copy(keepWifiHighPerf = it)) }
                )

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Default YouTube RTMPS Server",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmoledColors.TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.defaultIngestUrl == StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL,
                        onClick = { onUpdateSettings(settings.copy(defaultIngestUrl = StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL)) },
                        label = { Text("Primary (a.rtmps)") }
                    )
                    FilterChip(
                        selected = settings.defaultIngestUrl == StreamConfig.BACKUP_YOUTUBE_RTMPS_URL,
                        onClick = { onUpdateSettings(settings.copy(defaultIngestUrl = StreamConfig.BACKUP_YOUTUBE_RTMPS_URL)) },
                        label = { Text("Backup (b.rtmps)") }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max Auto-Reconnect Retries", style = MaterialTheme.typography.bodyLarge, color = AmoledColors.TextPrimary)
                    Text("${settings.maxReconnectRetries}", style = MaterialTheme.typography.labelLarge, color = AmoledColors.IndigoBright)
                }
                Slider(
                    value = settings.maxReconnectRetries.toFloat(),
                    onValueChange = { onUpdateSettings(settings.copy(maxReconnectRetries = it.roundToInt())) },
                    valueRange = 3f..50f,
                    colors = SliderDefaults.colors(
                        thumbColor = AmoledColors.IndigoBright,
                        activeTrackColor = AmoledColors.IndigoPrimary
                    )
                )
            }
        }

        // Thermal Management Card
        item {
            SettingsCard(title = "Thermal Protection", icon = Icons.Rounded.Thermostat) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current Device Thermal State", style = MaterialTheme.typography.bodyLarge, color = AmoledColors.TextPrimary)
                    ThermalBadge(thermal = thermal)
                }

                SettingsToggleRow(
                    title = "Dynamic Bitrate Throttling",
                    subtitle = "Automatically scales video bitrate down on moderate/severe heat",
                    checked = settings.thermalAutoThrottle,
                    onCheckedChange = { onUpdateSettings(settings.copy(thermalAutoThrottle = it)) }
                )

                SettingsToggleRow(
                    title = "Critical Temperature Auto-Stop",
                    subtitle = "Safely stops active broadcasts if Android reports Critical thermal status",
                    checked = settings.thermalCriticalAutoStop,
                    onCheckedChange = { onUpdateSettings(settings.copy(thermalCriticalAutoStop = it)) }
                )
            }
        }

        // Background Lock-Screen Reliability Card
        item {
            SettingsCard(title = "Background Streaming", icon = Icons.Rounded.BatteryChargingFull) {
                Text(
                    text = if (isBatteryExempt) {
                        "Battery optimization is disabled for Decoder Stream. Background RTMPS streams can run continuously with the screen locked."
                    } else {
                        "Android Doze mode may throttle long lock-screen streams. Exempt Decoder Stream from battery optimization for 24/7 uptime."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isBatteryExempt) AmoledColors.LiveEmerald else AmoledColors.TextSecondary
                )
                if (!isBatteryExempt) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
                    ) {
                        Text("Allow Unrestricted Background Activity")
                    }
                }
            }
        }

        // Security & Brand Card
        item {
            SettingsCard(title = "Security & About", icon = Icons.Rounded.Security) {
                Text(
                    text = "Decoder Stream v${BuildConfig.VERSION_NAME} by Dear Decoder",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmoledColors.TextPrimary
                )
                Text(
                    text = "Built on RootEncoder 2.8.2 • Direct device-to-YouTube RTMPS over TLS • Stream keys encrypted locally via Android Keystore (AES-256-GCM) • Zero cloud servers, zero logins, zero watermarks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmoledColors.TextSecondary
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = AmoledColors.IndigoBright, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = AmoledColors.TextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = AmoledColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = AmoledColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AmoledColors.IndigoPrimary)
        )
    }
}
