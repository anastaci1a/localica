package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.PresentationKind
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text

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
                Group(
                    id = Id("opens.bar"),
                    kind = GroupKind.Toolbar,
                    elements = listOf(withMenu("menu.bar", "Menu", Icon(R.drawable.star))),
                )
            ),
        content =
            listOf(
                Group(
                    id = Id("opens.buttons"),
                    kind = GroupKind.Toolbar,
                    title = "Menus from buttons",
                    elements = List(MENU_BUTTONS) { withMenu("menu.button.$it", "Menu ${it + 1}") },
                ),
                Group(
                    id = Id("opens.openers"),
                    kind = GroupKind.List,
                    title = "Sheet and dialog",
                    elements =
                        listOf(
                            Action(Id("open.sheet"), "Open a sheet"),
                            // The dialog grows from this row, and the row is gone when it closes.
                            if (state.deleted) {
                                Action(Id("open.restore"), "Bring the row back")
                            } else {
                                Action(
                                    Id("open.delete"),
                                    "Delete this row",
                                    role = Role.Destructive,
                                )
                            },
                            Text(
                                Id("chosen"),
                                "Chosen in a menu: ${state.chosen ?: "nothing yet"}",
                            ),
                        ),
                ),
                Group(
                    id = Id("opens.rows"),
                    kind = GroupKind.List,
                    title = "Menus from rows",
                    elements = List(MENU_ROWS) { withMenu("menu.row.$it", "Row ${it + 1}") },
                ),
            ),
        opens =
            when {
                state.sheet ->
                    Presentation(PresentationKind.Sheet, sheet(state), source = Id("open.sheet"))
                state.asks ->
                    Presentation(PresentationKind.Dialog, deleteRow, source = Id("open.delete"))
                else -> null
            },
    )

/** An action that opens a menu. One item opens a submenu. The ids of the items start with [id]. */
private fun withMenu(id: String, label: String, icon: Icon? = null) =
    Action(
        id = Id(id),
        label = label,
        icon = icon,
        menu =
            listOf(
                Action(Id("$id.copy"), "Copy"),
                Action(Id("$id.star"), "Star", Icon(R.drawable.star)),
                Action(
                    id = Id("$id.more"),
                    label = "More",
                    menu =
                        listOf(
                            Action(Id("$id.more.rename"), "Rename"),
                            Action(Id("$id.more.move"), "Move"),
                        ),
                ),
                Action(
                    id = Id("$id.delete"),
                    label = "Delete",
                    icon = Icon(R.drawable.delete),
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
                Group(
                    id = Id("sheet.controls"),
                    kind = GroupKind.List,
                    elements =
                        listOf(
                            wifi(state),
                            volume(state),
                            percent(volume(state)),
                            withMenu("menu.sheet", "A row with a menu"),
                            Action(Id("sheet.ask"), "Close with a question"),
                            Action(Id("sheet.done"), "Done"),
                        ),
                )
            ),
        opens =
            if (state.asks) {
                Presentation(PresentationKind.Dialog, closeSheet, source = Id("sheet.ask"))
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
                Group(
                    id = Id("delete.words"),
                    kind = GroupKind.List,
                    elements = listOf(Text(Id("delete.text"), "You can bring it back.")),
                ),
                Group(
                    id = Id("delete.actions"),
                    kind = GroupKind.Toolbar,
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
                Group(
                    id = Id("close.actions"),
                    kind = GroupKind.Toolbar,
                    elements =
                        listOf(
                            Action(Id("close.keep"), "Keep it open"),
                            Action(Id("close.confirm"), "Close"),
                        ),
                )
            ),
    )
