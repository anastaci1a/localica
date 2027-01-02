package io.github.anastaci1a.localica.ui.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * The way of a thing between two places. It is laid out once, at its own place. [other] is the
 * other place in the window, read every frame, or null when there is none. It then comes from
 * [edge], the short way to the edge of the window that it rests near, or zero to only fade. [goal]
 * is where it should be: 0 at the other place, 1 at its own. It is first shown at its first goal.
 * [pull] is how far a finger has it from there, read every frame. [covered] is how far something
 * that opened from it lies over it, from 0 to 1. [onRest] hears each goal it came to rest at.
 * [source] is the button that it may draw as a part of itself. What [forms] has no other place, and
 * the skin may change all of its surface on that spring. [grown] is how much of its way to its
 * greatest size a finger has it or sends it, from 0 to 1. One that is [stacked] is never faded as a
 * whole. [home] draws what closes into something on it, and wraps all that [rest]s, so that no
 * surface cuts that. See docs/ui_skin.md.
 */
class Way(
    val other: () -> Rect?,
    val goal: () -> Float,
    val edge: Offset = Offset.Zero,
    val pull: () -> Offset = { Offset.Zero },
    val covered: () -> Float = { 0f },
    val onRest: (Float) -> Unit = {},
    val source: Source? = null,
    val forms: Forms? = null,
    val grown: () -> Float = { 0f },
    val stacked: Stacked? = null,
    val home: Modifier = Modifier,
)

/**
 * How far a thing has come that lies over the one it opened from. Its first row stands for its
 * source and is whole from the start. Its box and its surface have [formed] so far, and its other
 * [rows] and its shadow are so strong.
 */
class Stacked {
    internal lateinit var thing: GrowNode
    val formed
        get() = thing.open.value

    val rows
        get() = thing.seen.value
}

/**
 * The [spring] on which a thing forms and dissolves, its [wait] before it forms, in ms, and how
 * many times as large as at rest it comes at most, if [larger].
 */
class Forms(val spring: AnimationSpec<Float>, val wait: Long = 0, val larger: Float = 1f)

/**
 * The button that a thing opened from. While the skin has it [taken], the renderer draws it only
 * into [picture], and without its surface, whose look is [recipe]. The skin also says whether the
 * button [leads], which then has the finger over the thing. A row [stays] itself: its picture has
 * its surface too, and where the thing rests over it, [covered], it is still drawn in its place.
 *
 * A thing that closes is drawn twice: its [flight] as a whole by what the button lies on, and once
 * more on top, so far [above]. Its glass shows the [floors], the last of which is the home of that
 * flight. Without one it stays on top. Only its [holder] is the button then, and no other control
 * with that id. That button lies [at] a place in the window, and may leave on a [way].
 *
 * The skin says which pixels of the window that flight [fills], with all of its soft edge. It is
 * reckoned from what is set before anything is drawn. So what reads where it [lies] is never a
 * frame late.
 */
class Source(val stays: Boolean = false) {
    var picture by mutableStateOf<GraphicsLayer?>(null)
    var recipe = Recipe()
    var covered by mutableStateOf(false)
    var leads = false
    var above by mutableFloatStateOf(0f)
    var flight by mutableStateOf<GraphicsLayer?>(null)
    var floors = emptyList<GraphicsLayer>()
    var holder by mutableStateOf<Any?>(null)
    var way by mutableStateOf<Way?>(null)
    var at by mutableStateOf(Offset.Zero)
    var fills by mutableStateOf({ IntRect.Zero })

    // The place of a button is no state, so what is reckoned is told here that it has moved.
    val lies by derivedStateOf { at.run { fills() } }
    val taken by derivedStateOf { above > 0f || flight != null }

    /** Whether the control with this [key] can be its button. */
    fun isAt(key: Any) = holder == null || holder === key
}

/** How large this is drawn in the window, as a share of its own size. */
val LayoutCoordinates.scale
    get() = Matrix().also { findRootCoordinates().transformFrom(this, it) }[0, 0]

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

/** The default of [Material.appear]: [rest] in the box of the moment, faded. */
internal fun Modifier.grow(
    shape: Shape,
    motion: Motion,
    way: Way,
    rest: Modifier.(Shape) -> Modifier,
): Modifier {
    val cut = Cut(shape)
    return then(Grow(cut, motion, way))
        .faded { if (way.stacked == null) cut.thing.seen.value else 1f }
        .then(way.home)
        .rest(cut)
        .fits(motion.change)
}

/**
 * Lets another size of the content travel on [change]. What the room gives or takes is there at
 * once.
 */
fun Modifier.fits(change: FiniteAnimationSpec<IntOffset>): Modifier = then(Fits(change))

/**
 * Draws all of this as one, as strongly as [alpha] says. Unlike the alpha of a layer it does not
 * take from a screen reader what it hides. What it draws farther around itself than [reach], which
 * is else its longer side, is cut.
 */
fun Modifier.faded(reach: Dp = Dp.Unspecified, alpha: () -> Float): Modifier = drawWithContent {
    val now = alpha().coerceIn(0f, 1f)
    if (now == 1f) return@drawWithContent drawContent()
    val around = size.toRect().inflate(if (reach.isSpecified) reach.toPx() else size.maxDimension)
    val paint = Paint().apply { this.alpha = now }
    drawIntoCanvas { it.withSaveLayer(around, paint) { drawContent() } }
}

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

// Where a page starts to be seen on its way, and where it is whole.
private const val SEEN = 0.15f
private const val WHOLE = 0.85f

/** The default of [Skin.passes], as Android 16 passes from one screen to the next. */
internal fun Modifier.shift(at: () -> Float): Modifier = layout { measurable, constraints ->
    val page = measurable.measure(constraints)
    layout(page.width, page.height) {
        page.placeWithLayer(0, 0) {
            val left = if (layoutDirection == LayoutDirection.Ltr) 1 - at() else at() - 1
            translationX = left * 96.dp.toPx()
            alpha = ((1 - abs(left) - SEEN) / (WHOLE - SEEN)).coerceIn(0f, 1f)
        }
    }
}

/**
 * [shape] in the box of the moment. It is equal at every moment, at rest too. For a new shape or
 * clip Compose reads the semantics again while it sets the layer, and may then give this layer the
 * values of another one.
 */
internal data class Cut(val shape: Shape) : Shape {
    lateinit var thing: GrowNode

    // A source may be larger than the thing, which draws nothing beyond its own size.
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val box = thing.box(size.toRect())
        val cut = Size(box.width.coerceIn(0f, size.width), box.height.coerceIn(0f, size.height))
        return shape.createOutline(cut, layoutDirection, density)
    }
}

internal class Grow(val cut: Cut, val motion: Motion, val way: Way) :
    ModifierNodeElement<GrowNode>() {
    // Never equal to another one, whose cut would then be left without its thing.
    override fun equals(other: Any?) = this === other

    override fun hashCode() = System.identityHashCode(this)

    override fun create() = GrowNode(this).also(::tells)

    override fun update(node: GrowNode) {
        node.now = this
        tells(node)
    }

    private fun tells(node: GrowNode) {
        cut.thing = node
        way.stacked?.thing = node
    }
}

// The travel is held by the node, so the skin holds nothing (P2.3).
internal class GrowNode(first: Grow) : Modifier.Node(), LayoutModifierNode {
    var now by mutableStateOf(first)
    val open = Animatable(first.way.goal())
    val seen = Animatable(first.way.goal())

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { now.way.goal() }
                .collect { goal ->
                    // Started beside the old travel, which it ends: ended first, its speed is lost.
                    launch {
                        val fades = launch { seen.animateTo(goal, now.motion.fade()) }
                        open.animateTo(goal, now.motion.move())
                        fades.join()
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

    /** The box at this moment of the thing whose place is [own]. */
    fun box(own: Rect): Rect {
        val at = open.value
        return if (at == 1f) own else box(now.way.other(), own, now.way.edge, at)
    }

    private fun GraphicsLayerScope.show(own: Rect) {
        val box = box(own)
        val pull = now.way.pull()
        translationX = box.left - own.left + pull.x
        translationY = box.top - own.top + pull.y
    }
}

private data class Fits(val change: FiniteAnimationSpec<IntOffset>) :
    ModifierNodeElement<FitsNode>() {
    override fun create() = FitsNode(change)

    override fun update(node: FitsNode) {
        node.change = change
        node.onReset()
    }
}

private class FitsNode(var change: FiniteAnimationSpec<IntOffset>) :
    Modifier.Node(), LayoutModifierNode {
    // What the content alone has changed of its size since it was first laid out. The rest is
    // [given].
    private var size by mutableStateOf(Animatable(IntOffset.Zero, IntOffset.VectorConverter))
    private var given = IntOffset.Zero
    private var room = IntOffset.Zero

    // A list shows another row in this, and another skin lays all out in one frame. Equal words are
    // measured again only because [size] is a state.
    override fun onReset() {
        size = Animatable(IntOffset.Zero, IntOffset.VectorConverter)
        given = IntOffset.Zero
        room = IntOffset.Zero
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val thing = measurable.measure(constraints)
        // A height that is set says nothing of the content.
        if (constraints.hasFixedHeight)
            return layout(thing.width, thing.height) { thing.placeRelative(0, 0) }
        val full = IntOffset(thing.width, thing.height)
        val last = size.targetValue + given
        val next = IntOffset(constraints.maxWidth, constraints.maxHeight)
        given =
            IntOffset(
                roomed(last.x, full.x, room.x, next.x),
                roomed(last.y, full.y, room.y, next.y),
            ) - size.targetValue
        room = next
        val goal = full - given
        if (goal != size.targetValue) coroutineScope.launch { size.animateTo(goal, change) }
        val shown = size.value + given
        return layout(constraints.constrainWidth(shown.x), constraints.constrainHeight(shown.y)) {
            thing.placeRelative(0, 0)
        }
    }
}

/** The length that a thing of [last], now [full], has by its room alone, which went [from] [to]. */
private fun roomed(last: Int, full: Int, from: Int, to: Int): Int =
    (if (last < from) last else maxOf(last, full)).coerceAtMost(to)
