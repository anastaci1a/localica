package io.github.anastaci1a.localica

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.test.*
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.ClassRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

class PopupHostNavigationTest {
    companion object {
        @JvmField @ClassRule val nativeIme: TestRule = NativeImePolicy()
    }

    @get:Rule val compose = localicaComposeRule()
    private val markers = java.util.IdentityHashMap<View, FrameMarker>()
    private var frameViews: () -> List<View> = { emptyList() }
    private var frameState: () -> String = { "" }
    private var stage = 0

    @org.junit.After fun removeMarkers() = compose.runOnUiThread {
        markers.forEach { (view, marker) -> view.overlay.remove(marker) }
    }

    @Test fun settingsBackDuringRetractLeavesWithSubmenu() = navigate(settings = true, expanding = false)
    @Test fun settingsBackDuringExpandThenBackLeavesWithSubmenu() = navigate(settings = true, expanding = true)
    @Test fun subviewBackDuringRetractLeavesWithPage() = navigate(settings = false, expanding = false)
    @Test fun subviewBackDuringExpandThenBackLeavesWithPage() = navigate(settings = false, expanding = true)

    @Test fun libraryBackDuringRetractKeepsBothOpticalSourcesOutsideThePopup() = navigate(settings = false, expanding = false, library = true)
    @Test fun libraryBackDuringExpandKeepsBothOpticalSourcesOutsideThePopup() = navigate(settings = false, expanding = true, library = true)

    @Test fun playlistEditorCancellationLeavesPopupBackUsable() = navigate(settings = false, expanding = true, playlistEditor = true)

    private fun navigate(settings: Boolean, expanding: Boolean, library: Boolean = false, playlistEditor: Boolean = false) {
        var naming by mutableStateOf(playlistEditor)
        var page by mutableStateOf(true)
        var open by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        var popupView: View? = null
        var parentView: View? = null
        var parentProgress = 1f
        frameViews = { listOfNotNull(parentView, popupView) }
        // #812 passive diagnostics: the popup window's own phase and the clock of its last emission, published on Main
        // by the existing work observer. Its foreground alpha is PopupWindowMotion.foreground of that phase.
        var popupPhase = Float.NaN
        var popupPhaseClock = -1L
        frameState = { "parent=$parentProgress open=$open parentAttached=${parentView?.isAttachedToWindow} popupAttached=${popupView?.isAttachedToWindow}" +
            " popupPhase=$popupPhase popupPhaseClock=$popupPhaseClock ${ownerState(anchor)}" }
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalGlassMorphWorkObserver provides { phase, window, progress ->
                if (phase == "geometry" && progress != null && window ===
                    (parentView?.parent as? DialogWindowProvider)?.window) parentProgress = progress
                if (phase == "geometry" && progress != null && window ===
                    (popupView?.parent as? DialogWindowProvider)?.window) { popupPhase = progress; popupPhaseClock = compose.mainClock.currentTime }
            }) {
            Box(Modifier.fillMaxSize().background(Color.Blue))
            @Composable fun Body() {
                parentView = LocalView.current
                anchor = rememberGlassAnchor()
                Column(Modifier.fillMaxSize().background(Color.Blue).padding(24.dp)) {
                    if (library) {
                        val source = LocalFrostedBackdrop.current
                        SideEffect { anchor.source = source }
                        Box(Modifier.glassAnchor(anchor).clickable { open = true }) {
                            androidx.compose.material3.Text("Popup home")
                        }
                    } else SettingsLink("Popup home", anchor = anchor) { open = true }
                    if (open) CompositionLocalProvider(LocalGlassOrigin provides anchor, LocalMotionSpeed provides .5f) {
                        GlassDialog({ open = false }) {
                            popupView = LocalView.current
                            Box(Modifier.size(240.dp).background(Color.Red))
                        }
                    }
                }
            }
            if (library) {
                val source = rememberFrostedBackdrop(Unit)
                androidx.activity.compose.BackHandler(page) { page = false }
                CompositionLocalProvider(LocalFrostedBackdrop provides source, LocalModalBackdrop provides source) {
                    // A real Library source encloses its screen home. Sampling it
                    // after projection would recursively sample the modal itself.
                    Box(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                        GlassPopupNavigation(page) { shown ->
                            if (shown) Body()
                            else Box(Modifier.fillMaxSize().background(Color.Blue).testTag("popup-home-destination"))
                        }
                    }
                }
            } else if (settings) FolderSettings(LibraryUiState(), { page = false }, {}, {}, interfaceContent = { Body() })
            else if (page) GlassDialog({ page = false }, GlassPlacement.Page) { Body() }
            if (naming) AddToPlaylistDialog(emptyList(), io.github.anastaci1a.localica.playlist.PlaylistState(loading = false), null, { naming = false }, { naming = false })
            }
        } }
        if (playlistEditor) {
            val input = compose.onNodeWithContentDescription("New playlist name input")
            input.performClick().performTextInput("Draft")
            val inputView = (input.fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view
            val visibleIme = InstrumentationRegistry.getArguments().getString("popupHostVisibleIme") == "true"
            compose.waitUntil(10_000) { compose.runOnUiThread {
                inputView.hasWindowFocus() && inputView.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java).isAcceptingText &&
                    (!visibleIme || androidx.core.view.ViewCompat.getRootWindowInsets(inputView)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true)
            } }
            compose.onNodeWithText("Cancel").performClick()
            compose.waitForIdle()
        }
        if (settings) {
            compose.onNodeWithText("Interface").performClick()
            compose.onNodeWithText("Glass").performClick()
        }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1600)
        compose.runOnIdle { open = true }
        if (expanding) {
            // Interrupt the actual #608 flight; the legacy 720 ms spring budget
            // can run the new expansion to rest before Back is delivered.
            compose.waitUntil(5000) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                anchor.contact.expansion.value >= .7f
            }
        } else compose.advanceMorphOpening(3200, anchor) { popupView }
        if (expanding) assertTrue("Back interrupts an unfinished expansion", anchor.contact.expansion.value < .99f)
        fun back(view: View?, condition: () -> Boolean) {
            compose.waitUntil(5000) { view?.hasWindowFocus() == true }
            UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressKeyCode(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(5000, condition)
        }
        // Back during expansion must reverse the same window, then the next Back
        // navigates while it is still returning. Also cover an ordinary dismissal.
        if (expanding) back(popupView) { !open }
        else compose.runOnIdle { open = false }
        compose.mainClock.advanceTimeBy(32)
        assertTrue("Return is in flight before navigation", anchor.modalPresent && anchor.contact.expansion.value > 0f)
        val before = redFrame()
        assertTrue("Fixture presents popup foreground before navigation: $before", before.pixels > 100)
        back(parentView) { settings || !page }
        var transitionStarted = false
        for (frame in 0 until 20) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            assertTrue("Popup remains continuous while the host admits navigation", redFrame().pixels > 100)
            transitionStarted = if (settings) compose.onAllNodesWithText("Interface").fetchSemanticsNodes().isNotEmpty()
                else if (library) compose.onAllNodesWithTag("popup-home-destination").fetchSemanticsNodes().isNotEmpty()
                else parentProgress < .995f
            if (transitionStarted) break
        }
        assertTrue("The host must begin its outgoing transition", transitionStarted)
        compose.mainClock.advanceTimeBy(16)
        assertTrue("Navigation preserves the popup in the first outgoing frame", redFrame().pixels > 100)
        assertTrue("The same native popup keeps retracting", popupView?.isAttachedToWindow == true)
        compose.mainClock.advanceTimeBy(32)
        val during = redFrame()
        assertTrue("Outgoing popup fades continuously with its host: $before -> $during",
            during.peak in 1 until before.peak)
        compose.mainClock.advanceTimeBy(208)
        val after = redFrame()
        assertEquals("Popup cannot outlive its outgoing host layer over the destination", 0, after.pixels)
        compose.mainClock.advanceTimeBy(1600)
    }

    @Test fun aTakenPopupFadesWithItsPageOverAStillTrigger() {
        leaveStillPage()
        val before = redFrameAfter(1)
        compose.runOnIdle { fade = .75f }
        val during = redFrameAfter(3)
        assertTrue("A stale popup stays on top while its page fades: $before -> $during", during.peak in 1 until before.peak)
        compose.runOnIdle { fade = 0f }
        assertEquals("A stale popup stays on top of its faded page", 0, redFrameAfter(3).pixels)
        assertEquals("Fixture: the popup window outlives the fade", 2, frameViews().count { it.isAttachedToWindow })
    }

    @Test fun aTakenPopupWindowRestsAfterItsOneRedraw() {
        val flight = leaveStillPage()
        redFrameAfter(3)
        val rested = flight.revision
        redFrameAfter(10)
        assertEquals("The hand-over costs one redraw, not a loop", rested, flight.revision)
    }

    private var fade by mutableFloatStateOf(1f)

    private fun redFrameAfter(frames: Int) = List(frames) { compose.mainClock.advanceTimeByFrame(); redFrame() }.last()

    /** Leaves a page with an open popup and returns once the page has taken it. The host only fades: GlassPopupNavigation
     * also slides the trigger, and any recomposition that follows it redraws the popup window and hides #1097. */
    private fun leaveStillPage(): GlassPopupFlight {
        var open by mutableStateOf(false)
        var leaving by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        var pageView: View? = null
        var popupView: View? = null
        frameViews = { listOfNotNull(pageView, popupView) }
        frameState = { "leaving=$leaving fade=$fade state=${anchor.popup?.state} ${ownerState(anchor)}" }
        compose.setContent { LocalicaTheme {
            pageView = LocalView.current
            Box(Modifier.fillMaxSize().background(Color.Blue).graphicsLayer { alpha = fade }) { GlassPopupHome(departing = leaving) {
                anchor = rememberGlassAnchor()
                Column(Modifier.fillMaxSize().padding(24.dp)) { SettingsLink("Popup home", anchor = anchor) { open = true } }
                if (open) CompositionLocalProvider(LocalGlassOrigin provides anchor) {
                    GlassDialog({ open = false }) { popupView = LocalView.current; Box(Modifier.size(240.dp).background(Color.Red)) }
                }
            } }
        } }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { open = true }
        compose.advanceMorphOpening(3200, anchor) { popupView }
        val flight = requireNotNull(anchor.popup)
        compose.runOnIdle { leaving = true }
        var drewFirst = false
        for (frame in 0 until 60) {
            assertTrue("Fixture: the popup stays drawn until the page takes it", redFrameAfter(1).pixels > 100)
            if (flight.handedOff) break
            drewFirst = drewFirst || flight.revision > 0 && flight.state.presenter == PopupPresenter.Window
        }
        assertTrue("Fixture: the page never took the popup: ${flight.state}", flight.handedOff)
        assertTrue("Fixture: the popup window never drew between departure and the offer, so this run proves nothing", drewFirst)
        return flight
    }

    private data class RedFrame(val pixels: Int, val peak: Int)

    /** #812 passive diagnostic: the popup's bound expansion owner and its held state, read through their State
     * delegates without sampling any motion. It never throws, so it cannot change an outcome; absent fields log as absent. */
    private fun ownerState(anchor: GlassAnchor): String = runCatching {
        // The contact view holds owner\$delegate directly or wraps the Engine view that does.
        var view: Any = anchor.contact.expansion
        if (view.javaClass.declaredFields.none { it.name == "owner\$delegate" })
            view = view.javaClass.getDeclaredField("phase").apply { isAccessible = true }.get(view)
        val owner = (view.javaClass.getDeclaredField("owner\$delegate").apply { isAccessible = true }.get(view) as State<*>).value
            as io.github.anastaci1a.localica.ui.engine.ExpandCollapse? ?: return@runCatching "owner=none"
        val held = runCatching { (owner.javaClass.getDeclaredField("held\$delegate").apply { isAccessible = true }.get(owner) as State<*>).value }
            .getOrElse { "absent" }
        "owner=${System.identityHashCode(owner)} held=$held"
    }.getOrElse { "owner=unreadable(${it.javaClass.simpleName})" }

    private class FrameMarker(val x: Int) : android.graphics.drawable.Drawable() {
        var stage = 0
        private val paint = android.graphics.Paint()
        init { setBounds(x, 100, x + 8, 108) }
        override fun draw(canvas: android.graphics.Canvas) {
            paint.color = android.graphics.Color.rgb(stage * 8, 255, 128)
            canvas.drawRect(bounds, paint)
        }
        override fun setAlpha(alpha: Int) { }
        override fun setColorFilter(filter: android.graphics.ColorFilter?) { }
        @Suppress("DEPRECATION") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    private fun redFrame(): RedFrame {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        stage = stage % 24 + 1
        val requested = stage
        lateinit var views: List<View>
        compose.runOnUiThread {
            views = frameViews().filter { it.isAttachedToWindow }
            views.forEachIndexed { index, view ->
                val marker = markers.getOrPut(view) { FrameMarker(4 + index * 16).also { view.overlay.add(it) } }
                marker.stage = requested
                marker.invalidateSelf()
                view.invalidate()
            }
        }
        var presented: android.graphics.Bitmap? = null
        // Window overlays prove the current frame of both native windows, even
        // when the modal's Compose drawing has transferred into its home layer.
        compose.waitUntil(5000) {
            val next = requireNotNull(automation.takeScreenshot())
            var matches = true
            compose.runOnUiThread {
                views.filter { it.isAttachedToWindow }.forEach { view ->
                    val origin = IntArray(2)
                    view.getLocationOnScreen(origin)
                    val c = next.getPixel(origin[0] + requireNotNull(markers[view]).x + 4, origin[1] + 104)
                    val green = android.graphics.Color.green(c)
                    // A covering native scrim scales all channels equally.
                    matches = matches && green > 80 && kotlin.math.abs(android.graphics.Color.red(c).toFloat() / green - requested * 8 / 255f) < .012f
                }
            }
            if (matches) presented = next else next.recycle()
            matches
        }
        android.util.Log.i("PopupHostNavigation", "stage=$requested clock=${compose.mainClock.currentTime} ${frameState()}")
        val bitmap = requireNotNull(presented)
        return try {
            var count = 0
            var peak = 0
            for (y in 0 until bitmap.height step 2) for (x in 0 until bitmap.width step 2) {
                val c = bitmap.getPixel(x, y)
                val excess = android.graphics.Color.red(c) - maxOf(android.graphics.Color.green(c), android.graphics.Color.blue(c))
                peak = maxOf(peak, excess)
                if (android.graphics.Color.red(c) > 80 && excess > 32) count++
            }
            RedFrame(count, peak)
        } finally { bitmap.recycle() }
    }
}
