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
 * What [state] scrolls, with the way past its end. A finger takes it there only if it [pulls], a
 * fling always does, and the skin's [back] returns it. Without one it stays at its end. It is so
 * [tall] in the window, and has so much [free] below its content. See docs/ui_renderer.md.
 */
internal class Past<out S : ScrollableState>(
    val state: S,
    private val back: FloatAnimationSpec?,
    private val density: Float,
    private val tall: () -> Int,
    private val free: () -> Int = { 0 },
    private val pulls: Boolean = true,
) : OverscrollEffect, ScrollableState by state {
    /** How far it is past its end: down at the top, and less than 0 at the bottom. */
    var by by mutableFloatStateOf(0f)
        private set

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
        // The page's own drag, which ended when the bar took the finger: GlassScrollBarTest.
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
 * Scrolls what lies in this while it is [enabled], in a skin with this [motion]. A finger takes it
 * past its end only if it [pulls]. What [yields] stays as far as it was and takes no finger.
 */
@Composable
internal fun Modifier.scrolls(
    scroll: ScrollState,
    motion: Motion,
    enabled: Boolean,
    pulls: Boolean = true,
    yields: Boolean = false,
): Modifier {
    if (yields)
        return clipScrollableContainer(Orientation.Vertical)
            .offset { IntOffset(0, -scroll.value) }
            .wrapContentHeight(Alignment.Top, unbounded = true)
    val density = LocalDensity.current.density
    val back = motion.back
    val past =
        remember(scroll, back, density) {
            Past(scroll, back, density, scroll::viewportSize, pulls = pulls)
        }
    return verticalScroll(scroll, past.effect(), enabled).run { with(past) { shifted() } }
}
