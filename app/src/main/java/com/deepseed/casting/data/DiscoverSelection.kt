package com.deepseed.casting.data

/** 一条可供勾选的发现页搜索结果。 */
data class DiscoverCandidate(
    val station: ParsedStation,
    val normalizedUrl: String,
    val alreadyInLibrary: Boolean
)

data class DiscoverClassification(
    val candidates: List<DiscoverCandidate>,
    val duplicateCount: Int,
    val invalidCount: Int
)

/**
 * 发现页的候选过滤/勾选逻辑。
 *
 * 唯一性键统一使用 [StationRepository.normalizeUrl]：协议、主机名不区分大小写，
 * 默认端口和空路径末尾斜杠归一化；路径与查询参数保持原样。不同 URL 的同名电台允许共存。
 */
object DiscoverSelection {
    fun classify(
        incoming: List<ParsedStation>,
        existingUrls: Collection<String>
    ): DiscoverClassification {
        val existingKeys = existingUrls.mapTo(HashSet()) { StationRepository.normalizeUrl(it) }
        val unique = LinkedHashMap<String, ParsedStation>()
        var duplicateCount = 0
        var invalidCount = 0
        for (station in incoming) {
            val url = station.url.trim()
            if (!StationRepository.isHttpUrl(url)) {
                invalidCount++
                continue
            }
            val key = StationRepository.normalizeUrl(url)
            if (unique.putIfAbsent(key, station) != null) {
                duplicateCount++
            }
        }
        val candidates = unique.map { (key, station) ->
            DiscoverCandidate(
                station = station,
                normalizedUrl = key,
                alreadyInLibrary = key in existingKeys
            )
        }
        return DiscoverClassification(
            candidates = candidates,
            duplicateCount = duplicateCount,
            invalidCount = invalidCount
        )
    }

    /** 只把用户勾选且当前仍可添加的候选交给仓库。 */
    fun selectedStations(
        candidates: List<DiscoverCandidate>,
        selectedKeys: Set<String>
    ): List<ParsedStation> = candidates
        .filter { !it.alreadyInLibrary && it.normalizedUrl in selectedKeys }
        .map { it.station }
}
