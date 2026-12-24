package io.github.anastaci1a.localica

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import io.github.anastaci1a.localica.library.FolderSelection
import io.github.anastaci1a.localica.library.LibrarySnapshot
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.browse.*
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.spec.*
import io.github.anastaci1a.localica.ui.engine.expansionDuration
import kotlin.math.ceil
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SettingsOptionsTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var popupSpec: UiSpec
    private var popupSpeed = Float.NaN

    @Composable private fun OriginTheme(reduced: Boolean, content: @Composable () -> Unit) {
        EngineTheme(reduced = reduced) {
            val spec = LocalUiSpec.current.spec
            val speed = LocalMotionSpeed.current
            SideEffect { popupSpec = spec; popupSpeed = speed }
            CompositionLocalProvider(LocalReducedMotion provides reduced, content = content)
        }
    }

    private fun awaitPopupState(title: String, state: String, foregroundReady: () -> Boolean = { true }, condition: () -> Boolean) {
        // Native admission can split an intent into two flights. Bound each by the
        // active expansion law at maximum admitted viewport travel, from rest over
        // the full phase range. Velocity and partial travel can only shorten it.
        val domain = requireNotNull(popupSpec.geometry)
        val timeScale = if (popupSpeed == 4f / 3f) 1.0 else (4.0 / 3) / popupSpeed.toDouble()
        val horizon = if (popupSpec.access == MotionAccess.Reduced) 2 * domain.maxDisplayIntervalSeconds.toDouble()
            else expansionDuration(popupSpec.expansion, domain.maxViewportDiagonalPx.toDouble(),
                domain.referenceTravelPx.toDouble(), 0.0, 0.0, 1.0, timeScale, domain.maxDisplayIntervalSeconds.toDouble())
        // Twelve frames cover native admission, the six-frame home receipt and retirement.
        val budget = ceil(2 * horizon * 1000).toLong() + 12 * 16L
        val start = compose.mainClock.currentTime
        while (!(compose.runOnIdle(condition) && foregroundReady())) {
            assertTrue("$title must $state within the active popup law ($budget ms of test time)",
                compose.mainClock.currentTime - start < budget)
            compose.mainClock.advanceTimeByFrame()
            // Native Dialog attachment and home presentation need Android traversal between frames.
            compose.waitForIdle()
        }
    }

    private fun assertAnchoredPopup(host: GlassDialogs, title: String, reduced: Boolean, editBeforeCancel: () -> Unit = {}) {
        assertEquals("$title uses the requested Engine motion access",
            if (reduced) MotionAccess.Reduced else MotionAccess.Standard, popupSpec.access)
        assertEquals("$title uses Standard animation speed", 4f / 3f, popupSpeed, 0f)
        compose.onNodeWithText(title).performScrollTo()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(title).performClick()
            var animated = false
            // Reduced expansion can finish before the foreground's semantics recomposition.
            // Query merged semantics outside runOnIdle, within the same law-bounded wait.
            awaitPopupState(title, "open from its retained settings source", foregroundReady = {
                compose.onAllNodesWithText("Cancel", substring = false).fetchSemanticsNodes().size == 1
            }) {
                val anchor = host.entries.singleOrNull { it.mounted && it.placement != GlassPlacement.Page }?.anchor
                if (anchor != null && anchor.contact.expansion.value > 0f && anchor.contact.expansion.value < 1f) animated = true
                anchor != null && anchor.triggerMounted && anchor.hidden && anchor.bounds.width > 0f &&
                    anchor.bounds.height > 0f && anchor.face != null && anchor.modalPresent && anchor.contact.expansion.value == 1f
            }
            if (!reduced) assertTrue("$title opens at Standard speed through animated frames", animated)
            val origin = compose.runOnIdle { host.entries.single { it.mounted && it.placement != GlassPlacement.Page }.anchor }
            editBeforeCancel()
            compose.onNodeWithText("Cancel", substring = false).performClick()
            var animatedReturn = false
            awaitPopupState(title, "restore its retained settings source after Cancel") {
                val phase = origin.contact.expansion.value
                if (phase > 0f && phase < 1f) animatedReturn = true
                !origin.hidden && !origin.modalPresent
            }
            if (!reduced) assertTrue("$title returns at Standard speed through animated frames", animatedReturn)
            compose.runOnIdle { assertTrue("Cancellation restores the same physical settings source", origin.triggerMounted) }
            compose.onNodeWithText(title).assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun addMainTabUsesItsSettingsLinkAsTheRetainedPopupOrigin() = addMainTabRetainedOrigin(reduced = true)

    @Test fun addMainTabUsesItsSettingsLinkAsTheRetainedPopupOriginAtStandardSpeed() = addMainTabRetainedOrigin(reduced = false)

    private fun addMainTabRetainedOrigin(reduced: Boolean) {
        lateinit var host: GlassDialogs
        compose.setContent { OriginTheme(reduced) {
            host = requireNotNull(LocalGlassDialogs.current)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                InterfaceSettingsControls(InterfaceSettings(tabs=listOf(MainTab.Home)),onChange={ fail("Cancelled choice must not save") })
            }
        } }
        repeat(2) { assertAnchoredPopup(host, "Add main tab", reduced) }
    }

    @Test fun addLibraryFilterUsesItsSettingsLinkAsTheRetainedPopupOrigin() = addLibraryFilterRetainedOrigin(reduced = true)

    @Test fun addLibraryFilterUsesItsSettingsLinkAsTheRetainedPopupOriginAtStandardSpeed() = addLibraryFilterRetainedOrigin(reduced = false)

    private fun addLibraryFilterRetainedOrigin(reduced: Boolean) {
        lateinit var host: GlassDialogs
        compose.setContent { OriginTheme(reduced) {
            host = requireNotNull(LocalGlassDialogs.current)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                LibraryFilterSettings(LibraryFilters(visible=emptyList())) { fail("Cancelled choice must not save") }
            }
        } }
        repeat(2) { assertAnchoredPopup(host, "Add library filter", reduced) }
    }

    @Test fun scannerDurationDialogUsesItsRealSettingsOrigin() = scannerDurationRetainedOrigin(reduced = true)

    @Test fun scannerDurationDialogUsesItsRealSettingsOriginAtStandardSpeed() = scannerDurationRetainedOrigin(reduced = false)

    private fun scannerDurationRetainedOrigin(reduced: Boolean) {
        val preferences = io.github.anastaci1a.localica.scanner.ScanPreferences(InstrumentationRegistry.getInstrumentation().targetContext)
        val originalOptions = preferences.read("")
        val originalLaunchFlags = preferences.scanOnLaunch to preferences.fullScanOnLaunch
        lateinit var host: GlassDialogs
        compose.setContent { OriginTheme(reduced) {
            host = requireNotNull(LocalGlassDialogs.current)
            FolderSettings(LibraryUiState(loading=false),{},{},{},initialCategory="Scanner")
        } }
        repeat(2) {
            assertAnchoredPopup(host, "Exclude short files", reduced) {
                compose.onNode(hasSetTextAction() and !hasContentDescription("Search settings input")).performTextReplacement("17")
            }
            compose.runOnIdle {
                assertEquals("Cancelling an edited duration preserves scanner rules", originalOptions, preferences.read(""))
                assertEquals(originalLaunchFlags, preferences.scanOnLaunch to preferences.fullScanOnLaunch)
            }
        }
    }

    @Test fun folderExclusionsAndRemovalConfirmationHaveIndependentRestorableOrigins() = folderExclusionsRetainedOrigins(reduced = true)

    @Test fun folderExclusionsAndRemovalConfirmationHaveIndependentRestorableOriginsAtStandardSpeed() = folderExclusionsRetainedOrigins(reduced = false)

    private fun folderExclusionsRetainedOrigins(reduced: Boolean) {
        val root = "content://synthetic-origin"
        val preferences = io.github.anastaci1a.localica.scanner.ScanPreferences(InstrumentationRegistry.getInstrumentation().targetContext)
        val originalOptions = preferences.read(root)
        lateinit var host: GlassDialogs
        compose.setContent { OriginTheme(reduced) {
            host = requireNotNull(LocalGlassDialogs.current)
            FolderSettings(LibraryUiState(LibrarySnapshot(folders=listOf(FolderSelection("content://synthetic-origin","Synthetic origin"))),loading=false),
                {},{}, { fail("Cancelled removal cannot remove the folder") }, initialCategory="Folders to scan")
        } }
        compose.onNodeWithText("Synthetic origin").performScrollTo().performClick()
        repeat(2) {
            assertAnchoredPopup(host, "Excluded subfolders", reduced) {
                compose.onNodeWithText("Both scans skip these paths when Include subfolders is on.", substring = true).assertIsDisplayed()
                compose.onNodeWithText("Run Full scan to remove indexed songs from excluded paths.", substring = true).assertIsDisplayed()
                compose.onNode(hasSetTextAction() and !hasContentDescription("Search settings input")).performTextReplacement("Synthetic/Cancelled")
            }
            assertAnchoredPopup(host, "Remove folder", reduced)
            compose.runOnIdle { assertEquals("Cancellation preserves the folder scan configuration", originalOptions, preferences.read(root)) }
        }
    }

    @Test fun rootSettingsSearchReachesScannerAndItsSharedFolderPages() {
        compose.setContent { LocalicaTheme { FolderSettings(LibraryUiState(loading = false), {}, {}, {}) } }
        compose.onNode(hasSetTextAction()).performTextInput("scanner")
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("search-result:Scanner").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Scanner").performClick()
        compose.onNodeWithContentDescription("Search settings input").assertDoesNotExist()
        compose.onNodeWithText("Folders to scan").assertDoesNotExist()
        compose.onNodeWithText("Metadata read failures").performScrollTo().performClick()
        compose.onNodeWithText("No metadata read failures.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back from settings").performClick()
        compose.onNodeWithText("Scanner").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back from settings").performClick()
        compose.onNodeWithText("Library and tags").assertIsDisplayed()
        compose.onNodeWithText("Folders to scan").performClick()
        compose.onNodeWithText("Choose folder").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back from settings").performClick()
        compose.onNodeWithContentDescription("Back from settings").performClick()
        compose.onNodeWithContentDescription("Search settings input").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
    @Test fun quickScanIsSearchableAndKeepsTheExistingOptInPreference() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("scanner", 0)
        val keys = listOf("on-launch", "full-on-launch")
        val previous = keys.associateWith { if (store.contains(it)) store.getBoolean(it, false) else null }
        val preferences = io.github.anastaci1a.localica.scanner.ScanPreferences(context)
        val originalOptions = preferences.read("")
        try {
            store.edit().remove("on-launch").remove("full-on-launch").commit()
            assertFalse(preferences.scanOnLaunch)
            assertFalse(preferences.fullScanOnLaunch)
            compose.setContent { LocalicaTheme { FolderSettings(LibraryUiState(loading = false), {}, {}, {}) } }
            compose.onNode(hasSetTextAction()).performTextInput("Quick Scan")
            compose.waitUntil(5000) {
                compose.onAllNodesWithTag("search-result:Scanner").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Scanner").performClick()
            compose.onNodeWithText("Quick Scan adds new songs.", substring = true).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText("Quick Scan") and !isToggleable()).performScrollTo().assertExists()
            compose.onNodeWithText("Off scans only each chosen folder; on includes nested folders. Both scans skip excluded paths. Set exclusions in Library and tags → Folders to scan → choose a folder → Excluded subfolders.")
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Unknown durations are kept. Quick Scan keeps indexed songs. Run Full scan to apply changed rules to them.")
                .performScrollTo().assertIsDisplayed()
            val quick = hasText("Quick Scan") and isToggleable()
            val full = hasText("Full scan") and isToggleable()
            compose.onNode(quick).performScrollTo().performClick()
            compose.onNode(full).performScrollTo().performClick()
            compose.runOnIdle {
                assertTrue(preferences.scanOnLaunch)
                assertTrue(preferences.fullScanOnLaunch)
                assertEquals(originalOptions, preferences.read(""))
            }
            compose.onNodeWithText("Enable both", substring = true).performScrollTo().assertIsDisplayed()
            compose.onNode(quick).performScrollTo().performClick()
            compose.runOnIdle { assertFalse(preferences.scanOnLaunch); assertTrue(preferences.fullScanOnLaunch) }
            compose.onNodeWithContentDescription("Back from settings").performClick()
            compose.onNodeWithText("Scanner").performClick()
            compose.onNode(quick).performScrollTo().assertIsOff()
            compose.onNode(full).performScrollTo().assertIsOn()
            compose.runOnIdle { assertEquals(originalOptions, preferences.read("")) }
        } finally {
            val edit = store.edit()
            previous.forEach { (key, value) -> if (value == null) edit.remove(key) else edit.putBoolean(key, value) }
            edit.commit()
        }
    }
    @Test fun scannerShortcutSystemBackReturnsToCallerButHeaderBackVisitsParent() {
        var dismissed = 0
        compose.setContent { LocalicaTheme {
            FolderSettings(LibraryUiState(loading = false), { dismissed++ }, {}, {}, initialCategory = "Scanner")
        } }
        compose.onNodeWithText("Metadata read failures").performScrollTo().performClick()
        androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.onNodeWithText("Scanner").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, dismissed) }
        compose.onNodeWithContentDescription("Back from settings").performClick()
        compose.onNodeWithText("Library and tags").assertIsDisplayed()
        compose.onNodeWithText("Scanner").performClick()
        androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.runOnIdle { assertEquals(1, dismissed) }
    }
    @Test fun scannerPopupKeepsItsSizeAndSeparatesRepeatableQuickAndFullActions() {
        val state = androidx.compose.runtime.mutableStateOf(LibraryUiState(
            snapshot = io.github.anastaci1a.localica.library.LibrarySnapshot(folders = listOf(
                io.github.anastaci1a.localica.library.FolderSelection("content://music", "Music"))), loading = false))
        var quick = 0
        var full = 0
        compose.setContent { LocalicaTheme { ScannerPopup(state.value, {}, { full++ }, {}, { quick++ }) {} } }
        compose.onNodeWithText("Quick Scan").performScrollTo().performClick()
        compose.onNodeWithText("Full scan").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, quick); assertEquals(1, full) }
        val idleBounds = compose.onNodeWithTag("scanner-body").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { state.value = state.value.copy(scanning = true, scannedCount = 123,
            scanStatus = io.github.anastaci1a.localica.scanner.ScanState(running = true, totalFolders = 2)) }
        compose.onNodeWithText("Full scan").assertIsNotEnabled()
        compose.onNodeWithText("Quick Scan").assertIsNotEnabled()
        assertEquals(idleBounds, compose.onNodeWithTag("scanner-body").fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { state.value = state.value.copy(scanning = false,
            scanStatus = io.github.anastaci1a.localica.scanner.ScanState(message = "Scan complete.")) }
        compose.onNodeWithText("Quick Scan").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, quick); assertEquals(1, full) }
        assertEquals(idleBounds, compose.onNodeWithTag("scanner-body").fetchSemanticsNode().boundsInRoot)
    }
    @Test fun scannerPopupFollowsLiveCountWhileLibraryStateHoldsItsMilestone() {
        val state = LibraryUiState(snapshot = io.github.anastaci1a.localica.library.LibrarySnapshot(folders = listOf(
            io.github.anastaci1a.localica.library.FolderSelection("content://music", "Music"))), loading = false,
            scanning = true, scannedCount = 0,
            scanStatus = io.github.anastaci1a.localica.scanner.ScanState(running = true, totalFolders = 2))
        val progress = kotlinx.coroutines.flow.MutableStateFlow(io.github.anastaci1a.localica.scanner.ScanState(
            running = true, totalFolders = 2, count = 25))
        var popupCompositions = 0
        compose.setContent { LocalicaTheme {
            SideEffect { popupCompositions++ }
            ScannerPopup(state, {}, {}, {}, {}, progress) {}
        } }
        compose.onNodeWithText("25 files checked · 0/2 folders").assertExists()
        val before = compose.runOnIdle { popupCompositions }
        for (count in listOf(50, 75, 100)) {
            compose.runOnIdle { progress.value = progress.value.copy(count = count) }
            compose.onNodeWithText("$count files checked · 0/2 folders").assertExists()
        }
        compose.runOnIdle { assertEquals("Live counts must not recompose the popup owner", before, popupCompositions) }
        // An idle live source defers to the published library state.
        compose.runOnIdle { progress.value = progress.value.copy(running = false) }
        compose.onNodeWithText("0 files checked · 0/2 folders").assertExists()
    }
    @Test fun playlistViewChoicesPersistAndOverrideOnlyTheirCollection() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = BrowsePreferences(context)
        context.getSharedPreferences("browse-style", 0).edit().clear().commit()
        val route = BrowseRoute(MainTab.Playlists, MediaRef(MediaKind.Playlist, "playlist-a"), "Playlist A")
        var saved: BrowseStyle? = null
        try {
            compose.setContent { LocalicaTheme { BrowseSortDialog(route, prefs.read(route), false, {}, { style, override ->
                prefs.write(route, style, override); saved = style
            }, {}, presentationOnly = true) } }
            compose.onNodeWithText("Extra information").performClick()
            // This is the tenth option: scroll it clear of the dialog footer on
            // shorter viewports before injecting an actual touch.
            compose.onNodeWithText("Album Artist").performScrollTo().performClick()
            compose.onNodeWithText("Select", substring = false).performClick()
            // Dialog windows finish removal asynchronously on Android 16. Wait for the old
            // radio group to close before opening another with overlapping option labels.
            compose.waitUntil(5000) { compose.onAllNodes(hasText("Album Artist") and
                SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role,
                    androidx.compose.ui.semantics.Role.RadioButton)).fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText("Quick-search box").performScrollTo().assertExists()
            compose.onNodeWithText("Save only for this list").performClick()
            compose.onNodeWithText("Save").performClick()
            compose.runOnIdle {
                assertEquals(saved, BrowsePreferences(context).read(route))
                assertEquals(ExtraInfo.AlbumArtist, saved?.extraInfo)
                assertTrue(prefs.overridden(route))
                assertEquals(ExtraInfo.Automatic, prefs.read(route.copy(collection = MediaRef(MediaKind.Playlist, "playlist-b"))).extraInfo)
                prefs.reset(route)
                assertFalse(prefs.overridden(route))
            }
        } finally { context.getSharedPreferences("browse-style", 0).edit().clear().commit() }
    }
}


