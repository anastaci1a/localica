package io.github.anastaci1a.localica.ui.spec

/**
 * One thing in a group. It says what it is and what it is called. How it looks follows from its
 * group, never from itself (P1.2, P1.3). See docs/ui_spec.md.
 */
sealed interface Element {
    val id: Id
    val label: String
}

/**
 * Something to tap: a button in a toolbar, a row in a list, an item in a menu. Reports [Tapped].
 * With a [menu], a tap opens the menu and reports nothing: the app hears only the item that was
 * chosen (P3.1). An item with a menu of its own opens it over this one, one level deep. It says
 * [further] if a tap leads to a further page.
 */
data class Action(
    override val id: Id,
    override val label: String,
    val image: Image? = null,
    val subtitle: String? = null,
    val detail: String? = null,
    val role: Role = Role.Normal,
    val enabled: Boolean = true,
    val menu: List<Action> = emptyList(),
    val further: Boolean = false,
) : Element

/** On or off by itself. Reports [Switched]. */
data class Switch(
    override val id: Id,
    override val label: String,
    val selected: Boolean,
    val subtitle: String? = null,
    val enabled: Boolean = true,
) : Element

/** One of its group. The app unselects the rest. A tab is a pick in a tab bar. Reports [Tapped]. */
data class Pick(override val id: Id, override val label: String, val selected: Boolean) : Element

/**
 * One of several [options], of which the one at the place [chosen] is shown and the others can be
 * chosen instead. Reports [Chosen].
 */
data class Choice(
    override val id: Id,
    override val label: String,
    val options: List<String>,
    val chosen: Int,
    val enabled: Boolean = true,
) : Element {
    init {
        require(chosen in options.indices) { "One of the options is chosen." }
    }
}

/**
 * A value on a line, from 0 to 1, that a finger can move. [steps] is how many steps lead from 0 to
 * 1, or 0 if it moves freely. Reports [Changed].
 */
data class Slider(
    override val id: Id,
    override val label: String,
    val value: Float,
    val sort: Sort = Sort.Value,
    val steps: Int = 0,
    val enabled: Boolean = true,
) : Element {
    init {
        require(value in 0f..1f) { "A slider's value lies between 0 and 1." }
    }
}

/** What the value of a slider is, not how it looks or answers. See docs/ui_spec.md. */
enum class Sort {
    Value,
    Level,
    Progress,
}

/**
 * What follows from a slider or a switch, also while a finger moves it. A switch is then on the
 * side its thumb is on. [of] only computes: it runs at every moment of a drag. See docs/ui_spec.md.
 */
class Live<out T> private constructor(val source: Id, val rest: Float, val of: (Float) -> T) {
    constructor(slider: Slider, of: (Float) -> T) : this(slider.id, slider.value, of)

    constructor(
        switch: Switch,
        of: (Boolean) -> T,
    ) : this(switch.id, if (switch.selected) 1f else 0f, { of(it >= HALF) })

    private companion object {
        const val HALF = 0.5f
    }
}

/** An element of which anything but its id may follow a slider or a switch. */
class Following(val live: Live<Element>) : Element by live.of(live.rest)

/** Words to read. Reports nothing. */
data class Text(override val id: Id, override val label: String) : Element

/** What an action means to the person, not how it is colored. See docs/ui_spec.md. */
enum class Role {
    Normal,
    Primary,
    Destructive,
}
