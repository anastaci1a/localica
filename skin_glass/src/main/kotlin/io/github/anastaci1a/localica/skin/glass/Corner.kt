package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Size

// How far along a side a soft corner begins, in its radii. The source is in docs/skin_glass.md.
private const val BEGINS = 1.528665f

/**
 * What the programs of the glass are told of a piece of this [size] with the same [corner] four
 * times. A [soft] one begins farther along the sides than a part of a circle does, and bends ever
 * more.
 */
internal class Rim(val size: Size, val corner: Float, private val soft: Boolean = true) {
    /** How far along a side a soft corner begins that has the room. */
    val begins = BEGINS * corner

    /** How much of a circle the corner is along a side: 1 if half of that is no longer than it. */
    fun round(side: Float) =
        if (soft) ((begins - side / 2) / (begins - corner)).coerceIn(0f, 1f) else 1f
}
