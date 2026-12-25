package io.github.anastaci1a.localica

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Debug
import android.os.SystemClock
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import io.github.anastaci1a.localica.browse.*
import io.github.anastaci1a.localica.browse.BrowserItem
import io.github.anastaci1a.localica.library.*
import io.github.anastaci1a.localica.library.TrackSort
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.navigation.MediaKind
import io.github.anastaci1a.localica.navigation.MediaRef
import io.github.anastaci1a.localica.playlist.PlaylistState
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.spec.ScrollbarSpec
import java.io.File
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Frame-sequence tests of the scrollbar thumb over a real lazy grid with a header and uneven rows. */
class ScrollbarContinuityTest {
    @get:Rule val compose = createComposeRule()
    private val items = List(80) { BrowserItem(MediaRef(MediaKind.Album, "a$it"), "T$it", null, emptyList()) }
    private lateinit var state: LazyGridState
    private lateinit var scope: CoroutineScope
    private var density = 1f
    private val transit = ArtworkTransit()

    private fun host() {
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalArtworkTransit provides transit) {
                density = LocalDensity.current.density
                state = rememberLazyGridState(); scope = rememberCoroutineScope()
                Box(Modifier.height(500.dp).width(300.dp)) {
                    LazyVerticalGrid(GridCells.Fixed(1), Modifier.fillMaxSize(), state = state) {
                        item { Text("Header", Modifier.height(180.dp)) }
                        items(items.size) { Text("Row $it", Modifier.height(if (it % 7 == 0) 90.dp else 60.dp)) }
                    }
                    BrowseScrollbar(state, items, TrackSort.Title, Modifier.align(androidx.compose.ui.Alignment.CenterEnd))
                }
            }
        } }
        compose.waitForIdle()
    }

    private fun thumb() = compose.onNodeWithTag("browse-scrollbar-thumb").fetchSemanticsNode().boundsInRoot
    // The point of the thumb at fraction f of the track is where the finger or scroll position really is.
    private fun covered(track: Rect? = null): Float {
        val t = thumb(); val b = track ?: compose.onNodeWithTag("browse-scrollbar").fetchSemanticsNode().boundsInRoot
        val f = ((t.top - b.top) / (b.height - t.height)).coerceIn(0f, 1f)
        return t.top + f * t.height
    }
    private fun bar() = compose.onNodeWithTag("browse-scrollbar")

    private fun sweep(step: Float, forward: Boolean) {
        if (!forward) compose.runOnIdle { scope.launch { state.scrollBy(1e7f) } }.also { compose.waitForIdle() }
        // #678 instrumentation (log only): the track bounds before and after, every sampled top, and the sweep time.
        val label = "step=$step ${if (forward) "forward" else "backward"}"
        val started = System.nanoTime()
        val trackBefore = bar().fetchSemanticsNode().boundsInRoot
        compose.mainClock.autoAdvance = false
        val tops = mutableListOf<Float>()
        var guard = 0
        var first = true
        while (guard++ < 4000) {
            // The previous sample's idle state also admits the next scroll. Always retain the first sample.
            val done = compose.runOnIdle {
                if (!first && (if (forward) !state.canScrollForward else !state.canScrollBackward)) true
                else { scope.launch { state.scrollBy(if (forward) step else -step) }; false }
            }
            if (done) break
            first = false
            compose.mainClock.advanceTimeByFrame()
            // The fixed-height track does not move; fetching the thumb already waits for idle.
            tops += covered(trackBefore)
        }
        compose.mainClock.autoAdvance = true
        val trackAfter = bar().fetchSemanticsNode().boundsInRoot
        android.util.Log.i("Trim678", "$label samples=${tops.size} ms=${(System.nanoTime() - started) / 1_000_000} track=$trackBefore -> $trackAfter")
        tops.chunked(120).forEachIndexed { i, chunk -> android.util.Log.i("Trim678", "$label tops[$i] ${chunk.joinToString(" ")}") }
        val deltas = tops.zipWithNext { a, b -> if (forward) b - a else a - b }
        val travel = 500f * density
        assertTrue("monotonic: ${deltas.min()}", deltas.min() >= -.5f)
        assertTrue("continuous (step $step): ${deltas.max()}", deltas.max() <= travel * (step / 12000f * 2.5f + .01f) + 2f)
    }

    @Test fun slowScrollToBothEndsIsMonotonicAndContinuous() { host(); sweep(6f * density, true); sweep(6f * density, false) }
    @Test fun fastScrollToBothEndsIsMonotonicAndContinuous() { host(); sweep(300f * density, true); sweep(300f * density, false) }

    @Test fun firstPixelsMoveTheThumbProportionally() {
        host()
        val rest = thumb().top
        compose.runOnIdle { scope.launch { state.scrollBy(3f) } }; compose.waitForIdle()
        assertTrue("thumb must respond to 3 px", thumb().top > rest)
    }

    // #704: the held thumb grows by a constant width and by a capped share of its resting length.
    @Test fun heldThumbGrowsBySpecInwardStaysInTheTrackAndReturns() {
        host()
        compose.revealScrollbar(state)
        val rest = thumb()
        val top = bar().fetchSemanticsNode().boundsInRoot.top
        bar().performTouchInput { down(Offset(centerX, rest.center.y - top)) }
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        val held = thumb()
        val extra = ScrollbarSpec.heldExtraLength(rest.height, ScrollbarSpec.heldMaxExtraLength.value * density)
        assertEquals("width + constant", rest.width + ScrollbarSpec.heldExtraWidth.value * density, held.width, 1.5f)
        assertEquals("length + capped share", rest.height + extra, held.height, 1.5f)
        assertEquals("anchored to the edge", rest.right, held.right, 1.5f)
        assertTrue(held.top >= bar().fetchSemanticsNode().boundsInRoot.top - 1f)
        bar().performTouchInput { up() }
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        assertEquals(rest.width, thumb().width, 1.5f)
        assertEquals(rest.height, thumb().height, 1.5f)
        compose.mainClock.autoAdvance = true
    }

    @Test fun pressInsideTheEnlargedHitboxButOutsideTheDrawnThumbGrabsIt() {
        host()
        compose.revealScrollbar(state)
        val drawn = thumb()
        val barBounds = bar().fetchSemanticsNode().boundsInRoot
        assertTrue("hit strip >= 32dp", barBounds.width >= 32f * density - 1f)
        // Left of the 4dp drawn thumb, still inside the 32dp strip.
        val x = drawn.left - barBounds.left - 8f * density
        bar().performTouchInput { down(Offset(x, drawn.center.y - barBounds.top)); moveBy(Offset(0f, 120f * density)) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertTrue("grabbed", transit.active) }
        bar().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
    }

    @Test fun dragFollowsTheFingerContinuouslyAcrossPressAndRelease() {
        host()
        compose.revealScrollbar(state)
        val barBounds = bar().fetchSemanticsNode().boundsInRoot
        val tops = mutableListOf<Float>()
        val grabY = thumb().center.y - barBounds.top
        bar().performTouchInput { down(Offset(centerX, grabY)) }
        compose.mainClock.autoAdvance = false
        var y = grabY
        repeat(60) {
            y += 4f * density
            bar().performTouchInput { moveTo(Offset(centerX, y)) }
            compose.mainClock.advanceTimeByFrame(); compose.waitForIdle()
            tops += covered()
        }
        bar().performTouchInput { up() }
        for (k in 0 until 20) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle(); tops += covered() }
        compose.mainClock.autoAdvance = true
        val deltas = tops.zipWithNext { a, b -> b - a }
        assertTrue("thumb never jumps while dragging or releasing: ${deltas.max()}", deltas.max() <= 12f * density)
        assertTrue("thumb moved with the finger", tops[59] - tops[0] > 100f * density)
        assertTrue(tops.all { it >= barBounds.top - 1f && it <= barBounds.bottom + 1f })
    }
}

/** #774: fast end-to-end drags of the real scrollbar over 13,500 tracks in 1,500 albums and artists, each with
 * its own large cover. Every hold crosses the whole list twice, reverses in the middle and is released there,
 * where the covers load. Heap and GC per round go to logcat as ScrollbarCovers774 and to the evidence directory. */
class ScrollbarCoverMemoryTest {
    private val compose = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(BrowsePreferenceIsolation()).around(compose)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val artwork = BrowseArtworkScope()
    private val bar get() = compose.onNodeWithTag("browse-scrollbar")
    /** Every distinct bitmap shown at a stop, held weakly: what is left after a collection is what the app retains. */
    private val shown = mutableListOf<WeakReference<Bitmap>>()
    private var decodedBytes = 0L

    @After fun cleanUp() {
        ArtworkCache.invalidate()
        ArtworkColors.publish(emptyMap())
    }

    @Test fun albumListKeepsBoundedMemory() = dragRounds(MainTab.Albums, Presentation.List)
    @Test fun albumGalleryKeepsBoundedMemory() = dragRounds(MainTab.Albums, Presentation.Standard)
    @Test fun artistListKeepsBoundedMemory() = dragRounds(MainTab.Artists, Presentation.List)
    @Test fun artistGalleryKeepsBoundedMemory() = dragRounds(MainTab.Artists, Presentation.Standard)

    private fun dragRounds(tab: MainTab, presentation: Presentation) {
        val library = fixture(context)
        val route = BrowseRoute(tab)
        val items = BrowseQueries.evaluate(library, emptyList(), route).items.associateBy { it.key }
        assertTrue("Fixture: $tab lists ${items.size} collections instead of $COLLECTIONS", items.size == COLLECTIONS)
        BrowsePreferences(context).write(route, BrowseStyle(presentation = presentation, listSize = ListSize.Large), false)
        ArtworkCache.invalidate()
        ArtworkColors.publish(emptyMap())
        artwork.activate(true)
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalBrowseArtwork provides artwork) {
                BrowserScreen(LibraryUiState(library, loading = false), PlaylistState(loading = false), route,
                    {}, {}, {}, { _, _, _ -> }, null, null, true, false)
            }
        } }
        await("the scrollbar of $tab did not appear") {
            compose.onAllNodesWithTag("browse-scrollbar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.autoAdvance = false
        var previousStop = loadCovers(items)
        var lastStop = previousStop
        val lines = mutableListOf<String>()
        fun record(name: String, live: Long, gcs: Long) {
            lines += "$name liveJavaB=$live nativeB=${Debug.getNativeHeapAllocatedSize()} gcDuring=$gcs gcCount=${gcCount()} " +
                "decodedCoverB=$decodedBytes liveCoverB=${liveCoverBytes()}"
        }
        record("start", liveBytes(), 0)
        val live = List(ROUNDS) { round ->
            val gcBefore = gcCount()
            drag(1f, .4f, .6f, 0f, .1f + .04f * round)
            previousStop = loadCovers(items)
            drag(0f, .6f, .4f, 1f, .9f - .04f * round)
            lastStop = loadCovers(items)
            val gcs = gcCount() - gcBefore
            liveBytes().also { record("round${round + 1}", it, gcs) }
        }
        val memoryClass = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass
        // The cache's own budget, plus the cells of this stop and the reusable cells of the stop before it.
        val coverLimit = artworkCacheBytes(memoryClass).toLong() + previousStop + lastStop
        val liveCovers = liveCoverBytes()
        // A single low round is enough to show that the heap came back, so the lower of the last two counts.
        val rise = minOf(live[ROUNDS - 2], live[ROUNDS - 1]) - live.first()
        lines += "riseB=$rise riseLimitB=$RISE_LIMIT liveCoverB=$liveCovers coverLimitB=$coverLimit memoryClass=$memoryClass " +
            "maxB=${Runtime.getRuntime().maxMemory()}"
        val text = "$tab $presentation collections=$COLLECTIONS tracks=${library.tracks.size}\n" + lines.joinToString("\n") + "\n"
        android.util.Log.i("ScrollbarCovers774", text)
        File(nativeEvidenceDirectory("scrollbar-covers-774", context.getExternalFilesDir(null)), "$tab-$presentation.txt").writeText(text)
        // List covers are too small to fill the cache in these rounds; the galleries must overfill it.
        if (presentation != Presentation.List) assertTrue(
            "Fixture: the stops decoded only $decodedBytes B of covers, within the limit of $coverLimit B\n$text", decodedBytes > coverLimit)
        assertTrue("Covers stay in memory after leaving the screen and the cache: $liveCovers B live, limit $coverLimit B\n$text",
            liveCovers <= coverLimit)
        assertTrue("The live Java heap keeps rising with every round: +$rise B since round 1, limit $RISE_LIMIT B\n$text",
            rise <= RISE_LIMIT)
    }

    /** One hold of the thumb through [stops] (thumb fractions), one cold jump per frame, released at the last one. */
    private fun drag(vararg stops: Float) {
        compose.revealScrollbar("browser-list")
        val track = bar.fetchSemanticsNode().boundsInRoot.height
        val thumb = compose.onNodeWithTag("browse-scrollbar-thumb").fetchSemanticsNode().boundsInRoot.height
        var y = compose.thumbGrabY()
        bar.performTouchInput { down(Offset(centerX, y)) }
        for (stop in stops) {
            // One pixel past the ends, so that rounding cannot stop the thumb just short of them.
            val target = thumb / 2 + stop * (track - thumb) + if (stop == 1f) 1f else if (stop == 0f) -1f else 0f
            val step = (target - y) / MOVES
            repeat(MOVES) {
                y += step
                bar.performTouchInput { moveTo(Offset(centerX, y), delayMillis = 8) }
                compose.mainClock.advanceTimeByFrame()
            }
            // A far step takes one frame to request and one to lay out; the finger rests while the last ones land.
            repeat(4) { compose.mainClock.advanceTimeByFrame() }
            val progress = bar.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
            val reached = when (stop) { 0f -> progress <= .001f; 1f -> progress >= .999f; else -> progress in .02f.. .98f }
            assertTrue("Fixture: the held thumb was dragged to $stop but the list is at $progress", reached)
        }
        bar.performTouchInput { up() }
    }

    /** Waits for the covers of a stop, remembers the new ones and returns the bytes of all of them. */
    private fun loadCovers(items: Map<String, BrowserItem>): Long {
        fun covers(): List<Bitmap?> {
            val keys = visible("browse-art-").map { it.config[SemanticsProperties.TestTag].removePrefix("browse-art-") }
            return compose.runOnIdle { keys.map { key ->
                // Which song supplies the cover depends on the stored song order; all of them read the same file.
                items.getValue(key).songs.firstNotNullOfOrNull { artwork.peek(listOf(it.track.uri))?.bitmap }
            } }
        }
        await("the covers at a stop did not load") {
            visible("artwork-loading").isEmpty() && covers().let { it.isNotEmpty() && null !in it }
        }
        // Lets the cover fades finish, which hold the bitmap they replace.
        compose.mainClock.advanceTimeBy(500)
        val stop = covers().filterNotNull()
        val fresh = stop.filter { bitmap -> shown.none { it.get() === bitmap } }
        assertTrue("Fixture: a stop showed no cover that was not shown before", fresh.isNotEmpty())
        shown += fresh.map { WeakReference(it) }
        decodedBytes += fresh.sumOf { it.allocationByteCount.toLong() }
        return stop.sumOf { it.allocationByteCount.toLong() }
    }

    private fun visible(prefix: String): List<SemanticsNode> = compose.onAllNodes(SemanticsMatcher(prefix) {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }, useUnmergedTree = true).fetchSemanticsNodes().filter { !it.boundsInRoot.isEmpty }

    private fun await(problem: String, ready: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 60_000
        while (!ready()) {
            assertTrue("Fixture: $problem within 60 s", SystemClock.uptimeMillis() < deadline)
            compose.mainClock.advanceTimeByFrame()
        }
    }

    private fun liveBytes(): Long {
        repeat(3) { Runtime.getRuntime().gc(); SystemClock.sleep(150) }
        return Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
    }
    private fun liveCoverBytes() = shown.sumOf { it.get()?.allocationByteCount?.toLong() ?: 0L }
    private fun gcCount() = Debug.getRuntimeStat("art.gc.gc-count").toLong()

    companion object {
        private const val COLLECTIONS = 1_500
        private const val SONGS = 9
        private const val ROUNDS = 10
        private const val MOVES = 6
        private const val COVER_EDGE = 1_536
        private const val GRAIN_EDGE = 320
        private const val COVER_PREFIX = "scrollbar-774-"
        /** What a visited collection may leave behind once, however often it is passed: its saved cell state, its
         * cache entry and its colour. Together they stay below 2 KB, and nothing may be kept per drag or per frame. */
        private const val RISE_LIMIT = COLLECTIONS * 2_048L
        private var library: LibrarySnapshot? = null

        private fun coverDirectory(context: Context) = File(context.filesDir, "playlist-covers").also { it.mkdirs() }
        private fun deleteCovers(directory: File) =
            directory.listFiles().orEmpty().filter { it.name.startsWith(COVER_PREFIX) }.forEach { it.delete() }

        /** One artist per album; the songs of an album have their own URIs, which all read that album's cover. */
        private fun fixture(context: Context): LibrarySnapshot = library ?: run {
            val directory = coverDirectory(context)
            deleteCovers(directory)
            val bitmap = Bitmap.createBitmap(COVER_EDGE, COVER_EDGE, Bitmap.Config.ARGB_8888)
            // Grain keeps the encoded file as large as a real cover's; a flat colour would shrink to almost nothing.
            val grain = IntArray(GRAIN_EDGE * GRAIN_EDGE)
            val random = java.util.Random(774)
            val covers = List(COLLECTIONS) { album ->
                bitmap.eraseColor(Color.HSVToColor(floatArrayOf(album * 137f % 360f, .6f, .8f)))
                for (i in grain.indices) grain[i] = random.nextInt() or (0xFF shl 24)
                val inset = (COVER_EDGE - GRAIN_EDGE) / 2
                bitmap.setPixels(grain, 0, GRAIN_EDGE, inset, inset, GRAIN_EDGE, GRAIN_EDGE)
                val file = File(directory, "$COVER_PREFIX$album.jpg")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                assertTrue("Fixture: cover $album has only ${file.length()} B", file.length() >= 64 * 1024)
                Uri.fromFile(file).toString()
            }
            bitmap.recycle()
            LibrarySnapshot(folders = listOf(FolderSelection("fixture", "Fixture")), tracks = List(COLLECTIONS * SONGS) { i ->
                val album = i / SONGS
                val name = album.toString().padStart(4, '0')
                Track("${covers[album]}?song=$i", "Song $i", artist = "Artist $name", album = "Album $name",
                    fileName = "$i.mp3", relativePath = "Album $name/$i.mp3")
            }).also { library = it }
        }

        @JvmStatic @AfterClass fun deleteFixture() {
            library = null
            deleteCovers(coverDirectory(InstrumentationRegistry.getInstrumentation().targetContext))
        }
    }
}
