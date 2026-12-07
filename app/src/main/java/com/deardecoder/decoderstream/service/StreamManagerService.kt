package com.deardecoder.decoderstream.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.deardecoder.decoderstream.DecoderStreamApp
import com.deardecoder.decoderstream.MainActivity
import com.deardecoder.decoderstream.R
import com.deardecoder.decoderstream.model.StreamHistoryEntry
import com.deardecoder.decoderstream.model.StreamRuntimeState
import com.deardecoder.decoderstream.model.StreamStatus
import com.deardecoder.decoderstream.model.ThermalLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Android 10–16+ compliant Foreground Service that hosts multiple simultaneous, independent
 * StreamSessionEngine instances, holds CPU & Wi-Fi wake locks while streaming with screen locked,
 * manages thermal throttling, and maintains a persistent real-time status notification.
 */
class StreamManagerService : LifecycleService() {

    private val engines = ConcurrentHashMap<String, StreamSessionEngine>()
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var notificationUpdateJob: Job? = null
    private var thermalJob: Job? = null

    private val app: DecoderStreamApp
        get() = application as DecoderStreamApp

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
        observeThermalUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val action = intent?.action ?: return START_NOT_STICKY

        when (action) {
            ACTION_START_STREAM -> {
                val streamId = intent.getStringExtra(EXTRA_STREAM_ID)
                if (streamId != null) {
                    enterForeground()
                    startSingleStream(streamId)
                }
            }
            ACTION_STOP_STREAM -> {
                val streamId = intent.getStringExtra(EXTRA_STREAM_ID)
                if (streamId != null) {
                    stopSingleStream(streamId, "Stopped by user")
                }
            }
            ACTION_START_ALL -> {
                enterForeground()
                startAllStreams()
            }
            ACTION_STOP_ALL -> {
                stopAllStreams("Stopped all streams")
            }
        }
        return START_STICKY
    }

    private fun enterForeground() {
        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        acquireLocks()
        startNotificationTicker()
    }

    private fun startSingleStream(streamId: String) {
        if (engines.containsKey(streamId)) return
        val repo = app.repository
        val config = repo.streams.value.firstOrNull { it.id == streamId } ?: return
        val playlist = repo.resolvePlaylistItems(config)
        val streamKey = repo.secureKeyStore.getStreamKey(streamId)
        val settings = repo.settings.value

        if (playlist.isEmpty()) {
            updateRuntimeState(
                StreamRuntimeState(
                    streamId = streamId,
                    status = StreamStatus.ERROR,
                    statusDetail = "Select a video or playlist first"
                )
            )
            checkIdleShutdown()
            return
        }

        val unreachable = playlist.firstOrNull { !repo.hasReadAccess(it.uriString) }
        if (unreachable != null) {
            updateRuntimeState(
                StreamRuntimeState(
                    streamId = streamId,
                    status = StreamStatus.ERROR,
                    statusDetail = "Permission expired for ${unreachable.title} — re-import from gallery"
                )
            )
            checkIdleShutdown()
            return
        }

        val engine = StreamSessionEngine(
            appContext = applicationContext,
            config = config,
            playlist = playlist,
            streamKey = streamKey,
            settings = settings,
            onStateChanged = { state ->
                updateRuntimeState(state)
            },
            onSessionFinished = { finalState, reason, avgBitrate ->
                engines.remove(streamId)
                if (finalState.startedAtMs > 0L) {
                    repo.addHistoryEntry(
                        StreamHistoryEntry(
                            streamId = config.id,
                            streamName = config.name,
                            sourceLabel = repo.resolveSourceLabel(config),
                            resolutionLabel = config.resolution.label,
                            orientationLabel = config.orientation.label,
                            startedAtMs = finalState.startedAtMs,
                            endedAtMs = System.currentTimeMillis(),
                            durationSec = finalState.durationSec,
                            avgBitrateKbps = avgBitrate,
                            endReason = reason
                        )
                    )
                }
                checkIdleShutdown()
            }
        )

        engines[streamId] = engine
        engine.start()
        refreshNotification()
    }

    private fun stopSingleStream(streamId: String, reason: String) {
        val engine = engines.remove(streamId)
        if (engine != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                engine.stop(reason)
            }
        } else {
            updateRuntimeState(
                StreamRuntimeState(
                    streamId = streamId,
                    status = StreamStatus.STOPPED,
                    statusDetail = reason
                )
            )
            checkIdleShutdown()
        }
    }

    private fun startAllStreams() {
        val configs = app.repository.streams.value
        if (configs.isEmpty()) {
            checkIdleShutdown()
            return
        }
        // Stagger launches by 350ms to prevent simultaneous MediaCodec initialization spikes
        lifecycleScope.launch(Dispatchers.IO) {
            configs.forEach { config ->
                if (!engines.containsKey(config.id)) {
                    startSingleStream(config.id)
                    delay(350L)
                }
            }
        }
    }

    private fun stopAllStreams(reason: String) {
        val activeEngines = engines.values.toList()
        engines.clear()
        lifecycleScope.launch(Dispatchers.IO) {
            activeEngines.forEach { engine ->
                engine.stop(reason)
            }
            checkIdleShutdown()
        }
    }

    private fun observeThermalUpdates() {
        thermalJob?.cancel()
        thermalJob = lifecycleScope.launch {
            app.thermalMonitor.snapshot.collectLatest { thermal ->
                val settings = app.repository.settings.value
                if (engines.isEmpty()) return@collectLatest

                if (thermal.level == ThermalLevel.CRITICAL && settings.thermalCriticalAutoStop) {
                    stopAllStreams("Thermal emergency protection (${thermal.batteryTempC}°C)")
                } else if (settings.thermalAutoThrottle) {
                    engines.values.forEach { engine ->
                        engine.applyThermalScaling(thermal.level.bitrateMultiplier)
                    }
                }
            }
        }
    }

    private fun startNotificationTicker() {
        if (notificationUpdateJob?.isActive == true) return
        notificationUpdateJob = lifecycleScope.launch {
            while (isActive) {
                delay(2000L)
                if (engines.isEmpty()) {
                    checkIdleShutdown()
                    break
                }
                refreshNotification()
            }
        }
    }

    private fun checkIdleShutdown() {
        if (engines.isEmpty()) {
            notificationUpdateJob?.cancel()
            releaseLocks()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            refreshNotification()
        }
    }

    private fun refreshNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val states = _runtimeStates.value.values.filter { it.status.isActive }
        val activeCount = states.size
        val totalKbps = states.sumOf { it.currentBitrateKbps }
        val thermal = app.thermalMonitor.snapshot.value

        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopAllPending = PendingIntent.getService(
            this,
            101,
            Intent(this, StreamManagerService::class.java).apply {
                action = ACTION_STOP_ALL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (activeCount == 1) {
            "Decoder Stream • 1 Live Channel"
        } else {
            "Decoder Stream • $activeCount Live Channels"
        }

        val detail = buildString {
            append("${totalKbps} kbps total")
            if (thermal.batteryTempC > 0f) {
                append(" • ${"%.1f".format(thermal.batteryTempC)}°C (${thermal.level.label})")
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_stream)
            .setContentTitle(title)
            .setContentText(detail)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop All", stopAllPending)
            .build()
    }

    private fun acquireLocks() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DecoderStream::BroadcastWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        if (wifiLock == null && app.repository.settings.value.keepWifiHighPerf) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "DecoderStream::WifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        wakeLock = null

        try {
            wifiLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        wifiLock = null
    }

    override fun onDestroy() {
        notificationUpdateJob?.cancel()
        thermalJob?.cancel()
        engines.values.forEach { it.stop("Service destroyed") }
        engines.clear()
        releaseLocks()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "decoder_stream_live_channel"
        private const val NOTIFICATION_ID = 7001

        private const val ACTION_START_STREAM = "com.deardecoder.decoderstream.START_STREAM"
        private const val ACTION_STOP_STREAM = "com.deardecoder.decoderstream.STOP_STREAM"
        private const val ACTION_START_ALL = "com.deardecoder.decoderstream.START_ALL"
        private const val ACTION_STOP_ALL = "com.deardecoder.decoderstream.STOP_ALL"
        private const val EXTRA_STREAM_ID = "extra_stream_id"

        private val _runtimeStates = MutableStateFlow<Map<String, StreamRuntimeState>>(emptyMap())
        val runtimeStates: StateFlow<Map<String, StreamRuntimeState>> = _runtimeStates.asStateFlow()

        private fun updateRuntimeState(state: StreamRuntimeState) {
            val mutable = _runtimeStates.value.toMutableMap()
            mutable[state.streamId] = state
            _runtimeStates.value = mutable
        }

        fun ensureNotificationChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun startStream(context: Context, streamId: String) {
            val intent = Intent(context, StreamManagerService::class.java).apply {
                action = ACTION_START_STREAM
                putExtra(EXTRA_STREAM_ID, streamId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopStream(context: Context, streamId: String) {
            val intent = Intent(context, StreamManagerService::class.java).apply {
                action = ACTION_STOP_STREAM
                putExtra(EXTRA_STREAM_ID, streamId)
            }
            context.startService(intent)
        }

        fun startAll(context: Context) {
            val intent = Intent(context, StreamManagerService::class.java).apply {
                action = ACTION_START_ALL
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAll(context: Context) {
            val intent = Intent(context, StreamManagerService::class.java).apply {
                action = ACTION_STOP_ALL
            }
            context.startService(intent)
        }
    }
}
