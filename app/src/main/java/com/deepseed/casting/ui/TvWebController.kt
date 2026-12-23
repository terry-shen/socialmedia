package com.deepseed.casting.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.deepseed.casting.data.TvConsoleEntry
import com.deepseed.casting.data.TvPageSnapshot

/**
 * 电视 WebView 的共享诊断状态。
 *
 * 电视页在首次打开后会一直保留组合（切换页签、打开设置、退后台都不会销毁），
 * 所以这里的状态可以持续被设置里的「电视页诊断」读取。页面从未打开时
 * [hasWebView] 为 false，由诊断页展示空状态。
 */
class TvDiagnosticsState {
    var hasWebView by mutableStateOf(false)
    var currentUrl by mutableStateOf("")
    var userAgent by mutableStateOf("")
    var pageSnapshot by mutableStateOf<TvPageSnapshot?>(null)
    val consoleEntries = mutableStateListOf<TvConsoleEntry>()
    var lastSubresourceError by mutableStateOf<String?>(null)
    var lastError by mutableStateOf<String?>(null)
    var timedOut by mutableStateOf(false)
    var blankWarning by mutableStateOf(false)
}

/**
 * CastingApp 与电视 WebView 之间的窄控制器。
 *
 * 用于：
 *  - 系统返回时查询/操作 WebView 历史；
 *  - 原生电台开始播放时暂停电视音频；
 *  - 设置里的电视页诊断读取状态、执行清缓存/UA 重载等操作。
 */
class TvWebController {
    val diagnostics = TvDiagnosticsState()

    var canGoBack: () -> Boolean = { false }
    var goBack: () -> Unit = {}
    var pauseMedia: () -> Unit = {}

    var refreshDiagnostics: () -> Unit = {}
    var clearCacheReload: () -> Unit = {}
    var clearSiteDataReload: () -> Unit = {}
    var useDefaultUaReload: () -> Unit = {}
    var openInBrowser: () -> Unit = {}

    fun detach() {
        canGoBack = { false }
        goBack = {}
        pauseMedia = {}
        refreshDiagnostics = {}
        clearCacheReload = {}
        clearSiteDataReload = {}
        useDefaultUaReload = {}
        openInBrowser = {}
    }
}
