package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.AnimationConstants.UnspecifiedTime
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.copy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Of the way of a thumb: less is a tap. */
private const val HALF = 0.5f

/** The thumb of [id], which is at its value or on its way there. A finger's value is in [live]. */
private class Thumb(private val id: Id, private val live: MutableMap<Id, Float>, place: Float) {
    // Counted from the finger's value, or from 0 without one, so it follows a finger exactly.
    private var way by mutableStateOf(AnimationState(place))
    private var travel: Job? = null

    /** Where the finger took it. */
    var start = 0f

    val place: Float
        get() = (live[id] ?: 0f) + way.value

    /**
     * Travels to the finger's value [to], or without one to [rest]. It starts from where it is and
     * as fast as it is, but a finger that catches it stops it.
     */
    fun go(to: Float?, rest: Float, by: FiniteAnimationSpec<Float>, scope: CoroutineScope) {
        val held = id in live
        // Its time goes on too, or a goal that changes at every frame would hold it still. A thumb
        // that is let go waits a frame for the app's answer, or it would first turn back.
        val goesOn = way.isRunning && (to != null || !held)
        way =
            way.copy(
                value = place - (to ?: 0f),
                velocity = if (to != null && !held) 0f else way.velocity,
                lastFrameTimeNanos = if (goesOn) way.lastFrameTimeNanos else UnspecifiedTime,
            )
        if (to == null) live.remove(id) else live[id] = to
        travel?.cancel()
        travel = scope.launch {
            way.animateTo(if (to == null) rest else 0f, by, sequentialAnimation = true)
        }
    }
}

/** Lets a finger move [thumb], and reports what it left. [go] sends the thumb to another value. */
private fun finger(
    element: Element,
    toFinger: Boolean,
    thumb: Thumb,
    stage: Stage,
    go: (Float?) -> Unit,
): Finger {
    val live = stage.live
    val slider = element as? Slider
    val steps = slider?.steps ?: 0
    return Finger(
        onTap = { if (toFinger) slider?.setTo(it)?.let(stage.onEvent) },
        onTravel = { travel, at ->
            val held = element.id in live
            if (!held) thumb.start = thumb.place
            val free = if (toFinger) at else thumb.start + travel
            val value = stepped(free.coerceIn(0f, 1f), steps)
            // Caught, or at another step, the thumb has a way to go. Else it moves with the finger.
            if (held && steps == 0) live[element.id] = value
            else if (live[element.id] != value) go(value)
        },
        onEnd = { last, furthest, inside ->
            val event =
                if (element is Switch)
                    Switched(element.id, !element.selected).takeIf {
                        if (furthest < HALF) inside
                        else Live(element) { it }.now(live) != element.selected
                    }
                else slider?.setTo(live.getValue(element.id))
            if (last != null) event?.let(stage.onEvent)
            go(null)
        },
    )
}

/** The track and thumb of a switch or a slider. Its value is described, or a finger's. */
@Composable
internal fun Control(element: Element, context: Context, stage: Stage) {
    val slides = element is Slider
    val rest =
        when (element) {
            is Switch -> if (element.selected) 1f else 0f
            is Slider -> element.value
            else -> return
        }
    val skin = stage.skin
    val spacing = skin.spacing
    val track = skin.recipe(if (slides) Kind.SliderTrack else Kind.SwitchTrack, context)
    val thumb = remember { Thumb(element.id, stage.live, rest) }
    val scope = rememberCoroutineScope()
    val direction = LocalLayoutDirection.current
    fun go(to: Float?) = thumb.go(to, rest, skin.motion.move(), scope)
    LaunchedEffect(rest) { if (element.id !in stage.live) go(null) }
    // A finger may outlast several descriptions.
    val finger by rememberUpdatedState(finger(element, track.toFinger, thumb, stage, ::go))
    val room =
        if (slides) Modifier.fillMaxWidth().height(spacing.touch)
        else
            Modifier.surface(track.eased(stage), stage.appearance)
                .size(spacing.switch)
                .padding((spacing.switch.height - spacing.thumb) / 2)
    val touch =
        room.pointerInput(context.enabled, direction, spacing) {
            if (context.enabled) sideways(direction, spacing.thumb, slides) { finger }
        }
    Box(touch, BiasAlignment(2 * thumb.place - 1, 0f)) {
        if (slides) Line(thumb, track, context, stage)
        val knob = if (slides) Kind.SliderThumb else Kind.SwitchThumb
        Box(
            Modifier.surface(skin.recipe(knob, context).eased(stage), stage.appearance)
                .size(spacing.thumb)
        )
    }
}

/** The [track] of a slider. Its filled piece lies over the whole: a thumb may be see-through. */
@Composable
private fun Line(thumb: Thumb, track: Recipe, context: Context, stage: Stage) {
    val spacing = stage.skin.spacing
    val filled = stage.skin.recipe(Kind.SliderTrack, context.copy(selected = true))
    Box(Modifier.padding(horizontal = spacing.thumb / 2).height(track.thickness ?: spacing.track)) {
        Box(Modifier.surface(track, stage.appearance).fillMaxSize())
        Box(Modifier.surface(filled, stage.appearance).fillMaxHeight().fillMaxWidth(thumb.place))
    }
}

/** What a slider reports when it is set to [place]: nothing if it is described there. */
internal fun Slider.setTo(place: Float): Event? =
    Changed(id, stepped(place.coerceIn(0f, 1f), steps)).takeIf { it.value != value }

/** The step nearest to [value], if [steps] lead from 0 to 1, or [value] itself without steps. */
internal fun stepped(value: Float, steps: Int): Float =
    if (steps == 0) value else (value * steps).roundToInt() / steps.toFloat()
