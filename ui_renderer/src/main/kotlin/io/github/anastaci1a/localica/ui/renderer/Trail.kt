package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchScope
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchStrategy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyLayoutScrollScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.node.Ref
import androidx.compose.ui.unit.Dp
import io.github.anastaci1a.localica.ui.skin.Motion
import kotlin.math.abs
import kotlinx.coroutines.flow.first

/** No more of its speed takes a page past its end, in dp a second. */
private const val FAST = 3000f

/**
 * The lines to build before the line [top] is the first in view: as many as are [seen] now, without
 * those, and none after the line [end], the last of the page.
 */
internal fun ahead(top: Int, end: Int, seen: IntRange): List<Int> {
    val more = seen.last - seen.first
    val first = top.coerceIn(0, maxOf(end - more, 0))
    return (first..first + more) - seen
}

/** [ahead] for the element [index]. It takes all lines to have as many columns as those in view. */
private fun LazyGridLayoutInfo.ahead(index: Int): List<Int> {
    val last = visibleItemsInfo.last()
    val columns = visibleItemsInfo.maxOf { it.column } + 1
    fun line(of: Int) = last.row + (of - last.index + last.column).floorDiv(columns)
    return ahead(line(index), line(totalItemsCount - 1), visibleItemsInfo.first().row..last.row)
}

/** The share of the elements that is in view. */
private fun LazyGridLayoutInfo.share(): Float =
    hidden().let { (above, below) -> 1 - (above + below) / totalItemsCount }

/**
 * Goes [step] pixels on by [jump], as if all elements were as high as those in view. Says whether
 * the page ends there.
 */
private fun LazyGridLayoutInfo.leap(step: Float, jump: (Int, Int) -> Unit): Boolean {
    val (above, below) = hidden()
    val seen = (totalItemsCount - above - below) / (viewportEndOffset - afterContentPadding)
    val goal = place(above, below) + step * seen / (above + below)
    aim(goal, step)?.let { (index, offset) -> jump(index, offset) }
    return goal !in 0f..1f
}

/** The room above and below a thumb that has [grown] so far, at most 1, from [rest] to [held]. */
internal fun beside(rest: Dp, held: Dp, grown: Float): Dp = (held - rest) / 2 * (1 - grown)

/** Where a finger can take a [thumb]: up to [reach] above and below it, in the bar's [room]. */
internal fun area(thumb: Rect, room: Rect, reach: Float): Rect =
    thumb.inflate(reach).intersect(room)

/**
 * Lets a page come after its thumb. The page goes to the finger's place when the lines there are
 * built, which Compose does in the time that frames leave. See docs/ui_renderer.md.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class Trail(private val own: LazyGridPrefetchStrategy = LazyGridPrefetchStrategy()) :
    LazyGridPrefetchStrategy by own, NestedScrollConnection {
    /** Tells what the page lies in how it flies on, as Compose does after a finger on the page. */
    val flight = NestedScrollDispatcher()

    // Compose gives it to its callbacks alone.
    private lateinit var builder: LazyGridPrefetchScope

    /** Whether the page goes on so fast that no line in view stays. */
    var passes by mutableStateOf(false)
        private set

    /** Whether a finger has the thumb. */
    var held by mutableStateOf(false)

    /** Where the thumb was last placed, and how many pixels it can go. */
    val thumb = Ref<LayoutCoordinates>()

    var way = 0

    /** The room of the bar, and how many pixels above and below the thumb a finger can take it. */
    lateinit var room: LayoutCoordinates

    var reach = 0f

    /** Whether [at] lies in the [area] of a thumb that is seen. */
    fun covers(at: Offset): Boolean =
        thumb.value
            ?.takeIf { it.isAttached }
            ?.let { at in area(it.boundsInParent(), room.boundsInParent(), reach) } == true

    /** Where the finger is. Not kept between 0 and 1: past an end the page waits for it. */
    private var finger by mutableFloatStateOf(0f)

    /** The last of these places that the page went to. */
    private var page by mutableFloatStateOf(0f)

    /** How far the thumb is ahead of the page. */
    val lead: Float
        get() = finger.coerceIn(0f, 1f) - page.coerceIn(0f, 1f)

    /** A finger takes the thumb where it is, with the page at [place] and perhaps still behind. */
    fun hold(place: Float) {
        held = true
        finger = place + lead
        page = place
    }

    /** The finger has gone [step] pixels on. The thumb of a page that fits cannot go. */
    fun pull(step: Float) {
        if (way > 0) finger += step / way
    }

    override fun LazyGridPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyGridLayoutInfo) {
        builder = this
        with(own) { onVisibleItemsUpdated(layoutInfo) }
    }

    /**
     * Lets a page fly on, and [past] its end, when the finger leaves a held thumb at [speed], in
     * pixels a second. A page that is behind takes the finger's place first. It does so by [aim],
     * as under a drag, so it never goes against the finger, and the thumb stays where it is.
     */
    suspend fun fly(past: Past<LazyGridState>, motion: Motion, speed: Float, density: Float) {
        if (!held) return
        val list = past.state
        var left = 0f
        list.scroll {
            val jumps = LazyLayoutScrollScope(list, this)
            if (page != finger) {
                list.layoutInfo.aim(finger, finger - page)?.let { (index, offset) ->
                    jumps.snapToItem(index, offset)
                }
                page = finger
            }
            val lift = motion.lift(speed / density)
            if (lift == 0f) return@scroll
            var gone = 0f
            try {
                AnimationState(0f, lift / list.layoutInfo.share()).animateDecay(motion.flight) {
                    val step = value * density - gone
                    gone = value * density
                    passes = abs(step) > list.layoutInfo.viewportSize.height
                    // Compose lays out all that it scrolls past, but nothing that it jumps over.
                    val ends =
                        if (passes) list.layoutInfo.leap(step, jumps::snapToItem)
                        else scrollBy(step) != step
                    flight.dispatchPostScroll(
                        Offset(0f, -step),
                        Offset.Zero,
                        NestedScrollSource.SideEffect,
                    )
                    if (ends) {
                        left = velocity.coerceIn(-FAST, FAST) * density
                        cancelAnimation()
                    }
                }
            } finally {
                passes = false
            }
        }
        if (left != 0f) past.comesBack(-left)
    }

    /** Takes [list] to the places of the finger, always to the newest. */
    suspend fun follow(list: LazyGridState) {
        // Both, or a drag to the place of the last one would not be seen.
        snapshotFlow { finger to page }
            .collect { (to, at) -> if (to != at) go(list, to) else passes = false }
    }

    private suspend fun go(list: LazyGridState, to: Float) {
        val info = list.layoutInfo
        fun goal() = list.layoutInfo.aim(to, to - page)
        var left by mutableIntStateOf(0)
        val lines =
            goal()
                // The page also shows lines above its top, in the room of the header.
                ?.let { (index, _) ->
                    info.ahead(
                        index + info.visibleItemsInfo.first().index - list.firstVisibleItemIndex
                    )
                }
                ?.also {
                    passes = it.size > info.visibleItemsInfo.run { last().row - first().row }
                }
                .orEmpty()
                .map { builder.scheduleLinePrefetch(it) { left-- } }
                .filter { it.isNotEmpty() }
        left += lines.size
        // A line that is gone is never built, but then the page is laid out anew.
        snapshotFlow { left == 0 || list.layoutInfo !== info || list.isScrollInProgress }
            .first { it }
        // Something else moves the page now, as Back, or the lift has taken it there.
        if (list.isScrollInProgress || page == finger) page = finger
        else {
            val goal = goal()
            page = to
            goal?.let { (index, offset) -> list.scrollToItem(index, offset) }
        }
        // Lets go of the lines that did not come into view.
        lines.flatten().forEach { it.cancel() }
    }
}
