package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.os.Build
import android.view.ViewTreeObserver
import android.view.animation.AnimationUtils
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

// The source of every value here is in docs/glass_buttons.md.

private const val VEIL = 0.85f

// The largest radius of the blur below the veil or the shade.
private val blurs = 1.dp

// The shade in a light app, and in a dark one below light glass and below dark glass.
private const val SHADE = 0.25f
private const val BELOW_LIGHT = 0.3f
private const val BELOW_DARK = 0.6f

// How much of a new brightness counts while the page moves.
private const val NEW = 0.7f

// The speed below which the veil comes back, in dp in a millisecond.
private const val SLOW = 0.15f

// The speed from which the blur gets less, the one from which there is none, and the steps between.
private const val LESS = 0.3f
private const val NONE = 0.6f
private const val STEPS = 16

// How far the line lies inside the bar at the top.
private val inside = 10.dp

// How far an edge goes to both sides of its line, and how far what it blurs goes outside. The blur
// ends at 16, but Android draws the end of a gradient a little late.
private val ends = 54.dp
private val soft = 18.dp

// How a bar turns with the page.
private val turns = swing<Float>(response = 0.6f)

/** How much of the largest radius a pixel has where this much of an edge is. */
internal fun blurred(mask: Float) =
    lerp(start = -0.25f, stop = 1f, fraction = mask).coerceAtLeast(0f)

/** How much of the blur is there at this [speed], in dp in a millisecond. */
internal fun remains(speed: Float) =
    floor((NONE - speed) / (NONE - LESS) * STEPS).coerceIn(0f, STEPS.toFloat()) / STEPS

/** How an edge and its blur come and go, by themselves and while a page is [held] by a finger. */
private fun <T> way(held: Boolean) = swing<T>(response = if (held) 0.2f else 0.35f)

/** The speed of a finger, from the [new] way between two touches and the one [before]. */
internal fun smooth(new: Offset, before: Offset) = lerp(before, new, fraction = 0.2f)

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
internal class GlassBars(val appearance: Appearance, last: Bars?) : Bars(appearance.tone) {
    override val header = Ground(appearance.tone)
    override val tabs = Ground(appearance.tone, last?.tabs ?: appearance.tone)
    override val title = header.words

    override fun Modifier.fade(
        page: Recipe?,
        appearance: Appearance,
        top: () -> Dp,
        bottom: () -> Dp,
        scroll: ScrollableState,
        lands: DrawScope.() -> Unit,
    ) =
        then(
            Edges(
                page?.run { (fill ?: systemBackground).at(this@GlassBars.appearance.tone) },
                appearance,
                top,
                bottom,
                scroll,
                lands,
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

/**
 * The page below one bar in an app of the tone [app]. It is the tone of the glass there, which
 * starts as [last].
 */
internal class Ground(private val app: Tone, last: Tone = app) : Tone {
    private var look = Look(veil = true, light = app.dark == 0f)

    // The look once the page has rested, or null before its first measure.
    private var settled: Look? = null
    private val veil = Animatable(1f)
    private val glass = Animatable(last.dark)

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

    /** The page comes into view again. What turned or settled as it went has ended unseen. */
    fun CoroutineScope.returns() {
        look = settled ?: return
        goes { snapTo(it) }
    }

    /**
     * Turns to the look over a [page] of this brightness, or [found] null without an edge. If the
     * page [rests] it counts alone. Only a [slow] page gets the veil back.
     */
    fun CoroutineScope.hears(page: Color, found: Float?, rests: Boolean, slow: Boolean) {
        brightness = found?.let { if (rests) it else lerp(brightness ?: (1 - app.dark), it, NEW) }
        val own = luma(page.red, page.green, page.blue)
        fun next(from: Look, l: Float?, slow: Boolean) =
            from.next(l ?: own, own, app.dark == 1f, slow || found == null)
        look = next(look, brightness, slow || rests)
        settled = next(look, found, slow = true)
        goes { animateTo(it, turns) }
    }

    /** Started at once, so that the first frame of a page that returns has its look. */
    private fun CoroutineScope.goes(
        to: suspend Animatable<Float, AnimationVector1D>.(Float) -> Unit
    ) {
        launch(start = CoroutineStart.UNDISPATCHED) { veil.to(if (look.veil) 1f else 0f) }
        launch(start = CoroutineStart.UNDISPATCHED) { glass.to(if (look.light) 0f else 1f) }
    }
}

/** Lets what draws glass find the [backing] that lies behind it, and whether that [turns] solid. */
internal data class Backs(val backing: Ref<Backing>, val turns: Turns?) :
    ModifierNodeElement<Backing>() {
    override fun create() = Backing(turns).also { backing.value = it }

    override fun update(node: Backing) {
        node.turns = turns
        backing.value = node
    }
}

/** What glass turns into that has [grown] more than half way: one [color]. */
internal class Turns(val color: Shade, private val grown: () -> Float) {
    val clear by derivedStateOf { 2 * grown() <= 1 }

    /** Whether a finger has it between its ends. What goes by itself has its end from the start. */
    val held
        get() = grown().let { 0 < it && it < 1 }
}

private val turn = swing<Float>(response = 0.344f)

/**
 * The glass alone, for the edge of what scrolls on it. Its [layer] is there once an edge has asked,
 * and stays the same when the glass is made anew. It may be one that [turns] solid.
 */
internal class Backing(turns: Turns?) : Modifier.Node(), TraversableNode {
    override val traverseKey = Backing
    var turns by mutableStateOf(turns)

    /** Whether it is glass to what lies on it, which changes before it does. */
    val clear
        get() = turns?.clear ?: true

    val turning = Follows(this, Float.VectorConverter, ::goal) { turn }

    /**
     * How far it has turned for what lies on it: at once under a finger. The two can differ when
     * that lifts, and each goes on from what is seen.
     */
    val above =
        Follows(this, Float.VectorConverter, ::goal) { turn.takeUnless { turns?.held == true } }

    var layer: GraphicsLayer? = null
        private set

    private fun goal() = if (clear) 0f else 1f

    fun asked() = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }

    override fun onDetach() {
        layer?.let(requireGraphicsContext()::releaseGraphicsLayer)
        layer = null
    }

    companion object
}

/** How far glass has turned into its color. What flies is not found, and never turns. */
internal val Backing?.turned
    get() = this?.turning?.value?.coerceIn(0f, 1f) ?: 0f

/** How much of its color lies over the glass, where what lies on it is ahead of it. */
internal val Backing?.over
    get() = this?.run { over(turned, above.value) } ?: 0f

/**
 * How strong a color is over glass that has it [below] so strong, for [all] of it to be seen: both
 * together are 1 - (1 - over) * (1 - below). If more is below there is none. Once that is whole it
 * covers the glass, unless nothing is to be seen.
 */
internal fun over(below: Float, all: Float) =
    (if (below < 1) (all - below) / (1 - below) else ceil(all)).coerceIn(0f, 1f)

/** How much of the sheet that this glass lies on is still glass for it, from 0 to 1. */
internal val Backing?.flat
    get() = this?.findNearestAncestor()?.run { 1 - above.value } ?: 0f

/** How far the sheet that this lies on has turned solid for it, from 0 to 1. */
internal val DelegatableNode.onSolid
    get() = (findNearestAncestor(Backing) as Backing?)?.above?.value ?: 0f

/**
 * The edges under which a [page] goes out of sight at its bars, which are as high as [top] and
 * [bottom] say. One is there while [scroll] has more of the page on that side. The [bars] are told
 * how bright the page is there. What [lands] on it lies below them, and the [appearance] gets it
 * without that too. What scrolls on glass has no color of a page. It gets weaker itself, so that
 * nothing but the glass covers it.
 */
internal data class Edges(
    val page: Color?,
    val appearance: Appearance,
    val top: () -> Dp,
    val bottom: () -> Dp,
    val scroll: ScrollableState,
    val lands: DrawScope.() -> Unit,
    val bars: GlassBars,
) : ModifierNodeElement<EdgesNode>() {
    override fun create() = EdgesNode(this)

    override fun update(node: EdgesNode) {
        node.now = this
        node.ask()
    }
}

internal class EdgesNode(first: Edges) : DelegatingNode(), PointerInputModifierNode {
    var now by mutableStateOf(first)
    private var held = false

    // How much is there of the edge at the top, as x, and of the one at the bottom, as y.
    private val shown = Follows(this, Offset.VectorConverter, ::goal) { way(held) }

    // How fast the page moves, in dp in a millisecond. One that code moves counts as still.
    private var speed by mutableFloatStateOf(0f)

    // How much of the blur the speed leaves.
    private val left = Follows(this, Float.VectorConverter, { remains(speed) }) { way(held) }

    // How fast the finger is, its last way in a millisecond, and when the page last moved.
    private var finger = 0f
    private var last = Offset.Zero
    private var then = 0L

    // The page without its edges, once it is drawn. It is not the drawing cache's, which lets its
    // layers go with each change: a measure that waits for another would then find it black.
    private var page: GraphicsLayer? = null

    // The glass alone, below what scrolls on it.
    private var glass: GraphicsLayer? = null
    private var frames: ViewTreeObserver.OnPreDrawListener? = null

    init {
        delegate(
            CacheDrawModifierNode {
                val layer =
                    page ?: requireGraphicsContext().createGraphicsLayer().also { page = it }
                val bare = obtainGraphicsLayer()
                val whole = obtainGraphicsLayer()
                whole.compositingStrategy = CompositingStrategy.Offscreen
                val head = now.top() - inside
                val foot = now.bottom()
                val above = edge(head, now.bars.header)
                val below = edge(foot, now.bars.tabs)
                val plain = softened(bare)
                val mixed by lazy { softened(layer) }
                // Android runs the program of a layer only as far as the layer is drawn.
                val up = if (now.top() > 0.dp) ceil((head + ends).toPx()) else 0f
                val high = if (foot > 0.dp) ceil((foot + ends).toPx()) else 0f
                val down = (size.height - high).coerceAtLeast(up)
                val faded: DrawScope.() -> Unit = {
                    clipRect(bottom = up) { drawLayer(whole) }
                    clipRect(top = up, bottom = down) { drawLayer(layer) }
                    clipRect(top = down) { drawLayer(whole) }
                }
                // For the glass of the buttons over it.
                if (now.page == null && now.top() > 0.dp)
                    now.appearance.behind.record {
                        glass?.let { drawLayer(it) }
                        faded()
                    }
                onDrawWithContent {
                    val (top, bottom) = shown.value
                    bare.record { this@onDrawWithContent.drawContent() }
                    layer.record {
                        drawLayer(bare)
                        now.lands(this)
                    }
                    val over =
                        if (shown.value != Offset.Zero && left.value > 0) plain?.invoke(this)
                        else null
                    fun DrawScope.edged(page: GraphicsLayer, over: (DrawScope.() -> Unit)?) {
                        drawLayer(page)
                        over?.invoke(this)
                        above(top)
                        rotate(degrees = 180f) { below(bottom) }
                    }
                    if (now.page != null) {
                        now.appearance.behind.record { edged(bare, over) }
                        val on = if (over != null && meets()) mixed?.invoke(this) else over
                        return@onDrawWithContent edged(layer, on)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        whole.renderEffect =
                            if (shown.value == Offset.Zero) null
                            else weaker(shown.value, head, foot)
                        whole.record {
                            drawLayer(layer)
                            over?.invoke(this)
                        }
                    } else whole.record { edged(layer, over) }
                    faded()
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
                        val time = AnimationUtils.currentAnimationTimeMillis()
                        // A finger that leads a whole sheet does not move the list in it.
                        if (source == NestedScrollSource.UserInput)
                            speed = if (consumed.y == 0f) 0f else finger
                        // A flight begins with a step of nothing.
                        else if (consumed.y != 0f)
                            speed =
                                consumed.getDistance() / requireDensity().density / (time - then)
                        then = time
                        return Offset.Zero
                    }
                },
                dispatcher = null,
            )
        )
    }

    override fun onAttach() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        ask()
        for (bar in listOf(now.bars.header, now.bars.tabs)) bar.run { coroutineScope.returns() }
        val view = requireView()
        view.viewTreeObserver.addOnPreDrawListener(Frames(view, ::measure).also { frames = it })
    }

    fun ask() {
        glass =
            (findNearestAncestor(Backing) as Backing?)
                ?.takeIf { now.bars.appearance.glassy }
                ?.asked()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun measure(rests: Boolean) {
        val page = page ?: return
        // At once, while the page is as it was drawn.
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!now.scroll.isScrollInProgress) {
                speed = 0f
                // What moves the page without a touch, as an aid does, has no speed.
                finger = 0f
            }
            val color = now.page ?: return@launch
            val slow = speed < SLOW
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
            bars.header.run { hears(color, header, rests, slow) }
            bars.tabs.run { hears(color, tabs, rests, slow) }
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        held = pointerEvent.changes.any { it.pressed }
        // Compose may tell the last way of a finger only after its lift.
        if (pass != PointerEventPass.Initial || !held) return
        val change = pointerEvent.changes.first()
        // A touch that is new has no time before it.
        val time = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1)
        val new = change.positionChangeIgnoreConsumed() / time.toFloat()
        finger = smooth(new, last).getDistance() / requireDensity().density
        last = new
    }

    override fun onCancelPointerInput() {
        held = false
    }

    override fun onDetach() {
        shown.end()
        left.end()
        speed = 0f
        page?.let(requireGraphicsContext()::releaseGraphicsLayer)
        page = null
        requireView().viewTreeObserver.removeOnPreDrawListener(frames)
    }

    private fun goal(): Offset {
        val scroll = now.scroll
        return Offset(
            if (scroll.canScrollBackward && now.top() > 0.dp) 1f else 0f,
            if (scroll.canScrollForward && now.bottom() > 0.dp) 1f else 0f,
        )
    }

    /**
     * The blur of the [page] at both bars. It is worked out as one picture, the strip at the top
     * with the one at the bottom right below it. What scrolls on glass is blurred together with it,
     * and has no blur on glass that offers none.
     */
    private fun CacheDrawScope.softened(
        page: GraphicsLayer
    ): (DrawScope.() -> DrawScope.() -> Unit)? {
        if (!now.bars.appearance.glassy || now.page == null && glass == null) return null
        val top = now.top() - inside
        // So high that nothing is left of its strip, if there is no bar.
        val bottom = now.bottom().takeIf { it > 0.dp } ?: -soft
        val cut = high(top)
        val all = Size(size.width, cut + high(bottom))
        val down = size.height - all.height
        val radius = scattered(gradient(top)(radii), all.height + (top - bottom).toPx())
        fun DrawScope.strips(of: GraphicsLayer) {
            clipRect(bottom = cut) { drawLayer(of) }
            if (cut < all.height) clipRect(top = cut) { translate(top = -down) { drawLayer(of) } }
        }
        // It holds pixels, so a scroll does not run the program of the glass again.
        val under = glass?.let {
            obtainGraphicsLayer().apply {
                compositingStrategy = CompositingStrategy.Offscreen
                record(size = all.roundToIntSize()) { strips(it) }
            }
        }
        val blur =
            blur(all, blurs, radius) {
                under?.let { drawLayer(it) }
                strips(page)
                val (above, below) = shown.value
                val high = Size(size.width, cut)
                drawRect(Color.Black, size = high, alpha = above, blendMode = BlendMode.DstIn)
                drawRect(Color.Black, Offset(0f, cut), alpha = below, blendMode = BlendMode.DstIn)
            }
        return {
            val over = blur(left.value)
            ({
                clipRect(bottom = cut) { over() }
                if (cut < all.height) translate(top = down) { clipRect(top = cut) { over() } }
            })
        }
    }

    /** Whether something lands in a strip that is blurred. Neither strip reads beyond itself. */
    private fun DrawScope.meets(): Boolean {
        val (at, scale) = now.appearance.behind.run { topLeft.toOffset() to scaleX }
        val (above, below) = shown.value
        fun meets(top: Float, high: Float) =
            now.appearance.meets(
                Rect(Offset(0f, top) * scale + at, Size(size.width, high) * scale).roundToIntRect()
            )
        val foot = high(now.bottom())
        return above > 0 && meets(0f, high(now.top() - inside)) ||
            below > 0 && meets(size.height - foot, foot)
    }

    /** One edge at the top, with its line at [line]. It is told how much of it is there. */
    private fun CacheDrawScope.edge(line: Dp, ground: Ground): DrawScope.(Float) -> Unit {
        val gradient = gradient(line)
        val high = (line + ends).toPx()
        return {
            val page = now.page
            val color = if (page == null) Color.Black.copy(alpha = VEIL) else ground.cover(page)
            val fade = scattered(gradient(masked(color)))
            val blend = if (page == null) BlendMode.DstOut else BlendMode.SrcOver
            drawRect(fade, size = Size(size.width, high), alpha = it, blendMode = blend)
        }
    }

    private companion object {
        // A straight edge under a blur of 18, in steps of 9.
        val mask =
            listOf(1f, 0.994f, 0.977f, 0.933f, 0.841f, 0.691f, 0.5f).let { half ->
                half + half.dropLast(1).reversed().map { 1 - it }
            }

        // In steps of 1, because the radius ends between two of those.
        val radii =
            mask
                .zipWithNext { here, next -> List(9) { lerp(here, next, it / 9f) } }
                .flatten()
                .plus(0f)
                .map { Color.Black.copy(alpha = blurred(it)) }

        // Even, or the copy of half the size would not begin at a whole pixel of it.
        fun Density.high(line: Dp) = 2 * ceil((line + soft).toPx() / 2)

        fun masked(color: Color) = mask.map { color.copy(alpha = color.alpha * it) }

        /** An edge with its line at [line], of the colors that it is told. */
        fun Density.gradient(line: Dp): (List<Color>) -> Shader {
            val from = Offset(0f, (line - ends).toPx())
            val to = Offset(0f, (line + ends).toPx())
            return { LinearGradientShader(from, to, it) }
        }

        /**
         * What takes both edges out of a layer, with their lines so far from its [head] and [foot].
         */
        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        fun DrawScope.weaker(shown: Offset, head: Dp, foot: Dp) =
            Weaker.program.run {
                val (top, bottom) = shown
                val above = Color.Black.copy(alpha = VEIL * top)
                val below = Color.Black.copy(alpha = VEIL * bottom)
                setInputShader("above", gradient(head)(masked(above)))
                setInputShader(
                    "below",
                    gradient(size.height.toDp() - foot)(masked(below).reversed()),
                )
                RenderEffect.createRuntimeShaderEffect(this, "picture").asComposeRenderEffect()
            }
    }
}

/** With [BlendMode.DstOut] only the gradient would be scattered, and nothing of a dark picture. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Weaker {
    val program =
        program(
            """
            uniform shader picture;
            uniform shader above;
            uniform shader below;

            half4 drawn(float2 pixel) {
                return picture.eval(pixel) * (1 - above.eval(pixel).a) * (1 - below.eval(pixel).a);
            }
            """
        )
}
