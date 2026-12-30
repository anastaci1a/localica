package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Skin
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
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * The menu the renderer holds open: its [owner], at a [place] of a [group], and the item whose
 * [submenu] it shows. That of a [button] can take it along.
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
    return MenuOpen(now, group, at, now.leads(submenu)?.id, holds is Toolbar).takeIf {
        now.items.isNotEmpty()
    }
}

/** The menu after Back: up from a submenu, else closed. */
internal fun MenuOpen.up(): MenuOpen? = if (submenu == null) null else copy(submenu = null)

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

/** This menu as it opens over [under], or over its own menu if it is a submenu. */
internal fun MenuOpen.opened(under: Material, skin: Skin): Opened {
    val menu = up()?.opened(under, skin)
    val over = menu?.surface ?: under
    return Opened(Kind.Menu, screen(), over, skin, source, owner is Choice, menu, button)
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
 * one comes before the words, and the arrow of an item that leads into a submenu, or [back] from
 * it, after them. Each has a column in every row if one row needs it.
 */
@Composable
private fun Rows(menu: Opened, back: String, stage: Stage, modifier: Modifier) {
    val group = menu.shows.content.single()
    val list = Context(GroupKind.List, menu.surface)
    val items = group.elements
    val arrows = menu.over != null || items.any { it.items.isNotEmpty() }
    val scroll = rememberScrollState()
    val chosen = chosen(items, scroll, stage)
    val lies = stage.skin.spacing.menu
    val room = lies.width(arrows)
    val rows =
        modifier
            .widthIn(room.start, room.endInclusive)
            .width(IntrinsicSize.Max)
            .heightIn(max = lies.most)
            .verticalScroll(scroll, enabled = stage.scrolls(scroll))
    // What is left free at the ends takes the place of the room there.
    val flush = lies.ends == 0.dp
    Column(rows.padding(vertical = lies.ends)) {
        for ((at, item) in items.withIndex()) {
            val title = menu.over != null && at == 0
            val leads = item.items.isNotEmpty()
            val place = list.copy(selected = title)
            val context = item.asked(place, stage.live)?.second ?: place
            val marked = Kind.ChoiceMark.takeIf { item == chosen }
            val more = Kind.SubmenuMark.takeIf { title || leads }
            val says = Modifier.semantics {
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
                    before = { if (chosen != null) Mark(marked, context, lies.check, stage) },
                    after = { if (arrows) Mark(more, context, lies.arrow, stage) },
                )
            }
        }
    }
}

/**
 * The open [menu], and those that still close. Each has its own [Opening], so the menu of one owner
 * never goes over to another. It lies on [under], or [covered] by its submenu, and [onEvent] is
 * told what its rows report. What leads back from a submenu is called [back].
 */
@Composable
internal fun Stage.Menus(
    menu: MenuOpen?,
    back: String,
    under: Material,
    covered: Boolean = false,
    onEvent: (Event) -> Unit,
) {
    val rows = remember(this, onEvent) { copy(onEvent = onEvent, opens = null) }
    var kept by remember { mutableStateOf(emptyList<MenuOpen>()) }
    // The open one is the last, so it lies over the others.
    val shown = kept.filter { it.source != menu?.source } + listOfNotNull(menu)
    SideEffect { kept = shown }
    for (each in shown) {
        key(each.source) {
            Opening(
                each.opened(under, skin).takeIf { each == menu },
                rows,
                covered,
                onAgain = { opens?.invoke(each.owner, each.group, each.place) },
                onClosed = { kept -= each },
            ) { thing, own, box ->
                // One that closes keeps its rows too when their skin was chosen in it.
                val item = own.button.copy(height = thing.skin.spacing.menu.height)
                Rows(thing, back, own.copy(skin = thing.skin, button = item), box)
            }
        }
    }
}
