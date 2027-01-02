package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.android.mark
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Buttons
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Forms
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Menu
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Offer
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Slides
import io.github.anastaci1a.localica.ui.skin.Tabs
import io.github.anastaci1a.localica.ui.skin.TextStyles
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.skin.defaultRecipe
import io.github.anastaci1a.localica.ui.skin.faded
import io.github.anastaci1a.localica.ui.skin.fits
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Switch
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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

/** The plain skin in Inter and in the colors of iOS. */
private object Plain : Skin by PlainSkin {
    override val colors = iosColors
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

/** The [motion] of what goes to the size of new content on a spring of this [response]. */
private class Changes(motion: Motion, response: Float) : Motion by motion {
    override val change = swing<IntOffset>(response = response)
}

/**
 * The glass of a sheet with this [glaze]. It turns into one [color] when it has grown, and is so on
 * the [ground] where no glass is.
 */
private class Sheet(
    private val glaze: Glaze,
    private val color: Shade,
    private val ground: Shade = color,
) : Material by Glass(glaze, ::swells) {
    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier {
        val turns = Turns(color, way.grown)
        // What is solid has no light and does not swell.
        val glass = Glass(glaze, ::swells, takes = turns::clear, ground = ground, turns = turns)
        return with(glass) {
            appear(shape, fill, appearance, Changes(motion, response = 0.344f), way)
        }
    }
}

/** How a submenu grows out of its item and goes back, by its [goal]. */
private class Stacks(private val goal: () -> Float) : Motion by GlassSkin.motion {
    override fun <T> move(): FiniteAnimationSpec<T> = stack(open = goal() == 1f)

    override fun <T> fade(): FiniteAnimationSpec<T> =
        swing(response = if (goal() == 1f) 0.2f else 0.5f)
}

/**
 * The glass of a menu, which flies out of its button, or grows without one that it may draw. A
 * finger stretches it from the edge at its button. That of a submenu forms while it grows, and the
 * shadow of the one behind and what lies on that are half as strong.
 */
private class Hanging(private val glaze: Glaze) : Material by Glass(glaze, ::hangs, Pressed()) {
    override val hidesSource = true

    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier {
        val less = { (1 - GlassSkin.spacing.menu.behind) * way.covered() }
        val source = way.source.takeIf { appearance.glassy }
        val flying = source?.let { Ref<Flying>() }
        val stacked = way.stacked
        val moves = Changes(if (stacked == null) motion else Stacks(way.goal), response = 0.4f)
        val takes = { way.goal() == 1f }
        val strong = { 1 - way.covered() / 2 }
        val casts = { strong() * (stacked?.rows ?: 1f) }
        val glass =
            Glass(
                glaze,
                ::hangs,
                Pressed(),
                { 1f },
                way.other,
                less,
                takes,
                flying = flying,
                stacked = stacked,
                casts = casts,
            )
        return with(glass) {
                if (flying == null) appear(shape, fill, appearance, moves, way)
                else
                    then(Flies(flying, shape, way, source))
                        .rest(shape, fill, appearance)
                        .fits(moves.change)
                        .fades(SOFT) {
                            flying.value?.run { moment?.way?.times(formed)?.coerceIn(0f, 1f) }
                        }
            }
            .faded(alpha = strong)
    }
}

/** The title of a [submenu], which has a line below it. */
private class Titled(submenu: Material) : Material by submenu {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        drawBehind {
            val line = Size(size.width - 48.dp.toPx(), 1.dp.toPx())
            drawRect(separator.at(appearance.tone), Offset(24.dp.toPx(), size.height), line)
        }

    override fun touch(appearance: Appearance): Indication = Presses(menuTitle, appearance.tone)
}

// Android makes a long length of text grow less than a short one:
// aCheckMarkAndTheWordsBesideItLieAsInIosAtEverySize.
private val menuItem = Modifier.composed {
    val grown = GlassSkin.spacing.grown(LocalDensity.current)
    // A row keeps its least height where its letters are small.
    wrapContentHeight().paddingFromBaseline(27.dp * grown, 15.dp * grown)
}
private val item = Modifier.padding(horizontal = 28.dp).then(menuItem)
private val titleRoom = Modifier.padding(vertical = 10.dp).then(item)
private val option = Modifier.padding(start = 16.dp, end = 28.dp).then(menuItem)

/** An item of a menu in this [style], which keeps [room] around its words and marks. */
private fun hanging(recipe: Recipe, room: Modifier, style: TextStyle = Plain.text.body) =
    recipe.copy(
        parts =
            recipe.parts?.run {
                copy(title = title.copy(style.copy(lineHeight = 19.sp), room = room))
            }
    )

// Our own paths, from the sizes, angles and widths of lines in docs/skin_glass.md.
private const val ARROW =
    "M-.99,-5.68l5,5a.96,.96 0 0 1 0,1.36l-5,5a.96,.96 0 0 1 -1.36,-1.36l4.32,-4.32 " +
        "-4.32,-4.32a.96,.96 0 0 1 1.36,-1.36z"
private const val ARROWS =
    "M-.47,-6.13a.68,.68 0 0 1 .94,0l3.67,3.54a.68,.68 0 0 1 -.95,.97l-3.19,-3.08 " +
        "-3.19,3.08a.68,.68 0 0 1 -.95,-.97z" +
        "M.47,6.13a.68,.68 0 0 1 -.94,0l-3.67,-3.54a.68,.68 0 0 1 .95,-.97l3.19,3.08 " +
        "3.19,-3.08a.68,.68 0 0 1 .95,.97z"
private const val CHECK =
    "M-5.06,.69a.86,.86 0 0 1 1.35,-1.06l2.55,3.31 4.82,-7.62a.86,.86 0 0 1 1.45,.92" +
        "l-5.37,8.38a1,1 0 0 1 -1.63,.08z"

private val check = mark(CHECK)

/** The arrow of a row that leads on and of a submenu. */
private val arrow = mark(ARROW, turned = LayoutDirection.Rtl)

/** That arrow, turned to point down in both directions of reading. */
private val down = GenericShape { size, _ ->
    addOutline(arrow.createOutline(size, LayoutDirection.Ltr, Density(1f)))
    translate(-size.center)
    transform(Matrix().apply { rotateZ(degrees = 90f) })
    translate(size.center)
}

private val alertShape = RoundedCornerShape(34.dp)
private val alertButton = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)

// The tint of a button that is switched off, as light as the accent, and its fill without glass.
private val offTint =
    Shade(
        Color(red = 0.531f, green = 0.531f, blue = 0.531f, alpha = 0.45f),
        Color(red = 0.556f, green = 0.556f, blue = 0.556f, alpha = 0.35f),
    )
private val offFill =
    Shade(
        Color(red = 118, green = 118, blue = 128, alpha = 31),
        Color(red = 118, green = 118, blue = 128, alpha = 61),
    )

// A list that floats, such as a small player. Its rows answer as those of a sheet.
private val listTitle = inter(15.sp, 20.sp, FontWeight.Medium, -0.0156.em)
private val listRoom = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)

private val tilePicture = RoundedCornerShape(8.dp)
private val floatPicture = RoundedCornerShape(5.5.dp)
private val pictureLine = Shade(Color.Black.copy(alpha = 0.1f), Color.White.copy(alpha = 0.1f))

/** A picture, whose corner follows from its place. The source is in docs/skin_glass.md. */
private fun picture(recipe: Recipe, context: Context) =
    recipe.copy(
        shape =
            when {
                context.tile -> tilePicture
                context.on == Kind.Float && context.container == GroupKind.List -> floatPicture
                else -> recipe.shape
            },
        fill = pictureLine,
    )

/** All glass of a skin, with one [glaze]. */
private class Glasses(glaze: Glaze) {
    val floating = Floating(glaze)
    val sheet = Sheet(glaze, Shade(Color.White, deep), ground = solid)
    val blocks = Sheet(glaze, Shade(gray, deep))
    val alert = Alert { Glass(glaze, ::swells, goal = it) }

    // In iOS a notice stays as it is.
    val still = Button(glaze, answer = null)
    val hanging = Hanging(glaze)
    val titled = Titled(hanging)
}

/**
 * A button that floats. It has glass of its own if it shows words or is the primary action. Only
 * that action keeps the fill of its default [recipe], as a tint.
 */
private fun Glasses.button(recipe: Recipe, context: Context): Recipe {
    val primary = context.role == Role.Primary
    return recipe.copy(
        material = if (context.icon && !primary) null else if (context.enabled) floating else still,
        fill = if (!primary) null else if (context.enabled) recipe.fill else offTint,
        parts =
            recipe.parts?.run {
                val style = if (primary) title.style.merge(Plain.text.heading) else title.style
                copy(title = title.copy(style))
            },
    )
}

/** A row, or a button, which is no glass where it scrolls with the page or lies in what opens. */
private fun Glasses.action(recipe: Recipe, context: Context): Recipe {
    val fill = if (context.enabled) recipe.fill else offFill
    return when {
        context.on == Kind.Menu ->
            if (context.selected) hanging(recipe.copy(titled), titleRoom, Plain.text.heading)
            else hanging(recipe, item)
        context.on == Kind.Float && context.container == GroupKind.List ->
            recipe.copy(
                parts =
                    recipe.parts?.run {
                        copy(
                            title = title.copy(listTitle, room = listRoom),
                            quiet = quiet.copy(color = title.color),
                        )
                    }
            )
        context.tile -> recipe.copy(Tile)
        context.container != GroupKind.Toolbar -> recipe
        context.on == Kind.Float -> button(recipe, context)
        context.on != Kind.Page ->
            recipe.copy(
                AlertButton,
                fill = fill,
                parts = recipe.parts?.run { copy(title = title.copy(room = alertButton)) },
            )
        context.role == Role.Primary -> recipe.copy(filledButton, fill = fill)
        else -> recipe.copy(grayButton, fill = fill)
    }
}

/** A tab, whose words are as strong as any other's until it is chosen. */
private fun tab(recipe: Recipe, context: Context): Recipe =
    recipe.copy(
        Bare,
        CircleShape,
        parts =
            recipe.parts?.run {
                copy(
                    title =
                        title.copy(color = if (context.selected) title.color else iosColors.text)
                )
            },
    )

// How much of a finger's speed a page keeps from the thumb of its scroll bar: none of one that is
// slow, and no more of one that is faster than FAST.
private const val SHARE = 0.66f
private const val SLOW = 250f
private const val FAST = 3000f

// So many tabs have less room at both ends.
private const val MANY = 5

/** How wide each of [count] tabs is that fill [room]. The source is in docs/skin_glass.md. */
private fun share(count: Int, room: Dp): Dp {
    val end = if (count == 1) 0.dp else if (count < MANY) 20.dp else 11.dp
    val tight = room - end * 2 - 54.dp * count < 14.dp * (count - 1)
    return if (tight) minOf(54.dp, (room - 20.dp) / count) + 20.dp
    else maxOf(54.dp + end * 2, (room + end * (count - 2)) / count)
}

// The colors of a switch and a slider. The source of every value is in docs/glass_controls.md.
private val switchOn =
    Shade(Color(red = 52, green = 199, blue = 89), Color(red = 48, green = 209, blue = 88))
private val sliderTrack = Shade(Color.Black.copy(alpha = 0.1f), Color.White.copy(alpha = 0.1f))
private val switchThumb = Shade(Color.White, Color.White.copy(alpha = 0.85f))
private val sliderThumb = Shade(Color.White, Color.White)
private val scrollThumb = Shade(Color.Black.copy(alpha = 0.35f), Color.White.copy(alpha = 0.5f))

/** The pill of a [thumb], in a control of this [tint]. */
private class Pill(private val thumb: Thumb, private val tint: Shade) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(PlainSkin.materials.content) { then(Tint(tint)).rest(shape, fill, appearance) }

    // Also on a solid surface, and the same one when a surface turns solid under a finger.
    override fun touch(appearance: Appearance): Indication =
        Lens(thumb, appearance.copy(solid = false))
}

private val pill = Pill(ofSlider, iosColors.accent)

/** The thumb of a slider, whose shadow tells it from a white surface. */
private object Raised : Material by pill {
    private val shadow =
        Shadow(radius = 5.dp / SOFTENS, Color.Black, offset = DpOffset(0.dp, 1.dp), alpha = 0.14f)

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(pill) { dropShadow(shape, shadow).rest(shape, fill, appearance) }
}

/** A part of a switch or a slider. The whole of one that is switched off is half as strong. */
private fun control(kind: Kind, context: Context): Recipe {
    val recipe = defaultRecipe(Plain, kind, context.copy(enabled = true))
    val accent = recipe.fill ?: return recipe
    val tint = if (context.selected) switchOn else iosColors.disabled
    val fill =
        when {
            kind == Kind.SwitchThumb -> switchThumb
            kind == Kind.SliderThumb -> sliderThumb
            kind == Kind.SwitchTrack -> tint
            context.selected -> accent
            else -> sliderTrack
        }
    return recipe.copy(
        material =
            when (kind) {
                Kind.SwitchThumb -> Pill(ofSwitch, tint)
                Kind.SliderThumb -> Raised
                else -> null
            },
        fill = fill,
        opacity = if (context.enabled) 1f else 0.5f,
    )
}

private val gray = Color(red = 242, green = 242, blue = 247)
private val deep = Color(red = 28, green = 28, blue = 30)
private val card = Flat(row)
private val blockShape = RoundedCornerShape(26.dp)
private val blockTitle = Modifier.padding(vertical = 10.dp)
private val description = inter(13.sp, 16.sp, FontWeight.Normal, -0.0062.em)
private val descriptionRoom = Modifier.padding(top = 8.dp, bottom = 6.dp)

// So far below the safe area a sheet of the whole height ends. A low one has a share of that
// height, and a larger one in a low window.
private val LOWER = 10.dp
private const val HALF = 0.56f
private const val MORE = 0.63f

/**
 * A lower corner of a sheet in a [window]. The higher the sheet, the nearer is the corner to that
 * of the screen. The source is in docs/skin_glass.md.
 */
private data class Below(private val window: Window) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float =
        with(density) {
            val most = window.size.height - window.top - LOWER
            val less = (1 - shapeSize.height.toDp() / most).coerceIn(0f, 1f)
            maxOf(window.corner - 14.dp * less, 20.dp).toPx()
        }
}

/** What a screen with sections looks like, and a section on it. */
private fun Glasses.section(recipe: Recipe, kind: Kind, context: Context): Recipe {
    val onPage = context.on == Kind.Page
    return when (kind) {
        Kind.Page -> recipe.copy(fill = Shade(gray, Color.Black))
        Kind.Sheet -> recipe.copy(blocks)
        Kind.Group ->
            Recipe(
                if (onPage) card else Sunken,
                blockShape,
                Shade(Color.White, if (onPage) deep else Color(red = 44, green = 44, blue = 46)),
                recipe.parts?.run {
                    copy(
                        title =
                            title.copy(title.style.copy(lineHeight = 20.3.sp), room = blockTitle),
                        quiet = quiet.copy(description, room = descriptionRoom),
                    )
                },
            )
        Kind.Line -> recipe.copy(fill = separator)
        else -> recipe
    }
}

// What iOS dims the page with behind the menu of a held row, in both tones.
private val dims = Color(red = 0.086f, green = 0.082f, blue = 0.165f, alpha = 0.21f)

/** The plain skin in Inter and in the colors of iOS, with glass for what floats or opens. */
private class Glassy(tinted: Boolean, override val solid: Boolean) : Skin by Plain {
    private val glasses = Glasses(if (tinted) tintedGlaze else clearGlaze)

    override val materials =
        PlainSkin.materials.copy(
            content = Paper,
            floating = glasses.floating,
            opened = glasses.sheet,
            veil = Alert { Dark() },
            held = Alert(::Dims) { Dark(Shade(dims, dims)) },
        )

    override val spacing =
        PlainSkin.spacing.copy(
            floatPicture = 30.dp,
            dialog = 320.dp,
            switch = DpSize(63.dp, 28.dp),
            thumb = DpSize(37.dp, 24.dp),
            track = 6.dp,
            line = 7.dp,
            menu =
                Menu(
                    height = 42.dp,
                    gap = 12.dp,
                    arrow = 6.dp,
                    width = 250.dp..250.dp,
                    edge = 20.dp,
                    beside = 16.dp,
                    ends = 10.dp,
                    most = 520.dp,
                    check = 15.dp,
                    past = { 6.dp * it - 1.83.dp },
                    value = 4.dp,
                    arrows = 12.33.dp,
                    around = DpSize(12.dp, 7.dp),
                    button = RoundedCornerShape(17.dp),
                    step = 12.dp,
                    behind = 0.97f,
                ),
            scroll = DpSize(3.dp, 36.dp),
            scrollHeld = DpSize(8.dp, 36.dp),
            ends = 0.dp,
            row = 15.dp,
            blocks = 17.5.dp,
            bar = 3.dp,
            reach = 20.dp,
            // From the middle of an icon to that of the next in one glass.
            cell = 54.dp,
            pulled = 7.dp,
            further = 14.dp,
            grown = { 17.sp.toDp() / 17.dp },
            page = { if (it > 402.dp) 20.dp else 16.dp },
            tiles = {
                DpSize(if (it < 375.dp) 10.dp else if (it < 727.dp) 12.dp else 20.dp, 20.dp)
            },
            // The middle of a round end is as far from both edges at every height.
            bottom = { 52.dp - it / 2 },
            tabs =
                Tabs(
                    edge = 20.dp,
                    gap = (-8).dp,
                    inset = 4.dp,
                    least = DpSize(94.dp, 54.dp),
                    floats = true,
                    fills = { count, attached -> attached || count > 3 },
                    share = ::share,
                ),
            header =
                Buttons(
                    height = 44.dp,
                    alone = 10.dp,
                    side = 11.dp,
                    gap = 8.dp,
                    apart = 12.dp,
                    forms = Forms(swing(response = 0.416f, rest = 0.001f), wait = 40),
                ),
            floats =
                Buttons(
                    height = 48.dp,
                    alone = 12.dp,
                    side = 13.dp,
                    gap = 4.dp,
                    apart = 12.dp,
                    forms =
                        Forms(
                            swing(damping = 0.75f, response = 0.416f, rest = 0.001f),
                            larger = 1.2f,
                        ),
                ),
        )

    override val shapes =
        PlainSkin.shapes.copy(
            menu = RoundedCornerShape(32.dp),
            submenu = arrow,
            back = down,
            arrows = mark(ARROWS),
            picture = RoundedCornerShape(5.dp),
        )

    override val motion =
        object : Motion by PlainSkin.motion {
            override val change = swing<IntOffset>(response = 0.3f)

            // Compose ends a spring 0.01 from its goal, which is a jump over so long a way.
            override val passes = swing<Float>(response = 0.3f, rest = 0.001f)

            override val tabs = fade

            override fun <T> cross(): FiniteAnimationSpec<T> = swing(response = 0.3f)

            override fun <T> track(on: Boolean): FiniteAnimationSpec<T> =
                swing(response = if (on) 0.68f else 0.4f)

            override fun <T> stack(open: Boolean): FiniteAnimationSpec<T> =
                swing(damping = if (open) 0.85f else 1f, response = 0.4f)

            override fun <T> slide(fast: Boolean): FiniteAnimationSpec<T> =
                swing(damping = if (fast) 0.8f else 1f, response = 0.344f)

            override val stay = 1.seconds

            override fun <T> bar(on: Boolean): FiniteAnimationSpec<T>? =
                if (on) null else tween(durationMillis = 250, easing = EaseInOut)

            override fun <T> grip(held: Boolean): FiniteAnimationSpec<T> =
                spring(stiffness = if (held) 2131.4f else 947.3f)

            override val hold = 100.milliseconds

            override fun lift(speed: Float) =
                if (abs(speed) < SLOW) 0f else SHARE * speed.coerceIn(-FAST, FAST)

            // 0.998 of the speed is left after each millisecond.
            override val flight =
                exponentialDecay<Float>(frictionMultiplier = 0.4767f, absVelocityThreshold = STILL)

            override val back = Bounce
        }

    // Not beside the skin: the file is ready before the text styles are.
    private val alertTitle = Modifier.words(text.title, above = 18.dp)
    private val alertText = Modifier.words(text.caption, above = 0.dp)

    override val dialog = Place.Fixed(BiasAlignment(0f, 0f))

    // The row is as high as the title with its room, and its buttons lie in the middle of that.
    override fun signs(wide: Dp) =
        PaddingValues(top = if (wide > 402.dp) 15.dp else 11.dp, bottom = 5.dp)

    override fun sheet(window: Window): Low {
        val (wide, high) = window.size
        val whole = high - window.top - LOWER
        val free = whole - window.bottom
        val half = free * if (free > 568.dp) HALF else MORE
        val upper = CornerSize(38.dp)
        val lower = Below(window)
        return Low(
            RoundedCornerShape(upper, upper, lower, lower),
            gap = 8.dp,
            most = half + window.bottom,
            gives = 100.dp,
            // In iOS this was read only for a phone that stands.
            tall = if (wide < minOf(high, spacing.sheet)) whole else 0.dp,
        )
    }

    // A style has the font in its own weight and in 700, not in those between.
    override fun between(from: TextStyle, to: TextStyle, far: Float) =
        super.between(from, to, far).run {
            val weight = fontWeight ?: FontWeight.Normal
            merge(inter(from.fontSize, from.lineHeight, weight, letterSpacing))
        }

    override fun roams(kind: Kind) =
        when (kind) {
            Kind.Dialog -> Slides(first = true)
            Kind.Menu -> among
            else -> null
        }

    /** An arrow has the color of the words in a menu, and a weaker one in a row. */
    private fun marked(recipe: Recipe, kind: Kind, context: Context) =
        when {
            kind == Kind.ChoiceMark -> if (context.selected) recipe.copy(shape = check) else recipe
            context.on == Kind.Menu ->
                recipe.copy(fill = recipe(Kind.Action, context).parts?.title?.color)
            else -> recipe.copy(fill = colors.disabled)
        }

    override fun recipe(kind: Kind, context: Context): Recipe {
        val recipe = defaultRecipe(this, kind, context)
        val tabs = context.container == GroupKind.TabBar
        return when (kind) {
            Kind.SwitchTrack,
            Kind.SwitchThumb,
            Kind.SliderTrack,
            Kind.SliderThumb -> control(kind, context)
            Kind.Action -> glasses.action(recipe, context)
            // The buttons of the header are glass, which shows only what lies behind the bar.
            Kind.Bar -> if (tabs) recipe.copy(shape = CircleShape) else recipe.copy(material = null)
            Kind.Float ->
                if (context.container == GroupKind.List) recipe.copy(materials.opened) else recipe
            Kind.Menu -> recipe.copy(glasses.hanging)
            Kind.SubmenuMark,
            Kind.ChoiceMark -> marked(recipe, kind, context)
            Kind.Picture -> picture(recipe, context)
            Kind.Dialog ->
                recipe.copy(
                    glasses.alert,
                    alertShape,
                    parts =
                        recipe.parts?.run {
                            copy(
                                title = title.copy(text.title, room = alertTitle),
                                quiet = quiet.copy(text.caption, room = alertText),
                            )
                        },
                )
            Kind.Notice -> recipe.copy(glasses.still)
            else -> grouped(recipe, kind, context)
        }
    }

    private fun grouped(given: Recipe, kind: Kind, context: Context): Recipe {
        // The words of a control stay as they are when it is switched off.
        val recipe =
            if (kind == Kind.Switch || kind == Kind.Slider)
                defaultRecipe(this, kind, context.copy(enabled = true))
            else given
        return when (context.container) {
            GroupKind.TabBar -> tab(recipe, context)
            GroupKind.Section -> glasses.section(recipe, kind, context)
            else ->
                when (kind) {
                    Kind.Pick -> hanging(recipe, option)
                    Kind.ScrollThumb -> recipe.copy(fill = scrollThumb)
                    else -> recipe
                }
        }
    }

    override fun Modifier.passes(shape: Shape, at: () -> Float) = slide(shape, at)

    override val title: Modifier.(Boolean, Dp, ScrollableState, () -> Float) -> Modifier =
        { small, side, scroll, goal ->
            val edge = spacing.edge
            // Below the letters of the large title there are 8 more in its line.
            val room =
                if (small) padding(vertical = edge)
                else padding(start = side, end = side, bottom = 8.dp)
            room.then(Title(small, scroll, goal))
        }

    override fun Modifier.mark(
        goal: () -> Rect?,
        held: () -> Boolean,
        appearance: Appearance,
    ) = then(Mark(goal, held, appearance))

    override fun bars(appearance: Appearance, last: Bars?): Bars = GlassBars(appearance, last)
}

/** The glass skin as it is without any choice. See docs/skin_glass.md. */
val GlassSkin: Skin = Glassy(tinted = false, solid = false)

/** The glass skin with the choices in [kept], and what it offers. See docs/skin_glass.md. */
fun glassSkin(kept: Map<String, Float>): Offer {
    val tinted = kept["glass.look"] == 1f
    val solid = kept["glass.solid"] == 1f
    // The switch stands first, since it turns the look off.
    val reduce = Switch(Id("glass.solid"), "Reduce transparency", solid)
    val looks = listOf("Clear", "Tinted")
    val look = Choice(Id("glass.look"), "Look", looks, if (tinted) 1 else 0, enabled = !solid)
    return Offer(Glassy(tinted, solid), listOf(reduce, look))
}
