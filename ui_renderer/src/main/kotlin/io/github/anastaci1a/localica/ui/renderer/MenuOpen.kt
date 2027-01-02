package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Stacked
import io.github.anastaci1a.localica.ui.skin.faded
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * The menu the renderer holds open: its [owner], at a [place] of a [group], and the item whose
 * [submenu] it shows. That of a [button], as a value is too, can take it along.
 */
internal data class MenuOpen(
    val owner: Element,
    val group: Id,
    val place: Int,
    val submenu: Id? = null,
    val button: Boolean = false,
) {
    /** What it comes from. */
    val source = submenu ?: owner.id

    /** The menu after Back: up from a submenu, else closed. */
    fun up() = submenu?.let { copy(submenu = null) }

    /**
     * This as it opens [on] what its owner lies on, or on its own menu if it is a submenu. Any
     * other comes from the surface of its owner, if its own hides that.
     */
    fun opened(on: Kind, skin: Skin): Opened {
        val menu = up()?.opened(on, skin)
        val manner =
            Manner(
                // A tap on the menu under a submenu leaves that open.
                leaves = { at ->
                    menu?.takeIf { at != null && seen(it.box)?.contains(at) != true }
                },
                lies = { opened, held ->
                    Lying(this, opened, menu, this@MenuOpen.button).lies(this@MenuOpen, held)
                },
            )
        return Opened(Kind.Menu, screen(), skin, manner, menu?.kind ?: on) {
            if (menu == null && it.hidesSource) source.glass else source
        }
    }
}

/** As far as Compose looks for a row by its id. One that moves further leaves the view too. */
private const val NEAR = 200

/** What the menu of this element holds: the items of an action, or a pick for each option. */
internal val Element.items: List<Element>
    get() =
        when (this) {
            is Action -> menu
            is Choice ->
                options.mapIndexed { at, option ->
                    Pick(Id("${id.value}.$at"), option, at == chosen)
                }
            else -> emptyList()
        }

/** The item with the id [item], if it leads into a submenu. */
private fun Element.leads(item: Id?) = items.find { it.id == item && it.items.isNotEmpty() }

/**
 * The menu as its owner is described now, while that is on one of [screens], which nothing covers.
 * Else it is forgotten. The owner is looked for only near its last place, because a list may be
 * long.
 */
internal fun MenuOpen.under(screens: List<Screen>, live: Map<Id, Float>): MenuOpen? {
    val groups = screens.flatMap { it.header + it.content + it.floats }
    val holds = groups.find { it.id == group }
    val elements = holds?.elements.orEmpty()
    val near = (0..NEAR).asSequence().flatMap { listOf(place - it, place + it) }
    val at = near.find { it in elements.indices && holds?.idAt(it) == owner.id } ?: return null
    val now = elements[at].now(live)
    val button = holds is Toolbar || now is Choice
    return MenuOpen(now, group, at, now.leads(submenu)?.id, button).takeIf {
        now.items.isNotEmpty()
    }
}

/** The id of the row that leads back from the submenu of this item. */
private val Id.back
    get() = Id("$value.back")

/**
 * The screen an open menu is (P7.1): the owner's items, or those of the submenu after its title,
 * which is the item that led there.
 */
internal fun MenuOpen.screen(): Screen {
    val leads = owner.leads(submenu) as Action?
    val shown = leads ?: owner
    val title = leads?.run { copy(id = id.back, menu = emptyList()) }
    val rows = listOfNotNull(title) + shown.items
    return Screen(
        shown.id,
        shown.label,
        content = listOf(ElementList(shown.id, rows)),
    )
}

/**
 * What [event] from the open menu does: the menu after it, and what the app hears. A chosen item
 * closes the menu and is heard, as a place if the owner is a choice, which says nothing if that is
 * chosen already. A tap beside it closes it. An item with a menu shows it. The title of a submenu
 * leads back, and so does what dismisses the submenu alone.
 */
internal fun MenuOpen.after(event: Event): Pair<MenuOpen?, Event?> {
    val leads = owner.leads(event.source)
    return when {
        event is Dismissed -> up().takeIf { event.source == submenu } to null
        event.source == submenu?.back -> up() to null
        owner is Choice -> {
            val place = owner.items.indexOfFirst { it.id == event.source }
            null to Chosen(owner.id, place).takeIf { place != owner.chosen }
        }
        leads == null -> null to event
        else -> copy(submenu = leads.id) to null
    }
}

/** The closed end of a travel: the [box] of its [source], and whether it still [follows] it. */
internal data class Origin(val source: Id?, val box: Rect?, val follows: Boolean)

/**
 * The closed end one frame after [last], which is null before the first frame of a travel. It
 * follows [source] while that is [seen]. A source that leaves or is replaced during a travel leaves
 * the end where it was, and none is taken up again before the travel ends, so the end never jumps
 * (P5.1).
 */
internal fun origin(last: Origin?, source: Id?, seen: Rect?): Origin =
    when {
        last == null -> Origin(source, seen, seen != null)
        last.follows && last.source == source && seen != null -> last.copy(box = seen)
        else -> last.copy(follows = false)
    }

/** The whole box of the element [id], or null when nothing of it is in view. */
private fun Stage.seen(id: Id?): Rect? =
    places[id]?.takeIf { it.isAttached && !it.boundsInWindow().isEmpty }.whole()

/**
 * What a menu keeps to along one axis: as large a [part] of it as this lies before [at]. So 0 is
 * its start edge, 1 its end edge, and a half its middle.
 */
internal data class Edge(val at: Float, val part: Float) {
    /** Where a menu of [size] starts, as near as the [room] allows. */
    fun start(size: Int, room: Int): Float =
        (at - size * part).coerceIn(0f, maxOf(room - size, 0).toFloat())

    /** This where a menu of [size] has it once it lies in the [room]. */
    fun held(size: Int, room: Int): Edge = copy(at = start(size, room) + minOf(size, room) * part)

    /** How much of the [room] a menu has that keeps to this. */
    fun beyond(room: Int): Int =
        when (part) {
            0f -> room - at
            1f -> at
            else -> 2 * minOf(at, room - at)
        }.toInt()
}

/** What a menu beside the [box] of a row or a [button] keeps to in the [room]. */
internal class Beside(private val box: Rect, private val room: Rect, private val button: Boolean) {
    /**
     * It has the middle of a row that is narrower than the window, so [wide], and as [near] to its
     * middle. Else it lies at the side of the room where the row is, or at that edge of a button,
     * and for one of the whole width at the left, or the right if [mirrored].
     */
    fun across(wide: Int, near: Float, mirrored: Boolean): Edge {
        val limits = if (button) box else room
        val off = box.center.x - wide / 2f
        val whole = box.width >= wide
        return when {
            off > near || whole && mirrored -> Edge(limits.right - room.left, 1f)
            off < -near || whole -> Edge(limits.left - room.left, 0f)
            else -> Edge(box.center.x - room.left, 1 / 2f)
        }
    }

    /**
     * It lies so far below the row as the [gap] is, or above one whose middle is lower than that of
     * the room. Where less than the [least] is left on its side, it lies over the row.
     */
    fun down(gap: Float, least: Float): Edge =
        if (box.center.y <= room.center.y)
            Edge(minOf(box.bottom + gap - room.top, room.height - least), 0f)
        else Edge(maxOf(box.top - gap - room.top, least), 1f)
}

/** The edges a menu has kept to since it opened at a [size], and the size it is at [least]. */
private data class Spot(val x: Edge, val y: Edge, val size: IntSize, val least: IntSize) {
    /** This in a room so [wide] and [tall], which only a smaller one changes. */
    fun inside(wide: Int, tall: Int) =
        copy(x = x.held(size.width, wide), y = y.held(size.height, tall))

    /** What it has of that room. Across, one that [opens] moves instead of getting narrower. */
    fun free(wide: Int, tall: Int, opens: Boolean) =
        Constraints(0, if (opens) wide else x.beyond(wide), 0, y.beyond(tall))
}

/** How the menu [opened] of a row or a [button] lies on [stage], or a submenu over its [menu]. */
private class Lying(
    private val stage: Stage,
    private val opened: Opened,
    private val menu: Opened?,
    private val button: Boolean,
) {
    private val spacing = opened.skin.spacing

    /** The whole box it comes from, while that is in view. */
    private val from
        get() = stage.seen(opened.source)

    /**
     * That of a choice covers its value in every skin, and one that flies with the glass of its
     * button lies over that. The edges of the safe area hold off only one that lies beside its
     * source or at a spot.
     */
    @Composable
    fun lies(open: MenuOpen, held: Held): Lies {
        val flies = opened.source != open.source
        val place =
            if (open.owner is Choice || flies && open.button) Place.Over else opened.skin.menu
        val closes = held.dismiss == null
        val source = stage.source(opened.source.takeIf { flies }, stays = !open.button, !closes)
        val closed = remember { Ref<Origin>() }
        val title = remember { Ref<Int>() }
        // In the frame in which a button goes it still lies there, and its menu closes to that.
        if (closes) closed.value = closed.value ?: origin(null, opened.source, from)
        val spot = remember(stage.skin.menu) { Ref<Spot>() }
        val over = menu != null || place == Place.Over
        val edge = if (place == Place.Over) 0.dp else spacing.edge
        val ends = if (over) edge else spacing.menu.edge
        val room = Modifier.fillMaxSize().safeDrawingPadding().padding(edge, ends)
        val insets = WindowInsets.safeDrawing
        return Lies(
            opened.recipe.shape,
            if (place is Place.Fixed) room.wrapContentSize(place.spot)
            else room.at(spot, insets.takeUnless { over }, open.owner is Choice || !flies),
            held.goal,
            place = place,
            end = { end(closed, title.value) },
            source = source,
            // On its button, one that has hardly left that is dismissed.
            below = {
                val at = stage.places.getValue(opened.box).localToWindow(it)
                source
                    ?.takeIf { it.leads && from?.contains(at) == true }
                    ?.let { { held.dismiss?.invoke(null) } }
            },
            onRest = { closed.value = null },
            stacked = remember { Stacked() }.takeIf { menu != null && opened.surface.hidesSource },
            title = title,
        )
    }

    /**
     * The closed end of its travel in this frame, which [last] keeps. For a submenu it is as much
     * higher than its item as lets the [title], which is so high, lie on that.
     */
    private fun end(last: Ref<Origin>, title: Int?): Rect? {
        val end = origin(last.value, opened.source, from)
        last.value = end
        return end.box?.run {
            if (title == null) return this
            val more = (title - height) / 2
            Rect(left, top - more, right, bottom + more)
        }
    }

    /**
     * Where a submenu starts in a room that starts at [top]: a step from the end at which its menu
     * opened, or as much above its item, once the menu lies behind. It has none when the menu is
     * gone.
     */
    private fun Density.start(top: Float): Edge? = menu?.let {
        val step = spacing.menu.step.toPx()
        val menu = stage.seen(it.box) ?: return@let null
        val button = stage.seen(it.source) ?: menu
        val row = (from ?: menu).top - menu.top
        if (button.center.y > menu.center.y) Edge(menu.bottom - top - step, 1f)
        else Edge(menu.top - top + maxOf(step, row * spacing.menu.behind - step), 0f)
    }

    /**
     * What it keeps to [beside] its row or [button], in a room so [wide] and [tall] within the
     * [insets].
     */
    private fun MeasureScope.beside(insets: WindowInsets, wide: Int, tall: Int): Spot {
        val lies = spacing.menu
        val window = stage.places[opened.source]?.takeIf { from != null }?.findRootCoordinates()
        val left = insets.getLeft(this, layoutDirection) + spacing.edge.toPx()
        val corner = Offset(left, insets.getTop(this) + lies.edge.toPx())
        val room = Rect(window?.localToWindow(corner) ?: corner, IntSize(wide, tall).toSize())
        val beside = Beside(from ?: Rect.Zero, room, button)
        val mirrored = lies.mirrored && layoutDirection == LayoutDirection.Rtl
        return Spot(
            beside.across(window?.size?.width ?: 0, near = 1.dp.toPx(), mirrored),
            beside.down(lies.beside.toPx(), least = (lies.height + lies.ends * 2).toPx()),
            IntSize.Zero,
            IntSize.Zero,
        )
    }

    /**
     * Rests it in the room it is given, [beside] its source if it is told the [insets] around that
     * room. Else it lies over the whole box and grows from the edges that are nearer to those of
     * the room, toward the middle, or a submenu from its [start]. If it [covers] that, it is at
     * least as large. The two edges it has then are held in [spot], and what does not fit beyond
     * them scrolls, so neither another size nor a page that scrolls makes it jump (P5).
     */
    private fun Modifier.at(spot: Ref<Spot>, insets: WindowInsets?, covers: Boolean) =
        layout { measurable, constraints ->
            val box = from ?: Rect.Zero
            val wide = constraints.maxWidth
            val tall = constraints.maxHeight
            val kept = spot.value
            val known = (kept ?: insets?.let { beside(it, wide, tall) })?.inside(wide, tall)
            val (free, least) =
                known?.run { free(wide, tall, opens = kept == null) to least }
                    ?: (Constraints(0, wide, 0, tall) to
                        if (covers) box.roundToIntRect().size else IntSize.Zero)
            val (minWidth, minHeight) = free.constrain(least)
            val menu = measurable.measure(free.copy(minWidth = minWidth, minHeight = minHeight))
            layout(wide, tall) {
                val size = IntSize(menu.width, menu.height)
                val at =
                    spot.value
                        ?: known?.copy(size = size)?.inside(wide, tall)
                        ?: coordinates?.run {
                            val corner = localToWindow(Offset.Zero)
                            val by = box.translate(-corner)
                            val across =
                                if (by.center.x > wide / 2f) Edge(by.right, 1f)
                                else Edge(by.left, 0f)
                            val end =
                                start(corner.y)
                                    ?: if (by.center.y > tall / 2f) Edge(by.bottom, 1f)
                                    else Edge(by.top, 0f)
                            Spot(across, end, size, least).inside(wide, tall)
                        }
                        ?: return@layout
                spot.value = at
                val now = at.inside(wide, tall)
                val (left, top) = now.x.start(menu.width, wide) to now.y.start(menu.height, tall)
                menu.place(left.roundToInt(), top.roundToInt())
            }
        }
}

/**
 * Scrolls the [rows] of a menu, with a scroll bar. The [chosen] one starts in the middle as far as
 * they scroll. A finger there has the rows, so none can take the thumb. They are also given what
 * keeps one of them at the top, over the others.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Scrolled(
    chosen: Element?,
    stage: Stage,
    modifier: Modifier,
    rows: @Composable (Modifier, stays: Modifier) -> Unit,
) {
    val scroll = rememberScrollState()
    if (chosen != null)
        LaunchedEffect(Unit) {
            // Before it is laid out nothing scrolls.
            snapshotFlow { scroll.viewportSize }.first { it > 0 }
            val middle = stage.places.getValue(chosen.id).boundsInParent().center.y
            scroll.scrollTo((middle - scroll.viewportSize / 2).roundToInt())
        }
    val lies = stage.skin.spacing.menu
    val scrolls = stage.scrolls(scroll)
    val past = scroll.past(stage.skin.motion, pulls = false)
    Layout(
        {
            ScrollBar(past, remember { Trail() }, stage) { fingers ->
                rows(
                    // While it closes, what lies below it has every finger.
                    (if (stage.yields) Modifier else fingers)
                        .scrolls(past, scrolls, stage.yields)
                        .look(stage.goals, scrolls, stage.appearance),
                    Modifier.zIndex(1f).offset {
                        IntOffset(0, scroll.value - past.by.roundToInt())
                    },
                )
            }
        },
        modifier
            .widthIn(lies.width.start, lies.width.endInclusive)
            .width(IntrinsicSize.Max)
            .heightIn(max = lies.most),
    ) { (all, thumb), constraints ->
        val whole = all.measure(constraints)
        val bar = bar(thumb, stage.shape, IntSize(whole.width, whole.height))
        layout(whole.width, whole.height) {
            whole.place(0, 0)
            bar()
        }
    }
}

/**
 * The rows of the menu [group]. All are built at once, so that the widest is known. The mark of the
 * chosen one comes before the words, in a column that every row has then. The arrow of an item that
 * leads into a submenu, or in that of the title, which leads [back], comes after them. The skin's
 * room at the ends lies around the items, so a title is above it. A title that stands for its item
 * is always whole and stays while the others scroll below it.
 */
@Composable
private fun Rows(group: PageGroup, back: String?, stage: Stage, modifier: Modifier) {
    val list = stage.asks(GroupKind.List)
    val items = group.elements
    val chosen = items.find { it is Pick && it.selected }
    val lies = stage.skin.spacing.menu
    // What is left free at the ends takes the place of the room there.
    val flush = lies.ends == 0.dp
    Scrolled(chosen, stage, modifier) { rows, stays ->
        Column(rows.padding(bottom = lies.ends)) {
            for ((at, item) in items.withIndex()) {
                val title = back != null && at == 0
                if (at == if (back == null) 0 else 1) Spacer(Modifier.height(lies.ends))
                val leads = item.items.isNotEmpty()
                val place = list.copy(selected = title)
                val context = item.asked(place, stage.live)?.second ?: place
                val marked = Kind.ChoiceMark.takeIf { item == chosen }
                val says =
                    Modifier.comes(title, stage, stays).semantics {
                        if (title) onClick(back, action = null)
                        if (leads)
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
                        says,
                        first = flush && at == 0,
                        last = flush && at == items.lastIndex,
                        gap = lies.gap,
                        before = {
                            if (chosen != null) Mark(marked, context, lies.check, stage, lies.past)
                        },
                        after = {
                            if (title || leads) Mark(Kind.SubmenuMark, context, lies.arrow, stage)
                        },
                    )
                }
            }
        }
    }
}

/**
 * How a row comes, which may be the [first] one of a submenu. Where that stands for its item it
 * [stays], and the others fade.
 */
private fun Modifier.comes(first: Boolean, stage: Stage, stays: Modifier) =
    when {
        stage.stacked == null -> this
        first -> then(stays)
        else -> faded(0.dp) { stage.stacked.rows }
    }.onSizeChanged { if (first) stage.title?.value = it.height }

/**
 * The open [menu], and those that still close. Each has its own [Opening], so the menu of one owner
 * never goes over to another. It lies on what is [under] it, or [covered] by its submenu, and
 * [onEvent] is told what its rows report. What leads back from a submenu is called [back]. Its
 * title fades where its menu, which [lies] below it while that is open, closes with it.
 */
@Composable
internal fun Stage.Menus(
    menu: MenuOpen?,
    back: String,
    under: Kind,
    covered: Boolean = false,
    lies: Id? = null,
    onEvent: (Event) -> Unit,
) {
    val hears = remember(this, onEvent) { copy(onEvent = onEvent) }
    var kept by remember { mutableStateOf(emptyList<MenuOpen>()) }
    // The open one is the last, so it lies over the others.
    val shown = kept.filter { it.source != menu?.source } + listOfNotNull(menu)
    SideEffect { kept = shown }
    // Always there, for a finger on the page would end with it.
    Box(Modifier.fillMaxSize().then(Shares(menu == null))) {
        for (each in shown) {
            key(each.source) {
                Opening(
                    each.opened(under, skin).takeIf { each == menu },
                    hears,
                    covered,
                    onClosed = { kept -= each },
                ) { thing, own, box ->
                    own.Fades(
                        each.submenu?.back.takeIf { own.stacked != null },
                        lies != each.owner.id,
                    )
                    // One that closes keeps its rows too when their skin was chosen in it.
                    val rows =
                        own.copy(
                            skin = thing.skin,
                            button = own.button.copy(height = thing.skin.spacing.menu.height),
                            opens = { item, _, _ -> onEvent(Tapped(item.id)) },
                        )
                    Rows(
                        thing.shows.content.single(),
                        back.takeIf { each.submenu != null },
                        rows,
                        box,
                    )
                }
            }
        }
    }
}

/**
 * What lies below this is found too if it [shares]. A closing menu has nothing that takes a finger,
 * but a screen reader that looks for what is under one stops at it (P6.3).
 */
private data class Shares(private val shares: Boolean) : ModifierNodeElement<Sharing>() {
    override fun create() = Sharing(shares)

    override fun update(node: Sharing) {
        node.shares = shares
    }
}

private class Sharing(var shares: Boolean) : Modifier.Node(), PointerInputModifierNode {
    override fun sharePointerInputWithSiblings() = shares

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) = Unit

    override fun onCancelPointerInput() = Unit
}
