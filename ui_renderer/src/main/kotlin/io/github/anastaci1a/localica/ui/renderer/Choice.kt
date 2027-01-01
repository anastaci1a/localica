package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Element

/** Tells [stage] where [element] lies. The menu of a choice comes from its value, not its row. */
@Composable
internal fun Modifier.placed(element: Element, stage: Stage) =
    if (element is Choice) this else with(stage) { placed(element.id) }

/** This row if a menu grows from behind it. */
internal val Element.held: List<Element>
    get() = listOf(this).filter { it is Action && it.menu.isNotEmpty() }

/**
 * The surface of [element], with which a menu flies if it is a button that shares none, or from
 * behind which one grows. That of a row in a section is the piece of its block.
 */
@Composable
internal fun Modifier.bears(
    element: Element,
    recipe: Recipe,
    place: Context,
    stage: Stage,
): Modifier {
    val shares = place.on == Kind.Float && recipe.material == null
    val own =
        when (place.container) {
            GroupKind.Toolbar -> listOf(element).filter { !shares }
            GroupKind.List -> element.held
            else -> emptyList()
        }
    return with(stage) { bears(own, recipe) }
}

/** The value of a choice in its [lettering], the mark of a row that leads on, or a control. */
@Composable
internal fun End(element: Element, lettering: Lettering, context: Context, stage: Stage) =
    if (element is Choice) Value(element, lettering, context, stage)
    else if (element is Action && element.further) Leads(context, stage)
    else Control(element, context, stage)

/**
 * The chosen option of [choice] and the arrows that say there are more. Its menu comes from here. A
 * long one leaves half of the row to the label. The room around them takes none in the row.
 */
@Composable
private fun Value(choice: Choice, lettering: Lettering, context: Context, stage: Stage) {
    val lies = stage.skin.spacing.menu
    val half = Modifier.layout { row, room ->
        val before = lies.around.width.roundToPx()
        val above = lies.around.height.roundToPx()
        val value = row.measure(room.copy(maxWidth = room.maxWidth / 2 + before))
        layout(value.width - before, value.height - 2 * above) {
            value.placeRelative(-before, -above)
        }
    }
    Row(
        with(stage) { half.placed(choice.id).bears(listOf(choice), Recipe(shape = lies.button)) }
            .padding(vertical = lies.around.height)
            .padding(start = lies.around.width),
        Arrangement.spacedBy(lies.value),
        Alignment.CenterVertically,
    ) {
        val rest = Modifier.weight(1f, fill = false)
        Words(choice.options[choice.chosen], lettering, stage.appearance, rest)
        Mark(Kind.ChoiceMark, context, lies.arrows, stage)
    }
}

/** The mark of a row that leads to a further page, if the skin has one. */
@Composable
private fun Leads(context: Context, stage: Stage) {
    val column = stage.skin.spacing.further ?: return
    if (context.on != Kind.Menu && context.container != GroupKind.Toolbar && !context.tile)
        Mark(Kind.SubmenuMark, context, column, stage)
}

/**
 * The mark of [kind], or its place alone without one, in the middle of a [column] or that far
 * [past] it. Both grow as the skin says.
 */
@Composable
internal fun Mark(
    kind: Kind?,
    context: Context,
    column: Dp,
    stage: Stage,
    past: (Float) -> Dp = { 0.dp },
) {
    val drawn =
        if (kind == null) Modifier else Modifier.surface(stage.skin.recipe(kind, context), stage)
    val spacing = stage.skin.spacing
    val grown = spacing.grown(LocalDensity.current)
    Box(
        Modifier.width(column * grown)
            .offset(past(grown))
            .requiredSize(spacing.icon * grown)
            .then(drawn)
    )
}
