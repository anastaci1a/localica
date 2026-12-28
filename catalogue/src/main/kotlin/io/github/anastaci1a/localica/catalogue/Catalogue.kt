package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import java.io.Serializable
import kotlin.math.roundToInt

/** Everything the catalogue remembers. Its screens are a function of this (P3.2). */
data class State(
    val tab: Tab = Tab.Controls,
    val wifi: Boolean = true,
    val sync: Boolean = false,
    val slow: Boolean = false,
    val glass: Boolean = false,
    val brightness: Float = 0.5f,
    val volume: Float = 0.5f,
    val song: Float = 0f,
    val columns: Float = 0f,
    val taps: Int = 0,
    val sheet: Boolean = false,
    val asks: Boolean = false,
    val deleted: Boolean = false,
    val note: Note? = null,
    val chosen: String? = null,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

enum class Tab {
    Controls,
    Items,
    Opens,
    Glass,
}

/** The notices, of which the app shows one at a time (P4.5). */
enum class Note {
    Deleted,
    First,
    Second,
}

/** The whole app: a tab bar, and the screen of the chosen tab inside. */
fun catalogue(state: State): Screen =
    Screen(
        id = Id("catalogue"),
        title = "Catalogue",
        navigation =
            TabBar(
                id = Id("tabs"),
                elements =
                    listOf(
                        Pick(Id("tab.controls"), "Controls", state.tab == Tab.Controls),
                        Pick(Id("tab.items"), "Items", state.tab == Tab.Items),
                        Pick(Id("tab.opens"), "Opens", state.tab == Tab.Opens),
                        Pick(Id("tab.glass"), "Glass", state.tab == Tab.Glass),
                    ),
                inside =
                    when (state.tab) {
                        Tab.Controls -> controls(state)
                        Tab.Items -> items(state)
                        Tab.Opens -> opens(state)
                        Tab.Glass -> glass(state)
                    },
            ),
        notice = state.note?.let(::notice),
    )

private const val PERCENT = 100

/** The screen the operator judges: every plain control of milestone 1. */
fun controls(state: State): Screen =
    Screen(
        id = Id("controls"),
        title = "Controls",
        header =
            listOf(
                Toolbar(
                    id = Id("controls.bar"),
                    elements = listOf(Action(Id("reset"), "Reset", Icon(R.drawable.restart))),
                )
            ),
        content = listOf(buttons, switches(state), sliders(state), rows(state)),
    )

private val buttons =
    Toolbar(
        id = Id("buttons"),
        title = "Buttons",
        elements =
            listOf(
                Action(Id("button.normal"), "Normal"),
                Action(Id("button.primary"), "Primary", role = Role.Primary),
                Action(
                    id = Id("button.delete"),
                    label = "Delete",
                    image = Icon(R.drawable.delete),
                    role = Role.Destructive,
                ),
                Action(Id("button.off"), "Switched off", enabled = false),
            ),
    )

private fun switches(state: State): ElementList {
    val wifi = wifi(state)
    return ElementList(
        id = Id("switches"),
        title = "Switches",
        elements =
            listOf(
                wifi,
                Following(
                    Live(wifi) {
                        Switch(
                            id = Id("sync"),
                            label = "Sync",
                            selected = state.sync,
                            subtitle = "Only while Wi-Fi is on",
                            enabled = it,
                        )
                    }
                ),
                Switch(Id("slow"), "Slow pictures", state.slow),
                Switch(Id("glass"), "Glass", state.glass),
            ),
    )
}

private fun sliders(state: State) =
    ElementList(
        id = Id("sliders"),
        title = "Sliders",
        elements =
            listOf(
                    Slider(Id("brightness"), "Brightness", state.brightness),
                    volume(state),
                    Slider(Id("song"), "Song", state.song, Sort.Progress),
                )
                .flatMap { listOf(it, percent(it)) } +
                Slider(Id("volume.off"), "Switched off", value = 0.3f, enabled = false),
    )

internal fun percent(slider: Slider) =
    Following(
        Live(slider) {
            val percent = (it * PERCENT).roundToInt()
            Text(Id("${slider.id.value}.text"), "${slider.label}: $percent percent")
        }
    )

private fun rows(state: State) =
    ElementList(
        id = Id("rows"),
        title = "Rows",
        elements =
            listOf(
                Action(Id("row.count"), "Tap me", detail = "${state.taps}"),
                Action(
                    id = Id("row.full"),
                    label = "A row with everything",
                    image = Icon(R.drawable.star),
                    subtitle = "And a second line",
                    detail = "12",
                ),
                Action(Id("row.delete"), "Delete everything", role = Role.Destructive),
                Action(Id("row.off"), "Switched off", enabled = false),
            ),
    )

private const val ITEMS = 50_000

private const val STEPS = 3

/** One long list, for the scroll and the frame time. An item is built when it is asked for. */
internal fun items(state: State): Screen {
    val columns = Slider(Id("columns"), "Columns", state.columns, steps = STEPS)
    fun count(value: Float) = 1 + (value * STEPS).roundToInt()
    return Screen(
        id = Id("items"),
        title = "Items",
        content =
            listOf(
                ElementList(
                    id = Id("items.columns"),
                    elements =
                        listOf(
                            columns,
                            Following(
                                Live(columns) { Text(Id("columns.text"), "Columns: ${count(it)}") }
                            ),
                        ),
                ),
                ElementList(Id("items.all"), LongList, columns = Live(columns, ::count)),
            ),
    )
}

private const val PRIME = 29
private const val ONE_IN = 7

/** About one in seven has none. Chosen by squares, they line up with no 1 to 8 columns. */
private val previews = List(FILES) { mainColor(it).takeIf { _ -> it * it % PRIME % ONE_IN != 1 } }

private object LongList : AbstractList<Element>() {
    override val size = ITEMS

    override fun get(index: Int) =
        Action(
            id = Id("item.$index"),
            label = "Item ${index + 1}",
            image = Picture("$index", previews[index % FILES]),
            subtitle = "A second line",
        )
}

/** What the catalogue remembers after [event]. Pure: no clock, no Android. */
fun next(state: State, event: Event): State =
    when (event) {
        is Tapped -> tapped(state, event.source.value)
        is Switched ->
            when (event.source.value) {
                "wifi" -> state.copy(wifi = event.selected)
                "sync" -> state.copy(sync = event.selected)
                "slow" -> state.copy(slow = event.selected)
                "glass" -> state.copy(glass = event.selected)
                else -> state
            }
        is Changed -> changed(state, event.source.value, event.value)
        is Dismissed ->
            when (event.source) {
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
    }

private fun tapped(state: State, id: String): State =
    when (id) {
        "tab.controls" -> state.copy(tab = Tab.Controls)
        "tab.items" -> state.copy(tab = Tab.Items)
        "tab.opens" -> state.copy(tab = Tab.Opens)
        "tab.glass" -> state.copy(tab = Tab.Glass)
        "reset" -> State()
        "row.count" -> state.copy(taps = state.taps + 1)
        else -> tappedInOpens(state, id)
    }

private fun changed(state: State, slider: String, value: Float): State =
    when (slider) {
        "brightness" -> state.copy(brightness = value)
        "volume" -> state.copy(volume = value)
        "song" -> state.copy(song = value)
        "columns" -> state.copy(columns = value)
        else -> state
    }
