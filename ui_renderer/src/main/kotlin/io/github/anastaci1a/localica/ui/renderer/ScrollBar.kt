package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.toSize
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.spec.Id
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.withSign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where the thumb is on its way, from 0 to 1. It is at an end exactly when the page is. */
internal fun place(above: Float, below: Float): Float =
    if (above == 0f) 0f else above / (above + below)

/** How long the thumb of a page is in a [room] with this [share] in view: [least] or longer. */
internal fun length(share: Float, room: Int, least: Int): Int =
    // Not roundToInt, which throws when all elements of a page have gone and it has no share.
    maxOf(least, Math.round(room * share))

/**
 * How many elements the page has to go so that its thumb gets to [place] after a [step] of the
 * finger, or null if that is against the finger, as when elements came or heights differ.
 */
internal fun way(place: Float, step: Float, above: Float, below: Float): Float? =
    (place * (above + below) - above).takeIf { it * step >= 0 }

/**
 * The element at the top when the thumb is at [place] after a [step] of the finger, and how far the
 * page is into it, or null if that is against the finger. It goes by whole lines and a part of one,
 * so the cost does not grow with the way.
 */
internal fun LazyGridLayoutInfo.aim(place: Float, step: Float): Pair<Int, Int>? {
    val (above, below) = hidden()
    // Not one above the top of the page: Compose goes on from there, and may lay it out again.
    val first = visibleItemsInfo.first { it.offset.y + it.size.height > 0 }
    val line = visibleItemsInfo.count { it.row == first.row }
    val gone = first.offset.y / first.size.height.toFloat()
    val lines = (way(place, step, above, below) ?: return null) / line - gone
    return when {
        place <= 0f -> 0 to 0
        // Far into the last element, which may be taller than the window:
        // theScrollThumbTakesThePageToBothEndsAndLeavesTheTapToTheRow.
        place >= 1f -> totalItemsCount - 1 to Int.MAX_VALUE / 2
        else -> {
            val part = lines.mod(1f)
            val index = maxOf(first.index + (lines - part).roundToInt() * line, 0)
            val goal = visibleItemsInfo.find { it.index >= index } ?: first
            val into = (part * goal.size.height).roundToInt()
            // Lines differ in height, and a finger that goes up never takes the page down.
            index to if (step < 0) minOf(into, -goal.offset.y) else into
        }
    }
}

/**
 * Whether the bar has the finger that came [down] before it goes along the bar, or null if it never
 * gets it.
 */
private suspend fun AwaitPointerEventScope.takes(
    down: PointerInputChange,
    list: LazyGridState,
    motion: Motion,
    live: Map<Id, Float>,
): Boolean? {
    // A page that moves takes the press itself, and nothing in it can use it.
    val time = motion.hold ?: return !down.isConsumed || list.isScrollInProgress
    val moved =
        withTimeoutOrNull(time.inWholeMilliseconds) {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.first { it.id == down.id }
                val way = (change.position - down.position).getDistance()
            } while (change.pressed && way < viewConfiguration.touchSlop)
        }
    return if (moved == null && live.isEmpty()) true else null
}

/**
 * Takes a finger that lands in the [area] of the thumb of [trail]. A press that something below can
 * use stays there until the finger goes along the bar, or has rested as long as the [motion] says,
 * and for good once a control is [live]. See docs/ui_renderer.md.
 */
private suspend fun PointerInputScope.grip(
    trail: Trail,
    past: Past<LazyGridState>,
    motion: Motion,
    live: Map<Id, Float>,
    flights: CoroutineScope,
) = awaitEachGesture {
    // After what lies below, so a press that it can use is taken by now.
    val down = awaitFirstDown(requireUnconsumed = false)
    if (!trail.covers(down.position)) return@awaitEachGesture
    fun hold() {
        val (above, below) = past.hidden()
        trail.hold(place(above, below))
    }
    if (takes(down, past.state, motion, live) ?: return@awaitEachGesture) hold()
    val slop = viewConfiguration.touchSlop
    val start = down.uptimeMillis to down.position.y
    var moves = listOf(start, start, start)
    try {
        do {
            // Before what lies below, so a drag along the bar never gets there.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.find { it.id == down.id } ?: down
            val (x, y) = change.position - down.position
            moves = moves.with(change)
            if (trail.held) trail.pull(change.positionChange().y)
            // At the slop itself too, or the page would start there first.
            else if (maxOf(abs(x), abs(y)) >= slop) {
                if (abs(x) > abs(y) || live.isNotEmpty()) break
                hold()
                trail.pull(y - slop.withSign(y))
            }
            // Those of every finger, or the page would jump to one that stays.
            if (trail.held) event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
        // Undispatched, or the next touch could come before it and go to a row.
        flights.launch(start = CoroutineStart.UNDISPATCHED) {
            val speed = leaves(moves, currentEvent.changes.first().uptimeMillis)
            trail.fly(past, motion, speed, density)
        }
    } finally {
        trail.held = false
    }
}

/** Lets a finger on what scrolls take the thumb of its [trail]. */
@Composable
internal fun Modifier.grips(past: Past<LazyGridState>, trail: Trail, stage: Stage): Modifier {
    val motion = stage.skin.motion
    LaunchedEffect(trail) { trail.follow(past.state) }
    return onPlaced { trail.list = it }
        .pointerInput(trail, motion) {
            coroutineScope { grip(trail, past, motion, stage.live, this) }
        }
}

/**
 * Shows [page] with a scroll bar in front of it, at its end side. It is there while the page moves
 * or a finger is on it, and the skin's time longer. The modifier is for what scrolls in [page], and
 * hears the fingers there. The bar is as high as it is measured. See docs/ui_renderer.md.
 */
@Composable
internal fun ScrollBar(
    past: Past<*>,
    trail: Trail,
    stage: Stage,
    page: @Composable (Modifier) -> Unit,
) {
    val motion = stage.skin.motion
    var visible by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val comes by animateFloatAsState(if (visible) 1f else 0f, motion.bar(visible) ?: snap())
    val tall = past.state.run { canScrollForward || canScrollBackward }
    // The finger first, or each arrival of the page under it would compose the bar again.
    val active = tall && (touched && comes > 0f || past.isScrollInProgress)
    // The animation is a frame late even when it takes no time.
    val shown = if (active && motion.bar<Float>(on = true) == null) 1f else comes
    LaunchedEffect(active) {
        if (!active) delay(motion.stay)
        visible = active
    }
    val watch =
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    touched = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                }
            }
        }
    page(watch)
    Box(contentAlignment = Alignment.TopEnd) {
        // A thumb that cannot be seen is not there, so it takes no finger either.
        if (shown > 0f) {
            ScrollThumb(past, trail, stage, Modifier.graphicsLayer { alpha = shown })
        }
    }
}

/**
 * Measures the scroll bar [thumb] of what opened in this [shape] and [size], and says how to place
 * it: clear of what lies [above] and [below] it and of its round corners, as in iOS.
 */
internal fun MeasureScope.bar(
    thumb: Measurable,
    shape: Shape,
    size: IntSize,
    above: Int = 0,
    below: Int = 0,
): Placeable.PlacementScope.() -> Unit {
    fun CornerBasedShape.ends() =
        listOf(topEnd, bottomEnd).map { it.toPx(size.toSize(), this@bar).roundToInt() }
    val (high, low) = (shape as? CornerBasedShape)?.ends() ?: listOf(0, 0)
    val top = maxOf(above, high)
    val room =
        Constraints.fixed(size.width, size.height).offset(vertical = -top - maxOf(below, low))
    val bar = thumb.measure(room)
    return { bar.placeRelative(0, top) }
}

/** The thumb. It lies in the outer edge of the box that a finger can take it by. */
@Composable
private fun ScrollThumb(
    past: Past<*>,
    trail: Trail,
    stage: Stage,
    modifier: Modifier,
) {
    val spacing = stage.skin.spacing
    val motion = stage.skin.motion
    val grown by animateFloatAsState(if (trail.held) 1f else 0f, motion.grip(trail.held))
    val bar = spacing.bar
    Box(
        modifier
            .onPlaced { trail.room = it }
            .padding(vertical = bar ?: spacing.gap)
            .layout { thumb, space ->
                val (above, below) = past.hidden()
                val least = spacing.scrollHeld.height.roundToPx()
                val whole = length(past.share(), space.maxHeight, least)
                val length = maxOf(whole - abs(past.by).roundToInt(), spacing.pulled.roundToPx())
                val box = thumb.measure(space.copy(minHeight = length, maxHeight = length))
                trail.way = space.maxHeight - length
                trail.reach = spacing.reach.toPx()
                layout(box.width, space.maxHeight) {
                    val place = (place(above, below) + trail.lead).coerceIn(0f, 1f)
                    box.place(0, (place * trail.way).roundToInt())
                }
            }
            .onPlaced { trail.thumb.value = it }
            .width(spacing.touch)
            .wrapContentWidth(Alignment.End)
            .then(if (bar == null) Modifier.width(spacing.edge) else Modifier.padding(end = bar)),
        Alignment.Center,
    ) {
        // A spring may go past its goal, but the thumb has no room for more.
        val share = grown.coerceAtMost(1f)
        val (rest, held) = spacing.scroll to spacing.scrollHeld
        val context = stage.asks(GroupKind.List).copy(selected = trail.held)
        val recipe = stage.skin.recipe(Kind.ScrollThumb, context).eased(stage)
        Box(
            Modifier.padding(vertical = beside(rest.height, held.height, share))
                .surface(recipe, stage)
                .width(lerp(rest.width, held.width, share))
                .fillMaxHeight()
        )
    }
}
