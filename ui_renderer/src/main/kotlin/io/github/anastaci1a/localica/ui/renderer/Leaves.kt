package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Role as ActionRole
import io.github.anastaci1a.localica.ui.spec.Tapped

/**
 * The button with this [name] that leaves a page or a sheet, with a [sign] of the skin. It looks as
 * the icon of an action in this [role] does there.
 */
@Composable
internal fun Leaves(
    name: String,
    sign: Shape,
    stage: Stage,
    role: ActionRole = ActionRole.Normal,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val skin = stage.skin
    val floor = stage.on(Kind.Float, stage.bed.material)
    val place = floor.asks(GroupKind.Toolbar).copy(role = role, enabled = enabled, icon = true)
    val look = skin.recipe(Kind.Action, place)
    val mark = Recipe(null, sign, look.parts?.title?.color)
    val lies = skin.spacing.header
    Area(skin) {
        Box(
            Modifier.surface(if (look.material == null) stage.bed else look, stage)
                .clickable(
                    null,
                    floor.surface.touch(stage.appearance),
                    enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    contentDescription = name
                    traversalIndex = -1f
                }
                .height(lies.height)
                .padding(horizontal = lies.alone),
            Alignment.Center,
        ) {
            Box(Modifier.requiredSize(skin.spacing.icon).surface(mark, stage))
        }
    }
}

/** This stage for what has bars with a tone of their own, after the bars of the [last]. */
@Composable
internal fun Stage.own(last: Bars? = null): Stage {
    val own = over()
    val bars = remember(skin, own.appearance) { skin.bars(own.appearance, last) }
    return remember(own, bars) { own.copy(bars = bars) }
}

/**
 * The bar of a sheet, [thing], with this [room] around it: what cancels that at the start, its
 * title, and what confirms it, if anything, at the end.
 */
@Composable
internal fun BoxScope.Signed(
    thing: Opened,
    room: PaddingValues,
    past: Past<LazyGridState>,
    stage: Stage,
) {
    val skin = stage.skin
    val shown = thing.shows
    // Below the buttons, so that it has every touch beside them.
    Box(Modifier.matchParentSize().pointerInput(Unit) {})
    Box(Modifier.early().padding(room)) {
        Bar(WindowInsetsSides.Top, GroupKind.Toolbar, stage, Modifier) { floor ->
            Leaves(thing.cancel.orEmpty(), skin.shapes.cancels, floor) {
                stage.onEvent(Dismissed(shown.id))
            }
            val place = Modifier.weight(1f)
            val title = with(skin) { title?.invoke(place, true, stage.room, past) { 1f } }
            Heading(shown, skin.text.title, stage, title ?: place)
            thing.confirm?.run {
                Leaves(label, skin.shapes.check, floor, role, enabled) { stage.onEvent(Tapped(id)) }
            }
        }
    }
}
