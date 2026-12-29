package io.github.anastaci1a.localica.skin.glass

import android.graphics.Path
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp

// The source of every value here is in docs/skin_glass.md.

/**
 * The outline of a piece of this [size] with the same [corner] four times. A [soft] one begins
 * farther along the sides than a part of a circle does, and bends ever more.
 */
internal class Rim(val size: Size, val corner: Float, private val soft: Boolean = true) {
    /** How far along a side a soft corner begins that has the room. */
    val begins = free[0] * corner

    /** How much of a circle the corner is along a side: 1 if half of that is no longer than it. */
    fun round(side: Float) =
        if (soft) ((begins - side / 2) / (begins - corner)).coerceIn(0f, 1f) else 1f

    /** The soft corners clockwise, each as three cubics: a start, and two controls and an end. */
    val points: List<Offset>
        get() {
            val first =
                free.indices.map { index ->
                    val side = round(if (index < free.size / 2) size.height else size.width)
                    fun at(index: Int) = corner * lerp(free[index], tight[index], side)
                    Offset(at(free.lastIndex - index), at(index))
                }
            val upper = first + first.asReversed().map { Offset(size.width - it.x, it.y) }
            return upper + upper.map { Offset(size.width, size.height) - it }
        }

    companion object {
        // The curve of a soft corner in its radii, and what it becomes on a side without the room.
        private val free =
            floatArrayOf(
                1.528665f,
                1.08849f,
                .868407f,
                .631494f,
                .372824f,
                .16906f,
                .0749114f,
                0f,
                0f,
                0f,
            )
        private val tight =
            floatArrayOf(
                1f,
                .8732602f,
                .7476757f,
                .6299338f,
                .3747659f,
                .1726399f,
                .0709946f,
                .0240925f,
                0f,
                0f,
            )
    }
}

/** The path of a [rim], which hands its numbers on to glass through every shape around it. */
private class Drawn(val rim: Rim) : Path() {
    init {
        val points = rim.points
        moveTo(points.last().x, points.last().y)
        for (corner in points.chunked(size = points.size / 4)) {
            lineTo(corner[0].x, corner[0].y)
            corner.drop(1).chunked(size = 3) { (a, b, c) -> cubicTo(a.x, a.y, b.x, b.y, c.x, c.y) }
        }
        close()
    }
}

/** What the programs of the glass are told of this outline, or null if it has no corners. */
internal val Outline.rim
    get() =
        when (this) {
            is Outline.Rounded -> Rim(bounds.size, roundRect.topLeftCornerRadius.x, soft = false)
            is Outline.Generic -> (path.asAndroidPath() as? Drawn)?.rim
            is Outline.Rectangle -> null
        }

/** The corners of iOS, all as large as [corner]. Those of Compose are parts of a circle. */
internal class Soft(private val corner: CornerSize) :
    CornerBasedShape(corner, corner, corner, corner) {
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ) =
        if (topStart == 0f) Outline.Rectangle(size.toRect())
        else Outline.Generic(Drawn(Rim(size, topStart)).asComposePath())

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ) = Soft(topStart)
}
