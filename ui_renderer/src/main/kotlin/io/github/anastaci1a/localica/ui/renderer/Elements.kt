package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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

/** [element] as its recipe in [place] says: its surface, its tap and its parts. */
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
    val tap =
        when (element) {
            is Action ->
                Modifier.clickable(null, touch, element.enabled, role = Role.Button) {
                    onEvent(Tapped(element.id))
                }
            is Switch ->
                Modifier.toggleable(element.selected, null, touch, element.enabled, Role.Switch) {
                    onEvent(Switched(element.id, it))
                }
            is Pick ->
                Modifier.selectable(element.selected, null, touch, role = Role.Tab) {
                    onEvent(Tapped(element.id))
                }
            else -> Modifier
        }
    Row(
        Modifier.surface(recipe, appearance)
            .then(tap)
            .heightIn(skin.spacing.touch)
            .padding(skin.spacing.edge, skin.spacing.gap),
        Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Parts(element, parts, context, skin, appearance)
    }
}

/** What [element] shows inside its surface: its icon, its words and its control. */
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
    if (element is Switch) SwitchControl(context, skin, appearance)
}

/** The track and thumb of a switch. The thumb travels to the side that [context] names. */
@Composable
private fun SwitchControl(context: Context, skin: Skin, appearance: Appearance) {
    val track = skin.spacing.switch
    val thumb = skin.spacing.thumb
    val side by animateFloatAsState(if (context.selected) 1f else -1f, skin.motion.move())
    Box(
        Modifier.surface(skin.recipe(Kind.SwitchTrack, context), appearance)
            .size(track)
            .padding((track.height - thumb) / 2),
        BiasAlignment(side, 0f),
    ) {
        Box(Modifier.surface(skin.recipe(Kind.SwitchThumb, context), appearance).size(thumb))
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
