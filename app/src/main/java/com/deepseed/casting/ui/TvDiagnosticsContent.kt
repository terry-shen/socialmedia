package com.deepseed.casting.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deepseed.casting.data.NativeProbeResult
import com.deepseed.casting.data.TvNetworkProbe
import kotlinx.coroutines.launch

private val PROBE_URLS = listOf(
    "https://famelack.com/",
    "https://data.famelack.com/tv/countries_metadata.json"
)

/**
 * 电视页诊断内容，由设置里的「电视页诊断」子页承载。
 */
@Composable
fun TvDiagnosticsContent(
    controller: TvWebController,
    onOpenTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diagnostics = controller.diagnostics
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var probing by remember { mutableStateOf(false) }
    var probes by remember { mutableStateOf<List<NativeProbeResult>>(emptyList()) }
    val webViewVersion = remember {
        WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.versionName}" } ?: "未知"
    }

    if (!diagnostics.hasWebView) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "尚未打开电视页",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "请先进入「电视」页加载一次，再回来查看 WebView 状态、页面快照和连接测试。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onOpenTv) {
                    Text("前往电视页")
                }
            }
        }
        return
    }

    LaunchedEffect(Unit) {
        controller.refreshDiagnostics()
    }

    val warningOrErrorEntries = diagnostics.consoleEntries.filter {
        it.level == "ERROR" || it.level == "WARNING"
    }
    val displayedConsoleEntries = if (warningOrErrorEntries.isNotEmpty()) {
        warningOrErrorEntries.takeLast(15)
    } else {
        diagnostics.consoleEntries.takeLast(15)
    }
    val pageSnapshot = diagnostics.pageSnapshot

    fun reportText(): String = buildString {
        appendLine("声视界电视页诊断")
        appendLine("WebView: $webViewVersion")
        appendLine("Android API: ${Build.VERSION.SDK_INT}")
        appendLine("UA: ${diagnostics.userAgent}")
        appendLine("当前 URL: ${diagnostics.currentUrl}")
        appendLine("最近错误: ${diagnostics.lastError ?: "无"}")
        appendLine("子资源错误: ${diagnostics.lastSubresourceError ?: "无"}")
        appendLine("加载超时: ${diagnostics.timedOut}")
        appendLine("空白提示: ${diagnostics.blankWarning}")
        appendLine("页面快照: ${pageSnapshot ?: "暂无"}")
        appendLine("控制台消息 (${diagnostics.consoleEntries.size}):")
        diagnostics.consoleEntries.forEach { entry ->
            appendLine("[${entry.level}] ${entry.message} (${entry.source}:${entry.line})")
        }
        appendLine("原生网络探测:")
        if (probes.isEmpty()) {
            appendLine("未测试")
        } else {
            probes.forEach { probe ->
                appendLine("${probe.url} -> ${probe.shortSummary()}")
            }
        }
    }

    fun copyReport() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("声视界诊断", reportText()))
        Toast.makeText(context, "诊断信息已复制", Toast.LENGTH_SHORT).show()
    }

    fun runProbes() {
        if (probing) return
        scope.launch {
            probing = true
            probes = PROBE_URLS.map { url -> TvNetworkProbe.probe(url) }
            probing = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "WebView: $webViewVersion",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Android API: ${Build.VERSION.SDK_INT}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "UA: ${diagnostics.userAgent}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "当前 URL: ${diagnostics.currentUrl}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (diagnostics.lastError != null) {
            Text(
                text = "最近错误: ${diagnostics.lastError}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (diagnostics.lastSubresourceError != null) {
            Text(
                text = "最近子资源错误: ${diagnostics.lastSubresourceError}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Text(
            text = "超时: ${diagnostics.timedOut} · 空白提示: ${diagnostics.blankWarning}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = "页面快照",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (pageSnapshot == null) {
            Text(
                text = "暂无（点击「重新读取」）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = "readyState=${pageSnapshot.readyState} · title=${pageSnapshot.title}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "html.class=${pageSnapshot.htmlClass}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "body 文本长度=${pageSnapshot.bodyTextLength} · #app-content 文本长度=${pageSnapshot.appContentTextLength}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "#app-content display=${pageSnapshot.appContentDisplay} · visibility=${pageSnapshot.appContentVisibility} · content-visibility=${pageSnapshot.appContentContentVisibility}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "viewport=${pageSnapshot.viewportHeight}px · #app-content 高度=${pageSnapshot.appContentHeight}px",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = "控制台消息 (${diagnostics.consoleEntries.size})",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (diagnostics.consoleEntries.isEmpty()) {
            Text(
                text = "暂无",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            displayedConsoleEntries.forEach { entry ->
                Text(
                    text = "[${entry.level}] ${entry.message} (${entry.source}:${entry.line})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = "原生网络探测",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (probing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (probes.isEmpty() && !probing) {
            Text(
                text = "尚未测试；会通过系统网络 GET famelack 首页和数据接口。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            probes.forEach { result ->
                Text(
                    text = "${result.url}\n${result.shortSummary()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result.ok) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { controller.refreshDiagnostics() }) { Text("重新读取") }
            TextButton(onClick = { runProbes() }, enabled = !probing) { Text("测试连接") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { copyReport() }) { Text("复制报告") }
            TextButton(onClick = { controller.openInBrowser() }) { Text("在浏览器打开") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { controller.clearCacheReload() }) { Text("清缓存重载") }
            TextButton(onClick = { controller.clearSiteDataReload() }) { Text("清除站点数据") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { controller.useDefaultUaReload() }) { Text("默认 UA 重载") }
        }
    }
}
