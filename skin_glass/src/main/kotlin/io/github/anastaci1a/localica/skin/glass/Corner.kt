package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import io.github.anastaci1a.localica.ui.skin.Shade

// How far along a side a soft corner begins, in its radii. The source is in docs/skin_glass.md.
private const val BEGINS = 1.528665f

/**
 * What the programs of the glass are told of a piece of this [size] with the same [corner] four
 * times. A [soft] one begins farther along the sides than a part of a circle does, and bends ever
 * more. In a flight it lies [away] from the middle of the box around it and the [other] piece, the
 * two [melt] into each other, and the glass looks [like] one of that size. All is in pixels.
 */
internal class Rim(
    val size: Size,
    val corner: Float,
    private val soft: Boolean = true,
    val away: Offset = Offset.Zero,
    val other: Rim? = null,
    val melt: Float = 0f,
    val like: Size = size,
) {
    /** How far along a side a soft corner begins that has the room. */
    val begins = BEGINS * corner

    /** How much of a circle the corner is along a side: 1 if half of that is no longer than it. */
    fun round(side: Float) =
        if (soft) ((begins - side / 2) / (begins - corner)).coerceIn(0f, 1f) else 1f

    /** How much larger than at rest it is drawn in [box]. In a flight it has its size already. */
    fun grows(box: Rect) = if (other == null) size.grows(box) else Offset(1f, 1f)

    /** This glass at rest, but for its edges that a finger has [moved]. */
    fun frame(moved: Rect, fill: Shade?) =
        size.toRect().moved(moved).let { Frame(this, it, it, size.grows(it), fill) }
}

/**
 * One frame of [glass] in its [box]. What lies on it is in the place of the [menu] and [grows] with
 * that. In a flight that is a part of the box, and there is a [button] too.
 */
internal class Frame(
    val glass: Rim,
    val box: Rect,
    val menu: Rect,
    val grows: Offset,
    val fill: Shade?,
    val button: (DrawScope.() -> Unit)? = null,
)

/** This box with each edge so far from its place. */
internal fun Rect.moved(by: Rect) = Rect(topLeft + by.topLeft, bottomRight + by.bottomRight)

/** Draws [what] with its corner [at] a place and as much larger as it [grows]. */
internal inline fun DrawScope.placed(at: Offset, grows: Offset, what: DrawScope.() -> Unit) =
    translate(at.x, at.y) { scale(grows.x, grows.y, Offset.Zero, what) }

/** How much wider and how much taller [box] is than this. */
internal fun Size.grows(box: Rect) = Offset(box.width / width, box.height / height)
