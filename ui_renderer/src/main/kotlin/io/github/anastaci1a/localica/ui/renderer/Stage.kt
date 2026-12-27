package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.LayoutCoordinates
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live

/**
 * What everything on the screen is given. [live] holds the value of each control that a finger has,
 * and only as long as it has it (P3.3). [places] holds where each element in view lies, for what
 * opens from it.
 */
internal class Stage(
    val skin: Skin,
    val appearance: Appearance,
    val live: MutableMap<Id, Float>,
    val places: MutableMap<Id, LayoutCoordinates>,
    val onEvent: (Event) -> Unit,
) {
    /** One painter for each icon file, because each keeps the picture it drew, in one size. */
    val icons = mutableMapOf<Icon, Painter>()
}

/** What follows from its control now: from the finger's value, or from the described one. */
internal fun <T> Live<T>.now(live: Map<Id, Float>): T = of(live[source] ?: rest)
