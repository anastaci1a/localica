package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Forms
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Lets glass form and dissolve as its [way] and these [forms] say. The glass reads how far. */
internal data class Appears(val forming: Ref<Forming>, val way: Way, val forms: Forms) :
    ModifierNodeElement<Forming>() {
    override fun create() = Forming(way, forms).also { forming.value = it }

    override fun update(node: Forming) {
        node.way = way
        forming.value = node
    }
}

/** The node holds how far the glass has formed, so the skin holds nothing (P2.3). */
internal class Forming(way: Way, private val forms: Forms) : Modifier.Node(), DrawModifierNode {
    var way by mutableStateOf(way)
    private val has = Animatable(way.goal())

    // From 1 to 0 as it comes, and not back as it goes.
    private val shrinks = Animatable(0f)

    /** From 0, where there is no glass, to 1, and with a bounce a little beyond both. */
    val by
        get() = has.value

    /** How far each edge of this glass of [size] is from rest, because it comes larger. */
    fun outside(size: Size) =
        outside(size, forms.larger, shrinks.value, WIDER * requireDensity().density)

    override fun ContentDrawScope.draw() {
        if (by > 0f) drawContent()
    }

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { way.goal() }
                .collectLatest { goal ->
                    val pace = coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor
                    if (by == 0f && goal == 1f) {
                        delay((forms.wait * (pace ?: 1f)).toLong())
                        coroutineScope.launch {
                            shrinks.snapTo(1f)
                            shrinks.animateTo(0f, forms.spring)
                        }
                    }
                    // Started beside the old way, which it ends: ended first, its speed is lost.
                    coroutineScope.launch {
                        has.animateTo(goal, forms.spring)
                        way.onRest(goal)
                    }
                }
        }
    }
}

// How much wider and taller glass comes at most, in dp.
private const val WIDER = 16f

/**
 * How far each edge of glass of [size] is from rest while it has a share [still] to shrink. It came
 * [larger] times as large, but no side by more than [most].
 */
internal fun outside(size: Size, larger: Float, still: Float, most: Float): Rect {
    val x = still * minOf(size.width * (larger - 1), most) / 2
    val y = still * minOf(size.height * (larger - 1), most) / 2
    return Rect(-x, -y, x, y)
}

// The blur, in dp, out of which comes what lies on glass that forms.
private const val BLUR = 10f

// How many pixels Android adds to every blur.
private const val ADDS = 0.5f

/** Android's radius, above 0, for a Gaussian that is so [wide], both in pixels. */
internal fun radius(wide: Float) = (wide - ADDS).coerceAtLeast(minimumValue = 0.01f) / SOFTENS

/** A blur so [wide], in pixels, or none where Android adds more than that. */
internal fun soft(wide: Float) =
    if (wide <= ADDS) null else radius(wide).let { BlurEffect(it, it, TileMode.Decal) }

/** How wide a Gaussian is, in pixels, that Android gives this [radius]. */
internal fun wide(radius: Float) = radius * SOFTENS + ADDS

// What halving a picture and drawing it enlarged blurs, squared and in pixels of the half:
// (1 - 1 / 4^n) / 12 for n halvings, and 1/6 between those pixels, so nearly this.
private const val HALVED = 0.25f

// The widest blur, in pixels, that Android works out without halves of its own, anew in every
// frame.
private const val WIDEST = 4

/** How often to halve a picture until a blur so [wide], in pixels, is at most [WIDEST] in it. */
internal fun halvings(wide: Float): Int = if (wide <= WIDEST) 0 else 1 + halvings(wide / 2)

/**
 * What lies on glass that has [formed] so far, from 0 to 1, or that is at rest. It comes out of a
 * [blur] in dp. Its picture and the halves of that are drawn once, and a frame blurs only the one
 * that is small enough. At rest there are none.
 */
internal fun Modifier.fades(blur: Float = BLUR, formed: () -> Float?): Modifier {
    val rests by derivedStateOf { formed() == null }
    return drawWithCache {
        if (rests) return@drawWithCache onDrawWithContent { drawContent() }
        val most = halvings(blur * density)
        // Whole pixels however often it is halved.
        val least =
            (size / (1 shl most).toFloat()).run {
                IntSize(ceil(width).toInt(), ceil(height).toInt())
            }
        val pictures = List(most + 1) { obtainGraphicsLayer() }
        pictures.forEachIndexed { times, picture ->
            picture.compositingStrategy = CompositingStrategy.Offscreen
            picture.record(size = least * (1 shl (most - times))) {
                if (times == 0) drawContent()
                else scale(scale = 0.5f, Offset.Zero) { drawLayer(pictures[times - 1]) }
            }
        }
        onDrawWithContent {
            val share = formed() ?: return@onDrawWithContent drawContent()
            val wide = blur * (1 - share) * density
            val times = halvings(wide)
            val larger = (1 shl times).toFloat()
            val left = if (times == 0) wide else sqrt((wide / larger).pow(2) - HALVED)
            pictures.forEachIndexed { at, picture ->
                picture.alpha = if (at == times) share else 1f
                picture.renderEffect = if (at == times) soft(left) else null
            }
            scale(larger, Offset.Zero) { drawLayer(pictures[times]) }
        }
    }
}

/** The share of its tint on glass that has [formed] so far, as in docs/glass_buttons.md. */
internal fun tinted(formed: Float) = minOf(formed, 1f).pow(2)

internal operator fun Shade.times(share: Float) =
    Shade(light.copy(light.alpha * share), dark.copy(dark.alpha * share))

/**
 * What the face of glass that has [formed] so far makes of the page: by how much it multiplies its
 * color, what it adds, and how much of its brightness it takes away. No opacity goes beyond 1. The
 * source is in docs/glass_buttons.md.
 */
internal fun face(formed: Float, dark: Float): FloatArray {
    val share = minOf(formed, 1f)
    val page = lerp(start = 1f, stop = 0.6f, share * share)
    val square = share * formed * lerp(start = 1f, stop = 0.6f, share)
    val adds = square * lerp(start = 0.5f, stop = 0.2f, dark) + (1 - page) * (1 - dark)
    val evens = square * lerp(start = 0.47f, stop = 0.6f, dark)
    val screen = lerp(start = 1f, stop = 0.97f, share)
    return floatArrayOf(screen * page, screen * adds, screen * evens)
}
