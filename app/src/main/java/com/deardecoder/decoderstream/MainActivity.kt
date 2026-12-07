package com.deardecoder.decoderstream

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deardecoder.decoderstream.model.StreamConfig
import com.deardecoder.decoderstream.ui.MainViewModel
import com.deardecoder.decoderstream.ui.screens.DashboardScreen
import com.deardecoder.decoderstream.ui.screens.HistoryScreen
import com.deardecoder.decoderstream.ui.screens.LibraryScreen
import com.deardecoder.decoderstream.ui.screens.SettingsScreen
import com.deardecoder.decoderstream.ui.screens.StreamEditorDialog
import com.deardecoder.decoderstream.ui.screens.StreamsScreen
import com.deardecoder.decoderstream.ui.theme.AmoledColors
import com.deardecoder.decoderstream.ui.theme.DecoderStreamTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        setContent {
            DecoderStreamTheme {
                DecoderStreamRoot(
                    viewModel = viewModel,
                    needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                )
            }
        }
    }
}

private enum class NavDestination(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Rounded.Dashboard),
    LIBRARY("Library", Icons.Rounded.VideoLibrary),
    STREAMS("Streams", Icons.Rounded.Sensors),
    HISTORY("History", Icons.Rounded.History),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
private fun DecoderStreamRoot(
    viewModel: MainViewModel,
    needsNotificationPermission: Boolean
) {
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val streams by viewModel.streams.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val runtimeStates by viewModel.runtimeStates.collectAsStateWithLifecycle()
    val thermal by viewModel.thermal.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(NavDestination.DASHBOARD) }
    var editingStream by remember { mutableStateOf<StreamConfig?>(null) }
    var creatingStream by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Request POST_NOTIFICATIONS permission on Android 13+ for persistent foreground service notification
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(needsNotificationPermission) {
        if (needsNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Persistent SAF multi-video gallery document picker
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importVideoUris(uris)
        }
    }

    val launchVideoPicker = {
        videoPickerLauncher.launch(arrayOf("video/*"))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.PureBlack),
        containerColor = AmoledColors.PureBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = AmoledColors.SurfaceCard,
                tonalElevation = 0.dp
            ) {
                NavDestination.entries.forEach { dest ->
                    val selected = currentTab == dest
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = dest },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AmoledColors.IndigoBright,
                            selectedTextColor = AmoledColors.IndigoBright,
                            unselectedIconColor = AmoledColors.TextMuted,
                            unselectedTextColor = AmoledColors.TextMuted,
                            indicatorColor = AmoledColors.IndigoMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(targetState = currentTab, label = "mainTabTransition") { tab ->
                when (tab) {
                    NavDestination.DASHBOARD -> DashboardScreen(
                        streams = streams,
                        runtimeStates = runtimeStates,
                        videoCount = videos.size,
                        playlistCount = playlists.size,
                        thermal = thermal,
                        resolveSourceLabel = viewModel::resolveSourceLabel,
                        onStartAll = viewModel::startAllStreams,
                        onStopAll = viewModel::stopAllStreams,
                        onStartStream = viewModel::startStream,
                        onStopStream = viewModel::stopStream,
                        onCreateStream = { creatingStream = true },
                        onImportVideos = launchVideoPicker,
                        onOpenStreamsTab = { currentTab = NavDestination.STREAMS }
                    )
                    NavDestination.LIBRARY -> LibraryScreen(
                        videos = videos,
                        playlists = playlists,
                        onImportVideos = launchVideoPicker,
                        onDeleteVideo = viewModel::deleteVideo,
                        onSavePlaylist = viewModel::savePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist
                    )
                    NavDestination.STREAMS -> StreamsScreen(
                        streams = streams,
                        runtimeStates = runtimeStates,
                        resolveSourceLabel = viewModel::resolveSourceLabel,
                        getMaskedKey = viewModel::getMaskedKey,
                        onStartAll = viewModel::startAllStreams,
                        onStopAll = viewModel::stopAllStreams,
                        onStartStream = viewModel::startStream,
                        onStopStream = viewModel::stopStream,
                        onCreateStream = { creatingStream = true },
                        onEditStream = { editingStream = it },
                        onDeleteStream = viewModel::deleteStream
                    )
                    NavDestination.HISTORY -> HistoryScreen(
                        history = history,
                        onClearHistory = viewModel::clearHistory
                    )
                    NavDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        thermal = thermal,
                        onUpdateSettings = viewModel::updateSettings
                    )
                }
            }
        }
    }

    if (creatingStream || editingStream != null) {
        val target = editingStream
        StreamEditorDialog(
            existing = target,
            existingDecryptedKey = target?.let { viewModel.getDecryptedKey(it.id) } ?: "",
            defaultIngestUrl = settings.defaultIngestUrl,
            videos = videos,
            playlists = playlists,
            onDismiss = {
                creatingStream = false
                editingStream = null
            },
            onSave = { config, key ->
                viewModel.saveStream(config, key)
                creatingStream = false
                editingStream = null
            }
        )
    }
}
