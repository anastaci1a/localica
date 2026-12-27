package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import java.io.Serializable
import kotlin.math.roundToInt

/** Everything the catalogue remembers. Its screens are a function of this (P3.2). */
data class State(
    val tab: Tab = Tab.Controls,
    val wifi: Boolean = true,
    val sync: Boolean = false,
    val brightness: Float = 0.5f,
    val volume: Float = 0.5f,
    val song: Float = 0f,
    val columns: Float = 0f,
    val taps: Int = 0,
    val sheet: Boolean = false,
    val asks: Boolean = false,
    val deleted: Boolean = false,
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
}

/** The whole app: a tab bar, and the screen of the chosen tab inside. */
fun catalogue(state: State): Screen =
    Screen(
        id = Id("catalogue"),
        title = "Catalogue",
        navigation =
            listOf(
                Group(
                    id = Id("tabs"),
                    kind = GroupKind.TabBar,
                    elements =
                        listOf(
                            Pick(Id("tab.controls"), "Controls", state.tab == Tab.Controls),
                            Pick(Id("tab.items"), "Items", state.tab == Tab.Items),
                            Pick(Id("tab.opens"), "Opens", state.tab == Tab.Opens),
                        ),
                )
            ),
        inside =
            when (state.tab) {
                Tab.Controls -> controls(state)
                Tab.Items -> items(state)
                Tab.Opens -> opens(state)
            },
    )

private const val PERCENT = 100

/** The screen the operator judges: every plain control of milestone 1. */
fun controls(state: State): Screen =
    Screen(
        id = Id("controls"),
        title = "Controls",
        header =
            listOf(
                Group(
                    id = Id("controls.bar"),
                    kind = GroupKind.Toolbar,
                    elements = listOf(Action(Id("reset"), "Reset", Icon(R.drawable.restart))),
                )
            ),
        content = listOf(buttons, switches(state), sliders(state), rows(state)),
    )

private val buttons =
    Group(
        id = Id("buttons"),
        kind = GroupKind.Toolbar,
        title = "Buttons",
        elements =
            listOf(
                Action(Id("button.normal"), "Normal"),
                Action(Id("button.primary"), "Primary", role = Role.Primary),
                Action(
                    id = Id("button.delete"),
                    label = "Delete",
                    icon = Icon(R.drawable.delete),
                    role = Role.Destructive,
                ),
                Action(Id("button.off"), "Switched off", enabled = false),
            ),
    )

private fun switches(state: State): Group {
    val wifi = wifi(state)
    return Group(
        id = Id("switches"),
        kind = GroupKind.List,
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
            ),
    )
}

private fun sliders(state: State) =
    Group(
        id = Id("sliders"),
        kind = GroupKind.List,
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
    Group(
        id = Id("rows"),
        kind = GroupKind.List,
        title = "Rows",
        elements =
            listOf(
                Action(Id("row.count"), "Tap me", detail = "${state.taps}"),
                Action(
                    id = Id("row.full"),
                    label = "A row with everything",
                    icon = Icon(R.drawable.star),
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
private fun items(state: State): Screen {
    val columns = Slider(Id("columns"), "Columns", state.columns, steps = STEPS)
    fun count(value: Float) = 1 + (value * STEPS).roundToInt()
    return Screen(
        id = Id("items"),
        title = "Items",
        content =
            listOf(
                Group(
                    id = Id("items.columns"),
                    kind = GroupKind.List,
                    elements =
                        listOf(
                            columns,
                            Following(
                                Live(columns) { Text(Id("columns.text"), "Columns: ${count(it)}") }
                            ),
                        ),
                ),
                Group(
                    Id("items.all"),
                    GroupKind.List,
                    LongList,
                    columns = Live(columns, ::count),
                ),
            ),
    )
}

private object LongList : AbstractList<Element>() {
    override val size = ITEMS

    override fun get(index: Int) =
        Action(
            id = Id("item.$index"),
            label = "Item ${index + 1}",
            icon = Icon(R.drawable.star),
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
                else -> state
            }
        is Changed -> changed(state, event.source.value, event.value)
        is Dismissed ->
            // A sheet that closes takes its dialog along (P3.4).
            state.copy(sheet = state.sheet && event.source != Id("sheet"), asks = false)
    }

private fun tapped(state: State, id: String): State =
    when (id) {
        "tab.controls" -> state.copy(tab = Tab.Controls)
        "tab.items" -> state.copy(tab = Tab.Items)
        "tab.opens" -> state.copy(tab = Tab.Opens)
        "reset" -> State()
        "row.count" -> state.copy(taps = state.taps + 1)
        "open.sheet" -> state.copy(sheet = true)
        "sheet.done",
        "close.confirm" -> state.copy(sheet = false, asks = false)
        "sheet.ask",
        "open.delete" -> state.copy(asks = true)
        "close.keep",
        "delete.cancel" -> state.copy(asks = false)
        "delete.confirm" -> state.copy(asks = false, deleted = true)
        "open.restore" -> state.copy(deleted = false)
        else -> if (id.startsWith("menu.")) state.copy(chosen = id) else state
    }

private fun changed(state: State, slider: String, value: Float): State =
    when (slider) {
        "brightness" -> state.copy(brightness = value)
        "volume" -> state.copy(volume = value)
        "song" -> state.copy(song = value)
        "columns" -> state.copy(columns = value)
        else -> state
    }
