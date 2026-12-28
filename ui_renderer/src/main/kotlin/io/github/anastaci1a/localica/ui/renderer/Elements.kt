package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Image
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt

/** Compose keeps seven elements of each type to use them again. So many types keep a window. */
private const val TYPES = 3

/**
 * The groups in the [content] of [screen] on [surface], as rows or as tiles, scrolled as [list]
 * says: the page, and each thing that opens. It leaves [room] around them, and [top] comes first.
 * While it [passes], no line in view stays. Its rows may be the [first] or the [last] of a thing.
 */
@Composable
internal fun Page(
    screen: Screen,
    list: LazyGridState,
    stage: Stage,
    room: PaddingValues,
    modifier: Modifier = Modifier,
    passes: () -> Boolean = { false },
    surface: Material = stage.skin.materials.content,
    content: List<PageGroup> = screen.content,
    first: Boolean = false,
    last: Boolean = false,
    top: @Composable () -> Unit = {},
) {
    val skin = stage.skin
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    // Derived, so a finger on a slider lays the page out only when it changes the number.
    val columns by
        remember(screen) {
            derivedStateOf {
                screen.content
                    .firstNotNullOfOrNull { (it as? ElementList)?.columns }
                    ?.now(stage.live) ?: 1
            }
        }
    fun <T> move() = skin.motion.move<T>()
    val arrival = arrival(list, skin, stage.appearance, passes)
    val own = remember(stage, arrival) { stage.copy(arrival = arrival) }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier.filtered(arrival),
        list,
        contentPadding = room,
    ) {
        fun line(key: Any, content: @Composable (Modifier) -> Unit) =
            item(key, { GridItemSpan(maxLineSpan) }) {
                content(Modifier.animateItem(move(), move(), move()))
            }
        // Not the id alone, which in a notice is also that of its words.
        line(screen.id.value to null) { top() }
        for (group in content) {
            group.title?.let { words ->
                line(group.id.value) {
                    Words(
                        words,
                        heading,
                        stage.appearance,
                        it.padding(stage.room, skin.spacing.edge).semantics { heading() },
                    )
                }
            }
            if (group is Toolbar) {
                line(group.id.value to GroupKind.Toolbar) {
                    Box(it.padding(horizontal = skin.spacing.edge)) { Strip(group, surface, own) }
                }
            } else {
                val tile = columns > 1 && (group as? ElementList)?.columns != null
                // Compose asks for the keys a few hundred places around what is in view:
                // RendererTest.
                items(
                    group.elements.size,
                    { group.elements[it].id.value },
                    { GridItemSpan(if (tile) 1 else maxLineSpan) },
                    { it % TYPES },
                ) {
                    val place = Context(GroupKind.List, surface, tile = tile)
                    ElementView(
                        group,
                        it,
                        place,
                        own,
                        Modifier.animateItem(move(), move(), move()),
                        first && group == content.first() && it == 0,
                        last && group == content.last() && it == group.elements.lastIndex,
                    )
                }
            }
        }
    }
}

/**
 * A toolbar or a tab bar on [surface]. What does not fit continues on the next line, but not in a
 * bar that floats. Tabs share the width, or are all as wide as the widest needs where the skin's
 * bar is no wider than they.
 */
@Composable
internal fun Strip(group: Group, surface: Material, stage: Stage) {
    val spacing = stage.skin.spacing
    val tabs = spacing.tabs.takeIf { group is TabBar }
    val hugs = tabs != null && group.elements.size <= tabs.hugged
    val gap = Arrangement.spacedBy(tabs?.gap ?: spacing.gap)
    val inset = Modifier.padding(tabs?.inset ?: 0.dp)
    val elements: @Composable RowScope.() -> Unit = {
        val (kind, share) =
            if (tabs == null) GroupKind.Toolbar to Modifier
            else {
                val width = if (hugs) tabs.least.width else 0.dp
                GroupKind.TabBar to Modifier.weight(1f).sizeIn(width, tabs.least.height)
            }
        for (at in group.elements.indices) {
            key(group.elements[at].id) {
                Box(share, propagateMinConstraints = true) {
                    ElementView(group, at, Context(kind, surface), stage)
                }
            }
        }
    }
    when {
        hugs -> Row(inset.width(IntrinsicSize.Max), gap, content = elements)
        // A FlowRow rounds a gap below zero in two ways, and leaves pixels over at the end.
        tabs?.margin != null -> Row(inset, gap, content = elements)
        else -> FlowRow(inset, gap, Arrangement.spacedBy(spacing.gap)) { elements() }
    }
}

/**
 * Lays the final actions of a thing that opened over its whole width: two in a row if the words of
 * each fit its half, else one on the other with the last on top. See docs/opening.md.
 */
private class Finals(val gap: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val gap = gap.roundToPx()
        val whole = constraints.maxWidth
        val half = (whole - gap) / 2
        val row =
            measurables.size == 2 &&
                measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val pills = measurables.map { it.measure(Constraints.fixedWidth(if (row) half else whole)) }
        val tall = if (row) pills.maxOf { it.height } else pills.sumOf { it.height + gap } - gap
        return layout(whole, tall) {
            var top = 0
            if (row) pills.forEachIndexed { at, pill -> pill.placeRelative(at * (half + gap), 0) }
            else
                for (pill in pills.asReversed()) {
                    pill.place(0, top)
                    top += pill.height + gap
                }
        }
    }
}

/**
 * A thing that opened, on [surface]: its [title] if it has one, what scrolls, and its final
 * actions.
 */
@Composable
internal fun Thing(
    screen: Screen,
    title: Lettering?,
    surface: Material,
    stage: Stage,
    modifier: Modifier,
) {
    val skin = stage.skin
    val edge = skin.spacing.edge
    val last = (screen.content.lastOrNull() as? Toolbar)?.takeIf { it.elements.any() }
    Column(modifier) {
        if (title != null)
            Words(
                screen.title,
                title,
                stage.appearance,
                Modifier.fillMaxWidth()
                    .paddingFromBaseline(top = stage.room + title.style.capital())
                    .padding(stage.room, 0.dp, stage.room, edge)
                    .semantics { heading() },
            )
        Page(
            screen,
            key(screen.id.value) { rememberLazyGridState() },
            stage,
            PaddingValues(),
            Modifier.weight(1f, fill = false),
            surface = surface,
            content = screen.content - listOfNotNull(last),
            first = title == null,
            last = last == null,
        )
        if (last != null)
            Layout(
                {
                    for (at in last.elements.indices) {
                        key(last.elements[at].id) {
                            ElementView(last, at, Context(GroupKind.Toolbar, surface), stage)
                        }
                    }
                },
                // A button at the bottom corner is as far from below as from the side (P2.9).
                Modifier.verticalScroll(rememberScrollState()).padding(edge),
                Finals(skin.spacing.gap),
            )
    }
}

/**
 * How far a menu has moved [down], so that the row that leads back lies where the item was that led
 * there. [item] is the box in the menu of that item, and [scroll] is that of its rows.
 */
internal class Lead(val scroll: ScrollState, val item: Rect, val down: State<Float>)

/** The [Lead] of a menu, which shows the submenu of the item [id] if it is [inside] one. */
@Composable
internal fun lead(id: Id, inside: Boolean, stage: Stage): Lead {
    val own = rememberScrollState()
    val scroll = if (inside) rememberScrollState() else own
    // Until the submenu is laid out, what has this id is still the item.
    val item =
        if (inside)
            remember {
                stage.places.getValue(id).boundsInParent().translate(0f, -own.value.toFloat())
            }
        else Rect.Zero
    return Lead(scroll, item, animateFloatAsState(item.top, stage.skin.motion.move()))
}

/**
 * The rows of a menu, which is [group], on [surface]. All are built at once, so that the widest is
 * known. An icon, or the arrow of a first row that leads back, comes before the words, and the
 * arrow of an item that leads into a submenu after them. Each has a column in every row if one row
 * needs it. While the box moves by its [lead], the rows stand still in the window.
 */
@Composable
internal fun Rows(
    group: Group,
    surface: Material,
    stage: Stage,
    lead: Lead,
    modifier: Modifier,
) {
    val place = Context(GroupKind.List, surface)
    val items = group.elements.filterIsInstance<Action>()
    val back = items.first().id == group.id
    val leads = items.any { it.menu.isNotEmpty() }
    val (wide, tall) = with(LocalDensity.current) { lead.item.size.toDpSize() }
    val still = modifier.offset { IntOffset(0, (lead.item.top - lead.down.value).roundToInt()) }
    Column(still.width(IntrinsicSize.Max).verticalScroll(lead.scroll)) {
        for ((at, item) in items.withIndex()) {
            @Composable
            fun Cell(marked: Boolean) {
                val context =
                    place.copy(role = item.role, enabled = item.enabled, selected = back && at == 0)
                val mark = stage.skin.recipe(Kind.SubmenuMark, context)
                val drawn = if (marked) Modifier.surface(mark, stage.appearance) else Modifier
                Box(drawn.size(stage.skin.spacing.icon))
            }
            val says = Modifier.semantics {
                if (item.menu.isNotEmpty())
                    expand {
                        stage.onEvent(Tapped(item.id))
                        true
                    }
            }
            key(item.id) {
                ElementView(
                    group,
                    at,
                    place,
                    stage,
                    if (at == 0) says.sizeIn(wide, tall) else says,
                    first = at == 0,
                    last = at == items.lastIndex,
                    before = { if (back && item.image == null) Cell(marked = at == 0) },
                    after = { if (leads) Cell(marked = item.menu.isNotEmpty()) },
                )
            }
        }
    }
}

/**
 * The element [at] a place of [group] as its recipe in [place] says: its surface, what it answers,
 * its parts and its control. In a line [before] and [after] stand at its ends. The [first] and the
 * [last] of a thing that opened keep the stage's room above and below their letters.
 */
@Composable
internal fun ElementView(
    group: Group,
    at: Int,
    place: Context,
    stage: Stage,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    before: @Composable () -> Unit = {},
    after: @Composable () -> Unit = {},
) {
    val skin = stage.skin
    val appearance = stage.appearance
    val element = group.elements[at].now(stage.live)
    val (kind, context) =
        when (element) {
            is Action ->
                Kind.Action to
                    place.copy(
                        role = element.role,
                        enabled = element.enabled,
                        icon = element.image is Icon,
                    )
            is Switch ->
                Kind.Switch to
                    place.copy(
                        enabled = element.enabled,
                        selected = Live(element) { it }.now(stage.live),
                    )
            is Pick -> Kind.Pick to place.copy(selected = element.selected)
            is Slider -> Kind.Slider to place.copy(enabled = element.enabled, sort = element.sort)
            is Text -> Kind.Text to place
            is Following -> return
        }
    val recipe = skin.recipe(kind, context)
    // Only a notice has texts and a first row, its words, which look the same if they answer.
    val parts = stage.texts?.takeIf { first || element is Text } ?: recipe.parts ?: return
    val touch = (recipe.material ?: place.surface).touch(appearance)
    val box =
        modifier
            .surface(recipe, appearance)
            .onPlaced { stage.places[element.id] = it }
            .answers(element, touch, stage.onEvent) {
                stage.opens?.invoke(it, group.id, at) ?: stage.onEvent(Tapped(it.id))
            }
            .room(element, place.container, stage, parts.title.style.takeIf { first }, last)
    DisposableEffect(element.id) { onDispose { stage.places -= element.id } }
    if (parts.flow == Flow.Stack) {
        Column(box, Arrangement.Center) {
            Parts(element, parts, Modifier, stage)
            Control(element, context, stage)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            // The words of a tab stay on one line, over its edges if they are long.
            val rest =
                if (context.container == GroupKind.TabBar)
                    Modifier.wrapContentWidth(unbounded = true)
                else Modifier.weight(1f, fill = context.container == GroupKind.List)
            before()
            Parts(element, parts, rest, stage)
            Control(element, context, stage)
            after()
        }
    }
}

/**
 * What a finger and a screen reader can do with [element], a drag aside. A tap on an action with a
 * menu [opens] it and reports nothing.
 */
private fun Modifier.answers(
    element: Element,
    touch: Indication,
    onEvent: (Event) -> Unit,
    opens: (Action) -> Unit,
): Modifier =
    when (element) {
        is Action ->
            clickable(null, touch, element.enabled, role = Role.Button) {
                if (element.menu.isEmpty()) onEvent(Tapped(element.id)) else opens(element)
            }
        is Switch ->
            toggleable(element.selected, null, touch, element.enabled, Role.Switch) {
                onEvent(Switched(element.id, it))
            }
        is Pick ->
            selectable(element.selected, null, touch, role = Role.Tab) {
                onEvent(Tapped(element.id))
            }
        is Slider ->
            progressSemantics(element.value, steps = maxOf(element.steps - 1, 0)).semantics {
                if (!element.enabled) disabled()
                setProgress { element.setTo(it)?.let(onEvent) != null }
            }
        else -> this
    }

/**
 * What [element] shows inside its surface: its image and its words. [modifier] is for the words.
 */
@Composable
private fun Parts(element: Element, layout: Layout, modifier: Modifier, stage: Stage) {
    val skin = stage.skin
    val appearance = stage.appearance
    val action = element as? Action
    val image = action?.image
    val alone = image is Icon && layout.flow == Flow.Icon
    val subtitle = action?.subtitle ?: (element as? Switch)?.subtitle
    // As wide as its row, so that a skin can center it.
    val width = if (layout == stage.texts) Modifier.fillMaxWidth() else Modifier
    @Composable
    fun part(words: String, lettering: Lettering) =
        Words(words, lettering, appearance, width.barred(element.id, image, stage))
    when (image) {
        is Icon ->
            Image(
                stage.icons.getOrPut(image) { painterResource(image.resource) },
                contentDescription = if (alone) element.label else null,
                Modifier.requiredSize(skin.spacing.icon),
                colorFilter = ColorFilter.tint(layout.title.color.at(appearance.tone)),
            )
        is Picture ->
            PictureView(
                image,
                remember(image, stage.pictures, stage.arrival) {
                    Cover(stage.arrival, element.id.value, stage.pictures.kept(image))
                },
                stage.pictures,
                image.preview?.let(::Color) ?: skin.colors.fill.at(appearance.tone),
                if (layout.flow == Flow.Stack) Modifier.fillMaxWidth().aspectRatio(1f)
                else Modifier.requiredSize(skin.spacing.picture),
            )
        null -> Unit
    }
    if (alone) return
    Column(modifier) {
        part(element.label, layout.title)
        subtitle?.let { part(it, layout.quiet) }
    }
    action?.detail?.let { part(it, layout.quiet) }
}

/**
 * Lays a bar over words of the element [id] until the page lets them in. Only a page that opens
 * hides words, and only beside an [image] that it has to wait for.
 */
@Composable
private fun Modifier.barred(id: Id, image: Image?, stage: Stage): Modifier {
    val cover =
        remember(stage.arrival) {
            val waits =
                stage.arrival.opens && image is Picture && stage.pictures.kept(image) == null
            if (waits) Cover(stage.arrival, id.value, null) else null
        } ?: return this
    LaunchedEffect(cover) { cover.arrives() }
    return covered(
        cover,
        stage.skin.shapes.control,
        stage.skin.colors.fill.at(stage.appearance.tone),
    )
}

/** [words] in the color of the phone's tone. */
@Composable
private fun Words(
    words: String,
    lettering: Lettering,
    appearance: Appearance,
    modifier: Modifier = Modifier,
) {
    BasicText(words, modifier, lettering.style.copy(color = lettering.color.at(appearance.tone)))
}
