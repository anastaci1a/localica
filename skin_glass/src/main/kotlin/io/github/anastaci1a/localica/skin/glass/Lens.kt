package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.keyframes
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
import androidx.compose.ui.geometry.toRect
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
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.tanh
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md.

/** Makes a thumb a lens of clear glass while it is dragged or tapped, where the phone can. */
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

// How long a tap lasts and how long it shows glass, in milliseconds. Its movement is written in
// other seconds: so many on a spring, and so many straight back.
private const val TAP = 470
private const val SHOWN = 265
private const val RISE = 0.27f
private const val FALL = 0.4f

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
private class Lifted(private val source: InteractionSource, appearance: Appearance) :
    DelegatingNode(), LayoutAwareModifierNode {
    private val moves = Held(this, feel) { lies.positionInParent().x }
    private val growth = Animatable(0f)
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
                    val large = size * (1 + LIFTED * growth.value)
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
            source.interactions.collectLatest {
                moves.led = it is DragInteraction.Start
                if (it is PressInteraction.Release) return@collectLatest tap()
                coroutineScope.launch { growth.turn(moves.led, feel) }
                moves.hold(moves.led)
            }
        }
    }

    private suspend fun tap() {
        coroutineScope.launch { growth.animateTo(0f, jump(growth.value)) }
        moves.stretch(even)
        moves.lift(true)
        // Unlike a delay it keeps the pace that the phone gives animations.
        animate(0f, 1f, animationSpec = tween(SHOWN)) { _, _ -> }
        moves.lift(false)
    }
}

/** The growth of a thumb that is tapped at [from]: up and straight back, in one ease out. */
private fun jump(from: Float) = keyframes {
    val spring =
        TargetBasedAnimation(
            swing(damping = 1f, response = 0.5f),
            Float.VectorConverter,
            from,
            1f,
        )
    fun up(time: Float) = spring.getValueFromNanos(time.toDouble().seconds.inWholeNanoseconds)
    durationMillis = TAP
    for (now in 0 until TAP step 2) {
        val time = (RISE + FALL) * EaseOut.transform(now / TAP.toFloat())
        val value = if (time < RISE) up(time) else lerp(up(RISE), 0f, (time - RISE) / FALL)
        value at now
    }
}

private suspend fun Animatable<Float, *>.turn(held: Boolean, feel: Feel) {
    if (held) animateTo(1f, feel.up) else animateTo(0f, feel.down)
}

/** How strong the glass of a lens is at this [lift]. */
internal fun glass(lift: Float) = (SOONER * lift).coerceIn(0f, 1f)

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

    suspend fun follow(lifted: Flow<Boolean>) = lifted.collectLatest(::hold)

    suspend fun hold(lifted: Boolean) {
        lift(lifted)
        if (lifted && pace().scaleFactor > 0f) stretch() else stretch(even)
    }

    fun lift(up: Boolean) {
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

    fun stretch(to: Offset) {
        node.coroutineScope.launch(pace()) { stretch.animateTo(to, feel.stretches) }
    }

    /** This [scale], of which ever less is left beyond those of the lens. */
    private fun soft(scale: Float): Float {
        val near = scale.coerceIn(feel.scales)
        val room = feel.scales.run { endInclusive - start } / ROOMS
        return near + room * tanh(LEFT * (scale - near) / room)
    }
}
