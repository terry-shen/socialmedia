package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteTextParserTest {
    @Test
    fun parsesCopiedExtinfFromReelAudio() {
        val text = "#EXTM3U\n" +
            "#EXTINF:-1,Station One\nhttp://one.example/stream\n" +
            "#EXTINF:-1,Station Two\nhttps://two.example/stream\n"
        val result = PasteTextParser.parse(text)
        assertEquals(listOf("Station One", "Station Two"), result.stations.map { it.name })
        assertEquals(
            listOf("http://one.example/stream", "https://two.example/stream"),
            result.stations.map { it.url }
        )
        assertEquals(listOf("paste", "paste"), result.stations.map { it.source })
        assertEquals(0, result.ignoredLines)
    }

    @Test
    fun parsesAttributedExtinfAndTitleWithCommas() {
        val text = """
            #EXTM3U
            #EXTINF:-1 tvg-id="c1" tvg-name="Fallback" tvg-logo="https://logo.example/a.png" tvg-country="CN" tvg-language="Chinese" group-title="新闻",中国之声, 综合
            http://stream.example/a
        """.trimIndent()
        val result = PasteTextParser.parse(text)
        val station = result.stations.single()
        assertEquals("中国之声, 综合", station.name)
        assertEquals("新闻", station.group)
        assertEquals("CN", station.country)
        assertEquals("Chinese", station.language)
        assertEquals("https://logo.example/a.png", station.logo)
        assertEquals("http://stream.example/a", station.url)
    }

    @Test
    fun usesTvgNameWhenDisplayTitleIsMissing() {
        val text = "#EXTM3U\n#EXTINF:-1 tvg-name=\"Fallback Name\",\nhttp://x.example/a\n"
        assertEquals("Fallback Name", PasteTextParser.parse(text).stations.single().name)
    }

    @Test
    fun parsesExtGrpAndIgnoresVlcOptions() {
        val text = """
            #EXTM3U
            #EXTINF:-1,Music One
            #EXTGRP:音乐
            #EXTVLCOPT:http-referrer=https://ref.example
            http://m.example/1
        """.trimIndent()
        val station = PasteTextParser.parse(text).stations.single()
        assertEquals("Music One", station.name)
        assertEquals("音乐", station.group)
        assertEquals("http://m.example/1", station.url)
    }

    @Test
    fun parsesPlainNameAndUrlList() {
        val text = """
            Radio One, http://example.com/one
            https://example.com/two
            Radio Three | https://example.com/three
            4. Radio Four - https://example.com/four
            not a station line
        """.trimIndent()
        val result = PasteTextParser.parse(text)
        assertEquals(4, result.stations.size)
        assertEquals(1, result.ignoredLines)
        assertEquals(
            listOf("Radio One", "example.com", "Radio Three", "4. Radio Four"),
            result.stations.map { it.name }
        )
        assertEquals(
            listOf(
                "http://example.com/one",
                "https://example.com/two",
                "https://example.com/three",
                "https://example.com/four"
            ),
            result.stations.map { it.url }
        )
    }

    @Test
    fun parsesPls() {
        val text = """
            [playlist]
            NumberOfEntries=2
            File1=http://one.example/stream
            Title1=One FM
            File2=https://two.example/stream
            Title2=Two &amp; More
            Version=2
        """.trimIndent()
        val result = PasteTextParser.parse(text)
        assertEquals(2, result.stations.size)
        assertEquals(listOf("One FM", "Two & More"), result.stations.map { it.name })
        assertEquals(
            listOf("http://one.example/stream", "https://two.example/stream"),
            result.stations.map { it.url }
        )
    }

    @Test
    fun parsesRadioBrowserJsonArray() {
        val text = """
            [
              {"name":"Jazz &amp; More","url_resolved":"https://jazz.example/stream","url":"http://fallback.example/stream","tags":["jazz","smooth"],"country":"US","language":"english","favicon":"https://img.example/x.png"},
              {"name":"Plain","url":"http://plain.example/live","tags":"news, talk"},
              {"name":"No URL","url":""}
            ]
        """.trimIndent()
        val result = PasteTextParser.parse(text)
        assertEquals(2, result.stations.size)
        assertEquals(1, result.ignoredLines)
        val first = result.stations[0]
        assertEquals("Jazz & More", first.name)
        assertEquals("https://jazz.example/stream", first.url)
        assertEquals("jazz, smooth", first.tags)
        assertEquals("US", first.country)
        assertEquals("https://img.example/x.png", first.logo)
        assertEquals("news, talk", result.stations[1].tags)
    }

    @Test
    fun parsesObjectWrappedJson() {
        val text = """{"stations":[{"name":"Wrapped","url":"http://wrapped.example/a"}]}"""
        val result = PasteTextParser.parse(text)
        assertEquals(1, result.stations.size)
        assertEquals("Wrapped", result.stations[0].name)
    }

    @Test
    fun parsesRadioInfoResultHtml() {
        val html = """
            <table>
              <tr class="station-row" data-source-url="https://h.example/a" data-sort-name="H One" data-sort-country="CN" data-sort-language="chinese" data-sort-tags="news">
                <td><input class="station-select" data-name="H One" data-url="https://h.example/a" /></td>
              </tr>
            </table>
        """.trimIndent()
        val result = PasteTextParser.parse(html)
        assertEquals(1, result.stations.size)
        assertEquals("H One", result.stations[0].name)
        assertEquals("radioinfo", result.stations[0].source)
    }

    @Test
    fun handlesBomAndCrlf() {
        val text = "\uFEFF#EXTM3U\r\n#EXTINF:-1,One\r\nhttp://one.example/a\r\n"
        val station = PasteTextParser.parse(text).stations.single()
        assertEquals("One", station.name)
        assertEquals("http://one.example/a", station.url)
    }

    @Test
    fun deduplicatesRepeatedUrlsInsideM3u() {
        val text = """
            #EXTM3U
            #EXTINF:-1,One
            https://Example.com:443/a
            #EXTINF:-1,Duplicate
            https://example.com/a
        """.trimIndent()
        val result = PasteTextParser.parse(text)
        assertEquals(1, result.stations.size)
        assertEquals("One", result.stations[0].name)
        assertEquals(1, result.ignoredLines)
    }

    @Test
    fun emptyInputYieldsNothing() {
        assertTrue(PasteTextParser.parse("   \n\t ").stations.isEmpty())
        assertTrue(PasteTextParser.parse("").stations.isEmpty())
    }
}
