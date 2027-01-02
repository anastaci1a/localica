package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.round
import io.github.anastaci1a.localica.ui.skin.scale

/** This stage for a page that is kept in [floor] without what closes into it. */
@Composable
internal fun Stage.page(floor: GraphicsLayer): Stage {
    val flown = rememberGraphicsLayer()
    return remember(this) {
        copy(appearance = appearance.copy(flown = flown, flights = { flights(floor) }))
    }
}

/** Draws on this what closes into it on the [stage], and keeps it without that in [floor]. */
internal fun Modifier.holds(floor: GraphicsLayer, stage: Stage): Modifier =
    lands(floor, stage) { lands ->
            drawWithContent {
                drawContent()
                lands()
            }
        }
        .recorded(floor)

/**
 * Gives what [draws] this that which closes into the [floor] in it. Its pixels are those of the
 * window, wherever this is drawn now.
 */
internal fun Modifier.lands(
    floor: GraphicsLayer,
    stage: Stage,
    draws: Modifier.(lands: DrawScope.() -> Unit) -> Modifier,
): Modifier {
    var place by mutableStateOf(Offset.Zero to 1f)
    return onGloballyPositioned { place = it.positionInRoot() to it.scale }
        .draws {
            val flights = stage.flights(floor)
            if (flights.isEmpty()) return@draws
            val (at, scale) = place
            scale(1 / scale, Offset.Zero) {
                translate(-at.x, -at.y) {
                    for (source in flights) source.flight?.let(::drawLayer)
                }
            }
        }
}

/** Keeps the place and the size in the window of this in its [layer]. */
internal fun Modifier.lies(layer: GraphicsLayer): Modifier = onGloballyPositioned {
    layer.topLeft = it.positionInRoot().round()
    layer.pivotOffset = Offset.Zero
    layer.scaleX = it.scale
    layer.scaleY = it.scale
}
