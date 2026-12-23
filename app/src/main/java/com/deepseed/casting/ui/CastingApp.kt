package com.deepseed.casting.ui

import android.Manifest
import android.app.Activity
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.deepseed.casting.AppViewModel
import com.deepseed.casting.FullscreenHost
import com.deepseed.casting.data.Station
import com.deepseed.casting.data.StationRepository
import com.deepseed.casting.player.TvPlaybackService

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
    var webVideoOpen by remember { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.MENU) }
    var webReloadKey by remember { mutableIntStateOf(0) }
    var deleteTarget by remember { mutableStateOf<Station?>(null) }
    var discoverQuery by rememberSaveable { mutableStateOf("") }
    var tvVisited by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val tvController = remember { TvWebController() }
    val context = LocalContext.current
    val activity = context as? Activity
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

    val onTogglePlay: () -> Unit = {
        if (!playback.isPlaying) requestNotificationPermissionIfNeeded()
        viewModel.togglePlayPause()
    }

    val widthDp = LocalConfiguration.current.screenWidthDp
    val useRail = widthDp >= 600
    val twoPane = widthDp >= 840
    val showingNowPlaying = !twoPane && showNowPlaying && currentStation != null
    val tvVisible = tab == AppTab.TV && !settingsOpen && !showingNowPlaying
    val tvOnTop = tvVisible && !customViewVisible
    val immersive = showingNowPlaying

    LaunchedEffect(immersive) {
        host.setComposeImmersive(immersive)
    }
    DisposableEffect(Unit) {
        onDispose {
            host.setComposeImmersive(false)
            host.setWebVideoOpen(false)
            TvPlaybackService.stop(context)
        }
    }
    LaunchedEffect(webVideoOpen, tvVisible) {
        host.setWebVideoOpen(webVideoOpen && tvVisible)
    }
    LaunchedEffect(currentStation?.id) {
        if (currentStation == null && showNowPlaying) showNowPlaying = false
    }
    LaunchedEffect(twoPane) {
        if (twoPane) showNowPlaying = false
    }
    LaunchedEffect(tab) {
        if (tab == AppTab.TV) tvVisited = true
    }
    // 原生电台开始播放时暂停电视音频，但保留电视页面与 WebView 状态。
    LaunchedEffect(playback.isPlaying) {
        if (playback.isPlaying) {
            tvController.pauseMedia()
            TvPlaybackService.stop(context)
        }
    }

    BackHandler(enabled = !settingsOpen && showingNowPlaying) {
        showNowPlaying = false
    }
    BackHandler(
        enabled = !settingsOpen && tvOnTop && !showExitConfirm
    ) {
        if (tvController.canGoBack()) {
            tvController.goBack()
        } else {
            showExitConfirm = true
        }
    }

    fun selectTab(next: AppTab) {
        if (next == tab) return
        if (next == AppTab.TV) tvVisited = true
        tab = next
    }

    fun openSettings(page: SettingsPage) {
        settingsPage = page
        settingsOpen = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 主界面始终保持组合：电视页切走后不能被销毁，否则 WebView 历史/页面会丢。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(Modifier.fillMaxSize()) {
                if (useRail) {
                    AppNavigationRail(
                        tab = tab,
                        onSelect = { next -> selectTab(next) }
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (tvVisited) {
                            FamelackScreen(
                                startUrl = settings.famelackUrl,
                                reloadKey = webReloadKey,
                                host = host,
                                controller = tvController,
                                active = tvOnTop,
                                onPlaybackStarted = { kind ->
                                    // 电视开始出声时暂停原生电台；不再由播放事件自动进入全屏。
                                    viewModel.pausePlayback()
                                    if (kind == "video-open") webVideoOpen = true
                                    requestNotificationPermissionIfNeeded()
                                    TvPlaybackService.start(context)
                                },
                                onPlaybackEnded = { kind ->
                                    when (kind) {
                                        "video-open-closed" -> {
                                            webVideoOpen = false
                                            TvPlaybackService.stop(context)
                                        }
                                        "media" -> {
                                            if (!webVideoOpen) TvPlaybackService.stop(context)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (tab != AppTab.TV) {
                            Box(Modifier.fillMaxSize()) {
                                // 电视 WebView 仍在下层播放；这一层阻止触摸穿透到它。
                                PointerBlocker()
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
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
                                            onGoDiscover = { selectTab(AppTab.DISCOVER) },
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
                                                onDismissSelection = {
                                                    viewModel.dismissDiscoverDialog()
                                                },
                                                onReopenSelection = {
                                                    viewModel.reopenDiscoverDialog()
                                                },
                                                onOpenRadio = { selectTab(AppTab.RADIO) },
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .widthIn(max = 780.dp)
                                                    .fillMaxWidth()
                                            )
                                        }

                                        AppTab.TV -> Unit
                                    }
                                }
                            }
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
                    if (!useRail) {
                        AppBottomBar(
                            tab = tab,
                            onSelect = { next -> selectTab(next) }
                        )
                    }
                }
            }
        }

        if (settingsOpen) {
            Box(Modifier.fillMaxSize()) {
                PointerBlocker()
                SettingsScreen(
                    settings = settings,
                    page = settingsPage,
                    tvController = tvController,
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
                        selectTab(AppTab.RADIO)
                    },
                    onOpenTv = {
                        settingsOpen = false
                        settingsPage = SettingsPage.MENU
                        tvVisited = true
                        selectTab(AppTab.TV)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        val routeStation = currentStation
        if (showingNowPlaying && routeStation != null) {
            Box(Modifier.fillMaxSize()) {
                PointerBlocker()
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
            }
        }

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

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                title = { Text("退出声视界？") },
                text = { Text("已到达电视页面最开始的位置。确定退出应用吗？") },
                confirmButton = {
                    TextButton(onClick = {
                        showExitConfirm = false
                        TvPlaybackService.stop(context)
                        activity?.finishAndRemoveTask() ?: activity?.finish()
                    }) {
                        Text("退出", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }) {
                        Text("继续浏览")
                    }
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            )
        }
    }
}

/**
 * 放在仍会播放的电视 WebView 上方、其他页面下方。它只拦截没有被上层页面
 * 消费的触摸，避免用户点击空白区域时误触下层 WebView。
 */
@Composable
private fun PointerBlocker(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
    )
}
