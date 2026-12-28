package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped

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
    val elements = groups.find { it.id == group }?.elements.orEmpty()
    val near = (0..NEAR).flatMap { listOf(place - it, place + it) }
    val at = near.find { elements.getOrNull(it)?.id == owner.id } ?: return null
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
 * The open [menu], and those that still close. Each owner has its own [Opening], so the menu of one
 * never goes over to another. It lies on [under] and above the [floor], and [onEvent] is told what
 * its rows report.
 */
@Composable
internal fun Menus(
    menu: MenuOpen?,
    under: Material,
    stage: Stage,
    floor: PaddingValues,
    onEvent: (Event) -> Unit,
) {
    val rows = remember(stage, onEvent) { stage.copy(onEvent = onEvent, opens = null) }
    var owners by remember { mutableStateOf(emptyList<Id>()) }
    // The open one is the last, so it lies over the others.
    val shown = menu?.owner?.id?.let { owners - it + it } ?: owners
    SideEffect { owners = shown }
    for (owner in shown) {
        key(owner) {
            val open = menu?.takeIf { it.owner.id == owner }?.screen(stage.back)
            val wanted = open?.let { Opened(Kind.Menu, it, under, stage.skin, owner) }
            Opening(wanted, rows, floor, covered = false) { owners -= owner }
        }
    }
}
