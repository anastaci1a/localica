package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.PresentationKind
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text

/** The screen of milestone 2: each thing that opens, and the cases that are hard for it. */
fun opens(state: State): Screen =
    Screen(
        id = Id("opens"),
        title = "Opens",
        content =
            listOf(
                Group(
                    id = Id("opens.rows"),
                    kind = GroupKind.List,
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
                        ),
                )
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
