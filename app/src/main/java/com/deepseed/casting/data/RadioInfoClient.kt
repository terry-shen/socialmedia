package com.deepseed.casting.data

import java.io.IOException
import java.net.URLEncoder

/** 调用 radioinfo.duckdns.org 的搜索接口并解析结果。 */
class RadioInfoClient {
    fun search(baseUrl: String, query: String): List<ParsedStation> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val base = baseUrl.trim().trimEnd('/')
        if (!StationRepository.isHttpUrl(base)) {
            throw IOException("RadioInfo 地址无效：$baseUrl")
        }
        val url = "$base/search?name=" + URLEncoder.encode(q, Charsets.UTF_8.name())
        val html = SimpleHttp.get(
            urlText = url,
            accept = "text/html,application/xhtml+xml",
            headers = mapOf(
                "HX-Request" to "true",
                "HX-Target" to "results"
            )
        )
        return RadioInfoParser.parse(html)
    }
}
