package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_buttons.md.

private const val VEIL = 0.85f

// The shade in a light app, and in a dark one below light glass and below dark glass.
private const val SHADE = 0.25f
private const val BELOW_LIGHT = 0.3f
private const val BELOW_DARK = 0.6f

// How much of a new brightness counts while the page moves.
private const val NEW = 0.7f

// The speed below which the veil comes back, in dp in a millisecond.
private const val SLOW = 0.15f

// How far the line lies inside the bar at the top.
private val inside = 10.dp

// How far an edge goes to both sides of its line.
private val reach = 54.dp

// How an edge comes and goes, by itself and under a finger.
private val free = swing<Offset>(response = 0.35f)
private val touched = swing<Offset>(response = 0.2f)

// How a bar turns with the page.
private val turns = swing<Float>(response = 0.6f)

/**
 * Whether a page has the [veil] at a bar, not the shade, and whether the glass there is [light].
 */
internal data class Look(val veil: Boolean, val light: Boolean) {
    /**
     * The look over a page of this [brightness], whose color is as bright as [own], in a [dark] app
     * or a light one. A page that is not [slow] gets no veil.
     */
    fun next(brightness: Float, own: Float, dark: Boolean, slow: Boolean): Look {
        fun bright(was: Boolean, low: Float, high: Float) =
            brightness > high || was && brightness >= low
        val veils =
            if (dark)
                !bright(
                    !veil,
                    lerp(own, stop = 1f, fraction = 0.1f),
                    lerp(own, stop = 1f, fraction = 0.3f),
                )
            else bright(veil, lerp(0f, own, fraction = 0.7f), lerp(0f, own, fraction = 0.9f))
        return Look(
            veils && (veil || slow),
            if (dark) bright(light, low = 0.6f, high = 0.9f)
            else bright(light, low = 0.2f, high = 0.5f),
        )
    }
}

/** The bars in glass, each in the tone that the page below it asks for. */
internal class GlassBars(val appearance: Appearance) : Bars(appearance.tone) {
    override val header = Ground(appearance.tone)
    override val tabs = Ground(appearance.tone)
    override val title = header.words

    override fun Modifier.fade(
        page: Recipe?,
        top: () -> Dp,
        bottom: () -> Dp,
        scroll: ScrollableState,
    ) =
        then(
            Edges(
                page?.run { (fill ?: systemBackground).at(appearance.tone) },
                top,
                bottom,
                scroll,
                this@GlassBars,
            )
        )

    override fun Modifier.cut(left: () -> Dp) = drawWithContent {
        drawContent()
        val high = 2.dp.toPx()
        val from = Offset(0f, size.height - high)
        val to = Offset(0f, size.height)
        val colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.045f))
        val strip = scattered(LinearGradientShader(from, to, colors))
        val share = (left() / 6.dp).coerceIn(0f, 1f)
        drawRect(strip, from, Size(size.width, high), alpha = share)
    }
}

/** The page below one bar in an app of the tone [app]. It is the tone of the glass there. */
internal class Ground(private val app: Tone) : Tone {
    private val first = Look(veil = true, light = app.dark == 0f)
    private var look = first
    private val veil = Animatable(1f)
    private val glass = Animatable(app.dark)

    // Null without an edge.
    private var brightness by mutableStateOf<Float?>(null)

    override val dark
        get() = glass.value

    /** The tone of the words that lie on the page itself. */
    val words =
        object : Tone {
            override val dark
                get() = 1 - veil.value * (1 - app.dark)
        }

    private val shade
        get() = lerp(SHADE, lerp(BELOW_LIGHT, BELOW_DARK, dark), app.dark)

    /** What lies over a [page] of this color. */
    fun cover(page: Color) =
        lerp(Color.Black.copy(alpha = shade), page.copy(alpha = VEIL), veil.value)

    /** How bright the glass counts as, or null without an edge. */
    val bright
        get() = brightness?.let {
            val shaded = it + shade * (1 - veil.value) * (1 - it)
            lerp(
                shaded.coerceAtLeast(minimumValue = 0.75f),
                it.coerceAtMost(maximumValue = 0.4f),
                dark,
            )
        }

    /** Another page comes. */
    fun clear() {
        look = first
        brightness = null
    }

    /**
     * Turns by [way] to the look over a [page] of this brightness, or [found] null without an edge.
     * If the page [rests] it counts at once. Only a [slow] page gets the veil back.
     */
    fun CoroutineScope.hears(
        page: Color,
        found: Float?,
        rests: Boolean,
        slow: Boolean,
        way: AnimationSpec<Float>,
    ) {
        val before = brightness.takeUnless { rests }
        brightness = found?.let { lerp(before ?: it, it, NEW) }
        val own = luma(page.red, page.green, page.blue)
        look = look.next(brightness ?: own, own, app.dark == 1f, slow || rests || found == null)
        launch { veil.animateTo(if (look.veil) 1f else 0f, way) }
        launch { glass.animateTo(if (look.light) 0f else 1f, way) }
    }
}

/**
 * The edges under which a [page] goes out of sight at its bars, which are as high as [top] and
 * [bottom] say. One is there while [scroll] has more of the page on that side. The [bars] are told
 * how bright the page is there. What scrolls on glass has no color of a page. It gets weaker
 * itself, so that nothing but the glass covers it.
 */
internal data class Edges(
    val page: Color?,
    val top: () -> Dp,
    val bottom: () -> Dp,
    val scroll: ScrollableState,
    val bars: GlassBars,
) : ModifierNodeElement<EdgesNode>() {
    override fun create() = EdgesNode(this)

    override fun update(node: EdgesNode) {
        node.now = this
    }
}

internal class EdgesNode(first: Edges) : DelegatingNode(), PointerInputModifierNode {
    var now by mutableStateOf(first)
    private var held = false

    // How much is there of the edge at the top, as x, and of the one at the bottom, as y.
    private val shown =
        Follows(this, Offset.VectorConverter, ::goal) { if (held) touched else free }

    // The page without its edges, once it is drawn.
    private var page: GraphicsLayer? = null
    private var frames: ViewTreeObserver.OnPreDrawListener? = null
    private var new = true

    // How far the page has moved since the time [then].
    private var moved = 0f
    private var then = 0L

    init {
        delegate(
            CacheDrawModifierNode {
                val layer = obtainGraphicsLayer()
                val above =
                    edge(now.top() - if (now.page == null) 0.dp else inside, now.bars.header)
                val below = edge(now.bottom(), now.bars.tabs)
                onDrawWithContent {
                    val (top, bottom) = shown.value
                    val edges: DrawScope.() -> Unit = {
                        above(top)
                        rotate(degrees = 180f) { below(bottom) }
                    }
                    val own = now.page == null
                    layer.compositingStrategy =
                        if (own && shown.value != Offset.Zero) CompositingStrategy.Offscreen
                        else CompositingStrategy.Auto
                    layer.record {
                        this@onDrawWithContent.drawContent()
                        if (own) edges()
                    }
                    drawLayer(layer)
                    if (own) return@onDrawWithContent
                    page = layer
                    edges()
                }
            }
        )
        delegate(
            nestedScrollModifierNode(
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        moved += consumed.y
                        return Offset.Zero
                    }
                },
                dispatcher = null,
            )
        )
    }

    override fun onAttach() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || now.page == null) return
        now.bars.header.clear()
        now.bars.tabs.clear()
        val view = requireView()
        view.viewTreeObserver.addOnPreDrawListener(Frames(view, ::measure).also { frames = it })
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun measure(rests: Boolean) {
        val page = page ?: return
        val color = now.page ?: return
        // At once, while the page is as it was drawn.
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val time = SystemClock.uptimeMillis()
            val slow = abs(moved) < SLOW * requireDensity().density * (time - then)
            moved = 0f
            then = time
            val bars = now.bars
            val (top, bottom) = if (bars.appearance.solid) Offset.Zero else goal()
            val size = page.size.toSize()
            val (above, below) = with(requireDensity()) { now.top().toPx() to now.bottom().toPx() }
            val (header, tabs) =
                Meter.brightness(
                    page,
                    Rect(0f, 0f, size.width, above).takeIf { top == 1f },
                    Rect(0f, size.height - below, size.width, size.height).takeIf { bottom == 1f },
                )
            bars.header.run { hears(color, header, rests, slow, if (new) snap() else turns) }
            bars.tabs.run { hears(color, tabs, rests, slow, turns) }
            new = false
        }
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

    override fun onDetach() {
        shown.end()
        page = null
        requireView().viewTreeObserver.removeOnPreDrawListener(frames)
        new = true
    }

    private fun goal(): Offset {
        val scroll = now.scroll
        return Offset(
            if (scroll.canScrollBackward && now.top() > 0.dp) 1f else 0f,
            if (scroll.canScrollForward && now.bottom() > 0.dp) 1f else 0f,
        )
    }

    /** One edge at the top, with its line at [line]. It is told how much of it is there. */
    private fun CacheDrawScope.edge(line: Dp, ground: Ground): DrawScope.(Float) -> Unit {
        val from = Offset(0f, (line - reach).toPx())
        val to = Offset(0f, (line + reach).toPx())
        return {
            val page = now.page
            val color = if (page == null) Color.Black.copy(alpha = VEIL) else ground.cover(page)
            val colors = mask.map { part -> color.copy(alpha = color.alpha * part) }
            val fade = scattered(LinearGradientShader(from, to, colors))
            val blend = if (page == null) BlendMode.DstOut else BlendMode.SrcOver
            drawRect(fade, size = Size(size.width, to.y), alpha = it, blendMode = blend)
        }
    }

    private companion object {
        // A straight edge under a blur of 18, in steps of 9.
        val mask =
            listOf(1f, 0.994f, 0.977f, 0.933f, 0.841f, 0.691f, 0.5f).let { half ->
                half + half.dropLast(1).reversed().map { 1 - it }
            }
    }
}
