package com.deepseed.casting.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * 频道仓库：追加、收藏、置顶排序、删除与落盘。
 * 所有操作都同步修改内存状态并立即写盘；列表很小，无需异步队列。
 */
class StationRepository(
    private val store: StationStore,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val _stations = MutableStateFlow(store.load())
    val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    private var nextOrder: Long = ((_stations.value.maxOfOrNull { it.order } ?: -1L) + 1L)

    /** 依“收藏优先，其次追加顺序”返回新列表，不修改仓库。 */
    fun ordered(list: List<Station> = _stations.value): List<Station> = sortStations(list)

    /**
     * 把解析出的频道追加到列表末尾（收藏项仍然排在最前）。
     * 重复地址与无效地址会被跳过。
     */
    fun addAll(incoming: List<ParsedStation>): AddSummary {
        val current = _stations.value
        val seen = current.mapTo(HashSet()) { normalizeUrl(it.url) }
        val added = ArrayList<Station>()
        var skipped = 0
        for (p in incoming) {
            val prettyUrl = p.url.trim()
            val key = normalizeUrl(prettyUrl)
            if (!isHttpUrl(key) || !seen.add(key)) {
                skipped++
                continue
            }
            added += Station(
                id = idFactory(),
                name = p.name.trim().ifEmpty { fallbackName(prettyUrl) },
                url = prettyUrl,
                group = p.group.trim(),
                tags = p.tags.trim(),
                country = p.country.trim(),
                language = p.language.trim(),
                logo = p.logo.trim(),
                favorite = false,
                order = nextOrder++,
                source = p.source.trim(),
                addedAt = now()
            )
        }
        if (added.isNotEmpty()) {
            _stations.value = current + added
            store.save(_stations.value)
        }
        return AddSummary(added, skipped)
    }

    fun toggleFavorite(id: String): Boolean {
        val current = _stations.value
        var found = false
        val updated = current.map { station ->
            if (station.id == id) {
                found = true
                station.copy(favorite = !station.favorite)
            } else {
                station
            }
        }
        if (found) {
            _stations.value = updated
            store.save(updated)
        }
        return found
    }

    fun remove(id: String): Boolean {
        val current = _stations.value
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) return false
        _stations.value = updated
        store.save(updated)
        return true
    }

    companion object {
        /** 收藏优先，然后保持追加顺序。 */
        fun sortStations(list: List<Station>): List<Station> =
            list.sortedWith(
                compareBy<Station> { if (it.favorite) 0 else 1 }
                    .thenBy { it.order }
                    .thenBy { it.name.lowercase() }
            )

        fun isHttpUrl(url: String): Boolean {
            val u = url.trim()
            return u.startsWith("http://", ignoreCase = true) ||
                u.startsWith("https://", ignoreCase = true)
        }

        /**
         * 去重键：协议与主机名小写、去掉默认端口、空路径的末尾斜杠。
         * 路径与查询参数保持原样，避免误合并不同频道。
         */
        fun normalizeUrl(url: String): String {
            var u = url.trim()
            val schemeIdx = u.indexOf("://")
            if (schemeIdx <= 0) return u
            val scheme = u.substring(0, schemeIdx).lowercase()
            var rest = u.substring(schemeIdx + 3)
            val hash = rest.indexOf('#')
            if (hash >= 0) rest = rest.substring(0, hash)
            val slash = rest.indexOf('/')
            var hostPort = if (slash < 0) rest else rest.substring(0, slash)
            var path = if (slash < 0) "" else rest.substring(slash)
            hostPort = hostPort.lowercase()
            if (scheme == "http" && hostPort.endsWith(":80")) hostPort = hostPort.removeSuffix(":80")
            if (scheme == "https" && hostPort.endsWith(":443")) hostPort = hostPort.removeSuffix(":443")
            if (path == "/") path = ""
            return "$scheme://$hostPort$path"
        }

        fun fallbackName(url: String): String {
            val noScheme = url.substringAfter("://", url)
            val host = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            val clean = host.removePrefix("www.")
            return clean.ifEmpty { url }
        }
    }
}
