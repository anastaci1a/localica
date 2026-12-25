// Independent d893d6dc4 baseline: names changed; supplied matched geometric inputs replace GlassShape.
package io.github.anastaci1a.localica

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.GlassGlow
import io.github.anastaci1a.localica.ui.GlassTone

internal fun DrawScope.drawFrozenS1Glow(glow: GlassGlow, shape: () -> S1OpticalState, vertical: Boolean, tone: GlassTone) {
    val white = tone.color(Color.White)
    if (glow.big > 0f) drawRect(white, alpha = glow.big * .12f)
    if (glow.little > 0f) {
        val shape = shape()
        val point = Offset(size.width * (.5f + (glow.point.x - .5f) / shape.scaleX(vertical)),
            size.height * (.5f + (glow.point.y - .5f) / shape.scaleY(vertical)))
        val radius = minOf(size.minDimension * .75f, 80f.dp.toPx())
        val brush = Brush.radialGradient(0f to white.copy(alpha = 1f), 1f to white.copy(alpha = 0f), center = Offset.Zero, radius = 1f)
        translate(point.x, point.y) { scale(radius, radius, pivot = Offset.Zero) { drawCircle(brush, 1f, Offset.Zero, alpha = glow.little * .12f) } }
    }
}
