package io.github.anastaci1a.localica.ui.skin

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Sort

/**
 * What a recipe is for: the six elements, the parts of a switch, a slider and a scroll bar, the
 * marks of a submenu and of a choice, a picture, the line between two rows of a section, and the
 * surfaces of the page, of a group on it, of a bar, of a group that floats and of what opens.
 */
enum class Kind {
    Action,
    Switch,
    Pick,
    Choice,
    Slider,
    Text,
    SwitchTrack,
    SwitchThumb,
    SliderTrack,
    SliderThumb,
    ScrollThumb,
    SubmenuMark,
    ChoiceMark,
    Picture,
    Line,
    Page,
    Group,
    Bar,
    Float,
    Menu,
    Sheet,
    Dialog,
    Notice,
}

/** The group a thing is in, as the app describes it. See docs/ui_skin.md. */
enum class GroupKind {
    List,
    Section,
    Toolbar,
    TabBar,
}

/**
 * Where the thing is and what state it is in. A recipe may depend on nothing else, so a skin cannot
 * treat one element differently from its like (P1.2). A bar is asked with the group it holds. A
 * page and what opens are asked with a section if they hold one, and else with a list. See
 * docs/ui_skin.md.
 */
data class Context(
    val container: GroupKind,
    /** What it lies on: Page, Bar, Float, Menu, Sheet, Dialog or Notice. */
    val on: Kind,
    val role: Role = Role.Normal,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val sort: Sort = Sort.Value,
    val tile: Boolean = false,
    val icon: Boolean = false,
)

/**
 * How one kind looks in one context. A null [material] means it lies directly on its surface, and
 * [fill] is then a flat color in [shape], or that of the line in the edge of a picture. Null
 * [parts] means it has none, as a track or a thumb. Those of what opens are its title and the texts
 * in it, and a menu has neither. Those of a group are its title and its description. A recipe
 * without any of them draws nothing. The [opacity] is that of a whole control, which its track
 * says. No field is for one kind alone: a value that only one kind needs has its name in the
 * basics. See docs/ui_skin.md.
 */
data class Recipe(
    val material: Material? = null,
    val shape: Shape = RectangleShape,
    val fill: Shade? = null,
    val parts: Layout? = null,
    val opacity: Float = 1f,
)

/** How the parts of an element are set out. An icon takes the color of [title]. */
data class Layout(val flow: Flow, val title: Lettering, val quiet: Lettering)

/**
 * Side by side, as in a row or a button; one below the other, as in a slider or a tile; or the icon
 * alone, as in a header, where the label shows only if there is no icon.
 */
enum class Flow {
    Line,
    Stack,
    Icon,
}

/**
 * Words in one style and one color. [room] is what they keep around them, or null for the room that
 * the renderer gives all words there. To the sides of the words beside a group it adds its own.
 */
data class Lettering(val style: TextStyle, val color: Shade, val room: Modifier? = null)

/**
 * The recipe every skin has unless it gives its own, built from the six basics of [skin] alone.
 * Every kind and every group is named here and below: a new one does not compile until it has a
 * look. See docs/ui_skin.md.
 */
fun defaultRecipe(skin: Skin, kind: Kind, context: Context): Recipe {
    val off = skin.colors.disabled
    val (colors, accentFill) =
        if (context.enabled) skin.colors to skin.colors.accent
        else
            skin.colors.copy(
                text = off,
                quiet = off,
                accent = off,
                onAccent = off,
                destructive = off,
            ) to skin.colors.fill
    return when (kind) {
        Kind.Picture -> Recipe(shape = skin.shapes.picture)
        Kind.Line -> Recipe()
        Kind.Page -> Recipe(skin.materials.content)
        Kind.Group ->
            Recipe(
                parts =
                    Layout(
                        Flow.Stack,
                        Lettering(skin.text.heading, colors.quiet),
                        Lettering(skin.text.caption, colors.quiet),
                    )
            )
        Kind.Bar -> Recipe(skin.materials.floating, skin.shapes.bar)
        Kind.Float -> Recipe(skin.materials.floating, skin.shapes.control)
        Kind.Menu,
        Kind.Sheet,
        Kind.Dialog,
        Kind.Notice -> openedRecipe(skin, kind, context, colors)
        Kind.SwitchTrack,
        Kind.SwitchThumb,
        Kind.SliderTrack,
        Kind.SliderThumb,
        Kind.ScrollThumb,
        Kind.SubmenuMark,
        Kind.ChoiceMark -> partRecipe(skin, kind, context, colors, accentFill)
        Kind.Action,
        Kind.Switch,
        Kind.Pick,
        Kind.Choice,
        Kind.Slider,
        Kind.Text -> elementRecipe(skin, kind, context, colors, accentFill)
    }
}

private fun <T> Context.either(on: T, off: T) = if (selected) on else off

/** The parts of a control, the thumb of a long list and the marks of what has a menu. */
private fun partRecipe(
    skin: Skin,
    kind: Kind,
    context: Context,
    colors: Colors,
    accentFill: Shade,
): Recipe {
    fun part(on: Shade, off: Shade) =
        Recipe(shape = skin.shapes.control, fill = context.either(on, off))
    return when (kind) {
        Kind.SwitchThumb -> part(colors.onAccent, colors.quiet)
        Kind.ScrollThumb -> part(colors.text, colors.quiet)
        Kind.SubmenuMark ->
            Recipe(
                shape = context.either(skin.shapes.back, skin.shapes.submenu),
                fill = colors.quiet,
            )
        Kind.ChoiceMark ->
            Recipe(
                shape = context.either(skin.shapes.check, skin.shapes.arrows),
                fill = context.either(colors.text, colors.quiet),
            )
        Kind.SliderThumb ->
            if (context.sort == Sort.Value) part(colors.accent, colors.accent) else Recipe()
        else -> part(accentFill, colors.fill)
    }
}

/** What opens in [context], so that it differs from all it lies over. */
private fun Materials.over(context: Context) =
    when (context.on) {
        Kind.Page -> opened
        Kind.Menu -> nested
        else -> content
    }

/** What opens in [context]. Its parts are its title and the texts in it, and a menu has neither. */
private fun openedRecipe(skin: Skin, kind: Kind, context: Context, colors: Colors): Recipe {
    val body = Lettering(skin.text.body, colors.text)
    val middle = body.copy(skin.text.body.copy(textAlign = TextAlign.Center))
    val (shape, parts) =
        when (kind) {
            Kind.Menu -> skin.shapes.menu to null
            Kind.Sheet ->
                skin.shapes.sheet to
                    Layout(Flow.Stack, Lettering(skin.text.title, colors.text), body)
            Kind.Dialog ->
                skin.shapes.dialog to Layout(Flow.Stack, middle, middle.copy(color = colors.quiet))
            else -> skin.shapes.dialog to Layout(Flow.Stack, middle, middle)
        }
    return Recipe(skin.materials.over(context), shape, parts = parts)
}

/** The style of what an element shows beside its label. */
private fun TextStyles.second(kind: Kind) = if (kind == Kind.Choice) body else caption

/** An element looks as its group does, which holds one kind alone unless it is a list. */
private fun elementRecipe(
    skin: Skin,
    kind: Kind,
    context: Context,
    colors: Colors,
    accentFill: Shade,
): Recipe {
    val color = if (context.role == Role.Destructive) colors.destructive else colors.text
    fun parts(flow: Flow, title: TextStyle, color: Shade) =
        Layout(flow, Lettering(title, color), Lettering(skin.text.second(kind), colors.quiet))
    return when (context.container) {
        GroupKind.Toolbar -> {
            // In a bar, where an icon needs no pill (P2.10).
            val alone = context.icon && context.on in setOf(Kind.Bar, Kind.Float)
            val primary = context.role == Role.Primary
            Recipe(
                material = skin.materials.floating.takeIf { context.on == Kind.Page },
                shape = skin.shapes.control,
                fill =
                    if (primary) accentFill
                    else colors.fill.takeUnless { alone || context.on == Kind.Float },
                parts =
                    parts(
                        if (alone) Flow.Icon else Flow.Line,
                        skin.text.label.copy(textAlign = TextAlign.Center),
                        if (primary) colors.onAccent else color,
                    ),
            )
        }
        GroupKind.TabBar ->
            Recipe(
                shape = skin.shapes.control,
                parts =
                    parts(
                        Flow.Line,
                        skin.text.label,
                        context.either(colors.accent, colors.quiet),
                    ),
            )
        GroupKind.List,
        GroupKind.Section ->
            Recipe(
                shape = if (context.tile) skin.shapes.control else RectangleShape,
                parts =
                    parts(
                        if (context.tile || kind == Kind.Slider) Flow.Stack else Flow.Line,
                        skin.text.body,
                        color,
                    ),
            )
    }
}
