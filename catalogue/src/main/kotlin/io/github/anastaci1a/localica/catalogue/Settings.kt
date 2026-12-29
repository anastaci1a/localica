package io.github.anastaci1a.localica.catalogue

import android.content.res.Configuration
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Text
import kotlin.math.roundToInt

/** The skins of the app, by the name that a person reads. */
enum class Look(val words: String) {
    Plain("Default"),
    Glass("iOS 26"),
}

/** Light or dark, as the [night] mode that it sets. That of the system stays without one. */
enum class Appearance(val night: Int) {
    System(Configuration.UI_MODE_NIGHT_UNDEFINED),
    Light(Configuration.UI_MODE_NIGHT_NO),
    Dark(Configuration.UI_MODE_NIGHT_YES),
}

/** How long animations take, as a [factor] of the time that the skin gives them. */
enum class Pace(val factor: Float, val words: String) {
    Half(factor = 0.5f, "0.5x the time, so twice as fast"),
    Same(factor = 1f, "1x the time, as designed"),
    Longer(factor = 1.5f, "1.5x the time, so two thirds as fast"),
    Double(factor = 2f, "2x the time, so half as fast"),
    Triple(factor = 3f, "3x the time, so a third as fast"),
    Fivefold(factor = 5f, "5x the time, so a fifth as fast"),
}

/** The pace at the [value] of the slider. */
internal fun pace(value: Float) = Pace.entries[(value * Pace.entries.lastIndex).roundToInt()]

/** One of several [words]: the row shows the [chosen] one, and its menu has them all. */
private fun choice(id: String, label: String, words: List<String>, chosen: Int) =
    Action(
        id = Id(id),
        label = label,
        detail = words[chosen],
        menu = words.mapIndexed { at, word -> Action(Id("$id.$at"), word) },
    )

internal fun settings(state: State): Screen {
    val look = choice("look", "Skin", Look.entries.map { it.words }, state.look.ordinal)
    val appearances = Appearance.entries.map { it.name }
    val appearance = choice("appearance", "Appearance", appearances, state.appearance.ordinal)
    return Screen(
        id = Id("settings"),
        title = "Settings",
        content = listOf(ElementList(Id("looks"), listOf(look, appearance)), speed(state)),
    )
}

/** How long animations take in this app, by the phone or by a pace of its own. */
private fun speed(state: State): ElementList {
    val steps = Pace.entries.lastIndex
    val value = state.pace.ordinal / steps.toFloat()
    val pace = Slider(Id("pace"), "Time", value, steps = steps, enabled = !state.phone)
    return ElementList(
        id = Id("speed"),
        title = "Animations",
        elements =
            listOf(
                Switch(Id("phone"), "Use the phone's animation speed", state.phone),
                pace,
                Following(Live(pace) { Text(Id("pace.text"), pace(it).words) }),
                Text(
                    Id("pace.not"),
                    "Keep their own time: the ripple, the shimmer, a list that you let go, and " +
                        "waits, such as how long a notice stays",
                ),
            ),
    )
}
