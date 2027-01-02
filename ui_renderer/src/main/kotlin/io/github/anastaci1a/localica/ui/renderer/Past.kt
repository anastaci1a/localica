package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clipScrollableContainer
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import io.github.anastaci1a.localica.ui.skin.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job

/**
 * How many elements of a page lie above [edge], when it shows those from [first] on at [spans]. One
 * that the edge cuts counts by its share, so the number never jumps, whatever the heights are.
 */
internal fun above(edge: Int, first: Int, spans: List<IntRange>): Float =
    spans.fold(first.toFloat()) { sum, span ->
        val share = (edge - span.first) / maxOf(span.last - span.first, 1).toFloat()
        sum + share.coerceIn(0f, 1f)
    }

/** Elements that are out of view above the window, and below it. */
internal fun LazyGridLayoutInfo.hidden(): Pair<Float, Float> {
    val spans = visibleItemsInfo.map { it.offset.y..it.offset.y + it.size.height }
    val first = visibleItemsInfo.firstOrNull()?.index ?: 0
    // The page ends where the room below it begins, not at the edge of the window.
    val end = viewportEndOffset - afterContentPadding
    return above(0, first, spans) to totalItemsCount - above(end, first, spans)
}

/** How high the elements in view are between the bars, on average. */
internal fun LazyGridLayoutInfo.each(): Float {
    val (above, below) = hidden()
    return (viewportEndOffset - afterContentPadding) / (totalItemsCount - above - below)
}

/**
 * The share of a page that is in view in all its height, the [view], with so many pixels [hidden].
 * The room under the bars counts in both, as in iOS.
 */
internal fun share(view: Int, hidden: Float): Float = view / (view + hidden)

/**
 * What [state] scrolls, with the way past its end. A finger takes it there only if it [pulls], a
 * fling always does, and the skin's [back] returns it. Without one it stays at its end. It is so
 * [tall] in the window, and has so much [free] below its content. Above and below the window so
 * many elements are [hidden], [each] so high, or so many pixels. See docs/ui_renderer.md.
 */
internal class Past<out S : ScrollableState>(
    val state: S,
    private val back: FloatAnimationSpec?,
    private val density: Float,
    private val tall: () -> Int,
    val hidden: () -> Pair<Float, Float>,
    private val each: () -> Float = { 1f },
    private val free: () -> Int = { 0 },
    private val pulls: Boolean = true,
) : OverscrollEffect, ScrollableState by state {
    /** How far it is past its end: down at the top, and less than 0 at the bottom. */
    var by by mutableFloatStateOf(0f)
        private set

    /** The [share] of it that is in view. */
    fun share(): Float = hidden().let { (above, below) -> share(tall(), (above + below) * each()) }

    val moves = back != null
    private var returns: Job? = null
    private val tells = NestedScrollDispatcher()

    override val canScrollBackward
        get() = state.canScrollBackward || by < 0

    override val canScrollForward
        get() = state.canScrollForward || by > 0 && by > free()

    // Derived, or each step would compose the scroll bar again.
    override val isInProgress by derivedStateOf { by != 0f }

    override val isScrollInProgress
        get() = state.isScrollInProgress || isInProgress

    override val node =
        object : DelegatingNode() {
            init {
                delegate(nestedScrollModifierNode(object : NestedScrollConnection {}, tells))
                delegate(
                    SuspendingPointerInputModifierNode {
                        awaitEachGesture {
                            // Compose takes a finger that rests on what moves, but tells nobody.
                            val down = awaitFirstDown(false, PointerEventPass.Initial)
                            // A mouse never drags a list.
                            if (down.type != PointerType.Mouse) returns?.cancel()
                        }
                    }
                )
            }
        }

    /** What lies around it hears of this way as of any other. */
    private fun go(to: Float, source: NestedScrollSource) {
        val step = to - by
        if (step == 0f) return
        by = to
        tells.dispatchPostScroll(Offset(0f, step), Offset.Zero, source)
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source != NestedScrollSource.UserInput || !pulls && by == 0f)
            return performScroll(delta)
        val gives = tall().toFloat()
        val way = led(by, gives)
        val on = way + delta.y
        // It comes back to its end before it scrolls.
        val held = if (on * way > 0) on else 0f
        val left = on - held
        go(followed(held + left - performScroll(Offset(0f, left)).y, gives), source)
        return delta
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        val on = if (by == 0f) velocity.y else comesBack(velocity.y)
        comesBack(on - performFling(Velocity(0f, on)).y)
    }

    /** Returns to the end from this [speed], and says what is left of that if it goes through. */
    suspend fun comesBack(speed: Float): Float = coroutineScope {
        // The page's own drag, which ended when the bar took the finger:
        // aFlightIntoTheEndBouncesAsInIosRestsExactlyThereAndIsHeldByATouch.
        returns?.cancel()
        returns = coroutineContext.job
        val from = by
        var left = 0f
        AnimationState(from / density, speed / density).animateTo(
            0f,
            back ?: return@coroutineScope 0f,
        ) {
            val through = value * from < 0
            if (through) {
                left = velocity * density
                cancelAnimation()
            }
            go(if (through) 0f else value * density, NestedScrollSource.SideEffect)
        }
        left
    }

    /** What a list or a scroll does at its end: this, or what the phone does. */
    @Composable fun effect(): OverscrollEffect? = if (moves) this else rememberOverscrollEffect()

    /** A place in the layout, so that all that lies in it is there for a finger and a reader. */
    fun Modifier.shifted() = layout { content, constraints ->
        val box = content.measure(constraints)
        layout(box.width, box.height) { box.place(0, by.roundToInt()) }
    }
}

/** What this list scrolls in a skin with this [motion]. */
@Composable
internal fun LazyGridState.past(motion: Motion): Past<LazyGridState> {
    val density = LocalDensity.current.density
    val back = motion.back
    return remember(this, back, density) {
        Past(
            this,
            back,
            density,
            tall = { layoutInfo.viewportSize.height },
            hidden = { layoutInfo.hidden() },
            each = { layoutInfo.each() },
            free = {
                layoutInfo.run {
                    val end = visibleItemsInfo.maxOfOrNull { it.offset.y + it.size.height } ?: 0
                    viewportEndOffset - afterContentPadding - end
                }
            },
        )
    }
}

/**
 * What this scrolls in a skin with this [motion]. A finger takes it past its end only if it
 * [pulls].
 */
@Composable
internal fun ScrollState.past(motion: Motion, pulls: Boolean = true): Past<ScrollState> {
    val density = LocalDensity.current.density
    val back = motion.back
    return remember(this, back, density) {
        Past(
            this,
            back,
            density,
            tall = { viewportSize },
            hidden = { value.toFloat() to (maxValue - value).toFloat() },
            pulls = pulls,
        )
    }
}

/**
 * Scrolls what lies in this as [past] says while it is [enabled]. What [yields] stays as far as it
 * was and takes no finger.
 */
@Composable
internal fun Modifier.scrolls(
    past: Past<ScrollState>,
    enabled: Boolean,
    yields: Boolean = false,
): Modifier =
    if (yields)
        clipScrollableContainer(Orientation.Vertical)
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .offset { IntOffset(0, past.by.roundToInt() - past.state.value) }
    else verticalScroll(past.state, past.effect(), enabled).run { with(past) { shifted() } }
