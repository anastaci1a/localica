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
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.tanh
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md.

/** How [large] a thumb is as a lens, and its glass when its shorter side is [least] at a lift. */
internal class Thumb(val large: DpSize, val clear: (least: Float, lift: Float) -> Clear)

internal val ofSwitch =
    Thumb(DpSize(58.dp, 38.33.dp)) { least, lift ->
        Clear(
            high = 36 / least,
            far = lerp(start = 50f, stop = 9f, lift) / least,
            blur = lerp(start = 6f, stop = 0f, lift) / SOFTENS,
        )
    }

internal val ofSlider = Thumb(DpSize(57.35.dp, 37.2.dp)) { _, _ -> overPage }

/** Makes a [thumb] a lens of clear glass while it is dragged or pressed, where the phone can. */
internal data class Lens(private val thumb: Thumb, private val appearance: Appearance) :
    IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        if (appearance.glassy) Lifted(interactionSource, thumb, appearance)
        else object : Modifier.Node() {}
}

/**
 * How a lens moves: [up], [down], and how it [stretches], between two [scales] beyond which it soon
 * ends, when it gets faster by [one] dp per second and second, or by more or less. One that turns
 * on its way gets a push, [upPush] or [downPush] in seconds.
 */
internal class Feel(
    val up: SpringSpec<Float>,
    val down: SpringSpec<Float>,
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

// What is left of a stretch beyond its scales, and how many times more they reach than what is
// left.
private const val LEFT = 0.55f
private const val ROOMS = 3

private val even = Offset(1f, 1f)

/** At rest it draws the thumb and nothing else. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lifted(
    private val source: InteractionSource,
    thumb: Thumb,
    appearance: Appearance,
) : DelegatingNode(), LayoutAwareModifierNode {
    private val moves = Held(this, thumbFeel) { lies.positionInParent().x }
    private val up = MutableStateFlow(false)
    private lateinit var lies: LayoutCoordinates

    init {
        delegate(
            CacheDrawModifierNode {
                val lens = Pane(this) { appearance }
                val pill = obtainGraphicsLayer()
                // So that a layer that fades does not cut the shadow.
                pill.compositingStrategy = CompositingStrategy.ModulateAlpha
                onDrawWithContent {
                    val lift = moves.lift.value
                    if (lift == 0f) return@onDrawWithContent drawContent()
                    val grown = if (moves.pace().scaleFactor > 0f) lift else 0f
                    val large = lerp(size, thumb.large.toSize(), grown)
                    val box = moves.stretched(Rect(center - large.center, large), size.width)
                    lens.run {
                        val clear = thumb.clear(large.minDimension / density, lift)
                        lens(large.toRect().pill(), box, clear, lift) {
                            drawRect(PlainSkin.page.at(appearance.tone))
                            behind(appearance, lies.positionInRoot() + it.topLeft)
                        }
                    }
                    pill.alpha = (1 - lift).coerceIn(0f, 1f)
                    pill.record { this@onDrawWithContent.drawContent() }
                    placed(box.topLeft, size.toRect().pill().grows(box)) { drawLayer(pill) }
                }
            }
        )
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        lies = coordinates
    }

    override fun onAttach() {
        coroutineScope.launch {
            var shortest: Job? = null
            source.interactions.collectLatest {
                if (it is DragInteraction) moves.led = it is DragInteraction.Start
                if (moves.led || it is PressInteraction.Press) {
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

/** This box with round ends. */
internal fun Rect.pill() = RoundRect(this, CornerRadius(minDimension / 2))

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
            stretch(Offset(soft(1 + WIDER * times), soft(1 - LOWER * times)))
        }
    }

    private fun stretch(to: Offset) {
        node.coroutineScope.launch(pace()) { stretch.animateTo(to, feel.stretches) }
    }

    /** This [scale], of which ever less is left beyond those of the lens. */
    private fun soft(scale: Float): Float {
        val near = scale.coerceIn(feel.scales)
        val room = feel.scales.run { endInclusive - start } / ROOMS
        return near + room * tanh(LEFT * (scale - near) / room)
    }
}
