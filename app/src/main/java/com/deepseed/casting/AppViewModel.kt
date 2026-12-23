package com.deepseed.casting

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.deepseed.casting.data.AddSummary
import com.deepseed.casting.data.AppSettings
import com.deepseed.casting.data.AppSettingsStore
import com.deepseed.casting.data.DiscoverCandidate
import com.deepseed.casting.data.DiscoverSelection
import com.deepseed.casting.data.HttpStatusException
import com.deepseed.casting.data.ParsedStation
import com.deepseed.casting.data.RadioInfoClient
import com.deepseed.casting.data.SharedPrefsStationStore
import com.deepseed.casting.data.SimpleHttp
import com.deepseed.casting.data.Station
import com.deepseed.casting.data.StationRepository
import com.deepseed.casting.player.PlaybackController
import com.deepseed.casting.player.PlaybackSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface DiscoverState {
    data object Idle : DiscoverState
    data class Loading(val query: String) : DiscoverState
    data class Success(
        val query: String,
        val total: Int,
        val candidates: List<DiscoverCandidate>,
        val duplicateCount: Int,
        val invalidCount: Int,
        val dialogOpen: Boolean,
        val lastSummary: AddSummary? = null
    ) : DiscoverState

    data class Error(val query: String, val message: String) : DiscoverState
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StationRepository(SharedPrefsStationStore(application))
    private val settingsStore = AppSettingsStore(application)
    private val playbackController = PlaybackController(application)
    private val radioInfoClient = RadioInfoClient()

    val stations: StateFlow<List<Station>> = repository.stations
    val settings: StateFlow<AppSettings> = settingsStore.settings
    val playback: StateFlow<PlaybackSnapshot> = playbackController.state
    val player: StateFlow<Player?> = playbackController.player

    private val _discover = MutableStateFlow<DiscoverState>(DiscoverState.Idle)
    val discover: StateFlow<DiscoverState> = _discover.asStateFlow()
    private var searchJob: Job? = null

    /** 列表项点击：开始播放。同一频道点击时只负责恢复/重试，打开播放页由界面处理。 */
    fun onStationTap(station: Station) {
        val snapshot = playback.value
        if (snapshot.stationId == station.id) {
            if (snapshot.error != null) {
                playbackController.retry()
            } else if (!snapshot.isPlaying) {
                playbackController.toggle()
            }
        } else {
            playbackController.playStation(station)
        }
    }

    fun togglePlayPause() = playbackController.toggle()
    fun pausePlayback() = playbackController.pause()
    fun retryPlayback() = playbackController.retry()
    fun stopPlayback() = playbackController.stop()

    fun toggleFavorite(id: String) {
        repository.toggleFavorite(id)
    }

    fun deleteStation(id: String) {
        if (playback.value.stationId == id) playbackController.stop()
        repository.remove(id)
    }

    fun addParsed(stations: List<ParsedStation>): AddSummary = repository.addAll(stations)

    fun updateSettings(famelackUrl: String, radioInfoUrl: String) {
        settingsStore.update(famelackUrl, radioInfoUrl)
    }

    fun resetSettings() = settingsStore.reset()

    /** 第一步：只搜索并生成候选/选择弹窗，不修改电台列表。 */
    fun searchRadioInfo(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        _discover.value = DiscoverState.Loading(q)
        val baseUrl = settings.value.radioInfoUrl
        searchJob = viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    radioInfoClient.search(baseUrl, q)
                }
                val classification = DiscoverSelection.classify(
                    incoming = parsed,
                    existingUrls = repository.stations.value.map { it.url }
                )
                _discover.value = DiscoverState.Success(
                    query = q,
                    total = parsed.size,
                    candidates = classification.candidates,
                    duplicateCount = classification.duplicateCount,
                    invalidCount = classification.invalidCount,
                    dialogOpen = classification.candidates.isNotEmpty()
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                _discover.value = DiscoverState.Error(q, friendlyMessage(t))
            }
        }
    }

    fun clearDiscover() {
        searchJob?.cancel()
        _discover.value = DiscoverState.Idle
    }

    /**
     * 第二步：只把弹窗中勾选的电台交给仓库。repository.addAll 会基于最新列表再做一次
     * 规范化 URL 唯一性检查，避免搜索结果生成后列表又被别处修改时重复添加。
     */
    fun addSelectedDiscoverStations(selectedKeys: Set<String>): AddSummary? {
        val current = _discover.value as? DiscoverState.Success ?: return null
        val selected = DiscoverSelection.selectedStations(current.candidates, selectedKeys)
        if (selected.isEmpty()) return null
        val summary = repository.addAll(selected)
        val reclassified = DiscoverSelection.classify(
            incoming = current.candidates.map { it.station },
            existingUrls = repository.stations.value.map { it.url }
        )
        _discover.value = current.copy(
            candidates = reclassified.candidates,
            dialogOpen = false,
            lastSummary = summary
        )
        return summary
    }

    /** 取消/关闭弹窗，不添加任何电台。 */
    fun dismissDiscoverDialog() {
        val current = _discover.value as? DiscoverState.Success ?: return
        if (current.dialogOpen) {
            _discover.value = current.copy(dialogOpen = false)
        }
    }

    /** 重新打开结果弹窗，继续选择尚未添加的电台。 */
    fun reopenDiscoverDialog() {
        val current = _discover.value as? DiscoverState.Success ?: return
        if (current.candidates.any { !it.alreadyInLibrary }) {
            _discover.value = current.copy(dialogOpen = true)
        }
    }

    /** 供「从网络地址导入」使用：拉取文本（M3U / PLS / 列表），再由界面自动解析。 */
    suspend fun fetchRemoteText(url: String): Result<String> {
        val clean = url.trim()
        if (!StationRepository.isHttpUrl(clean)) {
            return Result.failure(IOException("请输入以 http:// 或 https:// 开头的地址"))
        }
        return withContext(Dispatchers.IO) {
            runCatching { SimpleHttp.get(clean) }
        }
    }

    private fun friendlyMessage(t: Throwable): String = when (t) {
        is HttpStatusException ->
            "搜索服务返回 HTTP ${t.status}，请稍后重试"
        is UnknownHostException ->
            "无法解析搜索服务域名，请检查网络或在设置中修改地址"
        is SocketTimeoutException ->
            "连接搜索服务超时，请检查网络后重试"
        is IOException ->
            t.message?.takeIf { it.isNotBlank() } ?: "网络请求失败，请稍后重试"
        else ->
            "搜索失败：${t.message ?: t.javaClass.simpleName}"
    }

    override fun onCleared() {
        searchJob?.cancel()
        playbackController.release()
        super.onCleared()
    }
}
