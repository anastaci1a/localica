package io.github.anastaci1a.localica.ui.skin

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

/**
 * The way of a thing between two places. It is laid out once, at its own place. [other] is the
 * other place in the window, read every frame, or null when there is none. It then comes from
 * [edge], the short way to the edge of the window that it rests near, or zero when it is near none.
 * [goal] is where it should be: 0 at the other place, 1 at its own. It is first shown at its first
 * goal. [pull] is how far a finger has it from there, read every frame. [onRest] hears each goal it
 * came to rest at. See docs/ui_skin.md.
 */
class Way(
    val other: () -> Rect?,
    val goal: () -> Float,
    val edge: Offset = Offset.Zero,
    val pull: () -> Offset = { Offset.Zero },
    val onRest: (Float) -> Unit = {},
)

/**
 * Where a thing that opens rests. Only what has a source can rest [Beside] it or [Over] its whole
 * box. The skin chooses, and the renderer works the place out. See docs/ui_skin.md.
 */
sealed interface Place {
    data object Beside : Place

    data object Over : Place

    /** At one [spot] of the window, whatever it comes from. */
    data class Fixed(val spot: BiasAlignment) : Place
}

/** The box at this moment. Without another place it is whole all the way, and only moves. */
internal fun box(other: Rect?, own: Rect, edge: Offset, open: Float): Rect =
    lerp(other ?: own.translate(edge), own, open)

/** The default of [Material.appear]: [rest], cut to the box of the moment and faded. */
internal fun Modifier.grow(shape: Shape, motion: Motion, way: Way, rest: Modifier): Modifier =
    then(Grow(shape, motion, way)).then(rest).animateContentSize(motion.move())

/** The default of [Skin.travel]: moved and scaled by a layer, and faded without another place. */
internal fun Modifier.carry(way: Way): Modifier = layout { measurable, constraints ->
    val part = measurable.measure(constraints)
    layout(part.width, part.height) {
        val own = coordinates?.boundsInWindow(clipBounds = false)
        part.placeWithLayer(0, 0) {
            if (own == null) return@placeWithLayer
            val other = way.other()
            val now = box(other, own, way.edge, way.goal())
            if (other == null) alpha = way.goal()
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = now.width / own.width
            scaleY = now.height / own.height
            translationX = now.left - own.left
            translationY = now.top - own.top
        }
    }
}

private data class Grow(val shape: Shape, val motion: Motion, val way: Way) :
    ModifierNodeElement<GrowNode>() {
    override fun create() = GrowNode(this)

    override fun update(node: GrowNode) {
        node.now = this
    }
}

// The travel is held by the node, so the skin holds nothing (P2.3).
private class GrowNode(first: Grow) : Modifier.Node(), LayoutModifierNode {
    var now by mutableStateOf(first)
    private val open = Animatable(first.way.goal())

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { now.way.goal() }
                .collect { goal ->
                    // Started beside the old travel, which it ends: ended first, its speed is lost.
                    launch {
                        open.animateTo(goal, now.motion.move())
                        now.way.onRest(goal)
                    }
                }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val thing = measurable.measure(constraints)
        return layout(thing.width, thing.height) {
            val own = coordinates?.boundsInWindow(clipBounds = false)
            thing.placeWithLayer(0, 0) { if (own != null) show(own) }
        }
    }

    // The clip also keeps every touch inside the box of the moment (P6.3).
    private fun GraphicsLayerScope.show(own: Rect) {
        val at = open.value
        val box = if (at == 1f) own else box(now.way.other(), own, now.way.edge, at)
        val pull = now.way.pull()
        translationX = box.left - own.left + pull.x
        translationY = box.top - own.top + pull.y
        alpha = at.coerceIn(0f, 1f)
        // A source may be larger than the thing, which draws nothing beyond its own size.
        cut.size = Size(box.width.coerceIn(0f, own.width), box.height.coerceIn(0f, own.height))
        clip = true
        shape = cut
    }

    // One shape, clipped at rest too. For a new shape or clip Compose reads the semantics again
    // while it sets the layer, and may then give this layer the values of another one.
    private val cut =
        object : Shape {
            var size = Size.Zero

            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density,
            ) = now.shape.createOutline(this.size, layoutDirection, density)
        }
}
