package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.launch

// The source of every value here is in docs/skin_glass.md.

/** iOS names a spring by its damping and its [response] in seconds. */
internal fun <T> swing(damping: Float, response: Float): SpringSpec<T> =
    spring(damping, (2 * PI.toFloat() / response).pow(2))

/**
 * What glass of one size does under a finger: how much longer it gets, how strong its two lights
 * are, and the travel that would pull it to twice its size. Lengths are in dp. It moves on [held]
 * while it has the finger, and on [free] after.
 */
internal data class Answer(
    val lift: Float,
    val broad: Float,
    val local: Float,
    val pull: Float,
    val held: SpringSpec<Rect>,
    val free: SpringSpec<Rect>,
)

// The longer side from which glass is large, and the sides between which that changes, in dp.
private const val LARGE = 120
private const val FROM = 44
private const val TO = 160

private val small =
    Answer(
        lift = 16f,
        broad = 1f,
        local = 1f,
        pull = 2000f,
        held = swing(damping = 0.625f, response = 0.262f),
        free = swing(damping = 0.375f, response = 0.4f),
    )

/** The answer of glass of [size], in dp. */
internal fun swells(size: Size): Answer {
    if (size.maxDimension < LARGE) return small
    fun share(side: Float) = ((side - FROM) / (TO - FROM)).coerceIn(0f, 1f)
    val short = share(size.minDimension)
    val long = share(size.maxDimension)
    return Answer(
        lift = lerp(start = 16f, stop = 4f, short),
        broad = 1 - short,
        local = lerp(start = 0.3f, stop = 0.2f, short),
        pull = lerp(start = 6000f, stop = 24000f, short),
        held = swing(damping = 0.625f, lerp(start = 0.262f, stop = 0.314f, long)),
        free =
            swing(
                lerp(start = 0.375f, stop = 0.6f, long),
                lerp(start = 0.4f, stop = 0.36f, long),
            ),
    )
}

/** The answer of a menu, which only lights up around the finger. */
internal fun lights(size: Size): Answer =
    swells(size).copy(lift = 0f, broad = 0f, local = 0.5f, pull = Float.POSITIVE_INFINITY)

// How a light comes, and how it spreads and leaves.
private val comes = swing<Float>(damping = 1f, response = 0.1f)
private val leaves = swing<Float>(damping = 1f, response = 0.5f)

// The travel after which it spreads.
private val far = 50.dp

// How much less of a travel counts inside the glass.
private const val INSIDE = 0.75f

/** The light around a finger, [at] a place in the glass. */
internal class Light(at: Offset) {
    var at by mutableStateOf(at)
    val strength = Animatable(0f)
    val scale = Animatable(1f)
}

/** Gives the glass a finger, whose [press] it reads while it draws. */
internal data class Finger(val press: Ref<Press>, val answer: (Size) -> Answer) :
    ModifierNodeElement<Press>() {
    override fun create() = Press(answer).also { press.value = it }

    override fun update(node: Press) {
        node.answer = answer
        press.value = node
    }
}

/**
 * What a finger has done to the glass: how far each edge of its [box] is from rest, in pixels, the
 * strength of the [broad] light, and the [lights] around this finger and the ones before it. The
 * node holds it, so the skin holds nothing (P2.3).
 */
internal class Press(var answer: (Size) -> Answer) : DelegatingNode(), TraversableNode {
    override val traverseKey = Press

    /** What the glass draws above its lights. */
    val marks = mutableSetOf<Marked>()
    val box = Animatable(Rect.Zero, Rect.VectorConverter)
    val broad = Animatable(0f)
    val lights = mutableStateListOf<Light>()

    init {
        // It only watches, so what lies on the glass and a scroll get the finger as before.
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                    val size = size.toSize()
                    val answer = answer(size / density)
                    val light = Light(down.position)
                    lights += light
                    coroutineScope.launch { broad.animateTo(answer.broad, comes) }
                    coroutineScope.launch {
                        light.strength.animateTo(answer.local, comes)
                    }
                    var at = down.position
                    var spreads = false
                    while (true) {
                        light.at =
                            Offset(at.x.coerceIn(0f, size.width), at.y.coerceIn(0f, size.height))
                        val travel = at - down.position
                        val edges = answer.edges(size, travel, light.at - down.position, density)
                        coroutineScope.launch { box.animateTo(edges, answer.held) }
                        if (!spreads && travel.getDistance() > far.toPx()) {
                            spreads = true
                            spread(light, answer.local / 2, scale = 2f)
                        }
                        val now = awaitPointerEvent(PointerEventPass.Initial).changes
                        at = now.find { it.id == down.id && it.pressed }?.position ?: break
                    }
                    coroutineScope.launch { box.animateTo(Rect.Zero, answer.free) }
                    coroutineScope.launch { broad.animateTo(0f, leaves) }
                    spread(light, 0f, scale = 4f).invokeOnCompletion { lights -= light }
                }
            }
        )
    }

    private fun spread(light: Light, strength: Float, scale: Float) = coroutineScope.launch {
        launch { light.strength.animateTo(strength, leaves) }
        launch { light.scale.animateTo(scale, leaves) }
    }

    companion object
}

/**
 * How far each edge of glass of [size] goes when a finger has made this [travel], of which it did
 * the part [inside] the glass. All but [density] is in pixels.
 */
internal fun Answer.edges(size: Size, travel: Offset, inside: Offset, density: Float): Rect {
    val x = (abs(travel.x) - INSIDE * abs(inside.x)) / (pull * density)
    val y = (abs(travel.y) - INSIDE * abs(inside.y)) / (pull * density)
    val grown = lift * density / size.maxDimension
    val wide = size.width * (grown + x - y) / 2
    val tall = size.height * (grown + y - x) / 2
    return Rect(-wide, -tall, wide, tall)
        .translate(sign(travel.x) * x * size.width, sign(travel.y) * y * size.height)
}

// How much is left of a thing that dims.
private const val LEFT = 0.75f

/**
 * How a thing on glass answers a press: in light it dims at once to what is [left], and is back a
 * moment after. The glass below it does the rest. What is no press it answers as in the plain skin.
 */
internal data class Dims(private val appearance: Appearance, private val left: Float = LEFT) :
    IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        Dimmed(interactionSource, appearance, left)
}

private class Dimmed(
    private val source: InteractionSource,
    private val appearance: Appearance,
    private val left: Float,
) : DelegatingNode(), LayoutModifierNode {
    private val alpha = Animatable(1f)

    init {
        val others =
            object : InteractionSource {
                override val interactions = source.interactions.filterNot { it is PressInteraction }
            }
        delegate((plain.touch(appearance) as IndicationNodeFactory).create(others))
    }

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.filterIsInstance<PressInteraction>().collect {
                if (it is PressInteraction.Press)
                    alpha.snapTo(if (appearance.tone == Tone.Dark) 1f else left)
                else launch { alpha.animateTo(1f, tween(durationMillis = 470)) }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints) =
        measurable.measure(constraints).run {
            layout(width, height) { placeWithLayer(0, 0) { alpha = this@Dimmed.alpha.value } }
        }
}
