package io.github.anastaci1a.localica.ui

import android.app.Dialog
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidPath
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.PopupEvent.*
import io.github.anastaci1a.localica.ui.PopupPresenter.*
import io.github.anastaci1a.localica.ui.engine.EngineHarness
import io.github.anastaci1a.localica.ui.engine.PopupTakeover
import io.github.anastaci1a.localica.ui.engine.PopupTakeover.*
import io.github.anastaci1a.localica.ui.engine.PopupWindowMotion
import io.github.anastaci1a.localica.ui.engine.motionPixelRect
import io.github.anastaci1a.localica.ui.engine.setContext
import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.*

/** #920 step 3: the one transition table (SPEC section 3), the one writer's open generation, and sibling presentations.
 * #1083: a Fluid flight's two bodies and their outline between those edges. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PopupEdgesTest {
    private val window by lazy { checkNotNull(Dialog(RuntimeEnvironment.getApplication()).window) }
    private val basis = SamplingBasis(null, Rect.Zero, null, false)
    private val states = listOf(Closed to null, Admitting to null) + listOf(InWindow, Restoring).flatMap { t -> PopupPresenter.entries.map { t to it } }

    @Test fun everyStateIsReachableAndPresentersOnlyLiveInAWindow() {
        val targets = PopupEdges.values.toSet()
        for ((t, p) in states) if (t != Closed && t != Admitting) assertTrue("$t $p", (t to p) in targets)
        for ((t, p) in targets) assertEquals("$t $p", t >= InWindow, p != null)
        assertTrue(PopupEdges.keys.none { it.first == Closed })
    }

    @Test fun everySpecRow() {
        val rows = mapOf(
            Triple(Admitting, null, Admitted) to (InWindow to Window), // T2
            Triple(Admitting, null, Hide) to (Closed to null), // T3
            Triple(Admitting, null, Gone) to (Closed to null), // T17
            Triple(InWindow, Window, OfferReady) to (InWindow to Offered), // T7
            Triple(InWindow, Offered, OfferTaken) to (InWindow to Taken), // T8
            Triple(InWindow, Offered, SampleLost) to (InWindow to Window),
            Triple(InWindow, Taken, SampleLost) to (InWindow to Window),
            Triple(InWindow, Window, AtHome) to (Restoring to Window), // T9
            Triple(Restoring, Taken, Returned) to (Closed to null), // T10
            Triple(Restoring, Window, Show) to (InWindow to Window), // T11
            Triple(InWindow, Offered, HomeReturns) to (InWindow to Window), // T12
            Triple(InWindow, Taken, HomeReturns) to (InWindow to Releasing), // T13, T15
            Triple(InWindow, Releasing, WindowDrew) to (InWindow to Reclaimed), // C1
            Triple(Restoring, Releasing, WindowDrew) to (Restoring to Reclaimed),
            Triple(InWindow, Reclaimed, OfferReleased) to (InWindow to Window), // T14
            Triple(Restoring, Taken, HomeLeft) to (Restoring to Window),
            Triple(InWindow, Offered, WindowGone) to (InWindow to Offered),
            Triple(Restoring, Offered, Gone) to (Closed to null)) // T17
        for ((key, to) in rows) assertEquals("$key", to, PopupEdges[key])
        for (key in listOf(Triple(InWindow, Window, SampleLost), Triple(InWindow, Window, Show), Triple(InWindow, Releasing, OfferTaken), Triple(InWindow, Releasing, OfferReleased), Triple(InWindow, Taken, WindowDrew), Triple(InWindow, Window, WindowDrew),
            Triple(Admitting, null, HomeLeft), Triple<PopupTakeover, PopupPresenter?, PopupEvent>(Closed, null, Gone))) assertNull("$key", PopupEdges[key])
        for (p in PopupPresenter.entries) {
            assertEquals(Restoring to p, PopupEdges[Triple(InWindow, p, AtHome)])
            assertEquals(Closed to null, PopupEdges[Triple(Restoring, p, Returned)])
        }
    }

    @Test fun aWriterOfAnEarlierOpenIsRefused() {
        val flight = GlassPopupFlight()
        assertTrue(flight.open(basis))
        assertFalse("one open at a time", flight.open(basis))
        val first = flight.state.gen
        assertFalse("intent only: Show while admitting is ignored", flight.advance(first, Show))
        assertTrue(flight.advance(first, Hide))
        assertEquals(PopupState(gen = first), flight.state)
        assertTrue(flight.open(basis))
        assertFalse("a writer of the earlier open never writes", flight.advance(first, Gone))
        assertEquals(Admitting, flight.takeover)
        assertTrue(flight.advance(flight.state.gen, Gone))
    }

    @Test fun windowReceiptsMustNameAWindow() {
        val flight = GlassPopupFlight()
        assertTrue(flight.open(basis))
        assertFalse("no takeover without its admitted window", flight.advance(flight.state.gen, Admitted))
        assertEquals(Admitting, flight.takeover)
        assertNull(flight.window)
        assertTrue(flight.advance(flight.state.gen, Admitted, window))
        for (e in PopupEvent.entries.filter { it.windowReceipt }) assertFalse("$e without a window", flight.receipt(e))
        assertEquals(InWindow to Window, flight.state.takeover to flight.state.presenter)
    }

    @Test fun closingOrDisposingASiblingNeverChangesTheAdmittedPresentation() {
        for (close in listOf(Hide, Gone)) {
            val anchor = GlassAnchor()
            val a = GlassPopupFlight(anchor)
            val b = GlassPopupFlight(anchor)
            assertTrue(a.open(basis))
            assertTrue(b.open(basis))
            assertTrue(b.advance(b.state.gen, Admitted, window))
            assertSame("the newer presentation is admitted", b, anchor.popup)
            val before = b.state
            assertTrue(a.advance(a.state.gen, close))
            assertSame("$close: B stays admitted", b, anchor.popup)
            assertEquals("$close: B's state is unchanged", before, b.state)
            assertEquals(InWindow, anchor.takeover)
        }
    }

    @Test fun aSiblingsReceiptsNeverChangeAnother() {
        val anchor = GlassAnchor()
        val a = GlassPopupFlight(anchor)
        val b = GlassPopupFlight(anchor)
        for (f in listOf(a, b)) { assertTrue(f.open(basis)); assertTrue(f.advance(f.state.gen, Admitted, window)) }
        val before = b.state
        for (e in listOf(OfferTaken, OfferReleased, HomeLeft, HomeReturns)) a.receipt(e)
        assertEquals(before, b.state)
    }

    private val spec = (uiSpec(InterfaceSettings(), UiSpecData(popupMotion = FluidPopupMotion), ExpansionGeometryDomain(1000f, 4000f, 1f / 30)) as SpecResult.Accepted).spec

    /** A Fluid menu on a stepped clock. [home] and [menu] are in dp on the screen; the outline is in pixels from the menu's corner. */
    private inner class Flight(val h: EngineHarness, home: Rect, homeCorner: Float, menu: Rect, val corner: Float, val density: Float = 3f, prepared: Boolean = false) {
        private fun px(r: Rect) = Rect(r.left * density, r.top * density, r.right * density, r.bottom * density)
        private val window = Offset(36f, 90f)
        val motion = PopupWindowMotion(h.clock, spec.expansion, "fluid", prepared, quiet = false, kind = PopupKind.Menu)
        val panel = motionPixelRect(px(menu).translate(-window))
        val trigger = px(home).translate(-window - Offset(panel.left.toFloat(), panel.top.toFloat()))
        private val silhouette = GlassSilhouette({ motion.slots(px(home), homeCorner * density, panel, window, density, it); it[12] = 0f }) { GlassSilhouetteGeometry(emptyList()) }
        val outline get() = silhouette.frame(Size(panel.width.toFloat(), panel.height.toFloat()))
        init { motion.show(true); motion.place(px(home), px(menu), density, corner = corner * density) }
        fun step() = h.advance(1.0 / 60)
        fun rest() { var frames = 0; while (h.clock.activeCount > 0) { step(); assertTrue("never rests", frames++ < 600) } }
        fun admit() { rest(); val owner = motion.expansion; assertTrue(owner.awaitingNativeGate); assertTrue(owner.acknowledgeNativeGate(owner.nativeGeneration)) }
    }

    /** The reference twin's drawn bodies in dp, a trigger of (328, 58, 44, 44) r 22 and a menu of (130, 110, 250, 300) r 25: centre with its kick, size, corner and scale of slot 0, then of slot 1. */
    private val twin = """
open 0: 350 80 18.333 18.333 9.167 .0733 350 80 44 44 22 1
open 1: 346.345 88.430 27.246 27.456 13.623 .1090 349.077 81.731 42.730 42.730 21.365 .9711
open 2: 337.472 110.633 48.884 50.173 24.442 .1955 346.835 85.934 39.648 39.648 19.824 .9011
open 3: 325.903 141.842 77.096 81.007 38.548 .3084 343.912 91.414 35.629 35.629 17.815 .8098
open 6: 290.237 240.158 164.071 184.714 82.035 .6563 334.902 108.309 23.240 23.240 11.620 .5282
close 0: 255 260 250 300 25 1 326 125 11 11 5.5 .25
close 1: 256.935 269.885 245.282 293.339 26.526 .9811 326.489 123.867 11.672 11.672 5.836 .2653
close 2: 261.896 279.829 233.184 276.436 30.089 .9327 327.742 120.850 13.395 13.395 6.698 .3044
close 6: 293.944 231.876 155.032 173.327 40.924 .6201 335.838 97.412 24.528 24.528 12.264 .5575
close 14: 340.655 103.011 41.121 41.930 18.943 .1645 347.639 70.285 40.754 40.754 20.377 .9262""".trim().lines()
        .associate { row -> row.substringBefore(':') to row.substringAfter(": ").split(' ').map { it.toFloat() } }

    /** Every pixel more than one from an edge is filled exactly when it lies in one of the twin's [bodies]: left, top, right, bottom, corner. */
    private fun assertUnion(label: String, outline: GlassSilhouetteFrame, bodies: List<List<Float>>) {
        val pad = 200; val w = 750 + 2 * pad; val h = 900 + 2 * pad
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bitmap).apply { translate(pad.toFloat(), pad.toFloat()); drawPath(outline.path.asAndroidPath(), android.graphics.Paint()) }
        val pixels = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        for (y in 0 until h) for (x in 0 until w) {
            val distance = bodies.minOf { (l, t, r, b, corner) ->
                val dx = abs(x + .5f - pad - (l + r) / 2) - ((r - l) / 2 - corner); val dy = abs(y + .5f - pad - (t + b) / 2) - ((b - t) / 2 - corner)
                min(max(dx, dy), 0f) + hypot(max(dx, 0f), max(dy, 0f)) - corner
            }
            if (abs(distance) > 1f && (distance < 0f) != (pixels[y * w + x] ushr 24 > 127)) fail("$label: pixel ${x - pad}, ${y - pad} is $distance px from the twin's union")
        }
        bitmap.recycle()
    }

    @Test fun aFlightsLensFillsItsRoundedRecordingAsASurfaceAtRestDoes() {
        val flight = GlassSilhouette({ it[2] = 437f; it[3] = 525f; it[4] = 44f }) { GlassSilhouetteGeometry(emptyList()) }
        assertEquals(LensGeometry(Rect(0f, 0f, 219f, 263f), 22f), flight.frame(Size(219f, 263f), .5f, Size(437f, 525f)).geometry)
        assertEquals(LensGeometry(Rect(0f, 0f, 437f, 525f), 44f), flight.frame(Size(437f, 525f)).geometry)
    }

    @Test fun aFluidFlightsBodiesAndTheirUnionAreTheTwins() { EngineHarness(spec = spec).use { h ->
        h.setContext(60); val f = Flight(h, Rect(328f, 58f, 372f, 102f), 22f, Rect(130f, 110f, 380f, 410f), 25f); f.admit()
        for (case in listOf("open", "close")) {
            if (case == "close") { f.rest(); f.motion.show(false) }
            for (frame in 0..14) {
                if (frame > 0) f.step()
                val s = f.outline.slots; val row = twin["$case $frame"] ?: continue
                val bodies = listOf(0, 6).map { at ->
                    val (cx, cy, width, height, corner) = row.subList(at, at + 5)
                    val drawn = listOf((s[at] + s[at + 2]) / 6 + 130, (s[at + 1] + s[at + 3]) / 6 + 110, (s[at + 2] - s[at]) / 3, (s[at + 3] - s[at + 1]) / 3, s[at + 4] / 3)
                    drawn.forEachIndexed { i, value -> assertEquals("$case $frame, slot ${at / 6}, value $i", row[at + i], value, .02f) }
                    assertEquals("$case $frame, slot ${at / 6}, scale", row[at + 5], s[at + 5], 2e-4f)
                    listOf(cx - width / 2 - 130, cy - height / 2 - 110, cx + width / 2 - 130, cy + height / 2 - 110, corner).map { it * 3 }
                }
                assertUnion("$case $frame", f.outline, bodies)
                val box = f.outline.path.asAndroidPath().let { path -> android.graphics.RectF().also { path.computeBounds(it, true) } }
                for ((i, edge) in listOf(box.left, box.top, box.right, box.bottom).withIndex()) {
                    assertEquals("$case $frame, union edge $i", if (i < 2) min(bodies[0][i], bodies[1][i]) else max(bodies[0][i], bodies[1][i]), edge, .1f)
                    assertEquals(edge, f.outline.bounds.let { listOf(it.left, it.top, it.right, it.bottom) }[i], .05f)
                }
            }
        }
        assertEquals("a union failed", 0, f.outline.failedUnions); f.motion.dispose()
    } }

    @Test fun aFluidOutlineIsTheTriggerWhenClosedAndTheMenuWhenOpen() {
        class Case(val name: String, val home: Rect, val homeCorner: Float, val menu: Rect, val corner: Float)
        fun case(name: String, x: Float, y: Float, w: Float, h: Float, homeCorner: Float, left: Float, top: Float, width: Float, height: Float, corner: Float) =
            Case(name, Rect(x, y, x + w, y + h), homeCorner, Rect(left, top, left + width, top + height), corner)
        val cases = listOf(case("fixture", 328f, 58f, 44f, 44f, 22f, 130f, 110f, 250f, 300f, 25f), case("circle", 234f, 47f, 44f, 44f, 22f, 33f, 46f, 252f, 238f, 26f),
            case("pill", 137f, 600f, 120f, 44f, 22f, 72f, 407f, 250f, 238f, 26f), case("picker", 24f, 300f, 200f, 36f, 10f, 17f, 299f, 214f, 196f, 22f),
            case("Sources", 331f, 790f, 44f, 44f, 22f, 130f, 547f, 252f, 288f, 26f), case("row", 341f, 420f, 32f, 32f, 16f, 128f, 419f, 252f, 150f, 26f),
            case("top left edge", 0f, 0f, 44f, 44f, 22f, 8f, 8f, 252f, 300f, 26f), case("top right edge", 367f, 0f, 44f, 44f, 22f, 151f, 8f, 252f, 300f, 26f),
            case("bottom left edge", 0f, 847f, 44f, 44f, 22f, 8f, 583f, 252f, 300f, 26f), case("bottom right edge", 367f, 847f, 44f, 44f, 22f, 151f, 583f, 252f, 300f, 26f))
        for (c in cases) for (density in listOf(2.625f, 3f)) for (prepared in listOf(false, true)) EngineHarness(spec = spec).use { h ->
            h.setContext(60); val f = Flight(h, c.home, c.homeCorner, c.menu, c.corner, density, prepared); val label = "${c.name}, density $density, prepared $prepared"
            fun assertEnd(end: String, slot: Int, expected: Rect, corner: Float) {
                val outline = f.outline; val s = outline.slots; val at = slot * 6
                assertEquals("$label, $end: the body that holds the other", slot, outline.outer)
                val edges = listOf(expected.left, expected.top, expected.right, expected.bottom, corner * density)
                edges.forEachIndexed { i, edge -> assertEquals("$label, $end: edge $i", edge, s[at + i], .01f) }
                val box = android.graphics.RectF().also { outline.path.asAndroidPath().computeBounds(it, true) }
                listOf(box.left, box.top, box.right, box.bottom).forEachIndexed { i, edge -> assertEquals("$label, $end: outline edge $i", edges[i], edge, .01f) }
                assertEquals("$label, $end: scale", 1f, s[at + 5], 1e-5f)
            }
            val menu = Rect(0f, 0f, f.panel.width.toFloat(), f.panel.height.toFloat())
            f.rest(); assertEnd("at the gate", 1, f.trigger, c.homeCorner)
            f.admit(); assertEnd("admitted", 1, f.trigger, c.homeCorner)
            var last = f.outline.slots.copyOf()
            repeat(20) { f.step(); val next = f.outline.slots.copyOf(); assertFalse("$label: frame ${it + 1} submits the one before it", next.contentEquals(last)); last = next
                // The renderer reads a body's corners back from its path as edge to arc end. Unequal ones take another drawing, with other edge pixels.
                for (at in listOf(0, 6)) { val r = next[at + 4]
                    assertEquals("$label: frame ${it + 1}, slot ${at / 6}: the corners of its path", listOf(r, r, r, r), listOf(next[at] + r - next[at],
                        next[at + 1] + r - next[at + 1], next[at + 2] - (next[at + 2] - r), next[at + 3] - (next[at + 3] - r)))
                } }
            f.rest(); assertTrue(f.motion.openAtRest); assertEnd("open", 0, menu, c.corner)
            f.motion.show(false); assertEnd("closing", 0, menu, c.corner)
            f.rest(); assertEnd("returned", 1, f.trigger, c.homeCorner)
            assertEquals("$label: a union failed", 0, f.outline.failedUnions); f.motion.dispose()
        }
    }
}
