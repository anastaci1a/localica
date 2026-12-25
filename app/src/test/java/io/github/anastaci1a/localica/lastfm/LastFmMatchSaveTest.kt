package io.github.anastaci1a.localica.lastfm

import io.github.anastaci1a.localica.library.LibrarySnapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class LastFmMatchSaveTest {
    @Test fun failedDurableChoicePreservesArchiveAndRetryPublishesExactlyOneChoice() = controllerTest(Dispatchers.Default) { scope ->
        val original = SavedLastFm("user", snapshot = LastFmSnapshot("user", 1, listOf(LastFmTrack("Artist", "Song", 7)), localBaseline = emptyMap()))
        val store = MemoryStore(original, writable = false)
        val controller = LastFmController(store, LastFmSync(LastFmApi { _, _ -> error("No network") }), flowOf(LibrarySnapshot()), true, TestConsent(), scope)
        controller.ready(5000)
        assertFalse(withTimeout(5000) { controller.mapAndAwait("remote", "local") })
        assertEquals(original, store.saved); assertTrue(controller.state.value.saved.mappings.isEmpty())
        assertNotNull(controller.state.value.problem)
        store.writable = true
        assertTrue(withTimeout(5000) { controller.mapAndAwait("remote", "local") })
        assertEquals(mapOf("remote" to "local"), store.saved.mappings)
        assertEquals(original.snapshot, store.saved.snapshot); assertEquals(2, store.writes)
        assertNull(controller.state.value.problem)
    }

    @Test fun explicitAbsentChoiceCanBeUndoneWithoutChangingTheArchive() = controllerTest(Dispatchers.Default) { scope ->
        val track = io.github.anastaci1a.localica.library.Track("local", "Song", "Artist", "Album", 1000, "song.flac", "song.flac")
        val remote = LastFmTrack("Artist", "Song", 7)
        val archive = LastFmSnapshot("user", 1, listOf(remote), localBaseline = emptyMap())
        val store = MemoryStore(SavedLastFm("user", snapshot = archive))
        val controller = LastFmController(store, LastFmSync(LastFmApi { _, _ -> error("No network") }), flowOf(LibrarySnapshot(tracks = listOf(track))), true, TestConsent(), scope)
        withTimeout(5000) { controller.details.first { it.clearCount == 1 } }
        assertTrue(controller.mapAndAwait(remote.key, LastFmMatcher.NONE))
        val absent = withTimeout(5000) { controller.details.first { it.complete && it.notInLibrary == 1 } }
        assertTrue(absent.rows(LastFmGroup.ABSENT, store.saved.mappings).single().canUndo)
        assertEquals("Marked not in your library by you", absent.rows(LastFmGroup.ABSENT, store.saved.mappings).single().reason)
        controller.resetMapping(remote.key)
        withTimeout(5000) { controller.details.first { it.clearCount == 1 } }
        assertFalse(store.saved.mappings.containsKey(remote.key)); assertEquals(archive, store.saved.snapshot)
    }
}
