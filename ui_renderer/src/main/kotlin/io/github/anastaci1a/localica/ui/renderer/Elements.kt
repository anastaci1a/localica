package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import kotlinx.coroutines.launch

/**
 * A toolbar or a tab bar on [surface]. What does not fit continues on the next line, and tabs share
 * the width.
 */
@Composable
internal fun Strip(
    group: Group,
    surface: Material,
    skin: Skin,
    appearance: Appearance,
    onEvent: (Event) -> Unit,
) {
    val gap = Arrangement.spacedBy(skin.spacing.gap)
    FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
        val share = if (group.kind == GroupKind.TabBar) Modifier.weight(1f) else Modifier
        for (element in group.elements) {
            key(element.id) {
                Box(share, propagateMinConstraints = true) {
                    ElementView(element, Context(group.kind, surface), skin, appearance, onEvent)
                }
            }
        }
    }
}

/**
 * [element] as its recipe in [place] says: its surface, what it answers, its parts and its control.
 */
@Composable
internal fun ElementView(
    element: Element,
    place: Context,
    skin: Skin,
    appearance: Appearance,
    onEvent: (Event) -> Unit,
) {
    val (kind, context) =
        when (element) {
            is Action -> Kind.Action to place.copy(role = element.role, enabled = element.enabled)
            is Switch ->
                Kind.Switch to place.copy(enabled = element.enabled, selected = element.selected)
            is Pick -> Kind.Pick to place.copy(selected = element.selected)
            is Slider -> Kind.Slider to place.copy(enabled = element.enabled)
            is Text -> Kind.Text to place
        }
    val recipe = skin.recipe(kind, context)
    val parts = recipe.parts ?: return
    val touch = (recipe.material ?: place.surface).touch(appearance)
    val box =
        Modifier.surface(recipe, appearance)
            .answers(element, touch, onEvent)
            .heightIn(skin.spacing.touch)
            .padding(skin.spacing.edge, skin.spacing.gap)
    if (parts.flow == Flow.Stack) {
        Column(box) {
            Words(element.label, parts.title, appearance)
            Control(element, context, skin, appearance, onEvent)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            Parts(element, parts, context, skin, appearance)
            Control(element, context, skin, appearance, onEvent)
        }
    }
}

/** What a finger and a screen reader can do with [element], a drag aside. */
private fun Modifier.answers(
    element: Element,
    touch: Indication,
    onEvent: (Event) -> Unit,
): Modifier =
    when (element) {
        is Action ->
            clickable(null, touch, element.enabled, role = Role.Button) {
                onEvent(Tapped(element.id))
            }
        is Switch ->
            toggleable(element.selected, null, touch, element.enabled, Role.Switch) {
                onEvent(Switched(element.id, it))
            }
        is Pick ->
            selectable(element.selected, null, touch, role = Role.Tab) {
                onEvent(Tapped(element.id))
            }
        is Slider ->
            progressSemantics(element.value).semantics {
                if (!element.enabled) disabled()
                setProgress { element.setTo(it.coerceIn(0f, 1f))?.let(onEvent) != null }
            }
        is Text -> this
    }

/** What an element reports when a finger lets go of its thumb. See [flips] for the arguments. */
private fun Element.released(
    from: Float,
    last: Float,
    furthest: Float,
    width: Float,
    inside: Boolean,
): Event? =
    when (this) {
        is Switch ->
            Switched(id, !selected).takeIf { flips(selected, last, furthest, width, inside) }
        is Slider -> setTo(slid(from, last, width))
        else -> null
    }

/** What a slider reports when it is set to [place]: nothing if it is described there. */
private fun Slider.setTo(place: Float): Event? = Changed(id, place).takeIf { it.value != value }

/** What [element] shows inside its surface: its icon and its words. */
@Composable
private fun RowScope.Parts(
    element: Element,
    layout: Layout,
    context: Context,
    skin: Skin,
    appearance: Appearance,
) {
    val action = element as? Action
    val icon = action?.icon
    val alone = icon != null && layout.flow == Flow.Icon
    val subtitle = action?.subtitle ?: (element as? Switch)?.subtitle
    icon?.let {
        Image(
            painterResource(it.resource),
            contentDescription = if (alone) element.label else null,
            Modifier.size(skin.spacing.icon),
            colorFilter = ColorFilter.tint(layout.title.color.at(appearance.tone)),
        )
    }
    if (alone) return
    Column(Modifier.weight(1f, fill = context.container == GroupKind.List)) {
        Words(element.label, layout.title, appearance)
        subtitle?.let { Words(it, layout.quiet, appearance) }
    }
    action?.detail?.let { Words(it, layout.quiet, appearance) }
}

/**
 * The track and thumb of a switch or a slider. The thumb rests where [element] is described, and a
 * finger moves it from where it is.
 */
@Composable
private fun Control(
    element: Element,
    context: Context,
    skin: Skin,
    appearance: Appearance,
    onEvent: (Event) -> Unit,
) {
    val described =
        when (element) {
            is Switch -> if (element.selected) 1f else 0f
            is Slider -> element.value
            else -> return
        }
    val place = remember { Animatable(described) }
    var caught by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    val direction = LocalLayoutDirection.current
    val thumb by rememberUpdatedState(skin.spacing.thumb)
    val now by rememberUpdatedState(element)
    val report by rememberUpdatedState(onEvent)
    val settle by rememberUpdatedState(suspend { place.animateTo(described, skin.motion.move()) })
    LaunchedEffect(described) { if (caught == null) settle() }
    val finger =
        Modifier.pointerInput(context.enabled, direction) {
            if (!context.enabled) return@pointerInput
            fun width() = size.width - thumb.toPx()
            sideways(
                direction,
                onTravel = {
                    val start = caught ?: place.value
                    caught = start
                    scope.launch { place.snapTo(slid(start, it, width())) }
                },
                onEnd = { last, furthest, inside ->
                    val from = caught
                    if (from != null && last != null) {
                        now.released(from, last, furthest, width(), inside)?.let(report)
                    }
                    caught = null
                    scope.launch { settle() }
                },
            )
        }
    val slides = element is Slider
    val track = skin.spacing.switch
    val room =
        if (slides) Modifier.fillMaxWidth().height(skin.spacing.touch)
        else
            Modifier.surface(skin.recipe(Kind.SwitchTrack, context), appearance)
                .size(track)
                .padding((track.height - thumb) / 2)
    Box(room.then(finger), BiasAlignment(2 * place.value - 1, 0f)) {
        if (slides) {
            // The filled piece lies over the whole track: a thumb may be see-through.
            Box(Modifier.padding(horizontal = thumb / 2).height(skin.spacing.track)) {
                val whole = skin.recipe(Kind.SliderTrack, context)
                val filled = skin.recipe(Kind.SliderTrack, context.copy(selected = true))
                Box(Modifier.surface(whole, appearance).fillMaxSize())
                Box(Modifier.surface(filled, appearance).fillMaxHeight().fillMaxWidth(place.value))
            }
        }
        val kind = if (slides) Kind.SliderThumb else Kind.SwitchThumb
        Box(Modifier.surface(skin.recipe(kind, context), appearance).size(thumb))
    }
}

/** The surface of [recipe]: its material, or its flat fill if it has none. */
private fun Modifier.surface(recipe: Recipe, appearance: Appearance): Modifier =
    recipe.material?.run { rest(recipe.shape, recipe.fill, appearance) }
        ?: clip(recipe.shape).background(recipe.fill?.at(appearance.tone) ?: Color.Transparent)

/** [words] in the color of the phone's tone. */
@Composable
internal fun Words(
    words: String,
    lettering: Lettering,
    appearance: Appearance,
    modifier: Modifier = Modifier,
) {
    BasicText(words, modifier, lettering.style.copy(color = lettering.color.at(appearance.tone)))
}
