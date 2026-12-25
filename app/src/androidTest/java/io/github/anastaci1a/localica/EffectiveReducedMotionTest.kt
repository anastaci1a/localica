package io.github.anastaci1a.localica

import io.github.anastaci1a.localica.localicaRunComposeUiTest as runComposeUiTest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Test

/** Controlled context coverage complements the separate real-window/system observer test. */
@OptIn(ExperimentalTestApi::class)
class EffectiveReducedMotionTest {
    @Test fun liveInheritedPolicyPreservesSelectionAndCancellation() {
        val scale = object : MotionDurationScale {
            override var scaleFactor by mutableFloatStateOf(1f)
        }
        runComposeUiTest(effectContext = scale) {
            var appReduced by mutableStateOf(false)
            var selected by mutableIntStateOf(0)
            var effective = true
            setContent {
                val reduced = rememberEffectiveReducedMotion(appReduced)
                SideEffect { effective = reduced }
                FixtureTime.WithClock {
                    EngineRecord(reduced = reduced) {
                        LocalicaTheme {
                            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                                Box(Modifier.width(280.dp)) {
                                    GlassChoices(listOf("First", "Second"), selected) { selected = it }
                                }
                            }
                        }
                    }
                }
            }
            runOnIdle { assertFalse(effective); scale.scaleFactor = 0f }
            runOnIdle { assertTrue(effective) }
            onNodeWithText("Second").performClick().assertIsSelected()
            runOnIdle { assertEquals(1, selected); appReduced = true; scale.scaleFactor = 1f }
            runOnIdle { assertTrue("App preference survives system re-enable", effective) }
            onNodeWithText("First").performClick().assertIsSelected()
            onNodeWithText("First").performTouchInput {
                down(center); moveBy(Offset(0f, height.toFloat())); cancel()
            }
            runOnIdle { assertEquals("Cancelled drag preserves selection", 0, selected); scale.scaleFactor = 0f }
            runOnIdle { assertTrue(effective); appReduced = false }
            runOnIdle { assertTrue("System preference survives app re-enable", effective) }
            onNodeWithText("First").performTouchInput {
                down(center); moveBy(Offset(0f, height.toFloat())); up()
            }
            runOnIdle { assertEquals("Reduced motion preserves drag selection", 1, selected); scale.scaleFactor = .5f }
            runOnIdle { assertFalse("Positive scale retains normal policy", effective) }
            onNodeWithText("Second").performClick().assertIsSelected()
        }
    }

    @Test fun rootBoundFactSnapsTheListReturnUnderAZeroWindowScale() = runComposeUiTest(effectContext = object : MotionDurationScale { override val scaleFactor = 0f }) {
        val tracks = (0..99).map { io.github.anastaci1a.localica.library.Track("r1:$it", "Song $it", fileName = "$it.mp3", relativePath = "$it.mp3") }
        val settings = io.github.anastaci1a.localica.navigation.InterfaceSettings(tabs = listOf(io.github.anastaci1a.localica.navigation.MainTab.Songs, io.github.anastaci1a.localica.navigation.MainTab.Albums))
        setContent { LocalicaUiRoot(LocalicaUiRootState(settings)) { LocalicaTheme { LocalicaScreen(LibraryUiState(io.github.anastaci1a.localica.library.LibrarySnapshot(
            listOf(io.github.anastaci1a.localica.library.FolderSelection("root", "Music")), tracks), loading = false),
            io.github.anastaci1a.localica.playback.PlaybackState(connected = true), {}, {}, {}, {}, {}, {}) } } }
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("Song 0").fetchSemanticsNodes().isNotEmpty() }
        val list = onNodeWithTag("browser-list").performScrollToIndex(65)
        mainClock.autoAdvance = false
        onNodeWithTag("tab-option-0").performTouchInput { click() }
        mainClock.advanceTimeBy(160)
        assertEquals("Reselection lands at the top, not along the 500 ms frame ease", 0f,
            list.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value(), 0f)
    }

    /** #1125: the tag editor's dialogs are declared beside the screen, not inside it, so only the root can give them the fact. */
    @Test fun tagEditorBesideTheScreenHoldsTheEffectiveFact() {
        val scale = object : MotionDurationScale {
            override var scaleFactor by mutableFloatStateOf(1f)
        }
        val controller = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LocalicaApplication).tagEditing
        val track = io.github.anastaci1a.localica.library.Track("reduced-motion:missing", "Reduced song", fileName = "reduced.mp3", relativePath = "reduced.mp3")
        runComposeUiTest(effectContext = scale) {
            val root = LocalicaUiRootState(io.github.anastaci1a.localica.navigation.InterfaceSettings(reducedMotion = true))
            val held = mutableListOf<Boolean>()
            setContent { LocalicaUiRoot(root) { LocalicaTheme {
                TagEditorHost(controller) {}
                checkNotNull(LocalGlassDialogs.current).entries.filter { it.mounted }.forEach { entry ->
                    CompositionLocalProvider(entry.locals) {
                        val reduced = LocalReducedMotion.current
                        SideEffect { held += reduced }
                    }
                }
            } } }
            runOnIdle { assertFalse("The fixture must not interrupt an editing job", controller.state.value.busy); controller.open(listOf(track)) }
            try {
                waitUntil(timeoutMillis = 5000) { onAllNodesWithTag("tag-editor-sheet", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle {
                    assertTrue("The open editor is observed", held.isNotEmpty())
                    assertTrue("App setting, from the editor's first frame: $held", held.all { it })
                    root.settings.value = root.settings.value.copy(reducedMotion = false)
                }
                runOnIdle { assertFalse("Neither source leaves full motion", held.last()); scale.scaleFactor = 0f }
                runOnIdle { assertTrue("A respected system scale of 0", held.last()) }
            } finally { runOnIdle { controller.close() } }
        }
    }

    /** #1133: opened without a launch presentation, as a restored edit is, the editor has only the root to give it these. */
    @Test fun tagEditorBesideTheScreenHoldsTheChosenSpeedGlassTransitionAndGray() {
        val controller = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LocalicaApplication).tagEditing
        val track = io.github.anastaci1a.localica.library.Track("root-settings:missing", "Chosen song", fileName = "chosen.mp3", relativePath = "chosen.mp3")
        val chosen = io.github.anastaci1a.localica.navigation.InterfaceSettings(animationSpeedTenths = 5, glass = io.github.anastaci1a.localica.navigation.GlassAppearance(contrast = 0f),
            artworkTransition = io.github.anastaci1a.localica.navigation.ArtworkTransition.Carousel, grayTone = 1f)
        runComposeUiTest {
            val root = LocalicaUiRootState(chosen)
            val speeds = mutableListOf<Float>()
            val glasses = mutableListOf<io.github.anastaci1a.localica.navigation.GlassAppearance>()
            val transitions = mutableListOf<io.github.anastaci1a.localica.navigation.ArtworkTransition>()
            val grays = mutableListOf<androidx.compose.ui.graphics.Color>()
            setContent { LocalicaUiRoot(root) { LocalicaTheme {
                TagEditorHost(controller) {}
                checkNotNull(LocalGlassDialogs.current).entries.filter { it.mounted }.forEach { entry ->
                    CompositionLocalProvider(entry.locals) {
                        val speed = LocalMotionSpeed.current; val glass = LocalGlassAppearance.current; val transition = LocalArtworkTransition.current
                        val gray = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        SideEffect { speeds += speed; glasses += glass; transitions += transition; grays += gray }
                    }
                }
            } } }
            runOnIdle { assertFalse("The fixture must not interrupt an editing job", controller.state.value.busy); controller.open(listOf(track)) }
            try {
                waitUntil(timeoutMillis = 5000) { onAllNodesWithTag("tag-editor-sheet", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle {
                    assertTrue("The open editor is observed", speeds.isNotEmpty())
                    assertEquals("Chosen speed, from the editor's first frame", setOf(chosen.legacyMotionSpeed), speeds.toSet())
                    assertEquals("Chosen glass, from the editor's first frame", setOf(chosen.glass), glasses.toSet())
                    assertEquals("Chosen artwork transition, from the editor's first frame", setOf(chosen.artworkTransition), transitions.toSet())
                    assertEquals("Chosen gray, from the editor's first frame", setOf(androidx.compose.ui.graphics.Color(.54f, .54f, .552f)), grays.toSet())
                    root.settings.value = io.github.anastaci1a.localica.navigation.InterfaceSettings()
                }
                runOnIdle {
                    assertEquals("A changed speed reaches the open editor", 4f / 3f, speeds.last(), 0f)
                    assertEquals("Changed glass reaches the open editor", io.github.anastaci1a.localica.navigation.GlassAppearance(), glasses.last())
                    assertEquals("A changed transition reaches the open editor", io.github.anastaci1a.localica.navigation.ArtworkTransition.BlurThrough, transitions.last())
                    assertEquals("A changed gray reaches the open editor", androidx.compose.ui.graphics.Color(.324f, .324f, .336f), grays.last())
                }
            } finally { runOnIdle { controller.close() } }
        }
    }
}
