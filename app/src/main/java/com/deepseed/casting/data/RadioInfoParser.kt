package com.deepseed.casting.data

/**
 * 解析 radioinfo.duckdns.org（ReelAudio）的 /search 结果页。
 * 每个结果行是 <tr class="station-row" data-source-url="..." data-sort-name="...">。
 */
object RadioInfoParser {
    private val rowRegex = Regex(
        """<tr\b[^>]*\bclass\s*=\s*"[^"]*\bstation-row\b[^"]*"[^>]*>[\s\S]*?</tr>""",
        RegexOption.IGNORE_CASE
    )

    fun parse(html: String): List<ParsedStation> {
        val result = LinkedHashMap<String, ParsedStation>()
        for (match in rowRegex.findAll(html)) {
            val row = match.value
            val openTag = row.substring(0, row.indexOf('>') + 1)
            val url = (attr(openTag, "data-source-url") ?: attr(row, "data-url"))
                ?.let { HtmlText.unescape(it).trim() }
                ?: continue
            if (!StationRepository.isHttpUrl(url)) continue
            val name = (attr(openTag, "data-sort-name") ?: attr(row, "data-name"))
                ?.let { HtmlText.unescape(it).trim() }
                ?.takeIf { it.isNotEmpty() }
                ?: StationRepository.fallbackName(url)
            val station = ParsedStation(
                name = name,
                url = url,
                country = attr(openTag, "data-sort-country")?.let { HtmlText.unescape(it).trim() }.orEmpty(),
                language = attr(openTag, "data-sort-language")?.let { HtmlText.unescape(it).trim() }.orEmpty(),
                tags = attr(openTag, "data-sort-tags")?.let { HtmlText.unescape(it).trim() }.orEmpty(),
                source = "radioinfo"
            )
            result.putIfAbsent(StationRepository.normalizeUrl(url), station)
        }
        return result.values.toList()
    }

    private fun attr(tag: String, name: String): String? {
        val m = Regex("""\b${Regex.escape(name)}\s*=\s*(?:"([^"]*)"|'([^']*)')""")
            .find(tag) ?: return null
        return m.groups[1]?.value ?: m.groups[2]?.value
    }
}
