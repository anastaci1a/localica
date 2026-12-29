package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.Indication
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Buttons
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tabs
import io.github.anastaci1a.localica.ui.skin.TextStyles
import io.github.anastaci1a.localica.ui.skin.defaultRecipe
import io.github.anastaci1a.localica.ui.spec.Role

/** Inter, in the cut for its [size], in the middle of its [line]. See docs/skin_glass.md. */
@OptIn(ExperimentalTextApi::class)
private fun inter(
    size: TextUnit,
    line: TextUnit,
    weight: FontWeight,
    spacing: TextUnit,
): TextStyle {
    val cut = FontVariation.opticalSizing(size)
    val fonts =
        setOf(weight, FontWeight.Bold).map {
            Font(
                R.font.inter,
                it,
                variationSettings = FontVariation.Settings(it, FontStyle.Normal, cut),
            )
        }
    return TextStyle(
        fontSize = size,
        fontWeight = weight,
        fontFamily = FontFamily(fonts),
        letterSpacing = spacing,
        lineHeight = line,
        lineHeightStyle =
            LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

/** The plain skin in Inter. */
private object Plain : Skin by PlainSkin {
    override val text =
        TextStyles(
            largeTitle = inter(34.sp, 41.sp, FontWeight.Bold, 0.0019.em),
            title = inter(17.sp, 22.sp, FontWeight.SemiBold, -0.0109.em),
            heading = inter(17.sp, 22.sp, FontWeight.SemiBold, -0.0109.em),
            body = inter(17.sp, 22.sp, FontWeight.Normal, -0.0207.em),
            label = inter(17.sp, 22.sp, FontWeight.Medium, -0.0158.em),
            caption = inter(15.sp, 20.sp, FontWeight.Normal, -0.0156.em),
        )
}

// In iOS a menu only lights up around the finger. A notice stays as it is.
private val glows = Glass(::lights, menuRow)
private val still = Glass(answer = null)

private val alert = Alert { Glass(::swells, goal = it) }
private val alertShape = RoundedCornerShape(34.dp)
private val alertButton = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)

// The words on the tint, and the tint and the words of a button that is switched off. The first two
// follow from the luma of the accent.
private val onTint = Shade(Color.White, Color.Black)
private val offTint =
    Shade(
        Color(red = 0.357f, green = 0.357f, blue = 0.357f, alpha = 0.45f),
        Color(red = 0.773f, green = 0.773f, blue = 0.773f, alpha = 0.35f),
    )
private val off =
    Shade(
        Color(red = 60, green = 60, blue = 67, alpha = 77),
        Color(red = 235, green = 235, blue = 245, alpha = 77),
    )

/**
 * A button that floats. It has glass of its own if it shows words or is the primary action. Only
 * that action keeps the fill of its default [recipe], as a tint.
 */
private fun button(recipe: Recipe, context: Context): Recipe {
    val primary = context.role == Role.Primary
    return recipe.copy(
        material = if (context.icon && !primary) null else if (context.enabled) Floating else still,
        fill = if (!primary) null else if (context.enabled) recipe.fill else offTint,
        parts =
            recipe.parts?.run {
                val style = if (primary) title.style.merge(Plain.text.heading) else title.style
                val color = if (!context.enabled) off else if (primary) onTint else title.color
                copy(title = title.copy(style, color))
            },
    )
}

/** A row, or a button, which is no glass where it scrolls with the page or lies in what opens. */
private fun action(recipe: Recipe, context: Context): Recipe =
    when {
        context.container != GroupKind.Toolbar -> recipe
        context.surface == Floating -> button(recipe, context)
        context.surface != GlassSkin.materials.content ->
            recipe.copy(
                AlertButton,
                parts = recipe.parts?.run { copy(title = title.copy(room = alertButton)) },
            )
        context.role == Role.Primary -> recipe.copy(filledButton)
        else -> recipe.copy(grayButton)
    }

// The colors of a switch and a slider. The source of every value is in docs/glass_controls.md.
private val switchOff =
    Shade(
        Color(red = 120, green = 120, blue = 128, alpha = 41),
        Color(red = 120, green = 120, blue = 128, alpha = 82),
    )
private val sliderTrack = Shade(Color.Black.copy(alpha = 0.1f), Color.White.copy(alpha = 0.1f))
private val switchThumb = Shade(Color.White, Color.White.copy(alpha = 0.85f))
private val sliderThumb = Shade(Color.White, Color.White)

/** The pill of a [thumb]. */
private open class Pill(private val thumb: Thumb) : Material by PlainSkin.materials.content {
    override fun touch(appearance: Appearance): Indication = Lens(thumb, appearance)
}

private val pill = Pill(ofSwitch)

/** The thumb of a slider, whose shadow tells it from a white surface. */
private object Raised : Pill(ofSlider) {
    private val shadow =
        Shadow(radius = 5.dp / SOFTENS, Color.Black, offset = DpOffset(0.dp, 1.dp), alpha = 0.14f)

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(pill) { dropShadow(shape, shadow).rest(shape, fill, appearance) }
}

/** A part of a switch or a slider. One that is switched off is half as strong. */
private fun control(kind: Kind, context: Context): Recipe {
    val recipe = defaultRecipe(Plain, kind, context.copy(enabled = true))
    val accent = recipe.fill ?: return recipe
    val fill =
        when {
            kind == Kind.SwitchThumb -> switchThumb
            kind == Kind.SliderThumb -> sliderThumb
            context.selected -> accent
            kind == Kind.SwitchTrack -> switchOff
            else -> sliderTrack
        }
    fun Color.half() = copy(alpha = alpha / 2)
    return recipe.copy(
        material =
            when (kind.takeIf { context.enabled }) {
                Kind.SwitchThumb -> pill
                Kind.SliderThumb -> Raised
                else -> null
            },
        fill = if (context.enabled) fill else Shade(fill.light.half(), fill.dark.half()),
    )
}

/** The plain skin in Inter, with glass for what floats or opens. See docs/skin_glass.md. */
object GlassSkin : Skin by Plain {
    override val materials =
        PlainSkin.materials.copy(
            content = Flat(row),
            floating = Floating,
            opened = Glass(::swells),
            veil = Alert { Dark },
        )

    override val spacing =
        PlainSkin.spacing.copy(
            dialog = 320.dp,
            switch = DpSize(63.dp, 28.dp),
            thumb = DpSize(37.dp, 24.dp),
            track = 6.dp,
            line = 7.dp,
            menuEnds = 10.dp,
            ends = 0.dp,
            tabs =
                Tabs(
                    edge = 20.dp,
                    gap = (-8).dp,
                    inset = 4.dp,
                    least = DpSize(94.dp, 54.dp),
                    hugged = 3,
                    margin = 21.dp,
                ),
            header =
                Buttons(
                    height = 44.dp,
                    alone = 10.dp,
                    side = 11.dp,
                    gap = 8.dp,
                    apart = 12.dp,
                    margin = 16.dp,
                ),
            floats =
                Buttons(
                    height = 48.dp,
                    alone = 12.dp,
                    side = 13.dp,
                    gap = 4.dp,
                    apart = 12.dp,
                    margin = 28.dp,
                ),
        )

    override val motion =
        object : Motion by PlainSkin.motion {
            override fun <T> cross(): FiniteAnimationSpec<T> = swing(response = 0.3f)

            override fun <T> track(on: Boolean): FiniteAnimationSpec<T> =
                swing(response = if (on) 0.68f else 0.4f)
        }

    // Not beside the skin: the file is ready before the text styles are.
    private val alertTitle = Modifier.words(text.title, above = 18.dp)
    private val alertText = Modifier.words(text.caption, above = 0.dp)

    // An alert lies in the middle, as the sheet of the plain skin does.
    override val dialog = sheet

    override fun recipe(kind: Kind, context: Context): Recipe {
        val recipe = defaultRecipe(this, kind, context)
        val tabs = context.container == GroupKind.TabBar
        return when (kind) {
            Kind.SwitchTrack,
            Kind.SwitchThumb,
            Kind.SliderTrack,
            Kind.SliderThumb -> control(kind, context)
            Kind.Action -> action(recipe, context)
            // The buttons of the header are glass, which shows only what lies behind the bar.
            Kind.Bar -> if (tabs) recipe.copy(shape = CircleShape) else recipe.copy(material = null)
            // The rows of a list that floats answer as those of a sheet.
            Kind.Float ->
                if (context.container == GroupKind.List) recipe.copy(materials.opened) else recipe
            Kind.Menu -> recipe.copy(glows)
            Kind.Dialog ->
                recipe.copy(
                    alert,
                    alertShape,
                    parts =
                        recipe.parts?.run {
                            copy(
                                title = title.copy(text.title, room = alertTitle),
                                quiet = quiet.copy(text.caption, room = alertText),
                            )
                        },
                )
            Kind.Notice -> recipe.copy(still)
            else -> if (tabs) recipe.copy(Bare, CircleShape) else recipe
        }
    }

    override val title: Modifier.(Boolean, ScrollableState, () -> Float) -> Modifier =
        { small, scroll, goal ->
            val (edge, side) = spacing.edge to spacing.header.margin
            // Below the letters of the large title there are 8 more in its line.
            val room =
                if (small) padding(start = side, top = edge, bottom = edge)
                else padding(start = side, end = side, bottom = 8.dp)
            room.then(Title(small, side, scroll, goal))
        }

    override fun Modifier.mark(
        goal: () -> Rect?,
        held: () -> Boolean,
        appearance: Appearance,
    ) = then(Mark(goal, held, appearance))

    override fun bars(appearance: Appearance): Bars = GlassBars(appearance)
}
