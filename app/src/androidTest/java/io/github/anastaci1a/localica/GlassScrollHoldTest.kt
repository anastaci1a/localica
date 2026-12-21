package io.github.anastaci1a.localica

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.navigation.GlassAppearance
import io.github.anastaci1a.localica.ui.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Shared page recordings keep following scroll on every supported Android version. */
class GlassScrollHoldTest {
    @get:Rule val compose = createComposeRule()

    private class Fixture(val scene: BrowseBackdropScene)

    private fun mount(): Fixture {
        var scene: BrowseBackdropScene? = null
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalGlassAppearance provides GlassAppearance()) {
                val scroll = rememberScrollState()
                val source = rememberFrostedBackdrop(Unit, dark = true, retainRaster = false)
                val page = rememberBrowseBackdropScene(source, null, Unit)
                val viewport = rememberBrowseBackdropLayer(page, masked = true)
                SideEffect { scene = page }
                Box(Modifier.size(320.dp, 360.dp)) {
                    Column(Modifier.fillMaxSize().recordBrowseBackdropLayer(page, viewport).background(Color.Black)
                        .clipToBounds().testTag("scroll").verticalScroll(scroll)) {
                        repeat(80) { Text("Row $it", color = Color.White, modifier = Modifier.height(36.dp)) }
                    }
                    BrowseBackdropRecording(page, null)
                }
            }
        } }
        compose.waitUntil(10_000) { scene?.let { it.source.recorded && it.layers.all { l -> l.source.recorded } } == true }
        return Fixture(requireNotNull(scene))
    }

    private fun recordings(f: Fixture) = compose.runOnUiThread { f.scene.source.recordings }

    private fun scrollFrames(f: Fixture, body: (Int) -> Unit) {
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag("scroll").performTouchInput { down(Offset(width / 2f, height * .9f)) }
            repeat(6) {
                compose.onNodeWithTag("scroll").performTouchInput { moveBy(Offset(0f, -40f)) }
                compose.mainClock.advanceTimeByFrame()
            }
            // Measure after drag recognition.
            val begun = recordings(f)
            repeat(10) {
                compose.onNodeWithTag("scroll").performTouchInput { moveBy(Offset(0f, -30f)) }
                compose.mainClock.advanceTimeByFrame()
                body(begun)
            }
            compose.onNodeWithTag("scroll").performTouchInput { up() }
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun liveGlassKeepsRecordingEveryScrollFrame() {
        val f = mount()
        var last = recordings(f)
        var advanced = 0
        scrollFrames(f) { _ ->
            val now = recordings(f)
            if (now > last) advanced++
            last = now
        }
        assertTrue("Live glass re-records while the page moves ($advanced frames)", advanced >= 5)
    }

    @Test @androidx.test.filters.SdkSuppress(maxSdkVersion = 32)
    fun settleOfARegisteredScrollableRefreshesTheSourceOnceAfterTheDelay() {
        assumeTrue("CPU thumbnail scheduling is the pre-33 adapter", Build.VERSION.SDK_INT < 33)
        lateinit var source: FrostedBackdrop
        lateinit var material: FrostedBackdrop
        lateinit var barred: FrostedBackdrop
        lateinit var scope: CoroutineScope
        val list = LazyListState()
        var listShown by mutableStateOf(false)
        compose.setContent { LocalicaTheme {
            source = rememberFrostedBackdrop(Unit)
            material = rememberFrostedBackdrop(1)
            barred = rememberFrostedBackdrop(2)
            BackdropLease(source); BackdropLease(material); BackdropLease(barred)
            val barrier = remember { BackdropReadback({ BackdropReadbackScene(null, emptyMap()) }) { _, _ -> {} } }
            SideEffect { material.materialOnly = true; barred.readbackBarrier = barrier }
            scope = rememberCoroutineScope()
            Box(Modifier.size(96.dp).recordFrostedBackdrop(source)) {
                if (listShown) LazyColumn(Modifier.size(96.dp).modalScroll(list), list) {
                    items(40) { index -> Canvas(Modifier.size(96.dp, 24.dp)) { drawRect(if (index % 2 == 0) Color.Red else Color.Blue) } }
                }
            }
            Canvas(Modifier.size(96.dp).recordFrostedBackdrop(material)) { drawRect(Color.Blue) }
            Canvas(Modifier.size(96.dp).recordFrostedBackdrop(barred)) { drawRect(Color.Green) }
        } }
        compose.mainClock.autoAdvance = false
        fun frames(count: Int) = repeat(count) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        fun published() = compose.waitUntil(5000) { compose.waitForIdle(); source.snapshotReadbackRequest == source.readbackRequest }
        // Every loop start is followed by one refresh after the delay; the baseline is taken after it.
        compose.waitUntil(5000) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle(); source.revision > 0 }
        frames(12)
        compose.runOnUiThread {
            assertTrue("The materialOnly and barrier loops run", material.readbackRequest > 0 && barred.readbackRequest > 0)
            assertEquals("A materialOnly scene is never refreshed on rest", 0, material.revision)
            assertEquals("A barrier scene is never refreshed on rest", 0, barred.revision)
            listShown = true
        }
        // The list registers after the source's watch started.
        frames(12)
        published()
        val revision = compose.runOnUiThread { source.revision }
        val release = CompletableDeferred<Unit>()
        compose.runOnUiThread { scope.launch(start = CoroutineStart.UNDISPATCHED) { list.scroll { scrollBy(10f); release.await() } } }
        frames(20)
        compose.runOnUiThread {
            assertTrue("The registered list is scrolling", list.isScrollInProgress && list.firstVisibleItemScrollOffset > 0)
            assertEquals("No refresh while the window scrolls", revision, source.revision)
            release.complete(Unit)
        }
        compose.waitUntil(5000) { compose.waitForIdle(); !list.isScrollInProgress }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(149, ignoreFrameDuration = true)
        published()
        val requests = compose.runOnUiThread { source.readbackRequest }
        compose.runOnUiThread { assertEquals("No refresh before 150 ms of rest", revision, source.revision) }
        compose.mainClock.advanceTimeBy(1, ignoreFrameDuration = true)
        compose.waitForIdle()
        compose.runOnUiThread { assertEquals("One refresh once the window has rested 150 ms", revision + 1, source.revision) }
        compose.waitUntil(5000) { compose.waitForIdle(); source.readbackRequest > requests && source.snapshotReadbackRequest == source.readbackRequest }
        compose.runOnUiThread { assertEquals("The refresh reads back once", requests + 1, source.readbackRequest) }
        frames(12)
        compose.runOnUiThread {
            assertEquals("No further refresh at rest", revision + 1, source.revision)
            assertEquals("No further readback at rest", requests + 1, source.readbackRequest)
            assertEquals("The materialOnly scene stays unrefreshed", 0, material.revision)
            assertEquals("The barrier scene stays unrefreshed", 0, barred.revision)
        }
    }
}
