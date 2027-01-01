package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VectorizedAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction.ContinueTraversal
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.requireView
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Colors
import io.github.anastaci1a.localica.ui.skin.Shade
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.tanh
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

// The source of every value here is in docs/skin_glass.md, and of an alert in docs/glass_alert.md.

/** Whether a surface is glass: the phone can draw it and no solid one is asked for. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal val Appearance.glassy
    get() = !solid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** How large this is drawn in the window, as a share of its own size. */
internal val LayoutCoordinates.scale
    get() = Matrix().also { findRootCoordinates().transformFrom(this, it) }[0, 0]

internal val systemBackground = Shade(Color.White, Color.Black)

internal val separator =
    Shade(
        Color(red = 60, green = 60, blue = 67).copy(alpha = 0.12f),
        Color(red = 84, green = 84, blue = 88).copy(alpha = 0.5f),
    )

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

/** iOS names a spring by its damping and [response] in seconds. It ends [rest] from its goal. */
internal fun <T> swing(damping: Float = 1f, response: Float, rest: T? = null): SpringSpec<T> =
    spring(damping, (2 * PI.toFloat() / response).pow(2), rest)

// What is left of a scale beyond its limits, and how many times more they reach than what is left.
private const val LEFT = 0.55f
private const val ROOMS = 3

/** This [scale], of which ever less is left beyond these limits. */
internal fun ClosedFloatingPointRange<Float>.soft(scale: Float): Float {
    val near = scale.coerceIn(this)
    val room = (endInclusive - start) / ROOMS
    return near + room * tanh(LEFT * (scale - near) / room)
}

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
 * are, and the travel that would pull it to twice its size, of which this share counts [within] the
 * glass. Lengths are in dp. It moves on [held] while it has the finger, and on [free] after. Each
 * new goal gives it a [push], in seconds.
 */
internal data class Answer(
    val lift: Float,
    val broad: Float,
    val local: Float,
    val pull: Float,
    val held: SpringSpec<Rect>,
    val free: SpringSpec<Rect>,
    val within: Offset = Offset(INSIDE, INSIDE),
    val push: Float = 0f,
)

// How much of a travel counts inside the glass.
private const val INSIDE = 0.25f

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

/** The answer of a menu of [size], in dp. */
internal fun hangs(size: Size): Answer =
    Answer(
        lift = 0f,
        broad = 0f,
        local = 0.5f,
        pull = 6000f,
        held = swing(damping = 0.5f, response = 0.15f),
        free = swing(damping = 0.5f, response = 0.6f),
        within = Offset(COUNTS / size.width, COUNTS / size.height),
        push = 0.016f,
    )

/** How a menu follows the height of a finger, whose own speed is too uneven. */
internal val evens = swing<Float>(damping = 0.548f, response = 0.574f)

// The speed of a full pulse in dp per second, how much narrower and taller that makes a menu, and
// the share of its height by which it moves.
private const val FULL = 8000
private const val NARROWER = 50
private const val TALLER = 32
private const val MOVES = 0.7f

// The scales of a menu beyond which it soon ends.
private const val LOWEST = 0.9f
private const val HIGHEST = 1.1f

// How much of a travel through all of a menu counts, in dp.
private const val COUNTS = 40

/** A menu in its [box], which came [from] a button, in a window with this [middle]. */
internal class Hung(val box: Rect, from: Rect, middle: Float) {
    /** What stays in its place, from the corner of the box: the edge at the button. */
    val pivot =
        Offset(
            box.width / 2 *
                (2 * (from.center.x - box.left) / box.width).roundToInt().coerceIn(0, 2),
            if (from.center.y > box.center.y) box.height else 0f,
        )

    /** Which way a pulse goes. */
    val side = if (box.center.y < middle) 1 else -1
}

// How a light comes, and how it spreads and leaves.
private val comes = swing<Float>(response = 0.1f)
private val leaves = swing<Float>(response = 0.5f)

// The frames that a spring has run when a lift in the first one turns it. In iOS 1.31 to 1.6.
private const val RUN = 1.5

/** This spring, which has run for so many [nanos] in its first frame. */
private class Ahead<T>(private val spring: SpringSpec<T>, private val nanos: Long) :
    AnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(
        converter: TwoWayConverter<T, V>
    ): VectorizedAnimationSpec<V> {
        val all = spring.vectorize(converter)
        return object : VectorizedAnimationSpec<V> by all {
            override fun getValueFromNanos(
                playTimeNanos: Long,
                initialValue: V,
                targetValue: V,
                initialVelocity: V,
            ) =
                all.getValueFromNanos(
                    playTimeNanos + nanos,
                    initialValue,
                    targetValue,
                    initialVelocity,
                )

            override fun getVelocityFromNanos(
                playTimeNanos: Long,
                initialValue: V,
                targetValue: V,
                initialVelocity: V,
            ) =
                all.getVelocityFromNanos(
                    playTimeNanos + nanos,
                    initialValue,
                    targetValue,
                    initialVelocity,
                )
        }
    }
}

// The travel after which it spreads.
private val far = 50.dp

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
    val from: (() -> Rect?)?,
    val less: () -> Float,
    val takes: () -> Boolean,
) : ModifierNodeElement<Press>() {
    override fun create() = Press(answer, goal, from, less, takes).also { press.value = it }

    override fun update(node: Press) {
        node.answer = answer
        node.goal = goal
        node.takes = takes
        press.value = node
    }
}

/** What lies on a [Surface] and has a mark there. It can [join] the one that is there now. */
internal interface Lies : TraversableNode {
    override val traverseKey
        get() = Lies

    fun join()

    companion object
}

/** What draws the [marks] of what lies on it above all of that. */
internal open class Surface : DelegatingNode(), TraversableNode {
    override val traverseKey = Surface

    /** Each is given what draws the surface below it. */
    val marks = mutableStateSetOf<DrawScope.(DrawScope.() -> Unit) -> Unit>()

    // Glass that turns solid, or back, is a new surface below the same lenses. They would find the
    // old one until all changes are done.
    override fun onAttach() = sideEffect {
        traverseDescendants(Lies) {
            (it as Lies).join()
            ContinueTraversal
        }
    }

    companion object
}

/**
 * What a finger has done to the glass: how far each edge of its [box] is from rest, in pixels, the
 * strength of the [broad] light, and the [lights] around this finger and the ones before it. It
 * also [arrives] once at its size at rest, when its [goal] is first 1, and never goes back. Glass
 * that comes [from] a button hangs there, and is [less] of its size smaller toward it. Once it
 * [takes] none it lets go of the finger it has (P6.3). The node holds it, so the skin holds nothing
 * (P2.3).
 */
internal class Press(
    var answer: (Size) -> Answer,
    var goal: () -> Float,
    private val from: (() -> Rect?)?,
    private val less: () -> Float,
    takes: () -> Boolean,
) : Surface() {
    var takes by mutableStateOf(takes)
    val box = Animatable(Rect.Zero, Rect.VectorConverter)
    val broad = Animatable(0f)
    val lights = mutableStateListOf<Light>()
    private val arrives = Animatable(goal())
    private var button: Rect? = null

    override fun onAttach() {
        super.onAttach()
        coroutineScope.launch {
            snapshotFlow { takes() }
                .collect {
                    if (it) delegate(finger)
                    // Without this node what lies in a sheet would lose the finger that moves it.
                    else if (from == null) finger.resetPointerInputHandler() else undelegate(finger)
                }
        }
        coroutineScope.launch {
            snapshotFlow { goal() }.first { it == 1f }
            arrives.animateTo(1f, calm())
        }
        coroutineScope.launch {
            // While it opens, because the renderer keeps a box that is read for the way back.
            withFrameNanos {}
            button = from?.invoke()
        }
    }

    /** How far each edge of glass of [size] is from rest by all of these. */
    fun moved(size: Size): Rect {
        val wide = LARGER / 2 * (1 - arrives.value) * size.width
        val tall = LARGER / 2 * (1 - arrives.value) * size.height
        val moved = box.value.run { Rect(left - wide, top - tall, right + wide, bottom + tall) }
        val less = less()
        if (less == 0f) return moved
        val (x, y) = hung().pivot
        return moved.run {
            Rect(
                left + less * x,
                top + less * y,
                right - less * (size.width - x),
                bottom - less * (size.height - y),
            )
        }
    }

    // It only watches, so what lies on the glass and a scroll get the finger as before.
    private val finger =
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                    if (!takes()) return@awaitEachGesture
                    val size = size.toSize()
                    val answer = answer(size / density)
                    val light = Light(down.position)
                    lights += light
                    broad.go(answer.broad, comes)
                    light.strength.go(answer.local, comes)
                    val menu = from?.let { hung() }
                    val height = Animatable(0f)
                    val follows = Job(coroutineScope.coroutineContext.job)
                    var at = down.position
                    var spreads = false
                    try {
                        while (true) {
                            light.at =
                                Offset(
                                    at.x.coerceIn(0f, size.width),
                                    at.y.coerceIn(0f, size.height),
                                )
                            val travel = at - down.position
                            val inside = light.at - down.position
                            if (menu == null) answer.go(answer.edges(size, travel, inside, density))
                            else if (
                                coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor !=
                                    0f
                            )
                                coroutineScope.launch(follows) {
                                    height.animateTo(travel.y, evens) {
                                        answer.go(
                                            answer.edges(menu, travel, inside, density, velocity)
                                        )
                                    }
                                }
                            if (!spreads && travel.getDistance() > far.toPx()) {
                                spreads = true
                                spread(light, answer.local / 2, scale = 2f)
                            }
                            val now = awaitPointerEvent(PointerEventPass.Initial).changes
                            at = now.find { it.id == down.id && it.pressed }?.position ?: break
                        }
                    } finally {
                        follows.cancel()
                        answer.go(Rect.Zero, answer.free)
                        val fades = broad.go(0f, leaves)
                        val ends = spread(light, 0f, scale = 4f)
                        coroutineScope
                            .launch { joinAll(fades, ends) }
                            .invokeOnCompletion { lights -= light }
                    }
                }
            }
        )

    private fun hung(): Hung {
        val lies = requireLayoutCoordinates()
        val own = lies.boundsInWindow(clipBounds = false)
        return Hung(own, button ?: own, lies.findRootCoordinates().size.height / 2f)
    }

    private fun Answer.go(edges: Rect, spring: SpringSpec<Rect> = held) = coroutineScope.launch {
        box.move(edges, spring, pushed(box.velocity, box.targetValue, edges, spring))
    }

    private fun Animatable<Float, *>.go(goal: Float, spring: SpringSpec<Float>) =
        coroutineScope.launch {
            move(goal, spring)
        }

    // Compose shows a start from rest in the first frame, so a lift before the second one would
    // find no speed. On the way it keeps value, speed and time (TouchTest).
    private suspend fun <T, V : AnimationVector> Animatable<T, V>.move(
        goal: T,
        spring: SpringSpec<T>,
        speed: T = velocity,
    ) {
        val rests = velocity == Animatable(value, typeConverter).velocity
        val run = (RUN / requireView().display.refreshRate).seconds.inWholeNanoseconds
        animateTo(goal, if (rests) Ahead(spring, run) else spring, speed)
    }

    /** The job is done when the light has its [strength], which is sooner than its [scale]. */
    private fun spread(light: Light, strength: Float, scale: Float): Job {
        light.scale.go(scale, leaves)
        return light.strength.go(strength, leaves)
    }
}

/**
 * How far each edge of glass of [size] goes when a finger has made this [travel], of which it did
 * the part [inside] the glass. All but [density] is in pixels.
 */
internal fun Answer.edges(size: Size, travel: Offset, inside: Offset, density: Float): Rect {
    val (x, y) = pulled(travel, inside, density)
    val grown = lift * density / size.maxDimension
    val wide = size.width * (grown + x - y) / 2
    val tall = size.height * (grown + y - x) / 2
    return Rect(-wide, -tall, wide, tall)
        .translate(sign(travel.x) * x * size.width, sign(travel.y) * y * size.height)
}

/** The same of a [menu], about its pivot, while the finger goes down or up at this [speed]. */
internal fun Answer.edges(
    menu: Hung,
    travel: Offset,
    inside: Offset,
    density: Float,
    speed: Float,
): Rect {
    val (x, y) = pulled(travel, inside, density)
    val (width, height) = menu.box.size
    val pulse = speed / FULL
    val wide = (LOWEST..HIGHEST).soft((1 + x - y) * (1 - menu.side * NARROWER * pulse / width))
    val tall = (LOWEST..HIGHEST).soft((1 + y - x) * (1 + menu.side * TALLER * pulse / height))
    val across = sign(travel.x) * x * width
    val down = sign(travel.y) * y * height + MOVES * TALLER * pulse
    val left = menu.pivot.x + wide * (across - menu.pivot.x)
    val top = menu.pivot.y + tall * (down - menu.pivot.y)
    return Rect(left, top, left + width * (wide - 1), top + height * (tall - 1))
}

/** How much longer than at rest a [travel] makes glass across and down. */
private fun Answer.pulled(travel: Offset, inside: Offset, density: Float): Offset {
    fun share(all: Float, inside: Float, within: Float) =
        (abs(all) - (1 - within) * abs(inside)) / (pull * density)
    return Offset(share(travel.x, inside.x, within.x), share(travel.y, inside.y, within.y))
}

/**
 * The [speed] of the edges on a [spring] after a new goal, [to], in place of the last one, [from].
 */
internal fun Answer.pushed(speed: Rect, from: Rect, to: Rect, spring: SpringSpec<Rect>): Rect {
    val by = push * spring.stiffness
    return Rect(
        speed.left + by * (to.left - from.left),
        speed.top + by * (to.top - from.top),
        speed.right + by * (to.right - from.right),
        speed.bottom + by * (to.bottom - from.bottom),
    )
}
