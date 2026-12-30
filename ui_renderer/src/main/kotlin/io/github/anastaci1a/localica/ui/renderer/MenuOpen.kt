package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped
import kotlin.math.roundToInt

/**
 * The menu the renderer holds open: its [owner], at a [place] of a [group], and the item whose
 * [submenu] it shows.
 */
internal data class MenuOpen(
    val owner: Action,
    val group: Id,
    val place: Int,
    val submenu: Id? = null,
)

/** As far as Compose looks for a row by its id. One that moves further leaves the view too. */
private const val NEAR = 200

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
    val now = elements[at].now(live) as? Action
    val leads = now?.menu?.find { it.id == submenu && it.menu.isNotEmpty() }
    return now?.takeIf { it.menu.isNotEmpty() }?.let { MenuOpen(it, group, at, leads?.id) }
}

/** The menu after Back: up from a submenu, else closed. */
internal fun MenuOpen.up(): MenuOpen? = if (submenu == null) null else copy(submenu = null)

/**
 * The screen an open menu is (P7.1): the owner's items, or the items of the submenu after a first
 * row called [back], which has the id of the item that led there.
 */
internal fun MenuOpen.screen(back: String): Screen {
    val leads = owner.menu.find { it.id == submenu }
    val shown = leads ?: owner
    val rows = listOfNotNull(leads?.let { Action(it.id, back) }) + shown.menu
    return Screen(
        shown.id,
        shown.label,
        content = listOf(ElementList(shown.id, rows)),
    )
}

/**
 * What [event] from the open menu does: the menu after it, and what the app hears. A chosen item
 * closes the menu and is heard. A tap beside it closes it. An item with a menu shows it, and the
 * first row of a submenu leads back.
 */
internal fun MenuOpen.after(event: Event): Pair<MenuOpen?, Event?> {
    val leads = owner.menu.find { it.id == event.source && it.menu.isNotEmpty() }
    return if (leads == null || event is Dismissed) null to event as? Tapped
    else copy(submenu = leads.id.takeIf { submenu == null }) to null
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

/**
 * The rows of [menu]. All are built at once, so that the widest is known. An icon, or the arrow of
 * a first row that leads back, comes before the words, and the arrow of an item that leads into a
 * submenu after them. Each has a column in every row if one row needs it. While the box moves by
 * its [lead], the rows stand still in the window.
 */
@Composable
private fun Rows(menu: Opened, stage: Stage, lead: Lead, modifier: Modifier) {
    val group = menu.shows.content.single()
    val place = Context(GroupKind.List, menu.surface)
    val items = group.elements.filterIsInstance<Action>()
    val back = items.first().id == group.id
    val leads = items.any { it.menu.isNotEmpty() }
    val (wide, tall) = with(LocalDensity.current) { lead.item.size.toDpSize() }
    val still = modifier.offset { IntOffset(0, (lead.item.top - lead.down.value).roundToInt()) }
    val icon = stage.skin.spacing.icon
    val lies = stage.skin.spacing.menu
    val room = lies.width(leads || back)
    val rows =
        still
            .widthIn(room.start, room.endInclusive)
            .width(IntrinsicSize.Max)
            .verticalScroll(lead.scroll)
    // What is left free at the ends takes the place of the room there.
    val flush = lies.ends == 0.dp
    Column(rows.padding(vertical = lies.ends)) {
        for ((at, item) in items.withIndex()) {
            @Composable
            fun Cell(marked: Boolean, column: Dp) {
                val context =
                    place.copy(role = item.role, enabled = item.enabled, selected = back && at == 0)
                val mark = stage.skin.recipe(Kind.SubmenuMark, context)
                val drawn = if (marked) Modifier.surface(mark, stage.appearance) else Modifier
                Box(Modifier.width(column).requiredSize(icon).then(drawn))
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
                    first = flush && at == 0,
                    last = flush && at == items.lastIndex,
                    gap = lies.gap,
                    before = { if (back && item.image == null) Cell(marked = at == 0, icon) },
                    after = { if (leads) Cell(item.menu.isNotEmpty(), lies.arrow) },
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
    val rows =
        remember(this, onEvent) {
            val item = button.copy(height = skin.spacing.menu.height)
            copy(onEvent = onEvent, opens = null, button = item)
        }
    var kept by remember { mutableStateOf(emptyList<MenuOpen>()) }
    // The open one is the last, so it lies over the others.
    val shown = kept.filter { it.owner.id != menu?.owner?.id } + listOfNotNull(menu)
    SideEffect { kept = shown }
    for (each in shown) {
        key(each.owner.id) {
            val screen = each.screen(back)
            val lead = lead(each.submenu, this)
            val opened = Opened(Kind.Menu, screen, under, skin, each.owner.id)
            Opening(
                opened.takeIf { each == menu },
                rows,
                floor,
                covered = false,
                down = { lead.down.value },
                onClosed = { kept -= each },
            ) { thing, own, box ->
                Rows(thing, own, lead, box)
            }
        }
    }
}
