package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// The source of every value here is in docs/glass_buttons.md.

// How far below its place the small title comes from, and the blur it comes out of.
private val lower = 15.dp
private val blur = 4.dp / SOFTENS

// With less room than this the small title is gone.
private val least = 75.dp

private val comes = swing<Float>(response = 0.45f)
private val goes = swing<Float>(response = 0.7f)
private val fades = tween<Float>(durationMillis = 200)

/**
 * Where small [words] start in their [room], which lies between the buttons of the [bar] and starts
 * [after] the bar does: in the middle of the bar if they fit into the room there, else at its
 * start. They are gone from a room of less than [least].
 */
internal fun start(words: Int, room: Int, after: Int, bar: Int, least: Int): Int? {
    val middle = (bar - words) / 2 - after
    return if (room < least) null else if (middle in 0..room - words) middle else 0
}

/**
 * The [small] title of a bar, there while [goal] is 1, or the large one of its page, until then.
 */
internal data class Title(
    val small: Boolean,
    val margin: Dp,
    val scroll: ScrollableState,
    val goal: () -> Float,
) : ModifierNodeElement<TitleNode>() {
    override fun create() = TitleNode(this)

    override fun update(node: TitleNode) {
        node.now = this
    }
}

internal class TitleNode(first: Title) : Modifier.Node(), LayoutModifierNode {
    var now by mutableStateOf(first)

    private val shown =
        Follows(this, Float.VectorConverter, { if (now.small == (now.goal() == 1f)) 1f else 0f }) {
            goal ->
            when {
                // Moved by code.
                !now.scroll.isScrollInProgress -> null
                !now.small -> fades
                goal == 1f -> comes
                else -> goes
            }
        }

    override fun onDetach() {
        shown.end()
    }

    // The buttons get their room first.
    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int,
    ) = 0

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val room = constraints.maxWidth
        val words = measurable.measure(constraints.copy(minWidth = 0))
        return layout(room, words.height) {
            val own = coordinates ?: return@layout
            val row = own.parentLayoutCoordinates ?: return@layout
            val margin = now.margin.roundToPx()
            val bar = row.size.width - margin
            val from = row.localPositionOf(own, Offset.Zero).x.roundToInt()
            val start =
                if (layoutDirection == LayoutDirection.Ltr) from else row.size.width - from - room
            val left =
                if (now.small) start(words.width, room, start - margin, bar, least.roundToPx())
                else 0
            if (left != null) words.placeRelativeWithLayer(left, 0) { show() }
        }
    }

    private fun GraphicsLayerScope.show() {
        val there = shown.value
        alpha = there
        if (!now.small || there >= 1f) return
        translationY = (1 - there) * lower.toPx()
        val radius = (1 - there) * blur.toPx()
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    }
}
