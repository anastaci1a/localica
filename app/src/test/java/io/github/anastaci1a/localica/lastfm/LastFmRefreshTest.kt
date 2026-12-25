package io.github.anastaci1a.localica.lastfm

import io.github.anastaci1a.localica.library.LibrarySnapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class LastFmRefreshTest {
    private val song = LastFmTrack("Artist", "Song", 20)
    private fun archive() = LastFmSnapshot("user", 100_000, listOf(song) + (1..999).map {
        LastFmTrack("Artist $it", "Archived $it", it.toLong()) }, localBaseline = mapOf("local-song" to 7), refreshBoundarySeconds = 100)
    private open class QuickApi : LastFmApi {
        override suspend fun page(username: String, number: Int): LastFmPage = error("No full paging expected")
        override suspend fun recent(username: String, number: Int, from: Long, through: Long): LastFmRecentPage = error("No recent paging expected")
        override suspend fun info(username: String, track: LastFmTrack): LastFmTrack? = error("No info request expected")
    }
    private val archived = LastFmTrack("Artist", "Song", 60)
    private val two = listOf(archived, LastFmTrack("Artist", "Song", 40, "Album"))
    private val saved = SavedLastFm("user", snapshot = LastFmSnapshot("user", 10_050_000, listOf(archived), emptyMap(), 10_000),
        mappings = mapOf(archived.key to "local"))
    private fun play(title: String = "Song", at: Long = 15_000, album: String? = null, mbid: String? = null) = LastFmRecentTrack("Artist", title, at, album, mbid)
    /** The play counts after one refresh of [rows] from 10,000 s to 20,000 s, with [pages] of recent plays and [answer] as song info. */
    private fun counts(rows: List<LastFmTrack>, vararg pages: List<LastFmRecentTrack>, answer: (LastFmTrack) -> LastFmTrack?): List<Pair<String, Long>> = runBlocking {
        val sync = LastFmSync(object : QuickApi() {
            override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmRecentPage(number, pages.size, pages[number - 1])
            override suspend fun info(username: String, track: LastFmTrack) = answer(track)
        }, {})
        sync.refresh("user", LastFmSnapshot("user", 0, rows, refreshBoundarySeconds = 10_000), 20_000).map { it.title to it.plays }
    }
    private fun songs(vararg plays: Long) = plays.map { "Song" to it }
    private fun controller(store: LastFmStore, api: LastFmApi, scope: CoroutineScope, clock: Long = 20_000_000, background: LastFmBackground? = null) =
        LastFmController(store, LastFmSync(api, {}), flowOf(LibrarySnapshot()), true, TestConsent(), scope, { clock }, background)
    private class Answer(url: URL, private val status: Int, private val body: String) : HttpURLConnection(url) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getInputStream() = if (status == 200) body.byteInputStream() else throw java.io.FileNotFoundException()
        override fun getErrorStream() = body.byteInputStream()
    }

    @Test fun quickRefreshFetchesOnlyRecentPagesAndAuthoritativeChangedSongCounts() = runBlocking {
        val requests = mutableListOf<String>(); val pauses = mutableListOf<Long>(); val progress = mutableListOf<LastFmProgress>()
        val sync = LastFmSync(object : QuickApi() {
            override suspend fun recent(username: String, number: Int, from: Long, through: Long): LastFmRecentPage {
                assertEquals("user", username); assertEquals(0L, from); assertEquals(200L, through)
                requests += "recent$number"
                return LastFmRecentPage(number, 2, listOf(LastFmRecentTrack("Artist", "Song", 150L + number, "Album")))
            }
            override suspend fun info(username: String, track: LastFmTrack): LastFmTrack {
                requests += "info"; assertEquals(song.key, track.key)
                return track.copy(plays = 25, durationMs = 240_000)
            }
        }, { pauses += it })
        val result = sync.refresh("user", archive(), 200, { progress += it })
        assertEquals(listOf("recent1", "recent2", "info"), requests)
        assertEquals(listOf(500L, 500L), pauses)
        assertEquals(1000, result.size); assertEquals(25L, result.single { it.key == song.key }.plays)
        assertEquals(240_000L, result.single { it.key == song.key }.durationMs)
        assertEquals(20L, archive().tracks.first().plays)
        assertEquals(100, progress.last().percent); assertEquals(1, progress.last().songs)
        assertEquals(1, progress.last().artists); assertEquals(1, progress.last().albums)
        assertFalse(progress.last().label.contains("Page"))
    }

    @Test fun aRefreshOfManySongsNeverPagesThroughTheWholeAccount() {
        val rows = (1..15_000).map { LastFmTrack("Artist", "Song $it", 5) } + LastFmTrack("Artist", "Song 1", 3, "Live")
        val plays = (1..300).map { play("Song $it") }
        val result = counts(rows, plays.take(200), plays.drop(200)) { if (it.title == "Song 2") it.copy(title = "Other", plays = 99) else it.copy(plays = 10) }
        assertEquals(listOf("Song 1" to 7L, "Song 2" to 6L, "Song 3" to 10L), result.take(3))
        assertEquals(listOf("Song 300" to 10L, "Song 301" to 5L), result.subList(299, 301))
        assertEquals(15_001, result.size); assertEquals("Song 1" to 3L, result.last())
    }

    @Test fun aSongFollowsItsLastFmTotalUnlessThatIsBelowTheSumOfItsRows() {
        assertEquals("A play during the full scan is in the rows already", songs(60, 40), counts(two, listOf(play())) { it.copy(plays = 100) })
        assertEquals("Rows counted apart", songs(62, 40), counts(two, listOf(play(), play(at = 16_000))) { it.copy(plays = 62) })
        assertEquals("Plays deleted at Last.fm", songs(56), counts(listOf(archived), listOf(play())) { it.copy(plays = 56) })
        assertEquals("Same album", songs(60, 41), counts(two, listOf(play(album = "album"))) { it.copy(plays = 101) })
        assertEquals("Same recording before same album", songs(60, 40, 6), counts(two + archived.copy(plays = 5, mbid = "id"),
            listOf(play(album = "Album", mbid = "ID"))) { it.copy(plays = 106) })
    }

    @Test fun aSongIsAskedForAndStoredUnderTheNameLastFmCounts() {
        assertEquals("The archived spelling is asked", songs(60), counts(listOf(archived), listOf(play("SONG"))) { it.copy(plays = if (it.title == "Song") 60 else 2) })
        val both = listOf(play("X"), play("Y"))
        val asY: (LastFmTrack) -> LastFmTrack = { it.copy(title = "Y", plays = 51) }
        assertEquals("An archived X keeps its own count", listOf("X" to 4L, "Y" to 50L),
            counts(listOf(archived.copy(title = "X", plays = 3), archived.copy(title = "Y", plays = 50)), both.take(1), answer = asY))
        assertEquals("A new X is stored as Y", listOf("Y" to 51L), counts(emptyList(), both, answer = asY))
    }

    @Test fun playsAroundASyncStartCountExactlyOnce() {
        assertEquals("Playing when the last sync started", songs(61), counts(listOf(archived), listOf(play(at = 9_900))) { it.copy(plays = 61) })
        val rows = listOf(archived)
        assertEquals("Start included, end left for the next refresh", songs(61), counts(rows, listOf(play(at = 20_000), play(at = 10_000))) { null })
        assertEquals("Repeated on page 2", songs(62), counts(rows, listOf(play(at = 16_000), play()), listOf(play())) { null })
        assertEquals("Only in the look-back", songs(60), counts(rows, listOf(play(at = 9_900), play("New", 9_900))) { null })
        assertEquals("A new song without usable info", songs(60) + ("New" to 2L), counts(rows, listOf(play("New"), play("New", 16_000))) { null })
    }

    @Test fun songInfoWithoutACountAddsThePlaysAndEveryOther404FailsTheSync() {
        val recent = """{"recenttracks":{"track":{"artist":{"#text":"Artist"},"name":"Song","date":{"uts":"15000"}},"@attr":{"page":"1","totalPages":"1"}}}"""
        val unknown = """{"error":6,"message":"Track not found"}"""
        for ((recentAnswer, infoAnswer, succeeds) in listOf(Triple(200 to recent, 404 to unknown, true), Triple(200 to recent, 200 to unknown, true),
            Triple(200 to recent, 200 to """{"track":{"artist":{"name":"Artist"},"name":"Song","playcount":"999"}}""", true),
            Triple(200 to recent, 404 to "<html>", false), Triple(404 to unknown, 404 to unknown, false))) controllerTest { scope ->
            val store = MemoryStore(saved)
            val api = HttpLastFmApi("fixture-key", TestConsent(), connectionFactory = { url ->
                val (status, body) = if (url.query.contains("track.getInfo")) infoAnswer else recentAnswer
                Answer(url, status, body)
            })
            assertEquals("$recentAnswer $infoAnswer", succeeds, controller(store, api, scope).syncInBackground("user", "attempt"))
            assertEquals(listOf(archived.copy(plays = if (succeeds) 61 else 60)), store.saved.snapshot!!.tracks)
            if (!succeeds) assertEquals(saved.snapshot, store.saved.snapshot)
            assertEquals(saved.mappings, store.saved.mappings)
        }
    }

    @Test fun aRefreshThatCannotRunSaysWhyBeforeItSavesOrRequestsAnything() {
        for ((user, clock, reason) in listOf(Triple("other", 20_000_000L, "There is no archive"), Triple("user", 9_999_000L, "This device's clock is earlier"))) controllerTest { scope ->
            val store = MemoryStore(saved); val controller = controller(store, QuickApi(), scope, clock)
            assertFalse(controller.syncInBackground(user, "attempt"))
            assertTrue(controller.state.value.problem, controller.state.value.problem.orEmpty().startsWith(reason))
            assertEquals(0, store.writes); assertEquals(saved, store.saved)
        }
    }

    @Test fun aLostConnectionKeepsTheArchiveAndItsPosition() = controllerTest { scope ->
        val store = MemoryStore(saved)
        val controller = controller(store, object : QuickApi() {
            override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmRecentPage(1, 1, listOf(play(), play("Next")))
            override suspend fun info(username: String, track: LastFmTrack) = if (track.title == "Song") track.copy(plays = 61) else throw LastFmFailure("Offline")
        }, scope)
        assertFalse(controller.syncInBackground("user", "attempt"))
        assertEquals("Offline", controller.state.value.problem); assertEquals(saved.snapshot, store.saved.snapshot)
    }

    @Test fun everySyncIsQueuedAndRunsUnderTheKindChosenAtThePress() {
        for ((user, fullRescan, kind) in listOf(Triple("user", false, "Refreshing"), Triple("user", true, "Full rescan"), Triple("other", false, "First sync"))) controllerTest { scope ->
            val queued = CompletableDeferred<Pair<Boolean, String>>(); val shown = mutableSetOf<String>()
            val controller = controller(MemoryStore(saved), object : QuickApi() {
                override suspend fun page(username: String, number: Int) = LastFmPage(1, 1, listOf(song))
                override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmRecentPage(1, 1, emptyList())
            }, scope, background = object : LastFmBackground {
                override suspend fun enqueue(username: String, fullRescan: Boolean, kind: String) { queued.complete(fullRescan to kind) }
                override fun cancel() = Unit
            })
            controller.ready(); controller.sync(user, fullRescan)
            val (full, name) = withTimeout(3000) { queued.await() }
            assertEquals(kind != "Refreshing", full); assertEquals(kind, name)
            assertTrue(controller.syncInBackground(user, "attempt", full) { shown += it.kind }); assertEquals(setOf(kind), shown)
        }
    }

    @Test fun explicitFullRescanNeverUsesRecentOrTrackInfoEndpoints() = runBlocking {
        var calls = 0
        val sync = LastFmSync(object : QuickApi() {
            override suspend fun page(username: String, number: Int): LastFmPage { calls++; return LastFmPage(1, 1, listOf(song)) }
        }, {})
        assertEquals(listOf(song), sync.fetch("user")); assertEquals(1, calls)
    }

    @Test fun recentParserIgnoresNowPlayingAndInfoNeverSubstitutesGlobalPlayCounts() {
        val recent = LastFmResponses.recent("""{"recenttracks":{"track":[{"artist":{"#text":"Artist"},"name":"Playing","@attr":{"nowplaying":"true"}},{"artist":{"#text":"Artist"},"name":"Song","mbid":null,"date":{"uts":"150"}}],"@attr":{"page":"1","totalPages":"1"}}}""")
        assertEquals(listOf(LastFmRecentTrack("Artist", "Song", 150)), recent.tracks)
        val info = LastFmResponses.info("""{"track":{"artist":{"name":"Artist"},"name":"Song","duration":"240000","userplaycount":"12","playcount":"999999"}}""", song)!!
        assertEquals(12L, info.plays); assertEquals(240_000L, info.durationMs)
        assertNull("Global playcount is never an account total",
            LastFmResponses.info("""{"track":{"artist":{"name":"Artist"},"name":"Song","playcount":"999999"}}""", song))
        val top = LastFmResponses.parse("""{"toptracks":{"track":[{"artist":"Artist","name":"Song","playcount":"12","duration":"240"}],"@attr":{"page":"1","totalPages":"1"}}}""")
        assertEquals(240_000L, top.tracks.single().durationMs)
        val unknown = LastFmResponses.parse("""{"toptracks":{"track":[{"artist":"Artist","name":"Song","playcount":"12","duration":"0"}],"@attr":{"page":"1","totalPages":"1"}}}""")
        assertNull(unknown.tracks.single().durationMs)
    }

    @Test fun aCancelledOrConsentRevokedQuickRefreshMakesNoSubsequentRequest() = runBlocking {
        var allowed = true; var infos = 0
        val sync = LastFmSync(object : QuickApi() {
            override suspend fun recent(username: String, number: Int, from: Long, through: Long): LastFmRecentPage {
                allowed = false; return LastFmRecentPage(1, 1, listOf(LastFmRecentTrack("Artist", "Song", 150)))
            }
            override suspend fun info(username: String, track: LastFmTrack): LastFmTrack { infos++; return track.copy(plays = 50) }
        }, {})
        try { sync.refresh("user", archive(), 200, mayRequest = { allowed }); fail("Consent off must stop the refresh") }
        catch (_: LastFmFailure) { }
        assertEquals(0, infos); assertEquals(20L, archive().tracks.first().plays)
    }
}
