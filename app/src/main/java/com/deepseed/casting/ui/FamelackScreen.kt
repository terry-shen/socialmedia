package com.deepseed.casting.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.deepseed.casting.data.WebViewCompat
import com.deepseed.casting.data.TvConsoleEntry
import com.deepseed.casting.data.TvPageSnapshot
import com.deepseed.casting.FullscreenHost
import com.deepseed.casting.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private class WebViewHolder {
    var webView: WebView? = null
    var loadedUrl: String? = null
    var lastReloadKey: Int = 0
    var isLaidOut: Boolean = false
    var initialLoadStarted: Boolean = false
}

/**
 * 在 famelack.com 页面里监听媒体播放：
 *  - 原生 <video>/<audio> 的 play/ended
 *  - Video.js 播放器（含 YouTube tech）进入播放状态（.vjs-playing）
 *  - famelack 自己的播放器状态：html.video-open（手机横屏引导、竖屏固定策略依赖它）
 * 一旦开始播放就通知原生层进入全屏（隐藏系统栏与 App 栏）。
 */
private const val MEDIA_HOOK_JS = """
(function() {
  if (window.__castWaveHooked) return;
  window.__castWaveHooked = true;
  function reportPlayback(kind) {
    try {
      if (window.CastingBridge) window.CastingBridge.onMediaPlayback(kind);
    } catch (e) {}
  }
  function reportEnded(kind) {
    try {
      if (window.CastingBridge) window.CastingBridge.onMediaEnded(kind);
    } catch (e) {}
  }
  function injectOverrideStyle() {
    try {
      if (document.getElementById('castwave-orientation-override')) return;
      var style = document.createElement('style');
      style.id = 'castwave-orientation-override';
      // famelack 的手机页在横屏时用媒体查询显示方向引导并隐藏 #app-content。
      // 部分 WebView 会在竖屏时也把 (orientation: landscape) 判成 true，
      // 导致竖屏也出现 "Turn your phone upright to continue"。这里覆盖掉该引导。
      style.textContent = 'html.is-phone:not(.video-open) .rotate-overlay{display:none !important;} html.is-phone:not(.video-open) #app-content{visibility:visible !important;content-visibility:visible !important;}';
      (document.head || document.documentElement).appendChild(style);
    } catch (e) {}
  }
  injectOverrideStyle();
  document.addEventListener('play', function(e) {
    var el = e.target;
    var tag = el && el.tagName ? el.tagName.toLowerCase() : '';
    if (tag === 'video' || tag === 'audio') reportPlayback(tag);
  }, true);
  document.addEventListener('ended', function(e) {
    var el = e.target;
    var tag = el && el.tagName ? el.tagName.toLowerCase() : '';
    if (tag === 'video' || tag === 'audio') reportEnded('media');
  }, true);
  var wasPlaying = false;
  function checkVideoJs() {
    try {
      var playing = document.querySelector('.video-js.vjs-playing, .vjs-playing') !== null;
      if (playing && !wasPlaying) reportPlayback('videojs');
      wasPlaying = playing;
    } catch (e) {}
  }
  var videoOpenWas = false;
  function checkVideoOpen() {
    try {
      var open = document.documentElement.classList.contains('video-open');
      if (open && !videoOpenWas) reportPlayback('video-open');
      else if (!open && videoOpenWas) reportEnded('video-open-closed');
      videoOpenWas = open;
    } catch (e) {}
  }
  function checkAll() {
    checkVideoJs();
    checkVideoOpen();
    injectOverrideStyle();
  }
  try {
    var observer = new MutationObserver(checkAll);
    observer.observe(document.documentElement || document, {
      subtree: true,
      childList: true,
      attributes: true,
      attributeFilter: ['class']
    });
  } catch (e) {}
  checkAll();
})();
"""

private const val VPN_LINK_TEXT = "魔法/VPN"
private const val VPN_LINK_URL = "https://www.xmrth.lol/auth/register?code=aukx"

/** 暂停当前电视网页里的媒体，用于原生电台接管播放时做音频互斥。 */
private const val PAUSE_TV_MEDIA_JS = """
(function() {
  function pauseMedia(root) {
    if (!root) return;
    try {
      var nodes = root.querySelectorAll('video,audio');
      for (var i = 0; i < nodes.length; i++) {
        try { nodes[i].pause(); } catch (e) {}
      }
    } catch (e) {}
    try {
      var all = root.querySelectorAll('*');
      for (var j = 0; j < all.length; j++) {
        if (all[j].shadowRoot) pauseMedia(all[j].shadowRoot);
      }
    } catch (e) {}
  }
  pauseMedia(document);
  try {
    var player = document.querySelector('live-video-player');
    var state = player && player.store ? player.store.state : null;
    if (state) {
      if (typeof state.pause === 'function') state.pause();
      if (state.playback && typeof state.playback.pause === 'function') state.playback.pause();
    }
  } catch (e) {}
  try {
    var yt = document.querySelector('iframe#youtube-player');
    if (yt && yt.contentWindow) {
      yt.contentWindow.postMessage(JSON.stringify({
        event: 'command', func: 'pauseVideo', args: []
      }), '*');
    }
  } catch (e) {}
})();
"""

/** 读取页面是否真的渲染出了内容；用于诊断“加载完成但空白”的情况。 */
private const val PAGE_SNAPSHOT_JS = """
(function() {
  try {
    var body = document.body;
    var app = document.querySelector('#app-content');
    var style = app ? window.getComputedStyle(app) : null;
    return JSON.stringify({
      readyState: document.readyState || '',
      title: document.title || '',
      htmlClass: document.documentElement ? document.documentElement.className : '',
      bodyTextLength: body ? (body.innerText || '').trim().length : 0,
      appContentTextLength: app ? (app.innerText || '').trim().length : 0,
      appContentDisplay: style ? style.display : '',
      appContentVisibility: style ? style.visibility : '',
      appContentContentVisibility: style ? (style.contentVisibility || '') : '',
      viewportHeight: Math.round(window.innerHeight || 0),
      appContentHeight: app ? Math.round(app.getBoundingClientRect().height) : 0
    });
  } catch (e) {
    return JSON.stringify({readyState: 'error', title: String(e)});
  }
})();
"""

private suspend fun evaluatePageSnapshot(webView: WebView): TvPageSnapshot? =
    suspendCancellableCoroutine { continuation ->
        try {
            webView.evaluateJavascript(PAGE_SNAPSHOT_JS) { raw ->
                if (continuation.isActive) {
                    continuation.resume(TvPageSnapshot.fromJavascriptResult(raw))
                }
            }
        } catch (t: Throwable) {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FamelackScreen(
    startUrl: String,
    reloadKey: Int,
    host: FullscreenHost,
    controller: TvWebController,
    active: Boolean,
    onPlaybackStarted: (String) -> Unit,
    onPlaybackEnded: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnPlaybackStarted by rememberUpdatedState(onPlaybackStarted)
    val currentOnPlaybackEnded by rememberUpdatedState(onPlaybackEnded)
    val currentHost by rememberUpdatedState(host)
    val currentStartUrl by rememberUpdatedState(startUrl)
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var timedOut by remember { mutableStateOf(false) }
    var loadAttempt by remember { mutableStateOf(0) }
    var pageFinishedTick by remember { mutableStateOf(0) }
    var pageSnapshot by remember { mutableStateOf<TvPageSnapshot?>(null) }
    var blankWarning by remember { mutableStateOf(false) }
    var mainPageLoaded by remember { mutableStateOf(false) }
    var showNetworkPrompt by remember { mutableStateOf(false) }
    var networkPromptShown by remember { mutableStateOf(false) }
    var lastSubresourceError by remember { mutableStateOf<String?>(null) }
    var currentUserAgent by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf(startUrl) }
    val consoleEntries = controller.diagnostics.consoleEntries
    val scope = rememberCoroutineScope()
    val holder = remember { WebViewHolder() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    LaunchedEffect(loading, error, loadAttempt) {
        if (loading && error == null) {
            timedOut = false
            delay(20_000)
            if (loading && error == null) {
                timedOut = true
            }
        }
    }

    // 页面显示完成后仍可能一片空白（常见于脚本未执行/内容被隐藏）。
    // 在加载完成后轮询 DOM 文本长度，空白时给出可操作提示，内容出现后自动恢复。
    LaunchedEffect(pageFinishedTick) {
        if (pageFinishedTick == 0) return@LaunchedEffect
        delay(6_000)
        repeat(12) {
            if (error != null || loading) return@LaunchedEffect
            val webView = holder.webView ?: return@LaunchedEffect
            val snapshot = evaluatePageSnapshot(webView)
            if (snapshot != null) {
                pageSnapshot = snapshot
                blankWarning = snapshot.isBlank
                if (!snapshot.isBlank) {
                    mainPageLoaded = true
                    return@LaunchedEffect
                }
            }
            delay(3_000)
        }
    }

    val refreshPageSnapshot: () -> Unit = {
        scope.launch {
            holder.webView?.let { webView ->
                pageSnapshot = evaluatePageSnapshot(webView)
            }
        }
    }

    val openCurrentInBrowser: () -> Unit = {
        val target = currentUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: startUrl
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        } catch (e: Exception) {
            // 没有可用的浏览器时保持当前页面
        }
    }

    val clearCacheAndReload: () -> Unit = {
        holder.webView?.clearCache(true)
        error = null
        timedOut = false
        blankWarning = false
        pageSnapshot = null
        loading = true
        loadAttempt += 1
        holder.webView?.reload()
    }

    val clearSiteDataAndReload: () -> Unit = {
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        holder.webView?.clearCache(true)
        error = null
        timedOut = false
        blankWarning = false
        pageSnapshot = null
        loading = true
        loadAttempt += 1
        holder.webView?.reload()
    }

    val useDefaultUaAndReload: () -> Unit = {
        val defaultUa = WebSettings.getDefaultUserAgent(context)
        holder.webView?.settings?.userAgentString = defaultUa
        currentUserAgent = defaultUa
        error = null
        timedOut = false
        blankWarning = false
        pageSnapshot = null
        loading = true
        loadAttempt += 1
        holder.webView?.reload()
    }

    DisposableEffect(controller) {
        controller.canGoBack = { holder.webView?.canGoBack() == true }
        controller.goBack = { holder.webView?.goBack() }
        controller.pauseMedia = {
            holder.webView?.evaluateJavascript(PAUSE_TV_MEDIA_JS, null)
        }
        controller.refreshDiagnostics = { refreshPageSnapshot() }
        controller.clearCacheReload = clearCacheAndReload
        controller.clearSiteDataReload = clearSiteDataAndReload
        controller.useDefaultUaReload = useDefaultUaAndReload
        controller.openInBrowser = openCurrentInBrowser
        onDispose {
            controller.detach()
            controller.diagnostics.hasWebView = false
        }
    }

    LaunchedEffect(
        currentUrl,
        currentUserAgent,
        pageSnapshot,
        lastSubresourceError,
        error,
        timedOut,
        blankWarning
    ) {
        val diagnostics = controller.diagnostics
        diagnostics.currentUrl = currentUrl
        diagnostics.userAgent = currentUserAgent
        diagnostics.pageSnapshot = pageSnapshot
        diagnostics.lastSubresourceError = lastSubresourceError
        diagnostics.lastError = error
        diagnostics.timedOut = timedOut
        diagnostics.blankWarning = blankWarning
    }

    // 主页面初次加载失败时给出一次“魔法上网”提示；失败尝试在重试/重新加载时重新武装。
    LaunchedEffect(active, error, timedOut, blankWarning, mainPageLoaded) {
        val failed = !mainPageLoaded && (error != null || timedOut || blankWarning)
        if (failed && active) {
            if (!networkPromptShown) {
                networkPromptShown = true
                showNetworkPrompt = true
            }
        } else if (!failed) {
            networkPromptShown = false
            showNetworkPrompt = false
        }
    }

    Box(modifier = modifier.then(if (active) Modifier.background(Color.Black) else Modifier)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    val compatibleUa = WebViewCompat.chromeMobileUserAgent(
                        WebSettings.getDefaultUserAgent(ctx)
                    )
                    settings.userAgentString = compatibleUa
                    currentUserAgent = compatibleUa
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setSupportZoom(false)
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.setSafeBrowsingEnabled(true)

                    val debuggable =
                        (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                    WebView.setWebContentsDebuggingEnabled(debuggable)

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(object : Any() {
                        @JavascriptInterface
                        fun onMediaPlayback(kind: String?) {
                            mainHandler.post { currentOnPlaybackStarted(kind ?: "") }
                        }

                        @JavascriptInterface
                        fun onMediaEnded(kind: String?) {
                            mainHandler.post { currentOnPlaybackEnded(kind ?: "media") }
                        }
                    }, "CastingBridge")

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: Bitmap?
                        ) {
                            loading = true
                            error = null
                            timedOut = false
                            blankWarning = false
                            pageSnapshot = null
                            pageFinishedTick = 0
                            lastSubresourceError = null
                            consoleEntries.clear()
                            loadAttempt += 1
                            if (url != null) currentUrl = url
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            timedOut = false
                            if (url != null) currentUrl = url
                            pageFinishedTick += 1
                            view?.evaluateJavascript(MEDIA_HOOK_JS, null)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            webError: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loading = false
                                timedOut = false
                                blankWarning = false
                                pageSnapshot = null
                                error = "无法加载页面：${webError?.description ?: "网络错误"}"
                            } else {
                                lastSubresourceError =
                                    "${request?.url} · ${webError?.description ?: "加载失败"}"
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loading = false
                                timedOut = false
                                blankWarning = false
                                pageSnapshot = null
                                error = "服务器返回错误 HTTP ${errorResponse?.statusCode ?: ""}"
                            } else {
                                lastSubresourceError =
                                    "HTTP ${errorResponse?.statusCode ?: ""} · ${request?.url}"
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase()
                            if (scheme == "http" || scheme == "https") return false
                            return try {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                true
                            } catch (e: Exception) {
                                true
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (error == null) loading = newProgress < 100
                        }

                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage == null) return true
                            val level = consoleMessage.messageLevel()
                            consoleEntries.add(
                                TvConsoleEntry(
                                    level = level.name,
                                    message = consoleMessage.message().orEmpty(),
                                    source = consoleMessage.sourceId().orEmpty(),
                                    line = consoleMessage.lineNumber()
                                )
                            )
                            while (consoleEntries.size > 80) {
                                consoleEntries.removeAt(0)
                            }
                            return true
                        }

                        override fun onShowCustomView(
                            view: View?,
                            callback: WebChromeClient.CustomViewCallback?
                        ) {
                            if (view != null && callback != null) {
                                currentHost.showCustomView(view, callback)
                            } else {
                                callback?.onCustomViewHidden()
                            }
                        }

                        override fun onHideCustomView() {
                            currentHost.hideCustomView()
                        }
                    }

                    holder.webView = this
                    holder.loadedUrl = startUrl
                    holder.lastReloadKey = reloadKey
                    currentUrl = startUrl

                    // 重要：不要在 WebView 还是 0×0 时 loadUrl。
                    // WebView 在未完成布局时加载页面，Chromium 会把 CSS 视口高度
                    //（vh/svh/dvh 及 html{height:100%} 的基准）计算成 0，
                    // 页面虽然 DOM 完整、innerHeight 正常，但整页高度链坍缩成 0，
                    // 视觉上只剩 body 背景色。必须等实际尺寸大于 0 后再加载。
                    val loadWhenLaidOut = {
                        if (!holder.initialLoadStarted && holder.webView === this &&
                            width > 0 && height > 0
                        ) {
                            holder.initialLoadStarted = true
                            holder.isLaidOut = true
                            val url = currentStartUrl
                            holder.loadedUrl = url
                            currentUrl = url
                            controller.diagnostics.hasWebView = true
                            loadUrl(url)
                        }
                    }
                    addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                        override fun onLayoutChange(
                            v: View?,
                            left: Int,
                            top: Int,
                            right: Int,
                            bottom: Int,
                            oldLeft: Int,
                            oldTop: Int,
                            oldRight: Int,
                            oldBottom: Int
                        ) {
                            loadWhenLaidOut()
                            if (holder.initialLoadStarted) {
                                v?.removeOnLayoutChangeListener(this)
                            }
                        }
                    })
                    post { loadWhenLaidOut() }
                }
            },
            update = { webView ->
                webView.importantForAccessibility = if (active) {
                    View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                } else {
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            },
            onRelease = { webView ->
                if (currentHost.customViewVisible.value) {
                    currentHost.hideCustomView()
                }
                holder.webView = null
                webView.stopLoading()
                webView.removeJavascriptInterface("CastingBridge")
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.destroy()
            }
        )

        val timeoutMessage = if (timedOut) {
            "页面加载超时（20 秒）。如果无法访问 famelack.com，请先开启系统 VPN/魔法上网后重试，或使用浏览器打开。"
        } else {
            null
        }
        val blankMessage = if (blankWarning) {
            "页面加载完成，但没有显示内容。请检查网络（可能需要开启系统 VPN/魔法上网）、清缓存重试，或在浏览器打开。"
        } else {
            null
        }
        val displayedError = error ?: timeoutMessage ?: blankMessage

        if (active && loading && displayedError == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (active && displayedError != null) {
            FamelackErrorPane(
                message = displayedError,
                url = currentUrl,
                onRetry = {
                    error = null
                    timedOut = false
                    blankWarning = false
                    pageSnapshot = null
                    loading = true
                    loadAttempt += 1
                    holder.webView?.reload()
                },
                onOpenExternal = openCurrentInBrowser,
                onClearCache = clearCacheAndReload
            )
        }
    }

    LaunchedEffect(startUrl) {
        if (!holder.isLaidOut) return@LaunchedEffect
        val webView = holder.webView ?: return@LaunchedEffect
        if (holder.loadedUrl != startUrl) {
            holder.loadedUrl = startUrl
            error = null
            timedOut = false
            mainPageLoaded = false
            networkPromptShown = false
            showNetworkPrompt = false
            loading = true
            webView.loadUrl(startUrl)
        }
    }

    LaunchedEffect(reloadKey) {
        if (!holder.isLaidOut) return@LaunchedEffect
        val webView = holder.webView ?: return@LaunchedEffect
        if (holder.lastReloadKey != reloadKey) {
            holder.lastReloadKey = reloadKey
            if (reloadKey != 0) {
                error = null
                timedOut = false
                loading = true
                webView.reload()
            }
        }
    }

    BackHandler(enabled = active && showNetworkPrompt) {
        showNetworkPrompt = false
    }

    if (active && showNetworkPrompt) {
        AlertDialog(
            onDismissRequest = { showNetworkPrompt = false },
            title = { Text("看电视需要魔法上网") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "无法加载 Famelack 主页面。看电视需要能访问 famelack.com 的网络环境，请先在系统里开启 VPN/魔法上网（本 App 不再内置 WebView 代理设置），然后重试。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VpnLinkText()
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showNetworkPrompt = false
                    error = null
                    timedOut = false
                    blankWarning = false
                    pageSnapshot = null
                    loading = true
                    loadAttempt += 1
                    holder.webView?.reload()
                }) {
                    Text("重试")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { openNetworkSettings(context) }) {
                        Text("打开系统设置")
                    }
                    TextButton(onClick = { showNetworkPrompt = false }) {
                        Text("关闭")
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun FamelackErrorPane(
    message: String,
    url: String,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
    onClearCache: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_error_outline),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "无法打开 Famelack",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("重试")
                }
                OutlinedButton(
                    onClick = onOpenExternal,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("在浏览器打开")
                }
            }
            if (onClearCache != null) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClearCache) {
                        Text("清缓存重试")
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "如果手机浏览器能打开而这里一直白屏，通常是当前网络无法访问 famelack.com。请在系统里开启 VPN/魔法上网后重试，或在浏览器打开。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            VpnLinkText()
        }
    }
}

@Composable
private fun VpnLinkText() {
    val context = LocalContext.current
    Text(
        text = VPN_LINK_TEXT,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier.clickable {
            openExternalUrl(context, VPN_LINK_URL)
        }
    )
}

private fun openExternalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
    }
}

private fun openNetworkSettings(context: Context) {
    try {
        context.startActivity(Intent(AndroidSettings.ACTION_WIRELESS_SETTINGS))
    } catch (e: Exception) {
        try {
            context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(context, "无法打开系统网络设置", Toast.LENGTH_SHORT).show()
        }
    }
}
