package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Forms
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Way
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

    /** From 0, where there is no glass, to 1. */
    val by
        get() = has.value

    override fun ContentDrawScope.draw() {
        if (by > 0f) drawContent()
    }

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { way.goal() }
                .collectLatest { goal ->
                    val pace = coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor
                    if (by == 0f && goal == 1f) delay((forms.wait * (pace ?: 1f)).toLong())
                    // Started beside the old way, which it ends: ended first, its speed is lost.
                    coroutineScope.launch {
                        has.animateTo(goal, forms.spring)
                        way.onRest(goal)
                    }
                }
        }
    }
}

// The blur, in dp, out of which comes what lies on glass that forms.
private const val BLUR = 10f

// How many pixels Android adds to every blur.
private const val ADDS = 0.5f

/** Android's radius, above 0, for a Gaussian that is so [wide], both in pixels. */
internal fun radius(wide: Float) = (wide - ADDS).coerceAtLeast(minimumValue = 0.01f) / SOFTENS

/** How wide a Gaussian is, in pixels, that Android gives this [radius]. */
internal fun wide(radius: Float) = radius * SOFTENS + ADDS

/** What lies on glass that has [formed] so far. */
internal fun Modifier.fades(formed: () -> Float) = graphicsLayer {
    // At 0 the glass is not drawn. A screen reader passes over what is fully transparent.
    if (formed() > 0f && formed() < 1f) {
        val blur = radius(BLUR * (1 - formed()) * density)
        alpha = formed()
        renderEffect = BlurEffect(blur, blur, TileMode.Decal)
    }
}

/** This tint at a share [of] its opacity. */
internal operator fun Shade.times(of: Float) =
    Shade(light.copy(light.alpha * of), dark.copy(dark.alpha * of))

/**
 * What the face of glass that has [formed] so far makes of the page: by how much it multiplies its
 * color, what it adds, and how much of its brightness it takes away. The source is in
 * docs/glass_buttons.md.
 */
internal fun face(formed: Float, dark: Float): FloatArray {
    val page = lerp(start = 1f, stop = 0.6f, formed)
    val square = formed * formed
    val adds = page * square * lerp(start = 0.5f, stop = 0.2f, dark) + (1 - page) * (1 - dark)
    val evens = page * square * lerp(start = 0.47f, stop = 0.6f, dark)
    val screen = lerp(start = 1f, stop = 0.97f, formed)
    return floatArrayOf(screen * page, screen * adds, screen * evens)
}
