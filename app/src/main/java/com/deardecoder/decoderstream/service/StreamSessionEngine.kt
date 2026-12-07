package com.deardecoder.decoderstream.service

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import com.deardecoder.decoderstream.model.AppSettings
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.StreamRuntimeState
import com.deardecoder.decoderstream.model.StreamStatus
import com.deardecoder.decoderstream.model.VideoItem
import com.pedro.common.ConnectChecker
import com.pedro.encoder.CodecErrorCallback
import com.pedro.encoder.input.decoder.AudioDecoderInterface
import com.pedro.encoder.input.decoder.VideoDecoderInterface
import com.pedro.encoder.utils.CodecUtil
import com.pedro.library.rtmp.RtmpFromFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Independent single-stream broadcast engine backed by its own RootEncoder RtmpFromFile instance.
 * Multiple StreamSessionEngine instances run concurrently with isolated decoders, encoders,
 * OpenGL surfaces, and TLS/RTMPS sockets.
 */
class StreamSessionEngine(
    private val appContext: Context,
    val config: StreamConfig,
    private val playlist: List<VideoItem>,
    private val streamKey: String,
    private val settings: AppSettings,
    private val onStateChanged: (StreamRuntimeState) -> Unit,
    private val onSessionFinished: (StreamRuntimeState, String, Int) -> Unit
) {
    private val tag = "DecoderEngine[${config.name}]"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var rtmpFromFile: RtmpFromFile? = null

    private val stopping = AtomicBoolean(false)
    private val trackIndex = AtomicInteger(0)
    private val reconnectAttempts = AtomicInteger(0)
    private val bitrateSampleSum = AtomicLong(0L)
    private val bitrateSampleCount = AtomicLong(0L)

    @Volatile
    private var thermalMultiplier: Float = 1.0f

    @Volatile
    private var liveStartEpochMs: Long = 0L

    private var tickerJob: Job? = null
    private var reconnectJob: Job? = null
    private var playlistAdvanceJob: Job? = null

    @Volatile
    private var currentState = StreamRuntimeState(
        streamId = config.id,
        status = StreamStatus.IDLE,
        targetBitrateKbps = config.videoBitrateKbps,
        totalTracks = playlist.size.coerceAtLeast(1)
    )

    private val fullRtmpsUrl: String
        get() {
            val base = config.ingestUrl.trim().trimEnd('/')
            return "$base/${streamKey.trim()}"
        }

    private val videoDecoderCallback = VideoDecoderInterface {
        if (stopping.get()) return@VideoDecoderInterface
        if (playlist.size > 1) {
            scheduleNextPlaylistTrack()
        } else if (!config.infiniteLoop) {
            scope.launch { stop("Video playback completed") }
        }
    }

    private val audioDecoderCallback = AudioDecoderInterface {
        // Video decoder completion drives playlist transitions; single video loops via setLoopMode(true).
    }

    private val connectChecker = object : ConnectChecker {
        override fun onConnectionStarted(url: String) {
            emitState {
                copy(
                    status = if (reconnectAttempts.get() > 0) StreamStatus.RECONNECTING else StreamStatus.CONNECTING,
                    statusDetail = "Handshaking RTMPS TLS..."
                )
            }
        }

        override fun onConnectionSuccess() {
            reconnectJob?.cancel()
            reconnectAttempts.set(0)
            if (liveStartEpochMs == 0L) {
                liveStartEpochMs = System.currentTimeMillis()
            }
            val effectiveStatus = if (thermalMultiplier < 0.99f) StreamStatus.THROTTLED else StreamStatus.LIVE
            emitState {
                copy(
                    status = effectiveStatus,
                    startedAtMs = liveStartEpochMs,
                    reconnectAttempts = 0,
                    statusDetail = if (effectiveStatus == StreamStatus.THROTTLED) {
                        "Live (thermal bitrate scaled)"
                    } else {
                        "Streaming via RTMPS"
                    }
                )
            }
            startMetricsTicker()
        }

        override fun onConnectionFailed(reason: String) {
            if (stopping.get()) return
            Log.w(tag, "RTMPS connection failed: $reason")
            val streamer = rtmpFromFile
            val attempt = reconnectAttempts.incrementAndGet()

            if (config.autoReconnect && attempt <= settings.maxReconnectRetries) {
                val backoffMs = computeBackoffMs(attempt)
                emitState {
                    copy(
                        status = StreamStatus.RECONNECTING,
                        reconnectAttempts = attempt,
                        statusDetail = "Reconnect #$attempt in ${backoffMs / 1000}s ($reason)"
                    )
                }
                val handledByClient = try {
                    streamer?.streamClient?.reTry(backoffMs, reason, null) == true
                } catch (_: Exception) {
                    false
                }
                if (!handledByClient) {
                    scheduleHardReconnect(backoffMs)
                }
            } else {
                scope.launch {
                    stop("Connection failed: $reason", finalStatus = StreamStatus.ERROR)
                }
            }
        }

        override fun onNewBitrate(bitrate: Long) {
            val kbps = (bitrate / 1000L).toInt().coerceAtLeast(0)
            if (kbps > 0) {
                bitrateSampleSum.addAndGet(kbps.toLong())
                bitrateSampleCount.incrementAndGet()
            }
            emitState {
                copy(currentBitrateKbps = kbps)
            }
        }

        override fun onDisconnect() {
            if (stopping.get()) return
            Log.i(tag, "RTMPS disconnected unexpectedly")
            if (config.autoReconnect && reconnectAttempts.get() < settings.maxReconnectRetries) {
                val attempt = reconnectAttempts.incrementAndGet()
                val backoffMs = computeBackoffMs(attempt)
                emitState {
                    copy(
                        status = StreamStatus.RECONNECTING,
                        reconnectAttempts = attempt,
                        statusDetail = "Disconnected — retrying in ${backoffMs / 1000}s"
                    )
                }
                scheduleHardReconnect(backoffMs)
            }
        }

        override fun onAuthError() {
            scope.launch {
                stop("YouTube RTMPS authentication rejected — verify Stream Key", finalStatus = StreamStatus.ERROR)
            }
        }

        override fun onAuthSuccess() {
            emitState { copy(statusDetail = "RTMPS authenticated") }
        }
    }

    fun start() {
        if (playlist.isEmpty()) {
            val failed = currentState.copy(
                status = StreamStatus.ERROR,
                statusDetail = "No video files assigned"
            )
            currentState = failed
            onStateChanged(failed)
            onSessionFinished(failed, "No video files assigned", 0)
            return
        }
        if (streamKey.isBlank()) {
            val failed = currentState.copy(
                status = StreamStatus.ERROR,
                statusDetail = "Missing YouTube Stream Key"
            )
            currentState = failed
            onStateChanged(failed)
            onSessionFinished(failed, "Missing YouTube Stream Key", 0)
            return
        }

        stopping.set(false)
        trackIndex.set(0)
        reconnectAttempts.set(0)
        scope.launch {
            prepareAndLaunchTrack(index = 0)
        }
    }

    private fun prepareAndLaunchTrack(index: Int) {
        if (stopping.get()) return
        val item = playlist[index % playlist.size]
        val uri = Uri.parse(item.uriString)

        emitState {
            copy(
                status = StreamStatus.PREPARING,
                currentTrackIndex = index % playlist.size,
                totalTracks = playlist.size,
                currentTrackTitle = item.title,
                statusDetail = "Preparing ${item.title}..."
            )
        }

        releaseStreamerOnly()

        val streamer = RtmpFromFile(
            appContext,
            connectChecker,
            videoDecoderCallback,
            audioDecoderCallback
        )
        rtmpFromFile = streamer

        configureStreamerDefaults(streamer)

        val (targetWidth, targetHeight) = config.resolution.dimensionsFor(config.orientation)
        val effectiveBitrateBps = computeEffectiveBitrateBps()

        val hasAudioTrack = detectAudioTrack(uri)
        var videoPrepared = try {
            streamer.prepareVideo(
                appContext,
                uri,
                targetWidth,
                targetHeight,
                effectiveBitrateBps,
                0
            )
        } catch (e: Exception) {
            Log.e(tag, "prepareVideo hardware failed, retrying auto codec", e)
            false
        }

        // Automatic fallback to FIRST_COMPATIBLE_FOUND if strict hardware codec fails on this device
        if (!videoPrepared && settings.preferHardwareEncoder) {
            try {
                streamer.forceCodecType(
                    CodecUtil.CodecType.FIRST_COMPATIBLE_FOUND,
                    CodecUtil.CodecType.FIRST_COMPATIBLE_FOUND
                )
                videoPrepared = streamer.prepareVideo(
                    appContext,
                    uri,
                    targetWidth,
                    targetHeight,
                    effectiveBitrateBps,
                    0
                )
            } catch (e: Exception) {
                Log.e(tag, "prepareVideo fallback failed", e)
                videoPrepared = false
            }
        }

        if (!videoPrepared) {
            stop("Unable to prepare video encoder for ${item.title}", finalStatus = StreamStatus.ERROR)
            return
        }

        if (hasAudioTrack) {
            val audioPrepared = try {
                streamer.prepareAudio(appContext, uri, config.audioBitrateKbps * 1024)
            } catch (e: Exception) {
                Log.w(tag, "Audio track unavailable or unsupported; continuing video-only", e)
                false
            }
            streamer.streamClient.setOnlyVideo(!audioPrepared)
        } else {
            streamer.streamClient.setOnlyVideo(true)
        }

        // Single video uses RootEncoder's seamless native loop mode; playlists advance on decoder completion
        streamer.setLoopMode(playlist.size == 1 && config.infiniteLoop)

        emitState {
            copy(
                status = StreamStatus.CONNECTING,
                targetBitrateKbps = effectiveBitrateBps / 1000,
                statusDetail = "Connecting to YouTube RTMPS..."
            )
        }

        try {
            streamer.startStream(fullRtmpsUrl)
        } catch (e: Exception) {
            Log.e(tag, "startStream threw exception", e)
            if (config.autoReconnect && reconnectAttempts.incrementAndGet() <= settings.maxReconnectRetries) {
                scheduleHardReconnect(computeBackoffMs(reconnectAttempts.get()))
            } else {
                stop("Start failed: ${e.message ?: "unknown error"}", finalStatus = StreamStatus.ERROR)
            }
        }
    }

    private fun configureStreamerDefaults(streamer: RtmpFromFile) {
        val codecMode = if (settings.preferHardwareEncoder) {
            CodecUtil.CodecType.HARDWARE
        } else {
            CodecUtil.CodecType.FIRST_COMPATIBLE_FOUND
        }
        streamer.forceCodecType(codecMode, codecMode)

        val client = streamer.streamClient
        client.setReTries(if (config.autoReconnect) settings.maxReconnectRetries else 0)
        client.setSocketTimeout(10_000L)
        client.setCheckServerAlive(true)
        client.shouldSendPings(true)
        client.shouldFailOnRead(true)
        client.setTlsHostVerification(true)
        client.setWriteChunkSize(4096)

        val codecCallback = object : CodecErrorCallback {
            override fun onCodecError(type: CodecUtil.CodecTypeError, e: MediaCodec.CodecException) {
                Log.e(tag, "Codec error ($type): ${e.diagnosticInfo}")
                if (!stopping.get() && config.autoReconnect) {
                    scheduleHardReconnect(3_000L)
                }
            }

            override fun onEncodeError(type: CodecUtil.CodecTypeError, e: IllegalStateException): Boolean {
                Log.w(tag, "Encode error ($type): ${e.message}")
                return true
            }
        }
        streamer.setEncoderErrorCallback(codecCallback)
        streamer.setDecoderErrorCallback(codecCallback)
    }

    private fun scheduleNextPlaylistTrack() {
        playlistAdvanceJob?.cancel()
        playlistAdvanceJob = scope.launch {
            if (stopping.get()) return@launch
            val nextIdx = trackIndex.incrementAndGet()
            if (nextIdx >= playlist.size && !config.infiniteLoop) {
                stop("Playlist finished")
                return@launch
            }
            val wrappedIdx = nextIdx % playlist.size
            val nextItem = playlist[wrappedIdx]
            val nextUri = Uri.parse(nextItem.uriString)
            val streamer = rtmpFromFile

            // Attempt fast zero-disconnect file replacement if specs match; otherwise cleanly re-prepare.
            val replacedInPlace = if (streamer != null && streamer.isStreaming) {
                try {
                    streamer.replaceVideoFile(appContext, nextUri)
                    if (detectAudioTrack(nextUri)) {
                        streamer.replaceAudioFile(appContext, nextUri)
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            } else {
                false
            }

            if (replacedInPlace) {
                emitState {
                    copy(
                        currentTrackIndex = wrappedIdx,
                        currentTrackTitle = nextItem.title,
                        statusDetail = "Playing ${nextItem.title}"
                    )
                }
            } else {
                // Heterogeneous video resolution/audio format in playlist: cleanly transition encoders
                delay(250L)
                prepareAndLaunchTrack(wrappedIdx)
            }
        }
    }

    private fun scheduleHardReconnect(delayMs: Long) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (stopping.get()) return@launch
            prepareAndLaunchTrack(trackIndex.get() % playlist.size)
        }
    }

    fun applyThermalScaling(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.4f, 1.0f)
        if (kotlin.math.abs(clamped - thermalMultiplier) < 0.02f) return
        thermalMultiplier = clamped

        val streamer = rtmpFromFile ?: return
        if (streamer.isStreaming) {
            val newBps = computeEffectiveBitrateBps()
            try {
                streamer.setVideoBitrateOnFly(newBps)
                emitState {
                    copy(
                        status = if (clamped < 0.99f) StreamStatus.THROTTLED else StreamStatus.LIVE,
                        targetBitrateKbps = newBps / 1000,
                        statusDetail = if (clamped < 0.99f) {
                            "Thermal protection active (${(clamped * 100).toInt()}% bitrate)"
                        } else {
                            "Streaming via RTMPS"
                        }
                    )
                }
            } catch (e: Exception) {
                Log.w(tag, "setVideoBitrateOnFly failed", e)
            }
        }
    }

    fun stop(reason: String = "Stopped by user", finalStatus: StreamStatus = StreamStatus.STOPPED) {
        if (!stopping.compareAndSet(false, true)) return

        tickerJob?.cancel()
        reconnectJob?.cancel()
        playlistAdvanceJob?.cancel()

        val streamer = rtmpFromFile
        val sentFrames = try { streamer?.streamClient?.getSentVideoFrames() ?: 0L } catch (_: Exception) { 0L }
        val droppedFrames = try { streamer?.streamClient?.getDroppedVideoFrames() ?: 0L } catch (_: Exception) { 0L }

        releaseStreamerOnly()

        val finalDuration = if (liveStartEpochMs > 0L) {
            max(0L, (System.currentTimeMillis() - liveStartEpochMs) / 1000L)
        } else {
            currentState.durationSec
        }

        val avgBitrate = if (bitrateSampleCount.get() > 0L) {
            (bitrateSampleSum.get() / bitrateSampleCount.get()).toInt()
        } else {
            currentState.currentBitrateKbps
        }

        val endState = currentState.copy(
            status = finalStatus,
            durationSec = finalDuration,
            currentBitrateKbps = 0,
            sentVideoFrames = sentFrames,
            droppedVideoFrames = droppedFrames,
            statusDetail = reason
        )
        currentState = endState
        onStateChanged(endState)
        onSessionFinished(endState, reason, avgBitrate)
        scope.cancel()
    }

    private fun releaseStreamerOnly() {
        val streamer = rtmpFromFile
        rtmpFromFile = null
        if (streamer != null) {
            try {
                if (streamer.isStreaming) {
                    streamer.stopStream()
                }
            } catch (e: Exception) {
                Log.w(tag, "Error stopping RtmpFromFile", e)
            }
        }
    }

    private fun startMetricsTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive && !stopping.get()) {
                delay(1000L)
                val streamer = rtmpFromFile
                val elapsed = if (liveStartEpochMs > 0L) {
                    max(0L, (System.currentTimeMillis() - liveStartEpochMs) / 1000L)
                } else {
                    0L
                }
                val sent = try { streamer?.streamClient?.getSentVideoFrames() ?: 0L } catch (_: Exception) { 0L }
                val dropped = try { streamer?.streamClient?.getDroppedVideoFrames() ?: 0L } catch (_: Exception) { 0L }
                emitState {
                    copy(
                        durationSec = elapsed,
                        sentVideoFrames = sent,
                        droppedVideoFrames = dropped
                    )
                }
            }
        }
    }

    private fun computeEffectiveBitrateBps(): Int {
        val baseBps = config.videoBitrateKbps.coerceIn(500, 12_000) * 1000
        return max(400_000, (baseBps * thermalMultiplier).toInt())
    }

    private fun computeBackoffMs(attempt: Int): Long {
        val baseSec = settings.reconnectBaseDelaySec.coerceIn(2, 15)
        val exp = min(attempt - 1, 4)
        val sec = min(30.0, baseSec * 2.0.pow(exp.toDouble())).toLong()
        return sec * 1000L
    }

    private fun detectAudioTrack(uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(appContext, uri, null)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("audio/")) return true
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private inline fun emitState(transform: StreamRuntimeState.() -> StreamRuntimeState) {
        val next = currentState.transform()
        currentState = next
        onStateChanged(next)
    }
}
