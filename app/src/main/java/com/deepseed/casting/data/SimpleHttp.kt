package com.deepseed.casting.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

class HttpStatusException(val status: Int) : IOException("服务器返回 HTTP $status")

/** 仅依赖 JDK 的小型 GET 客户端，方便在 JVM 单测和 Android 真机上复用。 */
object SimpleHttp {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 CastWave/1.0"

    fun get(
        urlText: String,
        accept: String = "*/*",
        timeoutMs: Int = 15000,
        headers: Map<String, String> = emptyMap()
    ): String {
        val url = URL(urlText)
        val protocol = url.protocol.lowercase()
        if (protocol != "http" && protocol != "https") {
            throw IOException("不支持的地址协议：$protocol")
        }
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", accept)
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            headers.forEach { (key, value) -> conn.setRequestProperty(key, value) }

            val code = conn.responseCode
            if (code !in 200..299) {
                conn.errorStream?.close()
                throw HttpStatusException(code)
            }
            var input: InputStream = conn.inputStream
            if (conn.contentEncoding?.lowercase()?.contains("gzip") == true) {
                input = GZIPInputStream(input)
            }
            val bytes = input.use { readLimited(it) }
            return String(bytes, charsetOf(conn.contentType))
        } finally {
            conn.disconnect()
        }
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_BYTES) throw IOException("内容过大，无法导入")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun charsetOf(contentType: String?): Charset {
        if (contentType != null) {
            val match = Regex("""charset\s*=\s*["']?([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE)
                .find(contentType)
            if (match != null) {
                return try {
                    Charset.forName(match.groupValues[1])
                } catch (e: Exception) {
                    Charsets.UTF_8
                }
            }
        }
        return Charsets.UTF_8
    }
}
