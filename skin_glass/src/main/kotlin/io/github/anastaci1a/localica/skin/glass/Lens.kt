package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction.CancelTraversal
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Shade
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md.

/** How [large] a thumb is as a lens, and its glass. */
internal class Thumb(val large: DpSize, val clear: Clear)

internal val ofSwitch =
    Thumb(
        DpSize(58.dp, 38.33.dp),
        overPage.copy(page = { lerp(start = 50f, stop = 9f, it) }, blur = { 6 * (1 - it) }),
    )

internal val ofSlider = Thumb(DpSize(57.35.dp, 37.2.dp), overPage)

/** Makes a [thumb] a lens of clear glass while a finger holds it, where the phone can. */
internal data class Lens(private val thumb: Thumb, private val appearance: Appearance) :
    IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        if (appearance.glassy) Lifted(interactionSource, thumb, appearance)
        else object : Modifier.Node() {}
}

/** Tells the lens around it the [tint] of its control, so that a new one leaves the lens lifted. */
internal data class Tint(private val tint: Shade) : ModifierNodeElement<Tinted>() {
    override fun create() = Tinted(tint)

    override fun update(node: Tinted) {
        node.tint = tint
    }
}

internal class Tinted(tint: Shade) : Modifier.Node(), TraversableNode {
    var tint by mutableStateOf(tint)
    override val traverseKey = Tinted

    companion object
}

/** The shadow of a lens that has this tint, of which only the hue and some saturation count. */
private fun Color.shadow(): Color {
    val most = maxOf(red, green, blue)
    val least = minOf(red, green, blue)
    val middle = (most + least) / 2
    val strong = COLORED / (1 - abs(2 * middle - 1))
    fun of(part: Float) = LIGHT + strong * (part - middle)
    return Color(of(red), of(green), of(blue), alpha = 0.18f)
}

// The lightness of a shadow, and what a quarter of the saturation is at it.
private const val LIGHT = 0.45f
private const val COLORED = 0.225f

/**
 * How a lens moves: [up], [down], and how it [stretches], between two [scales] beyond which it soon
 * ends, when it gets faster by [one] dp per second and second, or by more or less. One that turns
 * on its way gets a push, [upPush] or [downPush] in seconds.
 */
internal class Feel(
    val up: SpringSpec<Float>,
    val down: SpringSpec<Float> = up,
    val stretches: SpringSpec<Offset>,
    val scales: ClosedFloatingPointRange<Float>,
    val one: Int,
    val upPush: Float = 0f,
    val downPush: Float = 0f,
)

internal val thumbFeel =
    Feel(
        up = swing(damping = 0.625f, response = 0.27f),
        down = swing(damping = 0.7f, response = 0.5f),
        stretches = swing(damping = 0.56f, response = 0.444f),
        scales = 0.9f..1.1f,
        one = 2000,
        upPush = 0.032f,
        downPush = 0.016f,
    )

// How long a thumb is a lens at the least, in milliseconds.
internal const val SHORTEST = 220

// How much wider and how much lower a lens gets, and how far it runs ahead, as a share of what it
// gets narrower.
private const val WIDER = 0.15f
private const val LOWER = 0.25f
private const val AHEAD = 0.2f

// How much the frames before a new one still count, at so many frames per second.
private const val OLD = 0.7f
private const val RATE = 120

private val even = Offset(1f, 1f)

/** What has a lens while it is lifted. The [surface] on which it lies draws that. */
internal abstract class Lifts : DelegatingNode(), GlobalPositionAwareModifierNode, Lies {
    abstract val appearance: Appearance
    protected abstract val moves: Held
    protected var surface: Surface? = null
    private val layers = mutableListOf<GraphicsLayer>()
    protected lateinit var pane: Pane

    /** What lies in the lens, as it was last drawn. */
    protected lateinit var inside: GraphicsLayer
    private var at by mutableStateOf(Offset.Zero)
    private val lens: DrawScope.(DrawScope.() -> Unit) -> Unit = { below ->
        if (appearance.glassy && moves.lift.value != 0f)
            translate(at.x, at.y) {
                draws {
                    // Beyond the window there is nothing, which would be black.
                    drawRect(systemBackground.at(appearance.tone))
                    translate(-at.x - it.left, -at.y - it.top, below)
                }
            }
    }

    /** Draws the lens over all that lies [below] it. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    protected abstract fun DrawScope.draws(below: DrawScope.(seen: Rect) -> Unit)

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        surface?.run { at = requireLayoutCoordinates().localPositionOf(coordinates) }
    }

    override fun onAttach() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            pane = Pane(clearGlaze, ::layer) { appearance }
        inside = layer()
        join()
    }

    // The surface may draw the lens before this is drawn, so a layer lives as long as this.
    private fun layer() = requireGraphicsContext().createGraphicsLayer().also(layers::add)

    override fun onDetach() {
        surface?.marks -= lens
        layers.forEach(requireGraphicsContext()::releaseGraphicsLayer)
        layers.clear()
    }

    override fun join() {
        surface = findNearestAncestor(Surface) as Surface?
        surface?.marks += lens
    }
}

/** At rest it draws the thumb and nothing else. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lifted(
    private val source: InteractionSource,
    private val thumb: Thumb,
    override val appearance: Appearance,
) : Lifts(), DrawModifierNode {
    override val moves = Held(this, thumbFeel) { requireLayoutCoordinates().positionInParent().x }
    private val up = MutableStateFlow(false)

    override fun ContentDrawScope.draw() {
        if (moves.lift.value == 0f) drawContent() else inside.record { this@draw.drawContent() }
    }

    override fun DrawScope.draws(below: DrawScope.(seen: Rect) -> Unit) {
        val lift = moves.lift.value
        val size = requireLayoutCoordinates().size.toSize()
        val grown = if (moves.pace().scaleFactor > 0f) lift else 0f
        val full = thumb.large.toSize()
        val large = lerp(size, full, grown)
        val box = moves.stretched(Rect(size.center - large.center, large), size.width)
        var clear = thumb.clear
        traverseDescendants(Tinted) {
            clear = clear.copy(shadow = (it as Tinted).tint.at(appearance.tone).shadow())
            CancelTraversal
        }
        inside.alpha = (1 - lift).coerceIn(0f, 1f)
        val pill: DrawScope.() -> Unit = {
            placed(box.topLeft, size.grows(box)) { drawLayer(inside) }
        }
        // Its shadow lies beyond the glass.
        pill()
        pane.run {
            lens(
                large.pill(Traits(full.minDimension / density to 1f)),
                box,
                clear,
                lift,
                pill,
                below,
            )
        }
    }

    override fun onAttach() {
        super.onAttach()
        // So that a layer that fades does not cut the shadow.
        inside.compositingStrategy = CompositingStrategy.ModulateAlpha
        coroutineScope.launch {
            var shortest: Job? = null
            source.interactions.collectLatest {
                moves.led = it is DragInteraction.Start
                if (moves.led) {
                    // Unlike a delay it keeps the pace that the phone gives animations.
                    if (!up.value)
                        shortest = coroutineScope.launch {
                            animate(0f, 1f, animationSpec = tween(SHORTEST)) { _, _ -> }
                        }
                    up.value = true
                } else {
                    shortest?.join()
                    up.value = false
                }
            }
        }
        coroutineScope.launch { up.collectLatest(moves::hold) }
    }
}

internal suspend fun Animatable<Float, *>.turn(held: Boolean, feel: Feel) {
    val goal = if (held) 1f else 0f
    val spring = if (held) feel.up else feel.down
    val push = if (!isRunning) 0f else if (held) feel.upPush else feel.downPush
    animateTo(goal, spring, velocity + push * spring.stiffness * (goal - targetValue))
}

/** The outline of a lens of this size, whose glass may have the [traits] of another. */
internal fun Size.pill(traits: Traits? = null) = Rim(this, minDimension / 2, mixed = traits)

/**
 * The time that a lens moves in. While it is [held] that is the time of the clock, because a finger
 * is no animation, and else that of the [phone]. With its animations off both are 0.
 */
internal class Pace(held: Boolean, phone: Float) : MotionDurationScale {
    override val scaleFactor = if (held) sign(phone) else phone
}

/**
 * How far the lens of a [node] is lifted, and its stretch, with the [feel] it has at its [place].
 */
internal class Held(
    private val node: Modifier.Node,
    private val feel: Feel,
    private val place: () -> Float,
) {
    val lift = Animatable(0f)
    val stretch = Animatable(even, Offset.VectorConverter)

    /** Whether a finger leads the lens. */
    var led = false

    fun pace(): Pace {
        val phone = node.coroutineScope.coroutineContext[MotionDurationScale]
        return Pace(led, phone?.scaleFactor ?: 1f)
    }

    /** Where a lens that is that [large] without its stretch is with it. */
    fun stretched(large: Rect, width: Float = large.width): Rect {
        val (x, y) = stretch.value
        val size = Size(large.width * x, large.height * y)
        return Rect(large.center - size.center + Offset(AHEAD * width * x * (1 - x), 0f), size)
    }

    suspend fun hold(lifted: Boolean) {
        lift(lifted)
        if (lifted && pace().scaleFactor > 0f) stretch() else stretch(even)
    }

    private fun lift(up: Boolean) {
        // Not a child, so that the next one goes on from its place and speed.
        node.coroutineScope.launch { lift.turn(up, feel) }
    }

    /** Stretches with how fast the lens gets faster. Lengths are in dp. */
    private suspend fun stretch() {
        val density = node.requireDensity().density
        var time = withFrameNanos { it }
        var place = place() / density
        var speed = 0f
        var gain = 0f
        while (true) {
            val now = withFrameNanos { it }
            val passed =
                (now - time).nanoseconds.toDouble(DurationUnit.SECONDS).toFloat() /
                    pace().scaleFactor
            time = now
            val new = 1 - OLD.pow(RATE * passed)
            val next = lerp(place, place() / density, new)
            val faster = lerp(speed, (next - place) / passed, new)
            gain = lerp(gain, (faster - speed) / passed, new)
            place = next
            speed = faster
            val times = gain / feel.one
            stretch(
                Offset(feel.scales.soft(1 + WIDER * times), feel.scales.soft(1 - LOWER * times))
            )
        }
    }

    private fun stretch(to: Offset) {
        node.coroutineScope.launch(pace()) { stretch.animateTo(to, feel.stretches) }
    }
}
