package io.github.anastaci1a.localica.ui.spec

/**
 * What the app hears: one event when a finger is done, none while it moves (P3.3). [source] is the
 * element's id. See docs/ui_spec.md.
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
