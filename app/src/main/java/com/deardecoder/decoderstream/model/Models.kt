package com.deardecoder.decoderstream.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ResolutionPreset(
    val label: String,
    val shortSide: Int,
    val longSide: Int,
    val recommendedBitrateKbps: Int
) {
    P480("480p", 480, 854, 1500),
    P720("720p", 720, 1280, 3500),
    P1080("1080p", 1080, 1920, 6000);

    fun dimensionsFor(orientation: StreamOrientation): Pair<Int, Int> {
        return when (orientation) {
            StreamOrientation.LANDSCAPE -> longSide to shortSide
            StreamOrientation.PORTRAIT -> shortSide to longSide
        }
    }
}

@Serializable
enum class StreamOrientation(val label: String) {
    LANDSCAPE("Landscape (16:9)"),
    PORTRAIT("Portrait (9:16)")
}

@Serializable
data class VideoItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val title: String,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val thumbnailPath: String? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class VideoPlaylist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val videoIds: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class StreamSourceType {
    SINGLE_VIDEO,
    PLAYLIST
}

@Serializable
data class StreamConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceType: StreamSourceType = StreamSourceType.SINGLE_VIDEO,
    val videoId: String? = null,
    val playlistId: String? = null,
    val ingestUrl: String = DEFAULT_YOUTUBE_RTMPS_URL,
    val resolution: ResolutionPreset = ResolutionPreset.P720,
    val orientation: StreamOrientation = StreamOrientation.LANDSCAPE,
    val videoBitrateKbps: Int = 3500,
    val audioBitrateKbps: Int = 128,
    val infiniteLoop: Boolean = true,
    val autoReconnect: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_YOUTUBE_RTMPS_URL = "rtmps://a.rtmps.youtube.com/live2"
        const val BACKUP_YOUTUBE_RTMPS_URL = "rtmps://b.rtmps.youtube.com/live2?backup=1"
    }
}

enum class StreamStatus(val label: String) {
    IDLE("Idle"),
    PREPARING("Preparing"),
    CONNECTING("Connecting"),
    LIVE("Live"),
    RECONNECTING("Reconnecting"),
    THROTTLED("Live (Thermal)"),
    ERROR("Error"),
    STOPPED("Stopped");

    val isActive: Boolean
        get() = this == PREPARING || this == CONNECTING || this == LIVE ||
            this == RECONNECTING || this == THROTTLED
}

data class StreamRuntimeState(
    val streamId: String,
    val status: StreamStatus = StreamStatus.IDLE,
    val startedAtMs: Long = 0L,
    val durationSec: Long = 0L,
    val currentBitrateKbps: Int = 0,
    val targetBitrateKbps: Int = 0,
    val reconnectAttempts: Int = 0,
    val currentTrackIndex: Int = 0,
    val totalTracks: Int = 1,
    val currentTrackTitle: String = "",
    val droppedVideoFrames: Long = 0L,
    val sentVideoFrames: Long = 0L,
    val statusDetail: String = "Ready"
)

@Serializable
data class StreamHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val streamId: String,
    val streamName: String,
    val sourceLabel: String,
    val resolutionLabel: String,
    val orientationLabel: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSec: Long,
    val avgBitrateKbps: Int,
    val endReason: String
)

enum class ThermalLevel(val label: String, val bitrateMultiplier: Float) {
    NORMAL("Normal", 1.0f),
    WARM("Warm", 0.90f),
    MODERATE("Moderate", 0.75f),
    SEVERE("Severe", 0.55f),
    CRITICAL("Critical", 0.0f)
}

data class ThermalSnapshot(
    val level: ThermalLevel = ThermalLevel.NORMAL,
    val batteryTempC: Float = 0f,
    val thermalStatusCode: Int = 0
)

@Serializable
data class AppSettings(
    val preferHardwareEncoder: Boolean = true,
    val defaultIngestUrl: String = StreamConfig.DEFAULT_YOUTUBE_RTMPS_URL,
    val maxReconnectRetries: Int = 20,
    val reconnectBaseDelaySec: Int = 4,
    val thermalAutoThrottle: Boolean = true,
    val thermalCriticalAutoStop: Boolean = true,
    val keepWifiHighPerf: Boolean = true
)
