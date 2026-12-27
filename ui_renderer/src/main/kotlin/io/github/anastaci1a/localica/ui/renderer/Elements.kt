package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text

/** [element] as a row: its words and icon as [skin] letters them, and its tap. */
@Composable
internal fun ElementRow(
    element: Element,
    skin: Skin,
    appearance: Appearance,
    onEvent: (Event) -> Unit,
) {
    val page = skin.materials.content
    val context = Context(GroupKind.List, page)
    val recipe =
        when (element) {
            is Action ->
                skin.recipe(
                    Kind.Action,
                    context.copy(role = element.role, enabled = element.enabled),
                )
            is Switch -> skin.recipe(Kind.Switch, context.copy(enabled = element.enabled))
            is Pick -> skin.recipe(Kind.Pick, context)
            is Slider -> skin.recipe(Kind.Slider, context.copy(enabled = element.enabled))
            is Text -> skin.recipe(Kind.Text, context)
        }
    val parts = recipe.parts ?: return
    val action = element as? Action
    val subtitle = action?.subtitle ?: (element as? Switch)?.subtitle
    val tap =
        if (action == null) Modifier
        else
            Modifier.clickable(null, page.touch(appearance), action.enabled, role = Role.Button) {
                onEvent(Tapped(action.id))
            }
    Row(
        tap.heightIn(skin.spacing.touch).padding(skin.spacing.edge, skin.spacing.gap),
        Arrangement.spacedBy(skin.spacing.gap),
        Alignment.CenterVertically,
    ) {
        action?.icon?.let {
            Image(
                painterResource(it.resource),
                contentDescription = null,
                Modifier.size(skin.spacing.icon),
                colorFilter = ColorFilter.tint(parts.title.color.at(appearance.tone)),
            )
        }
        Column(Modifier.weight(1f)) {
            Words(element.label, parts.title, appearance)
            subtitle?.let { Words(it, parts.quiet, appearance) }
        }
        action?.detail?.let { Words(it, parts.quiet, appearance) }
    }
}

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
