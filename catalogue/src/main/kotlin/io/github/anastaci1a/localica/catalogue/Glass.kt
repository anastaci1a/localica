package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Toolbar

/** What floats, over the page of Items: rows, or more of their pictures. */
fun glass(state: State) =
    Screen(
        id = Id("glass.page"),
        title = "Glass",
        content = items(state).content,
        floats =
            listOf(
                icons("button", R.drawable.star),
                icons("pill", R.drawable.restart, R.drawable.star, R.drawable.delete),
                Toolbar(
                    id = Id("glass.words"),
                    elements =
                        listOf(
                            Action(Id("glass.words.normal"), "Text"),
                            Action(Id("glass.words.primary"), "Main", role = Role.Primary),
                            Action(Id("glass.words.off"), "Off", enabled = false),
                            Action(
                                Id("glass.words.primary.off"),
                                "Off",
                                role = Role.Primary,
                                enabled = false,
                            ),
                        ),
                ),
                rows("card", count = 1),
                rows("half", count = 4),
            ),
    )

private fun icons(name: String, vararg icons: Int) =
    Toolbar(
        id = Id("glass.$name"),
        elements = icons.map { Action(Id("glass.$name.$it"), "An icon", Icon(it)) },
    )

private fun rows(name: String, count: Int) =
    ElementList(
        id = Id("glass.$name"),
        elements =
            List(count) {
                val star = Icon(R.drawable.star)
                Action(Id("glass.$name.$it"), "Row ${it + 1}", star, subtitle = "A second line")
            },
    )
