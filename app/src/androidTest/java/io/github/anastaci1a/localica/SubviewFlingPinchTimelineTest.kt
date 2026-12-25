package io.github.anastaci1a.localica

import android.graphics.Color
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.browse.*
import io.github.anastaci1a.localica.diagnostics.Diagnostics
import io.github.anastaci1a.localica.library.*
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.playlist.*
import io.github.anastaci1a.localica.ui.*
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

/** #535 (b): pinches that meet another scroll of the same playlist, a fling before them or a
 * drag right after them, must leave rows that move and a list that pinches again. Real
 * dispatch and the real Choreographer: the Compose test clock stops the fling first. */
class SubviewFlingPinchTimelineTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation = instrumentation.uiAutomation
    private val route = BrowseRoute(MainTab.Playlists, MediaRef(MediaKind.Playlist, "timeline-playlist"), "Timeline playlist")
    // Written by the main thread's draws, read by the injecting test thread.
    @Volatile private var position = 0 to 0
    @Volatile private var movedAt = 0L
    @Volatile private var drawn: PinchDrawnFrame? = null
    private val probe = BrowseScrollFrameProbe().apply { onFrame = { frame ->
        val now = frame.index to frame.offset
        if (now != position) { position = now; movedAt = SystemClock.uptimeMillis() }
    } }
    // Diagnostics recorded before the pinch under test say nothing about it.
    private var since = 0L

    private class Screen(val x: Float, val y: Float, val width: Int, val height: Int, val density: Float)
    private fun ActivityScenario<ComponentActivity>.show(songs: Int, provided: ProvidedValue<*>): Screen {
        val tracks = List(songs) { Track("timeline:$it", "Song ${it.toString().padStart(3, '0')}",
            artist = "Timeline Artist $it", album = "Timeline Album ${it / 10}", fileName = "$it.mp3", relativePath = "$it.mp3") }
        val playlist = ManualPlaylist(id = "timeline-playlist", name = "Timeline playlist",
            entries = tracks.mapIndexed { i, track -> SongRow("timeline-entry-$i", track) })
        val snapshot = LibrarySnapshot(folders = listOf(FolderSelection("timeline-root", "Music")), tracks = tracks)
        onActivity { activity -> activity.setContent { FixtureTime.WithClock { EngineRecord { LocalicaTheme { Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(provided) {
                BrowserScreen(LibraryUiState(snapshot, loading = false), PlaylistState(listOf(playlist), loading = false),
                    route, {}, {}, {}, { _, _, _ -> }, null, null, true, false, queryDispatcher = Dispatchers.Unconfined)
            }
        } } } } } }
        SystemClock.sleep(1500)
        lateinit var screen: Screen
        onActivity { activity ->
            val view = activity.window.decorView
            val origin = IntArray(2).also { view.getLocationOnScreen(it) }
            screen = Screen(origin[0].toFloat(), origin[1].toFloat(), view.width, view.height, activity.resources.displayMetrics.density)
        }
        return screen
    }

    /** Operator samples in device pixels (1440 px wide, 3.5 px/dp), times in ms from fling down. */
    private class Sample(val at: Double, val first: Pair<Float, Float>, val second: Pair<Float, Float>? = null)
    private val operatorDensity = 3.5f
    private val fling = listOf(Sample(0.0, 1060f to 1627.8f), Sample(7.5, 1082.8f to 1525.6f),
        Sample(16.4, 1119.6f to 1392.4f), Sample(24.6, 1178f to 1220.3f), Sample(33.0, 1260.4f to 987.2f),
        Sample(41.0, 1424.9f to 521f))
    private val flingUp = 49.5
    private val pinchDown = 323.8
    // Pointer 0 per recorded frame (8.3 ms apart); pointer 1 follows the same normalized path.
    private val first = listOf(859.5f to 1695.5f, 859.5f to 1695.5f, 859.5f to 1695.5f, 859.5f to 1695.5f,
        859.5f to 1695.5f, 859.5f to 1695.5f, 851.7f to 1707.8f, 845.5f to 1720.6f, 841.5f to 1729.9f,
        836.7f to 1745.9f, 829.2f to 1772.5f, 819.7f to 1807.5f, 805.0f to 1853.3f, 792.0f to 1895.9f,
        781.2f to 1940.9f, 773.0f to 1973.5f, 767.5f to 2005.5f, 765.0f to 2026.9f, 763.5f to 2041.4f,
        762.5f to 2050.5f, 761.7f to 2056.6f, 761.7f to 2061.1f, 761.5f to 2063.5f)
    private val secondStart = 952f to 1019f
    private val secondEnd = 1067f to 803f
    private val pinchHoldUntil = 533.0 + 323.8
    private val pinchUp = 549.7 + 323.8
    // Emulator readbacks and handoffs can take 1.7 s; the stuck transaction expires only after 3 s.
    private val retireDeadlineMillis = 2400L

    private fun event(down: Long, at: Long, action: Int, points: List<Pair<Float, Float>>): MotionEvent {
        val props = Array(points.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(points.size) { i -> MotionEvent.PointerCoords().apply { x = points[i].first; y = points[i].second; pressure = 1f; size = .03f } }
        return MotionEvent.obtain(down, at, action, points.size, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
    }
    private fun inject(event: MotionEvent, sync: Boolean = false) { automation.injectInputEvent(event, sync); event.recycle() }

    /** What was really injected, when the delay began, and when the list last moved before the first finger landed. */
    private class Touch(val seenMoving: Long, val first: Long, val second: Long, val lastMove: Long)

    /** The recorded timeline; [inward] runs its spread backwards and starts the delay once the fling is seen moving,
     * [mirrored] flings towards the top, and without [flung] only the two fingers play. */
    private fun replay(screen: Screen, secondGapMillis: Double, extraDelayMillis: Double,
        inward: Boolean = false, mirrored: Boolean = false, flung: Boolean = true): Touch {
        val scale = screen.density / operatorDensity
        fun map(p: Pair<Float, Float>) = screen.x + p.first * scale to screen.y + p.second * scale
        val fling = if (!mirrored) fling else fling.map {
            Sample(it.at, it.first.first to fling.first().first.second + fling.last().first.second - it.first.second) }
        var start = SystemClock.uptimeMillis()
        fun waitUntil(at: Double): Long {
            val target = start + at.toLong()
            while (SystemClock.uptimeMillis() < target) SystemClock.sleep(1)
            return SystemClock.uptimeMillis()
        }
        val flingDown = waitUntil(0.0)
        if (flung) {
            inject(event(flingDown, flingDown, MotionEvent.ACTION_DOWN, listOf(map(fling[0].first))))
            fling.drop(1).forEach { inject(event(flingDown, waitUntil(it.at), MotionEvent.ACTION_MOVE, listOf(map(it.first)))) }
        }
        var flungAt = waitUntil(flingUp)
        if (flung) inject(event(flingDown, flungAt, MotionEvent.ACTION_UP, listOf(map(fling.last().first))), sync = inward)
        if (inward) {
            // The first movement drawn after the app handled the release may still be the drag's; the next is the fling's.
            repeat(2) { val seen = movedAt; await(2000) { movedAt != seen } }
            flungAt = SystemClock.uptimeMillis()
            start = flungAt - flingUp.toLong()
        }

        val total = first.zipWithNext { a, b -> kotlin.math.hypot(b.first - a.first, b.second - a.second) }.sum()
        var travelled = 0f
        val frames = first.mapIndexed { i, point ->
            if (i > 0) travelled += kotlin.math.hypot(point.first - first[i - 1].first, point.second - first[i - 1].second)
            val f = travelled / total
            point to (secondStart.first + (secondEnd.first - secondStart.first) * f to secondStart.second + (secondEnd.second - secondStart.second) * f)
        }.let { if (inward) it.asReversed() else it }
        val downAt = pinchDown + extraDelayMillis
        val down = waitUntil(downAt)
        val lastMove = movedAt
        inject(event(down, down, MotionEvent.ACTION_DOWN, listOf(map(frames[0].first))))
        val second = waitUntil(downAt + secondGapMillis)
        inject(event(down, second, MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            listOf(map(frames[0].first), map(frames[0].second))))
        frames.forEachIndexed { i, (a, b) ->
            if (i > 0) inject(event(down, waitUntil(downAt + secondGapMillis + i * 8.3), MotionEvent.ACTION_MOVE, listOf(map(a), map(b))))
        }
        val (a, b) = frames.last()
        inject(event(down, waitUntil(pinchHoldUntil + extraDelayMillis), MotionEvent.ACTION_MOVE, listOf(map(a), map(b))))
        inject(event(down, waitUntil(pinchUp + extraDelayMillis), MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            listOf(map(a), map(b))))
        inject(event(down, waitUntil(pinchUp + extraDelayMillis + 4), MotionEvent.ACTION_UP, listOf(map(a))), sync = true)
        return Touch(flungAt, down, second, lastMove)
    }

    private fun drag(x: Float, fromY: Float, toY: Float, millis: Long, steps: Int) {
        val down = SystemClock.uptimeMillis()
        inject(event(down, down, MotionEvent.ACTION_DOWN, listOf(x to fromY)))
        for (i in 1..steps) {
            SystemClock.sleep(millis / steps)
            inject(event(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, listOf(x to fromY + (toY - fromY) * i / steps)))
        }
        inject(event(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, listOf(x to toY)), sync = true)
    }

    private fun scrollBack(screen: Screen) {
        val x = screen.x + 200f * screen.density; val y = screen.y + 300f * screen.density
        drag(x, y, y + 120f * screen.density, 300, 12)
    }

    /** The operator's pointer-location recording (2026-11-04): in a List Compact playlist, a fast fling
     * up, then ~274 ms later (fling still running) both fingers land in one frame and spread
     * vertically (pinch out to List Normal). */
    @Test fun operatorFlingThenSpreadRetiresItsHeaderTransaction() {
        val args = InstrumentationRegistry.getArguments()
        val gaps = (args.getString("gaps") ?: "0,0,0,2,2,2,4,4").split(",").map { it.toDouble() }
        val prefs = BrowsePreferences(instrumentation.targetContext)
        val original = prefs.read(route); val overridden = prefs.overridden(route)
        val failures = mutableListOf<String>()
        try {
            for (gap in gaps) {
                prefs.write(route, BrowseStyle(listSize = ListSize.Compact), true)
                // The header reports a frame for every drawn frame of a live header transaction.
                var lastHeaderFrame = 0L
                ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                    val screen = scenario.show(103, LocalCollectionHeaderFrameObserver provides { lastHeaderFrame = SystemClock.uptimeMillis() })
                    val label = "gap=$gap"
                    replay(screen, gap, 0.0)
                    val released = SystemClock.uptimeMillis()
                    SystemClock.sleep(retireDeadlineMillis)
                    // Scroll down, as the operator did: a live transaction redraws its header every frame.
                    scrollBack(screen)
                    SystemClock.sleep(100)
                    var lingered = 0L
                    scenario.onActivity { lingered = lastHeaderFrame - released }
                    val committed = prefs.read(route).listSize == ListSize.Normal
                    android.util.Log.i("P535", "timeline $label lastHeaderFrame=+$lingered committed=$committed")
                    // A settled pinch retires within a few hundred ms. One awaiting header geometry that
                    // can never arrive holds every row frozen at the source until its 3 s expiry.
                    if (lingered > retireDeadlineMillis) failures += "$label: header transaction still drawing ${lingered} ms after release"
                }
            }
        } finally { prefs.write(route, original, overridden) }
        assertTrue("Frozen: $failures", failures.isEmpty())
    }

    private fun await(millis: Long, done: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + millis
        while (!done()) { if (SystemClock.uptimeMillis() >= end) return false; SystemClock.sleep(20) }
        return true
    }
    /** The pinch owner's latest recorded phase; at rest it holds no source and no target. */
    private fun phase() = Diagnostics.ring.snapshot().lastOrNull {
        it.sequence >= since && it.tag == PinchDiagnosticsTag && it.message.startsWith("pinch tx=") }?.message ?: unrecorded
    private val unrecorded = "no pinch recorded"
    private fun atRest() = "null>null" in phase()

    /** Presented rows, away from the header, the floating controls and the scrollbar. */
    private fun rows(screen: Screen): List<IntArray> {
        var image = automation.takeScreenshot()
        for (retry in 1..10) if (image == null) { SystemClock.sleep(100); image = automation.takeScreenshot() }
        val shot = checkNotNull(image) { "Fixture: the device returned no screenshot" }
        try {
            val top = screen.y.toInt()
            return (top + screen.height / 5 until top + screen.height * 4 / 5).map { y ->
                IntArray(screen.width * 3 / 5).also { shot.getPixels(it, 0, it.size, screen.x.toInt(), y, it.size, 1) } }
        } finally { shot.recycle() }
    }
    /** How far down [before] reappears in [after], up to [most] pixels; 0 when the picture stayed. A shift is given up
     * as soon as it differs as much as the best so far, because a full comparison outlasts the wait on a slow device. */
    private fun shift(before: List<IntArray>, after: List<IntArray>, most: Int): Int {
        var best = 0
        var least = Int.MAX_VALUE
        for (shift in 0..most) {
            if (least == 0) break
            var count = 0
            rows@ for (y in 0 until before.size - most step 4) for (x in before[y].indices step 8) {
                if (kotlin.math.abs(Color.green(before[y][x]) - Color.green(after[y + shift][x])) > 24 && ++count >= least) break@rows
            }
            if (count < least) { least = count; best = shift }
        }
        return best
    }

    // Further from either end than the two viewports the header can be measured across.
    private val deepRows = 80

    /** One fling caught by a pinch in, a scroll, and a pinch out that restores [size]. Throws on a frozen page;
     * returns what differed when the gesture did not happen as intended. */
    private fun round(screen: Screen, prefs: BrowsePreferences, size: ListSize, songs: Int, delay: Double, gap: Double): String? {
        since = Diagnostics.ring.totalAdded
        drawn = null
        val touch = replay(screen, gap, delay - (pinchDown - flingUp), inward = true, mirrored = position.first > songs / 2)
        val retired = await(retireDeadlineMillis) { drawn != null && atRest() }
        if (drawn == null && (atRest() || phase() == unrecorded)) return "the pinch in was not recognized (${phase()})"
        val committed = prefs.read(route).listSize != size
        val problems = mutableListOf<String>()
        if (!retired) problems += "the pinch still owns the page $retireDeadlineMillis ms after release"
        val caught = position
        val before = rows(screen)
        scrollBack(screen)
        SystemClock.sleep(500)
        val scrolled = position
        val pixels = shift(before, rows(screen), (220 * screen.density).toInt())
        if (pixels < 60 * screen.density) problems += "a ${(120 * screen.density).toInt()} px scroll moved the visible rows $pixels px " +
            "while the list went from $caught to $scrolled"
        val state = "${phase()} drawn=${drawn?.let { "progress ${it.progress} held ${it.held} destination ${it.destinationReady}" }} " +
            Diagnostics.ring.snapshot().lastOrNull { it.sequence >= since && it.level == 'W' && it.tag == PinchDiagnosticsTag }?.message.orEmpty()
        if (committed || !retired) {
            replay(screen, 0.0, flingUp - pinchDown, flung = false)
            if (!await(5000) { prefs.read(route).listSize == size && atRest() })
                problems += "a second pinch left ${prefs.read(route).listSize}, not $size (${phase()})"
        }
        val actual = "touches ${touch.second - touch.first} ms apart, ${touch.first - touch.seenMoving} ms after the fling was seen moving"
        android.util.Log.i("P535", "sweep $size gap=$gap delay=$delay: $actual, at $caught, scrolled $pixels px, problems=$problems")
        assertTrue("Frozen in $size, $actual: ${problems.joinToString("; ")}. State before the second pinch: $state", problems.isEmpty())
        return when {
            !committed -> "the pinch in was released without changing the view"
            caught.first !in deepRows..songs - deepRows -> "the pinch landed at row ${caught.first}, not deep in the list"
            touch.first - touch.lastMove > 150 -> "the fling had stopped ${touch.first - touch.lastMove} ms before the touch"
            // Injecting one event can take 60 ms on a loaded emulator, so a small gap is asked for but not required.
            touch.second - touch.first > 80 || kotlin.math.abs(touch.first - touch.seenMoving - delay) > 40 -> actual
            else -> null
        }
    }

    /** #535 (b), the reported steps swept: a fling deep in a long playlist, caught by two fingers sent up to
     * 32 ms apart that pinch in. Every round must leave rows that scroll and a list that pinches again. */
    @Test fun flingCaughtByAPinchInLeavesTheDeepListMovingAndPinchable() {
        val args = InstrumentationRegistry.getArguments()
        fun sweep(name: String, usual: String) = (args.getString(name) ?: usual).split(",").map { it.toDouble() }
        val gaps = sweep("pinchGaps", "0,4,8,16,32")
        val delays = sweep("pinchDelays", "30,120,274")
        val songs = 400
        val prefs = BrowsePreferences(instrumentation.targetContext)
        val original = prefs.read(route); val overridden = prefs.overridden(route)
        try {
            pinchDrawProbe = { drawn = it }
            for (size in listOf(ListSize.Normal, ListSize.Compact)) {
                prefs.write(route, BrowseStyle(listSize = size), true)
                position = 0 to 0
                ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                    val screen = scenario.show(songs, LocalBrowseScrollFrameProbe provides probe)
                    val x = screen.x + 200f * screen.density
                    repeat(40) { if (position.first < songs / 3) {
                        drag(x, screen.y + 520f * screen.density, screen.y + 200f * screen.density, 60, 6)
                        SystemClock.sleep(400)
                    } }
                    assertTrue("Fixture: flings only reached row ${position.first} in $size", position.first >= songs / 3)
                    SystemClock.sleep(1500)
                    for (delay in delays) for (gap in gaps) {
                        val misses = mutableListOf<String>()
                        while (true) {
                            misses += round(screen, prefs, size, songs, delay, gap) ?: break
                            assertTrue("Fixture: $size gap=$gap delay=$delay never happened as intended: $misses", misses.size < 3)
                        }
                    }
                }
            }
        } finally { pinchDrawProbe = null; prefs.write(route, original, overridden) }
    }

    /** A pinch in released at once, then one finger that drags while the pinch still reads its source, so the
     * list refuses the pinch's anchor. Throws when the rows do not follow that finger; returns what differed
     * when the gestures did not meet that way. */
    private fun dragDuringCapture(screen: Screen, prefs: BrowsePreferences): String? {
        since = Diagnostics.ring.totalAdded
        fun anchor(phase: String) = Diagnostics.ring.snapshot().any {
            it.sequence >= since && it.tag == "CollectionHeaderAnchor" && it.message.startsWith("phase=$phase") }
        val x = screen.x + 200f * screen.density; val middle = screen.y + screen.height * .55f
        fun pair(apart: Int) = listOf(x to middle - apart * screen.density, x to middle + apart * screen.density)
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        val pinch = SystemClock.uptimeMillis()
        inject(event(pinch, pinch, MotionEvent.ACTION_DOWN, pair(120).take(1)))
        inject(event(pinch, pinch, MotionEvent.ACTION_POINTER_DOWN or second, pair(120)))
        for (apart in listOf(90, 60, 30)) {
            SystemClock.sleep(8)
            inject(event(pinch, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, pair(apart)))
        }
        inject(event(pinch, SystemClock.uptimeMillis(), MotionEvent.ACTION_POINTER_UP or second, pair(30)))
        inject(event(pinch, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, pair(30).take(1)))

        val down = SystemClock.uptimeMillis()
        fun finger(action: Int, up: Int) = inject(event(down, SystemClock.uptimeMillis(), action,
            listOf(x to middle - up * screen.density)), sync = action == MotionEvent.ACTION_UP)
        finger(MotionEvent.ACTION_DOWN, 0)
        finger(MotionEvent.ACTION_MOVE, 12)
        finger(MotionEvent.ACTION_MOVE, 24)
        var pixels = 0
        var met = false
        try {
            // The held finger keeps the list's scroll, so the anchor is refused whenever the capture ends.
            met = await(4000) { anchor("retired active=true") } && !anchor("anchor-corrected")
            if (met) {
                assertTrue("Frozen: the pinch still held the page $retireDeadlineMillis ms after it lost its anchor (${phase()})",
                    await(retireDeadlineMillis) { atRest() })
                // Wait until two pictures in a row agree, so the baseline is the settled picture.
                var before = rows(screen)
                assertTrue("Fixture: the rows did not stand still under the held finger (${phase()})", await(3000) {
                    val next = rows(screen)
                    next.indices.all { next[it].contentEquals(before[it]) }.also { before = next }
                })
                for (up in 34..124 step 10) { SystemClock.sleep(16); finger(MotionEvent.ACTION_MOVE, up) }
                // A slow device draws the last moves late; the finger stays down meanwhile.
                await(2000) {
                    pixels = shift(rows(screen), before, (220 * screen.density).toInt())
                    pixels >= 60 * screen.density
                }
            }
        } finally { finger(MotionEvent.ACTION_UP, 124) }
        val state = phase()
        await(5000) { atRest() }
        android.util.Log.i("P535", "drag during capture: met=$met, $pixels px, $state")
        if (!met) return "the drag did not take the anchor before it was measured ($state)"
        assertTrue("Frozen: a ${(100 * screen.density).toInt()} px drag moved the visible rows $pixels px, " +
            "after the pinch lost its anchor ($state)", pixels >= 60 * screen.density)
        val committed = prefs.read(route).listSize
        assertTrue("The released pinch left $committed", committed == ListSize.Compact)
        since = Diagnostics.ring.totalAdded
        replay(screen, 0.0, flingUp - pinchDown, flung = false)
        assertTrue("A second pinch left ${prefs.read(route).listSize} (${phase()})",
            await(5000) { prefs.read(route).listSize == ListSize.Normal && atRest() })
        return null
    }

    /** #535: a drag that starts before a released pinch has read its source takes the list from the pinch's
     * anchor while the header, just above the rows, is still part of the pinch. The rows must follow it. */
    @Test fun dragBeforeAPinchHasItsAnchorMovesTheRowsNearTheHeader() {
        val prefs = BrowsePreferences(instrumentation.targetContext)
        val original = prefs.read(route); val overridden = prefs.overridden(route)
        try {
            val misses = mutableListOf<String>()
            while (true) {
                prefs.write(route, BrowseStyle(listSize = ListSize.Normal), true)
                position = 0 to 0
                misses += ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                    val screen = scenario.show(103, LocalBrowseScrollFrameProbe provides probe)
                    val x = screen.x + 200f * screen.density; val y = screen.y + 400f * screen.density
                    fun scrollUntil(by: Float, done: () -> Boolean) = repeat(20) { if (!done()) {
                        drag(x, y, y + by * screen.density, 300, 12)
                        SystemClock.sleep(600)
                    } }
                    // Leave only the header's last pixels on screen: still measurable, and clear of the compared rows.
                    scrollUntil(-120f) { position.first > 0 }
                    scrollUntil(40f) { position.first == 0 }
                    assertTrue("Fixture: the list rests at $position, not at the header's end", position.first == 0 && position.second > 0)
                    dragDuringCapture(screen, prefs)
                } ?: break
                assertTrue("Fixture: the drag never met the capture: $misses", misses.size < 5)
            }
        } finally { prefs.write(route, original, overridden) }
    }
}
