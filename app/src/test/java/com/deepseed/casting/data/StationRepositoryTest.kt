package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationRepositoryTest {
    private class FakeStore(initial: List<Station> = emptyList()) : StationStore {
        var stored: List<Station> = initial
        var saveCount = 0
        override fun load(): List<Station> = stored
        override fun save(stations: List<Station>) {
            stored = stations
            saveCount++
        }
    }

    private fun ids(): () -> String {
        var index = 0
        return { "id-${++index}" }
    }

    private fun repo(store: StationStore = FakeStore()): StationRepository =
        StationRepository(store, idFactory = ids(), now = { 1000L })

    private fun parsed(name: String, url: String, source: String = "test") =
        ParsedStation(name = name, url = url, source = source)

    @Test
    fun addsInOrderAndAppendsAtEnd() {
        val repository = repo()
        repository.addAll(listOf(parsed("A", "http://a.example/1"), parsed("B", "http://b.example/2")))
        repository.addAll(listOf(parsed("C", "http://c.example/3")))
        assertEquals(listOf("A", "B", "C"), repository.stations.value.map { it.name })
        assertEquals(listOf(0L, 1L, 2L), repository.stations.value.map { it.order })
        assertEquals("id-1", repository.stations.value.first().id)
        assertEquals("test", repository.stations.value.first().source)
    }

    @Test
    fun favoritesSortToFrontAndKeepRelativeOrder() {
        val repository = repo()
        repository.addAll(
            listOf(
                parsed("A", "http://a.example/1"),
                parsed("B", "http://b.example/2"),
                parsed("C", "http://c.example/3")
            )
        )
        val a = repository.stations.value[0]
        val b = repository.stations.value[1]
        val c = repository.stations.value[2]
        assertTrue(repository.toggleFavorite(b.id))
        assertEquals(listOf("B", "A", "C"), repository.ordered().map { it.name })
        assertTrue(repository.toggleFavorite(c.id))
        assertEquals(listOf("B", "C", "A"), repository.ordered().map { it.name })
        assertTrue(repository.toggleFavorite(b.id))
        assertEquals(listOf("C", "A", "B"), repository.ordered().map { it.name })
        assertEquals(listOf("A", "B", "C"), repository.stations.value.map { it.name })
    }

    @Test
    fun newlyAddedStationsGoToEndBelowFavorites() {
        val repository = repo()
        repository.addAll(
            listOf(
                parsed("A", "http://a.example/1"),
                parsed("B", "http://b.example/2"),
                parsed("C", "http://c.example/3")
            )
        )
        repository.toggleFavorite(repository.stations.value[0].id)
        val summary = repository.addAll(listOf(parsed("D", "http://d.example/4")))
        assertEquals(1, summary.added.size)
        assertEquals(0, summary.skipped)
        assertEquals(listOf("A", "B", "C", "D"), repository.ordered().map { it.name })
    }

    @Test
    fun duplicatesAreSkippedByNormalizedUrl() {
        val repository = repo()
        repository.addAll(listOf(parsed("A", "http://Example.com:80/stream")))
        val summary = repository.addAll(
            listOf(
                parsed("A2", "HTTP://example.com/stream"),
                parsed("B", "https://example.com/stream")
            )
        )
        assertEquals(1, summary.skipped)
        assertEquals(1, summary.added.size)
        assertEquals("B", summary.added.single().name)
        assertEquals(2, repository.stations.value.size)
    }

    @Test
    fun trailingSlashOnEmptyPathIsNormalizedForDedupe() {
        val repository = repo()
        repository.addAll(listOf(parsed("A", "https://radio.example/")))
        val summary = repository.addAll(listOf(parsed("A2", "https://RADIO.example")))
        assertEquals(0, summary.added.size)
        assertEquals(1, summary.skipped)
    }

    @Test
    fun addAllSkipsInvalidUrlsAndCountsSkipped() {
        val repository = repo()
        val summary = repository.addAll(
            listOf(
                parsed("Bad", "ftp://x.example/a"),
                parsed("Empty", ""),
                parsed("Good", "http://good.example/a")
            )
        )
        assertEquals(1, summary.added.size)
        assertEquals(2, summary.skipped)
        assertEquals(listOf("Good"), repository.stations.value.map { it.name })
    }

    @Test
    fun duplicateInsideOneBatchIsSkipped() {
        val repository = repo()
        val summary = repository.addAll(
            listOf(
                parsed("First", "http://same.example/a"),
                parsed("Second", "http://same.example/a")
            )
        )
        assertEquals(1, summary.added.size)
        assertEquals(1, summary.skipped)
    }

    @Test
    fun blankNameFallsBackToHostWithoutWww() {
        val repository = repo()
        repository.addAll(listOf(parsed("", "https://www.radio.example/live/stream")))
        assertEquals("radio.example", repository.stations.value.single().name)
    }

    @Test
    fun removeDeletesAndPersists() {
        val store = FakeStore()
        val repository = repo(store)
        repository.addAll(listOf(parsed("A", "http://a.example/1"), parsed("B", "http://b.example/2")))
        val id = repository.stations.value.first().id
        assertTrue(repository.remove(id))
        assertFalse(repository.remove("missing"))
        assertEquals(listOf("B"), repository.stations.value.map { it.name })
        assertEquals(listOf("B"), store.stored.map { it.name })
    }

    @Test
    fun favoriteChangeIsPersisted() {
        val store = FakeStore()
        val repository = repo(store)
        repository.addAll(listOf(parsed("A", "http://a.example/1")))
        val id = repository.stations.value.single().id
        assertTrue(repository.toggleFavorite(id))
        assertFalse(repository.toggleFavorite("missing"))
        assertTrue(store.stored.single().favorite)
        assertEquals(2, store.saveCount)
    }

    @Test
    fun stateSurvivesReloadFromStore() {
        val store = FakeStore()
        val repository = repo(store)
        repository.addAll(listOf(parsed("A", "http://a.example/1")))
        repository.toggleFavorite(repository.stations.value.single().id)
        val reloaded = StationRepository(store, idFactory = ids(), now = { 2000L })
        assertEquals(repository.stations.value, reloaded.stations.value)
        assertEquals(listOf("A"), reloaded.ordered().map { it.name })
        assertTrue(reloaded.stations.value.single().favorite)
    }
}
