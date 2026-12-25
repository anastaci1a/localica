package io.github.anastaci1a.localica.lastfm

import io.github.anastaci1a.localica.library.LibrarySnapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class LastFmSummaryCacheTest {
    private val cached = LastFmSettingsSummary("user", 10, LastFmAccountStats(15000, 75000, 15000, 3908, 0, 0),
        LastFmDashboardCounts(6456, 6400, 56, 2828, 5716, 2))
    @Test fun persistedSummaryRoundTripsAlbumAvailabilityAndUnknownCacheVersionsFailClosed() {
        assertEquals(cached, LastFmSummaryCodec.decode(LastFmSummaryCodec.encode(cached)))
        val knownAlbums = cached.copy(stats = cached.stats.copy(albums = 123, entriesWithAlbums = 400))
        assertEquals(knownAlbums, LastFmSummaryCodec.decode(LastFmSummaryCodec.encode(knownAlbums)))
        assertTrue(runCatching { LastFmSummaryCodec.decode(LastFmSummaryCodec.encode(cached).replace("\"version\":1", "\"version\":2")) }.isFailure)
    }
    @Test fun cachedOverviewPublishesBeforeArchiveReadAndRefreshNeverChangesArchiveOrChoices() = controllerTest(Dispatchers.Default) { scope ->
        val archiveRead = CompletableDeferred<Unit>()
        val archive = SavedLastFm("user", snapshot = LastFmSnapshot("user", 20,
            listOf(LastFmTrack("Artist", "Song", 7, "Album")), localBaseline = emptyMap()), mappings = mapOf("kept" to "choice"))
        val persisted = MutableStateFlow<LastFmSettingsSummary?>(cached)
        val store = object : MemoryStore(archive) {
            override suspend fun readSummary() = cached
            override suspend fun writeSummary(value: LastFmSettingsSummary?) { persisted.value = value }
            override suspend fun read(): SavedLastFm { archiveRead.await(); return super.read() }
        }
        val controller = LastFmController(store, LastFmSync(LastFmApi { _, _ -> error("Offline fixture") }),
            flowOf(LibrarySnapshot()), true, TestConsent(), scope)
        assertEquals(cached, withTimeout(5000) { controller.summary.filterNotNull().first() })
        assertTrue(controller.state.value.loading)
        archiveRead.complete(Unit)
        val refreshed = withTimeout(5000) { persisted.filterNotNull().first { it.syncedAt == 20L && it.counts != null } }
        assertEquals(7L, refreshed.stats.scrobbles); assertEquals(1, refreshed.stats.albums)
        assertEquals(archive, controller.state.value.saved); assertEquals(0, store.writes)
        controller.deleteSyncedData()
        withTimeout(5000) { controller.state.first { !it.loading && it.saved.snapshot == null } }
        withTimeout(5000) { persisted.first { it == null } }
    }
    @Test fun replacementArchiveKeepsTheCompletedOverviewUntilItsMatchingIsReady() = controllerTest(Dispatchers.Default) { scope ->
        val library = MutableSharedFlow<LibrarySnapshot>(replay = 1)
        val archive = SavedLastFm("user", snapshot = LastFmSnapshot("user", 20,
            listOf(LastFmTrack("Artist", "Song", 7)), localBaseline = emptyMap()))
        val controller = LastFmController(object : MemoryStore(archive) {
            override suspend fun readSummary() = cached
        }, LastFmSync(LastFmApi { _, _ -> error("Offline fixture") }), library, true, TestConsent(), scope)
        controller.ready(5000)
        assertNull(withTimeoutOrNull(200) { controller.summary.first { it?.syncedAt == 20L } })
        assertEquals(cached, controller.summary.value)
        library.emit(LibrarySnapshot())
        val completed = withTimeout(5000) { controller.summary.filterNotNull().first { it.syncedAt == 20L } }
        assertEquals(7L, completed.stats.scrobbles)
        assertEquals(1, completed.counts?.absent)
    }

}
