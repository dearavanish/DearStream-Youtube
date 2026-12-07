package com.deardecoder.decoderstream.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deardecoder.decoderstream.model.VideoItem
import com.deardecoder.decoderstream.model.VideoPlaylist
import com.deardecoder.decoderstream.ui.FormatUtils
import com.deardecoder.decoderstream.ui.theme.AmoledColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LibraryScreen(
    videos: List<VideoItem>,
    playlists: List<VideoPlaylist>,
    onImportVideos: () -> Unit,
    onDeleteVideo: (String) -> Unit,
    onSavePlaylist: (VideoPlaylist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPlaylist by remember { mutableStateOf<VideoPlaylist?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }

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
                    text = "Video Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AmoledColors.TextPrimary
                )
                Text(
                    text = "Persistent gallery URIs • No cloud upload",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
            }
            Button(
                onClick = {
                    if (selectedTab == 0) onImportVideos() else showCreatePlaylist = true
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Rounded.UploadFile else Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (selectedTab == 0) "Import" else "Playlist", style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Segmented Selector
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = AmoledColors.SurfaceCard,
            border = BorderStroke(1.dp, AmoledColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                SegmentTab(
                    title = "Videos (${videos.size})",
                    selected = selectedTab == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 }
                )
                SegmentTab(
                    title = "Playlists (${playlists.size})",
                    selected = selectedTab == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(targetState = selectedTab, label = "libraryTab") { tab ->
            if (tab == 0) {
                if (videos.isEmpty()) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.Movie,
                        title = "No Local Videos Imported",
                        body = "Select MP4/MOV/MKV files from your phone gallery. Decoder Stream saves persistent read permissions so streams restart cleanly after reboot.",
                        actionLabel = "Pick Gallery Videos",
                        onAction = onImportVideos
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(videos, key = { it.id }) { video ->
                            VideoCard(video = video, onDelete = { onDeleteVideo(video.id) })
                        }
                    }
                }
            } else {
                if (playlists.isEmpty()) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.PlaylistPlay,
                        title = "No Video Playlists",
                        body = "Combine multiple gallery videos into an infinite looping playlist and assign it to any live stream channel.",
                        actionLabel = "Create Playlist",
                        onAction = { showCreatePlaylist = true }
                    )
                } else {
                    val videoMap = videos.associateBy { it.id }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            PlaylistCard(
                                playlist = playlist,
                                videoMap = videoMap,
                                onEdit = { editingPlaylist = playlist },
                                onDelete = { onDeletePlaylist(playlist.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist || editingPlaylist != null) {
        PlaylistEditorDialog(
            existing = editingPlaylist,
            availableVideos = videos,
            onDismiss = {
                showCreatePlaylist = false
                editingPlaylist = null
            },
            onSave = { saved ->
                onSavePlaylist(saved)
                showCreatePlaylist = false
                editingPlaylist = null
            }
        )
    }
}

@Composable
private fun SegmentTab(
    title: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) AmoledColors.IndigoPrimary else Color.Transparent
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else AmoledColors.TextSecondary
            )
        }
    }
}

@Composable
private fun VideoCard(
    video: VideoItem,
    onDelete: () -> Unit
) {
    var thumbBitmap by remember(video.thumbnailPath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(video.thumbnailPath) {
        val path = video.thumbnailPath ?: return@LaunchedEffect
        thumbBitmap = withContext(Dispatchers.IO) {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmoledColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = AmoledColors.IndigoBright
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AmoledColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val res = if (video.width > 0 && video.height > 0) "${video.width}×${video.height}" else "Local file"
                Text(
                    text = "$res • ${FormatUtils.formatDurationMs(video.durationMs)} • ${FormatUtils.formatSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove",
                    tint = AmoledColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: VideoPlaylist,
    videoMap: Map<String, VideoItem>,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val resolvedVideos = playlist.videoIds.mapNotNull { videoMap[it] }
    val totalMs = resolvedVideos.sumOf { it.durationMs }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AmoledColors.IndigoMuted),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = AmoledColors.IndigoBright,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = AmoledColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${resolvedVideos.size} video${if (resolvedVideos.size == 1) "" else "s"} • Total ${FormatUtils.formatDurationMs(totalMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
            }

            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = AmoledColors.IndigoBright)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = AmoledColors.TextMuted)
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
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
            Icon(icon, contentDescription = null, tint = AmoledColors.IndigoBright, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = AmoledColors.TextPrimary)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = AmoledColors.TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun PlaylistEditorDialog(
    existing: VideoPlaylist?,
    availableVideos: List<VideoItem>,
    onDismiss: () -> Unit,
    onSave: (VideoPlaylist) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    val selectedIds = remember {
        mutableStateListOf<String>().apply {
            existing?.videoIds?.let { addAll(it) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmoledColors.SurfaceCard,
        title = {
            Text(
                text = if (existing == null) "New Video Playlist" else "Edit Playlist",
                style = MaterialTheme.typography.titleLarge,
                color = AmoledColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Select videos in playback order (${selectedIds.size} selected):",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
                if (availableVideos.isEmpty()) {
                    Text(
                        text = "Import videos into your Library first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmoledColors.WarningAmber
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(availableVideos, key = { it.id }) { video ->
                            val idx = selectedIds.indexOf(video.id)
                            val isSelected = idx >= 0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AmoledColors.IndigoMuted else AmoledColors.SurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isSelected) selectedIds.remove(video.id) else selectedIds.add(video.id)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) AmoledColors.IndigoBright else AmoledColors.TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isSelected) "#${idx + 1} ${video.title}" else video.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmoledColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim().ifEmpty { "Playlist ${System.currentTimeMillis() % 100}" }
                    val result = existing?.copy(name = trimmed, videoIds = selectedIds.toList())
                        ?: VideoPlaylist(name = trimmed, videoIds = selectedIds.toList())
                    onSave(result)
                },
                enabled = selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.IndigoPrimary)
            ) {
                Text("Save Playlist")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AmoledColors.TextSecondary)
            }
        }
    )
}
