package com.deepseed.casting.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * 把用户粘贴的文本解析为频道列表。支持：
 *  - M3U / EXTINF（radioinfo 的「Copy EXTINF」、常见 IPTV 列表）
 *  - PLS（[playlist] FileN / TitleN）
 *  - 纯文本「名称 + 地址」或只有地址
 *  - radio-browser 风格的 JSON 数组
 *  - radioinfo 搜索结果页 HTML
 */
object PasteTextParser {
    private val urlRegex = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)
    private val attrRegex = Regex("""([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"""")
    private val plsKeyRegex = Regex("""^(file|title)(\d+)$""")

    fun parse(raw: String): ParseResult {
        val text = raw.removePrefix("\uFEFF").trim()
        if (text.isEmpty()) return ParseResult(emptyList(), 0)

        if (text.contains("station-row", ignoreCase = true) &&
            text.contains("<tr", ignoreCase = true)
        ) {
            val stations = RadioInfoParser.parse(text)
            if (stations.isNotEmpty()) return ParseResult(stations, 0)
        }
        if (text.startsWith("[") || text.startsWith("{")) {
            val jsonResult = runCatching { parseJson(text) }.getOrNull()
            if (jsonResult != null) return jsonResult
        }
        if (text.contains("[playlist]", ignoreCase = true)) return parsePls(text)
        if (text.contains("#EXTM3U", ignoreCase = true) ||
            text.contains("#EXTINF", ignoreCase = true) ||
            text.contains("#EXTGRP", ignoreCase = true)
        ) {
            return parseM3u(text)
        }
        return parsePlain(text)
    }

    private data class Pending(
        val name: String = "",
        val group: String = "",
        val tags: String = "",
        val country: String = "",
        val language: String = "",
        val logo: String = ""
    )

    private fun parseM3u(text: String): ParseResult {
        val out = LinkedHashMap<String, ParsedStation>()
        var ignored = 0
        var pending: Pending? = null
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val upper = line.uppercase()
            when {
                upper.startsWith("#EXTINF") -> {
                    val info = line.substringAfter(':', "").trim()
                    val comma = findTitleComma(info)
                    val attrsPart = if (comma >= 0) info.substring(0, comma) else info
                    val title = if (comma >= 0) info.substring(comma + 1).trim() else ""
                    val attrs = HashMap<String, String>()
                    for (m in attrRegex.findAll(attrsPart)) {
                        attrs[m.groupValues[1].lowercase()] = HtmlText.unescape(m.groupValues[2])
                    }
                    pending = Pending(
                        name = HtmlText.unescape(title).trim()
                            .ifEmpty { attrs["tvg-name"].orEmpty().trim() },
                        group = attrs["group-title"].orEmpty().trim(),
                        tags = attrs["tvg-genre"].orEmpty().trim(),
                        country = attrs["tvg-country"].orEmpty().trim(),
                        language = attrs["tvg-language"].orEmpty().trim(),
                        logo = attrs["tvg-logo"].orEmpty().trim()
                    )
                }

                upper.startsWith("#EXTGRP") -> {
                    val group = line.substringAfter(':', "").trim()
                    pending = (pending ?: Pending()).copy(group = group)
                }

                line.startsWith("#") -> Unit

                isHttpUrlLine(line) -> {
                    val url = line.trimEnd(',', ';')
                    val p = pending
                    if (isHttpUrl(url)) {
                        val station = ParsedStation(
                            name = p?.name?.trim().orEmpty()
                                .ifEmpty { StationRepository.fallbackName(url) },
                            url = url,
                            group = p?.group.orEmpty(),
                            tags = p?.tags.orEmpty(),
                            country = p?.country.orEmpty(),
                            language = p?.language.orEmpty(),
                            logo = p?.logo.orEmpty(),
                            source = "paste"
                        )
                        if (out.putIfAbsent(StationRepository.normalizeUrl(url), station) != null) {
                            ignored++
                        }
                    } else {
                        ignored++
                    }
                    pending = null
                }

                else -> ignored++
            }
        }
        return ParseResult(out.values.toList(), ignored)
    }

    private fun parsePls(text: String): ParseResult {
        val files = sortedMapOf<Int, String>()
        val titles = HashMap<Int, String>()
        var ignored = 0
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("[") || line.startsWith(";") || line.startsWith("#")) {
                continue
            }
            val eq = line.indexOf('=')
            if (eq <= 0) {
                ignored++
                continue
            }
            val key = line.substring(0, eq).trim().lowercase()
            val value = line.substring(eq + 1).trim()
            val m = plsKeyRegex.find(key) ?: continue
            val index = m.groupValues[2].toIntOrNull() ?: continue
            if (m.groupValues[1] == "file") {
                files[index] = value
            } else {
                titles[index] = HtmlText.unescape(value)
            }
        }
        val out = LinkedHashMap<String, ParsedStation>()
        for ((index, url) in files) {
            if (!isHttpUrl(url)) {
                ignored++
                continue
            }
            val station = ParsedStation(
                name = titles[index]?.trim().orEmpty().ifEmpty {
                    StationRepository.fallbackName(url)
                },
                url = url,
                source = "paste"
            )
            if (out.putIfAbsent(StationRepository.normalizeUrl(url), station) != null) ignored++
        }
        return ParseResult(out.values.toList(), ignored)
    }

    private fun parsePlain(text: String): ParseResult {
        val out = LinkedHashMap<String, ParsedStation>()
        var ignored = 0
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") ||
                line.startsWith("//")
            ) {
                continue
            }
            val m = urlRegex.find(line)
            if (m == null) {
                ignored++
                continue
            }
            val url = m.value.trimEnd(',', ';', '"', '\'')
            if (!isHttpUrl(url)) {
                ignored++
                continue
            }
            val prefix = line.substring(0, m.range.first).trim()
                .trimEnd(',', '|', ';', ':', '-', '—', '\t', ' ')
                .trim('"', '\'')
                .trim()
            val station = ParsedStation(
                name = HtmlText.unescape(prefix).ifEmpty { StationRepository.fallbackName(url) },
                url = url,
                source = "paste"
            )
            if (out.putIfAbsent(StationRepository.normalizeUrl(url), station) != null) ignored++
        }
        return ParseResult(out.values.toList(), ignored)
    }

    private fun parseJson(text: String): ParseResult? {
        val root = JsonParser.parseString(text)
        val array: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject && root.asJsonObject.get("stations")?.isJsonArray == true ->
                root.asJsonObject.getAsJsonArray("stations")
            else -> return null
        }
        val out = LinkedHashMap<String, ParsedStation>()
        var ignored = 0
        for (element in array) {
            if (!element.isJsonObject) {
                ignored++
                continue
            }
            val obj = element.asJsonObject
            val url = stringOf(obj, "url_resolved")
                .ifEmpty { stringOf(obj, "url") }
                .trim()
            if (!isHttpUrl(url)) {
                ignored++
                continue
            }
            val rawTags: String = when {
                obj.get("tags")?.isJsonArray == true ->
                    obj.getAsJsonArray("tags").joinToString(", ") { it.asString }
                else -> stringOf(obj, "tags")
            }
            val station = ParsedStation(
                name = HtmlText.unescape(stringOf(obj, "name").trim())
                    .ifEmpty { StationRepository.fallbackName(url) },
                url = url,
                group = stringOf(obj, "group"),
                tags = rawTags,
                country = stringOf(obj, "country"),
                language = stringOf(obj, "language"),
                logo = stringOf(obj, "favicon").ifEmpty { stringOf(obj, "logo") },
                source = "paste"
            )
            if (out.putIfAbsent(StationRepository.normalizeUrl(url), station) != null) ignored++
        }
        return ParseResult(out.values.toList(), ignored)
    }

    private fun stringOf(obj: JsonObject, key: String): String {
        val element = obj.get(key) ?: return ""
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
            element.asString
        } else {
            ""
        }
    }

    /** EXTINF 中属性后的第一个引号外逗号，逗号后面是显示名称。 */
    private fun findTitleComma(info: String): Int {
        var inQuotes = false
        for (i in info.indices) {
            val c = info[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                return i
            }
        }
        return -1
    }

    private fun isHttpUrlLine(line: String): Boolean =
        line.startsWith("http://", ignoreCase = true) ||
            line.startsWith("https://", ignoreCase = true)

    private fun isHttpUrl(url: String): Boolean = StationRepository.isHttpUrl(url)
}
