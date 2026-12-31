package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.faded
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

/** Of the values at each end: over them the color goes on to the end of the track. */
private const val LAST = 0.02f

/** Lets a finger move [element] from [place], and reports what it left. */
@Composable
private fun finger(element: Element, place: Float, stage: Stage): Finger {
    val live = stage.live
    val slider = element as? Slider
    val toFinger = slider != null && slider.sort != Sort.Level
    var start by remember { mutableFloatStateOf(0f) }
    return stage.finger(
        element.id,
        value = { travel, at ->
            if (element.id !in live) start = place
            val value = if (toFinger) at else start + travel
            stepped(value.coerceIn(0f, 1f), slider?.steps ?: 0)
        },
        onEnd = { inside, furthest ->
            val event =
                if (element is Switch)
                    Switched(element.id, !element.selected).takeIf {
                        if (furthest < HALF) inside == true
                        else Live(element) { it }.now(live) != element.selected
                    }
                else slider?.setTo(live.getValue(element.id))
            // A slider that is switched off under the finger keeps the value.
            if (inside != null || slider?.enabled == false) event?.let(stage.onEvent)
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
    val held = stage.live[element.id]
    // Without a finger a switch travels, from where the finger left it.
    val settled =
        if (slides) rest
        else
            animateFloatAsState(held ?: rest, if (held == null) skin.motion.cross() else snap())
                .value
    val place = held ?: settled
    val direction = LocalLayoutDirection.current
    // A finger may outlast several descriptions.
    val finger by rememberUpdatedState(finger(element, place, stage))
    val room =
        if (slides) Modifier.fillMaxWidth().height(spacing.touch)
        else
            Modifier.size(spacing.switch)
                .padding((spacing.switch.height - spacing.thumb.height) / 2)
    val source = remember { MutableInteractionSource() }
    val touch =
        room.pointerInput(context.enabled, direction, spacing, stage.scrolls) {
            if (context.enabled)
                sideways(direction, spacing.thumb.width, source, stage.scrolls) { finger }
        }
    val track = skin.recipe(if (slides) Kind.SliderTrack else Kind.SwitchTrack, context)
    // No part shows beyond the margin.
    Box(touch.faded(spacing.edge) { track.opacity }, BiasAlignment(2 * place - 1, 0f)) {
        Parts(place, source, slides, context, stage)
    }
}

/**
 * The track and the thumb, whose material answers to [source]. Their colors travel, but not when
 * the control is switched on or off.
 */
@Composable
private fun Parts(
    place: Float,
    source: InteractionSource,
    slides: Boolean,
    context: Context,
    stage: Stage,
) {
    val skin = stage.skin
    val spacing = skin.spacing
    val thumb = skin.recipe(if (slides) Kind.SliderThumb else Kind.SwitchThumb, context)
    if (slides) Line(place, context, stage)
    else {
        val track =
            key(context.enabled) {
                skin
                    .recipe(Kind.SwitchTrack, context)
                    .eased(stage, skin.motion.track(context.selected))
            }
        Box(Modifier.requiredSize(spacing.switch).surface(track, stage.appearance))
    }
    Box(
        Modifier.indication(
                source,
                thumb.material?.touch(stage.appearance).takeIf { context.enabled },
            )
            .surface(key(context.enabled) { thumb.eased(stage) }, stage.appearance)
            .size(spacing.thumb)
    )
}

/** The track of a slider. It crops the piece that is filled up to [place]. */
@Composable
private fun Line(place: Float, context: Context, stage: Stage) {
    val spacing = stage.skin.spacing
    val track = stage.skin.recipe(Kind.SliderTrack, context)
    val filled = stage.skin.recipe(Kind.SliderTrack, context.copy(selected = true))
    val past = if (context.sort == Sort.Value) spacing.thumb.width / 2 - spacing.ends else 0.dp
    val inset = inset(past, place)
    Box(
        Modifier.padding(horizontal = spacing.ends)
            .height(if (context.sort == Sort.Progress) spacing.line else spacing.track)
            .surface(track, stage.appearance)
            .fillMaxWidth()
    ) {
        Box(
            Modifier.padding(end = inset)
                .surface(filled, stage.appearance)
                .padding(start = inset)
                .fillMaxHeight()
                .fillMaxWidth(place)
        )
    }
}

/**
 * What the end of the color leaves out at both ends of the track: all that lies [past] the way of
 * the thumb, and toward an end less and less.
 */
internal fun inset(past: Dp, place: Float): Dp =
    past * (minOf(place, 1 - place) / LAST).coerceAtMost(1f)

/** What a slider reports when it is set to [place]: nothing if it is described there. */
internal fun Slider.setTo(place: Float): Event? =
    Changed(id, stepped(place.coerceIn(0f, 1f), steps)).takeIf { it.value != value }

/** The step nearest to [value], if [steps] lead from 0 to 1, or [value] itself without steps. */
internal fun stepped(value: Float, steps: Int): Float =
    if (steps == 0) value else (value * steps).roundToInt() / steps.toFloat()
