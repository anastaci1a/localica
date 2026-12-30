package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Colors
import io.github.anastaci1a.localica.ui.skin.Shade
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// The source of every value here is in docs/skin_glass.md, and of an alert in docs/glass_alert.md.

internal val systemBackground = Shade(Color.White, Color.Black)

private fun weak(alpha: Float) =
    Shade(
        Color(red = 60, green = 60, blue = 67).copy(alpha),
        Color(red = 235, green = 235, blue = 245).copy(alpha),
    )

internal val iosColors =
    Colors(
        text = Shade(Color.Black, Color.White),
        quiet = weak(alpha = 0.6f),
        accent =
            Shade(Color(red = 0, green = 136, blue = 255), Color(red = 0, green = 145, blue = 255)),
        onAccent = Shade(Color.White, Color.White),
        fill =
            Shade(
                Color(red = 120, green = 120, blue = 128, alpha = 41),
                Color(red = 120, green = 120, blue = 128, alpha = 82),
            ),
        destructive =
            Shade(Color(red = 255, green = 56, blue = 60), Color(red = 255, green = 66, blue = 69)),
        disabled = weak(alpha = 0.3f),
    )

/** iOS names a spring by its damping and its [response] in seconds. */
internal fun <T> swing(damping: Float = 1f, response: Float): SpringSpec<T> =
    spring(damping, (2 * PI.toFloat() / response).pow(2))

// Android blurs by this much of a radius, iOS by all of it.
internal const val SOFTENS = 0.577f

/** The spring of an alert, and of the glass that comes with it. */
internal fun <T> calm(): SpringSpec<T> = swing(response = 0.275f)

/**
 * What follows a [goal] on the spring that [way] names for it, or is there at once without one. It
 * starts while the [node] is first drawn or placed, because only then the page knows where it is.
 */
internal class Follows<T, V : AnimationVector>(
    private val node: Modifier.Node,
    private val type: TwoWayConverter<T, V>,
    private val goal: () -> T,
    private val way: (T) -> AnimationSpec<T>?,
) {
    private var at: Animatable<T, V>? = null
    val value
        get() = (at ?: start()).value

    /** Compose gives the node to another page. */
    fun end() {
        at = null
    }

    private fun start() =
        Animatable(goal(), type).also {
            at = it
            node.coroutineScope.launch {
                snapshotFlow(goal).collect { goal ->
                    val spec = way(goal)
                    if (spec == null) it.snapTo(goal) else launch { it.animateTo(goal, spec) }
                }
            }
        }
}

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
private val comes = swing<Float>(response = 0.1f)
private val leaves = swing<Float>(response = 0.5f)

// The travel after which it spreads.
private val far = 50.dp

// How much less of a travel counts inside the glass.
private const val INSIDE = 0.75f

// How much larger an alert is when it comes.
private const val LARGER = 0.2f

/** The light around a finger, [at] a place in the glass. */
internal class Light(at: Offset) {
    var at by mutableStateOf(at)
    val strength = Animatable(0f)
    val scale = Animatable(1f)
}

/** Gives the glass a finger, whose [press] it reads while it draws. */
internal data class Finger(
    val press: Ref<Press>,
    val answer: (Size) -> Answer,
    val goal: () -> Float,
) : ModifierNodeElement<Press>() {
    override fun create() = Press(answer, goal).also { press.value = it }

    override fun update(node: Press) {
        node.answer = answer
        node.goal = goal
        press.value = node
    }
}

/** What draws the [marks] of what lies on it above all of that. */
internal open class Surface : DelegatingNode(), TraversableNode {
    override val traverseKey = Surface

    /** Each is given what draws the surface below it. */
    val marks = mutableStateSetOf<DrawScope.(DrawScope.() -> Unit) -> Unit>()

    companion object
}

/**
 * What a finger has done to the glass: how far each edge of its [box] is from rest, in pixels, the
 * strength of the [broad] light, and the [lights] around this finger and the ones before it. It
 * also [arrives] once at its size at rest, when its [goal] is first 1, and never goes back. The
 * node holds it, so the skin holds nothing (P2.3).
 */
internal class Press(var answer: (Size) -> Answer, var goal: () -> Float) : Surface() {
    val box = Animatable(Rect.Zero, Rect.VectorConverter)
    val broad = Animatable(0f)
    val lights = mutableStateListOf<Light>()
    private val arrives = Animatable(goal())

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { goal() }.first { it == 1f }
            arrives.animateTo(1f, calm())
        }
    }

    /** How far each edge of glass of [size] is from rest by both. */
    fun moved(size: Size): Rect {
        val wide = LARGER / 2 * (1 - arrives.value) * size.width
        val tall = LARGER / 2 * (1 - arrives.value) * size.height
        return box.value.run { Rect(left - wide, top - tall, right + wide, bottom + tall) }
    }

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
