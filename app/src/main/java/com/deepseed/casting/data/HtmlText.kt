package com.deepseed.casting.data

/** 轻量 HTML 实体解码，避免依赖 Android 框架，便于 JVM 单测。 */
object HtmlText {
    fun unescape(input: String): String {
        if (input.indexOf('&') < 0) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c != '&') {
                out.append(c)
                i++
                continue
            }
            val semi = input.indexOf(';', i + 1)
            if (semi < 0 || semi - i > 12) {
                out.append(c)
                i++
                continue
            }
            val entity = input.substring(i + 1, semi)
            val decoded = decodeEntity(entity)
            if (decoded != null) {
                out.append(decoded)
                i = semi + 1
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    private fun decodeEntity(entity: String): String? {
        if (entity.length < 2) return null
        if (entity[0] == '#') {
            val cp = if (entity.length > 1 && (entity[1] == 'x' || entity[1] == 'X')) {
                entity.substring(2).toIntOrNull(16)
            } else {
                entity.substring(1).toIntOrNull()
            }
            if (cp == null || cp <= 0 || cp > 0x10FFFF || cp in 0xD800..0xDFFF) return null
            return String(Character.toChars(cp))
        }
        return when (entity.lowercase()) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            "ndash" -> "–"
            "mdash" -> "—"
            "hellip" -> "…"
            "lsquo" -> "‘"
            "rsquo" -> "’"
            "ldquo" -> "“"
            "rdquo" -> "”"
            "middot" -> "·"
            "copy" -> "©"
            "reg" -> "®"
            "trade" -> "™"
            else -> null
        }
    }
}
