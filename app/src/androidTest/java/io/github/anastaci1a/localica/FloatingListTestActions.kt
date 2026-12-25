package io.github.anastaci1a.localica

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue

/** Scroll into the interactive viewport, not just the area drawn behind floating controls. */
internal fun ComposeContentTestRule.scrollToUncoveredItem(target: SemanticsMatcher) {
    // Query work runs outside Compose's idle clock. Wait for its first layout.
    waitUntil(5000) { onAllNodesWithTag("browser-list").fetchSemanticsNodes().isNotEmpty() }
    val list = onNodeWithTag("browser-list")
    list.performScrollToNode(target)
    val coveredTop = onAllNodes(hasTestTag("tab-pill") or hasTestTag("player-surface") or hasTestTag("floating-return-control"))
        .fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.width > 0f && it.height > 0f }.minOfOrNull { it.top }
        ?: list.fetchSemanticsNode().boundsInRoot.bottom
    val bottom = onNode(target).fetchSemanticsNode().boundsInRoot.bottom
    val amount = bottom - coveredTop + 16f
    if (amount > 0f) list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, amount) }
    val topOverlay = onAllNodes(hasTestTag("library-filters") or hasTestTag("list-search-pill"))
        .fetchSemanticsNodes().maxOfOrNull { it.boundsInRoot.bottom }
    if (topOverlay != null) {
        val correction = onNode(target).fetchSemanticsNode().boundsInRoot.top - topOverlay - 16f
        if (correction < 0f) list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, correction) }
    }
    waitForIdle()
}

/** Browse queries wait here while [held], so a test runs each one at the step it means to observe. */
internal class HeldQueries(@Volatile var held: Boolean = true) : CoroutineDispatcher() {
    val tasks = LinkedBlockingQueue<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) {
        if (held) tasks.add(block) else Dispatchers.Default.dispatch(context, block)
    }
    fun next(): Runnable = requireNotNull(tasks.poll(5, TimeUnit.SECONDS)) { "Expected a held browse query" }
    fun drain() { while (true) (tasks.poll() ?: return).run() }
    fun release() {
        held = false
        drain()
    }
}

/** A real system tap at a screen position: down, then up; a failed tap is cancelled, never left held. */
internal fun nativeTap(point: Offset, message: String) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val downTime = SystemClock.uptimeMillis()
    var held = false
    fun send(action: Int) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, point.x, point.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try { assertTrue("$message action=$action", automation.injectInputEvent(event, true)) }
        finally { event.recycle() }
    }
    try {
        send(MotionEvent.ACTION_DOWN); held = true
        send(MotionEvent.ACTION_UP); held = false
    } finally { if (held) send(MotionEvent.ACTION_CANCEL) }
}

/** Waits for the next native traversal of a focused window without moving the Compose clock. */
internal fun ComposeContentTestRule.awaitNativeDraw(view: View, message: String) {
    val drawn = CountDownLatch(1)
    val listener = ViewTreeObserver.OnDrawListener { drawn.countDown() }
    val observer = runOnUiThread {
        assertTrue(view.isAttachedToWindow && view.hasWindowFocus())
        view.viewTreeObserver.also { it.addOnDrawListener(listener); view.invalidate() }
    }
    try { assertTrue(message, drawn.await(5, TimeUnit.SECONDS)) }
    finally { runOnUiThread { if (observer.isAlive) observer.removeOnDrawListener(listener) } }
}
