package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverSelectionTest {
    private fun station(name: String, url: String) = ParsedStation(name = name, url = url)

    @Test
    fun deduplicatesWithinResultsAndMarksExistingUrls() {
        val result = DiscoverSelection.classify(
            incoming = listOf(
                station("Normal", "https://Radio.Example:443/live"),
                station("Duplicate", "https://radio.example/live"),
                station("Existing", "https://already.example/stream"),
                station("Invalid", "ftp://invalid.example/live")
            ),
            existingUrls = listOf("HTTPS://ALREADY.EXAMPLE:443/stream")
        )
        assertEquals(2, result.candidates.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(1, result.invalidCount)
        val normal = result.candidates[0]
        assertEquals("Normal", normal.station.name)
        assertEquals("https://radio.example/live", normal.normalizedUrl)
        assertFalse(normal.alreadyInLibrary)
        val existing = result.candidates[1]
        assertEquals("Existing", existing.station.name)
        assertTrue(existing.alreadyInLibrary)
    }

    @Test
    fun aNameDifferenceDoesNotBypassUrlUniqueness() {
        val result = DiscoverSelection.classify(
            incoming = listOf(
                station("Name A", "https://example.com/live/"),
                station("Name B", "https://example.com/live/")
            ),
            existingUrls = emptyList()
        )
        assertEquals(1, result.candidates.size)
        assertEquals("Name A", result.candidates.single().station.name)
        assertEquals(1, result.duplicateCount)
    }

    @Test
    fun selectedStationsOnlyReturnsCheckedAndSelectableCandidates() {
        val incoming = listOf(
            station("A", "https://a.example/live"),
            station("B", "https://b.example/live"),
            station("Existing", "https://existing.example/live")
        )
        val classified = DiscoverSelection.classify(
            incoming = incoming,
            existingUrls = listOf("https://existing.example/live")
        )
        val selected = DiscoverSelection.selectedStations(
            candidates = classified.candidates,
            selectedKeys = setOf(
                "https://a.example/live",
                "https://existing.example/live"
            )
        )
        assertEquals(listOf("A"), selected.map { it.name })
        assertFalse(selected.any { it.url == "https://b.example/live" })
    }

    @Test
    fun normalizedRootSlashAndDefaultPortAreSameUrl() {
        val result = DiscoverSelection.classify(
            incoming = listOf(
                station("One", "http://Example.com:80"),
                station("Two", "http://example.com/")
            ),
            existingUrls = emptyList()
        )
        assertEquals(1, result.candidates.size)
        assertEquals(1, result.duplicateCount)
    }
}
