package com.deardecoder.decoderstream.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deardecoder.decoderstream.DecoderStreamApp
import com.deardecoder.decoderstream.model.AppSettings
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.StreamHistoryEntry
import com.deardecoder.decoderstream.model.StreamRuntimeState
import com.deardecoder.decoderstream.model.ThermalSnapshot
import com.deardecoder.decoderstream.model.VideoItem
import com.deardecoder.decoderstream.model.VideoPlaylist
import com.deardecoder.decoderstream.service.StreamManagerService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DecoderStreamApp
    private val repo = app.repository

    val videos: StateFlow<List<VideoItem>> = repo.videos
    val playlists: StateFlow<List<VideoPlaylist>> = repo.playlists
    val streams: StateFlow<List<StreamConfig>> = repo.streams
    val history: StateFlow<List<StreamHistoryEntry>> = repo.history
    val settings: StateFlow<AppSettings> = repo.settings
    val runtimeStates: StateFlow<Map<String, StreamRuntimeState>> = StreamManagerService.runtimeStates
    val thermal: StateFlow<ThermalSnapshot> = app.thermalMonitor.snapshot

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun importVideoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var imported = 0
            uris.forEach { uri ->
                if (repo.importVideoUri(uri) != null) imported++
            }
            if (imported > 0) {
                _messages.emit("Imported $imported video${if (imported > 1) "s" else ""} with persistent permission")
            }
        }
    }

    fun deleteVideo(videoId: String) {
        repo.deleteVideo(videoId)
        _messages.tryEmit("Removed video from library")
    }

    fun savePlaylist(playlist: VideoPlaylist) {
        repo.savePlaylist(playlist)
        _messages.tryEmit("Saved playlist \"${playlist.name}\"")
    }

    fun deletePlaylist(playlistId: String) {
        repo.deletePlaylist(playlistId)
        _messages.tryEmit("Deleted playlist")
    }

    fun saveStream(config: StreamConfig, rawStreamKey: String?) {
        repo.saveStreamConfig(config, rawStreamKey)
        _messages.tryEmit("Saved channel \"${config.name}\"")
    }

    fun deleteStream(streamId: String) {
        StreamManagerService.stopStream(app, streamId)
        repo.deleteStreamConfig(streamId)
        _messages.tryEmit("Deleted stream channel")
    }

    fun getMaskedKey(streamId: String): String = repo.secureKeyStore.getMaskedKey(streamId)

    fun getDecryptedKey(streamId: String): String = repo.secureKeyStore.getStreamKey(streamId)

    fun hasStreamKey(streamId: String): Boolean = repo.secureKeyStore.hasStreamKey(streamId)

    fun resolveSourceLabel(config: StreamConfig): String = repo.resolveSourceLabel(config)

    fun startStream(streamId: String) {
        if (!repo.secureKeyStore.hasStreamKey(streamId)) {
            _messages.tryEmit("Add a YouTube Stream Key before starting this channel")
            return
        }
        StreamManagerService.startStream(app, streamId)
    }

    fun stopStream(streamId: String) {
        StreamManagerService.stopStream(app, streamId)
    }

    fun startAllStreams() {
        val list = streams.value
        if (list.isEmpty()) {
            _messages.tryEmit("Create at least one stream channel first")
            return
        }
        StreamManagerService.startAll(app)
        _messages.tryEmit("Starting ${list.size} stream channel${if (list.size > 1) "s" else ""}...")
    }

    fun stopAllStreams() {
        StreamManagerService.stopAll(app)
        _messages.tryEmit("Stopping all live streams")
    }

    fun clearHistory() {
        repo.clearHistory()
        _messages.tryEmit("Cleared streaming history")
    }

    fun updateSettings(newSettings: AppSettings) {
        repo.updateSettings(newSettings)
    }
}

object FormatUtils {
    fun formatDurationSec(totalSec: Long): String {
        val safe = totalSec.coerceAtLeast(0L)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
        return sdf.format(Date(epochMs))
    }
}
