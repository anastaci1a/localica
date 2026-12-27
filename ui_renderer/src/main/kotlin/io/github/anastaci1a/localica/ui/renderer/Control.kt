package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import kotlin.math.roundToInt

/** Of the way of a thumb: less is a tap. */
private const val HALF = 0.5f

/** Lets a finger move [element] from [place], and reports what it left. */
@Composable
private fun finger(element: Element, place: Float, stage: Stage): Finger {
    val live = stage.live
    val slider = element as? Slider
    val toFinger = slider != null && slider.sort != Sort.Level
    var start by remember { mutableFloatStateOf(0f) }
    return Finger(
        onTravel = { travel, at ->
            if (element.id !in live) start = place
            val value = if (toFinger) at else start + travel
            live[element.id] = stepped(value.coerceIn(0f, 1f), slider?.steps ?: 0)
        },
        onEnd = { inside, furthest ->
            val event =
                if (element is Switch)
                    Switched(element.id, !element.selected).takeIf {
                        if (furthest < HALF) inside == true
                        else Live(element) { it }.now(live) != element.selected
                    }
                else slider?.setTo(live.getValue(element.id))
            if (inside != null) event?.let(stage.onEvent)
            live.remove(element.id)
        },
    )
}

/** The track and thumb of a switch or a slider. Its value is a finger's, or the described one. */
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
    val held = stage.live[element.id]
    // Without a finger a switch travels, from where the finger left it.
    val settled =
        if (slides) rest
        else
            animateFloatAsState(held ?: rest, if (held == null) skin.motion.move() else snap())
                .value
    val place = held ?: settled
    val direction = LocalLayoutDirection.current
    // A finger may outlast several descriptions.
    val finger by rememberUpdatedState(finger(element, place, stage))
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
    Box(touch, BiasAlignment(2 * place - 1, 0f)) {
        if (slides) Line(place, track, context, stage)
        val knob = if (slides) Kind.SliderThumb else Kind.SwitchThumb
        Box(
            Modifier.surface(skin.recipe(knob, context).eased(stage), stage.appearance)
                .size(spacing.thumb)
        )
    }
}

/** The [track] of a slider. It crops the piece that is filled up to [place]. */
@Composable
private fun Line(place: Float, track: Recipe, context: Context, stage: Stage) {
    val spacing = stage.skin.spacing
    val filled = stage.skin.recipe(Kind.SliderTrack, context.copy(selected = true))
    Box(
        Modifier.padding(horizontal = spacing.thumb / 2)
            .height(if (context.sort == Sort.Progress) spacing.line else spacing.track)
            .surface(track, stage.appearance)
            .fillMaxWidth()
    ) {
        Box(Modifier.surface(filled, stage.appearance).fillMaxHeight().fillMaxWidth(place))
    }
}

/** What a slider reports when it is set to [place]: nothing if it is described there. */
internal fun Slider.setTo(place: Float): Event? =
    Changed(id, stepped(place.coerceIn(0f, 1f), steps)).takeIf { it.value != value }

/** The step nearest to [value], if [steps] lead from 0 to 1, or [value] itself without steps. */
internal fun stepped(value: Float, steps: Int): Float =
    if (steps == 0) value else (value * steps).roundToInt() / steps.toFloat()
