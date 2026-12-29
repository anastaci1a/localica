package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

/**
 * Has a finger from its touch, tells [source] of it as a drag, and moves a [thumb] that wide. It
 * leaves a finger to the page if that comes to the touch slop no further sideways than up or down.
 * See docs/ui_renderer.md.
 */
internal suspend fun PointerInputScope.sideways(
    direction: LayoutDirection,
    thumb: Dp,
    source: MutableInteractionSource,
    finger: () -> Finger,
) = awaitEachGesture {
    val down = awaitFirstDown()
    // Or what lies around the control takes it too.
    down.consume()
    val slop = viewConfiguration.touchSlop
    val way = size.width - thumb.toPx()
    val mirrored = direction == LayoutDirection.Rtl
    // The row goes on beside a control, so only up and down lead out of its touch area.
    val area = extendedTouchPadding.copy(width = Float.POSITIVE_INFINITY)
    val drag = DragInteraction.Start()
    source.tryEmit(drag)
    var change = down
    var moved = Offset.Zero
    var start = 0f
    var taken = false
    var inside: Boolean? = null
    var furthest = 0f
    try {
        do {
            // Its own way: what follows the value may move the control below the finger.
            moved += change.positionChange()
            val (x, y) = moved
            if (!taken) {
                start = x.coerceIn(-slop, slop)
                // At the slop itself too, or the page would start there and both have it.
                taken = maxOf(abs(x), abs(y)) >= slop
                if (taken && abs(x) <= abs(y)) break
            }
            val left = (change.position.x - thumb.toPx() / 2) / way
            val travel = (x - start) / way
            furthest = maxOf(furthest, abs(travel))
            finger().onTravel(if (mirrored) -travel else travel, if (mirrored) 1 - left else left)
            // A list takes the finger back at the first sample left to it: RendererTest.
            if (taken) change.consume()
            if (change.pressed) change = awaitPointerEvent().changes.first { it.id == down.id }
            else inside = !change.isOutOfBounds(size, area)
            // Taken away by the system, which says so with a lift, or by a thing that closes.
        } while (inside == null && !change.isConsumed)
    } finally {
        finger().onEnd(inside, furthest)
        source.tryEmit(DragInteraction.Stop(drag))
    }
}

/**
 * What a finger does. [onTravel] gets how far it has come towards the end side, from 0, and its
 * place. [onEnd] gets whether it lifted inside, or null if it was taken away, and its furthest
 * travel in either direction. All are shares of the way of the thumb, counted from the start side.
 */
internal class Finger(
    val onTravel: (travel: Float, at: Float) -> Unit,
    val onEnd: (inside: Boolean?, furthest: Float) -> Unit,
)
