package io.github.anastaci1a.localica.lastfm

import io.github.anastaci1a.localica.library.LibrarySnapshot
import io.github.anastaci1a.localica.library.Track
import io.github.anastaci1a.localica.network.NetworkConsent
import io.github.anastaci1a.localica.statistics.ListeningStatistics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class LastFmUnreadTest {
    private val archive = LastFmSnapshot("user", 1, listOf(LastFmTrack("Artist", "Song", 7)), localBaseline = emptyMap())
    private val saved = SavedLastFm("user", snapshot = archive, mappings = mapOf("remote" to "local"))
    private val withoutBaseline = saved.copy(snapshot = archive.copy(localBaseline = null))
    private val cached = LastFmSettingsSummary("user", 1, LastFmAccountStats(1, 7, 1, 1, 0, 0), LastFmDashboardCounts(0, 0, 0, 0, 1, 0))
    private inner class Store(@Volatile var value: SavedLastFm, @Volatile var readable: Boolean = true, @Volatile var writable: Boolean = true) : LastFmStore {
        @Volatile var writes = 0
        override suspend fun read() = if (readable) value else error("Unreadable fixture")
        override suspend fun write(value: SavedLastFm) { writes++; if (!writable) error("Storage full"); this.value = value }
        override suspend fun readSummary() = cached
    }
    private fun withController(store: Store, statistics: Flow<ListeningStatistics> = flowOf(ListeningStatistics()),
        api: LastFmApi = LastFmApi { _, _ -> error("No request expected") }, body: suspend (LastFmController) -> Unit) = runBlocking<Unit> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val consent = object : NetworkConsent {
            override val allowed = MutableStateFlow(true)
            override suspend fun setAllowed(value: Boolean) { allowed.value = value }
        }
        val library = LibrarySnapshot(tracks = listOf(Track("song", "Song", "Artist", "Album", 1000, "song.flac", "song.flac")))
        try { withTimeout(5000) { body(LastFmController(store, LastFmSync(api, {}), flowOf(library), true, consent, scope, localStatistics = statistics)) } }
        finally { scope.cancel() }
    }

    @Test fun unreadDataIsNeverEditedSyncedOrReplaced() {
        val store = Store(saved, readable = false); var requests = 0
        withController(store, api = LastFmApi { _, _ -> requests++; error("No request expected") }) { controller ->
            controller.state.first { it.unread }
            assertFalse(controller.syncInBackground("user", "attempt"))
            assertTrue(controller.state.value.problem.orEmpty().contains("could not be read"))
            controller.useCounts(true); controller.keepSyncingInBackground(false); controller.resetMappings(); controller.setActive(false); controller.disconnect()
            assertFalse(controller.mapAndAwait("remote", "other"))
            assertTrue(controller.state.value.unread)
            assertEquals(0, store.writes); assertEquals(0, requests)
            assertNull(withTimeoutOrNull(200) { controller.summary.map { it == null }.first { it } })
        }
    }

    @Test fun tryAgainRestoresTheArchiveAndChoicesAndAllowsEdits() {
        val store = Store(saved, readable = false)
        withController(store) { controller ->
            controller.state.first { it.unread }
            store.readable = true; controller.reload()
            assertEquals(LastFmState(saved, loading = false), controller.state.first { !it.loading })
            assertTrue(controller.mapAndAwait("other", "local"))
            assertEquals(saved.copy(mappings = saved.mappings + ("other" to "local")), store.value)
        }
    }

    @Test fun onlyAnExplicitDeleteReplacesUnreadData() {
        val store = Store(saved, readable = false, writable = false)
        withController(store) { controller ->
            controller.state.first { it.unread }
            controller.deleteSyncedData()
            controller.state.first { it.problem.orEmpty().startsWith("Could not save") }
            assertTrue(controller.state.value.unread); assertEquals(saved, store.value)
            store.writable = true; controller.deleteSyncedData()
            controller.state.first { !it.loading }
            assertEquals(SavedLastFm(), store.value); assertNull(controller.summary.value)
            assertTrue(controller.mapAndAwait("remote", "local"))
        }
    }

    @Test fun failedLocalStatisticsKeepTheArchiveAndAdoptNoBaseline() {
        val store = Store(withoutBaseline)
        withController(store, statistics = flow { error("Statistics unavailable") }) { controller ->
            val state = controller.state.first { !it.loading }
            assertEquals(withoutBaseline, state.saved); assertTrue(state.problem.orEmpty().startsWith("Local play counts"))
            controller.overlay.first { it.counts["song"] == 7L }
            assertEquals(0, store.writes)
        }
    }

    @Test fun aFailedBaselineWriteKeepsTheArchiveAndTheNextEditStoresTheBaseline() {
        val store = Store(withoutBaseline, writable = false)
        withController(store, statistics = flowOf(ListeningStatistics(mapOf("song" to 3L)))) { controller ->
            val state = controller.state.first { !it.loading }
            assertEquals(mapOf("song" to 3L), state.saved.snapshot?.localBaseline); assertEquals(saved.mappings, state.saved.mappings)
            assertNotNull(state.problem); assertEquals(withoutBaseline, store.value)
            store.writable = true
            assertTrue(controller.mapAndAwait("other", "local"))
            assertEquals(mapOf("song" to 3L), store.value.snapshot?.localBaseline)
        }
    }
}
