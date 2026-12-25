package io.github.anastaci1a.localica.lastfm

import io.github.anastaci1a.localica.library.*
import io.github.anastaci1a.localica.statistics.ListeningStatistics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class LastFmArchiveTest {
    private val song = Track("song", "Song", "Artist", "Album", 200_000, "song.flac", "song.flac")
    private val deluxe = song.copy(uri = "deluxe", id = "deluxe", album = "Album (Deluxe)")
    private val remote = LastFmTrack("Artist", "Song", 42, durationMs = 200_000)
    private fun local() = MutableStateFlow(ListeningStatistics(mapOf("song" to 7L, "deluxe" to 3L, "local-only" to 2L), mapOf("playlist" to 9L)))
    private fun saved(local: ListeningStatistics, rows: List<LastFmTrack> = listOf(remote)) = SavedLastFm("user", true,
        LastFmSnapshot("user", 1000, rows, local.tracks, 1), mapOf("other-saved-choice" to "song"))
    private fun controller(store: EncodedStore, raw: Flow<ListeningStatistics>, scope: CoroutineScope, consent: TestConsent = TestConsent(),
        api: LastFmApi = LastFmApi { _, _ -> error("No request expected") }, now: () -> Long = { 100_000 }) =
        LastFmController(store, LastFmSync(api, {}), flowOf(LibrarySnapshot(tracks = listOf(song, deluxe))), true, consent, scope, now,
            localStatistics = raw)
    private suspend fun count(controller: LastFmController, raw: Flow<ListeningStatistics>, expected: Long): ListeningStatistics =
        withTimeout(3000) { controller.applyTo(raw).first { it.tracks["song"] == expected } }

    @Test fun featureAndConsentOffOnKeepTheArchiveChoicesAndJudgmentsWithoutResync() = controllerTest { scope ->
        val raw = local(); val uploader = remote.copy(artist = "Channel", title = "Artist - Song")
        val original = saved(raw.value, listOf(uploader)); val store = EncodedStore(original); val consent = TestConsent()
        val controller = controller(store, raw, scope, consent)
        controller.ready(); count(controller, raw, 42)
        withTimeout(3000) { controller.details.first { it.judgments.size == 1 } }
        controller.setActive(false); withTimeout(3000) { controller.state.first { !it.saved.active } }
        assertEquals(7L, count(controller, raw, 7).tracks["song"])
        assertEquals(original.snapshot, store.read().snapshot); assertEquals(original.mappings, store.read().mappings)
        assertEquals(1, controller.matches.value.judgments.size)
        controller.setActive(true); count(controller, raw, 42)
        consent.setAllowed(false); count(controller, raw, 7)
        assertEquals(original.snapshot, store.read().snapshot)
        consent.setAllowed(true); count(controller, raw, 42)
        assertEquals(original.mappings, store.read().mappings); assertEquals(1, controller.matches.value.judgments.size)
    }

    @Test fun disconnectForgetsTheConnectionButOnlyExplicitDeleteRemovesTheArchive() = controllerTest { scope ->
        val raw = local(); val original = saved(raw.value); val store = EncodedStore(original)
        val controller = controller(store, raw, scope)
        controller.ready(); count(controller, raw, 42)
        controller.disconnect(); withTimeout(3000) { controller.state.first { it.saved.username.isEmpty() && !it.saved.active } }
        count(controller, raw, 7)
        assertEquals(original.snapshot, store.read().snapshot); assertEquals(original.mappings, store.read().mappings)
        assertTrue(store.read().useCounts)
        controller.setActive(true); count(controller, raw, 42)
        assertEquals("user", store.read().username)
        controller.deleteSyncedData(); withTimeout(3000) { controller.state.first { it.saved.snapshot == null } }
        withTimeout(3000) { controller.details.first { it.counts.isEmpty() && it.judgments.isEmpty() } }
        assertTrue(store.read().mappings.isEmpty()); assertFalse(store.read().useCounts)
        assertEquals(7L, raw.value.tracks["song"]); assertEquals(9L, raw.value.playlists["playlist"])
    }

    @Test fun playsAfterSyncAddOnceToTheirOwnCopyAndRefreshRebasesOnlyTheTemporaryOverlay() = controllerTest { scope ->
        val raw = local(); val store = EncodedStore(saved(raw.value)); var clock = 100_000L; var authoritative = 43L; var requests = 0
        val controller = controller(store, raw, scope, api = LastFmApi { _, _ -> requests++; LastFmPage(1, 1, listOf(remote.copy(plays = authoritative))) }, now = { clock })
        controller.ready(); count(controller, raw, 42)
        raw.value = raw.value.copy(tracks = raw.value.tracks + ("song" to 8L))
        val plusOne = count(controller, raw, 43)
        assertEquals(0L, plusOne.tracks["deluxe"]); assertEquals(2L, plusOne.tracks["local-only"])
        withTimeout(3000) { controller.overlay.first { it.additions == 1L } }
        assertEquals(42L, controller.counts.value.counts["song"])
        raw.value = raw.value.copy(tracks = raw.value.tracks + ("local-only" to 3L))
        count(controller, raw, 43)
        withTimeout(3000) { controller.overlay.first { it.additions == 2L } }
        raw.value = raw.value.copy(tracks = raw.value.tracks + ("deluxe" to 4L))
        assertEquals(43L, withTimeout(3000) { controller.applyTo(raw).first { it.tracks["deluxe"] == 1L } }.tracks["song"])
        controller.sync("user", fullRescan = true)
        withTimeout(3000) { controller.state.first { it.saved.snapshot?.syncedAt == clock && !it.syncing } }
        count(controller, raw, 43)
        withTimeout(3000) { controller.overlay.first { it.sourceSnapshot?.syncedAt == clock && it.additions == 0L } }
        assertEquals(8L, store.read().snapshot!!.localBaseline!!["song"]); assertEquals(8L, raw.value.tracks["song"])
        raw.value = raw.value.copy(tracks = raw.value.tracks + ("song" to 9L))
        count(controller, raw, 44)
        authoritative = 50; clock += 60_000; controller.sync("user", fullRescan = true)
        withTimeout(3000) { controller.state.first { it.saved.snapshot?.syncedAt == clock && !it.syncing } }
        count(controller, raw, 50)
        assertEquals(9L, raw.value.tracks["song"]); assertEquals(9L, raw.value.playlists["playlist"]); assertEquals(2, requests)
        // A real authoritative zero is still a base; it must not resurrect old local totals.
        authoritative = 0; clock += 60_000; controller.sync("user", fullRescan = true)
        withTimeout(3000) { controller.state.first { it.saved.snapshot?.syncedAt == clock && !it.syncing } }
        count(controller, raw, 0); assertEquals(9L, raw.value.tracks["song"])
    }

    @Test fun baselineAndTemporaryPlaysSurviveControllerRecreationAndLegacyArchivesAdoptASafeBoundary() {
        val raw = local(); val store = EncodedStore(saved(raw.value).copy(snapshot = saved(raw.value).snapshot!!.copy(localBaseline = null)))
        controllerTest { scope ->
            val first = controller(store, raw, scope)
            first.ready(); count(first, raw, 42)
            assertEquals(raw.value.tracks, store.read().snapshot!!.localBaseline)
            raw.value = raw.value.copy(tracks = raw.value.tracks + ("song" to 8L)); count(first, raw, 43)
        }
        controllerTest { scope ->
            val reopened = controller(EncodedStore(store.read()), raw, scope)
            reopened.ready(); count(reopened, raw, 43)
            assertEquals(8L, raw.value.tracks["song"])
        }
    }

    @Test fun aDifferentConnectionCannotUseAnArchivedAccountsCounts() = controllerTest { scope ->
        val raw = local(); val original = saved(raw.value); val store = EncodedStore(original.copy(username = "other"))
        val controller = controller(store, raw, scope)
        controller.ready(); withTimeout(3000) { controller.details.first { it.matched == 1 } }
        assertFalse(controller.settings.first().useExternalCounts); count(controller, raw, 7)
        assertEquals(original.snapshot, store.read().snapshot)
    }

    @Test fun failedRefreshKeepsTheArchiveAndItsTemporaryPlaysThenSuccessfulRefreshRebases() = controllerTest { scope ->
        val raw = local(); val original = saved(raw.value); val store = EncodedStore(original)
        val controller = controller(store, raw, scope, api = LastFmApi { _, number ->
            if (number == 1) LastFmPage(1, 2, listOf(remote.copy(plays = 90)))
            else throw LastFmFailure("Fixture failure")
        })
        controller.ready(); count(controller, raw, 42)
        raw.value = raw.value.copy(tracks = raw.value.tracks + ("song" to 8L))
        count(controller, raw, 43)
        controller.sync("user", fullRescan = true)
        withTimeout(3000) { controller.state.first { !it.syncing && it.problem != null } }
        assertEquals(original.snapshot, store.read().snapshot)
        count(controller, raw, 43)
        withTimeout(3000) { controller.overlay.first { it.additions == 1L } }
        assertEquals(8L, raw.value.tracks["song"])
        assertEquals(9L, raw.value.playlists["playlist"])
    }

    @Test fun aFullRefreshCarriesManualChoicesAcrossMetadataOnlyKeyChanges() = controllerTest { scope ->
        val raw = local(); val before = remote.copy(album = "Old title")
        val original = saved(raw.value, listOf(before)).copy(mappings = mapOf(before.key to "song"))
        val after = before.copy(album = "New title", plays = 45)
        val store = EncodedStore(original)
        val controller = controller(store, raw, scope, api = LastFmApi { _, _ -> LastFmPage(1, 1, listOf(after)) })
        controller.ready(); count(controller, raw, 42); controller.sync("user", fullRescan = true)
        withTimeout(3000) { controller.state.first { !it.syncing && it.saved.snapshot?.tracks == listOf(after) } }
        assertEquals("song", store.read().mappings[after.key]); count(controller, raw, 45)
        assertEquals(7L, raw.value.tracks["song"])
    }

    @Test fun deleteAndFeatureOffCancelIncompleteSyncWithoutPublishingItsLatePages() {
        for (delete in listOf(false, true)) for (fullRescan in listOf(false, true)) controllerTest { scope ->
            val raw = local(); val original = saved(raw.value); val store = EncodedStore(original)
            val pending = CompletableDeferred<Unit>()
            val controller = controller(store, raw, scope, api = object : LastFmApi {
                override suspend fun page(username: String, number: Int): LastFmPage {
                    if (number == 2) pending.await()
                    return LastFmPage(number, 2, listOf(remote.copy(title = "Song $number", plays = 99)))
                }
                override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmRecentPage(1, 1, listOf(LastFmRecentTrack("Artist", "Song", 50)))
                override suspend fun info(username: String, track: LastFmTrack): LastFmTrack { pending.await(); return track.copy(plays = 500) }
            })
            controller.ready(); count(controller, raw, 42); controller.sync("user", fullRescan)
            withTimeout(3000) { controller.state.first { it.progress?.page == 1 } }
            if (delete) controller.deleteSyncedData() else controller.setActive(false)
            withTimeout(3000) { controller.state.first { !it.syncing && if (delete) it.saved.snapshot == null else !it.saved.active } }
            pending.complete(Unit)
            yield()
            assertEquals(if (delete) null else original.snapshot, store.read().snapshot)
            assertEquals("No song name is left", !delete, store.bytes.contains("Song"))
            assertEquals(7L, raw.value.tracks["song"])
        }
    }
}
