package com.deepseed.casting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.deepseed.casting.R
import com.deepseed.casting.data.Station
import com.deepseed.casting.player.PlaybackSnapshot

@Composable
fun RadioContent(
    twoPane: Boolean,
    stations: List<Station>,
    totalCount: Int,
    favoriteCount: Int,
    currentStation: Station?,
    playback: PlaybackSnapshot,
    player: Player?,
    onStationTap: (Station) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteRequest: (Station) -> Unit,
    onTogglePlay: () -> Unit,
    onRetry: () -> Unit,
    onGoDiscover: () -> Unit,
    onGoImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (twoPane) {
        Row(modifier) {
            RadioListPane(
                stations = stations,
                totalCount = totalCount,
                favoriteCount = favoriteCount,
                currentStation = currentStation,
                isPlaying = playback.isPlaying && playback.stationId == currentStation?.id,
                onStationTap = onStationTap,
                onToggleFavorite = onToggleFavorite,
                onDeleteRequest = onDeleteRequest,
                onGoDiscover = onGoDiscover,
                onGoImport = onGoImport,
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
            )
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            Box(
                Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
            ) {
                if (currentStation == null) {
                    PanePlaceholder(Modifier.fillMaxSize())
                } else {
                    NowPlayingScreen(
                        station = currentStation,
                        playback = playback,
                        player = player,
                        onTogglePlay = onTogglePlay,
                        onRetry = onRetry,
                        onToggleFavorite = { onToggleFavorite(currentStation.id) },
                        onDeleteRequest = { onDeleteRequest(currentStation) },
                        onBack = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    } else {
        RadioListPane(
            stations = stations,
            totalCount = totalCount,
            favoriteCount = favoriteCount,
            currentStation = currentStation,
            isPlaying = playback.isPlaying && playback.stationId == currentStation?.id,
            onStationTap = onStationTap,
            onToggleFavorite = onToggleFavorite,
            onDeleteRequest = onDeleteRequest,
            onGoDiscover = onGoDiscover,
            onGoImport = onGoImport,
            modifier = modifier
        )
    }
}

@Composable
private fun RadioListPane(
    stations: List<Station>,
    totalCount: Int,
    favoriteCount: Int,
    currentStation: Station?,
    isPlaying: Boolean,
    onStationTap: (Station) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteRequest: (Station) -> Unit,
    onGoDiscover: () -> Unit,
    onGoImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "全部 $totalCount 个电台",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (favoriteCount > 0) {
                Pill(
                    text = "$favoriteCount 个收藏已置顶",
                    icon = R.drawable.ic_star,
                    container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    content = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        if (stations.isEmpty()) {
            EmptyLibrary(
                onGoDiscover = onGoDiscover,
                onGoImport = onGoImport,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = stations, key = { it.id }) { station ->
                    StationRow(
                        station = station,
                        isCurrent = station.id == currentStation?.id,
                        isPlaying = isPlaying,
                        onClick = { onStationTap(station) },
                        onToggleFavorite = { onToggleFavorite(station.id) },
                        onDelete = { onDeleteRequest(station) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    onGoDiscover: () -> Unit,
    onGoImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_radio),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "还没有电台",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "粘贴一段 M3U / EXTINF 文本，或搜索 radioinfo.duckdns.org，把广播源加进你的列表。收藏的电台会自动排在最前面。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onGoDiscover,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("搜索并添加电台")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onGoImport,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_import),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("粘贴广播源文本")
        }
    }
}

@Composable
private fun PanePlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(98.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "选择一个电台开始收听",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "在左侧点选频道。收藏、删除和全屏播放都可以在播放面板与列表里操作。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun NowPlayingScreen(
    station: Station,
    playback: PlaybackSnapshot,
    player: Player?,
    onTogglePlay: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteRequest: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val accent = artworkColors(station.name).first()
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = 0.28f),
                    Color(0xFF101722),
                    MaterialTheme.colorScheme.background
                )
            )
        )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (onBack != null) 8.dp else 20.dp,
                        end = 8.dp,
                        top = 8.dp,
                        bottom = 4.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "返回",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = nowPlayingLabel(playback),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDeleteRequest) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "删除当前电台",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (playback.hasVideo) {
                    VideoSurface(
                        player = player,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AudioArtwork(
                        station = station,
                        playback = playback,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            PlayerControls(
                station = station,
                playback = playback,
                onTogglePlay = onTogglePlay,
                onRetry = onRetry,
                onToggleFavorite = onToggleFavorite,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun AudioArtwork(
    station: Station,
    playback: PlaybackSnapshot,
    modifier: Modifier = Modifier
) {
    val colors = artworkColors(station.name)
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val compact = maxHeight < 300.dp
        val artSize = minOf(
            maxWidth * 0.46f,
            maxHeight * if (compact) 0.58f else 0.48f
        ).coerceIn(72.dp, 204.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(artSize + 44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    colors.first().copy(alpha = 0.18f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(artSize * 0.24f))
                        .background(Brush.linearGradient(colors)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = station.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        color = Color(0xCC0B0F14),
                        fontWeight = FontWeight.Black,
                        fontSize = (artSize.value * 0.42f).sp
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 18.dp))
            Text(
                text = station.name,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!compact) {
                val subtitle = stationSubtitle(station)
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(14.dp))
                EqualizerBars(
                    playing = playback.isPlaying,
                    barColor = colors.first()
                )
            }
        }
    }
}

@Composable
private fun PlayerControls(
    station: Station,
    playback: PlaybackSnapshot,
    onTogglePlay: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (playback.isBuffering && playback.error == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "正在缓冲…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        val error = playback.error
        if (error != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_error_outline),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = onRetry) {
                        Text("重试", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(54.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (station.favorite) R.drawable.ic_star else R.drawable.ic_star_border
                    ),
                    contentDescription = if (station.favorite) "取消收藏" else "收藏并置顶",
                    tint = if (station.favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
            val showPause = playback.error == null && playback.wantPlaying
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (showPause) R.drawable.ic_pause else R.drawable.ic_play
                    ),
                    contentDescription = if (showPause) "暂停" else "播放",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoSurface(
    player: Player?,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                setBackgroundColor(android.graphics.Color.BLACK)
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
        },
        onRelease = { view ->
            view.player = null
        }
    )
}
