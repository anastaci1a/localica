package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.Ref
import androidx.compose.ui.unit.LayoutDirection
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.PresentationKind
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
    val groups = innermost.header + innermost.content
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
 * row with the submenu's label, which leads back.
 */
internal fun MenuOpen.screen(): Screen {
    val leads = owner.menu.find { it.id == submenu }
    val shown = leads ?: owner
    val rows = (listOfNotNull(leads) + shown.menu).map { it.copy(menu = emptyList()) }
    return Screen(
        shown.id,
        shown.label,
        content = listOf(Group(shown.id, GroupKind.List, rows)),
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
 * never goes over to another.
 */
@Composable
internal fun Menus(menu: MenuOpen?, stage: Stage) {
    var owners by remember { mutableStateOf(emptyList<Id>()) }
    // The open one is the last, so it lies over the others.
    val shown = menu?.owner?.id?.let { owners - it + it } ?: owners
    SideEffect { owners = shown }
    val items =
        remember(stage) {
            stage.copy(
                onEvent = { event ->
                    stage.menu.value?.after(event)?.let { (next, heard) ->
                        stage.menu.value = next
                        heard?.let(stage.onEvent)
                    }
                }
            )
        }
    for (owner in shown) {
        key(owner) {
            val open = menu?.takeIf { it.owner.id == owner }?.screen()
            // Small, as a dialog is (P4.4).
            val wanted = open?.let { Presentation(PresentationKind.Dialog, it, owner) }
            Opening(wanted, items, menu = true) { owners -= owner }
        }
    }
}

/**
 * What a menu keeps to along one axis: its start edge or, if it [ends] there, its end edge at [at].
 */
internal data class Edge(val at: Float, val ends: Boolean) {
    /** Where a menu of [size] starts, as near as the [room] allows. */
    fun start(size: Int, room: Int): Float =
        (if (ends) at - size else at).coerceIn(0f, maxOf(room - size, 0).toFloat())
}

/** The first of these that a menu of [size] can keep to in the [room], or else the first. */
internal fun List<Edge>.fit(size: Int, room: Int): Edge =
    find { it.start(size, room) == if (it.ends) it.at - size else it.at } ?: first()

/**
 * Rests a menu beside its [owner], inside the room it is given: its start edge on the owner's, else
 * its end edge; below the owner, else above. What it keeps to is chosen once and held in [spot], so
 * neither another size nor a page that scrolls makes it jump (P5).
 */
internal fun Modifier.beside(spot: Ref<Pair<Edge, Edge>>, owner: () -> Rect?): Modifier =
    layout { measurable, constraints ->
        val menu = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val (wide, tall) = constraints.run { maxWidth to maxHeight }
        fun choose(room: LayoutCoordinates): Pair<Edge, Edge> {
            val by = (owner() ?: Rect.Zero).translate(-room.positionInWindow())
            val sides = listOf(Edge(by.left, false), Edge(by.right, true))
            val across = if (layoutDirection == LayoutDirection.Ltr) sides else sides.reversed()
            val down = listOf(Edge(by.bottom, false), Edge(by.top, true))
            return across.fit(menu.width, wide) to down.fit(menu.height, tall)
        }
        layout(wide, tall) {
            val (x, y) = spot.value ?: coordinates?.let(::choose) ?: return@layout
            spot.value = x to y
            val left = x.start(menu.width, wide)
            menu.place(left.roundToInt(), y.start(menu.height, tall).roundToInt())
        }
    }
