package io.github.anastaci1a.localica.ui.spec

/**
 * One thing in a group. It says what it is and what it is called. How it looks follows from its
 * group, never from itself (P1.2, P1.3). See docs/ui_spec.md.
 */
sealed interface Element {
    val id: Id
    val label: String
}

/** Something to tap: a button in a toolbar, a row in a list. Reports [Tapped]. */
data class Action(
    override val id: Id,
    override val label: String,
    val icon: Icon? = null,
    val subtitle: String? = null,
    val detail: String? = null,
    val role: Role = Role.Normal,
    val enabled: Boolean = true,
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

/** A value on a line, from 0 to 1, that a finger can drag. Reports [Changed]. */
data class Slider(
    override val id: Id,
    override val label: String,
    val value: Float,
    val enabled: Boolean = true,
) : Element {
    init {
        require(value in 0f..1f) { "A slider's value lies between 0 and 1." }
    }
}

/** Words to read. Reports nothing. */
data class Text(override val id: Id, override val label: String) : Element

/** What an action means to the person, not how it is colored. See docs/ui_spec.md. */
enum class Role {
    Normal,
    Primary,
    Destructive,
}
