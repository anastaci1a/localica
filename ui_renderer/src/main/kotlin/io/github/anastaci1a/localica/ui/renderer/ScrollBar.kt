package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.lerp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.GroupKind
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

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
private fun LazyGridLayoutInfo.hidden(): Pair<Float, Float> {
    val spans = visibleItemsInfo.map { it.offset.y..it.offset.y + it.size.height }
    val first = visibleItemsInfo.firstOrNull()?.index ?: 0
    return above(0, first, spans) to totalItemsCount - above(viewportEndOffset, first, spans)
}

/** Where the thumb is on its way, from 0 to 1. It is at an end exactly when the page is. */
internal fun place(above: Float, below: Float): Float =
    if (above == 0f) 0f else above / (above + below)

/**
 * How long the thumb is in a [room]: the share of the [total] elements that is in view, but not
 * shorter than [least]. So a page that is hardly taller than the window hardly moves it.
 */
internal fun length(hidden: Float, total: Int, room: Int, least: Int): Int =
    maxOf(least, (room * (1 - hidden / total)).toInt())

/**
 * How many elements the page has to go so that its thumb gets to [place] after a [step] of the
 * finger, or null if that is against the finger, as when elements came or heights differ.
 */
internal fun way(place: Float, step: Float, above: Float, below: Float): Float? =
    (place * (above + below) - above).takeIf { it * step >= 0 }

/**
 * Scrolls so that the thumb gets to [place]. It goes by whole lines and a part of one, so the cost
 * does not grow with the way.
 */
private fun LazyGridState.pull(place: Float, step: Float) {
    val info = layoutInfo
    val (above, below) = info.hidden()
    val first = info.visibleItemsInfo.first()
    val line = info.visibleItemsInfo.count { it.row == first.row }
    val lines = (way(place, step, above, below) ?: return) / line
    when {
        place <= 0f -> requestScrollToItem(0)
        // Far into the last element, which may be taller than the window: RendererTest.
        place >= 1f -> requestScrollToItem(info.totalItemsCount - 1, Int.MAX_VALUE / 2)
        else ->
            requestScrollToItem(
                maxOf(first.index + lines.toInt() * line, 0),
                (lines % 1 * first.size.height).roundToInt() - first.offset.y,
            )
    }
}

/**
 * Shows [page] with a scroll bar at its end side. It is there while the page moves or a finger is
 * on it, and the skin's time longer. See docs/ui_renderer.md.
 */
@Composable
internal fun ScrollBar(
    list: LazyGridState,
    stage: Stage,
    modifier: Modifier,
    page: @Composable () -> Unit,
) {
    val motion = stage.skin.motion
    var visible by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(if (visible) 1f else 0f, motion.move())
    val tall = list.canScrollForward || list.canScrollBackward
    val active = tall && (list.isScrollInProgress || touched && shown > 0f)
    LaunchedEffect(active) {
        if (!active) delay(motion.stay)
        visible = active
    }
    val watch =
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    touched = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                }
            }
        }
    Box(watch) {
        page()
        // A thumb that cannot be seen is not there, so it takes no finger either.
        if (shown > 0f) {
            val side = WindowInsets.safeDrawing.only(WindowInsetsSides.End)
            val place = Modifier.align(Alignment.TopEnd).windowInsetsPadding(side)
            ScrollThumb(list, stage, place.graphicsLayer { alpha = shown })
        }
    }
}

/** The thumb. It lies in the empty edge of the page, where it covers no control. */
@Composable
private fun ScrollThumb(list: LazyGridState, stage: Stage, modifier: Modifier) {
    val spacing = stage.skin.spacing
    val finger = remember { MutableInteractionSource() }
    val held by finger.collectIsDraggedAsState()
    val grown by animateFloatAsState(if (held) 1f else 0f, stage.skin.motion.move())
    var way by remember { mutableIntStateOf(0) }
    // Not kept between 0 and 1, so past an end the page waits until the finger is back.
    var place by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState {
        place += it / way
        list.pull(place, it)
    }
    Box(
        modifier
            .padding(vertical = spacing.gap)
            .layout { thumb, space ->
                val (above, below) = list.layoutInfo.hidden()
                val length =
                    length(
                        above + below,
                        list.layoutInfo.totalItemsCount,
                        space.maxHeight,
                        spacing.scrollHeld.height.roundToPx(),
                    )
                val box = thumb.measure(space.copy(minHeight = length, maxHeight = length))
                way = space.maxHeight - length
                layout(box.width, space.maxHeight) {
                    box.place(0, (place(above, below) * way).roundToInt())
                }
            }
            .draggable(
                drag,
                Orientation.Vertical,
                interactionSource = finger,
                startDragImmediately = true,
                onDragStarted = {
                    list.layoutInfo.hidden().let { (above, below) -> place = place(above, below) }
                },
            )
            .width(spacing.edge),
        Alignment.Center,
    ) {
        // A spring may go past its goal, but the thumb has no room for more.
        val size = lerp(spacing.scroll, spacing.scrollHeld, grown.coerceAtMost(1f))
        val context = Context(GroupKind.List, stage.skin.materials.content, selected = held)
        val recipe = stage.skin.recipe(Kind.ScrollThumb, context).eased(stage)
        Box(
            Modifier.padding(vertical = (spacing.scrollHeld.height - size.height) / 2)
                .surface(recipe, stage.appearance)
                .width(size.width)
                .fillMaxHeight()
        )
    }
}
