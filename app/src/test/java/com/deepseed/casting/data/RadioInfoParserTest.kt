package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioInfoParserTest {
    private fun fixture(): String =
        javaClass.getResourceAsStream("/radioinfo_search_jazz.html")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("fixture missing: radioinfo_search_jazz.html")

    @Test
    fun parsesCapturedReelAudioResults() {
        val stations = RadioInfoParser.parse(fixture())
        assertEquals(30, stations.size)
        val first = stations.first()
        assertEquals("101 SMOOTH JAZZ", first.name)
        assertEquals("http://jking.cdnstream1.com/b22139_128mp3", first.url)
        assertEquals("The United States Of America", first.country)
        assertEquals("english", first.language)
        assertTrue(first.tags.contains("smooth jazz"))
        assertEquals("radioinfo", first.source)
        assertTrue(stations.all { it.url.startsWith("http") })
    }

    @Test
    fun decodesEntitiesAndSupportsSingleQuotedAttributes() {
        val html = """
            <table>
              <tr class="station-row other" data-source-url='https://example.com/live?a=1&amp;b=2' data-sort-name="Rock &amp; Roll" data-sort-country="US" data-sort-language="english" data-sort-tags="rock, pop">
                <td><input class="station-select" data-name="ignored" data-url="http://ignored.example" /></td>
              </tr>
            </table>
        """.trimIndent()
        val list = RadioInfoParser.parse(html)
        assertEquals(1, list.size)
        assertEquals("https://example.com/live?a=1&b=2", list[0].url)
        assertEquals("Rock & Roll", list[0].name)
        assertEquals("US", list[0].country)
        assertEquals("english", list[0].language)
        assertEquals("rock, pop", list[0].tags)
    }

    @Test
    fun skipsNonHttpAndDeduplicatesNormalizedUrls() {
        val html = """
            <tr class="station-row" data-source-url="/relative" data-sort-name="Relative"></tr>
            <tr class="station-row" data-source-url="https://Example.com:443/stream" data-sort-name="One"></tr>
            <tr class="station-row" data-source-url="https://example.com/stream" data-sort-name="Duplicate"></tr>
            <tr class="station-row" data-source-url="http://example.com/stream" data-sort-name="DifferentScheme"></tr>
        """.trimIndent()
        val list = RadioInfoParser.parse(html)
        assertEquals(2, list.size)
        assertEquals(listOf("One", "DifferentScheme"), list.map { it.name })
    }

    @Test
    fun returnsEmptyWhenNoRows() {
        assertTrue(RadioInfoParser.parse("<div>No stations found</div>").isEmpty())
        assertTrue(RadioInfoParser.parse("").isEmpty())
    }
}
