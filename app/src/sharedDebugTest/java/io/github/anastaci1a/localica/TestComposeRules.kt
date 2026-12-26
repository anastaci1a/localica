package io.github.anastaci1a.localica

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import io.github.anastaci1a.localica.ui.FrostedBackdrop
import io.github.anastaci1a.localica.ui.engine.*
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.runComposeUiTest
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler

// Compose 1.10 drains due StandardTestDispatcher work on Main when idling, including
// with a paused frame clock. Its default unconfined dispatcher can resume on a worker.
// Preserve explicit dispatchers, schedulers and other fixture context elements.
private fun queuedEffects(context: CoroutineContext): CoroutineContext =
    if (context[ContinuationInterceptor] != null) context
    else context + StandardTestDispatcher(context[TestCoroutineScheduler])

/** Popups open on a native window receipt and close through a composition handoff; idling sees neither (#933). */
private fun ComposeContentTestRule.awaitPopup(matcher: SemanticsMatcher, count: Int, shown: Boolean = false) =
    waitUntil(5000) { onAllNodes(matcher).fetchSemanticsNodes().size == count && (!shown || onNode(matcher).isDisplayed()) }

internal fun ComposeContentTestRule.onPopupAction(matcher: SemanticsMatcher, shown: Boolean = false): SemanticsNodeInteraction {
    awaitPopup(matcher, 1, shown)
    return onNode(matcher)
}

internal fun ComposeContentTestRule.awaitPopupGone(matcher: SemanticsMatcher) = awaitPopup(matcher, 0)

/** The averaged scene below API 33, and nothing else: shadows are prepared later, on every API (awaitPreparedShadows). */
internal fun ComposeContentTestRule.awaitGlassBackingSnapshot(backing: FrostedBackdrop) {
    fun receipt(phase: String) = android.util.Log.i("GlassBackdropReadiness",
        "$phase api=${android.os.Build.VERSION.SDK_INT} required=${android.os.Build.VERSION.SDK_INT < 33} recorded=${backing.recorded} snapshotReady=${backing.snapshot != null} request=${backing.readbackRequest} published=${backing.snapshotReadbackRequest}")
    receipt("before")
    try { if (android.os.Build.VERSION.SDK_INT < 33) waitUntil(10000) { backing.snapshot != null } }
    finally { receipt("after") }
}


/** The running test's virtual time, for Engine owners in fixture hosts (PlayerSurfaceHarness); real-app owner tests pass it
 * to their own UiClock. The theme clock would stamp an idle intent at its last presented frame instead. */
internal object FixtureTime {
    @Volatile var nanos: (() -> Long)? = null
    /** Stage2's harness clock, shared with the fixture root so every owner stamps idle intents in the same virtual time. */
    @Composable fun WithClock(content: @Composable () -> Unit) {
        val clock = remember { nanos?.let { now -> UiClock(object : FrameSource {
            override suspend fun awaitFrame() = withFrameNanos { it }
            override suspend fun <R> awaitFrame(onFrame: (Long) -> R) = withFrameNanos(onFrame)
        }, now) } }
        if (clock == null) { content(); return }
        LaunchedEffect(clock) { clock.run() }
        CompositionLocalProvider(LocalClockOwner provides clock, LocalUiClock provides clock, content = content)
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun localicaComposeRule(
    effectContext: CoroutineContext = EmptyCoroutineContext
): ComposeContentTestRule = EngineRecordRule(createComposeRule(effectContext = queuedEffects(effectContext))
    .also { rule -> FixtureTime.nanos = { rule.mainClock.currentTime * 1_000_000 } })

/** Fixtures outside LocalicaScreen receive its root record and Stage2's shared virtual-time clock. */
private class EngineRecordRule(private val rule: ComposeContentTestRule) : ComposeContentTestRule by rule {
    override fun setContent(composable: @Composable () -> Unit) = rule.setContent { FixtureTime.WithClock { EngineRecord(content = composable) } }
}

internal inline fun <reified A : ComponentActivity> localicaAndroidComposeRule(
    effectContext: CoroutineContext = EmptyCoroutineContext
): EngineAndroidComposeRule<A> =
    localicaAndroidComposeRule(A::class.java, effectContext)

@OptIn(ExperimentalTestApi::class)
internal fun <A : ComponentActivity> localicaAndroidComposeRule(
    activityClass: Class<A>,
    effectContext: CoroutineContext = EmptyCoroutineContext
): EngineAndroidComposeRule<A> =
    EngineAndroidComposeRule(createAndroidComposeRule(activityClass, effectContext = queuedEffects(effectContext))
        .also { rule -> FixtureTime.nanos = { rule.mainClock.currentTime * 1_000_000 } })

/** Keep the Android rule's activity API while sharing the existing root-record and FixtureTime content wrapper. */
class EngineAndroidComposeRule<A : ComponentActivity> internal constructor(
    private val rule: AndroidComposeTestRule<ActivityScenarioRule<A>, A>
) : ComposeContentTestRule by EngineRecordRule(rule) {
    val activity: A get() = rule.activity
    val activityRule: ActivityScenarioRule<A> get() = rule.activityRule
}

@OptIn(ExperimentalTestApi::class)
internal fun localicaRunComposeUiTest(
    effectContext: CoroutineContext = EmptyCoroutineContext,
    block: ComposeUiTest.() -> Unit
) = runComposeUiTest(effectContext = queuedEffects(effectContext)) { FixtureTime.nanos = { mainClock.currentTime * 1_000_000 }; block() }

/** Production-root regressions keep queued effects without installing EngineRecord or a fixture clock. */
@OptIn(ExperimentalTestApi::class)
internal fun applicationRootComposeRule(): ComposeContentTestRule =
    createComposeRule(effectContext = queuedEffects(EmptyCoroutineContext))

internal inline fun <reified A : ComponentActivity> applicationRootAndroidComposeRule():
    AndroidComposeTestRule<ActivityScenarioRule<A>, A> = applicationRootAndroidComposeRule(A::class.java)

@OptIn(ExperimentalTestApi::class)
internal fun <A : ComponentActivity> applicationRootAndroidComposeRule(activityClass: Class<A>):
    AndroidComposeTestRule<ActivityScenarioRule<A>, A> =
    createAndroidComposeRule(activityClass, effectContext = queuedEffects(EmptyCoroutineContext))
