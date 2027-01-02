package io.github.anastaci1a.localica.skin.glass

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.anastaci1a.localica.ui.skin.Shade
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max

// How far along a side a soft corner begins, in its radii. The source is in docs/skin_glass.md.
private const val BEGINS = 1.528665f

/**
 * What the programs of the glass are told of a piece of this [size] with the same [corner] four
 * times, or with [lower] ones at the bottom. Each is soft: it begins farther along the sides than a
 * part of a circle does, and bends ever more. In a flight it lies [away] from the middle of the box
 * around it and the [other] piece, the two [melt] into each other, its numbers are [mixed], and a
 * [lens] lies over both, so high and so far, in dp. All else is in pixels.
 */
internal class Rim(
    val size: Size,
    val corner: Float,
    val away: Offset = Offset.Zero,
    val other: Rim? = null,
    val melt: Float = 0f,
    val lower: Float = corner,
    private val mixed: Traits? = null,
    val lens: Offset = Offset.Zero,
) {
    /**
     * What a program is told of a [corner] of this: its radius, how far along a side it begins if
     * it has the room, and how much of a circle it is along the width and the height.
     */
    fun bends(corner: Float, density: Float): FloatArray {
        val begins = BEGINS * corner
        return floatArrayOf(
            corner / density,
            begins / density,
            round(corner, size.width),
            round(corner, size.height),
        )
    }

    fun traits(density: Float) = mixed ?: Traits(size.minDimension / density to 1f)

    /** Whether the [other] surely lies in this. */
    fun holds(other: Rim): Boolean {
        // A round corner that begins where the soft one does lies in that.
        val room = BEGINS * corner - other.corner
        val far = other.away - away
        val across = abs(far.x) + (other.size.width - size.width) / 2 + room
        val down = abs(far.y) + (other.size.height - size.height) / 2 + room
        return hypot(max(across, 0f), max(down, 0f)) <= room
    }

    /** How much larger than at rest it is drawn in [box]. In a flight it has its size already. */
    fun grows(box: Rect) = if (other == null) size.grows(box) else Offset(1f, 1f)

    /** This glass at rest, but for its edges that a finger has [moved]. */
    fun frame(moved: Rect, fill: Shade?, share: Float) =
        size.toRect().moved(moved).let { Frame(this, it, it, size.grows(it), fill, share) }
}

/**
 * One frame of [glass] in its [box]. What lies on it is in the place of the [menu] and [grows] with
 * that. Its tint is a [share] of its [fill]. In a flight the menu is a part of the box, and there
 * is a button too. Then [both] draws what lies on the two, given that on the menu, and they have
 * one [blur], in pixels. The page shows through all of it as far as its [opacity] is below 1.
 */
internal class Frame(
    val glass: Rim,
    val box: Rect,
    val menu: Rect,
    val grows: Offset,
    val fill: Shade?,
    val share: Float,
    val blur: Float = 0f,
    val opacity: Float = 1f,
    val both: (DrawScope.(words: DrawScope.() -> Unit) -> Unit)? = null,
)

/**
 * How much of a circle a [corner] is along a [side]: 1 if half of that is no longer than it, or if
 * there is none, as the programs divide by a soft one.
 */
private fun round(corner: Float, side: Float): Float {
    if (corner == 0f) return 1f
    val begins = BEGINS * corner
    return ((begins - side / 2) / (begins - corner)).coerceIn(0f, 1f)
}

/** This box with each edge so far from its place. */
internal fun Rect.moved(by: Rect) = Rect(topLeft + by.topLeft, bottomRight + by.bottomRight)

/** The box around both. */
internal fun Rect.with(other: Rect) =
    Rect(
        minOf(left, other.left),
        minOf(top, other.top),
        maxOf(right, other.right),
        maxOf(bottom, other.bottom),
    )

/** The whole pixels in this box, which are all that iOS records of the page below a lens. */
internal fun Rect.whole() = Rect(ceil(left), ceil(top), floor(right), floor(bottom))

/** Draws [what] with its corner [at] a place and as much larger as it [grows]. */
internal inline fun DrawScope.placed(at: Offset, grows: Offset, what: DrawScope.() -> Unit) =
    translate(at.x, at.y) { scale(grows.x, grows.y, Offset.Zero, what) }

/** Draws [what] as if it were not [placed]. */
internal inline fun DrawScope.back(at: Offset, grows: Offset, what: DrawScope.() -> Unit) =
    scale(1 / grows.x, 1 / grows.y, Offset.Zero) { translate(-at.x, -at.y, what) }

/** How much wider and how much taller [box] is than this. */
internal fun Size.grows(box: Rect) = Offset(box.width / width, box.height / height)

/**
 * The [first] end of a [shape], or its last. It goes on beyond the other and has the same corner
 * four times, because Android cuts to such a one without a mask.
 */
private data class End(private val shape: Shape, private val first: Boolean) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val whole = shape.createOutline(size, layoutDirection, density) as Outline.Rounded
        val end =
            whole.roundRect.run {
                if (first) RoundRect(left, top, right, bottom + height, topLeftCornerRadius)
                else RoundRect(left, top - height, right, bottom, bottomLeftCornerRadius)
            }
        return Outline.Rounded(end)
    }
}

/** Cuts to a [shape], which may have other corners at the bottom than at the top. */
internal fun Modifier.cut(shape: Shape): Modifier =
    if (shape !is CornerBasedShape || shape.topStart == shape.bottomStart) clip(shape)
    else clip(End(shape, first = true)).clip(End(shape, first = false))

internal operator fun Offset.times(by: Offset) = Offset(x * by.x, y * by.y)
