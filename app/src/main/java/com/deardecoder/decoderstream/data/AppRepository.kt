package com.deardecoder.decoderstream.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.deardecoder.decoderstream.model.AppSettings
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.model.StreamHistoryEntry
import com.deardecoder.decoderstream.model.StreamSourceType
import com.deardecoder.decoderstream.model.VideoItem
import com.deardecoder.decoderstream.model.VideoPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class AppRepository(
    private val context: Context,
    val secureKeyStore: SecureKeyStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val dataDir = File(context.filesDir, "decoder_stream_store").apply { mkdirs() }
    private val thumbDir = File(context.filesDir, "video_thumbs").apply { mkdirs() }

    private val videosFile = File(dataDir, "videos.json")
    private val playlistsFile = File(dataDir, "playlists.json")
    private val streamsFile = File(dataDir, "streams.json")
    private val historyFile = File(dataDir, "history.json")
    private val settingsFile = File(dataDir, "settings.json")

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _playlists = MutableStateFlow<List<VideoPlaylist>>(emptyList())
    val playlists: StateFlow<List<VideoPlaylist>> = _playlists.asStateFlow()

    private val _streams = MutableStateFlow<List<StreamConfig>>(emptyList())
    val streams: StateFlow<List<StreamConfig>> = _streams.asStateFlow()

    private val _history = MutableStateFlow<List<StreamHistoryEntry>>(emptyList())
    val history: StateFlow<List<StreamHistoryEntry>> = _history.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        loadAllFromDisk()
    }

    private fun loadAllFromDisk() {
        _videos.value = readJson(videosFile) ?: emptyList()
        _playlists.value = readJson(playlistsFile) ?: emptyList()
        _streams.value = readJson(streamsFile) ?: emptyList()
        _history.value = readJson(historyFile) ?: emptyList()
        _settings.value = readJson(settingsFile) ?: AppSettings()
    }

    private inline fun <reified T> readJson(file: File): T? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString<T>(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    private inline fun <reified T> writeJson(file: File, value: T) {
        try {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(value))
            if (!tmp.renameTo(file)) {
                file.writeText(json.encodeToString(value))
                tmp.delete()
            }
        } catch (_: Exception) {
            // Ignored on disk error
        }
    }

    /**
     * Takes a persistent SAF read permission and extracts real metadata & thumbnail from the gallery video.
     */
    suspend fun importVideoUri(uri: Uri): VideoItem? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers grant temporary permission only; continue if readable.
        }

        val uriStr = uri.toString()
        _videos.value.firstOrNull { it.uriString == uriStr }?.let { return@withContext it }

        var displayName = "Video_${System.currentTimeMillis() % 10000}.mp4"
        var sizeBytes = 0L

        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    displayName = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        val id = UUID.randomUUID().toString()
        var thumbPath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }

            val frame = retriever.getFrameAtTime(
                minOf(durationMs * 1000L / 4L, 1_500_000L),
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (frame != null) {
                val thumbFile = File(thumbDir, "$id.jpg")
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
                frame.recycle()
                thumbPath = thumbFile.absolutePath
            }
        } catch (_: Exception) {
            // Keep partial metadata if retriever fails on unusual container
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val item = VideoItem(
            id = id,
            uriString = uriStr,
            title = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            thumbnailPath = thumbPath
        )

        val updated = listOf(item) + _videos.value
        _videos.value = updated
        writeJson(videosFile, updated)
        item
    }

    fun hasReadAccess(uriString: String): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun deleteVideo(videoId: String) {
        val target = _videos.value.firstOrNull { it.id == videoId }
        target?.thumbnailPath?.let { File(it).delete() }

        val updatedVideos = _videos.value.filterNot { it.id == videoId }
        _videos.value = updatedVideos
        writeJson(videosFile, updatedVideos)

        // Remove references from playlists
        val updatedPlaylists = _playlists.value.map { pl ->
            pl.copy(videoIds = pl.videoIds.filterNot { it == videoId })
        }
        _playlists.value = updatedPlaylists
        writeJson(playlistsFile, updatedPlaylists)
    }

    fun savePlaylist(playlist: VideoPlaylist) {
        val current = _playlists.value.toMutableList()
        val idx = current.indexOfFirst { it.id == playlist.id }
        if (idx >= 0) {
            current[idx] = playlist
        } else {
            current.add(0, playlist)
        }
        _playlists.value = current
        writeJson(playlistsFile, current)
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _playlists.value.filterNot { it.id == playlistId }
        _playlists.value = updated
        writeJson(playlistsFile, updated)
    }

    fun saveStreamConfig(config: StreamConfig, rawStreamKey: String?) {
        val current = _streams.value.toMutableList()
        val idx = current.indexOfFirst { it.id == config.id }
        if (idx >= 0) {
            current[idx] = config
        } else {
            current.add(0, config)
        }
        _streams.value = current
        writeJson(streamsFile, current)

        if (rawStreamKey != null && rawStreamKey.isNotBlank()) {
            secureKeyStore.saveStreamKey(config.id, rawStreamKey)
        }
    }

    fun deleteStreamConfig(streamId: String) {
        val updated = _streams.value.filterNot { it.id == streamId }
        _streams.value = updated
        writeJson(streamsFile, updated)
        secureKeyStore.deleteStreamKey(streamId)
    }

    fun resolvePlaylistItems(config: StreamConfig): List<VideoItem> {
        val allVideos = _videos.value.associateBy { it.id }
        return when (config.sourceType) {
            StreamSourceType.SINGLE_VIDEO -> {
                config.videoId?.let { allVideos[it] }?.let { listOf(it) } ?: emptyList()
            }
            StreamSourceType.PLAYLIST -> {
                val playlist = _playlists.value.firstOrNull { it.id == config.playlistId }
                playlist?.videoIds?.mapNotNull { allVideos[it] } ?: emptyList()
            }
        }
    }

    fun resolveSourceLabel(config: StreamConfig): String {
        return when (config.sourceType) {
            StreamSourceType.SINGLE_VIDEO -> {
                _videos.value.firstOrNull { it.id == config.videoId }?.title ?: "No video selected"
            }
            StreamSourceType.PLAYLIST -> {
                val pl = _playlists.value.firstOrNull { it.id == config.playlistId }
                if (pl != null) "Playlist: ${pl.name} (${pl.videoIds.size})" else "No playlist selected"
            }
        }
    }

    fun addHistoryEntry(entry: StreamHistoryEntry) {
        val updated = (listOf(entry) + _history.value).take(200)
        _history.value = updated
        writeJson(historyFile, updated)
    }

    fun clearHistory() {
        _history.value = emptyList()
        writeJson(historyFile, emptyList<StreamHistoryEntry>())
    }

    fun updateSettings(settings: AppSettings) {
        _settings.value = settings
        writeJson(settingsFile, settings)
    }
}
