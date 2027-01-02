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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Window
import kotlin.math.abs
import kotlin.math.roundToInt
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
            // Compose gives it one more frame before a finger stops it:
            // aSheetIsAtRestFromTheStartOrComesAndIsCaught.
            if (touched) return@animateTo
            by = value
            speed = velocity
            last = lastFrameTimeNanos
        }
        last = AnimationConstants.UnspecifiedTime
    }
}

/** Notes what a [finger] did. The lift of another only tells how long it rests or is gone. */
private fun VelocityTracker.follow(finger: PointerId, event: PointerEvent) =
    event.changes.filter { it.id == finger || !it.pressed }.forEach { addPointerInputChange(it) }

/** What of this goes the way that a slide has taken. */
private fun Offset.along(across: Boolean) = if (across) copy(y = 0f) else copy(x = 0f)

/**
 * Moves [slide] with the first finger, from the touch slop on, down or to a side. [onSent] hears
 * that it was let go: fast, in the direction it has come, or slowly, at least as far as [enough]
 * from its place. What lies in it gets a tap, and nothing of a slide.
 */
internal fun Modifier.slides(slide: Slide, enough: Dp, onSent: () -> Unit): Modifier =
    pointerInput(enough) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            val from = slide.by
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            var way = Offset.Zero
            var start = Offset.Zero
            var across = false
            var held = false
            var taken = false
            slide.hold()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    tracker.follow(down.id, event)
                    // Taken away by the system, which says so with a lift:
                    // aNoticeComesBackFromAShortSlideAndDoesNotGoUp.
                    taken = event.changes.any { it.isConsumed }
                    way += event.changes.find { it.id == down.id }?.positionChange() ?: Offset.Zero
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
                // Only the way it goes counts: it may have been caught aside.
                val gone = slide.by.along(across)
                val (x, y) = tracker.calculateVelocity()
                // It is as fast as the finger, unless it does not follow.
                val follows = held && gone != Offset.Zero
                slide.speed = if (follows) Offset(x, y).along(across) else Offset.Zero
                val fast = slide.speed.getDistance() >= viewConfiguration.minimumFlingVelocity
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
 * Which of its [stops], from the highest down, a sheet goes to that is let go at [by] at a [speed]
 * in a second. From [thrown] on it is one further on that way, or the last.
 */
internal fun goes(by: Float, speed: Float, thrown: Float, stops: List<Float>): Float {
    val on = stops.filter { (it - by) * speed > 0 }
    val last = if (speed < 0) stops.first() else stops.last()
    val open = if (abs(speed) < thrown) stops else on.ifEmpty { listOf(last) }
    return open.minBy { abs(by + ON * speed - it) }
}

/** Whether what this shows is higher than [most], or than the room it has. */
internal fun LazyGridState.exceeds(most: Float): Boolean = layoutInfo.run {
    val end = visibleItemsInfo.maxOfOrNull { it.offset.y + it.size.height } ?: return false
    canScrollBackward ||
        visibleItemsInfo.last().index < totalItemsCount - 1 ||
        end + afterContentPadding > minOf(viewportEndOffset.toFloat(), most + viewportStartOffset)
}

/**
 * Moves the [slide] of a sheet, up and down, which lies as [low] says in this [window]. Its place
 * is the lower stop. If its [list] exceeds that, it grows on its way to a higher one. All of its
 * way above its place is its height, also past the highest stop. A finger leads the sheet itself,
 * or a list that is at its top. It [rests] from the start or comes from below.
 */
internal class Sliding(
    private val density: Density,
    private val low: Low,
    private val window: Window,
    private val rests: Boolean,
) : NestedScrollConnection {
    /** How high it is at the lower stop, at most. */
    val most = with(density) { low.most.toPx() }
    private val thrown = THROWN * density.density
    private val edge = with(density) { low.gap.toPx() }
    val slide = Slide()

    /** What scrolls in it, once that is there. */
    var list by mutableStateOf<LazyGridState?>(null)

    // How far it is to below the window, and 0 before the sheet is laid out.
    private var way by mutableFloatStateOf(0f)

    // The higher stop, or the lower one, 0, without another. And the one where it goes by itself.
    private var top by mutableFloatStateOf(0f)
    private var goal by mutableFloatStateOf(0f)

    // How far its top is drawn above the bottom of the window at the lower stop.
    private val stands
        get() = (way - edge) * (1 - low.gap * 2 / window.size.width) + edge

    // Past the highest stop it gives as far as the window has room there, as in iOS.
    private val gives
        get() =
            with(density) {
                val high = if (top < 0) low.tall.toPx() else way - edge
                val free = (window.size.height - window.top).toPx() - high
                free.coerceIn(0f, low.gives.toPx())
            }

    private fun share(at: Float) = if (top == 0f) 0f else (at / top).coerceIn(0f, 1f)

    /** How much of the way to the higher stop it has grown, or will have once it is let go. */
    val grown
        get() = share(if (slide.touched) slide.by.y else goal)

    /** How far it is from the edges of the window. */
    val gap
        get() = low.gap * (1 - share(slide.by.y))

    /** Laid out as wide as the window, it is drawn so much smaller that the gaps are free. */
    val scale
        get() = 1 - gap * 2 / window.size.width

    /**
     * The room it has in [all] of the window: at its place what its content needs, and above that
     * its height. No spring makes it higher than a finger can.
     */
    fun room(all: Constraints): Constraints {
        val by = slide.by.y
        if (by >= 0)
            return all.copy(minHeight = 0, maxHeight = minOf(most.roundToInt(), all.maxHeight))
        val drawn = stands - maxOf(by, top) - with(density) { gap.toPx() }
        val high = drawn / scale + (top - by).coerceIn(0f, gives)
        return all.copy(minHeight = high.roundToInt(), maxHeight = high.roundToInt())
    }

    /** How far the sheet is below its place. */
    val at
        get() = Offset(0f, maxOf(slide.by.y, 0f)) / scale

    /** How much of its way it has come. */
    val come
        get() = (1 - slide.by.y / way).coerceIn(0f, 1f)

    // How far this finger has moved the list. Without end if it still means the list.
    private var moved = 0f
    private var dragged = false

    // The times of the last event and of the last move of the list.
    private var now = 0L
    private var last = -AGAIN

    /**
     * Moves the sheet while no finger does, to a stop or, if it [leaves], below the window, and
     * then tells [onGone].
     */
    @Composable
    fun Goes(leaves: Boolean, motion: Motion, onGone: () -> Unit) {
        val still = slide.touched || way == 0f
        val higher by
            remember(this) {
                derivedStateOf {
                    val less = with(density) { minOf(stands - low.tall.toPx(), 0f) }
                    if (list?.exceeds(most) == true) less else 0f
                }
            }
        LaunchedEffect(still, leaves, higher) {
            if (still) return@LaunchedEffect
            top = minOf(top, higher)
            goal = if (leaves) way else goes(goal, speed = 0f, thrown, listOf(higher, 0f))
            slide.goOn(Offset(0f, goal), motion.slide(abs(slide.speed.y) >= thrown))
            // Not before, or a sheet whose content got shorter would jump.
            top = higher
            if (leaves) onGone()
        }
    }

    private val drags = DraggableState {
        // Not through the list, so it means the sheet.
        moved = 0f
        move(it)
    }

    private fun move(by: Float) {
        if (!slide.touched) return
        dragged = true
        val at = slide.by.y - top
        // A finger on it goes further in its own pixels than in those of the window.
        val to = by * scale + if (at < 0) led(at, gives) else at
        slide.by = Offset(0f, top + if (to < 0) followed(to, gives) else to)
    }

    /** Whether the way and the speed of this finger are the list's. */
    private val lists
        get() = slide.by.y == top || moved >= 1

    private fun leads(source: NestedScrollSource) =
        slide.touched && source == NestedScrollSource.UserInput

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!leads(source) || lists) return Offset.Zero
        val left = (top - slide.by.y) / scale
        move(available.y)
        // What is left at the stop is the list's.
        val over = left <= 0 && available.y <= left
        if (over) slide.by = Offset(0f, top)
        return Offset(0f, if (over) left else available.y)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val leads = leads(source)
        if (leads) moved += consumed.y
        if (leads && consumed.y != 0f) last = now
        // What is too short to scroll leads it up too, if it gives.
        val short = gives > 0 && list?.run { canScrollForward || canScrollBackward } == false
        val pulls = available.y > 0 || short
        if (!leads || !pulls || moved >= 1) return Offset.Zero
        move(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity) = if (lists) Velocity.Zero else available

    /** Lets it go on from this [speed] of a finger, and says whether that is below the window. */
    private fun lift(speed: Float): Boolean {
        // Past the highest stop it is as much slower than the finger as its way is shorter.
        val left = 1 + minOf(slide.by.y - top, 0f) / gives
        val share = if (left < 1) FOLLOWS * left else 1f
        slide.speed = Offset(0f, if (lists || !dragged) 0f else speed * share)
        val stop = goes(slide.by.y, slide.speed.y, thrown, listOf(top, 0f, way))
        // Until the app takes it away it is on its way to the lower stop.
        goal = minOf(stop, 0f)
        return stop == way
    }

    /** The box of the sheet. Where a finger [leads] it, [onSent] hears that it sent it away. */
    fun Modifier.led(leads: Boolean, onSent: () -> Unit): Modifier {
        val box = onSizeChanged {
            // Above its place its height is not that of its content.
            if (slide.by.y < 0) return@onSizeChanged
            val gone = it.height + edge
            if (way == 0f && !rests) slide.by = Offset(0f, gone)
            way = gone
        }
        if (!leads) return box
        return box.pointerInput(this@Sliding) {
                while (true) {
                    val tracker = VelocityTracker()
                    var taken = false
                    try {
                        awaitPointerEventScope {
                            val down =
                                awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                            tracker.addPointerInputChange(down)
                            val again = down.uptimeMillis - last < AGAIN
                            val means = again || list?.canScrollBackward == true
                            val still = slide.by.y == 0f || slide.by.y == top
                            moved = if (means && still) Float.POSITIVE_INFINITY else 0f
                            dragged = false
                            slide.hold()
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val finger = event.changes.first { it.id == down.id }
                                tracker.addPointerInputChange(finger)
                                now = finger.uptimeMillis
                                // By the system, which says so with a lift:
                                // aNoticeComesBackFromAShortSlideAndDoesNotGoUp.
                                taken = finger.isConsumed
                            } while (finger.pressed)
                        }
                        // Only out here Compose has told a drag the last move, which may come
                        // together with the lift.
                        val sent = lift(tracker.calculateVelocity().y)
                        if (dragged && !taken && sent) onSent()
                    } finally {
                        slide.touched = false
                    }
                }
            }
            .nestedScroll(this@Sliding)
            .draggable(drags, Orientation.Vertical)
    }
}
