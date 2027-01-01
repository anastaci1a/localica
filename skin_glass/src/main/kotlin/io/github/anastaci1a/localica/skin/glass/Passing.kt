package io.github.anastaci1a.localica.skin.glass

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Fade
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.time.Duration.Companion.seconds

// The source of every value here is in docs/skin_glass.md.

// How far a covered page goes, in its own width.
private const val BACK = 0.3f

// How dark the veil over a covered page gets.
private const val VEIL = 0.1f

// The shadow around the page that covers it: how dark, and in dp how wide a Gaussian, how far that
// is seen, and how far up it lies.
private const val SHADE = 0.04f
private const val WIDE = 12f
private const val SEEN = 34f
private const val UP = 3f

/**
 * What draws the shadow at the left of a page with this [outline]. Its picture is made here, once,
 * with a pixel for each dp, which is enough for so wide a blur.
 */
private fun CacheDrawScope.shadow(outline: Outline): DrawScope.() -> Unit {
    val corner = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
    val box = Rect(-SEEN * density, 0f, corner, size.height)
    val (wide, high) = box.size / density
    val picture = ImageBitmap(ceil(wide).toInt(), ceil(high).toInt(), ImageBitmapConfig.F16)
    val paint = Paint().apply { color = Color.Black.copy(alpha = SHADE) }
    paint.asFrameworkPaint().maskFilter =
        BlurMaskFilter(radius(WIDE * density), BlurMaskFilter.Blur.NORMAL)
    Canvas(picture).run {
        scale(1 / density, 1 / density)
        translate(-box.left, -UP * density)
        drawOutline(outline, paint)
    }
    val shader = ImageShader(picture) as BitmapShader
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        shader.filterMode = BitmapShader.FILTER_MODE_LINEAR
    shader.setLocalMatrix(
        Matrix().apply {
            setScale(density, density)
            postTranslate(box.left, 0f)
        }
    )
    // The dither of Android would add light to black, on top of the scatter.
    val still = Paint()
    still.asFrameworkPaint().isDither = false
    return {
        scattered(shader).applyTo(box.size, still, alpha = 1f)
        drawContext.canvas.drawRect(box, still)
    }
}

// How long tabs change, in seconds, and how large one is that is not in view.
private const val CHANGE = 0.467f
private const val AWAY = 0.9933f

/** How far a spring of this [response] is when it has gone since [start], all in seconds. */
private fun gone(time: Float, start: Float, response: Float): Float {
    val turned = 2 * PI.toFloat() * (time - start).coerceAtLeast(0f) / response
    return 1 - (1 + turned) * exp(-turned)
}

/** How a tab fades into another that lies over it. */
internal val fade =
    Fade(
        CHANGE.toDouble().seconds,
        alpha = {
            val time = it * CHANGE
            if (it < 1) gone(time, start = 0.05f, response = 0.133f)
            else 1 - gone(time - CHANGE, start = 0.183f, response = 0.133f)
        },
        scale = {
            val time = it * CHANGE
            val small =
                if (it < 1) 1 - gone(time, start = 0.067f, response = 0.4f)
                else gone(time - CHANGE, start = 0f, response = 0.2f)
            lerp(1f, AWAY, small)
        },
    )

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
        val own = Path().apply { addOutline(outline) }
        val shadow by lazy { shadow(outline) }
        onDrawWithContent {
            val under = at() - 1
            if (under < 0) clipPath(own, ClipOp.Difference) { scale(side, 1f, block = shadow) }
            if (under <= 0) return@onDrawWithContent drawContent()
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
