package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Way

// The source of every value here is in docs/glass_alert.md.

/** How an alert and what dims the page below it come and go. */
internal object Alerts : Motion by PlainSkin.motion {
    override fun <T> move(): FiniteAnimationSpec<T> = calm()

    override fun <T> fade(): FiniteAnimationSpec<T> = move()

    override val change = move<IntOffset>()
}

/** How the page behind the menu of a row dims and comes back, by the [goal] of that. */
internal class Dims(private val goal: () -> Float) : Motion by PlainSkin.motion {
    override fun <T> fade(): FiniteAnimationSpec<T> =
        if (goal() == 1f) swing(damping = 0.8f, response = 0.32f)
        else swing(damping = 0.85f, response = 0.35f)
}

/** The material that [of] makes for a goal. It fades in its place, on the spring [by] that. */
internal class Alert(
    private val by: (goal: () -> Float) -> Motion = { Alerts },
    private val of: (goal: () -> Float) -> Material,
) : Material by of({ 1f }) {
    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier =
        with(of(way.goal)) {
            val still = Way(way.other, way.goal, onRest = way.onRest, home = way.home)
            appear(shape, fill, appearance, by(way.goal), still)
        }
}

/** What dims all that lies below a sheet or an alert, or in another [color] behind a row's menu. */
internal class Dark(
    private val color: Shade =
        Shade(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.48f))
) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        background(color.at(appearance.tone), shape)

    override fun touch(appearance: Appearance): Indication =
        PlainSkin.materials.veil.touch(appearance)
}

// The height of a line of Apple's font, as a share of its size.
private const val LINE = 1.19336f

/**
 * The room around words of an alert in this [style]: down to their first baseline a line more than
 * [above], and 8 below their last. Both grow with the size of the phone's text.
 */
internal fun Modifier.words(style: TextStyle, above: Dp): Modifier =
    padding(horizontal = 30.dp).layout { measurable, constraints ->
        val words = measurable.measure(constraints)
        val size = style.fontSize.toDp()
        val large = maxOf(size / style.fontSize.value.dp, 1f)
        val top = ((above + size * LINE) * large).roundToPx() - words[FirstBaseline]
        val below = (8.dp * large).roundToPx()
        layout(words.width, top + words[LastBaseline] + below) { words.place(0, top) }
    }
