package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.withSign

/**
 * Takes a finger that moves further sideways than up or down, decided once, at the first sample
 * past the touch slop. It moves a [thumb] that wide. If it is [alone] in its row, it keeps the
 * press too, which the scroll bar would take. See docs/ui_renderer.md.
 */
internal suspend fun PointerInputScope.sideways(
    direction: LayoutDirection,
    thumb: Dp,
    alone: Boolean,
    finger: () -> Finger,
) = awaitEachGesture {
    val down = awaitFirstDown()
    if (alone) down.consume()
    val slop = viewConfiguration.touchSlop
    val mirrored = direction == LayoutDirection.Rtl
    // The row goes on beside a control, so only up and down lead out of its touch area.
    val area = extendedTouchPadding.copy(width = Float.POSITIVE_INFINITY)
    var start: Float? = null
    var last: Float? = null
    var furthest = 0f
    var inside = false
    try {
        do {
            val change = awaitPointerEvent().changes.first { it.id == down.id }
            // Taken away by the system, which says so with a lift, or by a thing that closes.
            if (change.isConsumed) return@awaitEachGesture
            val (x, y) = change.position - down.position
            val way = size.width - thumb.toPx()
            val left = (change.position.x - thumb.toPx() / 2) / way
            val at = if (mirrored) 1 - left else left
            if (start == null && maxOf(abs(x), abs(y)) > slop) {
                start = if (abs(x) > abs(y)) slop.withSign(x) else break
            }
            if (start != null) {
                val travel = (if (mirrored) start - x else x - start) / way
                furthest = maxOf(furthest, abs(travel))
                finger().onTravel(travel, at)
                if (!change.pressed) {
                    last = travel
                    inside = !change.isOutOfBounds(size, area)
                }
                // A list takes the finger back at the first sample left to it: RendererTest.
                change.consume()
            } else if (!change.pressed) {
                finger().onTap(at)
            }
        } while (change.pressed)
    } finally {
        if (start != null) finger().onEnd(last, furthest, inside)
    }
}

/** The step nearest to [value], if [steps] lead from 0 to 1, or [value] itself without steps. */
internal fun stepped(value: Float, steps: Int): Float =
    if (steps == 0) value else (value * steps).roundToInt() / steps.toFloat()
