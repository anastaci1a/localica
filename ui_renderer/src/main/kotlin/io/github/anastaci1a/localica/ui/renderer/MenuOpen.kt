package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * The menu the renderer holds open: its [owner], at a [place] of a [group], and the item whose
 * [submenu] it shows.
 */
internal data class MenuOpen(
    val owner: Element,
    val group: Id,
    val place: Int,
    val submenu: Id? = null,
)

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
 * The menu as its owner is described now, while that is on [innermost], the innermost described
 * screen. Else it is forgotten. The owner is looked for only near its last place, because a list
 * may be long.
 */
internal fun MenuOpen.under(innermost: Screen, live: Map<Id, Float>): MenuOpen? {
    val groups = innermost.header + innermost.content + innermost.floats
    val holds = groups.find { it.id == group }
    val elements = holds?.elements.orEmpty()
    val near = (0..NEAR).asSequence().flatMap { listOf(place - it, place + it) }
    val at = near.find { it in elements.indices && holds?.idAt(it) == owner.id } ?: return null
    val now = elements[at].now(live)
    return MenuOpen(now, group, at, now.leads(submenu)?.id).takeIf { now.items.isNotEmpty() }
}

/** The menu after Back: up from a submenu, else closed. */
internal fun MenuOpen.up(): MenuOpen? = if (submenu == null) null else copy(submenu = null)

/**
 * The screen an open menu is (P7.1): the owner's items, or the items of the submenu after a first
 * row called [back], which has the id of the item that led there.
 */
internal fun MenuOpen.screen(back: String): Screen {
    val leads = owner.leads(submenu)
    val shown = leads ?: owner
    val rows = listOfNotNull(leads?.let { Action(it.id, back) }) + shown.items
    return Screen(
        shown.id,
        shown.label,
        content = listOf(ElementList(shown.id, rows)),
    )
}

/**
 * What [event] from the open menu does: the menu after it, and what the app hears. A chosen item
 * closes the menu and is heard, as a place if the owner is a choice, which says nothing if that is
 * chosen already. A tap beside it closes it. An item with a menu shows it, and the first row of a
 * submenu leads back.
 */
internal fun MenuOpen.after(event: Event): Pair<MenuOpen?, Event?> {
    val leads = owner.leads(event.source)
    return when {
        event is Dismissed -> null to null
        owner is Choice -> {
            val place = owner.items.indexOfFirst { it.id == event.source }
            null to Chosen(owner.id, place).takeIf { place != owner.chosen }
        }
        leads == null -> null to event
        else -> copy(submenu = leads.id.takeIf { submenu == null }) to null
    }
}

/**
 * How far a menu has moved [down], so that the row that leads back lies where the item was that led
 * there. [item] is the box in the menu of that item, and [scroll] is that of its rows.
 */
private class Lead(val scroll: ScrollState, val item: Rect, val down: State<Float>)

/** The [Lead] of a menu that shows the submenu of the item [inside], or none if that is null. */
@Composable
private fun lead(inside: Id?, stage: Stage): Lead {
    val own = rememberScrollState()
    val scroll = if (inside != null) rememberScrollState() else own
    // Until the submenu is laid out, what has this id is still the item.
    val item =
        if (inside != null)
            remember {
                stage.places.getValue(inside).boundsInParent().translate(0f, -own.value.toFloat())
            }
        else Rect.Zero
    return Lead(scroll, item, animateFloatAsState(item.top, stage.skin.motion.move()))
}

/** The chosen one of [items], if any, which starts in the middle as far as they [scroll]. */
@Composable
private fun chosen(items: List<Element>, scroll: ScrollState, stage: Stage): Element? {
    val chosen = items.find { it is Pick && it.selected } ?: return null
    val ends = with(LocalDensity.current) { stage.skin.spacing.menu.ends.toPx() }
    LaunchedEffect(Unit) {
        // Before it is laid out nothing scrolls.
        snapshotFlow { scroll.viewportSize }.first { it > 0 }
        val middle = stage.places.getValue(chosen.id).boundsInParent().center.y + ends
        scroll.scrollTo((middle - scroll.viewportSize / 2).roundToInt())
    }
    return chosen
}

/**
 * The rows of [menu]. All are built at once, so that the widest is known. The mark of the chosen
 * one, and an icon or the arrow of a first row that leads back, come before the words, and the
 * arrow of an item that leads into a submenu after them. Each has a column in every row if one row
 * needs it. While the box moves by its [lead], the rows stand still in the window.
 */
@Composable
private fun Rows(menu: Opened, stage: Stage, lead: Lead, modifier: Modifier) {
    val group = menu.shows.content.single()
    val place = Context(GroupKind.List, menu.surface)
    val items = group.elements
    val back = items.first().id == group.id
    val leads = items.any { it.items.isNotEmpty() }
    val chosen = chosen(items, lead.scroll, stage)
    val (wide, tall) = with(LocalDensity.current) { lead.item.size.toDpSize() }
    val still = modifier.offset { IntOffset(0, (lead.item.top - lead.down.value).roundToInt()) }
    val icon = stage.skin.spacing.icon
    val lies = stage.skin.spacing.menu
    val room = lies.width(leads || back)
    val rows =
        still
            .widthIn(room.start, room.endInclusive)
            .width(IntrinsicSize.Max)
            .heightIn(max = lies.most)
            .verticalScroll(lead.scroll)
    // What is left free at the ends takes the place of the room there.
    val flush = lies.ends == 0.dp
    Column(rows.padding(vertical = lies.ends)) {
        for ((at, item) in items.withIndex()) {
            val context = item.asked(place, stage.live)?.second ?: place
            val leading = Kind.SubmenuMark.takeIf { at == 0 }
            val marked = Kind.ChoiceMark.takeIf { item == chosen }
            val more = Kind.SubmenuMark.takeIf { item.items.isNotEmpty() }
            val says = Modifier.semantics {
                if (more != null)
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
                    first = flush && at == 0,
                    last = flush && at == items.lastIndex,
                    gap = lies.gap,
                    before = {
                        if (chosen != null) Mark(marked, context, lies.check, stage)
                        if (back && (item as? Action)?.image == null)
                            Mark(leading, context.copy(selected = true), icon, stage)
                    },
                    after = { if (leads) Mark(more, context, lies.arrow, stage) },
                )
            }
        }
    }
}

/**
 * The open [menu], and those that still close. Each owner has its own [Opening], so the menu of one
 * never goes over to another. It lies on [under] and above the [floor], and [onEvent] is told what
 * its rows report. The row that leads back from a submenu is called [back].
 */
@Composable
internal fun Stage.Menus(
    menu: MenuOpen?,
    back: String,
    under: Material,
    floor: State<Dp>,
    onEvent: (Event) -> Unit,
) {
    val rows = remember(this, onEvent) { copy(onEvent = onEvent, opens = null) }
    var kept by remember { mutableStateOf(emptyList<MenuOpen>()) }
    // The open one is the last, so it lies over the others.
    val shown = kept.filter { it.owner.id != menu?.owner?.id } + listOfNotNull(menu)
    SideEffect { kept = shown }
    for (each in shown) {
        key(each.owner.id) {
            val screen = each.screen(back)
            val lead = lead(each.submenu, this)
            val opened = Opened(Kind.Menu, screen, under, skin, each.owner.id, each.owner is Choice)
            Opening(
                opened.takeIf { each == menu },
                rows,
                floor,
                covered = false,
                down = { lead.down.value },
                onClosed = { kept -= each },
            ) { thing, own, box ->
                // One that closes keeps its rows too when their skin was chosen in it.
                val item = own.button.copy(height = thing.skin.spacing.menu.height)
                Rows(thing, own.copy(skin = thing.skin, button = item), lead, box)
            }
        }
    }
}
