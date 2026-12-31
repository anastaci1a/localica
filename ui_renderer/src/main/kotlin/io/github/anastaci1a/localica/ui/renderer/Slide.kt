package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.AnimationConstants
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Motion
import kotlin.math.abs
import kotlin.math.sign

/** After this many milliseconds without an event a finger rests, as in Compose. */
private const val RESTS = 40

/** So much of the last speed of a finger counts at the lift from a scroll bar, in iOS. */
private const val LAST = 0.2f

// In milliseconds.
private const val SECOND = 1000

/** So many milliseconds after a list has moved a finger still means the list. */
private const val AGAIN = 400L

/** For so many seconds a sheet that is let go counts as going on. */
private const val ON = 0.099f

/** A finger this fast, in dp in a second, has thrown a sheet. */
private const val THROWN = 1000

/** How much of its way a thing follows a finger at first, past its place or its end. */
private const val FOLLOWS = 0.55f

/** The last moves of a finger after this [change], which may be its lift. */
internal fun List<Pair<Long, Float>>.with(change: PointerInputChange) =
    if (change.pressed) drop(1) + (change.uptimeMillis to change.position.y) else this

/**
 * How fast a finger leaves a scroll bar at the time [now], in pixels a second, by the times and
 * places of its last three [moves]. A move is one event, as in iOS, without its history.
 */
internal fun leaves(moves: List<Pair<Long, Float>>, now: Long): Float {
    if (now - moves.last().first > RESTS) return 0f
    val (before, last) =
        moves.zipWithNext { (was, from), (time, to) ->
            if (time - was < 1) 0f else (to - from) / (time - was)
        }
    return (LAST * last + (1 - LAST) * before) * SECOND
}

/** How far past its end a finger that has gone [way] further takes what [gives] at most so much. */
internal fun followed(way: Float, gives: Float) = gives * way / (abs(way) + gives / FOLLOWS)

/** How far the finger has gone that has taken it so far [by] its end. */
internal fun led(by: Float, gives: Float) =
    // A fling may take it further than a finger can.
    gives / FOLLOWS * by / maxOf(gives - abs(by), 1f)

/** Where a thing is that a finger can slide away, and whether a finger is on it. */
internal class Slide {
    var touched by mutableStateOf(false)

    /** How far it is from its place. */
    var by by mutableStateOf(Offset.Zero)
    var speed = Offset.Zero

    /** Where it goes if it leaves now: on in the direction it was sent, or nowhere. */
    var away = Offset.Zero

    // The frame up to which it went on. One that turns round goes on from there.
    private var last = AnimationConstants.UnspecifiedTime

    /** A finger has it from here on. */
    fun hold() {
        touched = true
        last = AnimationConstants.UnspecifiedTime
    }

    /** Goes on without a finger until it is so far from its place as the [goal]. */
    suspend fun goOn(goal: Offset, movement: FiniteAnimationSpec<Offset>) {
        val now = Offset.VectorConverter.convertToVector(speed)
        AnimationState(Offset.VectorConverter, by, now, last).animateTo(
            goal,
            movement,
            sequentialAnimation = true,
        ) {
            by = value
            speed = velocity
            last = lastFrameTimeNanos
        }
        last = AnimationConstants.UnspecifiedTime
    }
}

/** Notes where [slide] was until [now]. The place of a lift would count as a stop. */
private fun VelocityTracker.follow(slide: Slide, now: PointerInputChange) {
    addPosition(now.previousUptimeMillis, slide.by)
    if (now.uptimeMillis - now.previousUptimeMillis > RESTS) resetTracking()
}

/**
 * Moves [slide] with the first finger, from the touch slop on, down or to a side. [onSent] hears
 * that it was let go: fast, in the direction it has come, or slowly, at least as far as [enough]
 * from its place. What lies in it gets a tap, and nothing of a slide.
 */
internal fun Modifier.slides(slide: Slide, enough: Dp, onSent: () -> Unit): Modifier =
    pointerInput(enough) {
        awaitEachGesture {
            val finger = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial).id
            val from = slide.by
            val tracker = VelocityTracker()
            var way = Offset.Zero
            var start = Offset.Zero
            var across = false
            var held = false
            var taken = false
            slide.hold()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    tracker.follow(slide, event.changes.first())
                    // Taken away by the system, which says so with a lift: RendererTest.
                    taken = event.changes.any { it.isConsumed }
                    way += event.changes.find { it.id == finger }?.positionChange() ?: Offset.Zero
                    if (!held) {
                        across = abs(way.x) > abs(way.y)
                        // At the slop itself too, or the list in it would start there first.
                        val share = viewConfiguration.touchSlop / way.getDistance()
                        held = share <= 1
                        start = way * minOf(share, 1f)
                    }
                    val moved = way - start
                    slide.by =
                        if (across) from.copy(x = from.x + moved.x)
                        else from.copy(y = maxOf(from.y + moved.y, 0f))
                    // Those of every finger, or another one could tap what lies in it. The way up
                    // is left to the list, or the end of a long one is out of reach.
                    if (held && slide.by != Offset.Zero) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
                val (x, y) = tracker.calculateVelocity()
                slide.speed = Offset(x, y)
                val fast = slide.speed.getDistance() >= viewConfiguration.minimumFlingVelocity
                // Only the way it goes counts: it may have been caught aside.
                val gone = if (across) slide.by.copy(y = 0f) else slide.by.copy(x = 0f)
                val sent =
                    if (fast) x * gone.x + y * gone.y > 0 else gone.getDistance() >= enough.toPx()
                if (held && !taken && sent) {
                    // On from where it is, which may be further away than it is long.
                    val on = Offset(size.width * gone.x.sign, size.height * gone.y.sign)
                    slide.away = slide.by + on
                    onSent()
                }
            } finally {
                slide.touched = false
            }
        }
    }

/**
 * Whether a sheet closes that is let go so far [by] its place at a [speed] in a second. It is so
 * [tall]. All is in dp.
 */
internal fun leaves(by: Float, speed: Float, tall: Float): Boolean =
    by + ON * speed > tall / 2 || speed >= THROWN

/**
 * Moves the [slide] of a sheet, up and down. A finger leads the sheet itself, or a list in it that
 * is at its top. Above its place the sheet gives as [low] says. It [rests] from the start or comes
 * from below.
 */
internal class Sliding(
    private val density: Density,
    private val low: Low,
    private val rests: Boolean,
) : NestedScrollConnection {
    private val gives = with(density) { low.gives.toPx() }
    val slide = Slide()

    // How far it is to below the window, and 0 before the sheet is laid out.
    private var way by mutableFloatStateOf(0f)

    /** Where the sheet is. No spring takes it higher than a finger can. */
    fun at() = slide.by.copy(y = maxOf(slide.by.y, -gives))

    /** How much of its way it has come. */
    fun come() = (1 - slide.by.y / way).coerceIn(0f, 1f)

    private var tall = 0

    // How far this finger has moved the list. Without end if it still means the list.
    private var moved = 0f
    private var dragged = false

    // The times of the last event and of the last move of the list.
    private var now = 0L
    private var last = -AGAIN

    private fun lies(size: IntSize) {
        tall = size.height
        val gone = tall + with(density) { low.gap.toPx() }
        if (way == 0f && !rests) slide.by = Offset(0f, gone)
        way = gone
    }

    /**
     * Moves the sheet while no finger does, back to its place or, if it [leaves], below the window,
     * and then tells [onGone].
     */
    @Composable
    fun Goes(leaves: Boolean, motion: Motion, onGone: () -> Unit) {
        val still = slide.touched || way == 0f
        LaunchedEffect(still, leaves) {
            if (still) return@LaunchedEffect
            val fast = abs(slide.speed.y) >= THROWN * density.density
            slide.goOn(Offset(0f, if (leaves) way else 0f), motion.slide(fast))
            if (leaves) onGone()
        }
    }

    private val drags = DraggableState(::move)

    private fun move(by: Float) {
        if (!slide.touched) return
        dragged = true
        val at = slide.by.y
        val to = by + if (at < 0) led(at, gives) else at
        slide.by = Offset(0f, if (to < 0) followed(to, gives) else to)
    }

    private fun leads(source: NestedScrollSource) =
        slide.touched && source == NestedScrollSource.UserInput

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val at = slide.by.y
        if (!leads(source) || at == 0f) return Offset.Zero
        // What is left at its place is the list's.
        val y = if (at > 0) maxOf(available.y, -at) else available.y
        move(y)
        return Offset(0f, y)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val leads = leads(source)
        if (leads) moved += consumed.y
        if (leads && consumed.y != 0f) last = now
        if (!leads || available.y <= 0 || moved >= 1) return Offset.Zero
        move(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity) =
        if (slide.by.y == 0f) Velocity.Zero else available

    /** The box of the sheet. Where a finger [leads] it, [onSent] hears that it sent it away. */
    fun Modifier.led(leads: Boolean, onSent: () -> Unit): Modifier {
        val box = onSizeChanged(::lies)
        if (!leads) return box
        return box.pointerInput(this@Sliding) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                    val tracker = VelocityTracker()
                    val again = down.uptimeMillis - last < AGAIN && slide.by.y == 0f
                    moved = if (again) Float.POSITIVE_INFINITY else 0f
                    dragged = false
                    slide.hold()
                    var taken: Boolean
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val finger = event.changes.first { it.id == down.id }
                            tracker.follow(slide, finger)
                            now = finger.uptimeMillis
                            // By the system, which says so with a lift: RendererTest.
                            taken = finger.isConsumed
                        } while (finger.pressed)
                    } finally {
                        slide.speed = Offset(0f, tracker.calculateVelocity().y)
                        slide.touched = false
                    }
                    val (_, by) = slide.by / density
                    val sent = leaves(by, slide.speed.y / density, tall / density)
                    if (dragged && !taken && sent) onSent()
                }
            }
            .nestedScroll(this@Sliding)
            .draggable(drags, Orientation.Vertical)
    }
}
