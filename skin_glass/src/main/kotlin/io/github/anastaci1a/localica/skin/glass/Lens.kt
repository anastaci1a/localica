package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import kotlin.math.tanh
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md.

/** Makes a thumb a lens of clear glass while it is dragged, where the phone can draw that. */
internal data class Lens(private val appearance: Appearance) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            object : Modifier.Node() {}
        else Lifted(interactionSource, appearance)
}

/**
 * How a lens moves: [up], [down], and how it [stretches], between two [scales] beyond which it soon
 * ends, when it gets faster by [one] dp per second and second, or by more or less.
 */
internal class Feel(
    val up: SpringSpec<Float>,
    val down: SpringSpec<Float>,
    val stretches: SpringSpec<Offset>,
    val scales: ClosedFloatingPointRange<Float>,
    val one: Int,
)

private val feel =
    Feel(
        up = swing(damping = 0.625f, response = 0.27f),
        down = swing(damping = 0.7f, response = 0.5f),
        stretches = swing(damping = 0.56f, response = 0.444f),
        scales = 0.9f..1.1f,
        one = 2000,
    )

// The bend of what lies behind a thumb, as shares of its shorter side.
private const val HIGH = 0.18f
private const val FAR = -0.5f

// How much larger a lifted thumb is, and how much sooner a lens is all glass.
private const val LIFTED = 0.55f
private const val SOONER = 4

// How much wider and how much lower a lens gets, and how far it runs ahead, as a share of what it
// gets narrower.
private const val WIDER = 0.15f
private const val LOWER = 0.25f
private const val AHEAD = 0.2f

// How much a new frame counts beside those before it.
private const val NEW = 0.3f

// What is left of a stretch beyond its scales, and how many times more they reach than what is
// left.
private const val LEFT = 0.55f
private const val ROOMS = 3

private val even = Offset(1f, 1f)

/** At rest it draws the thumb and nothing else. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lifted(private val source: InteractionSource, appearance: Appearance) :
    DelegatingNode(), LayoutAwareModifierNode {
    private val moves = Held(this, feel) { lies.positionInParent().x }
    private lateinit var lies: LayoutCoordinates

    init {
        delegate(
            CacheDrawModifierNode {
                val lens = Pane(this, appearance)
                val pill = obtainGraphicsLayer()
                // So that a layer that fades does not cut the shadow.
                pill.compositingStrategy = CompositingStrategy.ModulateAlpha
                onDrawWithContent {
                    val lift = moves.lift.value
                    if (lift == 0f) return@onDrawWithContent drawContent()
                    val large = size * (1 + LIFTED * lift)
                    val box = moves.stretched(Rect(center - large.center, large), size.width)
                    val grows = Offset(box.width / size.width, box.height / size.height)
                    val glass = size.toRect().pill()
                    val seen = box.roundToIntRect().toRect()
                    val corner = lies.positionInRoot() + seen.topLeft
                    lens.whole.alpha = glass(lift)
                    val alone = lens.run {
                        shown(glass, box, seen, Clear(HIGH, FAR, lift)) {
                            drawRect(PlainSkin.page.at(appearance.tone))
                            translate(-corner.x, -corner.y) { drawLayer(appearance.behind) }
                            drawRect(Color.White, alpha = 0.1f)
                        }
                    }
                    alone()
                    pill.alpha = (1 - lift).coerceIn(0f, 1f)
                    pill.record { this@onDrawWithContent.drawContent() }
                    translate(box.left, box.top) {
                        scale(grows.x, grows.y, Offset.Zero) { drawLayer(pill) }
                    }
                }
            }
        )
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        lies = coordinates
    }

    override fun onAttach() {
        coroutineScope.launch {
            moves.follow(source.interactions.map { it is DragInteraction.Start })
        }
    }
}

/** How strong the glass of a lens is at this [lift]. */
internal fun glass(lift: Float) = (SOONER * lift).coerceIn(0f, 1f)

/** This box with round ends. */
internal fun Rect.pill() = RoundRect(this, CornerRadius(minDimension / 2))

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

    /** Where a lens that is that [large] without its stretch is with it. */
    fun stretched(large: Rect, width: Float = large.width): Rect {
        val (x, y) = stretch.value
        val size = Size(large.width * x, large.height * y)
        return Rect(large.center - size.center + Offset(AHEAD * width * (1 - x), 0f), size)
    }

    suspend fun follow(lifted: Flow<Boolean>) = lifted.collectLatest {
        // Not a child, so that the next one goes on from its place and speed.
        node.coroutineScope.launch {
            if (it) lift.animateTo(1f, feel.up) else lift.animateTo(0f, feel.down)
        }
        if (it) stretch() else stretch(even)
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
            val passed = (now - time).nanoseconds.toDouble(DurationUnit.SECONDS).toFloat()
            time = now
            val next = lerp(place, place() / density, NEW)
            val faster = lerp(speed, (next - place) / passed, NEW)
            gain = lerp(gain, (faster - speed) / passed, NEW)
            place = next
            speed = faster
            val times = gain / feel.one
            stretch(Offset(soft(1 + WIDER * times), soft(1 - LOWER * times)))
        }
    }

    private fun stretch(to: Offset) {
        node.coroutineScope.launch { stretch.animateTo(to, feel.stretches) }
    }

    /** This [scale], of which ever less is left beyond those of the lens. */
    private fun soft(scale: Float): Float {
        val near = scale.coerceIn(feel.scales)
        val room = feel.scales.run { endInclusive - start } / ROOMS
        return near + room * tanh(LEFT * (scale - near) / room)
    }
}
