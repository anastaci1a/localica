package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.PI
import kotlin.math.pow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_flight.md.

private class Pull(val damping: Float, val response: Float)

private val leaves = Pull(damping = 0.75f, response = 0.35f)
private val returns = Pull(damping = 0.8f, response = 0.49f)
private val kicks = Pull(damping = 1f, response = 0.14f)
private val melts = Pull(damping = 1f, response = 0.07f)
private val sets = Pull(damping = 1f, response = 0.42f)
private val zooms = Pull(damping = 1f, response = 0.21f)
private val settles = Pull(damping = 0.8f, response = 0.315f)
private val flattens = Pull(damping = 1f, response = 0.28f)
private val rises = Pull(damping = 0.8f, response = 0.3f)
private val lifts = Pull(damping = 0.6f, response = 0.4f)
private val fades = Pull(damping = 1f, response = 0.2f)

// How far the two pieces run into each other, in dp, and how little of that is seen no more.
private const val MELT = 20f
private const val SET = 1 / 9f

// The length in dp that is seen no more, and what share that is of the longest way.
private const val NOTHING = 0.001f
private const val NO_SHARE = NOTHING / 250

// When a flight takes its next steps, in nanoseconds.
internal const val MILLIS = 1_000_000L
private const val THEN = 80 * MILLIS
private const val SOON = 96 * MILLIS
private const val LATER = 112 * MILLIS
private const val LAST = 224 * MILLIS

// The way a menu is kicked, in dp, and the heights between which that grows from its least share.
private const val KICK = 80
private const val LEAST = 0.5f
private const val LOW = 60
private const val HIGH = 200

// How large the button is when it goes, how far it goes to the middle of the menu, and how much of
// its height the menu begins with.
private const val DROP = 0.25f
private const val FOLLOWS = 0.25f
private const val BEGINS = 0.5f

// How wide the blur of what is weak is at most, and that of a full zoom, in dp.
internal const val SOFT = 4f

// The full zoom of a menu, and the heights in dp between which that shrinks.
private const val LARGE = 1.65f
private const val SMALL = 1.2f
private const val SHORT = 215
private const val TALL = 520

// How much a flight from rest begins with of the glass of either piece.
private const val NEW = 0f

// How high and how far the lens over a flight goes to, in dp, for a piece whose shorter side is as
// long as the second. It is less for a shorter one.
internal const val LENS = 75f
private const val WHOLE = 250f

// How high that lens is when a menu begins to open, and what is seen no more of it.
private const val STARTS = 20f
private const val FLAT = 0.0025f

// The size of a button that is not there, in dp.
private const val NONE = 10

// How large and how opaque the menu of a row is where that lies.
private const val PILL = 0.4f
private const val CLEAR = 0.02f

// Up to where on the way the button is the stronger one, and where one without glass is whole.
private const val LEADS = 0.5f
private const val PLAIN = 0.65f

/** A number that keeps its value and its speed when its goal changes. It ends [rest] from that. */
private class Lane(private var from: Float, private val rest: Float) {
    private var goal = from
    private var speed = 0f
    private var since = 0L
    private var spring = FloatSpringSpec(visibilityThreshold = rest)

    val ends
        get() = since + spring.getDurationNanos(from, goal, speed)

    fun at(time: Long) = spring.getValueFromNanos(time - since, from, goal, speed)

    fun go(to: Float, on: Pull, time: Long) {
        val now = at(time)
        speed = spring.getVelocityFromNanos(time - since, from, goal, speed)
        from = now
        goal = to
        since = time
        spring = FloatSpringSpec(on.damping, (2 * PI.toFloat() / on.response).pow(2), rest)
    }
}

/**
 * Where a flight is: how far on its [way] from the button to the menu, the [corner] of the menu as
 * a share of its width, how far the menu is [kicked] and the button is [pushed] down, how far the
 * two [melt] into each other, all three in dp, and the share of the full [zoom]. How much of the
 * glass is [asMenu] and [asButton], and how [high] and how [far] the lens over both bends, in dp.
 * The menu of a row has only its [way] and how far that is [lifted]. The picture on top of all is
 * as strong as [above].
 */
internal data class Moment(
    val way: Float,
    val corner: Float,
    val kicked: Float,
    val pushed: Float,
    val melt: Float,
    val zoom: Float,
    val asMenu: Float,
    val asButton: Float,
    val high: Float,
    val far: Float,
    val lifted: Float,
    val above: Float,
)

/**
 * The flight of a menu out of its button and back. It starts so far on its [way], with a [corner]
 * that is a share of the width of the menu, under a lens so [high]. Times are in nanoseconds.
 */
internal class Flight(way: Float, corner: Float, high: Float = 0f) {
    private val way = Lane(way, NO_SHARE)
    private val corner = Lane(corner, NO_SHARE)
    private val kicked = Lane(from = 0f, NOTHING)
    private val pushed = Lane(from = 0f, NOTHING)
    private val melt = Lane(from = 0f, SET)
    private val zoom = Lane(from = 0f, NO_SHARE)
    private val asMenu = Lane(NEW, NO_SHARE)
    private val asButton = Lane(NEW, NO_SHARE)
    private val high = Lane(high, FLAT)
    private val far = Lane(from = 0f, FLAT)
    private val lifted = Lane(way, NO_SHARE)
    private val above = Lane(from = 1f, NO_SHARE)
    private val lanes =
        listOf(
            this.way,
            this.corner,
            kicked,
            pushed,
            melt,
            zoom,
            asMenu,
            asButton,
            this.high,
            far,
            lifted,
            above,
        )
    private var steps = emptyList<Pair<Long, (Long) -> Unit>>()

    /**
     * Goes to a menu with this [round] corner, as a share of its width, after a [kick] in dp, under
     * a lens that gets so [strong].
     */
    fun open(time: Long, round: Float, kick: Float, strong: Float) =
        go(
            time,
            0L to
                { now ->
                    way.go(to = 1f, leaves, now)
                    above.go(to = 1f, fades, now)
                    corner.go(to = 1f, leaves, now)
                    kicked.go(kick, kicks, now)
                    melt.go(MELT, melts, now)
                    zoom.go(to = 1f, zooms, now)
                    asMenu.go(to = 1f, leaves, now)
                    asButton.go(to = 0f, leaves, now)
                    bend(strong, leaves, now)
                },
            THEN to
                { now ->
                    corner.go(round, leaves, now)
                    kicked.go(to = 0f, leaves, now)
                },
            SOON to
                { now ->
                    zoom.go(to = 0f, settles, now)
                    bend(strong = 0f, sets, now)
                },
            LAST to { now -> melt.go(to = 0f, sets, now) },
        )

    /** Goes back into the button after a [kick] in dp, under a lens that gets so [strong]. */
    fun close(time: Long, kick: Float, strong: Float) =
        go(
            time,
            0L to
                { now ->
                    way.go(to = 0f, returns, now)
                    above.go(to = 0f, fades, now)
                    corner.go(to = 0.5f, returns, now)
                    kicked.go(kick, kicks, now)
                    pushed.go(-kick / 2, returns, now)
                    melt.go(MELT, melts, now)
                    zoom.go(to = 1f, zooms, now)
                    asMenu.go(to = 0f, returns, now)
                    asButton.go(to = 1f, returns, now)
                    bend(strong, returns, now)
                },
            THEN to
                { now ->
                    kicked.go(to = 0f, returns, now)
                    melt.go(to = 0f, sets, now)
                    zoom.go(to = 0f, settles, now)
                    bend(strong = 0f, flattens, now)
                },
            LATER to { now -> pushed.go(to = 0f, returns, now) },
        )

    /** Goes from behind a row to the menu that is [open], or back, and lifts the row meanwhile. */
    fun hold(time: Long, open: Boolean) =
        go(
            time,
            0L to
                { now ->
                    val goal = if (open) 1f else 0f
                    way.go(goal, rises, now)
                    lifted.go(goal, if (open) lifts else rises, now)
                    above.go(goal, fades, now)
                },
        )

    /** The flight at this [time], or null when it has ended. */
    fun at(time: Long): Moment? {
        val due = steps.takeWhile { it.first <= time }
        steps = steps.drop(due.size)
        for ((at, step) in due) step(at)
        if (steps.isEmpty() && lanes.all { it.ends <= time }) return null
        return Moment(
            way.at(time),
            corner.at(time),
            kicked.at(time),
            pushed.at(time),
            melt.at(time).takeIf { it > SET || steps.isNotEmpty() } ?: 0f,
            zoom.at(time),
            asMenu.at(time),
            asButton.at(time),
            high.at(time),
            far.at(time),
            lifted.at(time),
            above.at(time),
        )
    }

    private fun bend(strong: Float, on: Pull, time: Long) {
        high.go(strong, on, time)
        far.go(-strong, on, time)
    }

    private fun go(time: Long, vararg next: Pair<Long, (Long) -> Unit>) {
        at(time)
        steps = next.map { (after, step) -> time + after to step }
    }
}

/**
 * How far a menu of this [size] is kicked, in dp: away from its [button], so down if the middle of
 * that lies above its own.
 */
internal fun kick(size: Size, button: Rect, density: Float): Float {
    val high = (size.height / density - LOW) / (HIGH - LOW)
    val side = if (button.center.y < size.center.y) 1 else -1
    return side * KICK * high.coerceIn(LEAST, 1f)
}

/**
 * The glass for a [menu] and a [button] that rest at these sizes. A button may have no glass, and a
 * menu that opens out of that begins as none.
 */
internal fun Moment.glass(menu: Size, button: Size?, density: Float) =
    Traits(
        menu.minDimension / density to asMenu,
        if (button == null) null to 1 - way else button.minDimension / density to asButton,
    )

/** How strong the lens over a flight gets that goes to a piece of this [size], in dp. */
internal fun lens(size: Size, density: Float) =
    LENS * minOf(size.minDimension / density / WHOLE, 1f)

/**
 * How much larger than its piece is drawn what lies on each, for a menu so [high] at rest, in dp.
 */
internal fun Moment.zoomed(high: Float): Float {
    val full = lerp(LARGE, SMALL, ((high - SHORT) / (TALL - SHORT)).coerceIn(0f, 1f))
    return lerp(start = 1f, full, zoom)
}

/** One of the two pieces in flight: its [box] and its [corner] in pixels, and its [scale]. */
internal class Piece(val box: Rect, val corner: Float, val scale: Float)

private fun piece(middle: Offset, size: Size, corner: Float, scale: Float) =
    Piece(
        (size * scale).run { Rect(middle - center, this) },
        corner.coerceIn(0f, size.minDimension / 2) * scale,
        scale,
    )

/** The menu of this [size] at rest, on its way from its [button]. */
internal fun Moment.menu(size: Size, button: Rect, density: Float): Piece {
    val scale = lerp(BEGINS * button.height / size.maxDimension, stop = 1f, way)
    return piece(
        lerp(button.center, size.center, way) + Offset(0f, kicked * density * scale),
        Size(size.width, lerp(size.width, size.height, way)),
        corner * size.width,
        scale,
    )
}

/** The [button] with its [round] corner at rest, on its way into the menu of this [size]. */
internal fun Moment.button(size: Size, button: Rect, round: Float, density: Float): Piece {
    val scale = lerp(start = 1f, DROP, way)
    val drop = button.size.minDimension
    val near = lerp(button.center, size.center, FOLLOWS)
    val edge = drop * DROP / 2
    val into =
        Offset(
            near.x.coerceIn(edge, size.width - edge),
            near.y.coerceIn(edge, size.height - edge),
        )
    return piece(
        lerp(button.center, into, way) + Offset(0f, pushed * density * scale),
        lerp(button.size, Size(drop, drop), way),
        lerp(round, drop / 2, way),
        scale,
    )
}

/** The menu of this [size] with its [round] corner at rest, on its way from behind its [row]. */
internal fun Moment.held(size: Size, row: Rect, round: Float): Piece {
    val least = size.minDimension
    val pill = Size(minOf(least, row.width), minOf(least, row.height))
    return piece(
        lerp(row.center, size.center, way),
        lerp(pill, size, way),
        lerp(pill.minDimension / 2, round, way),
        lerp(PILL, stop = 1f, way),
    )
}

/** The corner of this shape at a [size], in pixels. */
private fun Shape.corner(size: Size, density: Density) =
    (createOutline(size, LayoutDirection.Ltr, density) as? Outline.Rounded)
        ?.roundRect
        ?.topLeftCornerRadius
        ?.x ?: 0f

/** Draws [what] cut to a [box] with this [corner], both so many [times] as large from its top. */
private fun DrawScope.cut(box: Rect, corner: Float, times: Float, what: DrawScope.() -> Unit) {
    val edge = Path().apply { addRoundRect(RoundRect(box, CornerRadius(corner))) }
    scale(times, box.topCenter) { clipPath(edge, block = what) }
}

/** Lets a menu of this [shape] fly out of its [source], which the glass reads while it draws. */
internal data class Flies(
    val flying: Ref<Flying>,
    val shape: Shape,
    val way: Way,
    val source: Source,
) : ModifierNodeElement<Flying>() {
    override fun create() = Flying(shape, way, source).also { flying.value = it }

    override fun update(node: Flying) {
        node.shape = shape
        node.way = way
        flying.value = node
    }
}

/** The node holds the flight, so the skin holds nothing (P2.3). */
internal class Flying(var shape: Shape, way: Way, val source: Source) :
    Modifier.Node(), LayoutAwareModifierNode {
    var way by mutableStateOf(way)

    /** Null while the menu stands. */
    var moment by mutableStateOf<Moment?>(null)
        private set

    private var flight = Flight(way = 0f, corner = 0f)
    private val has = Animatable(1f)

    /** How far its button is there, which may leave while the menu closes. */
    val formed
        get() = maxOf(has.value, 0f)

    override fun onAttach() {
        var last = way.goal()
        lands(last)
        source.leads = last == 0f
        coroutineScope.launch {
            snapshotFlow { way.goal() }
                .collectLatest { goal ->
                    val flies = goal != last
                    last = goal
                    if (flies) fly(open = goal == 1f)
                    lands(goal)
                    source.leads = goal == 0f
                    way.onRest(goal)
                }
        }
        coroutineScope.launch {
            snapshotFlow { source.way?.goal?.takeIf { way.goal() == 0f }?.invoke() ?: 1f }
                .collect { goal ->
                    // Started beside the old way, as in Forming.
                    launch {
                        source.way?.forms?.let { has.animateTo(goal, it.spring) }
                        source.way?.onRest?.invoke(goal)
                    }
                }
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        val size = coordinates.size.toSize()
        source.covered = source.stays && size.toRect().overlaps(button(size))
    }

    override fun onDetach() {
        lands(0f)
        source.leads = false
        source.fills = { IntRect.Zero }
    }

    /** From here on the menu is drawn on top alone, where it is at this [goal]. */
    private fun lands(goal: Float) {
        source.flight?.let(requireGraphicsContext()::releaseGraphicsLayer)
        source.flight = null
        source.above = goal
    }

    private suspend fun fly(open: Boolean) {
        val pace = coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (pace == 0f) {
            moment = null
            return
        }
        var begun = false
        do {
            val flies = withFrameNanos { nanos ->
                val time = (nanos / pace.toDouble()).toLong()
                if (!begun) begin(open, time)
                begun = true
                val next = flight.at(time)
                // A closed menu keeps its last moment until its button is back.
                if (next != null || open) moment = next
                if (next != null) {
                    source.leads = next.way < LEADS
                    if (source.flight != null) source.above = next.above
                    if (open && next.above > 1 - NO_SHARE) lands(1f)
                }
                next != null
            }
        } while (flies)
    }

    private fun begin(open: Boolean, time: Long) {
        if (source.flight == null) {
            source.above = 1f
            if (!open && source.floors.isNotEmpty())
                source.flight =
                    requireGraphicsContext().createGraphicsLayer().apply {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
        }
        if (source.stays) {
            if (moment == null) flight = Flight(way = if (open) 0f else 1f, corner = 0f)
            return flight.hold(time, open)
        }
        val density = requireDensity()
        val size = requireLayoutCoordinates().size.toSize()
        val round = shape.corner(size, density) / size.width
        if (moment == null)
            flight = if (open) Flight(way = 0f, corner = 0.5f, STARTS) else Flight(way = 1f, round)
        val button = button(size)
        val kick = kick(size, button, density.density)
        val strong = lens(if (open) size else button.size, density.density)
        if (open) flight.open(time, round, kick, strong) else flight.close(time, kick, strong)
    }

    /**
     * This frame, of a menu whose size at rest is [size] and whose edges a finger has [moved]. Its
     * button is [plain] if that has no glass.
     */
    fun Density.flown(size: Size, moved: Rect, plain: Boolean): Frame? = moment?.let {
        if (source.stays) grown(it, size, moved) else flown(it, size, moved, plain)
    }

    private fun Density.flown(now: Moment, size: Size, moved: Rect, plain: Boolean): Frame {
        val button = button(size)
        val recipe = source.recipe
        val first = now.menu(size, button, density)
        val second = now.button(size, button, recipe.shape.corner(button.size, this), density)
        val menu = first.box.moved(moved)
        val goes = second.box
        val box = menu.with(goes)
        val glass =
            Rim(
                menu.size,
                first.corner,
                away = menu.center - box.center,
                other = Rim(goes.size, second.corner, away = goes.center - box.center),
                melt = now.melt * density,
                mixed = now.glass(size, button.size.takeUnless { plain }, density),
                lens = Offset(now.high, now.far),
            )
        val tall = first.scale * menu.height / first.box.height
        val grows = Offset(menu.width / size.width, tall)
        val zoom = now.zoomed(size.height / density)
        val weak = if (plain) null else soft(SOFT * now.way * density)
        val share = (if (plain) 1 - now.way else now.asButton).coerceIn(0f, 1f) * tinted(formed)
        val blur = SOFT * maxOf(now.zoom, 0f) * density
        return Frame(glass, box, menu, grows, recipe.fill, share, blur) { words ->
            cut(menu, first.corner, zoom, words)
            val picture = source.picture ?: return@Frame
            picture.renderEffect = weak
            // Without a blur also without one more layer, for nothing on a button overlaps.
            picture.compositingStrategy = CompositingStrategy.ModulateAlpha
            picture.alpha =
                ((1 - now.way) / if (plain) PLAIN else 1f).coerceIn(0f, 1f) * minOf(formed, 1f)
            val corner = goes.topCenter - Offset(button.width / 2 * second.scale, 0f)
            cut(goes, second.corner, zoom) {
                placed(corner, Offset(second.scale, second.scale)) { drawLayer(picture) }
            }
        }
    }

    /** The frame of a menu that grows from behind its row. */
    private fun Density.grown(now: Moment, size: Size, moved: Rect): Frame {
        val piece = now.held(size, button(size), shape.corner(size, this))
        val box = piece.box.moved(moved)
        val glass = Rim(piece.box.size / piece.scale, piece.corner / piece.scale)
        val grows = glass.grows(box)
        val blur = SOFT * maxOf(1 - now.way, 0f) * piece.scale * density
        val opacity = lerp(CLEAR, stop = 1f, now.way).coerceIn(0f, 1f)
        return Frame(glass, box, box, grows, fill = null, share = 1f, blur, opacity) { words ->
            cut(box, piece.corner, times = 1f) {
                translate((box.width - size.width * grows.x) / 2, 0f, words)
            }
        }
    }

    /**
     * The box of the button from the corner of the menu of this [size], in whose middle it ends.
     */
    fun button(size: Size): Rect =
        way.other()?.translate(-requireLayoutCoordinates().positionInWindow())
            ?: Rect(size.center, NONE / 2 * requireDensity().density)
}
