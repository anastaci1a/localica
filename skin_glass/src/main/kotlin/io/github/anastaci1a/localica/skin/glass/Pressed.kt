package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Ease
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Slides
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_presses.md.

/**
 * What a press makes of a thing. It lays a [gray] below the words, as [blend] says, so far [inset]
 * from the edges and with this [corner], and leaves the share [light] or [dark] of the words. That
 * [comes], and [goes] when the finger lifts or [ends] when it slides off or scrolls. A lift cuts
 * the first way short and goes on from what is seen then, or if each way starts [anew] from its
 * very beginning. On a sheet that turned [solid] it is another, and on the way there the two grays
 * cross.
 */
internal data class Pressed(
    val comes: AnimationSpec<Float> = snap(),
    val goes: AnimationSpec<Float> = snap(),
    val ends: AnimationSpec<Float> = goes,
    val anew: Boolean = false,
    val light: Float = 1f,
    val dark: Float = 1f,
    val gray: Shade = Shade(Color.Transparent, Color.Transparent),
    val blend: BlendMode = BlendMode.SrcOver,
    val inset: Dp = 0.dp,
    val corner: Dp = 0.dp,
    val solid: Pressed? = null,
)

private val soft = tween<Float>(durationMillis = 250, easing = Ease)

internal val row =
    Pressed(
        goes = soft,
        ends = snap(),
        gray =
            Shade(
                Color(red = 209, green = 209, blue = 214),
                Color(red = 58, green = 58, blue = 60),
            ),
    )
internal val glassRow =
    Pressed(
        goes = swing(response = 0.3f),
        ends = snap(),
        gray = Shade(Color.Black.copy(alpha = 0.12f), Color.White.copy(alpha = 0.11f)),
        solid = row,
    )
// Over the fill of a block it comes to that of [glassRow] alone.
internal val blockRow =
    glassRow.copy(gray = Shade(Color.Black.copy(alpha = 0.064f), Color.White.copy(alpha = 0.053f)))
internal val onGlass = Pressed(goes = tween(durationMillis = 470), light = 0.75f)
private val even = tween<Float>(durationMillis = 100, easing = EaseInOut)
internal val alertPill =
    Pressed(
        comes = even,
        goes = even,
        anew = true,
        gray = Color.Black.copy(alpha = 0.6f).let { Shade(it, it) },
        blend = BlendMode.DstOut,
    )

/** A flat surface, on which a thing answers as [pressed] says. */
internal open class Flat(private val pressed: Pressed) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(PlainSkin.materials.content) { rest(shape, fill ?: systemBackground, appearance) }

    override fun touch(appearance: Appearance): Indication = Presses(pressed, appearance.tone)
}

/** The surface of the page. */
internal object Paper : Flat(row) {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(PlainSkin.materials.content) {
            then(Marks).rest(shape, fill ?: systemBackground, appearance)
        }
}

/** Draws the lenses that lie on a surface which is no glass. */
internal data object Marks : ModifierNodeElement<MarksNode>() {
    override fun create() = MarksNode()

    override fun update(node: MarksNode) = Unit
}

internal class MarksNode : Surface(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        drawContent()
        for (mark in marks) mark { this@draw.drawContent() }
    }
}

// A fill of which the page shows a quarter, or that is mixed with white.
private fun fades(white: Float) =
    Shade(systemBackground.light.copy(alpha = 0.25f), Color.White.copy(alpha = white))

internal val grayButton = Flat(Pressed(goes = soft, light = 0.75f, gray = fades(white = 0.05f)))
internal val filledButton =
    Flat(Pressed(goes = soft, light = 0.75f, dark = 0.75f, gray = fades(white = 0.2f)))

internal val tile =
    Pressed(
        comes = swing(response = 0.5f),
        goes = swing(response = 0.5f),
        light = 0.2f,
        dark = 0.4f,
    )

/** A tile, which has no surface of its own. */
internal object Tile : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier = this

    override fun touch(appearance: Appearance): Indication = Presses(tile, appearance.tone)
}

/** A button in what opens. The gray takes its fill away, in a layer, so that the glass stays. */
internal object AlertButton : Flat(alertPill) {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(PlainSkin.materials.content) {
            graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .rest(shape, fill, appearance)
        }
}

/** How a finger chooses in a menu. */
internal val among =
    Slides(rest = 150.milliseconds, holds = 10.dp, stays = 100.milliseconds) { goal, appearance ->
        then(Glides(goal, appearance.tone))
    }

/** The title of a submenu. The gray of an item has its color and shape too, but ways of its own. */
internal val menuTitle =
    Pressed(
        gray = Shade(Color.Black.copy(alpha = 0.084f), Color.White.copy(alpha = 0.12f)),
        inset = 10.dp,
        corner = 22.dp,
    )

/** At this strength and below it the gray of a menu no longer glides. */
private const val GONE = 0.05f

/** Lays one gray below the items of a menu, which glides to the one at the [goal]. */
private data class Glides(private val goal: () -> Rect?, private val tone: Tone) :
    ModifierNodeElement<GlideNode>() {
    override fun create() = GlideNode(goal, tone)

    override fun update(node: GlideNode) {
        node.goal = goal
        node.tone = tone
    }
}

private class GlideNode(var goal: () -> Rect?, var tone: Tone) : Modifier.Node(), DrawModifierNode {
    private var last = Rect.Zero
    private val strength =
        Follows(this, Float.VectorConverter, { if (goal() == null) 0f else 1f }) {
            swing(response = 0.3f)
        }
    // It goes out where it is, and comes in its place at once.
    private val box =
        Follows(this, Rect.VectorConverter, { goal()?.also { last = it } ?: last }) {
            if (strength.value > GONE) swing(response = 0.18f) else null
        }

    override fun ContentDrawScope.draw() {
        val at = box.value
        val inset = menuTitle.inset.toPx()
        drawRoundRect(
            menuTitle.gray.at(tone),
            topLeft = Offset(at.left + inset, at.top),
            size = Size(at.width - 2 * inset, at.height),
            cornerRadius = CornerRadius(menuTitle.corner.toPx()),
            alpha = strength.value,
        )
        drawContent()
    }
}

/** Answers a press as [pressed] says, and a keyboard's focus and a pointer as Material does. */
internal data class Presses(private val pressed: Pressed, private val tone: Tone) :
    IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource) =
        PressNode(interactionSource, pressed, tone)
}

/** Comes and goes with each press of [source] as [pressed] says. */
internal suspend fun Animatable<Float, AnimationVector1D>.follow(
    source: InteractionSource,
    pressed: () -> Pressed,
) = coroutineScope {
    source.interactions.collect {
        val pressed = pressed()
        // It starts before the next press is read, which then ends it and not the other way round.
        fun go(goal: Float, spec: AnimationSpec<Float>) =
            launch(start = CoroutineStart.UNDISPATCHED) {
                if (pressed.anew) snapTo(1 - goal)
                animateTo(goal, spec)
            }
        when (it) {
            // What comes at once is still seen if a quick tap lets go at once.
            is PressInteraction.Press ->
                go(1f, pressed.comes).run { if (pressed.comes is SnapSpec) join() }
            is PressInteraction.Release -> go(0f, pressed.goes)
            is PressInteraction.Cancel -> go(0f, pressed.ends)
        }
    }
}

internal class PressNode(
    private val source: InteractionSource,
    private val on: Pressed,
    private val tone: Tone,
) : Modifier.Node(), DrawModifierNode {
    private val pressed
        get() = on.solid?.takeIf { 2 * onSolid > 1 } ?: on

    private val press = Animatable(0f)
    private val others = mutableStateListOf<Interaction>()

    override fun onAttach() {
        coroutineScope.launch { press.follow(source, ::pressed) }
        coroutineScope.launch {
            source.interactions.collect {
                when (it) {
                    is FocusInteraction.Focus,
                    is HoverInteraction.Enter -> others += it
                    is FocusInteraction.Unfocus -> others -= it.focus
                    is HoverInteraction.Exit -> others -= it.enter
                }
            }
        }
    }

    private fun DrawScope.gray(of: Pressed, share: Float) {
        val inset = of.inset.toPx()
        drawRoundRect(
            of.gray.at(tone),
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = CornerRadius(of.corner.toPx()),
            alpha = press.value * share,
            blendMode = of.blend,
        )
    }

    override fun ContentDrawScope.draw() {
        gray(on, share = if (on.solid == null) 1f else 1 - onSolid)
        on.solid?.let { gray(it, onSolid) }
        val left = lerp(1f, lerp(pressed.light, pressed.dark, tone.dark), press.value)
        if (left == 1f) drawContent()
        else
            drawIntoCanvas {
                // A letter can hang out of its box, but by less than its size.
                val around = size.toRect().inflate(17.sp.toPx())
                it.saveLayer(around, Paint().apply { alpha = left })
                drawContent()
                it.restore()
            }
        if (others.isNotEmpty()) drawRect(iosColors.text.at(tone), alpha = 0.1f)
    }
}
