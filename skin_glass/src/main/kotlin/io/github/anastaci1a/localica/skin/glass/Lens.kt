package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import kotlin.math.tanh
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md.

/** Makes a thumb a lens of clear glass while it is dragged, where the phone can draw that. */
internal data class Lens(private val appearance: Appearance) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            object : Modifier.Node() {}
        else Lifted(interactionSource, appearance)
}

// How much larger a lifted thumb is, and how much sooner it is all glass.
private const val LIFTED = 0.55f
private const val SOONER = 4

// How much wider and how much lower a thumb is for each dp per second and second that it gets
// faster, and how far it runs ahead, as a share of what it gets narrower.
private const val WIDER = 0.15f / 2000
private const val LOWER = 0.25f / 2000
private const val AHEAD = 0.2f

// How much a new frame counts beside those before it.
private const val NEW = 0.3f

// What is left of a stretch beyond a tenth, and how much more there can be.
private const val LEFT = 0.55f
private const val ROOM = 0.2f / 3

private val even = Offset(1f, 1f)

/** At rest it draws the thumb and nothing else. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lifted(private val source: InteractionSource, appearance: Appearance) :
    DelegatingNode(), LayoutAwareModifierNode {
    private val lift = Animatable(0f)
    private val stretch = Animatable(even, Offset.VectorConverter)
    private lateinit var lies: LayoutCoordinates

    init {
        delegate(
            CacheDrawModifierNode {
                val lens = Pane(this, appearance, ground = PlainSkin.page.at(appearance.tone))
                val pill = obtainGraphicsLayer()
                // So that a layer that fades does not cut the shadow.
                pill.compositingStrategy = CompositingStrategy.ModulateAlpha
                onDrawWithContent {
                    val lift = lift.value
                    if (lift == 0f) return@onDrawWithContent drawContent()
                    val stretch = stretch.value
                    val grows = stretch * (1 + LIFTED * lift)
                    val large = Size(size.width * grows.x, size.height * grows.y)
                    val shift = Offset(AHEAD * size.width * (1 - stretch.x), 0f)
                    val box = Rect(center - large.center + shift, large)
                    val glass = RoundRect(size.toRect(), CornerRadius(size.minDimension / 2))
                    val at = lies.positionInRoot()
                    lens.whole.alpha = (SOONER * lift).coerceIn(0f, 1f)
                    val alone = lens.run { recorded(glass, box, at, sees(glass, box, at)) }
                    alone()
                    pill.alpha = (1 - lift).coerceIn(0f, 1f)
                    pill.record { this@onDrawWithContent.drawContent() }
                    translate(box.left, box.top) {
                        scale(grows.x, grows.y, Offset.Zero) { drawLayer(pill) }
                    }
                }
            }
        )
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        lies = coordinates
    }

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest {
                val held = it is DragInteraction.Start
                // Not a child, so that the next one goes on from its place and speed.
                coroutineScope.launch {
                    if (held) lift.animateTo(1f, swing(damping = 0.625f, response = 0.27f))
                    else lift.animateTo(0f, swing(damping = 0.7f, response = 0.5f))
                }
                if (held) follow() else stretch(even)
            }
        }
    }

    /** Stretches with how fast the thumb gets faster. Lengths are in dp. */
    private suspend fun follow() {
        val density = requireDensity().density
        var time = withFrameNanos { it }
        var place = lies.positionInParent().x / density
        var speed = 0f
        var gain = 0f
        while (true) {
            val now = withFrameNanos { it }
            val passed = (now - time).nanoseconds.toDouble(DurationUnit.SECONDS).toFloat()
            time = now
            val next = lerp(place, lies.positionInParent().x / density, NEW)
            val faster = lerp(speed, (next - place) / passed, NEW)
            gain = lerp(gain, (faster - speed) / passed, NEW)
            place = next
            speed = faster
            stretch(Offset(soft(1 + WIDER * gain), soft(1 - LOWER * gain)))
        }
    }

    private fun stretch(to: Offset) {
        coroutineScope.launch { stretch.animateTo(to, swing(damping = 0.56f, response = 0.444f)) }
    }
}

/** This [scale], of which ever less is left beyond a tenth. */
private fun soft(scale: Float): Float {
    val near = scale.coerceIn(minimumValue = 0.9f, maximumValue = 1.1f)
    return near + ROOM * tanh(LEFT * (scale - near) / ROOM)
}
