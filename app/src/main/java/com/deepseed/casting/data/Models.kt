package com.deepseed.casting.data

/** 广播/电视频道。一条频道由一个名称和一个可播放的流地址组成。 */
data class Station(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val group: String = "",
    val tags: String = "",
    val country: String = "",
    val language: String = "",
    val logo: String = "",
    val favorite: Boolean = false,
    /** 追加顺序。列表按“收藏优先，其次追加顺序”排序。 */
    val order: Long = 0L,
    val source: String = "",
    val addedAt: Long = 0L
)

/** 解析器产出的频道草稿，尚未入库。 */
data class ParsedStation(
    val name: String,
    val url: String,
    val group: String = "",
    val tags: String = "",
    val country: String = "",
    val language: String = "",
    val logo: String = "",
    val source: String = ""
)

data class ParseResult(
    val stations: List<ParsedStation>,
    val ignoredLines: Int = 0
)

data class AddSummary(
    val added: List<Station>,
    val skipped: Int
)
