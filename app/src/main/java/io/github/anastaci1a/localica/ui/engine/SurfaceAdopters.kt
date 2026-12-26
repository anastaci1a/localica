package io.github.anastaci1a.localica.ui.engine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

/** The opacity is read in the draw phase from the owning surface's phase, exactly as a graphicsLayer block would. */
internal fun Modifier.presentedAlpha(alpha: () -> Float): Modifier = graphicsLayer { this.alpha = alpha() }

/** Draws a face of resting size at its live [bounds]. */
internal fun Modifier.presentedBounds(bounds: () -> MotionRectView?): Modifier = graphicsLayer {
    bounds()?.value()?.takeIf { size.width > 0f && size.height > 0f }?.let { scaleX = it.width / size.width; scaleY = it.height / size.height }
}

/** A control's one body: laid out at its live [bounds] in the middle of its resting [size], so drawing and input share them.
 * [onPresented] hears its width on every pass that shows it, and whether an earlier frame showed the current opening. */
internal fun Modifier.presentedBody(expansion: ExpandCollapse, bounds: () -> MotionRectView?, size: Dp, onMeasured: (Rect) -> Unit,
    onPresented: (Float, Boolean) -> Unit): Modifier = layout { measurable, _ ->
    val side = size.roundToPx()
    onMeasured(Rect(0f, 0f, side.toFloat(), side.toFloat()))
    val live = requireNotNull(bounds()) { "Measure the control's basis before its body" }.value()
    val body = measurable.measure(Constraints.fixed(live.width.roundToInt(), live.height.roundToInt()))
    if (expansion.phase.value() > 0f) onPresented(body.width.toFloat(), expansion.shownSinceOpening)
    layout(side, side) { body.place((side - body.width) / 2, (side - body.height) / 2) }
}

/** A stacking slot inside a surface; screens supply its content only. */
@Composable internal fun SurfaceLayer(modifier: Modifier = Modifier, contentAlignment: Alignment = Alignment.TopStart, content: @Composable BoxScope.() -> Unit) =
    Box(modifier, contentAlignment, content = content)
