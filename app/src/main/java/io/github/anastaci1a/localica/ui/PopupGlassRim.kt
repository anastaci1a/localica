package io.github.anastaci1a.localica.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Popup corners use their own surface normals. A sweep about the panel center
 * stretches diagonal glints onto straight walls as the panel changes aspect. */
internal class PopupGlassRimCache {
    private var bounds: Rect? = null
    private var radius = Float.NaN
    private var tone: GlassTone? = null
    private var frame: PopupGlassRimFrame? = null
    private var density = 0f
    /** A flight's rim moves every frame, so its strokes and one path are retained and rewritten. */
    val line = Path()
    private var strokes = Stroke() to Stroke()

    fun strokes(scope: Density): Pair<Stroke, Stroke> = if (density == scope.density) strokes else with(scope) {
        val shine = Stroke(2.6.dp.toPx())
        val shade = Stroke(1.4.dp.toPx())
        (shine to shade).also { strokes = it; this@PopupGlassRimCache.density = density }
    }

    fun frame(bounds: Rect, radius: Float, tone: GlassTone): PopupGlassRimFrame {
        val r = radius.coerceIn(0f, minOf(bounds.width, bounds.height) / 2f)
        if (this.bounds == bounds && this.radius == r && this.tone == tone) return requireNotNull(frame)
        val l = bounds.left; val t = bounds.top; val right = bounds.right; val bottom = bounds.bottom
        val outline = Path().apply { addRoundRect(RoundRect(bounds, CornerRadius(r))) }
        val walls = Path().apply {
            moveTo(l + r, t); lineTo(right - r, t)
            moveTo(right, t + r); lineTo(right, bottom - r)
            moveTo(right - r, bottom); lineTo(l + r, bottom)
            moveTo(l, bottom - r); lineTo(l, t + r)
        }
        val corners = if (r == 0f) emptyList() else listOf(
            Offset(l + r, t + r) to 180f,
            Offset(right - r, t + r) to 270f,
            Offset(right - r, bottom - r) to 0f,
            Offset(l + r, bottom - r) to 90f,
        ).map { (center, start) ->
            val arc = Path().apply {
                arcTo(Rect(center.x - r, center.y - r, center.x + r, center.y + r), start, 90f, true)
            }
            arc to glassRimBrushes(center, tone)
        }
        return PopupGlassRimFrame(outline, walls, tone.color(Color.White).copy(alpha = .025f), corners).also {
            this.bounds = bounds; this.radius = r; this.tone = tone; frame = it
        }
    }
}

internal data class PopupGlassRimFrame(
    val outline: Path, val walls: Path, val wallShine: Color,
    val corners: List<Pair<Path, GlassRimBrushes>>,
)

/** Same inward stroke widths, corner glints and shade as glass controls. */
internal fun DrawScope.drawPopupGlassRim(bounds: Rect, radius: Float, tone: GlassTone,
    opacity: Float, cache: PopupGlassRimCache) {
    if (opacity <= 0f) return
    val frame = cache.frame(bounds, radius, tone)
    clipPath(frame.outline) {
        val (shine, shade) = cache.strokes(this)
        drawPath(frame.walls, frame.wallShine, alpha = opacity, style = shine)
        frame.corners.forEach { (arc, brushes) ->
            drawPath(arc, brushes.shine, alpha = opacity, style = shine)
            drawPath(arc, brushes.shade, alpha = opacity, style = shade)
        }
    }
}

/** A flight's rim, inside its one [outline]: the control finish follows the union, and at [panel] each body brings the panel finish
 * where the other does not cover it. [brushes] sit about zero and are moved to each corner, so a frame allocates nothing. */
internal fun DrawScope.drawPopupGlassRim(outline: GlassSilhouetteFrame, tone: GlassTone, panel: Float,
    cache: PopupGlassRimCache, brushes: GlassRimBrushes) {
    val (shine, shade) = cache.strokes(this)
    val s = outline.slots
    clipPath(outline.path) {
        if (panel < 1f) {
            val x = (minOf(s[0], s[6]) + maxOf(s[2], s[8])) / 2f; val y = (minOf(s[1], s[7]) + maxOf(s[3], s[9])) / 2f
            outline.path.asAndroidPath().offset(-x, -y, cache.line.asAndroidPath())
            translate(x, y) {
                drawPath(cache.line, brushes.shine, alpha = 1f - panel, style = shine)
                drawPath(cache.line, brushes.shade, alpha = 1f - panel, style = shade)
            }
        }
        if (panel > 0f) for (slot in 0..1) if (outline.shows(slot)) {
            if (outline.outer == slot) drawPanelRim(s, slot * 6, tone, panel, cache, brushes)
            else clipPath(outline.parts[1 - slot], ClipOp.Difference) { drawPanelRim(s, slot * 6, tone, panel, cache, brushes) }
        }
    }
}

private fun DrawScope.drawPanelRim(s: FloatArray, at: Int, tone: GlassTone, opacity: Float, cache: PopupGlassRimCache, brushes: GlassRimBrushes) {
    val (shine, shade) = cache.strokes(this)
    val l = s[at]; val t = s[at + 1]; val right = s[at + 2]; val bottom = s[at + 3]; val r = s[at + 4]
    val line = cache.line.asAndroidPath()
    line.rewind()
    line.moveTo(l + r, t); line.lineTo(right - r, t)
    line.moveTo(right, t + r); line.lineTo(right, bottom - r)
    line.moveTo(right - r, bottom); line.lineTo(l + r, bottom)
    line.moveTo(l, bottom - r); line.lineTo(l, t + r)
    drawPath(cache.line, tone.color(Color.White).copy(alpha = .025f), alpha = opacity, style = shine)
    if (r > 0f) for (corner in 0..3) {
        line.rewind()
        line.arcTo(-r, -r, r, r, (180f + 90f * corner) % 360f, 90f, true)
        translate(if (corner == 0 || corner == 3) l + r else right - r, if (corner < 2) t + r else bottom - r) {
            drawPath(cache.line, brushes.shine, alpha = opacity, style = shine)
            drawPath(cache.line, brushes.shade, alpha = opacity, style = shade)
        }
    }
}
