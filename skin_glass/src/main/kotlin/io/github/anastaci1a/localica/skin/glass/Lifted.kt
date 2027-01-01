package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer

// The source of every value here is in docs/glass_flight.md.

// How much longer a lifted row is, in dp, and how wide and strong its shadow is. The program takes
// the width of a Gaussian, 20 dp, times the square root of 2.
private const val RAISED = 8
private const val AROUND = 28.28427f
private const val SHADE = 0.3f

/** Draws the row above its menu of this [size], as far as the [flight] has it lifted, if it has. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun DrawScope.lifted(flight: Flying?, size: Size) {
    val source = flight?.source?.takeIf { it.stays && !it.covered }
    val picture = source?.picture ?: return
    val row = flight.button(size)
    val lift = flight.moment?.lifted ?: 1f
    val grows = 1 + RAISED * density / row.maxDimension * lift
    val box = (row.size * grows).let { Rect(row.center - it.center, it) }
    val ends = source.recipe.shape.createOutline(row.size, layoutDirection, this)
    // The piece of a block goes on beyond a row that is not its end.
    val round = (ends as? Outline.Rounded)?.roundRect
    val upper = round?.takeIf { it.top == 0f }?.topLeftCornerRadius?.x ?: 0f
    val lower = round?.takeIf { it.bottom == row.height }?.bottomLeftCornerRadius?.x ?: 0f
    val (top, bottom) = listOf(upper, lower).map { CornerRadius(it * grows) }
    val edge = Path().apply { addRoundRect(RoundRect(box, top, top, bottom, bottom)) }
    clipPath(edge, ClipOp.Difference) {
        val rim = Rim(row.size, upper, lower = lower)
        shadow(rim, box, Color.Black, SHADE * maxOf(lift, 0f), low = 0f, AROUND)
    }
    placed(box.topLeft, Offset(grows, grows)) { drawLayer(picture) }
}
