package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// The source of every value here is in docs/skin_glass.md.

// How far a covered page goes, in its own width.
private const val BACK = 0.3f

// How dark the veil over a covered page gets, and the shadow beside the page that covers it.
private const val VEIL = 0.1f

private val shadow = 9.dp

/**
 * Moves a page of a chain: in over its whole width, and on by less below the next. That one cuts
 * it, for a page in a sheet has no ground of its own.
 */
internal fun Modifier.slide(shape: Shape, at: () -> Float): Modifier =
    layout { measurable, constraints ->
        val page = measurable.measure(constraints)
        layout(page.width, page.height) {
            page.placeWithLayer(0, 0) {
                val left = (1 - at()).let { if (it > 0) it else it * BACK } * size.width
                translationX = if (layoutDirection == LayoutDirection.Ltr) left else -left
            }
        }
    }
    .drawWithCache {
        val side = if (layoutDirection == LayoutDirection.Ltr) 1f else -1f
        val outline = shape.createOutline(size, layoutDirection, this)
        val beside = Size(shadow.toPx(), size.height)
        val dark = listOf(Color.Transparent, Color.Black.copy(alpha = VEIL))
        onDrawWithContent {
            val under = at() - 1
            if (under <= 0) {
                val from = Offset(-beside.width, 0f)
                val edge = scattered(LinearGradientShader(from, Offset.Zero, dark))
                scale(side, 1f) { drawRect(edge, from, beside, -under) }
                return@onDrawWithContent drawContent()
            }
            val next =
                Path().apply {
                    addOutline(outline)
                    translate(Offset(side * size.width * (1 - (1 - BACK) * under), 0f))
                }
            clipPath(next, ClipOp.Difference) {
                this@onDrawWithContent.drawContent()
                drawOutline(outline, Color.Black, VEIL * under)
            }
        }
    }
    .clip(shape)
