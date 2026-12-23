package com.deepseed.casting.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.deepseed.casting.FullscreenHost
import com.deepseed.casting.R

private class WebViewHolder {
    var webView: WebView? = null
    var loadedUrl: String? = null
    var lastReloadKey: Int = 0
    var suspendedByLifecycle: Boolean = false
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

/** 电视退到后台时先尽力暂停现有媒体；随后页面会被 about:blank 卸载。 */
private const val PAUSE_PAGE_FOR_BACKGROUND_JS = """
(function() {
  try {
    var nodes = document.querySelectorAll('video,audio');
    for (var i = 0; i < nodes.length; i++) {
      try { nodes[i].pause(); } catch (e) {}
    }
  } catch (e) {}
  try {
    if (window.CastingBridge) window.CastingBridge.onMediaEnded('video-open-closed');
  } catch (e) {}
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FamelackScreen(
    startUrl: String,
    reloadKey: Int,
    host: FullscreenHost,
    onPlaybackStarted: (String) -> Unit,
    onPlaybackEnded: (String) -> Unit,
    onSuspended: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnPlaybackStarted by rememberUpdatedState(onPlaybackStarted)
    val currentOnPlaybackEnded by rememberUpdatedState(onPlaybackEnded)
    val currentOnSuspended by rememberUpdatedState(onSuspended)
    val currentHost by rememberUpdatedState(host)
    val currentStartUrl by rememberUpdatedState(startUrl)
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(startUrl) }
    val holder = remember { WebViewHolder() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val lifecycleOwner = context as? LifecycleOwner

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!holder.suspendedByLifecycle) {
                        holder.suspendedByLifecycle = true
                        val webView = holder.webView
                        if (webView != null) {
                            webView.evaluateJavascript(PAUSE_PAGE_FOR_BACKGROUND_JS, null)
                            currentHost.hideCustomView()
                            webView.onPause()
                            webView.pauseTimers()
                            webView.loadUrl("about:blank")
                        }
                        currentOnSuspended()
                    }
                }

                Lifecycle.Event.ON_START -> {
                    if (holder.suspendedByLifecycle) {
                        holder.suspendedByLifecycle = false
                        val webView = holder.webView
                        if (webView != null) {
                            webView.resumeTimers()
                            webView.onResume()
                            holder.loadedUrl = currentStartUrl
                            currentUrl = currentStartUrl
                            error = null
                            loading = true
                            webView.loadUrl(currentStartUrl)
                        }
                    }
                }

                else -> {}
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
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
                            if (url != null) currentUrl = url
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            if (url != null) currentUrl = url
                            view?.evaluateJavascript(MEDIA_HOOK_JS, null)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            webError: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loading = false
                                error = "无法加载页面：${webError?.description ?: "网络错误"}"
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loading = false
                                error = "服务器返回错误 HTTP ${errorResponse?.statusCode ?: ""}"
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
                    loadUrl(startUrl)
                }
            },
            update = { },
            onRelease = { webView ->
                if (currentHost.customViewVisible.value) {
                    currentHost.hideCustomView()
                }
                holder.suspendedByLifecycle = false
                holder.webView = null
                webView.stopLoading()
                webView.removeJavascriptInterface("CastingBridge")
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.destroy()
            }
        )

        if (loading && error == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.primary
            )
        }

        val errorMessage = error
        if (errorMessage != null) {
            FamelackErrorPane(
                message = errorMessage,
                url = currentUrl,
                onRetry = {
                    error = null
                    loading = true
                    holder.webView?.reload()
                },
                onOpenExternal = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                    } catch (e: Exception) {
                        // 没有可用的浏览器时保持当前页面
                    }
                }
            )
        }
    }

    LaunchedEffect(startUrl) {
        val webView = holder.webView ?: return@LaunchedEffect
        if (holder.loadedUrl != startUrl) {
            holder.loadedUrl = startUrl
            error = null
            loading = true
            webView.loadUrl(startUrl)
        }
    }

    LaunchedEffect(reloadKey) {
        val webView = holder.webView ?: return@LaunchedEffect
        if (holder.lastReloadKey != reloadKey) {
            holder.lastReloadKey = reloadKey
            if (reloadKey != 0) {
                error = null
                loading = true
                webView.reload()
            }
        }
    }
}

@Composable
private fun FamelackErrorPane(
    message: String,
    url: String,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit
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
            Spacer(Modifier.height(14.dp))
            Text(
                text = "如果一直无法访问，请在右上角「设置」里更换 Famelack 页面地址，或检查当前网络是否允许访问 famelack.com。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
