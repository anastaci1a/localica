package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Slides
import io.github.anastaci1a.localica.ui.spec.Id
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What a finger can choose: [touches] hears that it is on it, and a lift there [does] it. In what
 * holds it, it [lies] there.
 */
internal class Goal(val touches: MutableInteractionSource = MutableInteractionSource()) {
    var does: () -> Unit = {}
    lateinit var place: LayoutCoordinates
    var lies by mutableStateOf(Rect.Zero)
}

/**
 * What one finger can choose among in what opened, as the skin says how it [slides], and which of
 * it the finger is on, if any. What it chose stays lit on [scope], and it can feel a [tick]. See
 * docs/opening.md.
 */
internal class Goals(
    var slides: Slides,
    private val scope: CoroutineScope,
    private val tick: () -> Unit,
) {
    private val all = mutableSetOf<Goal>()
    lateinit var box: LayoutCoordinates
    private var begun: PointerId? = null
    private var on: Goal? = null
    private var press = PressInteraction.Press(Offset.Zero)
    private var ticks = false
    private var ticked = 0L
    private var lit by mutableStateOf<Goal?>(null)

    /** Where the one lies that is lit, by a finger or a key. */
    val shown
        get() = lit?.lies

    /** Whether they scroll. */
    var scrolls = false

    /** The finger begins to choose, on [next] or on none. */
    fun begin(next: Goal?) {
        over(next)
        ticks = next != null || slides.first
    }

    /**
     * The finger slides to [next], or to none, at [now] in ms. A new one ticks, unless that is too
     * soon after the last tick. The skin says whether the first one of a choice does.
     */
    fun reach(next: Goal?, now: Long) {
        if (next != null && next != on) {
            if (ticks && now - ticked >= APART) {
                ticked = now
                tick()
            }
            ticks = true
        }
        over(next)
    }

    /**
     * The finger is on [next], or on none. That is lit before the last one goes out, so what they
     * share never sees none between them.
     */
    private fun over(next: Goal?) {
        if (next == on) return
        val last = on
        val out = PressInteraction.Cancel(press)
        on = next
        press = PressInteraction.Press(Offset.Zero)
        next?.touches?.tryEmit(press)
        last?.touches?.tryEmit(out)
    }

    /** The finger lifts: what it is on is let go, at once or while it is done. */
    fun lift() {
        val last = on ?: return
        val out = PressInteraction.Release(press)
        on = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delay(slides.stays)
            last.touches.tryEmit(out)
        }
        last.does()
    }

    /** [goal] is no longer there, or switched off. */
    fun lose(goal: Goal) {
        all -= goal
        if (goal == on) over(null)
        if (goal == lit) lit = null
    }

    private fun under(at: Offset) = all.find { at in box.localBoundingBoxOf(it.place) }

    /**
     * Lets a finger choose [goal] here if it is [enabled]. This lies inside a `clickable` on its
     * [Goal.touches], which hears no finger whose touch is taken in it: RendererTest.
     */
    @Composable
    fun Modifier.goal(goal: Goal, enabled: Boolean, does: () -> Unit): Modifier {
        SideEffect { goal.does = does }
        DisposableEffect(enabled) {
            if (enabled) all += goal
            onDispose { lose(goal) }
        }
        LaunchedEffect(Unit) {
            // A second tap can press it before the first lets go.
            var presses = 0
            goal.touches.interactions.collect {
                if (it is PressInteraction.Press) {
                    presses++
                    lit = goal
                } else if (it is PressInteraction && --presses == 0 && goal == lit) lit = null
            }
        }
        return onPlaced {
                goal.place = it
                goal.lies = it.boundsInParent()
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    begun = down.id
                }
            }
    }

    /** Lets a finger that starts on a goal, or where nothing takes it, choose until it lifts. */
    suspend fun PointerInputScope.choose() = awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed && down.id != begun) return@awaitEachGesture
        var at = down.position
        var from: Offset? = null
        val rests =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                delay(slides.rest)
                from = at
                begin(under(at))
            }
        try {
            do {
                val change =
                    awaitPointerEvent(PointerEventPass.Initial).changes.first { it.id == down.id }
                at = change.position
                val held = from.takeIf { scrolls }
                // A finger that is not held goes to the scroll in it first.
                if (held == null) awaitPointerEvent()
                // By a scroll, or by the system, which says so with a lift: RendererTest.
                val taken =
                    change.isConsumed ||
                        held != null && (at - held).getDistance() >= slides.holds.toPx()
                if (!taken) {
                    if (held != null) change.consume()
                    if (from != null) reach(under(at), change.uptimeMillis)
                    else if (!change.pressed) begin(under(at))
                    if (!change.pressed) lift()
                }
            } while (!taken && change.pressed)
        } finally {
            rests.cancel()
            over(null)
        }
    }
}

/** How far apart two ticks are at least, in ms, as in iOS (docs/glass_presses.md). */
private const val APART = 40

/**
 * Lets a finger choose among the [goals] in this box, if there are any. That ends when the box
 * turns [deaf] or shows something else than [shows].
 */
internal fun Modifier.roams(goals: Goals?, deaf: Boolean, shows: Id): Modifier =
    if (goals == null) this
    else onPlaced { goals.box = it }.pointerInput(goals, deaf, shows) { with(goals) { choose() } }

/** What [answers] a tap [does] this, and is one of the [goals] of a finger, if there are any. */
@Composable
internal fun Modifier.goal(
    goals: Goals?,
    enabled: Boolean,
    does: () -> Unit,
    answers: Modifier.(MutableInteractionSource?) -> Modifier,
): Modifier {
    if (goals == null) return answers(null)
    val goal = remember { Goal() }
    return with(goals) { answers(goal.touches).goal(goal, enabled, does) }
}

/**
 * Lays the skin's look for the [goals] below them, if there are any. They are what this holds, and
 * it [scrolls] or not.
 */
@Composable
internal fun Modifier.look(goals: Goals?, scrolls: Boolean, appearance: Appearance): Modifier {
    if (goals == null) return this
    SideEffect { goals.scrolls = scrolls }
    return with(goals.slides) { look(goals::shown, appearance) }
}
