package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.withSign

/**
 * Takes a finger that moves further sideways than up or down, decided once, at the first sample
 * past the touch slop. [onTravel] gets how far it has come towards the end side, from 0. [onEnd]
 * gets the last travel, or null if it was taken away, the furthest one in either direction, and
 * whether it lifted inside. See docs/ui_renderer.md.
 */
internal suspend fun PointerInputScope.sideways(
    direction: LayoutDirection,
    onTravel: (Float) -> Unit,
    onEnd: (last: Float?, furthest: Float, inside: Boolean) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val slop = viewConfiguration.touchSlop
    // The row goes on beside a control, so only up and down lead out of its touch area.
    val area = extendedTouchPadding.copy(width = Float.POSITIVE_INFINITY)
    var start: Float? = null
    var last: Float? = null
    var furthest = 0f
    var inside = false
    try {
        do {
            val change = awaitPointerEvent().changes.first { it.id == down.id }
            val (x, y) = change.position - down.position
            if (start == null && maxOf(abs(x), abs(y)) > slop) {
                start = if (abs(x) > abs(y)) slop.withSign(x) else break
            }
            if (start != null) {
                val travel = if (direction == LayoutDirection.Rtl) start - x else x - start
                furthest = maxOf(furthest, abs(travel))
                onTravel(travel)
                // A finger that the system takes away comes as a lift that is already consumed.
                if (change.changedToUp()) {
                    last = travel
                    inside = !change.isOutOfBounds(size, area)
                }
                // A list takes the finger back at the first sample left to it: RendererTest.
                change.consume()
            }
        } while (change.pressed)
    } finally {
        if (start != null) onEnd(last, furthest, inside)
    }
}

/** Where a thumb is, from 0 to 1, after a finger moved it by [travel] on a way of [width]. */
internal fun slid(start: Float, travel: Float, width: Float): Float =
    (start + travel / width).coerceIn(0f, 1f)

/**
 * Whether a switch changes when a finger lets go of its thumb. Below half of the thumb's way that
 * was a tap. From there it was a drag, and the side it ends on decides. See docs/ui_renderer.md.
 */
internal fun flips(
    selected: Boolean,
    last: Float,
    furthest: Float,
    width: Float,
    inside: Boolean,
): Boolean = if (furthest < width / 2) inside else (if (selected) -last else last) >= width / 2
