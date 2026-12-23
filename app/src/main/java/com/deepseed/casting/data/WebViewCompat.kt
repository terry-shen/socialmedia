package com.deepseed.casting.data

object WebViewCompat {
    /**
     * 把 Android System WebView 的默认 UA 改成接近 Chrome 移动版的 UA：
     * 去掉 "…; wv)" 的 WebView 标记和 "Version/4.0" 标记，保留实际 Chrome/Android 版本。
     */
    fun chromeMobileUserAgent(defaultUserAgent: String): String {
        val original = defaultUserAgent.trim()
        if (original.isEmpty()) return original
        val cleaned = original
            .replace(Regex("""\s*;\s*wv(?=\s*\))""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+Version/[0-9.]+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifEmpty { original }
    }
}
