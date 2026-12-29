package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar

// Enough buttons to fill a phone's width, so that one opens its menu at each side edge, and enough
// rows to scroll one under the header and one onto the tab bar.
private const val MENU_BUTTONS = 5
private const val MENU_ROWS = 20

/** The screen of milestone 2: each thing that opens, and the cases that are hard for it. */
fun opens(state: State): Screen =
    Screen(
        id = Id("opens"),
        title = "Opens",
        header =
            listOf(
                Toolbar(
                    id = Id("opens.bar"),
                    elements = listOf(withMenu("menu.bar", "Menu", Icon(R.drawable.star))),
                )
            ),
        content =
            listOf(
                Toolbar(
                    id = Id("opens.buttons"),
                    title = "Menus from buttons",
                    elements = List(MENU_BUTTONS) { withMenu("menu.button.$it", "Menu ${it + 1}") },
                ),
                ElementList(
                    id = Id("opens.openers"),
                    title = "Sheet, dialog and notice",
                    elements =
                        listOf(
                            Action(Id("open.sheet"), "Open a sheet"),
                            // The row is gone when the dialog closes.
                            if (state.deleted) {
                                Action(Id("open.restore"), "Bring the row back")
                            } else {
                                Action(
                                    Id("open.delete"),
                                    "Delete this row",
                                    role = Role.Destructive,
                                )
                            },
                            Action(
                                id = Id("open.notices"),
                                label = "Show two notices",
                                subtitle = "Open a menu while the first one waits",
                            ),
                            Text(
                                Id("chosen"),
                                "Chosen in a menu: ${state.chosen ?: "nothing yet"}",
                            ),
                        ),
                ),
                ElementList(
                    id = Id("opens.rows"),
                    title = "Menus from rows",
                    elements = List(MENU_ROWS) { withMenu("menu.row.$it", "Row ${it + 1}") },
                ),
            ),
        opens =
            when {
                state.sheet -> Sheet(sheet(state))
                state.asks -> Dialog(deleteRow)
                else -> null
            },
    )

/** An action that opens a menu. One item opens a submenu. The ids of the items start with [id]. */
private fun withMenu(id: String, label: String, icon: Icon? = null) =
    Action(
        id = Id(id),
        label = label,
        image = icon,
        menu =
            listOf(
                Action(Id("$id.star"), "Star", Icon(R.drawable.star)),
                Action(
                    id = Id("$id.sort"),
                    label = "Sort by",
                    image = Icon(R.drawable.sort),
                    menu =
                        listOf(
                            Action(Id("$id.sort.name"), "Name"),
                            Action(Id("$id.sort.date"), "Date"),
                            Action(Id("$id.sort.size"), "Size"),
                        ),
                ),
                Action(
                    id = Id("$id.delete"),
                    label = "Delete",
                    image = Icon(R.drawable.delete),
                    role = Role.Destructive,
                ),
            ),
    )

/**
 * On the Controls tab and in the sheet. There it is the same thing, so it has the same id (P4.1).
 */
internal fun wifi(state: State) = Switch(Id("wifi"), "Wi-Fi", selected = state.wifi)

/** As [wifi]. */
internal fun volume(state: State) = Slider(Id("volume"), "Volume", state.volume, Sort.Level)

private fun sheet(state: State) =
    Screen(
        id = Id("sheet"),
        title = "A sheet",
        content =
            listOf(
                ElementList(
                    id = Id("sheet.controls"),
                    elements =
                        listOf(
                            wifi(state),
                            volume(state),
                            percent(volume(state)),
                            withMenu("menu.sheet", "A row with a menu"),
                            Action(Id("sheet.ask"), "Close with a question"),
                        ),
                ),
                Toolbar(
                    id = Id("sheet.actions"),
                    elements = listOf(Action(Id("sheet.done"), "Done", role = Role.Primary)),
                ),
            ),
        opens =
            if (state.asks) {
                Dialog(closeSheet)
            } else {
                null
            },
    )

private val deleteRow =
    Screen(
        id = Id("dialog.delete"),
        title = "Delete this row?",
        content =
            listOf(
                ElementList(
                    id = Id("delete.words"),
                    elements = listOf(Text(Id("delete.text"), "A notice lets you undo it.")),
                ),
                Toolbar(
                    id = Id("delete.actions"),
                    elements =
                        listOf(
                            Action(Id("delete.cancel"), "Cancel"),
                            Action(Id("delete.confirm"), "Delete", role = Role.Destructive),
                        ),
                ),
            ),
    )

private val closeSheet =
    Screen(
        id = Id("dialog.close"),
        title = "Close the sheet?",
        content =
            listOf(
                Toolbar(
                    id = Id("close.actions"),
                    elements =
                        listOf(
                            Action(Id("close.keep"), "Keep it open"),
                            Action(Id("close.confirm"), "Close", role = Role.Primary),
                        ),
                )
            ),
    )

/** The notice for each [note], over every tab. */
internal fun notice(note: Note) =
    when (note) {
        Note.Deleted ->
            Notice(Id("notice.deleted"), "The row is deleted", Action(Id("notice.undo"), "Undo"))
        Note.First -> Notice(Id("notice.first"), "Tap here for the second notice", answers = true)
        Note.Second -> Notice(Id("notice.second"), "The second of two notices")
    }

/** The answer to a tap on what this tab describes, or on a notice. */
internal fun tappedInOpens(state: State, id: String): State =
    when (id) {
        "open.sheet" -> state.copy(sheet = true)
        "sheet.done",
        "close.confirm" -> state.copy(sheet = false, asks = false)
        "sheet.ask",
        "open.delete" -> state.copy(asks = true)
        "close.keep",
        "delete.cancel" -> state.copy(asks = false)
        "delete.confirm" -> state.copy(asks = false, deleted = true, note = Note.Deleted)
        "notice.undo",
        "open.restore" -> state.copy(deleted = false, note = null)
        "open.notices" -> state.copy(note = Note.First)
        "notice.first" -> state.copy(note = Note.Second)
        else -> if (id.startsWith("menu.")) state.copy(chosen = id) else state
    }

/** The answer when what opened, or a notice, was dismissed. */
internal fun dismissed(state: State, id: Id): State =
    when (id) {
        // A sheet that closes takes its dialog along (P3.4).
        Id("sheet") -> state.copy(sheet = false, asks = false)
        // There is no clock here, so the end of the first brings the second.
        catalogue(state).notice?.id ->
            state.copy(note = Note.Second.takeIf { state.note == Note.First })
        deleteRow.id,
        closeSheet.id -> state.copy(asks = false)
        // The time of a notice that was replaced or undone may still end.
        else -> state
    }
