package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.roundToInt

// The first row of every part, and of the page. Above it lie one that is empty and six that tell
// the program, for each column, the first and the last column of its part, the last row, how wide
// the blur is, and the first column and row of what it blurs.
private const val TOP = 7

// The steps in a pixel in which that is told, and those of a color, of which a number takes two.
private const val FINE = 1000
private const val LEVELS = 256

// The sides of the picture that Android keeps of a layer are multiples of this.
private const val STEP = 64

/** The side of the picture that Android keeps of a layer with this [side]. */
internal fun filled(side: Float) = ceil(side / STEP).toInt() * STEP

/** Lets glass show its [part] of the page. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal data class Shares(val part: Ref<Part>) : ModifierNodeElement<Part>() {
    override fun create() = Part().also { part.value = it }

    override fun update(node: Part) {
        part.value = node
    }
}

/** What one piece of glass shows of a page, in a [place] of its own in the [Copies] of that. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Part : Modifier.Node() {
    private var copies: Copies? = null
    var place = IntRect.Zero
        private set

    var seen = IntRect.Zero
        private set

    private var wide = 0f

    /** What draws the [seen] part of the [page] at half its size, in a blur that is so [wide]. */
    fun DrawScope.blurred(page: GraphicsLayer, seen: IntRect, wide: Float): DrawScope.() -> Unit {
        val half = half(seen)
        // With a pixel on each side, which glass at the edge of the window takes in as it grows.
        val size = IntSize(filled(half.width + 2f), filled(TOP + half.height + 1f))
        val drawn = Drawn(page, seen.left and 1, seen.top and 1)
        val now =
            copies?.takeIf { it.drawn == drawn && place.size == size }
                ?: run {
                    leave()
                    pages
                        .getOrPut(drawn) { Copies(drawn, requireGraphicsContext()) }
                        .also {
                            place = IntRect(IntOffset(it.free(size.width), y = 0), size)
                            it.parts += this@Part
                            copies = it
                        }
                }
        this@Part.seen = seen
        this@Part.wide = wide
        now.record()
        val left = place.left
        return { translate(-left - 1f, -TOP.toFloat()) { drawLayer(now.blurred) } }
    }

    /** Tells the program of this part, where the picture of the page begins [at] a place in it. */
    fun DrawScope.tell(at: IntOffset) {
        val half = half(seen)
        val from = (seen.topLeft - at) / 2f
        val told =
            listOf(
                place.left + 1,
                place.left + half.width,
                TOP + half.height - 1,
                (wide * FINE).roundToInt(),
                from.x,
                TOP + from.y,
            )
        told.forEachIndexed { row, number ->
            val color = Color(number / LEVELS, number % LEVELS, blue = 0)
            val left = Offset(place.left.toFloat(), row.toFloat())
            drawRect(color, left, Size(half.width + 2f, height = 1f))
        }
    }

    fun leave() {
        copies?.run {
            parts -= this@Part
            if (parts.isEmpty()) release() else record()
        }
        copies = null
    }

    override fun onDetach() = leave()
}

/** The size at half of its own. */
private fun half(seen: IntRect) = IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)

/**
 * A [page] at half its size. Its words move to whole pixels of that, so it is another picture from
 * an odd pixel [across] or [down] than from an even one.
 */
private data class Drawn(val page: GraphicsLayer, val across: Int, val down: Int)

/** Every page over which small glass lies now. The glass takes its page out when it goes. */
private val pages = mutableMapOf<Drawn, Copies>()

/**
 * The [parts] of one page, beside each other in one picture. So Android changes its target as often
 * for the blur of all as for that of one. It walks through the page once for each time that this
 * draws it, and again for each piece of glass, so this draws it once for all.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Copies(val drawn: Drawn, private val context: GraphicsContext) {
    val parts = mutableListOf<Part>()
    private val sharp = context.createGraphicsLayer().apply { renderEffect = Beside.blur }

    // It holds pixels, because Android runs a program anew for each clip its layer is drawn in.
    val blurred =
        context.createGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }

    fun free(width: Int) = free(parts.map { it.place.left until it.place.right }, width)

    fun record() {
        val seen = parts.map { it.seen }
        val at = IntOffset(seen.minOf { it.left }, seen.minOf { it.top })
        val all = half(IntRect(at, IntOffset(seen.maxOf { it.right }, seen.maxOf { it.bottom })))
        val size = IntSize(parts.maxOf { it.place.right }, parts.maxOf { it.place.bottom })
        val whole = IntSize(maxOf(size.width, all.width), maxOf(size.height, TOP + all.height))
        sharp.record(Density(1f), LayoutDirection.Ltr, whole) {
            for (part in parts) part.run { tell(at) }
            clipRect(top = TOP.toFloat()) {
                translate(top = TOP.toFloat()) {
                    scale(scale = 0.5f, Offset.Zero) {
                        translate(-at.x.toFloat(), -at.y.toFloat()) { drawLayer(drawn.page) }
                    }
                }
            }
        }
        blurred.record(Density(1f), LayoutDirection.Ltr, size) { drawLayer(sharp) }
    }

    fun release() {
        pages -= drawn
        context.releaseGraphicsLayer(sharp)
        context.releaseGraphicsLayer(blurred)
    }
}

/** The first place that is so [wide] and lies beside all that are [taken]. */
internal fun free(taken: List<IntRange>, wide: Int) =
    (taken.map { it.last + 1 } + 0).sorted().first { from ->
        taken.none { it.first < from + wide && from <= it.last }
    }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Beside {
    val blur = program(GAUSS + BESIDE, end = "").twice().asComposeRenderEffect()
}

/**
 * Blurs each part for itself. Beyond it there is nothing, so its last pixel goes on. Some phones go
 * on in 16 bits with what a picture gives, unless it becomes a whole number. So what is told does.
 */
private const val BESIDE =
    """
    float told(float2 pixel, float row) {
        int2 color = int2(255 * float2(picture.eval(float2(pixel.x, row + 0.5)).rg) + 0.5);
        return float($LEVELS * color.x + color.y);
    }

    half4 main(float2 pixel) {
        if (pixel.y < 6) return picture.eval(pixel);
        float2 to = float2(told(pixel, 1), told(pixel, 2)) + 0.5;
        if (pixel.y > to.y + 1) return half4(0);
        float wide = told(pixel, 3) / $FINE;
        float2 from = float2(told(pixel, 0), $TOP) + 0.5;
        // Only the first of the two reads the page.
        float2 away = next.x * (float2(told(pixel, 4), told(pixel, 5)) + 0.5 - from);
        return spread(pixel + away, wide, ceil(3 * wide), from + away, to + away);
    }
    """
