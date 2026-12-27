package io.github.anastaci1a.localica.ui.skin

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.Indication
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import kotlin.time.Duration

/**
 * How everything looks and moves. A skin gives six basics, and a recipe for every kind follows from
 * them (P2.1). It holds no state and has no composable function (P2.3). See docs/ui_skin.md.
 */
interface Skin {
    val materials: Materials
    val shapes: Shapes
    val text: TextStyles
    val colors: Colors
    val spacing: Spacing
    val motion: Motion

    /** How [kind] looks in [context]. A skin replaces this only where the default is not enough. */
    fun recipe(kind: Kind, context: Context): Recipe = defaultRecipe(this, kind, context)
}

/** The surfaces: the page, what floats over it, and what lies on something floating. */
data class Materials(val content: Material, val floating: Material, val onFloating: Material)

/**
 * One surface. [rest] draws it in [shape], in [fill] or in its own color when that is null. [touch]
 * is how it answers a finger (P2.2). See docs/ui_skin.md.
 */
interface Material {
    fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier

    fun touch(appearance: Appearance): Indication
}

/** One color in its light and its dark value. There is no color without both (P1.6). */
data class Shade(val light: Color, val dark: Color) {
    fun at(tone: Tone): Color = if (tone == Tone.Dark) dark else light
}

/** The outline of a control and of its parts, and of the bars at the top and bottom. */
data class Shapes(val control: Shape, val bar: Shape)

/** The text styles, named by what they are for. A style carries no color. */
data class TextStyles(
    val largeTitle: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

/** The colors, named by what they are for. */
data class Colors(
    val text: Shade,
    val quiet: Shade,
    val accent: Shade,
    val onAccent: Shade,
    val fill: Shade,
    val destructive: Shade,
    val disabled: Shade,
)

/** Every size and gap a skin has. No recipe and no screen holds another one. */
data class Spacing(
    val edge: Dp,
    val gap: Dp,
    val touch: Dp,
    val icon: Dp,
    val switch: DpSize,
    val thumb: Dp,
    val track: Dp,
    val line: Dp,
    val scroll: DpSize,
    val scrollHeld: DpSize,
)

/** How things travel, and how long a scroll bar stays. Times belong to the skin (P2.4). */
interface Motion {
    val stay: Duration

    fun <T> move(): FiniteAnimationSpec<T>
}

/** What the phone is set to. The renderer reads it; a screen never sees it. */
data class Appearance(val tone: Tone)

/** The phone's light or dark setting. See docs/ui_skin.md. */
enum class Tone {
    Light,
    Dark,
}
