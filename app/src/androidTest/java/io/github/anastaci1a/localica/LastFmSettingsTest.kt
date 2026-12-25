package io.github.anastaci1a.localica

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.lastfm.*
import io.github.anastaci1a.localica.library.*
import io.github.anastaci1a.localica.statistics.ListeningStatistics
import io.github.anastaci1a.localica.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import java.io.File

class LastFmSettingsTest {
    private val compose = localicaComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(FreshSystemIme()).around(compose)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val song = Track("song", "Song", "Artist", "Album", 1000, "song.mp3", "song.mp3")

    @Test fun rootSearchReachesReviewBeforeTheFirstSync() = searchReview("Review matches", false)

    @Test fun rootSearchReachesTheMatchGroupWithAnArchive() = searchReview("Match group", true)

    private fun searchReview(query: String, hasArchive: Boolean) = withTestScope { scope ->
        val remote = LastFmTrack("Artist", "Ambiguous", 9)
        val saved = SavedLastFm("fixture-user", snapshot = if (hasArchive)
            LastFmSnapshot("fixture-user", 100_000, listOf(remote), localBaseline = emptyMap()) else null)
        val store = object : LastFmStore {
            override suspend fun read() = saved
            override suspend fun write(value: SavedLastFm) = error("Search must not change saved data")
        }
        val library = LibrarySnapshot(tracks = listOf(song.copy(title = "Ambiguous", album = "A"),
            song.copy(id = "other", title = "Ambiguous", album = "B")))
        val controller = LastFmController(store, LastFmSync(LastFmApi { _, _ -> error("Search must not sync") }, {}),
            flowOf(library), true, TestConsent(), scope)
        compose.setContent { LocalicaTheme {
            FolderSettings(LibraryUiState(library, loading = false), {}, {}, {},
                initialCategory = if (hasArchive) "Last.fm" else null, lastFmContent = { LastFmSettings(controller) })
        } }
        compose.waitUntil(5000) { !controller.state.value.loading &&
            (!hasArchive || controller.matches.value.review.size == 1) }
        if (hasArchive) {
            compose.onNodeWithText("Data").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Back from settings").performClick()
            compose.onNodeWithContentDescription("Back from settings").performClick()
        }
        compose.onNodeWithContentDescription("Search settings input").performTextReplacement(query)
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("search-result:$query").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("search-result:$query").performClick()
        val highlighted = if (hasArchive) "Listening statistics" else "Review matches"
        compose.onNodeWithTag("setting-highlight:$highlighted", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Review matches").performScrollTo().performClick()
        compose.onNodeWithTag("setting:Match group").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("lastfm-list-search").assertExists()
        if (hasArchive) compose.onNodeWithText("Artist — Ambiguous").performScrollTo().assertIsDisplayed()
        else compose.onNodeWithText("No songs in this group.").performScrollTo().assertIsDisplayed()
    }

    @Test fun unreadDataOffersOnlyTryAgainAndDelete() = withTestScope { scope ->
        val saved = SavedLastFm("fixture-user", snapshot = LastFmSnapshot("fixture-user", 100_000,
            listOf(LastFmTrack("Artist", "Song", 9)), localBaseline = emptyMap()))
        var readable = false
        val store = object : LastFmStore {
            override suspend fun read() = if (readable) saved else error("Unreadable fixture")
            override suspend fun write(value: SavedLastFm) = error("Unread data must not change")
        }
        val controller = LastFmController(store, LastFmSync(LastFmApi { _, _ -> error("Unread data must not sync") }, {}),
            flowOf(LibrarySnapshot()), true, TestConsent(), scope)
        compose.showLastFmSettings(controller)
        compose.waitUntil(5000) { controller.state.value.unread }
        compose.onNodeWithTag("lastfm-problem").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("lastfm-dashboard-sync").assertIsNotEnabled()
        compose.onNode(isToggleable() and hasText("Last.fm")).assertIsNotEnabled()
        compose.onNodeWithText("Data", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNode(isToggleable() and hasText("Keep syncing in the background")).assertIsNotEnabled()
        compose.onNodeWithTag("lastfm-delete").performScrollTo().assertIsEnabled()
        readable = true
        compose.onNodeWithTag("lastfm-reload").performScrollTo().performClick()
        compose.waitUntil(5000) { controller.state.value.saved == saved }
        compose.onNodeWithTag("lastfm-reload").assertDoesNotExist()
    }

    @Test fun settingsSyncReviewProviderSwitchAndDisconnectKeepLocalCountsUntouched() = withTestScope { scope ->
        val file = File(context.cacheDir, "lastfm-settings-${java.util.UUID.randomUUID()}.json")
        val snapshot = LibrarySnapshot(tracks = listOf(song, song.copy(id = "a", title = "Ambiguous", album = "A", fileName = "a.mp3"),
            song.copy(id = "b", title = "Ambiguous", album = "B", fileName = "b.mp3")))
        val store = FileLastFmStore(file)
        val controller = LastFmController(store, LastFmSync(LastFmApi { user, _ ->
            assertEquals("fixture-user", user)
            LastFmPage(1, 1, listOf(LastFmTrack("Artist", "Song", 42), LastFmTrack("Artist", "Ambiguous", 9), LastFmTrack("Absent", "Unmatched", 2)))
        }, {}), flowOf(snapshot), true, TestConsent(), scope, { 100_000 })
        val local = ListeningStatistics(mapOf("song" to 7L), mapOf("playlist" to 3L))
        try {
            compose.showLastFmSettings(controller, snapshot)
            compose.waitUntil(5000) { !controller.state.value.loading }
            val username = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("lastfm-username")), useUnmergedTree = true)
            username.performTextInput("fixture-user")
            compose.onNodeWithTag("lastfm-first-sync").assertTextEquals("The first sync reads the whole account.")
            compose.onNodeWithTag("lastfm-sync").performScrollTo().performClick()
            compose.waitUntil(5000) { !controller.state.value.syncing && controller.matches.value.counts["song"] == 42L }
            compose.onNodeWithTag("lastfm-review-summary").performScrollTo().assertTextEquals("1 matched · 1 to review")
            compose.onNodeWithText("Data", useUnmergedTree = true).performScrollTo().performClick()
            username.performTextReplacement("other")
            compose.onNodeWithTag("lastfm-first-sync").assertTextEquals("First sync of other. It replaces the archive of fixture-user.")
            username.performTextReplacement("fixture-user")
            compose.onNodeWithTag("lastfm-first-sync").assertDoesNotExist()
            compose.onNode(isToggleable() and hasText("Use Last.fm counts")).performScrollTo().performClick()
            compose.waitUntil(5000) { controller.state.value.saved.useCounts }
            assertEquals(42L, runBlocking { controller.applyTo(flowOf(local)).first().tracks["song"] })
            compose.onNodeWithText("Matches", useUnmergedTree = true).performScrollTo().performClick()
            compose.onNodeWithText("Artist — Ambiguous").performScrollTo().performClick()
            compose.onNodeWithTag("lastfm-match-field").performClick()
            compose.onNodeWithText("Ambiguous · Artist · A").performScrollTo().performClick()
            compose.onNodeWithText("Select").performClick()
            compose.onNodeWithContentDescription("Use selection").performClick()
            compose.waitUntil(5000) { controller.matches.value.review.isEmpty() }
            assertEquals("a", runBlocking { store.read().mappings.values.single() })
            compose.onNodeWithText("Data").performScrollTo().performClick()
            compose.onNode(isToggleable() and hasText("Use Last.fm counts")).performScrollTo().performClick()
            compose.waitUntil(5000) { !controller.state.value.saved.useCounts }
            assertEquals(local, runBlocking { controller.applyTo(flowOf(local)).first() })
            assertEquals(7L, local.tracks["song"])
            assertEquals(42L, runBlocking { store.read().snapshot!!.tracks.first().plays })
            compose.onNodeWithTag("lastfm-disconnect").performScrollTo().performClick()
            compose.waitUntil(5000) { controller.state.value.saved.username.isEmpty() && !controller.state.value.saved.active }
            assertNotNull(runBlocking { store.read().snapshot })
            assertTrue(runBlocking { store.read().mappings.isNotEmpty() })
            compose.onNodeWithTag("lastfm-delete").performScrollTo().performClick()
            compose.onNodeWithText("Cancel").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("Delete synced data").fetchSemanticsNodes().isEmpty() }
            assertNotNull(runBlocking { store.read().snapshot })
            compose.onNodeWithTag("lastfm-delete").performScrollTo().performClick()
            compose.onNodeWithText("Delete synced data").performClick()
            compose.waitUntil(5000) { controller.state.value.saved.snapshot == null }
            val persisted = runBlocking { FileLastFmStore(file).read() }
            assertNull(persisted.snapshot); assertTrue(persisted.mappings.isEmpty()); assertFalse(persisted.useCounts)
            assertEquals(local, runBlocking { controller.applyTo(flowOf(local)).first() })
        } finally { scope.cancel(); file.delete(); File(file.path + ".bak").delete() }
    }

    @Test fun missingBundledKeyDisablesSyncAndNeverCallsTheApi() =
        assertSyncDisabled(false, TestConsent(), "Last.fm is disabled in this build: no bundled API key.", "disabled")

    @Test fun onlineConsentOffDisablesSyncAndNeverCallsTheApi() =
        assertSyncDisabled(true, TestConsent(false), "Online features are off. Enable them to sync.", "Online features are off")

    private fun assertSyncDisabled(hasBundledKey: Boolean, consent: TestConsent, notice: String, problem: String) = withTestScope { scope ->
        val file = File(context.cacheDir, "lastfm-disabled-${java.util.UUID.randomUUID()}.json")
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val controller = LastFmController(FileLastFmStore(file), LastFmSync(LastFmApi { _, _ -> calls.incrementAndGet(); error("No network") }, {}),
            flowOf(LibrarySnapshot()), hasBundledKey, consent, scope)
        try {
            compose.showLastFmSettings(controller)
            compose.onNodeWithText(notice).assertIsDisplayed()
            // A disabled text field publishes no SetText action, so select the editor by its editable text instead.
            compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and hasAnyAncestor(hasTestTag("lastfm-username")),
                useUnmergedTree = true).assertIsNotEnabled()
            compose.onNodeWithTag("lastfm-sync").assertIsNotEnabled()
            controller.sync("fixture-user")
            compose.waitUntil(5000) { controller.state.value.problem?.contains(problem) == true }
            assertEquals(0, calls.get())
            assertNull(controller.state.value.saved.snapshot)
        } finally { scope.cancel(); file.delete() }
    }
}
