package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Recipe

/**
 * The button called [back] in a header on [floor], with the mark of the skin. It looks as an icon
 * does there, and is no element, for the app hears no tap of it.
 */
@Composable
internal fun Leaves(back: String, floor: Material, stage: Stage, onClick: () -> Unit) {
    val skin = stage.skin
    val floats = floor == skin.materials.content
    val recipe =
        if (floats) skin.recipe(Kind.Float, Context(GroupKind.Toolbar, floor)) else Recipe()
    val surface = recipe.material ?: floor
    val place = Context(GroupKind.Toolbar, surface, icon = true, floats = floats)
    val mark = Recipe(null, skin.shapes.leaves, skin.recipe(Kind.Action, place).parts?.title?.color)
    val lies = skin.spacing.header
    Box(
        Modifier.padding(start = if (floats) stage.room else 0.dp)
            .heightIn(skin.spacing.touch)
            .wrapContentHeight()
            .surface(recipe, stage.appearance)
            .clickable(null, surface.touch(stage.appearance), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = back }
            .height(lies.height)
            .padding(horizontal = lies.alone),
        Alignment.Center,
    ) {
        Box(Modifier.requiredSize(skin.spacing.icon).surface(mark, stage.appearance))
    }
}
