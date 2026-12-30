package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.sign

/** After this many milliseconds without an event a finger rests, as in Compose. */
private const val RESTS = 40

/** Where a thing is that a finger can slide away, and whether a finger is on it. */
internal class Slide {
    var touched by mutableStateOf(false)

    /** How far it is from its place. */
    var by by mutableStateOf(Offset.Zero)
    var speed = Offset.Zero

    /** Where it goes if it leaves now: on in the direction it was sent, or nowhere. */
    var away = Offset.Zero

    /** Goes on without a finger, back to its place or, if it [leaves], [away]. */
    suspend fun goOn(leaves: Boolean, movement: FiniteAnimationSpec<Offset>) {
        val goal = if (leaves) away else Offset.Zero
        animate(Offset.VectorConverter, by, goal, speed, movement) { at, now ->
            by = at
            speed = now
        }
        by = Offset.Zero
        away = Offset.Zero
    }
}

/**
 * Moves [slide] with the first finger, from the touch slop on, down or to a side. [onSent] hears
 * that it was let go: fast, in the direction it has come, or slowly, at least as far as [enough]
 * from its place. What lies in it gets a tap, and nothing of a slide.
 */
internal fun Modifier.slides(slide: Slide, enough: Dp, onSent: () -> Unit): Modifier =
    pointerInput(enough) {
        awaitEachGesture {
            val finger = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial).id
            val from = slide.by
            val tracker = VelocityTracker()
            var way = Offset.Zero
            var start = Offset.Zero
            var across = false
            var held = false
            var taken = false
            slide.touched = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    // Where it was until now. The place of a lift would count as a stop.
                    val now = event.changes.first()
                    tracker.addPosition(now.previousUptimeMillis, slide.by)
                    if (now.uptimeMillis - now.previousUptimeMillis > RESTS) tracker.resetTracking()
                    // Taken away by the system, which says so with a lift: RendererTest.
                    taken = event.changes.any { it.isConsumed }
                    way += event.changes.find { it.id == finger }?.positionChange() ?: Offset.Zero
                    if (!held) {
                        across = abs(way.x) > abs(way.y)
                        // At the slop itself too, or the list in it would start there first.
                        val share = viewConfiguration.touchSlop / way.getDistance()
                        held = share <= 1
                        start = way * minOf(share, 1f)
                    }
                    val moved = way - start
                    slide.by =
                        if (across) from.copy(x = from.x + moved.x)
                        else from.copy(y = maxOf(from.y + moved.y, 0f))
                    // Those of every finger, or another one could tap what lies in it. The way up
                    // is left to the list, or the end of a long one is out of reach.
                    if (held && slide.by != Offset.Zero) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
                val (x, y) = tracker.calculateVelocity()
                slide.speed = Offset(x, y)
                val fast = slide.speed.getDistance() >= viewConfiguration.minimumFlingVelocity
                // Only the way it goes counts: it may have been caught aside.
                val gone = if (across) slide.by.copy(y = 0f) else slide.by.copy(x = 0f)
                val sent =
                    if (fast) x * gone.x + y * gone.y > 0 else gone.getDistance() >= enough.toPx()
                if (held && !taken && sent) {
                    // On from where it is, which may be further away than it is long.
                    val on = Offset(size.width * gone.x.sign, size.height * gone.y.sign)
                    slide.away = slide.by + on
                    onSent()
                }
            } finally {
                slide.touched = false
            }
        }
    }
