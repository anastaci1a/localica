package io.github.anastaci1a.localica.ui.renderer

import android.view.ViewConfiguration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

/** Of the touch slop: a finger that has come less far rests. */
private const val STILL = 0.25f

/**
 * Whether the finger that came [down] is this control's, where something around could take it too.
 * It is after a first movement sideways, a rest or a lift. It is not after one up or down.
 */
private suspend fun AwaitPointerEventScope.own(down: PointerInputChange): Boolean {
    var at = down
    fun way() = at.position - down.position
    suspend fun AwaitPointerEventScope.decided(): Boolean {
        // At the slop itself too, or the page would start there and both have it.
        while (maxOf(abs(way().x), abs(way().y)) < viewConfiguration.touchSlop) {
            at = awaitPointerEvent().changes.first { it.id == down.id }
            if (at.isConsumed || !at.pressed) return !at.isConsumed
        }
        return abs(way().x) > abs(way().y)
    }
    // A slow scroll is no rest: it has come some way when the time is up.
    return withTimeoutOrNull(ViewConfiguration.getTapTimeout().toLong()) { decided() }
        ?: (way().getDistance() < viewConfiguration.touchSlop * STILL || decided())
}

/**
 * Has a finger until its lift, tells [source] of it as a drag, and moves a [thumb] that wide. It
 * begins at the touch, or as soon as the finger is its [own] if something around [scrolls]. See
 * docs/ui_renderer.md.
 */
internal suspend fun PointerInputScope.sideways(
    direction: LayoutDirection,
    thumb: Dp,
    source: MutableInteractionSource,
    scrolls: () -> Boolean,
    finger: () -> Finger,
) = awaitEachGesture {
    val down = awaitFirstDown()
    // Or what lies around the control takes it too.
    down.consume()
    // A mouse never drags a list.
    if (scrolls() && down.type != PointerType.Mouse && !own(down)) return@awaitEachGesture
    val way = size.width - thumb.toPx()
    val mirrored = direction == LayoutDirection.Rtl
    // The row goes on beside a control, so only up and down lead out of its touch area.
    val area = extendedTouchPadding.copy(width = Float.POSITIVE_INFINITY)
    val drag = DragInteraction.Start()
    source.tryEmit(drag)
    var change = currentEvent.changes.first { it.id == down.id }
    // What it has come beyond the slop by now counts, or a quick flick would be a tap.
    val slop = viewConfiguration.touchSlop
    var moved = (change.position.x - down.position.x).let { it - it.coerceIn(-slop, slop) }
    var inside: Boolean? = null
    var furthest = 0f
    try {
        do {
            val left = (change.position.x - thumb.toPx() / 2) / way
            val travel = moved / way
            furthest = maxOf(furthest, abs(travel))
            finger().onTravel(if (mirrored) -travel else travel, if (mirrored) 1 - left else left)
            // A list takes the finger back at the first sample left to it:
            // aSliderKeepsTheFingerItTook.
            change.consume()
            if (change.pressed) {
                change = awaitPointerEvent().changes.first { it.id == down.id }
                // Its own way: what follows the value may move the control below the finger.
                moved += change.positionChange().x
            } else inside = !change.isOutOfBounds(size, area)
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
