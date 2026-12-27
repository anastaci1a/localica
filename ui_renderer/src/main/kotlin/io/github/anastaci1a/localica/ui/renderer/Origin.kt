package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import io.github.anastaci1a.localica.ui.spec.Id

/** The closed end of a travel: the [box] of its [source], and whether it still [follows] it. */
internal data class Origin(val source: Id?, val box: Rect?, val follows: Boolean)

/**
 * The closed end one frame after [last], which is null before the first frame of a travel. It
 * follows [source] while that is [seen]. A source that leaves or is replaced during a travel leaves
 * the end where it was, and none is taken up again before the travel ends, so the end never jumps
 * (P5.1).
 */
internal fun origin(last: Origin?, source: Id?, seen: Rect?): Origin =
    when {
        last == null -> Origin(source, seen, seen != null)
        last.follows && last.source == source && seen != null -> last.copy(box = seen)
        else -> last.copy(follows = false)
    }

/** The whole box in the window of what lies there, also of the part that is cut off. */
internal fun LayoutCoordinates?.whole(): Rect? =
    this?.takeIf { it.isAttached }?.boundsInWindow(clipBounds = false)

/** The whole box of the element [id], or null when nothing of it is in view. */
internal fun Stage.seen(id: Id?): Rect? =
    places[id]?.takeIf { it.isAttached && !it.boundsInWindow().isEmpty }.whole()
