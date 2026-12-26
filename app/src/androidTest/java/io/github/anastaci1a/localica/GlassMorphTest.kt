package io.github.anastaci1a.localica

import io.github.anastaci1a.localica.ui.components.TriggerRole
import io.github.anastaci1a.localica.navigation.GlassRendererMode
import io.github.anastaci1a.localica.ui.engine.*
import io.github.anastaci1a.localica.ui.spec.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.*
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.*
import io.github.anastaci1a.localica.ui.GlassWork
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.*

// Bulk clock advancement monopolizes the UI thread, delaying native Dialog attachment.
// Yield Android idleness between opening frames without waiting for a desired morph
// state or adding time beyond advanceTimeBy's original frame-rounded budget.
internal fun ComposeTestRule.advanceMorphOpening(
    durationMillis: Long,
    anchor: GlassAnchor,
    popupView: () -> android.view.View?,
) {
    val start = mainClock.currentTime
    try {
        while (mainClock.currentTime - start < durationMillis) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
        }
    } finally {
        runOnUiThread {
            val view = popupView()
            val window = (view?.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            android.util.Log.i("GlassMorphProbe", "opening budget=$durationMillis elapsed=${mainClock.currentTime - start} " +
                "clock=${mainClock.currentTime} window=${window?.let { System.identityHashCode(it) }} " +
                "attached=${view?.isAttachedToWindow} laidOut=${view?.isLaidOut} size=${view?.width}x${view?.height} " +
                "hidden=${anchor.hidden} modal=${anchor.modalPresent} progress=${anchor.contact.expansion.value}")
        }
    }
}

class GlassMorphTest {
    @get:Rule val compose = createComposeRule()

    @Test fun omittedAnchorInputsDoNotClobberEarlierSameFrameWriters() {
        lateinit var anchor: GlassAnchor
        lateinit var source: FrostedBackdrop
        val retained: @Composable () -> Unit = { Text("Retained") }
        compose.setContent { LocalicaTheme {
            anchor = rememberGlassAnchor()
            source = rememberFrostedBackdrop(Unit)
            SideEffect { anchor.source = source; anchor.face = retained }
            Box(Modifier.size(64.dp).glassAnchor(anchor))
        } }
        compose.runOnIdle {
            assertSame("An omitted source leaves the earlier writer intact", source, anchor.source)
            assertSame("An omitted face leaves the earlier writer intact", retained, anchor.face)
        }
    }

    @Test fun materialBindingHonorsExplicitAnchorSourceAndRadiusReset() {
        lateinit var anchor: GlassAnchor
        lateinit var explicit: FrostedBackdrop
        compose.setContent { LocalicaTheme {
            anchor = rememberGlassAnchor()
            explicit = rememberFrostedBackdrop("explicit")
            val ambient = rememberFrostedBackdrop("ambient")
            LiquidGlassSurface(Modifier.size(64.dp).glassAnchor(anchor, explicit, role = TriggerRole.PlainIcon),
                source = ambient, cornerRadius = 20.dp) {}
        } }
        compose.runOnIdle {
            assertSame("The one binding owner preserves the explicit source", explicit, anchor.source)
            assertNull("The material host cannot overwrite a requested radius reset", anchor.cornerRadius)
        }
    }

    @Test fun openingAndLateReversalKeepOneSurfaceAndProducePresentedOriginEvidence() {
            var open by mutableStateOf(false)
            lateinit var anchor: GlassAnchor
            var popupView: android.view.View? = null
            val markerColors = listOf(Color.Red, Color.Green, Color.Blue, Color.Yellow, Color.Magenta, Color.Cyan)
            compose.setContent { LocalicaTheme {
                CompositionLocalProvider(LocalReducedMotion provides false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF808080))) {
                        anchor = rememberGlassAnchor()
                        Box(Modifier.align(Alignment.BottomEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                            .padding(32.dp).size(64.dp).glassAnchor(anchor).background(Color(0xFF808080)))
                        GlassMorphPopup(open, anchor, { open = false }, GlassPlacement.Center) {
                            popupView = LocalView.current
                            Box(Modifier.fillMaxWidth().height(180.dp)) {
                                Text("Synthetic animated origin", Modifier.align(Alignment.TopCenter))
                            }
                        }
                    }
                }
            } }
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val automation = instrumentation.uiAutomation
            val directory = nativeEvidenceDirectory("popup-origin-well-motion", instrumentation.targetContext.getExternalFilesDir(null))
            fun frame() { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
            fun capture(stage: String, colorIndex: Int) {
                val location = IntArray(2)
                val expected = markerColors[colorIndex]
                val marker = android.graphics.drawable.ColorDrawable(expected.toArgb())
                val root = requireNotNull(popupView).rootView
                val visible = android.graphics.Rect()
                var x = 0
                var y = 0
                compose.runOnUiThread {
                    root.getLocationOnScreen(location)
                    root.getWindowVisibleDisplayFrame(visible)
                    check(visible.intersect(location[0], location[1], location[0] + root.width, location[1] + root.height))
                    check(visible.width() >= 32 && visible.height() >= 16)
                    // Fullscreen Dialog decor can extend under status/navigation bars.
                    // Use the visible native window's vertical midpoint, not its top edge.
                    x = visible.left + 16
                    y = visible.centerY()
                    marker.setBounds(x - location[0] - 4, y - location[1] - 4,
                        x - location[0] + 4, y - location[1] + 4)
                    root.overlay.add(marker)
                }
                var captured: android.graphics.Bitmap? = null
                // Clock is frozen: this waits for SurfaceFlinger presentation, not for an
                // easier pose. A tiny native-root overlay heartbeat avoids changing the
                // product tree, opacity, semantics or geometry during the sample. It
                // proves native presentation, not the correctness of the well mask.
                try {
                    compose.waitUntil(5000) {
                        val image = requireNotNull(automation.takeScreenshot())
                        var retained = false
                        try {
                            check(x in 0 until image.width && y in 0 until image.height)
                            val pixel = image.getPixel(x, y)
                            val matches = kotlin.math.abs(android.graphics.Color.red(pixel)/255f - expected.red) < .08f &&
                                kotlin.math.abs(android.graphics.Color.green(pixel)/255f - expected.green) < .08f &&
                                kotlin.math.abs(android.graphics.Color.blue(pixel)/255f - expected.blue) < .08f
                            if (matches) { captured = image; retained = true }
                            matches
                        } finally { if (!retained) image.recycle() }
                    }
                val image = requireNotNull(captured)
                try {
                    java.io.File(directory,"$stage.png").outputStream().use {
                        assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
                    }
                    java.io.File(directory,"$stage.txt").writeText(
                        "clock=${compose.mainClock.currentTime}\nprogress=${anchor.contact.expansion.value}\nhome=${anchor.bounds}\n" +
                        "surface=${compose.onNodeWithTag("glass-morph-surface").fetchSemanticsNode().boundsInRoot}\n" +
                        "nativeWindowOrigin=${location.joinToString()}\nvisibleFrame=$visible\nmarkerScreen=$x,$y\nhidden=${anchor.hidden}\n")
                } finally { image.recycle() }
                } finally { compose.runOnUiThread { root.overlay.remove(marker) } }
                compose.onAllNodesWithTag("glass-morph-surface").assertCountEquals(1)
                assertTrue("No duplicate physical trigger during motion",anchor.hidden)
            }
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            try {
                compose.runOnUiThread { open = true }
                repeat(11) { if (!anchor.hidden) frame() }
                assertTrue("Native popup preparation must admit the source",anchor.hidden)
                repeat(2) { frame() }
                assertTrue("Opening sample must be intermediate", anchor.contact.expansion.value > 0f && anchor.contact.expansion.value < 1f)
                capture("opening-early",0)
                repeat(4) { frame() }
                capture("opening-later",1)
                compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
                capture("settled",2)
                compose.runOnUiThread { open = false }
                repeat(90) {
                    if (anchor.contact.expansion.value >= .25f || !anchor.contact.expansion.isRunning) frame()
                }
                assertTrue("Capture a live late return, not an already restored source",
                    anchor.hidden && anchor.contact.expansion.value > 0f && anchor.contact.expansion.value < .25f)
                capture("return-late",3)
                val retainedView = popupView
                compose.runOnUiThread { open = true }
                repeat(4) { frame() }
                assertSame("Reversal retains the same native popup",retainedView,popupView)
                capture("reversed",4)
                compose.runOnUiThread { open = false }
                compose.mainClock.advanceTimeBy(2000); compose.waitForIdle()
                compose.onAllNodesWithTag("glass-morph-surface").assertCountEquals(0)
                assertFalse(anchor.hidden)
                assertFalse(anchor.modalPresent)
            } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun realPopupLeavesOneOriginWellThenRestoresTheTriggerWithoutResidue() {
            var open by mutableStateOf(false)
            lateinit var anchor: GlassAnchor
            compose.setContent { EngineTheme(reduced = true) {
                CompositionLocalProvider(LocalReducedMotion provides true, LocalGlassAppearance provides
                    io.github.anastaci1a.localica.navigation.GlassAppearance(shadowStrength = 1f)) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF808080))) {
                        anchor = rememberGlassAnchor()
                        Box(Modifier.align(Alignment.BottomEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                            .padding(32.dp).size(64.dp).glassAnchor(anchor).background(Color(0xFF808080)))
                        GlassMorphPopup(open, anchor, { open = false }, GlassPlacement.Center) {
                            Box(Modifier.fillMaxWidth().height(180.dp)) { Text("Synthetic origin receiver") }
                        }
                    }
                }
            } }
            val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            var lastCenter = -1
            var lastOutside = -1
            var referenceCenter = -1
            fun centerRed(): Int {
                val image = requireNotNull(automation.takeScreenshot())
                try { return android.graphics.Color.red(image.getPixel(anchor.bounds.center.x.toInt(),anchor.bounds.center.y.toInt())).also { lastCenter = it } }
                finally { image.recycle() }
            }
            fun shadeDelta(): Int {
                val image = requireNotNull(automation.takeScreenshot())
                try {
                    val y = anchor.bounds.center.y.toInt()
                    val center = android.graphics.Color.red(image.getPixel(anchor.bounds.center.x.toInt(),y))
                    val outside = android.graphics.Color.red(image.getPixel((anchor.bounds.left-16).toInt(),y))
                    lastCenter = center; lastOutside = outside
                    return outside-center // Cancel the modal scrim, measuring only local shading.
                } finally { image.recycle() }
            }
            fun saveReceiver(stage: String) {
                val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                val screenshot = requireNotNull(automation.takeScreenshot())
                try {
                    val file = java.io.File(nativeEvidenceDirectory("popup-origin-well",
                        instrumentation.targetContext.getExternalFilesDir(null)), "$stage.png")
                    file.outputStream().use { assertTrue(screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) }
                } finally { screenshot.recycle() }
            }
            fun awaitReceiver(stage: String, predicate: () -> Boolean) {
                android.util.Log.i("GlassWellProbe", "begin=$stage clock=${compose.mainClock.currentTime}")
                try { compose.waitUntil(5000, predicate) }
                catch (failure: Throwable) {
                    val state = "stage=$stage hidden=${anchor.hidden} modal=${anchor.modalPresent} " +
                        "progress=${anchor.contact.expansion.value} running=${anchor.contact.expansion.isRunning} " +
                        "bounds=${anchor.bounds} reference=$referenceCenter center=$lastCenter outside=$lastOutside " +
                        "clock=${compose.mainClock.currentTime}"
                    android.util.Log.e("GlassWellProbe", state, failure)
                    try {
                        saveReceiver("failure-$stage")
                        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                        java.io.File(nativeEvidenceDirectory("popup-origin-well", instrumentation.targetContext.getExternalFilesDir(null)),
                            "failure-$stage.txt").writeText(state)
                    } catch (captureFailure: Throwable) { failure.addSuppressed(captureFailure) }
                    throw failure
                }
                android.util.Log.i("GlassWellProbe", "end=$stage clock=${compose.mainClock.currentTime} center=$lastCenter outside=$lastOutside")
            }
            compose.waitForIdle()
            // Compose idleness is not a native presentation receipt. Verify the
            // explicitly opaque fixture gray, then retain THAT SAME sampled frame.
            // This strengthens initial readiness; restoration tolerances stay exact.
            var baseline: android.graphics.Bitmap? = null
            try {
                compose.waitUntil(5000) {
                    val image = requireNotNull(automation.takeScreenshot())
                    var retained = false
                    try {
                        val bounds = anchor.bounds
                        val y = bounds.center.y.toInt()
                        val center = image.getPixel(bounds.center.x.toInt(), y)
                        val outside = image.getPixel((bounds.left - 16).toInt(), y)
                        if (center == android.graphics.Color.rgb(128, 128, 128) && outside == center) {
                            referenceCenter = android.graphics.Color.red(center)
                            baseline = image
                            retained = true
                            true
                        } else false
                    } finally { if (!retained) image.recycle() }
                }
                val image = requireNotNull(baseline)
                val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                java.io.File(nativeEvidenceDirectory("popup-origin-well", instrumentation.targetContext.getExternalFilesDir(null)),
                    "closed.png").outputStream().use {
                        assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                    }
            } finally { baseline?.recycle() }
            val original = referenceCenter
            compose.runOnIdle { open = true }
            awaitReceiver("first-visible-shade") { anchor.hidden && anchor.modalPresent && shadeDelta() > 2 }
            awaitReceiver("first-settled") { anchor.contact.expansion.value == 1f && !anchor.contact.expansion.isRunning }
            val firstShade = shadeDelta()
            saveReceiver("open")
            compose.runOnIdle { open = false }
            awaitReceiver("first-restored") { !anchor.hidden && !anchor.modalPresent && kotlin.math.abs(centerRed()-original) <= 1 }
            // A second modal lifecycle must reuse the same physical origin, not stack receivers.
            compose.runOnIdle { open = true }
            awaitReceiver("second-visible-shade") { anchor.hidden && anchor.modalPresent && shadeDelta() > 2 }
            awaitReceiver("second-settled") { anchor.contact.expansion.value == 1f && !anchor.contact.expansion.isRunning }
            val second = shadeDelta()
            assertTrue("A single subtle receiver, not cumulative darkening: first=$firstShade second=$second",
                second <= 12 && kotlin.math.abs(second-firstShade) <= 2)
            compose.runOnIdle { open = false }
            awaitReceiver("second-restored") { !anchor.hidden && !anchor.modalPresent && kotlin.math.abs(centerRed()-original) <= 1 }
    }

    @Test fun cancelledShapeClockRetainsItsBodyUntilANewOwnerFinishesNormally() {
        val state = GlassBodyState()
        var present by mutableStateOf(true)
        var contact by mutableFloatStateOf(1f)
        compose.mainClock.autoAdvance = false
        compose.setContent { LocalicaTheme {
            if (present) rememberGlassBody({ 0f }, contact = { contact }, state = state)
        } }
        try {
            compose.mainClock.advanceTimeBy(80)
            compose.runOnIdle { present = false }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            val interrupted = state.output.value
            assertNotEquals("Disposing the clock cannot reset shared deformation", GlassShape(), interrupted)
            assertFalse("The cancelled clock was still converging", state.momentum.settled)
            compose.mainClock.advanceTimeBy(1000)
            assertEquals("Cancellation retains displacement and does not complete the old target", interrupted, state.output.value)
            assertEquals(interrupted, state.momentum.shape)
            compose.runOnIdle { contact = 0f; present = true }
            compose.mainClock.advanceTimeBy(5000)
            compose.waitForIdle()
            assertTrue(state.momentum.settled)
            assertEquals("Normal completion publishes exact rest", GlassShape(), state.output.value)
            assertEquals(GlassShape(), state.momentum.shape)
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun popupChildShadowTravelsAndFadesWithItsOwner() {
        var moved by mutableStateOf(false)
        var visible by mutableStateOf(true)
        lateinit var popupView: android.view.View
        lateinit var outsidePlane: io.github.anastaci1a.localica.ui.engine.ShadowPlane
        compose.setContent { LocalicaTheme { EngineRecord {
            outsidePlane = io.github.anastaci1a.localica.ui.engine.rememberShadowPlane()
            CompositionLocalProvider(LocalGlassAppearance provides
                io.github.anastaci1a.localica.navigation.GlassAppearance(shadowStrength = 1f),
                LocalSurfaceShadows provides outsidePlane, LocalPageShadows provides outsidePlane) {
                GlassMorphPopup(true, rememberGlassAnchor(), {}, fitContent = false) {
                    popupView = androidx.compose.ui.platform.LocalView.current
                    Box(Modifier.fillMaxWidth().height(180.dp).background(Color.White).testTag("moving-shadow-scene")) {
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            translationX = if (moved) 140.dp.toPx() else 0f; alpha = if (visible) 1f else 0f
                        }) {
                            LiquidGlassSurface(Modifier.offset(30.dp, 40.dp).size(80.dp, 40.dp)) {}
                        }
                        // Outside the transformed/alpha-controlled child: proves
                        // the requested state reached the same captured frame.
                        PresentationMarker(Modifier.offset(16.dp, 16.dp)) { if (!visible) 2 else if (moved) 1 else 0 }
                    }
                }
            }
        } } }
        fun darkness(left: Int): Float {
            val node = compose.onNodeWithTag("moving-shadow-scene")
            val stage = if (!visible) 2 else if (moved) 1 else 0
            // Stay inside the rounded popup clip, away from the shadow sample regions.
            val marker = (16 * compose.density.density).toInt() + 2
            val pixels = capturePresentedPopupPixels(compose, node, stage,
                androidx.compose.ui.unit.IntOffset(marker, marker)) { popupView }
            val density = compose.density.density
            assertTrue("Sample region must stay inside the popup", (left + 50) * density < pixels.width)
            var dark = 0f; var count = 0
            for (y in (82 * density).toInt()..(90 * density).toInt())
                for (x in (left * density).toInt()..((left + 50) * density).toInt()) {
                    dark += 1f - pixels[x, y].red; count++
                }
            return (dark / count).also {
                android.util.Log.i("GlassMorphProbe", "shadow stage=$stage moved=$moved visible=$visible left=$left darkness=$it")
            }
        }
        val original = darkness(45)
        assertTrue("Modal descendants cannot join a shadow group in another window", outsidePlane.casters.isEmpty())
        assertTrue("Control casts a visible shadow", original > .01f)
        compose.runOnIdle { moved = true }
        assertTrue("No shadow remains at the old location", darkness(45) < .002f)
        assertTrue("Shadow follows the translated control", darkness(185) > .01f)
        compose.runOnIdle { visible = false }
        assertTrue("Parent alpha also removes the child's shadow", darkness(185) < .002f)
    }

    @Test fun dismissalReleasesInputPromptlyAndRespectsRefusedRequests() {
        var open by mutableStateOf(false)
        var acceptDismiss by mutableStateOf(true)
        var refused = 0
        var presses = 0
        lateinit var anchor: GlassAnchor
        lateinit var modalWindow: android.view.Window
        compose.setContent { LocalicaTheme { Box(Modifier.fillMaxSize()) {
            anchor = rememberGlassAnchor()
            Box(Modifier.align(Alignment.BottomEnd).padding(24.dp).size(CompactControlSize)
                .glassAnchor(anchor).testTag("input-trigger"))
            Box(Modifier.align(Alignment.TopStart).padding(24.dp).size(80.dp)
                .testTag("immediate-action").clickable { presses++ }) { Text("Next") }
            GlassMorphPopup(open, anchor, { if (acceptDismiss) open = false else refused++ }) {
                val view = androidx.compose.ui.platform.LocalView.current
                SideEffect { modalWindow = (view.parent as androidx.compose.ui.window.DialogWindowProvider).window }
                Box(Modifier.fillMaxWidth().height(180.dp)) { Text("Dismiss me") }
            }
        } } }
        val inset = anchor.bounds.top - compose.onNodeWithTag("input-trigger").fetchSemanticsNode().boundsInRoot.top
        val target = compose.onNodeWithTag("immediate-action").fetchSemanticsNode().boundsInRoot.center
        compose.runOnIdle { open = true }
        compose.waitForIdle()
        assertEquals("An invisible native dim layer must not occlude touches during return", 0,
            modalWindow.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        compose.mainClock.autoAdvance = false
        val device = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        device.click(target.x.toInt(), (target.y + inset).toInt())
        compose.waitUntil(3000) { !open }
        // The dismissal event requests the handoff before a Compose frame. Android
        // still needs a traversal to apply that window change to hit testing.
        assertTrue(modalWindow.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        compose.mainClock.advanceTimeBy(32)
        device.click(target.x.toInt(), (target.y + inset).toInt())
        compose.mainClock.advanceTimeByFrame()
        compose.waitUntil(3000) { presses == 1 }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.runOnIdle { acceptDismiss = false; open = true }
        compose.waitForIdle()
        device.click(target.x.toInt(), (target.y + inset).toInt())
        compose.waitUntil(3000) { refused == 1 }
        compose.waitForIdle()
        assertTrue(open)
        assertEquals("A refused dismissal cannot leave a busy editor untouchable", 0,
            modalWindow.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
    }

    @Test fun returnedTriggerKeepsTheSameLowDampingRebound() {
        var open by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        var popupView: android.view.View? = null
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalGlassAppearance provides
                io.github.anastaci1a.localica.navigation.GlassAppearance(shapeDamping = 2f)) {
                Box(Modifier.fillMaxSize()) {
                    anchor = rememberGlassAnchor()
                    LiquidGlassSurface(Modifier.align(Alignment.BottomEnd).padding(24.dp)
                        .size(CompactControlSize).glassAnchor(anchor)) { }
                    GlassMorphPopup(open, anchor, { open = false }) {
                        popupView = androidx.compose.ui.platform.LocalView.current
                        Box(Modifier.fillMaxWidth().height(220.dp)) { Text("Persistent surface") }
                    }
                }
            }
        } }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { open = true }
        compose.advanceMorphOpening(1600, anchor) { popupView }
        compose.runOnIdle { open = false }
        var previous = anchor.contact.body.value
        var returned = false
        repeat(180) {
            if (!returned) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                val current = anchor.contact.body.value
                if (!anchor.modalPresent) {
                    assertTrue("The body must not reset its depth at the window handoff",
                        kotlin.math.abs(current.depth - previous.depth) < .03f)
                    assertTrue("The body must not reset its strain at the window handoff",
                        kotlin.math.abs(current.strain - previous.strain) < .03f)
                    assertFalse("Low-damping return continues settling in the trigger", anchor.contact.state.momentum.settled)
                    returned = true
                }
                previous = current
            }
        }
        assertTrue("Closing must complete without waiting for decorative settling", returned)
        compose.mainClock.advanceTimeBy(12000)
        compose.waitForIdle()
        assertTrue("The shared clock eventually sleeps", anchor.contact.state.momentum.settled)
        assertEquals(0f, anchor.contact.body.value.depth, .001f)
        assertEquals(0f, anchor.contact.body.value.strain, .001f)
    }

    @Test fun recordedTriggersReturnWhileStationaryAndClosingWindowsReleaseInput() {
        var open by mutableStateOf(false)
        var presses = 0
        lateinit var anchor: GlassAnchor
        compose.setContent { LocalicaTheme {
            val recorded = rememberFrostedBackdrop(Unit, dark = false)
            Box(Modifier.fillMaxSize().recordFrostedBackdrop(recorded)) {
                anchor = rememberGlassAnchor()
                Canvas(Modifier.fillMaxSize()) { drawRect(Color.White) }
                // The assertion samples actual screen pixels; system navigation
                // scrims must not cover this synthetic trigger on edge-to-edge hosts.
                Canvas(Modifier.align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                    .padding(24.dp).size(104.dp, 64.dp)
                    .glassAnchor(anchor).testTag("stationary-trigger")) { drawRect(Color.Red) }
                Box(Modifier.align(Alignment.TopStart).padding(24.dp).size(80.dp).testTag("next-action").clickable { presses++ }) {
                    Text("Next action")
                }
                GlassMorphPopup(open, anchor, { open = false }) { Box(Modifier.fillMaxWidth().height(240.dp)) { Text("Options") } }
            }
        } }
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        fun awaitRedTrigger(stage: String) {
            var last: android.graphics.Bitmap? = null
            var evidence = "No screenshot sampled"
            try {
                compose.waitUntil(5000) {
                    last?.recycle()
                    val screenshot = requireNotNull(automation.takeScreenshot()).also { last = it }
                    val bounds = anchor.bounds
                    val x = bounds.center.x.toInt(); val y = bounds.center.y.toInt()
                    val pixel = screenshot.getPixel(x, y)
                    evidence = "stage=$stage bounds=$bounds sample=($x,$y) pixel=${Integer.toHexString(pixel)} " +
                        "screen=${screenshot.width}x${screenshot.height} hidden=${anchor.hidden} " +
                        "restoredDrawn=${anchor.restoredDrawn} modalPresent=${anchor.modalPresent}"
                    android.graphics.Color.red(pixel) > 240 && android.graphics.Color.green(pixel) < 20
                }
            } catch (failure: Throwable) {
                android.util.Log.e("GlassMorphProbe", evidence)
                last?.let { screenshot ->
                    // Keep evidence in both the device output and captured logcat;
                    // no CI workflow change is needed to retrieve this synthetic scene.
                    val bytes = java.io.ByteArrayOutputStream().also {
                        screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }.toByteArray()
                    val file = java.io.File(nativeEvidenceDirectory("glass-morph-failures",
                        instrumentation.targetContext.getExternalFilesDir(null)), "trigger-$stage.png")
                    runCatching { file.writeBytes(bytes) }
                    if (bytes.size <= 256 * 1024) {
                        val chunks = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP).chunked(3000)
                        chunks.forEachIndexed { index, chunk -> android.util.Log.e("GlassMorphProbe", "PNG $stage ${index + 1}/${chunks.size} $chunk") }
                    }
                }
                throw failure
            } finally { last?.recycle() }
        }
        awaitRedTrigger("before-open")
        val windowInset = anchor.bounds.top - compose.onNodeWithTag("stationary-trigger").fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle { open = true }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { open = false }
        compose.mainClock.advanceTimeBy(48)
        compose.waitForIdle()
        compose.onNodeWithTag("glass-morph-surface").assertExists()
        val target = compose.onNodeWithTag("next-action").fetchSemanticsNode().boundsInRoot.center
        val device = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        device.click(target.x.toInt(), (target.y + windowInset).toInt())
        compose.waitUntil(5000) { presses == 1 }
        // Geometry now settles to subpixel precision before the window handoff.
        compose.mainClock.advanceTimeUntil(2000) { !anchor.modalPresent }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("glass-morph-surface").assertDoesNotExist()
        // Screen capture does not invalidate the Compose tree. A semantics-only assertion
        // would miss a trigger that exists but stays absent from its recorded parent.
        awaitRedTrigger("after-return")
        compose.mainClock.autoAdvance = true
    }

    @Test fun oneSurfaceExpandsFromTheTriggerAndReturnsBeforeRestoringIt() {
        var open by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        lateinit var sampleClock: UiClock
        compose.setContent { LocalicaTheme { Box(Modifier.fillMaxSize()) {
            sampleClock = LocalUiClock.current
            anchor = rememberGlassAnchor()
            val source = rememberFrostedBackdrop(Unit, dark = false)
            Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) { drawRect(Color(0xFFB4D8C8)) }
            CompositionLocalProvider(LocalFrostedBackdrop provides source) {
                LiquidGlassSurface(Modifier.align(Alignment.BottomEnd).padding(24.dp).size(CompactControlSize)
                    .glassAnchor(anchor).clickable { open = true }.testTag("trigger")) { }
                GlassMorphPopup(open, anchor, { open = false }) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Create playlist")
                        Spacer(Modifier.height(80.dp))
                        Text("Import playlist")
                    }
                }
            }
        } } }
        assertNotNull("Direct surfaces must carry their backing into the returning morph", anchor.source)
        val start = compose.onNodeWithTag("trigger").fetchSemanticsNode().boundsInRoot
        fun logGeometry(sample: String, width: Float) {
            val phase = compose.runOnUiThread {
                var value = 0f
                sampleClock.observe { value = anchor.contact.expansion.value }
                value
            }
            android.util.Log.i("GlassMorphProbe", "geometry sample=$sample clock=${compose.mainClock.currentTime} width=$width phase=$phase")
        }
        compose.mainClock.autoAdvance = false
        try {
            val openingStart = compose.mainClock.currentTime
            compose.runOnIdle { open = true }
            // Native Dialog registration needs Android frames as well as Compose frames.
            // Yield between frames without moving the original 176 ms sampling deadline.
            try {
                compose.waitUntil(5000) {
                    if (compose.mainClock.currentTime - openingStart < 176) compose.mainClock.advanceTimeByFrame()
                    compose.onAllNodesWithTag("glass-morph-surface").fetchSemanticsNodes().size == 1
                }
            } finally {
                android.util.Log.i("GlassMorphProbe", "opening registration elapsed=${compose.mainClock.currentTime - openingStart} progress=${anchor.contact.expansion.value} modal=${anchor.modalPresent}")
            }
            val registrationElapsed = compose.mainClock.currentTime - openingStart
            assertTrue("Registration must not advance beyond the intermediate sample", registrationElapsed <= 176)
            // #854: the menu opens on the measured spring (855-ios262-60fps-interim), which overshoots and settles, so sample every
            // frame after registration instead of one fixed time: some frame must lie strictly between the trigger and the settled width.
            val widths = mutableListOf<Float>()
            while (compose.mainClock.currentTime - openingStart < registrationElapsed + 1000) {
                compose.mainClock.advanceTimeByFrame(); compose.waitForIdle()
                widths += compose.onNodeWithTag("glass-morph-surface").fetchSemanticsNode().boundsInRoot.width
                assertTrue("The original trigger is hidden throughout the morph", anchor.hidden)
            }
            val expanded = compose.onNodeWithTag("glass-morph-surface").fetchSemanticsNode().boundsInRoot
            logGeometry("expanded", expanded.width)
            assertTrue("The original circle grows into the menu", expanded.width > start.width)
            assertTrue("Opening passes through an intermediate width $widths", widths.any { it > start.width && it < expanded.width })
            compose.onNodeWithText("Create playlist").assertIsDisplayed()
            compose.runOnIdle { open = false }
            compose.mainClock.advanceTimeBy(176)
            assertTrue("Do not expose a second surface during the return", anchor.hidden)
            compose.onNodeWithTag("glass-morph-surface").assertExists()
            compose.mainClock.advanceTimeBy(1000)
            compose.onNodeWithTag("glass-morph-surface").assertDoesNotExist()
            assertFalse(anchor.hidden)
            compose.onNodeWithTag("trigger").assertIsDisplayed()
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun unreadyAndDisposedWindowsCannotSkipNativePreparation() {
        var open by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        var popupWindow: android.view.Window? = null
        data class Mount(val window: android.view.Window, val clockMs: Long,
            val hidden: Boolean, val shadowOwned: Boolean, val expansion: Float, val nativeNanos: Long)
        data class PreparationPoint(val nativeNanos: Long, val clockMs: Long,
            val window: android.view.Window?, val laidOut: Boolean, val hidden: Boolean,
            val shadowOwned: Boolean, val expansion: Float)
        val preparationPoints = java.util.concurrent.ConcurrentLinkedQueue<PreparationPoint>()
        var popupView: android.view.View? = null
        lateinit var probeClock: UiClock
        fun capturePreparationPoint() {
            if (android.os.Looper.myLooper() !== android.os.Looper.getMainLooper()) return
            probeClock.observe {
                preparationPoints.add(PreparationPoint(System.nanoTime(), compose.mainClock.currentTime,
                    popupWindow, popupView?.isLaidOut == true, anchor.hidden,
                    anchor.modalPresent, anchor.contact.expansion.value))
            }
        }
        val deliveredClosures = java.util.concurrent.ConcurrentLinkedQueue<PreparationPoint>()
        val cancellations = java.util.concurrent.ConcurrentLinkedQueue<PreparationPoint>()
        val mounts = mutableListOf<Mount>()
        val disposed = mutableListOf<android.view.Window>()
        compose.setContent { EngineRecord(reduced = true) { LocalicaTheme { CompositionLocalProvider(LocalReducedMotion provides true) {
            Box(Modifier.fillMaxSize()) {
                probeClock = LocalUiClock.current
                anchor = rememberGlassAnchor()
                DisposableEffect(anchor, probeClock) {
                    capturePreparationPoint()
                    val observer = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { _, _ ->
                        capturePreparationPoint()
                    }
                    onDispose { observer.dispose() }
                }
                Box(Modifier.align(Alignment.BottomEnd).padding(24.dp).size(CompactControlSize)
                    .glassAnchor(anchor).testTag("preparation-trigger"))
                val requestedVisible = open
                SideEffect {
                    if (!requestedVisible && cancellations.isNotEmpty()) {
                        capturePreparationPoint()
                        deliveredClosures.add(preparationPoints.last())
                    }
                }
                GlassMorphPopup(requestedVisible, anchor, { open = false }) {
                    val view = androidx.compose.ui.platform.LocalView.current
                    popupView = view
                    val window = (view.parent as androidx.compose.ui.window.DialogWindowProvider).window
                    DisposableEffect(window) {
                        popupWindow = window
                        mounts += Mount(window, compose.mainClock.currentTime,
                            anchor.hidden, anchor.modalPresent, anchor.contact.expansion.value, System.nanoTime())
                        capturePreparationPoint()
                        onDispose {
                            disposed += window
                            if (popupWindow === window) popupWindow = null
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(180.dp)) { Text("Measured menu") }
                }
            }
        } } } }
        compose.mainClock.autoAdvance = false
        fun frame() { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        fun awaitWindow(): android.view.Window {
            repeat(12) {
                popupWindow?.let { return it }
                compose.mainClock.advanceTimeByFrame()
                try {
                    compose.waitUntil(250) { popupWindow != null }
                    return requireNotNull(popupWindow)
                } catch (_: ComposeTimeoutException) {
                    // No mount in this frame; drain queued work before the next frame.
                }
                compose.waitForIdle()
            }
            error("The native dialog did not mount within twelve controlled frames")
        }
        fun assertUnready(reason: String) {
            assertFalse("$reason: the trigger stays visible during preparation", anchor.hidden)
            assertFalse("$reason: the trigger still owns its shadow", anchor.modalPresent)
            assertEquals("$reason: expansion cannot precede preparation", 0f, anchor.contact.expansion.value, 0f)
        }
        fun assertAdmissionOrdering(window: android.view.Window, mount: Mount) {
            val points = preparationPoints.toList().filter { it.window === window }
            val firstHiddenIndex = points.indexOfFirst { it.hidden }
            assertTrue("Native admission must follow visible preparation", firstHiddenIndex > 0)
            val firstHidden = points[firstHiddenIndex]
            assertSame("Native admission belongs to the mounted window", window, firstHidden.window)
            assertTrue("Native admission follows the mount", firstHidden.nativeNanos > mount.nativeNanos)
            assertTrue("Layout exists no later than first observed admission", firstHidden.laidOut)
            assertTrue("Native admission takes the window shadow", firstHidden.shadowOwned)
            points.take(firstHiddenIndex).forEach { point ->
                assertFalse("First native mount: the trigger stays visible during preparation", point.hidden)
                assertFalse("The trigger owns its shadow before admission", point.shadowOwned)
                assertEquals("Expansion cannot precede native admission", 0f, point.expansion, 0f)
            }
        }
        fun awaitReady(window: android.view.Window) {
            assertEquals("The actual native owner must use Reduced access", MotionAccess.Reduced,
                compose.runOnUiThread { probeClock.context?.access })
            repeat(12) {
                if (!anchor.hidden) frame()
            }
            assertSame("Preparation belongs to this native window", window, popupWindow)
            assertTrue("The prepared window hides its trigger", anchor.hidden)
            assertTrue("The prepared window takes its shadow", anchor.modalPresent)
            assertEquals("Reduced motion expands only after preparation", 1f, anchor.contact.expansion.value, 0f)
        }
        try {
            compose.runOnIdle { open = true }
            // The opening composes and starts its presentation, but its native window has not
            // mounted yet. Withdraw the request here: a cancellation written at the mount is
            // composed only after the Android looper has laid out (and may have admitted) that
            // window, so it cannot deterministically precede native preparation (#814 r4-native).
            frame()
            assertNull("The opening frame has not mounted its native window", popupWindow)
            assertTrue(mounts.isEmpty())
            compose.runOnUiThread {
                capturePreparationPoint()
                val unready = preparationPoints.last()
                assertNull(unready.window)
                assertFalse("Cancellation starts before native admission", unready.hidden)
                assertFalse(unready.shadowOwned)
                assertEquals(0f, unready.expansion, 0f)
                cancellations.add(unready)
                open = false
            }
            // The next controlled frame composes the withdrawal; the presentation it already
            // started still mounts its native window, which must stay unready and retire.
            val firstWindow = awaitWindow()
            frame()
            assertEquals("The native owner uses Reduced access", MotionAccess.Reduced,
                compose.runOnUiThread { probeClock.context?.access })
            assertTrue("A controlled frame delivers the cancellation", deliveredClosures.isNotEmpty())
            val deliveredClose = deliveredClosures.first()
            assertTrue("Cancellation is composed before the native window it withdraws",
                deliveredClose.window == null || deliveredClose.window === firstWindow)
            val cancelledPoints = preparationPoints.toList().filter { it.window === firstWindow }
            assertTrue("The canceled window has a pre-layout observation", cancelledPoints.any { !it.laidOut })
            val firstLayout = cancelledPoints.firstOrNull { it.laidOut }
            assertTrue("Cancellation is composed before native layout",
                firstLayout == null || deliveredClose.nativeNanos < firstLayout.nativeNanos)
            val firstAdmission = cancelledPoints.firstOrNull { it.hidden }
            assertTrue("Cancellation is composed before native admission",
                firstAdmission == null || deliveredClose.nativeNanos < firstAdmission.nativeNanos)
            cancelledPoints.forEach { point ->
                assertFalse("The canceled unadmitted window must never hide its trigger", point.hidden)
                assertFalse("The canceled unadmitted window keeps the trigger shadow", point.shadowOwned)
                assertEquals("The canceled unadmitted window never expands", 0f, point.expansion, 0f)
            }
            assertEquals(1, mounts.size)
            assertSame(firstWindow, mounts.single().window)
            assertFalse("A native window must not mount already owning its trigger", mounts.single().hidden)
            assertFalse(mounts.single().shadowOwned)
            assertEquals(0f, mounts.single().expansion, 0f)

            // The withdrawal was captured before any native window existed.
            assertEquals(1, cancellations.size)
            assertNull(cancellations.single().window)
            assertFalse("The canceled window may not hide its trigger", preparationPoints.any { it.hidden })
            compose.runOnIdle { open = false }
            frame()
            repeat(12) { if (popupWindow != null) frame() }
            assertUnready("Cancelled unready window")
            assertFalse("Cancellation cannot admit its unready window", preparationPoints.any { it.hidden })
            assertNull("A canceled unadmitted window retires", popupWindow)
            assertEquals(listOf(firstWindow), disposed)
            compose.runOnIdle { open = true }
            val reopenedWindow = awaitWindow()
            assertNotSame("Unadmitted cancellation requires a new dialog", firstWindow, reopenedWindow)
            assertEquals(2, mounts.size)
            assertSame(reopenedWindow, mounts.last().window)
            assertFalse("A reopened window mounts without native admission", mounts.last().hidden)
            assertFalse(mounts.last().shadowOwned)
            assertEquals(0f, mounts.last().expansion, 0f)
            // Stage 3 admits on native receipts, never after elapsed frames (ExpandCollapse
            // nativeGate); they may all arrive within one controlled frame. assertAdmissionOrdering
            // checks every observed point before admission is unready instead.
            frame()
            frame()
            awaitReady(reopenedWindow)
            assertAdmissionOrdering(reopenedWindow, mounts.last())
            assertTrue("First readiness follows the native mount by at least two frames",
                compose.mainClock.currentTime - mounts.last().clockMs >= 32)

            compose.runOnIdle { open = false }
            repeat(12) { if (popupWindow != null) frame() }
            assertNull("The closed native window must actually dispose", popupWindow)
            assertEquals(listOf(firstWindow, reopenedWindow), disposed)
            assertFalse(anchor.modalPresent)
            assertFalse(anchor.hidden)
            assertFalse(anchor.modalPresent)

            compose.runOnIdle { open = true }
            val replacement = awaitWindow()
            assertNotSame("A fully disposed native window cannot be reused", reopenedWindow, replacement)
            assertNotSame("Canceled readiness cannot be reused", firstWindow, replacement)
            assertEquals(3, mounts.size)
            assertSame(replacement, mounts.last().window)
            // The mount record is the unready sample; a live read after awaitWindow may follow
            // receipts that already arrived on the looper.
            assertFalse("Disposed readiness cannot hide a newly mounted trigger", mounts.last().hidden)
            assertFalse(mounts.last().shadowOwned)
            assertEquals(0f, mounts.last().expansion, 0f)
            frame()
            frame()
            awaitReady(replacement)
            assertAdmissionOrdering(replacement, mounts.last())
            assertTrue("Replacement readiness follows its own two measured frames",
                compose.mainClock.currentTime - mounts.last().clockMs >= 32)
        } finally {
            compose.runOnIdle { open = false }
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun interruptedMorphKeepsItsSurfaceAndRestoresTheTriggerOnce() {
        var open by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        var popupView: android.view.View? = null
        compose.setContent { LocalicaTheme { Box(Modifier.fillMaxSize()) {
            anchor = rememberGlassAnchor()
            Box(Modifier.align(Alignment.BottomEnd).padding(20.dp).size(CompactControlSize).glassAnchor(anchor).testTag("reversal-trigger"))
            GlassMorphPopup(open, anchor, { open = false }) {
                popupView = androidx.compose.ui.platform.LocalView.current
                Box(Modifier.fillMaxWidth().height(180.dp)) { Text("Reversible menu") }
            }
        } } }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { open = true }
        compose.advanceMorphOpening(176, anchor) { popupView }
        compose.onNodeWithTag("glass-morph-surface").assertExists()
        compose.runOnIdle { open = false }
        compose.mainClock.advanceTimeBy(96)
        assertTrue(anchor.hidden)
        compose.runOnIdle { open = true }
        compose.advanceMorphOpening(96, anchor) { popupView }
        assertTrue("Reopening cannot reveal a duplicate trigger", anchor.hidden)
        compose.onNodeWithTag("glass-morph-surface").assertExists()
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithText("Reversible menu").assertIsDisplayed()
        compose.runOnIdle { open = false }
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithTag("glass-morph-surface").assertDoesNotExist()
        assertFalse(anchor.hidden)
    }

    @Test fun popupSamplesTheCorrectScreenCoordinatesAndNestedControlsSampleItsMaterial() {
        var open by mutableStateOf(false)
        var changed by mutableStateOf(false)
        lateinit var source: FrostedBackdrop
        lateinit var material: FrostedBackdrop
        compose.setContent { EngineTheme(reduced = true) { CompositionLocalProvider(LocalReducedMotion provides true) {
            Box(Modifier.fillMaxSize()) {
                val anchor = rememberGlassAnchor()
                source = rememberFrostedBackdrop(Unit, dark = true)
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                    drawRect(if (changed) Color.Green else Color.Red, size = Size(size.width / 2, size.height))
                    drawRect(if (changed) Color.Green else Color.Blue, topLeft = Offset(size.width / 2, 0f), size = Size(size.width / 2, size.height))
                }
                val list = rememberFrostedBackdrop(Unit, dark = true)
                Canvas(Modifier.padding(top = 320.dp).fillMaxWidth().height(100.dp).recordFrostedBackdrop(list)) { drawRect(Color.Green) }
                CompositionLocalProvider(LocalFrostedBackdrop provides list, LocalModalBackdrop provides source) {
                    SideEffect { anchor.source = list; anchor.ink = Color.White }
                    Box(Modifier.align(Alignment.BottomEnd).size(CompactControlSize).glassAnchor(anchor))
                    // This fixture verifies dark-material coordinates/scatter,
                    // which the trigger's white ink selects.
                    GlassMorphPopup(open, anchor, { open = false }, GlassPlacement.Search) {
                        material = LocalFrostedBackdrop.current!!
                        Box(Modifier.fillMaxWidth().height(200.dp)) {
                            LiquidGlassSurface(Modifier.align(Alignment.Center).size(CompactControlSize).testTag("nested-lens")) { }
                        }
                    }
                }
            }
        } } }
        compose.runOnIdle { open = true }
        compose.waitForIdle()
        // Unused backdrops intentionally skip readback; opening the popup acquires
        // its sampling lease. Wait for the older-device pixels after that point.
        if (android.os.Build.VERSION.SDK_INT < 31) compose.waitUntil(10000) { source.fallback != null }
        assertNotSame("Nested controls cannot resample the original scene", source, material)
        // Compose cannot capture Dialog roots before API 28. Read the real screen
        // using the material's global origin, also exercising cross-window alignment.
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        // Compose idleness precedes the dialog's first SurfaceFlinger frame on some
        // software renderers. Require its darkened material before testing the blur.
        compose.waitUntil(10000) {
            val shot = automation.takeScreenshot()
            try {
                val sample = shot.asImageBitmap().toPixelMap()[(material.origin.x + material.size.width / 4).toInt(),
                    (material.origin.y + material.size.height / 3).toInt()]
                sample.red < .85f && if (android.os.Build.VERSION.SDK_INT >= 33) sample.red > sample.blue + .2f
                    else sample.red > .03f && sample.blue > .03f && kotlin.math.abs(sample.red - sample.blue) < .05f
            } finally { shot.recycle() }
        }
        val screenshot = automation.takeScreenshot()
        val pixels = screenshot.asImageBitmap().toPixelMap()
        val left = pixels[(material.origin.x + material.size.width / 4).toInt(), (material.origin.y + material.size.height / 3).toInt()]
        val right = pixels[(material.origin.x + material.size.width * 3 / 4).toInt(), (material.origin.y + material.size.height / 3).toInt()]
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            assertTrue("Correctly positioned red backdrop: $left", left.red > left.blue + .2f)
            assertTrue("Correctly positioned blue backdrop: $right", right.blue > right.red + .2f)
        } else {
            assertTrue("None combines the red and blue halves", left.red > .03f && left.blue > .03f)
            for (color in listOf(left, right)) {
                assertTrue("Both sides sample the red/blue modal scene, not the green list: $color",
                    color.red > color.green + .1f && color.blue > color.green + .1f)
            }
        }
        val nearBoundary = pixels[(material.origin.x + material.size.width / 2 - 4).toInt(), (material.origin.y + material.size.height / 3).toInt()]
        assertTrue("Scatter pixels above the list's recorded bounds: $nearBoundary", nearBoundary.blue > .03f)
        compose.onNodeWithTag("nested-lens").assertIsDisplayed()
        compose.runOnIdle { changed = true }
        if (android.os.Build.VERSION.SDK_INT < 33) compose.waitUntil(10_000) {
            material.snapshot?.toPixelMap()?.let { image ->
                val color = image[image.width / 4, image.height / 3]
                color.green > maxOf(color.red, color.blue) + .1f
            } == true
        }
        compose.waitUntil(10_000) {
            val shot = automation.takeScreenshot()
            try {
                val color = shot.asImageBitmap().toPixelMap()[(material.origin.x + material.size.width / 4).toInt(),
                    (material.origin.y + material.size.height / 3).toInt()]
                color.green > maxOf(color.red, color.blue) + .1f
            } finally { shot.recycle() }
        }
    }

    /** The reference twin's two drawn bodies in dp, for a trigger of (328, 58, 44, 44) and a menu of (130, 110, 250, 300): centre with its kick, size, corner and scale. */
    private val flightRows = listOf(
        floatArrayOf(337.472f, 110.633f, 48.884f, 50.173f, 24.442f, .1955f, 346.835f, 85.934f, 39.648f, 39.648f, 19.824f, .9011f), // Open, frame 2
        floatArrayOf(290.237f, 240.158f, 164.071f, 184.714f, 82.035f, .6563f, 334.902f, 108.309f, 23.240f, 23.240f, 11.620f, .5282f), // Open, frame 6
        floatArrayOf(285.392f, 252.332f, 175.886f, 199.809f, 40.096f, .7035f, 333.678f, 104.334f, 21.557f, 21.557f, 10.779f, .4899f), // Close, frame 5
        floatArrayOf(255f, 260f, 250f, 300f, 25f, 1f, 326f, 125f, 11f, 11f, 5.5f, .25f)) // Open, at rest

    /** On whole pixels, as a menu at rest is placed. */
    private fun writeFlight(row: FloatArray, density: Float, out: FloatArray) {
        fun pixel(dp: Float) = (dp * density).roundToInt().toFloat()
        for (at in 0..6 step 6) {
            out[at] = pixel(row[at] - row[at + 2] / 2 - 130); out[at + 1] = pixel(row[at + 1] - row[at + 3] / 2 - 110)
            out[at + 2] = pixel(row[at] + row[at + 2] / 2 - 130); out[at + 3] = pixel(row[at + 1] + row[at + 3] / 2 - 110)
            out[at + 4] = row[at + 4] * density; out[at + 5] = row[at + 5]
        }
    }

    /** How far two captures differ in premultiplied 8-bit levels, and in how many pixels by more than [allowed], but for those [excused] at x, y. */
    private fun difference(a: PixelMap, b: PixelMap, allowed: Int, excused: (Int, Int) -> Boolean = { _, _ -> false }): Pair<Int, Int> {
        assertEquals(a.width to a.height, b.width to b.height)
        var largest = 0; var count = 0
        for (i in a.buffer.indices) {
            val p = a.buffer[i]; val q = b.buffer[i]
            if (p == q) continue
            var level = abs((p ushr 24) - (q ushr 24))
            for (shift in 0..16 step 8) level = max(level, (abs((p ushr shift and 255) * (p ushr 24) - (q ushr shift and 255) * (q ushr 24)) + 127) / 255)
            if (level > allowed && excused(i % a.width, i / a.width)) continue
            largest = max(largest, level); if (level > allowed) count++
        }
        return largest to count
    }

    /** Before API 28 a path is drawn from a mask on whole pixels, and a flight moves its rim's arcs by a radius that is not whole. So in a corner of
     * [body], and short of the outline's own edge, a pixel of [last] may be any mix of the 3×3 pixels about it in [stock]. */
    private fun mixesNeighbours(last: PixelMap, stock: PixelMap, body: Rect, radius: Float, x: Int, y: Int): Boolean {
        val px = x + .5f; val py = y + .5f
        val dx = max(body.left - px, px - body.right) + radius; val dy = max(body.top - py, py - body.bottom) + radius
        if (dx <= 0f || dy <= 0f || hypot(dx, dy) > radius - .5f) return false
        return (0..24 step 8).all { shift ->
            val near = (0..8).map { stock.buffer[(y + it / 3 - 1) * stock.width + x + it % 3 - 1] ushr shift and 255 }
            (last.buffer[y * last.width + x] ushr shift and 255) in near.min() - 1..near.max() + 1
        }
    }

    /** #1083. Normal is the average fallback below API 33. */
    @Test fun aFlightsGlassStaysInsideItsOutlineAndRestsAsTheStockSurface() {
        val runtime = GlassRendererRuntime(GlassRendererMode.Normal)
        var row by mutableStateOf(flightRows[0]); var progress by mutableFloatStateOf(0f); var flying by mutableStateOf(true)
        lateinit var backing: FrostedBackdrop
        lateinit var flight: GlassSilhouette
        val density = compose.density.density
        compose.setContent { CompositionLocalProvider(LocalGlassRendererRuntime provides runtime) { EngineTheme {
            backing = rememberFrostedBackdrop(Unit)
            flight = remember { GlassSilhouette({ writeFlight(row, density, it) }) { GlassSilhouetteGeometry(emptyList()) }.apply { overhang = (42 * density).roundToInt() * 2f } }
            Box(Modifier.size(270.dp, 370.dp).testTag("flight")) {
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(backing)) { drawRect(Brush.verticalGradient(listOf(Color.Green, Color.Blue))) }
                Box(Modifier.fillMaxSize().background(Color.Magenta))
                LiquidGlassSurface(Modifier.offset(10.dp, 60.dp).size(250.dp, 300.dp), backing, shadow = false, pressFeedback = false,
                    silhouette = if (flying) flight else null, presentation = { GlassSurfacePresentation(25.dp, progress, progress, 1f) })
            }
        } } }
        if (android.os.Build.VERSION.SDK_INT < 33) compose.waitUntil(10_000) { backing.snapshot != null }
        fun capture() = compose.onNodeWithTag("flight").captureToImage()
        val left = with(compose.density) { 10.dp.roundToPx() }; val top = with(compose.density) { 60.dp.roundToPx() }
        for (mode in GlassRendererMode.entries) {
            compose.runOnIdle { runtime.request(mode); flying = true }
            compose.waitForIdle()
            for ((index, phase) in listOf(.14f, .7f, .7f, 1f).withIndex()) {
                compose.runOnIdle { row = flightRows[index]; progress = phase }
                val image = capture().toPixelMap()
                val body = FloatArray(12).also { writeFlight(flightRows[index], density, it) }
                for (y in 0 until image.height) for (x in 0 until image.width) {
                    var distance = Float.MAX_VALUE
                    val px = x + .5f - left; val py = y + .5f - top
                    for (at in 0..6 step 6) {
                        val corner = body[at + 4]
                        val dx = max(body[at] - px, px - body[at + 2]) + corner; val dy = max(body[at + 1] - py, py - body[at + 3]) + corner
                        distance = min(distance, min(max(dx, dy), 0f) + hypot(max(dx, 0f), max(dy, 0f)) - corner)
                    }
                    if (abs(distance) <= 1f) continue
                    val pixel = image[x, y]
                    if (distance > 0f) assertEquals("$mode, row $index: glass at $x, $y, $distance px outside its outline", Color.Magenta.toArgb(), pixel.toArgb())
                    else assertTrue("$mode, row $index: no glass at $x, $y, ${-distance} px inside its outline", pixel.red < .98f || pixel.blue < .98f || pixel.green > .02f)
                }
            }
            assertEquals("$mode: a union failed", 0, compose.runOnIdle { flight.frame(Size.Zero).failedUnions })
            val last = capture()
            compose.runOnIdle { flying = false }
            val stock = capture()
            val rest = FloatArray(12).also { writeFlight(row, density, it) }
            val body = Rect(left + rest[0], top + rest[1], left + rest[2], top + rest[3])
            val a = last.toPixelMap(); val b = stock.toPixelMap()
            val (largest, count) = difference(a, b, 1) { x, y -> android.os.Build.VERSION.SDK_INT < 28 && mixesNeighbours(a, b, body, rest[4], x, y) }
            if (count > 0) HomeNativeEvidence { "flight-at-rest-$mode" }.run {
                save(last.asAndroidBitmap(), org.json.JSONObject().put("frame", "flight")); save(stock.asAndroidBitmap(), org.json.JSONObject().put("frame", "stock"))
            }
            assertEquals("$mode: the flight's last frame differs from the stock surface by up to $largest levels", 0, count)
        }
    }

    /** #1083: a Fluid menu over its trigger on a stepped clock, in its own window and in each renderer this device has. */
    @androidx.test.filters.SdkSuppress(minSdkVersion = 28)
    @Test fun aFluidMenuLeavesItsTriggerInOneStepAndRestsAsStock() { MenuFlight(compose).apply {
        var composed = 0; var measured = 0
        show({ Modifier.align(Alignment.CenterEnd).padding(24.dp).size(CompactControlSize) }) {
            SideEffect { composed++ }
            Box(Modifier.layout { child, constraints -> measured++; val box = child.measure(constraints); layout(box.width, box.height) { box.place(0, 0) } }
                .size(200.dp, 240.dp).background(Color.Red))
        }
        fun flights() = channels() > 0
        val trigger = compose.onNodeWithTag("flight-trigger").fetchSemanticsNode().boundsInRoot
        try {
            for (mode in GlassRendererMode.entries) {
                admit(mode, FluidPopupMotion)
                assertTrue("The trigger hides in the step that gives its menu a body", compose.runOnUiThread { anchor.hidden })
                var last = capture()
                // The menu's material and shadow reach no further than the trigger's own on the first frame.
                val body = trigger.translate(corner(home) - corner(popup) - compose.onNode(isDialog()).fetchSemanticsNode().boundsInRoot.topLeft)
                val reach = body.inflate(with(compose.density) { 24.dp.toPx() } + 2f)
                assertTrue("$mode: the first frame shows no body", last[body.center.x.roundToInt(), body.center.y.roundToInt()].alpha > .9f)
                for (y in 0 until last.height) for (x in 0 until last.width) if (!reach.contains(Offset(x + .5f, y + .5f)))
                    assertTrue("$mode: the first frame draws at $x, $y, away from its trigger $body", last[x, y].alpha <= 1f / 255)
                var frame = 0; var rests = 0; var work = emptyList<Int>()
                while (flights()) {
                    step(); frame++
                    if (!flights()) break
                    // Admission and the first moving frame may compose; no frame between them and the last one does. The popup itself does
                    // so where its rows and its panel report ready (frames 9 and 10), with every motion model, and for the rows measures its menu again.
                    val now = compose.runOnUiThread { listOf(windows, composed, measured, geometry) }
                    val still = if (frame == 9) 2 else 3
                    if (frame > 1) assertEquals("$mode, frame $frame: windows and contents composed, contents measured", work.take(still), now.take(still))
                    if (frame in 2..7 || frame > 12) assertEquals("$mode, frame $frame: menus placed", work, now)
                    work = now
                    if (frame <= 8) capture().let { next ->
                        assertTrue("$mode: frame $frame submits the one before it", difference(last, next, 0).second > 0); last = next
                    }
                    // The kick and the corner end last. Alone, they move the menu by less than a thousandth of a pixel a frame, so nothing
                    // steps in a frame up to and over the hand-over.
                    if (channels() <= 2) capture().let { next -> if (rests++ > 0) assertRests(mode, frame, last, next); last = next }
                    assertTrue("$mode: the menu never rests", frame < 300)
                }
                assertTrue("$mode: the flight ended at frame $frame, after $rests frames at rest", rests > 1)
                assertRests(mode, frame, last, capture())
                repeat(40) { step() }
                val fluid = capture()
                admit(mode, StockPopupMotion)
                var steps = 0
                while (flights()) { step(); assertTrue(steps++ < 600) }
                repeat(40) { step() }
                // A shadow that has been at rest is a retained raster, which rounds up to two levels from its live rings.
                val (largest, count) = difference(fluid, capture(), 2)
                assertEquals("$mode: at rest a Fluid menu differs from the stock one by up to $largest levels", 0, count)
            }
        } finally { compose.mainClock.autoAdvance = true }
    } }
    private fun capture() = compose.onNode(isDialog()).captureToImage().toPixelMap()
    private fun corner(view: android.view.View) = IntArray(2).let { at -> compose.runOnUiThread { view.getLocationOnScreen(at) }; Offset(at[0].toFloat(), at[1].toFloat()) }

    /** The trigger lies over the menu's bottom right. The menu is one row, two-coloured down to 140 dp and empty below it, where the face shows, which is
     * two-coloured from side to side. Places are in dp from the menu's corner. */
    private fun colouredFlight() = MenuFlight(compose).apply {
        show({ Modifier.offset(200.dp, 560.dp).size(120.dp, 44.dp).clickable { opens++; open = true } }, {
            Row(Modifier.fillMaxSize().clickable { faces++ }) { for (colour in listOf(Color.Red, Color.Blue)) Box(Modifier.weight(1f).fillMaxHeight().background(colour)) }
        }) { Column(Modifier.size(250.dp, 222.dp).clickable { rows++ }) { Box(Modifier.size(250.dp, 112.dp).background(Color.Red)); Box(Modifier.size(250.dp, 20.dp).background(Color.Blue)) } }
    }
    private fun surface() = compose.onNodeWithTag("glass-morph-surface", useUnmergedTree = true)
    private fun at(x: Float, y: Float) = Offset(x, y) * compose.density.density

    /** #1109: what a flight does to its content, in each renderer: opacity, cut, zoom and blur, and all of them on through a reversal. */
    @androidx.test.filters.SdkSuppress(minSdkVersion = 28)
    @Test fun aFluidFlightCutsItsContentSharplyAndBlursItOnlyInGlass() { colouredFlight().apply {
        val work = mutableListOf<String>()
        compose.runOnUiThread { GlassWork.observer = { work.add(it) } }
        fun PixelMap.red(at: Offset) = (at + surface().fetchSemanticsNode().boundsInRoot.topLeft - compose.onNode(isDialog()).fetchSemanticsNode().boundsInRoot.topLeft)
            .let { this[it.x.toInt(), it.y.toInt()] }.let { (it.red - it.blue) * it.alpha }
        /** The part of the contrast [reach] dp about an edge that lies within three pixels of it. */
        fun PixelMap.hardness(edge: Offset, along: Offset, reach: Float): Float {
            val (near, whole) = listOf(3f, reach * compose.density.density).map { abs(red(edge + along * it) - red(edge - along * it)) }
            assertTrue("No edge at $edge: $whole", whole > .25f)
            return near / whole
        }
        val right = Offset(1f, 0f); val down = Offset(0f, 1f)
        try { for (mode in GlassRendererMode.entries) {
            val blurs = mode == GlassRendererMode.Normal && android.os.Build.VERSION.SDK_INT >= 31
            compose.runOnUiThread { work.clear() }
            admit(mode, FluidPopupMotion, 6)
            var image = capture()
            for ((name, hardness) in listOf("row" to image.hardness(at(149f, 154.6f), down, 12f), "face" to image.hardness(at(179.9f, 192f), right, 12f), "aperture" to image.hardness(at(170f, 189.3f), down, 5f)))
                assertTrue("$mode: the $name's edge keeps $hardness of its contrast", if (blurs) hardness < .6f else hardness > .9f)
            assertEquals("$mode: the face is drawn outside the outline", 0f, image.red(at(170f, 207.5f)), .03f)
            if (mode == GlassRendererMode.FlatNone) for ((frame, opacity) in listOf(.371f, .270f, .186f, .119f, .068f).withIndex()) {
                if (frame > 0) { step(); image = capture() }
                assertEquals("The face at frame ${frame + 6}", opacity, image.red(at(170f, 191f)), .02f)
            }
            compose.runOnUiThread { assertEquals("$mode: layers", mode == GlassRendererMode.Normal, "layer" in work) }
            // Opacity, place and hardness of the row's edge.
            fun looks() = capture().let { map ->
                val edge = (at(0f, 100f).y.toInt()..at(0f, 183f).y.toInt()).map { Offset(at(149f, 0f).x, it.toFloat()) }.maxBy { map.red(it - down * 3f) - map.red(it + down * 3f) }
                listOf(map.red(edge - at(0f, 12f)), edge.y / compose.density.density, map.hardness(edge, down, 12f))
            }
            admit(mode, FluidPopupMotion, 5)
            val seen = List(4) { frame -> if (frame == 2) compose.runOnUiThread { dismiss() }; if (frame > 0) step(); looks() }
            for ((look, slack) in listOf(.02f, 1f, .1f).withIndex()) {
                val steps = seen.zipWithNext { a, b -> abs(b[look] - a[look]) }
                assertTrue("$mode: look $look jumps where the flight turns: $steps", steps[1] <= max(steps[0], steps[2]) + slack)
            }
        } } finally { compose.runOnUiThread { GlassWork.observer = null } }
    } }

    @Test fun aFluidMenusRowsTakePressesOverItsFaceOnceTheyAreReady() { colouredFlight().apply {
        fun press() = surface().performTouchInput { down(at(125f, 119f)); up() }
        admit(GlassRendererMode.FlatNone, FluidPopupMotion, 8); press()
        assertEquals("Frame 8: rows and faces pressed", 0 to 0, rows to faces)
        step(); press(); assertEquals("Frame 9: rows and faces pressed", 1 to 0, rows to faces)
        while (channels() > 0) step(); press()
        assertEquals("At rest: rows and faces pressed, dismissals", Triple(2, 0, 0), Triple(rows, faces, dismissals))
    } }

    /** The window cancels its own input when a menu closes, so these presses go to the surface. */
    @Test fun aPressBesideAFluidMenuDismissesItOnceAndOnlyWhenItLifts() { colouredFlight().apply {
        fun held() { admit(GlassRendererMode.FlatNone, FluidPopupMotion, 3); surface().performTouchInput { down(at(12f, 12f)) } }
        held(); surface().performTouchInput { cancel() }; val before = opened(); step()
        assertEquals("A cancelled press", 0, dismissals); assertTrue("A cancelled press leaves the menu opening", opened() > before)
        held(); compose.runOnUiThread { open = false }; step(); surface().performTouchInput { up() }
        assertEquals("A press on a menu that its caller has closed", 0, dismissals)
        held(); compose.runOnUiThread { dismiss() }; surface().performTouchInput { up() }
        assertEquals("A press on a menu that Back has closed", 1, dismissals)
    } }

    /** #1109: real input at 50, 100, 150, 250 and 400 ms of each way, from a finger that moves and from one that lifts at once. */
    @Test fun aPressTurnsAFluidFlightRound() { colouredFlight().apply {
        val instrumentation = InstrumentationRegistry.getInstrumentation(); val trigger = compose.onNodeWithTag("flight-trigger").fetchSemanticsNode().boundsInRoot.center
        fun press(view: android.view.View, place: Offset, moves: Boolean) {
            compose.waitUntil(10_000) { view.hasWindowFocus() }
            val at = corner(view) + place; val start = android.os.SystemClock.uptimeMillis()
            if (moves) assertTrue(androidx.test.uiautomator.UiDevice.getInstance(instrumentation).swipe(at.x.toInt(), at.y.toInt(), at.x.toInt() + 6, at.y.toInt() + 6, 5))
            else for (action in 0..1) android.view.MotionEvent.obtain(start, android.os.SystemClock.uptimeMillis(), action, at.x, at.y, 0).let {
                it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; assertTrue(instrumentation.uiAutomation.injectInputEvent(it, true)); it.recycle()
            }
            compose.waitForIdle()
        }
        for (frame in listOf(3, 6, 9, 15, 24)) for (moves in listOf(true, false)) {
            val name = "frame $frame, ${if (moves) "moving" else "at once"}"
            admit(GlassRendererMode.FlatNone, FluidPopupMotion, frame)
            // Beside the drawn menu while it is small, then above its full size.
            press(popup, surface().fetchSemanticsNode().boundsInRoot.topLeft + at(12f, if (frame < 10) 12f else -40f), moves)
            repeat(12) { step() }
            assertTrue("Open, $name: the menu stays open at ${opened()}", opened() < .5f)
            assertEquals("Open, $name: dismissals and rows pressed", 1 to 0, dismissals to rows)
            admit(GlassRendererMode.FlatNone, FluidPopupMotion); while (channels() > 0) step()
            compose.runOnUiThread { open = false }; repeat(frame) { step() }
            press(home, trigger, moves)
            var steps = 0
            while (opened() < .9f) { step(); assertTrue("Close, $name: the menu stays closed", steps++ < 300) }
            assertEquals("Close, $name: opens, dismissals and rows pressed", Triple(1, 0, 0), Triple(opens, dismissals, rows))
        }
    } }

    private fun assertRests(mode: GlassRendererMode, frame: Int, last: PixelMap, next: PixelMap) {
        val window = compose.onNode(isDialog()).fetchSemanticsNode().boundsInRoot.topLeft
        val body = compose.onNodeWithTag("glass-morph-surface", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.translate(-window)
        val (largest, count) = difference(last, next, 1) { x, y -> snapsOnCurve(last, next, body, x, y) }
        if (count > 0) HomeNativeEvidence { "flight-rests-$mode" }.run {
            for ((image, at) in listOf(last to frame - 1, next to frame)) save(android.graphics.Bitmap.createBitmap(image.buffer, image.width, image.height,
                android.graphics.Bitmap.Config.ARGB_8888), org.json.JSONObject().put("frame", at))
        }
        assertEquals("$mode: frame $frame at rest differs from the frame before it by up to $largest levels", 0, count)
    }

    /** A path's mask puts the points of a curve on quarter pixels, so the least change of its radius can move its edge there by one. So along the rim
     * in a corner of [body], a pixel of [next] may be off by a quarter of the contrast that [last] has about it. */
    private fun snapsOnCurve(last: PixelMap, next: PixelMap, body: Rect, x: Int, y: Int): Boolean {
        val radius = with(compose.density) { PopupCornerRadius.toPx() }; val rim = with(compose.density) { 1.3.dp.toPx() }
        val px = x + .5f; val py = y + .5f
        val dx = max(body.left - px, px - body.right) + radius; val dy = max(body.top - py, py - body.bottom) + radius
        if (dx <= 0f || dy <= 0f || abs(hypot(dx, dy) - radius) > rim + 1f) return false
        return (0..24 step 8).all { shift ->
            fun level(map: PixelMap, at: Int) = map.buffer[at].let { (it ushr shift and 255) * if (shift == 24) 1f else (it ushr 24) / 255f }
            val near = (0..8).map { level(last, (y + it / 3 - 1) * last.width + x + it % 3 - 1) }
            abs(level(next, y * last.width + x) - near[4]) <= (near.max() - near.min()) / 4 + 1
        }
    }

    /** #1083: what None draws of a flight itself. Its shadow is the shared renderer's, which takes new bodies. */
    @Test fun aFlightsOutlineAndRimAllocateNothing() {
        val density = compose.density
        val image = ImageBitmap(8, 8)
        val canvas = androidx.compose.ui.graphics.Canvas(image)
        val scope = CanvasDrawScope(); val cache = PopupGlassRimCache(); val rim = GlassRimCache(); val tone = GlassTone()
        val size = Size(250 * density.density, 300 * density.density)
        var row = flightRows[0]
        val flight = GlassSilhouette({ writeFlight(row, density.density, it) }) { GlassSilhouetteGeometry(emptyList()) }
        fun frames() { for (i in 0 until 10_000) {
            row = flightRows[i % 3]
            scope.draw(density, LayoutDirection.Ltr, canvas, size) { drawPopupGlassRim(flight.frame(this.size), tone, .5f, cache, rim.brushes(Offset.Zero, tone)) }
        } }
        fun allocated() = android.os.Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
        frames()
        val bytes = (0..4).minOf { val before = allocated(); frames(); allocated() - before }
        // The counter is the whole process's and moves by thread buffers. One object a frame is at least 160,000 bytes.
        assertTrue("10,000 frames allocated $bytes bytes", bytes < 120_000)
        assertEquals("a union failed", 0, flight.frame(size).failedUnions)
    }

    /** What the lens relies on: a coarse field is read between its samples, and another bitmap is seen in the frame that binds it. */
    @Test fun aLensReadsBetweenTheSamplesOfTheBitmapItBoundLast() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val maps = List(2) { turn -> LensDistanceMap.retained().apply {
            for (row in 0..1) for (column in 0..8) put(column, row, (if (turn == 0) column else 8 - column) / 8f, 0f, 0f)
            show(9, 2)
        } }
        val lens = LensRenderer(); val body = LensGeometry(Rect(0f, 0f, 600f, 700f), 66f)
        val shader = android.graphics.RuntimeShader("uniform shader field; half4 main(float2 p) { return half4(half3(field.eval(p / 16.0).r), 1.0); }")
        var turn by mutableIntStateOf(0)
        compose.setContent { Canvas(Modifier.size(with(compose.density) { 128.toDp() }).testTag("field")) {
            shader.setInputBuffer("field", android.graphics.BitmapShader(maps[turn].bitmap, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
                .apply { setFilterMode(android.graphics.BitmapShader.FILTER_MODE_LINEAR) })
            drawRect(ShaderBrush(shader))
        } }
        val effects = (0..3).map { n ->
            compose.runOnIdle { turn = n % 2 }
            val image = compose.onNodeWithTag("field").captureToImage().toPixelMap()
            for (x in 8 until 120) { val value = ((x + .5f) / 16 - .5f) / 8; assertEquals("frame $n, $x", if (n % 2 == 0) value else 1 - value, image[x, 16].red, .012f) }
            lens.effect(body, 0f, 1.3f, map = maps[n % 2])
        }
        for (n in 1..3) assertNotSame("The lens kept the bitmap of frame ${n - 1}", effects[n - 1], effects[n])
    }

    /** The field is built on the main thread in every frame of a flight. The log is for the phone, which has half a millisecond for it. */
    @Test fun aFlightsMeltAndItsFieldAllocateNothing() {
        val frame = GlassSilhouetteFrame(GlassSilhouetteGeometry(emptyList()), true); val nanos = LongArray(2200); var n = 0
        val bodies = floatArrayOf(0f, 0f, 600f, 700f, 66f, 1f, 560f, -60f, 680f, 60f, 60f, 1f)
        val write: (FloatArray) -> Unit = { bodies.copyInto(it); it[12] = 40f + n % 3 }
        fun frames() { while (n < nanos.size) { val start = System.nanoTime(); frame.fly(write); checkNotNull(frame.field); nanos[n++] = System.nanoTime() - start }; n = 0 }
        fun allocated() = android.os.Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
        frames()
        val bytes = (0..2).minOf { val before = allocated(); frames(); allocated() - before }
        nanos.sort(); android.util.Log.i("FluidMeltField", "samples=${(frame.grid[3] * frame.grid[4]).toInt()} medianUs=${nanos[1100] / 1000} p99Us=${nanos[2178] / 1000} bytes=$bytes")
        // The counter moves by thread buffers of 32 KiB, and one object a frame fills at least one.
        assertTrue("${nanos.size} frames allocated $bytes bytes", bytes < 32_000); assertTrue(frame.melted)
    }
}
