package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Section
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import java.io.Serializable
import kotlin.math.roundToInt

/** What lies open over the page. */
sealed interface Open : Serializable

/** The sheet with a [draft] of the values, and whether it [asks] before the changes are lost. */
data class View(val draft: Map<String, Float>, val asks: Boolean = false) : Open

/** The sheet with the details of an [item]. */
data class More(val item: Int) : Open

/** The question before an [item] goes. */
data class Delete(val item: Int) : Open

/** The sheet of the mini player. */
data object Playing : Open

internal fun opens(state: State): Presentation? =
    when (val open = state.open) {
        null -> null
        is View -> Sheet(view(open, changed = open.draft != state.values))
        is More ->
            sheet(
                id = "more",
                title = "Item ${open.item + 1}",
                ElementList(
                    id = Id("more.details"),
                    elements =
                        listOf("Kind: made up", "Added: today").map {
                            Text(Id("more.$it"), it)
                        },
                ),
            )
        is Delete ->
            question(
                title = "Delete Item ${open.item + 1}?",
                words = "A notice lets you undo it.",
                no = "Cancel",
                yes = "Delete",
                id = "gone.${open.item}",
            )
        Playing -> playing(state.values)
    }

private fun sheet(id: String, title: String, vararg groups: PageGroup): Sheet {
    val done = Action(Id("close"), "Done", role = Role.Primary)
    return Sheet(
        Screen(Id(id), title, content = listOf(*groups, Toolbar(Id("$id.done"), listOf(done))))
    )
}

/** A question whose answer [yes] has an [id] of its own. */
private fun question(title: String, words: String, no: String, yes: String, id: String) =
    Dialog(
        Screen(
            Id("question"),
            title,
            content =
                listOf(
                    ElementList(Id("question.words"), listOf(Text(Id("question.text"), words))),
                    Toolbar(
                        id = Id("question.answers"),
                        elements =
                            listOf(
                                Action(Id("back.question"), no),
                                Action(Id(id), yes, role = Role.Destructive),
                            ),
                    ),
                ),
        )
    )

private fun Map<String, Float>.switch(id: String, label: String, subtitle: String? = null) =
    Switch(Id(id), label, getValue(id) == 1f, subtitle)

private fun Map<String, Float>.slider(id: String, label: String, sort: Sort, steps: Int = 0) =
    Slider(Id(id), label, getValue(id), sort, steps)

private const val PERCENT = 100

private fun percent(slider: Slider) =
    Following(
        Live(slider) {
            val percent = (it * PERCENT).roundToInt()
            Text(Id("${slider.id.value}.text"), "${slider.label}: $percent percent")
        }
    )

/** Every plain control. Only the first group has an effect. */
private fun view(open: View, changed: Boolean): Screen {
    val draft = open.draft
    val columns = draft.slider("columns", "Columns", Sort.Value, STEPS)
    return Screen(
        id = Id("view"),
        title = "View",
        content =
            listOf(
                Section(
                    id = Id("view.items"),
                    elements =
                        listOf(
                            columns,
                            Following(
                                Live(columns) {
                                    Text(Id("columns.text"), "Columns: ${columns(it)}")
                                }
                            ),
                            draft.switch("slow", "Slow pictures"),
                        ),
                ),
                Section(Id("view.controls"), controls(draft), title = "Without effect"),
                Toolbar(
                    id = Id("view.actions"),
                    elements =
                        listOf(
                            Action(Id("back"), "Cancel"),
                            Action(Id("apply"), "Apply", role = Role.Primary, enabled = changed),
                        ),
                ),
            ),
        opens =
            question(
                    title = "Are you sure?",
                    words = "Your changes are not applied.",
                    no = "Keep editing",
                    yes = "Discard",
                    id = "close",
                )
                .takeIf { open.asks },
    )
}

private fun controls(draft: Map<String, Float>): List<Element> {
    val wifi = draft.switch("wifi", "Wi-Fi")
    val sync = draft.switch("sync", "Sync", "Only while Wi-Fi is on")
    val brightness = draft.slider("brightness", "Brightness", Sort.Value)
    return listOf(
        wifi,
        Following(Live(wifi) { sync.copy(enabled = it) }),
        brightness,
        percent(brightness),
        Slider(Id("off"), "Switched off", 1f, enabled = false),
        named("row", "Order").copy(menu = listOf(named("order", "Name"), named("order", "Date"))),
        named("row", "A row with everything", Icon(R.drawable.star))
            .copy(subtitle = "And a second line", detail = "12"),
        named("row", "Delete everything").copy(role = Role.Destructive),
        named("row", "Switched off").copy(enabled = false),
    )
}

private fun playing(values: Map<String, Float>): Sheet {
    val song = values.slider("song", "A song", Sort.Progress)
    return sheet(
        id = "playing",
        title = "Now playing",
        ElementList(Id("playing.song"), listOf(song, percent(song))),
        Toolbar(
            id = Id("playing.buttons"),
            elements = listOf("Previous", "Play", "Next").map { named("playing", it) },
        ),
        ElementList(
            id = Id("playing.volume"),
            elements = listOf(values.slider("volume", "Volume", Sort.Level)),
        ),
    )
}
