package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live

/**
 * What everything on the screen is given. [back] is the word for the way back. [live] holds the
 * value of each control that a finger has, and only as long as it has it (P3.3). [places] holds
 * where each element in view lies, for what opens from it. [opens] is told the action whose menu a
 * tap asks for, with its group and place. In a menu it is null: there such an action leads into its
 * submenu or back.
 */
internal data class Stage(
    val skin: Skin,
    val appearance: Appearance,
    val pictures: Pictures,
    val back: String,
    val live: MutableMap<Id, Float>,
    val places: MutableMap<Id, LayoutCoordinates>,
    val onEvent: (Event) -> Unit,
    /** Each page puts its own in the place of this one, with which a bar shows all at once. */
    val arrival: Arrival = Arrival(LazyGridState(), { skin }, { false }, opens = false),
    /** One painter for each icon file, because each keeps the picture it drew, in one size. */
    val icons: MutableMap<Icon, Painter> = mutableMapOf(),
    val opens: ((Action, Id, Int) -> Unit)?,
)

/** What follows from its control now: from the finger's value, or from the described one. */
internal fun <T> Live<T>.now(live: Map<Id, Float>): T = of(live[source] ?: rest)

/** This element, or what it is now if it follows a control. */
internal fun Element.now(live: Map<Id, Float>): Element =
    if (this is Following) this.live.now(live) else this

/** The whole box in the window of what lies there, also of the part that is cut off. */
internal fun LayoutCoordinates?.whole(): Rect? =
    this?.takeIf { it.isAttached }?.boundsInWindow(clipBounds = false)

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
