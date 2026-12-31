package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import io.github.anastaci1a.localica.ui.spec.Id

/** What a finger can choose: [touches] hears that it is on it, and a lift there [does] it. */
internal class Goal(val touches: MutableInteractionSource = MutableInteractionSource()) {
    var does: () -> Unit = {}
    lateinit var place: LayoutCoordinates
}

/**
 * What one finger can choose among in what opened, and which of it the finger is on, if any. See
 * docs/opening.md.
 */
internal class Goals {
    private val all = mutableSetOf<Goal>()
    lateinit var box: LayoutCoordinates
    private var begun: PointerId? = null
    private var on: Goal? = null
    private var press = PressInteraction.Press(Offset.Zero)

    /**
     * The finger is on [next], or on none. That is lit before the last one goes out, so what they
     * share never sees none between them.
     */
    fun over(next: Goal?) {
        if (next == on) return
        val last = on
        val out = PressInteraction.Cancel(press)
        on = next
        press = PressInteraction.Press(Offset.Zero)
        next?.touches?.tryEmit(press)
        last?.touches?.tryEmit(out)
    }

    /** The finger lifts: what it is on is let go, and then done. */
    fun lift() {
        val last = on ?: return
        on = null
        last.touches.tryEmit(PressInteraction.Release(press))
        last.does()
    }

    /** [goal] is no longer there, or switched off. */
    fun lose(goal: Goal) {
        all -= goal
        if (goal == on) over(null)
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
        return onPlaced { goal.place = it }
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
        try {
            over(under(down.position))
            do {
                val change = awaitPointerEvent().changes.first { it.id == down.id }
                // By a scroll, or by the system, which says so with a lift: RendererTest.
                val taken = change.isConsumed
                if (!taken) over(under(change.position))
                if (!taken && !change.pressed) lift()
            } while (!taken && change.pressed)
        } finally {
            over(null)
        }
    }
}

/**
 * Lets a finger choose among the [goals] in this box, if there are any. That ends when the box
 * turns [deaf] or shows something else than [shows].
 */
internal fun Modifier.roams(goals: Goals?, deaf: Boolean, shows: Id): Modifier =
    if (goals == null) this
    else onPlaced { goals.box = it }.pointerInput(goals, deaf, shows) { with(goals) { choose() } }
