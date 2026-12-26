package io.github.anastaci1a.localica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt

class SelectionPanelClearanceTest {
    @get:Rule val compose = createComposeRule()
    private var visible by mutableStateOf(false)
    private lateinit var panel: FloatingSelectionPanelState
    private lateinit var referenceOwner: io.github.anastaci1a.localica.ui.engine.ExpansionView

    private fun fixture(chrome: Int, reducedMotion: Boolean = false, inline: Boolean = false, cap: Int = 160,
        motionSpeed: Float = 1f) {
        compose.setContent { EngineTheme(reduced = reducedMotion) {
            CompositionLocalProvider(LocalMotionSpeed provides motionSpeed) {
            panel = rememberFloatingSelectionPanel(visible)
            // #749 follows the real #608 pill owner; it has no independent 220 ms clock.
            SideEffect {
                if (::referenceOwner.isInitialized) check(referenceOwner === panel.face.view)
                else referenceOwner = panel.face.view
            }
            CompositionLocalProvider(LocalBrowseObscuredInset provides (chrome.dp + panel.clearance)) {
                Box(Modifier.size(320.dp, 480.dp).background(Color.White).testTag("viewport")) {
                    if (inline) Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            Box(Modifier.align(Alignment.BottomEnd).size(48.dp).testTag("control"))
                        }
                        FloatingSelectionPanel(panel, Modifier.heightIn(max = cap.dp).testTag("panel-window")) {
                            Box(Modifier.fillMaxWidth().height(96.dp).background(Color.Red).testTag("panel"))
                        }
                        Spacer(Modifier.height(chrome.dp))
                    } else {
                    FloatingSelectionPanel(panel, Modifier.align(Alignment.BottomCenter).padding(bottom = chrome.dp).heightIn(max = cap.dp).testTag("panel-window")) {
                        Box(Modifier.fillMaxWidth().height(96.dp).background(Color.Red).testTag("panel"))
                    }
                    Box(Modifier.align(Alignment.BottomEnd).padding(bottom = LocalBrowseObscuredInset.current)
                        .size(48.dp).testTag("control"))
                    }
                }
            }
        } } }
    }

    private fun assertFrame(chrome: Int): Float {
        val viewport = compose.onNodeWithTag("viewport").fetchSemanticsNode().boundsInRoot
        val control = compose.onNodeWithTag("control").fetchSemanticsNode().boundsInRoot
        val density = viewport.width / 320f
        var progress = 0f
        var ownerPhase = 0f
        compose.runOnIdle {
            progress = panel.progress
            ownerPhase = referenceOwner.phase.value()
            assertTrue("The reported occupancy is finite and bounded", progress.isFinite() && progress in 0f..1f)
            assertSame("The retained pill keeps one shared motion owner", referenceOwner, panel.face.view)
            assertEquals("Occupancy follows the shared owner's actual eased appear timeline",
                referenceOwner.phase.value().coerceIn(0f, 1f), progress, .0001f)
        }
        val contentPixels = (96f * density).roundToInt()
        val chromePixels = (chrome * density).roundToInt()
        println("STAGE3_SELECTION_FRAME clock=${compose.mainClock.currentTime} owner=${System.identityHashCode(referenceOwner)} phase=$ownerPhase progress=$progress panelHeight=$contentPixels viewportBottom=${viewport.bottom} controlBottom=${control.bottom}")
        val occupiedPixels = contentPixels * progress
        val clearancePixels = occupiedPixels + 8f * density * progress
        assertEquals("Every frame uses the panel's same occupancy", chromePixels + clearancePixels,
            viewport.bottom - control.bottom, 1.1f)
        if (progress > 0f || visible) {
            val windowNode = compose.onNodeWithTag("panel-window")
            val window = windowNode.fetchSemanticsNode()
            val windowPixels = clearancePixels.roundToInt()
            val gapPixels = (clearancePixels - occupiedPixels).roundToInt()
            val visiblePixels = (windowPixels - gapPixels).coerceIn(0, contentPixels)
            assertEquals("Reveal window matches rounded occupancy on every frame",
                windowPixels, window.size.height)
            // Exit drawing has no live child semantics. Measure its actual pixels,
            // rather than asking an intentionally unplaced child for visible bounds.
            if (windowPixels > 0 && visiblePixels > 0 && progress > .02f) {
                val pixels = windowNode.captureToImage().toPixelMap()
                val x = pixels.width / 2
                val red = (0 until pixels.height).filter { y -> pixels[x, y].red - pixels[x, y].green > .001f }
                assertTrue("The retained surface remains drawn", red.isNotEmpty())
                assertEquals("Rendered surface starts after the live gap", gapPixels.toFloat(), red.first().toFloat(), 1.1f)
                assertEquals("Rendered surface fills the exact visible occupancy", visiblePixels.toFloat(), red.size.toFloat(), 1.1f)
            }
            if (!visible) {
                compose.onNodeWithTag("panel").assertDoesNotExist()
                return progress
            }
            val content = compose.onNodeWithTag("panel")
            val node = content.fetchSemanticsNode()
            val bounds = node.boundsInRoot
            assertEquals("Content keeps its measured height even behind an empty clip",
                contentPixels, node.size.height)
            assertEquals("Unclipped placement remains anchored to actual bottom chrome",
                viewport.bottom - chromePixels - windowPixels + gapPixels, node.positionInRoot.y, 1.1f)
            assertEquals("Unclipped placement retains its gap even when the clip rounds to zero",
                gapPixels.toFloat(), node.positionInRoot.y - control.bottom, 1.1f)
            if (visiblePixels == 0) {
                // Clipped bounds report an empty rectangle at the origin, not the content's
                // placement. A positive animation fraction can still occupy zero pixels.
                assertEquals("Zero-pixel reveal must have empty clipped bounds", androidx.compose.ui.geometry.Rect.Zero, bounds)
                content.assertIsNotDisplayed()
            } else {
                assertEquals("Gap follows visible panel without an extra frame", gapPixels.toFloat(),
                    bounds.top - control.bottom, 1.1f)
                assertEquals("Every nonempty clipped pixel band remains visible",
                    visiblePixels.toFloat(), bounds.height, .01f)
                assertEquals("Visible pixels end at remaining bottom chrome",
                    viewport.bottom - chromePixels, bounds.bottom, 1.1f)
            }
        } else {
            compose.onNodeWithTag("panel").assertDoesNotExist()
            compose.onNodeWithTag("panel-window").assertDoesNotExist()
        }
        return progress
    }

    private fun interruptedMotion(chrome: Int, inline: Boolean = false, motionSpeed: Float = 1f) {
        fixture(chrome, inline = inline, motionSpeed = motionSpeed)
        compose.runOnIdle { visible = true }
        assertEquals(1f, assertFrame(chrome), 0f)
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { visible = false }
            compose.mainClock.advanceTimeByFrame()
            val start = assertFrame(chrome)
            compose.mainClock.advanceTimeBy(64)
            val middle = assertFrame(chrome)
            assertTrue("Hide must animate rather than snap", middle > 0f && middle < start)
            // Cancel/interrupt hide before completion, then repeat a complete hide/reveal.
            compose.runOnIdle { visible = true }
            compose.mainClock.advanceTimeByFrame()
            // Clock subscribers animate before recomposition accepts the new target. Compare
            // against the same-frame oracle, not the preceding outgoing frame's value.
            assertFrame(chrome)
            // Quickly repeated and late turns keep the panel's pixels, its room and the lifted control together.
            for (frames in listOf(2, 1, 3, 1, 12, 2)) {
                compose.runOnIdle { visible = !visible }
                repeat(frames) { compose.mainClock.advanceTimeByFrame(); assertFrame(chrome) }
            }
            compose.mainClock.advanceTimeBy(2000)
            assertEquals(1f, assertFrame(chrome), 0f)
            compose.runOnIdle { visible = false }
            repeat(18) { compose.mainClock.advanceTimeByFrame(); assertFrame(chrome) }
            compose.mainClock.advanceTimeBy(2000)
            assertEquals(0f, assertFrame(chrome), 0f)
            compose.onNodeWithTag("panel").assertDoesNotExist()
            compose.runOnIdle { visible = true }
            repeat(18) { compose.mainClock.advanceTimeByFrame(); assertFrame(chrome) }
            compose.mainClock.advanceTimeBy(2000)
            assertEquals(1f, assertFrame(chrome), 0f)
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun liftedControlsTrackInterruptedPanelWithChrome() = interruptedMotion(80)
    @Test fun liftedControlsTrackInterruptedPanelWithoutChrome() = interruptedMotion(0, motionSpeed = 4f / 3f)
    @Test fun inlineQueueViewportTracksInterruptedPanel() = interruptedMotion(0, inline = true)
    @Test fun boundedPanelReservesGapInsideHeightCap() {
        fixture(80, cap = 64)
        compose.runOnIdle { visible = true }
        val viewport = compose.onNodeWithTag("viewport").fetchSemanticsNode().boundsInRoot
        val density = viewport.width / 320f
        val bounds = compose.onNodeWithTag("panel").fetchSemanticsNode().boundsInRoot
        val control = compose.onNodeWithTag("control").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { assertEquals(56f, panel.height.value, .01f) }
        assertEquals(56f * density, bounds.height, 1.1f)
        assertEquals(8f * density, bounds.top - control.bottom, 1.1f)
        assertEquals(80f * density, viewport.bottom - bounds.bottom, 1.1f)
    }
    @Test fun reducedMotionUsesSameShownAndHiddenGeometry() {
        fixture(80, reducedMotion = true)
        compose.runOnIdle { visible = true }
        assertEquals(1f, assertFrame(80), 0f)
        compose.runOnIdle { visible = false }
        assertEquals(0f, assertFrame(80), 0f)
    }
}
