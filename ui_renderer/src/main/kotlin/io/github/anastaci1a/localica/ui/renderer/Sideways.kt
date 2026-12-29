package io.github.anastaci1a.localica.ui.renderer

import android.view.ViewConfiguration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

/** A touch shorter than this, in milliseconds, is a quick tap (2.16.8). */
private const val QUICK = 200

/**
 * Takes a finger that moves further sideways than up or down, or that rests. What it means is
 * decided once: at the first sample past the touch slop, or when the time for a tap is over. It
 * moves a [thumb] that wide. If that is [alone] in its row, a tap is taken too, and the press,
 * which the scroll bar would take. See docs/ui_renderer.md.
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
    var change = down
    val taken =
        withTimeoutOrNull(ViewConfiguration.getTapTimeout().toLong()) {
            var means: Boolean? = null
            while (means == null) {
                change = awaitPointerEvent().changes.first { it.id == down.id }
                val (x, y) = change.position - down.position
                means =
                    when {
                        change.isConsumed -> false
                        // At the slop itself too, or the page would start there and both have it.
                        maxOf(abs(x), abs(y)) >= slop -> abs(x) > abs(y)
                        !change.pressed -> alone
                        else -> null
                    }
            }
            means
        }
    if (taken == false) return@awaitEachGesture
    val start = (change.position.x - down.position.x).coerceIn(-slop, slop)
    val way = size.width - thumb.toPx()
    val mirrored = direction == LayoutDirection.Rtl
    // The row goes on beside a control, so only up and down lead out of its touch area.
    val area = extendedTouchPadding.copy(width = Float.POSITIVE_INFINITY)
    var inside: Boolean? = null
    var furthest = 0f
    try {
        do {
            val left = (change.position.x - thumb.toPx() / 2) / way
            val travel = (change.position.x - down.position.x - start) / way
            furthest = maxOf(furthest, abs(travel))
            finger().onTravel(if (mirrored) -travel else travel, if (mirrored) 1 - left else left)
            // A list takes the finger back at the first sample left to it: RendererTest.
            change.consume()
            if (change.pressed) change = awaitPointerEvent().changes.first { it.id == down.id }
            else inside = !change.isOutOfBounds(size, area)
            // Taken away by the system, which says so with a lift, or by a thing that closes.
        } while (inside == null && !change.isConsumed)
    } finally {
        finger().onEnd(inside, furthest)
    }
}

/** Tells [onLift] of each touch when it lifts: its press if it was a quick tap, or null. */
internal suspend fun PointerInputScope.taps(onLift: (PressInteraction.Press?) -> Unit) =
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var up = down
        while (up.pressed) up = awaitPointerEvent().changes.first { it.id == down.id }
        val quick = up.uptimeMillis - down.uptimeMillis < QUICK
        val still = (up.position - down.position).getDistance() < viewConfiguration.touchSlop
        onLift(if (quick && still) PressInteraction.Press(down.position) else null)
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
