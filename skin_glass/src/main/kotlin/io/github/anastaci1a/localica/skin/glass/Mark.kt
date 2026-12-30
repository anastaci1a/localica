package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import kotlin.math.abs
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_controls.md, and of the colors in
// docs/skin_glass.md.

private val light = Color(red = 0.129f, green = 0.129f, blue = 0.129f)
private val contrast = Color(red = 0.3925f, green = 0.3925f, blue = 0.3925f)
private val dim = Color(red = 0.93f, green = 0.93f, blue = 0.93f)

private val feel =
    Feel(
        up = swing(response = 0.25f),
        down = swing(response = 0.25f),
        stretches = swing(damping = 0.9f, response = 0.5f),
        scales = 0.75f..1.15f,
        one = 2500,
    )

// How near it ends, in widths of a tab: less than a pixel.
private const val REST = 0.0001f

// How it goes after a finger that moves, and how it goes there else.
private val after = swing(damping = 0.85f, response = 0.2f, rest = REST)
private val there = swing(damping = 0.85f, response = 0.4f, rest = REST)

// How much larger the lifted mark is on every side, how near its tab it lands, and how much larger
// the words in it are.
private val wider = 8.dp
private val near = 8.dp
private const val WORDS = 0.16f

/** Marks the chosen tab behind the words of all, and takes the mark to its [goal]. */
internal data class Mark(
    private val goal: () -> Rect?,
    private val held: () -> Boolean,
    private val appearance: Appearance,
) : ModifierNodeElement<Marked>() {
    override fun create() = Marked(goal, held, appearance)

    override fun update(node: Marked) {
        node.goal = goal
        node.held = held
        node.appearance = appearance
        node.join()
    }
}

/**
 * The mark of a bar. At rest it is the glass below it in other colors, laid on what is there. The
 * glass of the bar, if it has one, draws it as a lens while it is lifted.
 */
internal class Marked(
    var goal: () -> Rect?,
    var held: () -> Boolean,
    override var appearance: Appearance,
) : Lifts() {
    // In widths of its tab, so it goes along when the bar changes its own.
    private val place by lazy { Animatable(goal()?.run { left / width } ?: 0f) }
    override val moves = Held(this, feel) { place.value * (goal()?.width ?: 0f) }
    private lateinit var words: GraphicsLayer
    private lateinit var pane: Pane

    init {
        delegate(
            CacheDrawModifierNode {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    pane = Pane(this) { appearance }
                words = obtainGraphicsLayer()
                val two = obtainGraphicsLayer()
                two.compositingStrategy = CompositingStrategy.Offscreen
                onDrawWithContent {
                    val goal = goal() ?: return@onDrawWithContent drawContent()
                    val lift = moves.lift.value.coerceIn(0f, 1f)
                    val box = moves.stretched(large(goal))
                    val dark = (1 - lift) * appearance.tone.dark
                    val bright = 1 - lift - dark
                    if (dark > 0f) pill(box, light.copy(alpha = dark), BlendMode.Plus)
                    if (bright > 0f) {
                        pill(box, contrast.copy(alpha = bright), BlendMode.Overlay)
                        pill(box, lerp(Color.White, dim, bright), BlendMode.Modulate)
                    }
                    if (lift == 0f) return@onDrawWithContent drawContent()
                    words.record { this@onDrawWithContent.drawContent() }
                    two.record {
                        drawLayer(words)
                        val (text, accent) = iosColors.run { text to accent }
                        drawRect(text.at(appearance.tone), blendMode = BlendMode.SrcIn)
                        pill(box, accent.at(appearance.tone), BlendMode.SrcIn)
                        pill(box, Color.Black.copy(alpha = overBar.glass(lift)), BlendMode.DstOut)
                    }
                    drawLayer(two)
                }
            }
        )
    }

    private fun DrawScope.large(goal: Rect) =
        Rect(Offset(place.value * goal.width, goal.top), goal.size)
            .inflate(wider.toPx() * moves.lift.value)

    /** The words of the tabs lie in the lens. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun DrawScope.draws(below: DrawScope.(seen: Rect) -> Unit) {
        val lift = moves.lift.value
        val large = large(goal() ?: return)
        val box = moves.stretched(large)
        val grows = moves.stretch.value * (1 + WORDS * lift)
        pane.run {
            lens(large.size.pill(), box, overBar, lift) { seen ->
                placed(box.center - seen.topLeft + Offset(0f, seen.height), grows) {
                    translate(-large.center.x, -large.center.y) { drawLayer(words) }
                }
                drawRect(
                    iosColors.accent.at(appearance.tone),
                    blendMode = BlendMode.SrcIn,
                )
                clipRect(bottom = seen.height) { below(seen) }
            }
        }
    }

    override fun onAttach() {
        super.onAttach()
        coroutineScope.launch {
            // Only a finger lifts it, and it stays so until it is near its tab.
            snapshotFlow { (held() || moves.lift.targetValue == 1f && isFar()) && surface != null }
                .collectLatest(moves::hold)
        }
        coroutineScope.launch {
            snapshotFlow { goal()?.run { left / width } to held() }
                .collect { (share, held) ->
                    if (share == null) return@collect
                    val spring = if (moves.led && held) after else there
                    moves.led = held
                    coroutineScope.launch(moves.pace()) { place.animateTo(share, spring) }
                }
        }
    }

    private fun isFar() =
        goal().let {
            it != null &&
                abs(place.value * it.width - it.left) >= near.value * requireDensity().density
        }
}

// Skia draws the upper and the lower corners apart. If they had half the height, rounding could let
// them overlap in a row, which is then blended more than once (`theMarkHasNoSeam`).
private fun DrawScope.pill(box: Rect, color: Color, mode: BlendMode) {
    val corner = CornerRadius(box.deflate(delta = 0.1f).minDimension / 2)
    drawRoundRect(color, box.topLeft, box.size, corner, blendMode = mode)
}
