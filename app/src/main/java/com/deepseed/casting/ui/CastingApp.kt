package com.deepseed.casting.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.deepseed.casting.AppViewModel
import com.deepseed.casting.FullscreenHost
import com.deepseed.casting.data.Station
import com.deepseed.casting.data.StationRepository

@Composable
fun CastingApp(
    viewModel: AppViewModel,
    host: FullscreenHost
) {
    val allStations by viewModel.stations.collectAsState()
    val playback by viewModel.playback.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val discover by viewModel.discover.collectAsState()
    val player by viewModel.player.collectAsState()
    val customViewVisible by host.customViewVisible.collectAsState()

    val sortedStations = remember(allStations) { StationRepository.sortStations(allStations) }
    val currentStation = remember(allStations, playback.stationId) {
        allStations.firstOrNull { it.id == playback.stationId }
    }

    var tab by rememberSaveable { mutableStateOf(AppTab.RADIO) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var webFullscreen by remember { mutableStateOf(false) }
    var webVideoOpen by remember { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.MENU) }
    var webReloadKey by remember { mutableIntStateOf(0) }
    var deleteTarget by remember { mutableStateOf<Station?>(null) }
    var discoverQuery by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            notificationPermissionRequested
        ) {
            return
        }
        notificationPermissionRequested = true
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openSettings(page: SettingsPage) {
        webFullscreen = false
        webVideoOpen = false
        settingsPage = page
        settingsOpen = true
    }

    val onTogglePlay: () -> Unit = {
        if (!playback.isPlaying) requestNotificationPermissionIfNeeded()
        viewModel.togglePlayPause()
    }

    val widthDp = LocalConfiguration.current.screenWidthDp
    val useRail = widthDp >= 600
    val twoPane = widthDp >= 840
    val showingNowPlaying = !twoPane && showNowPlaying && currentStation != null
    val chromeHidden = webFullscreen
    val immersive = showingNowPlaying || webFullscreen

    LaunchedEffect(immersive) {
        host.setComposeImmersive(immersive)
    }
    DisposableEffect(Unit) {
        onDispose {
            host.setComposeImmersive(false)
            host.setWebVideoOpen(false)
        }
    }
    LaunchedEffect(webVideoOpen) {
        host.setWebVideoOpen(webVideoOpen)
    }
    LaunchedEffect(currentStation?.id) {
        if (currentStation == null && showNowPlaying) showNowPlaying = false
    }
    LaunchedEffect(twoPane) {
        if (twoPane) showNowPlaying = false
    }
    LaunchedEffect(tab) {
        if (tab != AppTab.TV) {
            webFullscreen = false
            webVideoOpen = false
        }
    }

    BackHandler(enabled = !settingsOpen && webFullscreen && !customViewVisible) {
        webFullscreen = false
    }
    BackHandler(enabled = !settingsOpen && showingNowPlaying) {
        showNowPlaying = false
    }

    if (settingsOpen) {
        SettingsScreen(
            settings = settings,
            page = settingsPage,
            onPageChange = { settingsPage = it },
            onClose = {
                settingsOpen = false
                settingsPage = SettingsPage.MENU
            },
            onSave = { famelackUrl, radioInfoUrl ->
                viewModel.updateSettings(famelackUrl, radioInfoUrl)
            },
            onAdd = { parsed -> viewModel.addParsed(parsed) },
            onFetchRemote = { url -> viewModel.fetchRemoteText(url) },
            onOpenRadio = {
                settingsOpen = false
                settingsPage = SettingsPage.MENU
                tab = AppTab.RADIO
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        val target = deleteTarget
        if (target != null) {
            AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除电台") },
            text = {
                Text(
                    if (playback.stationId == target.id) {
                        "确定要从列表中删除「${target.name}」吗？当前正在播放的频道会停止播放。"
                    } else {
                        "确定要从列表中删除「${target.name}」吗？"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val wasCurrent = playback.stationId == target.id
                    viewModel.deleteStation(target.id)
                    deleteTarget = null
                    if (wasCurrent) showNowPlaying = false
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("取消")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            )
        }

        val routeStation = currentStation
        if (!twoPane && showNowPlaying && routeStation != null) {
            NowPlayingScreen(
                station = routeStation,
                playback = playback,
                player = player,
                onTogglePlay = onTogglePlay,
                onRetry = viewModel::retryPlayback,
                onToggleFavorite = { viewModel.toggleFavorite(routeStation.id) },
                onDeleteRequest = { deleteTarget = routeStation },
                onBack = { showNowPlaying = false },
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Row(Modifier.fillMaxSize()) {
                    if (useRail && !chromeHidden) {
                        AppNavigationRail(
                            tab = tab,
                            onSelect = { next ->
                                if (next != tab) {
                                    webFullscreen = false
                                    webVideoOpen = false
                                    tab = next
                                }
                            }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (!chromeHidden) {
                            AppHeader(
                                title = tab.title,
                                subtitle = tab.subtitle,
                                onSettings = { openSettings(SettingsPage.MENU) },
                                onRefresh = if (tab == AppTab.TV) {
                                    { webReloadKey += 1 }
                                } else {
                                    null
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (tab) {
                                AppTab.RADIO -> RadioContent(
                                    twoPane = twoPane,
                                    stations = sortedStations,
                                    totalCount = allStations.size,
                                    favoriteCount = allStations.count { it.favorite },
                                    currentStation = currentStation,
                                    playback = playback,
                                    player = player,
                                    onStationTap = { station ->
                                        requestNotificationPermissionIfNeeded()
                                        viewModel.onStationTap(station)
                                        if (!twoPane) showNowPlaying = true
                                    },
                                    onToggleFavorite = { id ->
                                        viewModel.toggleFavorite(id)
                                    },
                                    onDeleteRequest = { station ->
                                        deleteTarget = station
                                    },
                                    onTogglePlay = onTogglePlay,
                                    onRetry = viewModel::retryPlayback,
                                    onGoDiscover = { tab = AppTab.DISCOVER },
                                    onGoImport = { openSettings(SettingsPage.IMPORT) },
                                    modifier = Modifier.fillMaxSize()
                                )

                                AppTab.DISCOVER -> Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    DiscoverScreen(
                                        query = discoverQuery,
                                        onQueryChange = { discoverQuery = it },
                                        state = discover,
                                        baseUrl = settings.radioInfoUrl,
                                        onSearch = { q -> viewModel.searchRadioInfo(q) },
                                        onAddSelected = { keys ->
                                            viewModel.addSelectedDiscoverStations(keys)
                                        },
                                        onDismissSelection = { viewModel.dismissDiscoverDialog() },
                                        onReopenSelection = { viewModel.reopenDiscoverDialog() },
                                        onOpenRadio = { tab = AppTab.RADIO },
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .widthIn(max = 780.dp)
                                            .fillMaxWidth()
                                    )
                                }

                                AppTab.TV -> FamelackScreen(
                                    startUrl = settings.famelackUrl,
                                    reloadKey = webReloadKey,
                                    host = host,
                                    onPlaybackStarted = { kind ->
                                        viewModel.pausePlayback()
                                        webFullscreen = true
                                        if (kind == "video-open") webVideoOpen = true
                                    },
                                    onPlaybackEnded = { kind ->
                                        webFullscreen = false
                                        if (kind == "video-open-closed") webVideoOpen = false
                                    },
                                    onSuspended = {
                                        webFullscreen = false
                                        webVideoOpen = false
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        if (!twoPane && tab != AppTab.TV &&
                            currentStation != null && !showNowPlaying
                        ) {
                            MiniPlayer(
                                station = currentStation,
                                playback = playback,
                                onOpen = { showNowPlaying = true },
                                onTogglePlay = onTogglePlay,
                                onToggleFavorite = {
                                    viewModel.toggleFavorite(currentStation.id)
                                }
                            )
                        }
                        if (!useRail && !chromeHidden) {
                            AppBottomBar(
                                tab = tab,
                                onSelect = { next ->
                                if (next != tab) {
                                    webFullscreen = false
                                    webVideoOpen = false
                                    tab = next
                                }
                                }
                            )
                        }
                    }
                }
            }
            if (webFullscreen) {
                ExitFullscreenButton(
                    onClick = { webFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(12.dp)
                )
            }
        }
    }
    }
}
