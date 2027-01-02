package io.github.anastaci1a.localica.ui.renderer

import android.graphics.Paint
import android.graphics.Rect as Bounds
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.resolveAsTypeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Stacked
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.faded
import io.github.anastaci1a.localica.ui.skin.scale
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Section
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text

/**
 * What everything on the screen is given. [opens] is told the element whose menu a tap asks for,
 * with its group and place. All lies [on] a thing of that kind, and answers as its [surface] does.
 * [room] is what a page, a bar and the words in a list keep to their sides, [tiles] the gap between
 * two tiles, [picture] the size of one in a line, and [texts] how a text looks in what opened, and
 * the words of a notice. A [button] is as high as that at least, and has its width to both sides.
 * What opened has a [shape], and a submenu is [stacked] on its menu where the skin lets its title
 * stand for the item.
 */
internal data class Stage(
    val skin: Skin,
    val appearance: Appearance,
    val bars: Bars,
    val pictures: Pictures,
    private val held: MutableMap<Id, Float>,
    private val lies: MutableMap<Any, Pair<Id, LayoutCoordinates>>,
    private val fades: MutableMap<Id, State<Float>>,
    private val sources: MutableMap<Id, Source>,
    val onEvent: (Event) -> Unit,
    /** Each page puts its own in the place of this one, with which a bar shows all at once. */
    val arrival: Arrival = Arrival(LazyGridState(), { skin }, { false }),
    private val icons: MutableMap<Icon, Outline> = mutableMapOf(),
    val room: Dp = skin.spacing.edge,
    val tiles: DpSize,
    val picture: Dp = skin.spacing.picture,
    val texts: Layout? = null,
    val button: DpSize = DpSize(skin.spacing.edge, skin.spacing.touch),
    val on: Kind = Kind.Page,
    val surface: Material = skin.materials.content,
    val shape: Shape = RectangleShape,
    val opens: (Element, Id, Int) -> Unit,
    /** How the surfaces of buttons here come and go, if they do. */
    val way: Way? = null,
    /** Whether something around could take a finger now (P6.4). */
    val scrolls: () -> Boolean = { false },
    /** What a finger can slide among in what opened. A page has none. */
    val goals: Goals? = null,
    val closes: Boolean = false,
    /** What moves the sheet that this is in. */
    val sliding: Sliding? = null,
    val stacked: Stacked? = null,
    /** How high the title of a submenu is, known before it is placed. */
    val title: Ref<Int>? = null,
    /** What the glass of a menu that closes into something here shows. That into the last one. */
    val floors: List<GraphicsLayer> = emptyList(),
) {
    /** A menu that closes leaves every touch to what lies below (P6.3). */
    val yields = closes && on == Kind.Menu

    /** The value of each control that a finger has, and only as long as it has it (P3.3). */
    val live: Map<Id, Float> = held

    /** Where each element in view lies, for what opens from it. Of two with one id the last one. */
    val places: Map<Id, LayoutCoordinates>
        get() =
            lies.filter { (own, lies) -> sources[lies.first]?.isAt(own) != false }.values.toMap()

    /** What the skin is asked with for what lies here. */
    fun asks(container: GroupKind, tile: Boolean = false) = Context(container, on, tile = tile)

    /** This stage for what lies on the [surface] of a [kind], or this one if that has none. */
    @Composable
    fun on(kind: Kind, surface: Material?): Stage =
        if (surface == null) this
        else remember(this, kind, surface) { copy(on = kind, surface = surface) }

    /** The surface that buttons share here. They have none of their own but on the page. */
    val bed: Recipe
        get() = if (on == Kind.Page) skin.recipe(Kind.Float, asks(GroupKind.Toolbar)) else Recipe()

    /** Whether what [state] scrolls or something around that could take a finger now. */
    fun scrolls(state: ScrollableState) =
        state.canScrollForward || state.canScrollBackward || scrolls()

    /** A finger that gives the control [id] its [value], which [onEnd] still finds in [live]. */
    fun finger(
        id: Id,
        value: (travel: Float, at: Float) -> Float,
        onEnd: (inside: Boolean?, furthest: Float) -> Unit,
    ) =
        Finger(
            onTravel = { travel, at -> held[id] = value(travel, at) },
            onEnd = { inside, furthest ->
                onEnd(inside, furthest)
                held -= id
            },
        )

    /** Keeps where the element [id] lies as long as that is there, and draws it as it [Fades]. */
    @Composable
    fun Modifier.placed(
        id: Id,
        own: Ref<LayoutCoordinates> = remember(id) { Ref() },
    ): Modifier {
        // The one that is placed or chosen last is the last one.
        val counts = {
            own.value?.let {
                lies -= own
                lies[own] = id to it
            }
        }
        DisposableEffect(id) { onDispose { lies -= own } }
        if (way?.goal?.invoke() == 1f) SideEffect { counts() }
        return onPlaced {
            own.value = it
            counts()
        }
            .faded {
                if (sources[id]?.run { stays || taken || !isAt(own) } == true) 1f
                else fades[id]?.value ?: 1f
            }
    }

    /**
     * The surface of [recipe] with all that lies on it, the [buttons]. While the menu of one of
     * them has it taken, nothing is drawn here. Each such menu draws what lies on it, in a picture
     * of its own, because each flies and fades by itself. That of a row draws the surface too.
     */
    @Composable
    fun Modifier.bears(buttons: List<Element>, recipe: Recipe): Modifier {
        val ids = buttons.map { it.id.glass }
        var box = this
        val owns = ids.map { key(it) { remember { Ref<LayoutCoordinates>() } } }
        for ((id, own) in ids.zip(owns)) key(id) { box = box.placed(id, own) }
        val taking = ids.zip(owns).mapNotNull { (id, own) -> sources[id]?.takeIf { it.isAt(own) } }
        if (taking.isEmpty()) return box.surface(recipe, this@Stage)
        val floor = rememberGraphicsLayer()
        for (source in taking) key(source) {
            val picture = rememberGraphicsLayer()
            SideEffect {
                source.picture = picture
                source.recipe = recipe
                source.floors = floors.ifEmpty { listOf(appearance.flown, floor) }
                source.way = way
            }
            DisposableEffect(Unit) {
                // A flight that has begun goes on where it was.
                onDispose { if (source.flight == null) source.floors = emptyList() }
            }
        }
        if (taking.any { it.taken && !it.covered }) {
            if (floors.isEmpty()) box = box.holds(floor, this@Stage)
            box = box.drawWithContent {
                // The menu lies on no sheet, so its button is drawn for it as small as it is seen.
                val seen = checkNotNull(owns.first().value).scale
                for (source in taking) source.picture?.record {
                    scale(seen, Offset.Zero) { this@drawWithContent.drawContent() }
                }
            }
        }
        // Compose tells this to what reads it after the layout and before it draws.
        box = box.onGloballyPositioned { for (source in taking) source.at = it.positionInRoot() }
        return if (taking.any { it.taken && !it.stays }) box else box.surface(recipe, this@Stage)
    }

    /** What closes now into what is kept without that in [floor]. */
    fun flights(floor: GraphicsLayer): List<Source> =
        sources.values.filter { it.flight != null && it.floors.last() === floor }

    /**
     * What the skin is told of the button [id], if any, as long as what opened from it is there. A
     * row [stays]. Once that is not [open] any more, the button is the control that had the id
     * then.
     */
    @Composable
    fun source(id: Id?, stays: Boolean, open: Boolean): Source? {
        if (id == null) return null
        val source = remember(id) { Source(stays) }
        DisposableEffect(id) {
            sources[id] = source
            onDispose { sources -= id }
        }
        SideEffect {
            source.holder =
                if (open) null
                else
                    source.holder ?: lies.entries.lastOrNull { it.value.first == id }?.key ?: source
        }
        return source
    }

    /**
     * Fades the element [id], if any, out while it is [gone], as what it opened is there, and else
     * in again.
     */
    @Composable
    fun Fades(id: Id?, gone: Boolean) {
        if (id == null) return
        val fade = animateFloatAsState(if (gone) 0f else 1f, skin.motion.move())
        DisposableEffect(id) {
            fades[id] = fade
            onDispose { fades -= id }
        }
    }

    /** One outline for each icon, because all have one size. */
    fun DrawScope.outline(icon: Icon) =
        icons.getOrPut(icon) {
            skin.icons.getValue(icon).createOutline(size, layoutDirection, this)
        }
}

/** Where the glass lies that the button of this id is on, under an id of its own. */
internal val Id.glass
    get() = Id("$value.glass")

/** This stage for a surface that lies over what is [recorded] in a layer of its own. */
@Composable
internal fun Stage.over(scrolls: () -> Boolean = this.scrolls): Stage {
    val behind = rememberGraphicsLayer()
    return remember(this) {
        val own = appearance.run { Appearance(tone, solid, behind) }
        copy(appearance = own, scrolls = scrolls)
    }
}

/** This stage for what has a [tone] of its own, or keeps another [room] to its sides. */
@Composable
internal fun Stage.at(tone: Tone = appearance.tone, room: Dp = this.room): Stage =
    remember(this, tone, room) { copy(appearance = appearance.copy(tone = tone), room = room) }

/**
 * Keeps in [layer] all that this draws, and its place and size in the window. A layer that moves is
 * not drawn anew, so what is drawn here does not know the place. Nor is it recorded anew with what
 * lies beside it.
 */
internal fun Modifier.recorded(layer: GraphicsLayer): Modifier = onGloballyPositioned {
    layer.topLeft = it.positionInRoot().round()
    layer.pivotOffset = Offset.Zero
    layer.scaleX = it.scale
    layer.scaleY = it.scale
}
    .graphicsLayer()
    .drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawContent()
    }
    .graphicsLayer()

/** What follows from its control now: from the finger's value, or from the described one. */
internal fun <T> Live<T>.now(live: Map<Id, Float>): T = of(live[source] ?: rest)

/** What the page of this screen is asked with: a section as soon as it holds one. */
internal val Screen.ground
    get() = if (content.any { it is Section }) GroupKind.Section else GroupKind.List

/** This element, or what it is now if it follows a control. */
internal fun Element.now(live: Map<Id, Float>): Element =
    if (this is Following) this.live.now(live) else this

/** This recipe with a fill that goes to its color as the skin [moves] it. */
@Composable
internal fun Recipe.eased(
    stage: Stage,
    moves: AnimationSpec<Color> = stage.skin.motion.move(),
): Recipe {
    val goal = fill?.at(stage.appearance.tone) ?: return this
    val color by animateColorAsState(goal, moves)
    return copy(fill = Shade(color, color))
}

/** How high a capital is, which its font says and the line does not. */
@Composable
internal fun TextStyle.capital(): Dp {
    val font by
        LocalFontFamilyResolver.current.resolveAsTypeface(
            fontFamily,
            fontWeight ?: FontWeight.Normal,
        )
    return with(LocalDensity.current) {
        val paint =
            Paint().apply {
                typeface = font
                textSize = fontSize.toPx()
            }
        Bounds().also { paint.getTextBounds("H", 0, 1, it) }.height().toDp()
    }
}

/** What the words of an element in [place] keep to their sides. */
private fun Stage.side(place: Context): Dp =
    if (place.container == GroupKind.Toolbar) button.width
    else if (place.container == GroupKind.TabBar) skin.spacing.tabs.edge
    else if (place.tile) tiles.width / 2 else room

/**
 * The height and the room of [element] inside its box, or around that of a tile. Its [words]
 * without a room of their own keep [Stage.room] to the sides of a list, and in a tile half of
 * [Stage.tiles]. Those of the [first] and of the [last] row keep at least the same above and below
 * their letters.
 */
@Composable
internal fun Modifier.room(
    element: Element,
    place: Context,
    stage: Stage,
    words: Lettering,
    first: Boolean = false,
    last: Boolean = false,
): Modifier {
    val spacing = stage.skin.spacing
    val side = stage.side(place)
    // A switch and a picture end below the words beside them.
    val low = last && (element is Switch || (element as? Action)?.image is Picture)
    // No finger taps a text, so in what opens it is only as high as its room asks, and what comes
    // before it leaves the room above.
    val close = element is Text && stage.texts != null
    return heightIn(if (close) 0.dp else stage.button.height)
        .then(if (first && last) Modifier.wrapContentHeight() else Modifier)
        .paddingFromBaseline(
            if (first) stage.room + words.style.capital() else Dp.Unspecified,
            if (last) stage.room else Dp.Unspecified,
        )
        .then(
            words.room
                ?: Modifier.padding(
                    side,
                    if (close) 0.dp else spacing.gap,
                    side,
                    if (low) stage.room
                    else if (place.tile) stage.tiles.height - spacing.gap else spacing.gap,
                )
        )
}

/**
 * The surface of [recipe]: its material, or its flat fill if it has none, or none at all. A
 * material comes and goes on the way of the [stage], if that has one.
 */
internal fun Modifier.surface(recipe: Recipe, stage: Stage): Modifier =
    recipe.material?.run {
        if (stage.way == null) rest(recipe.shape, recipe.fill, stage.appearance)
        else appear(recipe.shape, recipe.fill, stage.appearance, stage.skin.motion, stage.way)
    }
        ?: recipe.fill?.let { clip(recipe.shape).background(it.at(stage.appearance.tone)) }
        // A clip is a layer, and in a rectangle a touch keeps inside without one.
        ?: if (recipe.shape == RectangleShape) this else clip(recipe.shape)
