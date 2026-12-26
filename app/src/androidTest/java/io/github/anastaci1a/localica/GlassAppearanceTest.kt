package io.github.anastaci1a.localica

import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.LocalInspectionTables
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

class GlassAppearanceTest {
    @get:Rule val compose = createComposeRule()

    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    @Test fun frostedPanelsStillScatterTheParentScene() {
        var top by mutableStateOf(300.dp)
        lateinit var source: FrostedBackdrop
        compose.setContent { LocalicaTheme {
            source = rememberFrostedBackdrop(Unit, dark = false)
            Box(Modifier.size(240.dp).testTag("frost-fixture")) {
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                    val cell = 4.dp.toPx()
                    for (x in 0..(size.width / cell).toInt()) drawRect(if (x % 2 == 0) Color.Black else Color.White,
                        Offset(x * cell, 0f), Size(cell, size.height))
                }
                FrostedSurface(Modifier.offset(y = top).fillMaxSize(), source = source, shadow = false) {}
            }
        } }
        if (Build.VERSION.SDK_INT < 31) compose.waitUntil(10000) { source.fallback != null }
        compose.runOnIdle { top = 0.dp }
        val pixels = compose.onNodeWithTag("frost-fixture").captureToImage().toPixelMap()
        var low = 1f; var high = 0f
        for (x in pixels.width / 4 until pixels.width * 3 / 4) {
            val color = pixels[x, pixels.height / 2].red
            low = minOf(low, color); high = maxOf(high, color)
        }
        assertTrue("Frost must scatter stripes, not show an unfiltered parent: $low..$high", high - low < .12f)
    }

    private val spelledOut = GlassAppearance(blur = .2f, whiteTint = .06f, shadowStrength = .12f, shadowSpread = .6f,
        contrast = .25f, tabBlur = .3f, tabWhiteTint = .16f, shapeDamping = 8f, depth = 1.35f, contrastWeight = 2f, controlExpansion = 1.75f)
    private var explicit by mutableStateOf(false)
    private var dark by mutableStateOf(false)
    private var renderer by mutableStateOf(GlassRendererMode.Normal)
    private var stage by mutableIntStateOf(0)
    private var pageWidth = 0
    private val views = HashMap<String, View>()
    private lateinit var source: FrostedBackdrop
    private val shadows = PreparedShadows()

    @Composable private fun Marker(tag: String, modifier: Modifier = Modifier) {
        views[tag] = LocalView.current
        PresentationMarker(modifier.testTag(tag)) { stage }
    }

    /** A striped page, built anew for every look so that both looks start from the same state. */
    @Composable private fun Page(content: @Composable () -> Unit) {
        val tables = remember { mutableSetOf<CompositionData>() }
        shadows.bind(currentComposer.compositionData, tables)
        key(explicit, dark, renderer) {
            CompositionLocalProvider(LocalInspectionTables provides tables,
                LocalGlassRendererRuntime provides remember { GlassRendererRuntime(renderer) }) {
                LocalicaTheme { GlassPanelTheme(dark) {
                    source = rememberFrostedBackdrop(Unit, dark = dark)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(320.dp, 480.dp).testTag("page")) {
                            Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                                drawRect(if (dark) Color(0xFF101010) else Color(0xFFF4A020))
                                val stripe = 10.dp.toPx()
                                for (x in 0 until 32 step 2) drawRect(if (dark) Color(0xFF101830) else Color(0xFF1030E0),
                                    Offset(x * stripe, 0f), Size(stripe, size.height))
                            }
                            CompositionLocalProvider(LocalFrostedBackdrop provides source, LocalModalBackdrop provides source,
                                LocalGlassAppearance provides if (explicit) spelledOut else LocalGlassAppearance.current, content = content)
                            Marker("page-marker", Modifier.align(Alignment.BottomStart))
                        }
                    }
                } }
            }
        }
    }

    private fun onScreen(tag: String, view: View): Rect {
        val origin = IntArray(2)
        compose.runOnIdle { view.getLocationOnScreen(origin) }
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        return Rect(origin[0] + bounds.left.roundToInt(), origin[1] + bounds.top.roundToInt(),
            origin[0] + bounds.right.roundToInt(), origin[1] + bounds.bottom.roundToInt())
    }

    /** The page on the display, popups included, once the marker's window shows the current stage; the markers are blanked. */
    private fun frame(marker: String): IntArray {
        compose.runOnIdle { stage = (stage + 1) % 32 }
        val page = onScreen("page", views.getValue("page-marker"))
        val seal = onScreen(marker, views.getValue(marker))
        val pixels = IntArray(page.width() * page.height())
        pageWidth = page.width()
        compose.waitUntil(5000) {
            val image = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            try {
                image.getPixels(pixels, 0, pageWidth, page.left, page.top, pageWidth, page.height())
                val seen = image.getPixel(seal.centerX(), seal.centerY())
                seen shr 8 and 255 > 230 && seen and 255 < 25 && abs((seen shr 16 and 255) - stage * 8) < 3
            } finally { image.recycle() }
        }
        for (area in listOf(onScreen("page-marker", views.getValue("page-marker")), seal)) {
            for (y in area.top - 1..area.bottom) for (x in area.left - 1..area.right)
                if (page.contains(x, y)) pixels[(y - page.top) * pageWidth + x - page.left] = 0
        }
        return pixels
    }

    /** Two equal frames also occur before a new shadow leaves its live rings, so both must show the same prepared shadows. */
    private fun settled(marker: String = "page-marker"): IntArray {
        fun prepared(): Pair<IntArray, String> {
            compose.awaitPreparedShadows(shadows)
            return frame(marker) to compose.runOnIdle { shadows.receipt() }
        }
        var (last, drawn) = prepared()
        repeat(40) {
            val (next, receipt) = prepared()
            if (receipt == drawn && next.contentEquals(last)) return next
            last = next; drawn = receipt
        }
        throw AssertionError("The page never settled")
    }

    /** On a held clock work off Main must end within its frame, so that it always shows on the next one. */
    private fun advance(ms: Int) = repeat(ms / 16) { compose.mainClock.advanceTimeByFrame(); compose.awaitPreparedShadows(shadows) }

    /** Draws the default look and the spelled-out one alike. The digests of the default compare two builds on one device. */
    private fun compare(name: String, mode: GlassRendererMode, night: Boolean, frames: () -> List<IntArray>) {
        val (default, expected) = listOf(false, true).map { spelled ->
            compose.runOnIdle { explicit = spelled; renderer = mode; dark = night }
            compose.waitForIdle()
            if (mode == GlassRendererMode.Normal) compose.awaitGlassBackingSnapshot(source)
            frames()
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val root = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: requireNotNull(instrumentation.targetContext.getExternalFilesDir(null))
        File(root, "glass-look-$name-$mode-$night-api${Build.VERSION.SDK_INT}.txt")
            .writeText(default.joinToString("\n") { it.contentHashCode().toString() })
        default.zip(expected).forEachIndexed { index, (seen, wanted) ->
            assertEquals("Changed pixels in $name $mode dark=$night frame=$index", 0, seen.indices.count { seen[it] != wanted[it] })
        }
    }

    private fun everyPage(name: String, frames: () -> List<IntArray>) {
        for (mode in GlassRendererMode.entries) for (night in listOf(false, true)) compare(name, mode, night, frames)
    }

    @Composable private fun Tabs(modifier: Modifier = Modifier) {
        Box(modifier.size(192.dp, 64.dp)) {
            SlidingTabs(listOf(MainTab.Home, MainTab.Library, MainTab.Songs), MainTab.Home, { 0f }, source) { }
        }
    }

    @Test fun everyMaterialKeepsItsDefaultLook() {
        compose.setContent { Page {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                LiquidGlassSurface(Modifier.size(200.dp, 56.dp), pressFeedback = false) {}
                FrostedSurface(Modifier.size(220.dp, 110.dp)) {}
                Tabs()
                SelectionPane(Modifier.size(200.dp, 56.dp))
            }
        } }
        everyPage("materials") { listOf(settled()) }
    }

    @Test fun tabsOnADarkPageKeepTheirDarkInkGlassAndTheirRebound() {
        compose.setContent { Page { Tabs(Modifier.padding(64.dp, 120.dp)) } }
        compare("tabs", GlassRendererMode.Normal, night = true) {
            val host = compose.onNodeWithTag("tab-track-host")
            val frames = mutableListOf(settled())
            compose.mainClock.autoAdvance = false
            var held = false
            try {
                host.performTouchInput { down(Offset(width / 6f, centerY)); held = true; moveBy(Offset(-150f, 0f), 100) }
                advance(400)
                frames += settled()
                host.performTouchInput { up(); held = false }
                repeat(6) { advance(64); frames += settled() }
            } finally {
                try { if (held) host.performTouchInput { cancel() } } finally { compose.mainClock.autoAdvance = true }
            }
            // Between the last two labels only the track covers the page. Glass for white ink would stay below .16 here.
            val density = compose.density.density
            val track = frames[0][(152 * density).toInt() * pageWidth + (192 * density).toInt()] shr 8 and 255
            assertTrue("The track lifts a dark page for its dark ink: $track", track > .2f * 255)
            assertFalse("The pull must deform the tabs", frames[0].contentEquals(frames[1]))
            assertFalse("The release must rebound", frames[2].contentEquals(frames[3]))
            frames
        }
    }

    @Test fun panelLiftedItemAndOpenPopupKeepTheirShadows() {
        var open by mutableStateOf(false)
        lateinit var scene: SelectionScene
        compose.setContent { Page {
            val anchor = rememberGlassAnchor()
            ConnectedSelectionHost(Modifier.fillMaxSize()) {
                scene = checkNotNull(LocalSelectionScene.current)
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                    FrostedSurface(Modifier.size(220.dp, 90.dp)) {}
                    Box(Modifier.size(220.dp, 72.dp).selectionLens(true, false, itemKey = "lifted"))
                    GlassActionButton(AppIcon.ActionInfo, "Open menu", Modifier.glassAnchor(anchor)) { open = true }
                }
            }
            GlassMenu(open, anchor, { open = false }) { Marker("popup-marker", Modifier.padding(48.dp)) }
        } }
        everyPage("shadows") {
            val resting = settled()
            assertTrue("The item must be lifted", scene.lastDrawnRegions.isNotEmpty())
            val closed = compose.runOnIdle { shadows.drawn() }
            compose.runOnIdle { open = true }
            compose.onPopupAction(hasTestTag("popup-marker"), shown = true)
            val popup = settled("popup-marker")
            assertTrue("The popup's shadow must be awaited too", compose.runOnIdle { shadows.drawn().any { it !in closed } })
            compose.runOnIdle { open = false }
            compose.awaitPopupGone(hasTestTag("popup-marker"))
            listOf(resting, popup)
        }
    }
}
