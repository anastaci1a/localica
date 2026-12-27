package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text

/**
 * A toolbar or a tab bar on [surface]. What does not fit continues on the next line, and tabs share
 * the width.
 */
@Composable
internal fun Strip(group: Group, surface: Material, stage: Stage) {
    val gap = Arrangement.spacedBy(stage.skin.spacing.gap)
    FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
        val (kind, share) =
            if (group is TabBar) GroupKind.TabBar to Modifier.weight(1f)
            else GroupKind.Toolbar to Modifier
        for (at in group.elements.indices) {
            key(group.elements[at].id) {
                Box(share, propagateMinConstraints = true) {
                    ElementView(group, at, Context(kind, surface), stage)
                }
            }
        }
    }
}

/**
 * The element [at] a place of [group] as its recipe in [place] says: its surface, what it answers,
 * its parts and its control.
 */
@Composable
internal fun ElementView(
    group: Group,
    at: Int,
    place: Context,
    stage: Stage,
    modifier: Modifier = Modifier,
) {
    val skin = stage.skin
    val appearance = stage.appearance
    val element = group.elements[at].now(stage.live)
    val (kind, context) =
        when (element) {
            is Action -> Kind.Action to place.copy(role = element.role, enabled = element.enabled)
            is Switch ->
                Kind.Switch to
                    place.copy(
                        enabled = element.enabled,
                        selected = Live(element) { it }.now(stage.live),
                    )
            is Pick -> Kind.Pick to place.copy(selected = element.selected)
            is Slider -> Kind.Slider to place.copy(enabled = element.enabled, sort = element.sort)
            is Text -> Kind.Text to place
            is Following -> return
        }
    val recipe = skin.recipe(kind, context)
    val parts = recipe.parts ?: return
    val touch = (recipe.material ?: place.surface).touch(appearance)
    val box =
        modifier
            .surface(recipe, appearance)
            .onPlaced { stage.places[element.id] = it }
            .answers(element, touch, stage.onEvent) {
                stage.menu.value = MenuOpen(it, group.id, at)
            }
            .heightIn(skin.spacing.touch)
            .padding(skin.spacing.edge, skin.spacing.gap)
    DisposableEffect(element.id) { onDispose { stage.places -= element.id } }
    if (parts.flow == Flow.Stack) {
        Column(box, Arrangement.Center) {
            Parts(element, parts, Modifier, stage)
            Control(element, context, stage)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            val rest = Modifier.weight(1f, fill = context.container == GroupKind.List)
            Parts(element, parts, rest, stage)
            Control(element, context, stage)
        }
    }
}

/**
 * What a finger and a screen reader can do with [element], a drag aside. A tap on an action with a
 * menu [opens] it and reports nothing.
 */
private fun Modifier.answers(
    element: Element,
    touch: Indication,
    onEvent: (Event) -> Unit,
    opens: (Action) -> Unit,
): Modifier =
    when (element) {
        is Action ->
            clickable(null, touch, element.enabled, role = Role.Button) {
                if (element.menu.isEmpty()) onEvent(Tapped(element.id)) else opens(element)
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
            progressSemantics(element.value, steps = maxOf(element.steps - 1, 0)).semantics {
                if (!element.enabled) disabled()
                setProgress { element.setTo(it)?.let(onEvent) != null }
            }
        else -> this
    }

/** What a slider reports when it is set to [place]: nothing if it is described there. */
internal fun Slider.setTo(place: Float): Event? =
    Changed(id, stepped(place.coerceIn(0f, 1f), steps)).takeIf { it.value != value }

/** What [element] shows inside its surface: its icon and its words. [modifier] is for the words. */
@Composable
private fun Parts(element: Element, layout: Layout, modifier: Modifier, stage: Stage) {
    val skin = stage.skin
    val appearance = stage.appearance
    val action = element as? Action
    val icon = action?.icon
    val alone = icon != null && layout.flow == Flow.Icon
    val subtitle = action?.subtitle ?: (element as? Switch)?.subtitle
    icon?.let {
        Image(
            stage.icons.getOrPut(it) { painterResource(it.resource) },
            contentDescription = if (alone) element.label else null,
            Modifier.requiredSize(skin.spacing.icon),
            colorFilter = ColorFilter.tint(layout.title.color.at(appearance.tone)),
        )
    }
    if (alone) return
    Column(modifier) {
        Words(element.label, layout.title, appearance)
        subtitle?.let { Words(it, layout.quiet, appearance) }
    }
    action?.detail?.let { Words(it, layout.quiet, appearance) }
}

/** This recipe with a fill that goes to its color in the skin's movement. */
@Composable
internal fun Recipe.eased(stage: Stage): Recipe {
    val goal = fill?.at(stage.appearance.tone) ?: return this
    val color by animateColorAsState(goal, stage.skin.motion.move())
    return copy(fill = Shade(color, color))
}

/** The surface of [recipe]: its material, or its flat fill if it has none, or none at all. */
internal fun Modifier.surface(recipe: Recipe, appearance: Appearance): Modifier =
    recipe.material?.run { rest(recipe.shape, recipe.fill, appearance) }
        ?: recipe.fill?.let { clip(recipe.shape).background(it.at(appearance.tone)) }
        // A clip is a layer, and in a rectangle a touch keeps inside without one.
        ?: if (recipe.shape == RectangleShape) this else clip(recipe.shape)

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
