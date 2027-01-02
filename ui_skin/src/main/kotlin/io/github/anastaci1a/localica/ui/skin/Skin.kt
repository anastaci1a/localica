package io.github.anastaci1a.localica.ui.skin

import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Indication
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Icon
import kotlin.time.Duration

/**
 * How everything looks and moves. A skin gives six basics, and a recipe for every kind follows from
 * them (P2.1). It also draws [icons], and says once for the whole app where a [menu], a [dialog]
 * and a [notice] rest, the notice at the bottom. It holds no state and has no composable function
 * (P2.3). See docs/ui_skin.md.
 */
interface Skin {
    val materials: Materials
    val shapes: Shapes
    val text: TextStyles
    val colors: Colors
    val spacing: Spacing
    val motion: Motion

    /** The drawing of each icon it knows, in a square of [Spacing.icon]. See docs/ui_skin.md. */
    val icons: Map<Icon, Shape>
    val menu: Place
    val dialog: Place.Fixed
    val notice: Place.Fixed

    /** Whether it asks for solid surfaces, as a phone can. */
    val solid: Boolean
        get() = false

    /** How [kind] looks in [context]. A skin replaces this only where the default is not enough. */
    fun recipe(kind: Kind, context: Context): Recipe = defaultRecipe(this, kind, context)

    /** How a text looks that is as [far] as that, from 0 to 1, on its way between two styles. */
    fun between(from: TextStyle, to: TextStyle, far: Float): TextStyle = lerp(from, to, far)

    /**
     * One wave of the light, from the [gray] of a cover to [color], that is laid on all that waits.
     * The brush repeats, and the page sets its size. See docs/ui_skin.md.
     */
    fun light(color: Color, gray: Color): Brush

    /**
     * Carries a part of the header between its docked place, where it is laid out, and its large
     * one. A skin replaces this to move the part its own way (P2.2). See docs/ui_skin.md.
     */
    fun Modifier.travel(way: Way): Modifier = carry(way)

    /**
     * Moves a page of a chain. [at] says where it is, read while it is drawn: 0 where it comes
     * from, 1 at rest, 2 covered by the next. The [shape] is that of the screen. See
     * docs/ui_skin.md.
     */
    fun Modifier.passes(shape: Shape, at: () -> Float): Modifier = shift(at)

    /**
     * The large title in its room at the top of the page, with the margin of the page, or the small
     * one beside the buttons of the bar. The goal is how much of that room has passed as the scroll
     * moves the page, and below 0 while the page is pulled past its top. Null, as by default, if
     * the skin has one title, which [travel] carries. See docs/ui_skin.md.
     */
    val title:
        (Modifier.(
            small: Boolean,
            margin: Dp,
            scroll: ScrollableState,
            goal: () -> Float,
        ) -> Modifier)?
        get() = null

    /**
     * The room around the bar at the top of a sheet in a window so [wide], where signs cancel and
     * confirm it, or null if it has words at its bottom, as a dialog.
     */
    fun signs(wide: Dp): PaddingValues? = null

    /** How a sheet lies at the bottom of the [window]. */
    fun sheet(window: Window): Low = Low(shapes.sheet)

    /**
     * How a finger slides among the final actions of what opens as [kind], or the items of a menu.
     * The lift does the one it is on, wherever it started. Null if it cannot. See docs/opening.md.
     */
    fun roams(kind: Kind): Slides? = null

    /**
     * What the page and its bars make of each other, for as long as [appearance] stays. The tab bar
     * goes on from the tone that it had in [last].
     */
    fun bars(appearance: Appearance, last: Bars? = null): Bars = Bars(appearance.tone)

    /**
     * Marks the chosen one of the tabs that this draws. The [goal] is the box of that tab, or where
     * a finger wants the mark as long as it is [held]. By default only the recipe of a tab says
     * which one is chosen. See docs/ui_renderer.md.
     */
    fun Modifier.mark(
        goal: () -> Rect?,
        held: () -> Boolean,
        appearance: Appearance,
    ): Modifier = this
}

/**
 * A finished [skin] and the [options] that an app shows for it, each with its value now. A skin
 * that has any is made by a function of the values kept, by id. See docs/ui_skin.md.
 */
class Offer(val skin: Skin, val options: List<Element> = emptyList())

/**
 * How a finger slides among what it can choose. That lights after a [rest]. In what scrolls it then
 * keeps the finger until that has gone as far as this [holds] it. The finger feels a tick at each
 * new one, but at the [first] only if that says so, and never at one it starts on. The [look] is
 * one below all that have no material of their own. It goes to the one of them that is lit, its
 * goal, and [stays] there after the lift.
 */
class Slides(
    val rest: Duration = Duration.ZERO,
    val holds: Dp = 0.dp,
    val stays: Duration = Duration.ZERO,
    val first: Boolean = false,
    val look: Modifier.(goal: () -> Rect?, appearance: Appearance) -> Modifier = { _, _ -> this },
)

/**
 * What the page and the bars over it make of each other: the tones of the words that lie on the
 * page itself in the header, of the surfaces in the [header] and of the [tabs]. By default all have
 * the phone's [tone]. See docs/ui_skin.md.
 */
open class Bars(tone: Tone) {
    open val title: Tone = tone
    open val header: Tone = tone
    open val tabs: Tone = tone

    /**
     * Lets the page, which this draws, go out of sight at its bars while it is moved by [scroll].
     * The header reaches as far as [top] says, and the tab bar as [bottom] does, which is zero
     * without one. A [page] has this recipe, and by default stays as it is. It is recorded as the
     * [appearance] has it `behind`, and drawn with what [lands] on it below the fade. Without a
     * recipe this is what scrolls in a thing that opened, below its title and its final actions.
     * That has no color, so it gets weaker itself.
     */
    open fun Modifier.fade(
        page: Recipe?,
        appearance: Appearance,
        top: () -> Dp,
        bottom: () -> Dp,
        scroll: ScrollableState,
        lands: DrawScope.() -> Unit = {},
    ): Modifier =
        if (page != null)
            drawWithContent {
                appearance.behind.record { this@drawWithContent.drawContent() }
                drawContent()
                lands()
            }
        else
            graphicsLayer {
                if (scroll.canScrollBackward || scroll.canScrollForward)
                    compositingStrategy = CompositingStrategy.Offscreen
            }
                .drawWithContent {
                    drawContent()
                    if (scroll.canScrollBackward) weaker(top())
                    if (scroll.canScrollForward) rotate(degrees = 180f) { weaker(bottom()) }
                }

    /**
     * Marks where a dialog cuts what this draws, of which so much is [left] below. By default
     * nothing does.
     */
    open fun Modifier.cut(left: () -> Dp): Modifier = this
}

/** Up to this share of its height a bar weakens what lies below it alike. */
private const val ALIKE = 0.75f

/** Takes from what is drawn as far as a bar at the top is [high], and less where it ends. */
private fun DrawScope.weaker(high: Dp) {
    val end = high.toPx()
    val much = Color.Black.copy(alpha = 0.9f)
    val less = Brush.verticalGradient(ALIKE to much, 1f to Color.Transparent, endY = end)
    drawRect(less, size = size.copy(height = end), blendMode = BlendMode.DstOut)
}

/**
 * What a sheet lies in: a window of this [size], the parts of it that the phone needs at its [top]
 * and its [bottom], and the radius of its round [corner], which is 0 without one.
 */
data class Window(val size: DpSize, val top: Dp, val bottom: Dp, val corner: Dp)

/**
 * How a sheet lies: in this [shape], with a [gap] to the edges of the window, and [most] high. If
 * its content needs more, a finger that pulls it up makes it at last so [tall] and as wide as the
 * window, if that is higher. Past that it [gives] ever less, and never more than that.
 */
class Low(
    val shape: Shape,
    val gap: Dp = 0.dp,
    val most: Dp = Dp.Infinity,
    val gives: Dp = 0.dp,
    val tall: Dp = 0.dp,
)

/**
 * The surfaces: the page, what floats over it, what has [opened] over it, a submenu, which is
 * [nested] over two, and the [veil] that dims what a sheet or a dialog covers. What dims the page
 * behind the menu of a row is [held], if anything does.
 */
data class Materials(
    val content: Material,
    val floating: Material,
    val opened: Material,
    val nested: Material,
    val veil: Material,
    val held: Material? = null,
)

/**
 * One surface. [rest] draws it in [shape], in [fill] or in its own color when that is null. [touch]
 * is how it answers a finger. [appear] draws something that opens and closes, the whole [way]
 * between its two places, and by default ends in [rest] (P2.2). See docs/ui_skin.md.
 */
interface Material {
    fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier

    /**
     * A skin that replaces this makes no new shape or clip for a frame, lets a touch in only inside
     * the box of the moment, or where the thing rests if it takes its [Source], and calls
     * [Way.onRest] when the thing stands.
     */
    fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier = grow(shape, motion, way) { rest(it, fill, appearance) }

    /** Whether what something grows out of is not drawn while that is there. */
    val hidesSource: Boolean
        get() = false

    fun touch(appearance: Appearance): Indication
}

/** One color in its light and its dark value. There is no color without both (P1.6). */
data class Shade(val light: Color, val dark: Color) {
    fun at(tone: Tone): Color =
        when (val share = tone.dark) {
            0f -> light
            1f -> dark
            else -> lerp(light, dark, share)
        }
}

/**
 * The outline of a control and of its parts, of the bars at the top and bottom, of each thing that
 * opens, of the marks: those that lead into a [submenu] or a further page and [back], the [arrows]
 * beside the value of a choice, the [check] before the chosen item of its menu, which also confirms
 * a sheet, the one that [cancels] a sheet, and the one that [leaves] a page, and of a [picture].
 */
data class Shapes(
    val control: Shape,
    val bar: Shape,
    val menu: Shape,
    val sheet: Shape,
    val dialog: Shape,
    val submenu: Shape,
    val back: Shape,
    val arrows: Shape,
    val check: Shape,
    val cancels: Shape,
    val picture: Shape,
    val leaves: Shape = back,
)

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

/**
 * Every size and gap a skin has. No recipe and no screen holds another one. All of a page keeps
 * [page] to the sides of a window of that width, and its tiles are [tiles] apart, across and down,
 * down at least a [gap]. What is so high at its [bottom] keeps that to the sides and from below,
 * and what lies above it has the same sides. A [sheet], [dialog] and [notice] are that wide where
 * the window allows. In a list that floats a picture is [floatPicture] large. The track of a slider
 * leaves its [ends] free, by default as far as the middle of the [thumb] goes. The words in a row
 * of a section keep [row] above and below them. A row that leads to a further page ends with a mark
 * in a column [further] wide, or without both. Each mark of a row is [grown] times as large, and so
 * is its column. A section keeps [blocks] above it if it has no title and is not the first group,
 * and below it if it has no description. The thumb of a scroll bar keeps [bar] to the side and to
 * the ends of its way. Without one it lies in the middle of [edge], and keeps [gap] there. A finger
 * can take it up to [reach] above and below it. A page past its end shortens the thumb, but not
 * below [pulled]. A button that floats takes a finger in its [cell], on what it lies on.
 */
data class Spacing(
    val edge: Dp,
    val gap: Dp,
    val touch: Dp,
    val icon: Dp,
    val picture: Dp,
    val switch: DpSize,
    val thumb: DpSize,
    val track: Dp,
    val line: Dp,
    val scroll: DpSize,
    val scrollHeld: DpSize,
    val menu: Menu,
    val sheet: Dp,
    val dialog: Dp,
    val notice: Dp,
    val cell: Dp = touch,
    val floatPicture: Dp = picture,
    val ends: Dp = thumb.width / 2,
    val row: Dp = gap,
    val blocks: Dp = 0.dp,
    val bar: Dp? = null,
    val reach: Dp = 0.dp,
    val pulled: Dp = scrollHeld.height,
    val further: Dp? = null,
    val grown: Density.() -> Float = { 1f },
    val page: (window: Dp) -> Dp = { edge },
    val tiles: (window: Dp) -> DpSize = { DpSize(page(it), page(it)) },
    val bottom: (height: Dp) -> Dp = { edge },
    val tabs: Tabs = Tabs(edge, gap),
    val header: Buttons = Buttons(touch, edge, edge, gap, apart = 0.dp),
    val floats: Buttons = Buttons(touch, edge, edge, gap, apart = edge),
)

/**
 * How buttons lie in a header or float over a page: at least [height] high, with [alone] beside an
 * icon that has a surface to itself. Those that share one have [side] beside them and are [gap]
 * apart. The surfaces are [apart] from each other. While pages move, each [forms] so. Without that,
 * one in a header fades, and one that floats is there at once.
 */
data class Buttons(
    val height: Dp,
    val alone: Dp,
    val side: Dp,
    val gap: Dp,
    val apart: Dp,
    val forms: Forms? = null,
)

/**
 * How a menu lies: [edge] from the safe area above and below, and [beside] the row it is that of.
 * That of a row as wide as the window lies at the left, or at the start if it is [mirrored]. It is
 * as wide as its widest item, but within [width]. It leaves its [ends] free above and below its
 * items, which are at least [height] high, and scrolls if it were higher than [most]. An icon is
 * [gap] from the words, and so are the column of the arrows into a submenu, which is [arrow] wide,
 * and that of the check mark, which is [check] wide. With letters that many times as large, the
 * mark lies [past] the middle of its column. In the row of a choice the arrows are [value] from the
 * value, in a column that is [arrows] wide. Both are a [button] that goes so far [around] them, to
 * the start and above and below. A menu is [behind] times its size under its submenu, which starts
 * a [step] above its item, but at least as far from the end at which the menu opened.
 */
data class Menu(
    val height: Dp,
    val gap: Dp,
    val arrow: Dp,
    val width: ClosedRange<Dp>,
    val edge: Dp,
    val beside: Dp = 0.dp,
    val mirrored: Boolean = false,
    val ends: Dp = 0.dp,
    val most: Dp = Dp.Infinity,
    val check: Dp = arrow,
    val past: (Float) -> Dp = { 0.dp },
    val value: Dp = gap,
    val arrows: Dp = arrow,
    val around: DpSize = DpSize.Zero,
    val button: Shape = RectangleShape,
    val step: Dp = 0.dp,
    val behind: Float = 1f,
)

/**
 * How tabs lie in their bar: [inset] from its surface, [gap] apart or that much over each other,
 * with [edge] beside their words. The surface reaches the edges of the window, and only the tabs
 * keep the margin.
 *
 * A bar that [floats] keeps the margin of the bottom around it. Its tabs are at least as large as
 * [least], and it is as wide as they need. Or it [fills] its room, by how many tabs there are and
 * whether a list floats on every tab. Then each has its [share] of that room, and they lie evenly.
 */
data class Tabs(
    val edge: Dp,
    val gap: Dp,
    val inset: Dp = 0.dp,
    val least: DpSize = DpSize.Zero,
    val floats: Boolean = false,
    val fills: (count: Int, attached: Boolean) -> Boolean = { _, _ -> true },
    val share: (count: Int, room: Dp) -> Dp = { count, room -> room / count },
)

/**
 * How things travel, how long a scroll bar and a notice stay, how long a page that opens or lands
 * [wait]s at most for its pictures, and how long the [light] takes for one [wave], which is so many
 * widths of the page long. Times are the skin's (P2.4).
 */
interface Motion {
    val stay: Duration
    val noticeStays: Duration
    val wait: Duration
    val light: Duration
    val wave: Float

    /**
     * When the place at [line] and [column] of the part in view is let in, after the first. That
     * part has so many [lines] and [columns].
     */
    fun turn(line: Int, column: Int, lines: Int, columns: Int): Duration

    fun <T> move(): FiniteAnimationSpec<T>

    /** How something that opens and closes gets and loses its strength on its way. */
    fun <T> fade(): FiniteAnimationSpec<T> = move()

    /** How something open and the rows of a page go to the size and the order of new content. */
    val change: FiniteAnimationSpec<IntOffset>
        get() = move()

    /** How a sheet goes on by itself. A finger may have let it go [fast]. */
    fun <T> slide(fast: Boolean): FiniteAnimationSpec<T> = move()

    /** How a menu goes behind its submenu when that is [open], and comes back. */
    fun <T> stack(open: Boolean): FiniteAnimationSpec<T> = move()

    /** How a page of a chain goes from one place to the next, by its share of the way. */
    val passes: FiniteAnimationSpec<Float>
        get() = move()

    /** How a tab gives way to another. Null is at once. */
    val tabs: Fade?
        get() = null

    /** How a switch goes over to its other side without a finger. */
    fun <T> cross(): FiniteAnimationSpec<T> = move()

    /** How the track of a switch gets its color when it goes [on] or off. */
    fun <T> track(on: Boolean): FiniteAnimationSpec<T> = cross()

    /** How a scroll bar comes when it is [on], and goes. Null is at once. */
    fun <T> bar(on: Boolean): FiniteAnimationSpec<T>? = move()

    /** How the thumb of a scroll bar grows when it is [held], and back. */
    fun <T> grip(held: Boolean): FiniteAnimationSpec<T> = move()

    /** How long a finger rests on that thumb to have it. Null if it goes along the bar instead. */
    val hold: Duration?
        get() = null

    /**
     * How fast a page flies on for each window that it is long, when a finger lets go of that thumb
     * at this [speed]. Both are in dp a second. By default the page stops.
     */
    fun lift(speed: Float): Float = 0f

    /** How such a flight gets slower, in dp. */
    val flight: DecayAnimationSpec<Float>
        get() = exponentialDecay()

    /**
     * How what scrolls comes back from past its end, in dp. Null if it does there what the phone
     * does. See docs/ui_skin.md.
     */
    val back: FloatAnimationSpec?
        get() = null
}

/**
 * How a tab looks on its way, which [lasts] so long at an even pace: its [alpha] and its [scale]
 * where it is at 0 before it comes, at 1 when it rests, and at 2 when it is gone below another. See
 * docs/ui_skin.md.
 */
class Fade(val lasts: Duration, val alpha: (at: Float) -> Float, val scale: (at: Float) -> Float)

/**
 * What a surface is drawn for: its [tone], whether the phone or the skin asks for [solid] surfaces,
 * and what lies [behind] this one, recorded where `topLeft` has it in the window. A page is also
 * there with the [flights] that close into it, as [flown]. The renderer fills it in; a screen never
 * sees it.
 */
data class Appearance(
    val tone: Tone,
    val solid: Boolean,
    val behind: GraphicsLayer,
    val flown: GraphicsLayer = behind,
    val flights: () -> List<Source> = ::emptyList,
) {
    /** Whether what closes lies in this [part] of the window. It draws anew as that changes. */
    fun meets(part: IntRect) = derivedStateOf { flights().any { it.lies.overlaps(part) } }.value

    /** What a surface that shows this [part] of the window reads. */
    fun page(part: IntRect) = if (meets(part)) flown else behind
}

/**
 * How [dark] a surface and what lies on it are, from 0 to 1. It is one of the two that the phone
 * can be set to, or in a bar one that changes while it is drawn. See docs/ui_skin.md.
 */
@Stable
interface Tone {
    val dark: Float

    object Light : Tone {
        override val dark = 0f
    }

    object Dark : Tone {
        override val dark = 1f
    }
}
