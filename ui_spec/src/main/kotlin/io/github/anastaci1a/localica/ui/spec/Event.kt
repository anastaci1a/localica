package io.github.anastaci1a.localica.ui.spec

/**
 * What the app hears: one event when a finger is done, none while it moves (P3.3). [source] is the
 * id of the element, the opened screen or the notice. See docs/ui_spec.md.
 */
sealed interface Event {
    val source: Id
}

/** An action or a pick was tapped. */
data class Tapped(override val source: Id) : Event

/** A switch was set to [selected], which the description does not show. */
data class Switched(override val source: Id, val selected: Boolean) : Event

/** A slider was let go at [value], which the description does not show. */
data class Changed(override val source: Id, val value: Float) : Event

/** The option at [place] was chosen, which the description does not show. */
data class Chosen(override val source: Id, val place: Int) : Event

/**
 * An opened screen was asked to close, by a tap beside it or by Back, or a notice is to go, because
 * its time is up or someone sent it away. It stays until the description no longer holds it (P3.1).
 */
data class Dismissed(override val source: Id) : Event
