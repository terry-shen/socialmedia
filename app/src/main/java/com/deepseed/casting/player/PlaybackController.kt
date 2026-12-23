package com.deepseed.casting.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.deepseed.casting.data.Station
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlaybackSnapshot(
    val stationId: String? = null,
    val isPlaying: Boolean = false,
    /** 用户希望播放（playWhenReady），在缓冲阶段也可能为 true。 */
    val wantPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasVideo: Boolean = false,
    val error: String? = null
)

/**
 * 广播播放客户端：通过 MediaController 控制 [PlaybackService] 里的 ExoPlayer。
 * 播放器生命周期归服务所有，这里只负责 UI 状态同步与命令转发；Activity 退出不会停止播放。
 */
class PlaybackController(context: Context) {
    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private var pendingStation: Station? = null
    private var released = false

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            _state.update { it.copy(wantPlaying = playWhenReady) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _state.update { it.copy(stationId = mediaItem?.mediaId) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val hasVideo = tracks.groups.any { group ->
                group.type == C.TRACK_TYPE_VIDEO && group.isSupported
            }
            _state.update { it.copy(hasVideo = hasVideo) }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.height > 0 || videoSize.width > 0) {
                _state.update { it.copy(hasVideo = true) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    error = friendlyError(error),
                    isBuffering = false,
                    isPlaying = false
                )
            }
        }
    }

    private val controllerFuture = MediaController.Builder(
        appContext,
        SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
    ).buildAsync()

    init {
        controllerFuture.addListener({
            val mediaController = try {
                controllerFuture.get()
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        error = "播放器服务连接失败",
                        isPlaying = false,
                        isBuffering = false
                    )
                }
                return@addListener
            }
            if (released) {
                mediaController.release()
                return@addListener
            }
            controller = mediaController
            _player.value = mediaController
            mediaController.addListener(listener)
            val pending = pendingStation
            if (pending != null) {
                pendingStation = null
                playNow(mediaController, pending)
            } else {
                syncFrom(mediaController)
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun playStation(station: Station) {
        _state.value = PlaybackSnapshot(
            stationId = station.id,
            wantPlaying = true,
            isBuffering = true
        )
        val mediaController = controller
        if (mediaController == null) {
            pendingStation = station
        } else {
            playNow(mediaController, station)
        }
    }

    fun toggle() {
        val mediaController = controller ?: return
        if (_state.value.error != null) {
            retry()
            return
        }
        if (mediaController.isPlaying || mediaController.playWhenReady) {
            mediaController.pause()
        } else {
            if (mediaController.playbackState == Player.STATE_ENDED) mediaController.seekTo(0)
            mediaController.play()
        }
    }

    fun pause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying || mediaController.playWhenReady) mediaController.pause()
    }

    fun retry() {
        val mediaController = controller ?: return
        if (mediaController.currentMediaItem == null) return
        _state.update { it.copy(error = null, isBuffering = true) }
        mediaController.prepare()
        mediaController.play()
    }

    fun stop() {
        controller?.let { mediaController ->
            mediaController.stop()
            mediaController.clearMediaItems()
        }
        pendingStation = null
        _state.value = PlaybackSnapshot()
    }

    fun release() {
        released = true
        controller?.let { mediaController ->
            mediaController.removeListener(listener)
            mediaController.release()
        }
        controller = null
        pendingStation = null
        _player.value = null
    }

    private fun playNow(mediaController: MediaController, station: Station) {
        val subtitle = listOf(station.group, station.country, station.language)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(subtitle)
            .build()
        val item = MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(station.url)
            .setMediaMetadata(metadata)
            .build()
        mediaController.setMediaItem(item)
        mediaController.prepare()
        mediaController.play()
    }

    private fun syncFrom(mediaController: MediaController) {
        _state.value = PlaybackSnapshot(
            stationId = mediaController.currentMediaItem?.mediaId,
            isPlaying = mediaController.isPlaying,
            wantPlaying = mediaController.playWhenReady,
            isBuffering = mediaController.playbackState == Player.STATE_BUFFERING,
            hasVideo = mediaController.currentTracks.groups.any { group ->
                group.type == C.TRACK_TYPE_VIDEO && group.isSupported
            },
            error = mediaController.playerError?.let { friendlyError(it) }
        )
    }

    private fun friendlyError(error: PlaybackException): String {
        val detail = error.errorCodeName
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "网络连接失败（$detail）"
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "服务器拒绝访问或流地址失效（$detail）"
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
                "读取流失败（$detail）"
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                "流格式不受支持（$detail）"
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "解码失败（$detail）"
            else -> "播放失败（$detail）"
        }
    }
}
