package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_buttons.md.

private const val VEIL = 0.85f

// How far the line lies inside the bar at the top.
private val inside = 10.dp

// How far an edge goes to both sides of its line.
private val reach = 54.dp

// How an edge comes and goes, by itself and under a finger.
private val free = swing<Offset>(damping = 1f, response = 0.35f)
private val touched = swing<Offset>(damping = 1f, response = 0.2f)

/**
 * The edges under which a page goes out of sight at its bars, which are as high as [top] and
 * [bottom] say. One is there while [scroll] has more of the page on that side.
 */
internal data class Edges(
    val top: () -> Dp,
    val bottom: () -> Dp,
    val scroll: ScrollableState,
    val tone: Tone,
) : ModifierNodeElement<EdgesNode>() {
    override fun create() = EdgesNode(this)

    override fun update(node: EdgesNode) {
        node.now = this
    }
}

internal class EdgesNode(first: Edges) : DelegatingNode(), PointerInputModifierNode {
    var now by mutableStateOf(first)
    private var held = false

    // How much is there of the edge at the top, as x, and of the one at the bottom, as y. It is
    // made while the page is first drawn, because only then the page knows its ends.
    private var shown: Animatable<Offset, AnimationVector2D>? = null

    init {
        delegate(
            CacheDrawModifierNode {
                val above = edge(now.top() - inside)
                val below = edge(now.bottom())
                onDrawWithContent {
                    drawContent()
                    val (top, bottom) = (shown ?: follow()).value
                    above(top)
                    rotate(degrees = 180f) { below(bottom) }
                }
            }
        )
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        held = pointerEvent.changes.any { it.pressed }
    }

    override fun onCancelPointerInput() {
        held = false
    }

    // Compose gives the node to another page.
    override fun onDetach() {
        shown = null
    }

    private fun goal(): Offset {
        val scroll = now.scroll
        return Offset(
            if (scroll.canScrollBackward) 1f else 0f,
            if (scroll.canScrollForward && now.bottom() > 0.dp) 1f else 0f,
        )
    }

    private fun follow() =
        Animatable(goal(), Offset.VectorConverter).also {
            shown = it
            coroutineScope.launch {
                snapshotFlow(::goal).collect { goal ->
                    launch { it.animateTo(goal, if (held) touched else free) }
                }
            }
        }

    /** One edge at the top, with its line at [line]. It is told how much of it is there. */
    private fun CacheDrawScope.edge(line: Dp): DrawScope.(Float) -> Unit {
        val end = (line + reach).toPx()
        val colors = mask.map { PlainSkin.page.at(now.tone).copy(alpha = VEIL * it) }
        val fade = Brush.verticalGradient(colors, (line - reach).toPx(), end)
        return { drawRect(fade, size = Size(size.width, end), alpha = it) }
    }

    private companion object {
        // A straight edge under a blur of 18, in steps of 9.
        val mask =
            listOf(1f, 0.994f, 0.977f, 0.933f, 0.841f, 0.691f, 0.5f).let { half ->
                half + half.dropLast(1).reversed().map { 1 - it }
            }
    }
}
