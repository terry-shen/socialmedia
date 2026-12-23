package com.deepseed.casting.data

import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** 从 WebView 页面读取的 DOM 快照，用于诊断白屏/空白页。 */
data class TvPageSnapshot(
    val readyState: String = "",
    val title: String = "",
    val htmlClass: String = "",
    val bodyTextLength: Int = 0,
    val appContentTextLength: Int = 0,
    val appContentDisplay: String = "",
    val appContentVisibility: String = "",
    val appContentContentVisibility: String = "",
    val viewportHeight: Int = 0,
    val appContentHeight: Int = 0
) {
    val isBlank: Boolean
        get() = readyState == "complete" &&
            bodyTextLength < BLANK_TEXT_THRESHOLD &&
            appContentTextLength < BLANK_TEXT_THRESHOLD

    companion object {
        const val BLANK_TEXT_THRESHOLD = 20

        fun fromJavascriptResult(raw: String?): TvPageSnapshot? {
            if (raw.isNullOrBlank() || raw == "null") return null
            val decoded = runCatching { Gson().fromJson(raw, String::class.java) }.getOrNull()
            val jsonText = (decoded ?: raw).trim()
            if (!jsonText.startsWith("{")) return null
            return runCatching {
                val o = JsonParser.parseString(jsonText).asJsonObject
                TvPageSnapshot(
                    readyState = o.get("readyState")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    title = o.get("title")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    htmlClass = o.get("htmlClass")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    bodyTextLength = o.get("bodyTextLength")?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                    appContentTextLength = o.get("appContentTextLength")
                        ?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                    appContentDisplay = o.get("appContentDisplay")
                        ?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    appContentVisibility = o.get("appContentVisibility")
                        ?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    appContentContentVisibility = o.get("appContentContentVisibility")
                        ?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    viewportHeight = o.get("viewportHeight")
                        ?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                    appContentHeight = o.get("appContentHeight")
                        ?.takeUnless { it.isJsonNull }?.asInt ?: 0
                )
            }.getOrNull()
        }
    }
}

data class TvConsoleEntry(
    val level: String,
    val message: String,
    val source: String,
    val line: Int
)

data class NativeProbeResult(
    val url: String,
    val ok: Boolean,
    val status: Int?,
    val bytes: Int,
    val elapsedMs: Long,
    val error: String?
) {
    fun shortSummary(): String {
        val statusPart = status?.let { "HTTP $it" } ?: "无响应"
        return if (ok) "$statusPart · $bytes 字节 · ${elapsedMs}ms"
        else "$statusPart · ${error ?: "失败"} · ${elapsedMs}ms"
    }
}

/** 用系统网络做原生 GET，区分“网络不通”和“WebView 渲染失败”。 */
object TvNetworkProbe {
    private const val TIMEOUT_MS = 10_000

    suspend fun probe(url: String): NativeProbeResult =
        withContext(Dispatchers.IO) {
            val started = System.nanoTime()
            fun elapsed() = (System.nanoTime() - started) / 1_000_000
            try {
                val target = URL(url)
                if (target.protocol != "http" && target.protocol != "https") {
                    return@withContext NativeProbeResult(
                        url = url, ok = false, status = null, bytes = 0, elapsedMs = elapsed(),
                        error = "不支持的 URL 协议"
                    )
                }
                val conn = (target.openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 16; Mobile) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/145.0.0.0 Mobile Safari/537.36"
                    )
                    setRequestProperty("Accept", "text/html,application/json,*/*")
                }
                val code = conn.responseCode
                val stream = if (code in 200..399) conn.inputStream else conn.errorStream
                val bytes = stream?.use { readCount(it) } ?: 0
                return@withContext NativeProbeResult(
                    url = url,
                    ok = code in 200..399,
                    status = code,
                    bytes = bytes,
                    elapsedMs = elapsed(),
                    error = if (code in 200..399) null else "服务器返回 HTTP $code"
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                NativeProbeResult(
                    url = url,
                    ok = false,
                    status = null,
                    bytes = 0,
                    elapsedMs = elapsed(),
                    error = "${t.javaClass.simpleName}: ${t.message ?: "请求失败"}"
                )
            }
        }

    private fun readCount(input: InputStream): Int {
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > 2_000_000) break
        }
        return total
    }
}
