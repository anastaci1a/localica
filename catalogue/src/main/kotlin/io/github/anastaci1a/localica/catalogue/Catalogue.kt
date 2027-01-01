package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Toolbar
import java.io.Serializable
import kotlin.math.roundToInt

/**
 * Everything the catalogue remembers. Its screens are a function of this (P3.2). The [values] in
 * force belong to the sheets, by the id of their control. That of a switch is 0 or 1. The [deleted]
 * items are in order. The [pages] are the items whose pages are open, the last of them in view. The
 * page of the [options] of the skin has its own flag, and [kept] is what was chosen on it, by id.
 */
data class State(
    val tab: Tab = Tab.Catalog,
    val look: Look = Look.Plain,
    val appearance: Appearance = Appearance.System,
    val phone: Boolean = false,
    val pace: Pace = Pace.Same,
    val values: Map<String, Float> =
        mapOf(
            "columns" to 0f,
            "slow" to 0f,
            "wifi" to 1f,
            "sync" to 0f,
            "brightness" to 1f,
            "song" to 0f,
            "volume" to 1f,
        ),
    val deleted: List<Int> = emptyList(),
    val pages: List<Int> = emptyList(),
    val options: Boolean = false,
    val kept: Map<String, Float> = emptyMap(),
    val open: Open? = null,
    val note: Note? = null,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

enum class Tab {
    Catalog,
    Settings,
}

/** The [words] of the one notice (P4.5), and the item that its button brings back. */
data class Note(val words: String, val deleted: Int? = null) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * The whole app: a tab bar with the player above it, and the screen of the chosen tab inside. The
 * skin offers the [options].
 */
fun catalogue(state: State, options: List<Element>): Screen =
    Screen(
        id = Id("catalogue"),
        title = "Catalogue",
        navigation =
            TabBar(
                id = Id("tabs"),
                elements = Tab.entries.map { Pick(Id("tab.$it"), it.name, state.tab == it) },
                inside =
                    when (state.tab) {
                        Tab.Catalog -> items(state)
                        Tab.Settings -> settings(state, options)
                    },
            ),
        floats =
            listOf(
                ElementList(
                    Id("catalogue.player"),
                    listOf(Action(Id("player"), "A song", picture(0), subtitle = "Not playing")),
                )
            ),
        notice =
            state.note?.let { note ->
                Notice(
                    id = Id("notice.${note.words}"),
                    title = note.words,
                    action = note.deleted?.let { Action(Id("undo"), "Undo") },
                )
            },
    )

internal const val STEPS = 3

internal fun columns(value: Float) = 1 + (value * STEPS).roundToInt()

private fun items(state: State): Screen {
    // Another id than the slider in the sheet, which the page would follow before "Apply".
    val columns = Slider(Id("items.columns"), "Columns", state.values.getValue("columns"))
    val items = Items(state.deleted)
    return Screen(
        id = Id("items"),
        title = "Catalog",
        header =
            listOf(
                Toolbar(Id("items.bar"), listOf(Action(Id("eye"), "View", Icon(R.drawable.eye))))
            ),
        content =
            listOf(
                ElementList(
                    Id("items.all"),
                    items,
                    columns = Live(columns, ::columns),
                    idAt = items::idAt,
                )
            ),
        floats =
            listOf(
                Toolbar(
                    Id("items.buttons"),
                    listOf(
                        named("button", "Star", Icon(R.drawable.star))
                            .copy(menu = List(FIVE) { named("star", "Star ${it + 1}") }),
                        named("button", "Play").copy(role = Role.Primary),
                        named("button", "Off").copy(enabled = false),
                    ),
                )
            ),
        opens = state.pages.foldRight(opens(state)) { item, next -> Further(page(item, next)) },
    )
}

private const val ROWS = 30

/** The page of an [item]. Each of its rows leads on to the page of a later one. */
private fun page(item: Int, opens: Presentation?) =
    Screen(
        id = Id("page.$item"),
        title = "Item ${item + 1}",
        content =
            listOf(
                ElementList(
                    Id("page.$item.all"),
                    (item + 1..item + ROWS).map {
                        Action(
                            Id("next.$item.$it"),
                            "Item ${it + 1}",
                            picture(it),
                            "Its page",
                            further = true,
                        )
                    },
                )
            ),
        opens = opens,
    )

/** An action without effect: a notice says its [name]. */
internal fun named(group: String, name: String, icon: Icon? = null) =
    Action(Id("$group.$name"), name, icon)

private const val ITEMS = 50_000

/** As many as the menu of an item has. */
private const val FIVE = 5

private const val PRIME = 29
private const val ONE_IN = 7

/** One item in so many has a page and no menu. */
private const val PAGES = 3

/** About one in seven has none. Chosen by squares, they line up with no 1 to 8 columns. */
private val previews = List(FILES) { mainColor(it).takeIf { _ -> it * it % PRIME % ONE_IN != 1 } }

private fun picture(item: Int) = Picture("$item", previews[item % FILES])

/**
 * One long list without the [deleted] items, for the scroll and the frame time. An item and its
 * menu are built when it is asked for.
 */
private class Items(val deleted: List<Int>) : AbstractList<Element>() {
    override val size = ITEMS - deleted.size

    private fun item(place: Int) =
        deleted.fold(place) { at, gone -> if (gone <= at) at + 1 else at }

    fun idAt(place: Int) = Id("item.${item(place)}")

    override fun get(index: Int): Element {
        val item = item(index)
        val id = "menu.$item"
        val leads = item % PAGES == PAGES - 1
        return Action(
            id = idAt(index),
            label = "Item ${item + 1}",
            image = picture(item),
            subtitle = if (leads) "Its page" else "Its menu",
            further = leads,
            menu =
                if (leads) emptyList()
                else
                    listOf(
                        named(id, "Star", Icon(R.drawable.star)),
                        named(id, "Repeat", Icon(R.drawable.restart)),
                        named(id, "Special", Icon(R.drawable.sort))
                            .copy(
                                menu = listOf("First", "Second").map { named("$id.Special", it) }
                            ),
                        Action(Id("more.$item"), "More", Icon(R.drawable.eye)),
                        Action(
                            Id("delete.$item"),
                            "Delete",
                            Icon(R.drawable.delete),
                            role = Role.Destructive,
                        ),
                    ),
        )
    }
}

/** What the catalogue remembers after [event]. Pure: no clock, no Android. */
fun next(state: State, event: Event): State {
    val id = event.source.value
    return when (event) {
        is Tapped -> tapped(state, id)
        is Switched ->
            if (id == "phone") state.copy(phone = event.selected)
            else state.with(id, if (event.selected) 1f else 0f)
        is Changed ->
            if (id == "pace") state.copy(pace = pace(event.value)) else state.with(id, event.value)
        is Chosen ->
            when (id) {
                "look" -> state.copy(look = Look.entries[event.place])
                "appearance" -> state.copy(appearance = Appearance.entries[event.place])
                else -> state.with(id, event.place.toFloat())
            }
        is Dismissed -> dismissed(state, id)
    }
}

/** The values that the controls show: of the draft while there is one, or else in force. */
private val State.draft
    get() = (open as? View)?.draft ?: values

private fun State.with(id: String, value: Float): State {
    if (id !in draft) return copy(kept = kept + (id to value))
    val values = draft + (id to value)
    return if (open is View) copy(open = open.copy(draft = values)) else copy(values = values)
}

/** Closes the innermost open thing (P3.5). A draft with changes asks first. */
private fun dismissed(state: State, id: String): State =
    when {
        id == "page.options" -> state.copy(options = false)
        id.startsWith("page.") -> state.copy(pages = state.pages.takeWhile { "page.$it" != id })
        // The time of a notice that was replaced or undone may still end.
        id.startsWith("notice.") ->
            state.copy(note = state.note?.takeIf { "notice.${it.words}" != id })
        else -> {
            val draft = (state.open as? View)?.takeIf { it.draft != state.values }
            state.copy(open = draft?.run { copy(asks = !asks) })
        }
    }

private fun tapped(state: State, id: String): State {
    val name = id.substringAfterLast('.')
    return when (id.substringBefore('.')) {
        "tab" -> state.copy(tab = Tab.valueOf(name))
        "item" -> state.copy(pages = listOf(name.toInt()))
        "next" -> {
            // After the page that the row is on, also if it is tapped twice.
            val from = id.split('.')[1].toInt()
            state.copy(pages = state.pages.takeWhile { it != from } + from + name.toInt())
        }
        "options" -> state.copy(options = true)
        "eye" -> state.copy(open = View(state.values))
        "more" -> state.copy(open = More(name.toInt()))
        "delete" -> state.copy(open = Delete(name.toInt()))
        "player" -> state.copy(open = Playing)
        "apply" -> state.copy(values = state.draft, open = null)
        "close" -> state.copy(open = null)
        "gone" ->
            state.copy(
                deleted = (state.deleted + name.toInt()).sorted(),
                open = null,
                note = Note("Item ${name.toInt() + 1} is deleted", name.toInt()),
            )
        "undo" ->
            state.copy(deleted = state.deleted - setOfNotNull(state.note?.deleted), note = null)
        else -> state.copy(note = Note(name))
    }
}
