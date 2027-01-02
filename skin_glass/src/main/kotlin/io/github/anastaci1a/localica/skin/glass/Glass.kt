package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Indication
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.minDimension
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Stacked
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.scale
import kotlin.math.pow

// The source of every value here is in docs/skin_glass.md, and of a lens in docs/glass_controls.md.

private val plain = PlainSkin.materials.floating
internal val solid =
    Shade(
        Color(red = 0.9506f, green = 0.9506f, blue = 0.9506f),
        Color(red = 0.0776f, green = 0.0776f, blue = 0.0776f),
    )
// What a button has on a solid sheet that is low.
private val flatSolid =
    Shade(Color(red = 215, green = 215, blue = 215), Color(red = 15, green = 15, blue = 15))

/**
 * Glass of any size and any shape with equal corners at an end. Its [glaze] is that of a look,
 * until it lies on other glass. It is solid where that is asked for or the phone is too old. Under
 * a finger it does what [answer] says for its size in dp, or nothing, and what lies on it is
 * [pressed]. It starts larger and shrinks when its [goal] is first 1. A menu comes [from] the box
 * of its button, is [less] of its size smaller under its submenu, and [takes] a finger or, while it
 * closes, none. A fill is its tint, and [ground] its color where it is solid. Its edge has the soft
 * corners of iOS, while its shape cuts what lies on it round: Android cuts to a path only with a
 * mask, anew in every frame. A menu may be [flying], and a button [forming]. A sheet [turns] solid.
 * A submenu is [stacked], and its shadow is there on a way of its own, which is what it [casts].
 */
internal open class Glass(
    val glaze: Glaze,
    private val answer: ((Size) -> Answer)?,
    private val pressed: Pressed = glassRow,
    private val goal: () -> Float = { 1f },
    private val from: (() -> Rect?)? = null,
    private val less: () -> Float = { 0f },
    private val takes: () -> Boolean = { true },
    private val ground: Shade = solid,
    val flying: Ref<Flying>? = null,
    private val forming: Ref<Forming>? = null,
    val turns: Turns? = null,
    val stacked: Stacked? = null,
    val casts: () -> Float = { 1f },
) : Material {
    /** What draws so much of the color that a sheet turns into, in its [outline]. */
    fun solid(now: Frame, outline: Outline, tone: Tone): DrawScope.(Float) -> Unit = { share ->
        if (turns != null && share > 0f)
            placed(now.box.topLeft, now.grows) {
                drawOutline(outline, turns.color.at(tone), alpha = share)
            }
    }

    /** How far it is there, from 0 to 1 and a little beyond. */
    val formed
        get() =
            forming?.value?.by ?: stacked?.formed?.coerceAtLeast(0f) ?: flying?.value?.formed ?: 1f

    /** How far its shadow has formed, which for a submenu is there in full. */
    val shades
        get() = if (stacked == null) formed else 1f

    val flies by derivedStateOf { flying?.value?.moment != null }

    /** How far each edge is from rest at this [size], because it still comes. */
    fun outside(size: Size) = forming?.value?.outside(size) ?: Rect.Zero

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (!appearance.glassy) opaque(shape, fill, appearance.tone)
        else {
            val press = Ref<Press>()
            // Inside the clip, so that it takes no finger beside the glass.
            glass(this@Glass, shape, fill, appearance, press)
                .then(
                    if (forming == null) Modifier else Modifier.fades { formed.takeIf { it < 1f } }
                )
                .cut(shape)
                .then(
                    if (answer == null) Modifier else Finger(press, answer, goal, from, less, takes)
                )
        }

    /**
     * Draws a solid surface in this [shape], in one color with its [fill]. It is flat as glass is,
     * and a grown sheet has neither the shadow nor the edge light. Before Android 13 there is only
     * the shadow.
     */
    private fun Modifier.opaque(shape: Shape, fill: Shade?, tone: Tone): Modifier {
        val backing = Ref<Backing>()
        return then(Marks)
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                if (outline !is Outline.Rounded) return@drawBehind
                val flat = backing.value?.findNearestAncestor()?.clear == true
                val plain = flat || backing.value.turned == 1f
                val rest = outline.roundRect.rim(density, if (plain) 1f else 0f)
                val below = (if (flat) flatSolid else ground).at(tone)
                val color = fill?.at(tone)?.compositeOver(below) ?: below
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    shadow(rest.frame(Rect.Zero, fill, share = 1f), tone.dark, casts(), own = color)
                else {
                    val shade = rest.traits(density).shadow * (1 - tone.dark) * casts()
                    val paint = Paint().also { it.color = color }
                    val wide = radius(wide = 17 * density)
                    val dark = Color.Black.copy(alpha = shade).toArgb()
                    // Android 8 has this for words alone, and draws none here.
                    if (shade > 0f)
                        paint.asFrameworkPaint().setShadowLayer(wide, 0f, LOW * density, dark)
                    drawContext.canvas.drawOutline(outline, paint)
                }
            }
            .cut(shape)
            .then(Backs(backing, turns))
    }

    override fun touch(appearance: Appearance): Indication = Presses(pressed, appearance.tone)
}

/** Glass that can form in its place and dissolve there. A solid one fades. */
internal open class Button(
    glaze: Glaze,
    private val answer: ((Size) -> Answer)?,
    private val pressed: Pressed = glassRow,
) : Glass(glaze, answer, pressed) {
    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier {
        val forms = way.forms.takeIf { appearance.glassy }
        val forming = forms?.let { Ref<Forming>() }
        return with(Glass(glaze, answer, pressed, forming = forming)) {
            if (forming == null) appear(shape, fill, appearance, motion, way)
            else then(Appears(forming, way, forms)).rest(shape, fill, appearance)
        }
    }
}

/**
 * The glass of what floats. A solid one has no light of a finger, so what lies on it answers more
 * strongly.
 */
internal class Floating(glaze: Glaze) : Button(glaze, ::swells, onGlass) {
    override fun touch(appearance: Appearance): Indication =
        if (appearance.glassy) super.touch(appearance) else filledButton.touch(appearance)
}

/** A block of rows on a sheet. It darkens the glass, and has its fill where that is solid. */
internal object Sunken : Material {
    private val shade = Shade(Color.Black.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f))

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (appearance.glassy) clip(shape).then(Sinks(shade, fill ?: shade, appearance.tone))
        else with(plain) { rest(shape, fill, appearance) }

    override fun touch(appearance: Appearance): Indication =
        Presses(if (appearance.glassy) blockRow else row, appearance.tone)
}

/** Fills this with a [shade] on glass, and with a [fill] on a sheet that turned solid. */
private data class Sinks(val shade: Shade, val fill: Shade, val tone: Tone) :
    ModifierNodeElement<SinksNode>() {
    override fun create() = SinksNode(this)

    override fun update(node: SinksNode) {
        node.now = this
    }
}

private class SinksNode(var now: Sinks) : Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        drawRect(now.shade.at(now.tone), alpha = 1 - onSolid)
        drawRect(now.fill.at(now.tone), alpha = onSolid)
        drawContent()
    }
}

/** What a tab lies on. It is no glass and does not dim, because the [Mark] answers the finger. */
internal object Bare : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        clip(shape)

    override fun touch(appearance: Appearance): Indication = Presses(Pressed(), appearance.tone)
}

// The shorter side, in dp, up to which glass shares one blur with all other that lies over the same
// page. On larger glass more pixels would each take more of the page than Android's blur does.
private const val SMALL = 80f

// How far beyond itself glass shows the page: by the outer bend, as a share of the shorter side,
// and by the blur, in its radii.
private const val BENDS = 0.2f
private const val BLURS = 4f

// The rows of the layer below glass that forms or is not opaque: the page, the words, the page
// without a blur.
private const val ROWS = 3

// How far a Gaussian reaches, in its widths.
private const val SPREADS = 3

// The radius of the light around a finger, as a share of the shorter side and at most in dp.
private const val SPREAD = 0.75f
private const val WIDEST = 80f

/**
 * Draws the glass [of] a material in [shape], which may be another one in every frame: its shadow,
 * and over it the [Pane].
 *
 * The glass and what lies on it are drawn as large as the [press] has made them. Only while that
 * has lights, both go into one more layer, which a second program lights. Its marks lie above them.
 * What lies on glass that is flying goes under the glass program, which cuts it to the outline. So
 * only glass that never flies is the [Backing] of what lies on it, and that is as flat as it is
 * still glass. The color of a sheet that turns solid lies below its glass, and as the ground of
 * what lies on it also over that.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(
    of: Glass,
    shape: Shape,
    fill: Shade?,
    appearance: Appearance,
    press: Ref<Press>,
): Modifier {
    var place by mutableStateOf(Offset.Zero to 1f)
    val backing = Ref<Backing>()
    val part = Ref<Part>()
    return onGloballyPositioned {
            place = it.positionInRoot() to it.scale
            of.flying?.value?.fills(press, place.first)
        }
        .drawWithCache {
            val pane = Pane(of.glaze, this::obtainGraphicsLayer, of.flies) { appearance }
            val lit = obtainGraphicsLayer()
            val twice = Twice(this, this::obtainGraphicsLayer)
            onDrawWithContent {
                val flight = of.flying?.value
                if (flight?.source?.taken == false) return@onDrawWithContent
                val outline = shape.createOutline(size, layoutDirection, this)
                // Without a size it has no corners.
                if (outline !is Outline.Rounded) return@onDrawWithContent drawContent()
                val rest = outline.roundRect.rim(density, backing.value.flat)
                val finger = press.value
                val moved = (finger?.moved(rest.size) ?: Rect.Zero).moved(of.outside(rest.size))
                val now =
                    flight?.run { flown(rest.size, moved, source.recipe.material !is Glass) }
                        ?: rest.frame(moved, fill, tinted(of.formed))
                pane.formed = of.formed
                pane.place = place
                val seen = pane.run { sees(now) }
                if (seen.isEmpty) return@onDrawWithContent drawContent()
                val words: DrawScope.() -> Unit = {
                    placed(now.menu.topLeft, now.grows) { this@onDrawWithContent.drawContent() }
                }
                val turned = backing.value.turned
                val over = backing.value.over
                pane.below = turned to of.solid(now, outline, appearance.tone)
                val alone = pane.run { covered(over, now, seen, part.value!!, words) }
                val shadows: DrawScope.(Lazy<GraphicsLayer>, Float) -> Unit = { shade, strong ->
                    val melted = pane.melted?.to(shade.value)
                    if (minOf(turned, over) < 1f)
                        shadow(now, appearance.tone.dark, of.casts() * strong, of.shades, melted)
                }
                backing.value?.layer?.record { back(now.menu.topLeft, now.grows, alone) }
                val all: DrawScope.() -> Unit = {
                    alone()
                    if (now.both == null) words()
                }
                val drawn =
                    if (finger?.lights.isNullOrEmpty()) all
                    else lit(lit, now, all) { finger.lit(rest, now, it, appearance.tone, density) }
                twice.run {
                    drawn(flight, place.first, shadows) {
                        drawn()
                        marked(finger, now, pane, drawn)
                    }
                }
            }
        }
        .then(if (of.flying == null) Backs(backing, of.turns) else Modifier)
        .then(Shares(part))
}

/**
 * Draws the marks of a [finger] on the glass [now], which each shows once more, as it is [drawn].
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.marked(
    finger: Press?,
    now: Frame,
    pane: Pane,
    drawn: DrawScope.() -> Unit,
) =
    placed(now.menu.topLeft, now.grows) {
        for (mark in finger?.marks.orEmpty()) mark {
            back(now.menu.topLeft, now.grows) {
                // The lens reaches beyond the glass.
                pane.run { behind(page, place.first, place.second) }
                drawn()
            }
        }
    }

/**
 * Draws a flight with a home once, in the layer of its [Source], and that here once more. Of the
 * shadow, which would else be there twice, each copy has as much as makes it whole again.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Twice(private val scope: Density, layer: () -> GraphicsLayer) {
    private val low = lazy(layer)
    private val high = lazy(layer)
    private val top by lazy {
        layer().apply { compositingStrategy = CompositingStrategy.ModulateAlpha }
    }

    /** Draws [what] is there over its [shadows], and what [flight] lifts. It lies [at] this. */
    fun DrawScope.drawn(
        flight: Flying?,
        at: Offset,
        shadows: DrawScope.(Lazy<GraphicsLayer>, Float) -> Unit,
        what: DrawScope.() -> Unit,
    ) {
        val rest = size
        fun DrawScope.whole(strong: Float) {
            shadows(low, strong)
            what()
            lifted(flight, rest, strong)
        }
        val source = flight?.source
        val home = source?.flight ?: return whole(1f)
        // Its corner is a whole pixel of the window, or its words would blur.
        val cut = source.lies
        val corner = cut.topLeft.toOffset() - at
        // Compose lets a layer that is recorded here ask itself for its density: WordsTest.
        home.record(scope, layoutDirection, cut.size) {
            translate(-corner.x, -corner.y) { whole(1 - source.above) }
        }
        home.topLeft = cut.topLeft
        if (source.above == 0f) return
        top.alpha = source.above
        top.record(scope, layoutDirection, size.toIntSize()) {
            shadows(high, source.above)
            translate(-at.x, -at.y) { drawLayer(home) }
            lifted(flight, rest, source.above, alone = true)
        }
        drawLayer(top)
    }
}

/** Records [all] in a [layer] with an [effect], which hears its corner, and says what draws it. */
private fun DrawScope.lit(
    layer: GraphicsLayer,
    now: Frame,
    all: DrawScope.() -> Unit,
    effect: (Offset) -> RenderEffect,
): DrawScope.() -> Unit {
    // Android goes on beyond a layer with its last pixels. An edge between two pixels takes in the
    // next one, so those lie one further out.
    val cut = now.box.inflate(2f).roundToIntRect()
    val corner = cut.topLeft.toOffset()
    layer.renderEffect = effect(corner).asComposeRenderEffect()
    layer.record(cut.size) { translate(-corner.x, -corner.y) { all() } }
    return { translate(corner.x, corner.y) { drawLayer(layer) } }
}

private fun RoundRect.rim(density: Float, flat: Float): Rim {
    val traits = FlatTraits(minDimension / density, flat)
    val lower = bottomLeftCornerRadius.x
    return Rim(Size(width, height), topLeftCornerRadius.x, lower = lower, mixed = traits)
}

/**
 * The glass alone, over what lies behind it. That goes first into a copy of half the size that is
 * blurred, for small glass as a [Part], and then into a layer of full size, over which the program
 * runs. Both hold only what the glass can show. A lens has the second alone, but for a page that is
 * blurred while it grows.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Pane(
    private val glaze: Glaze,
    layer: () -> GraphicsLayer,
    melts: Boolean = false,
    private val appearance: () -> Appearance,
) {
    /** How far the glass is there, above 0 and up to a little beyond 1. */
    var formed = 1f

    private var fill: Shade? = null

    /** Where it lies in the window, and how large it is drawn there, as a share of its own size. */
    var place = Offset.Zero to 1f

    /** How strong a color is between the page and large glass, and what draws it. */
    var below: Pair<Float, DrawScope.(Float) -> Unit> = 0f to {}

    /** The outline of what was recorded, if two pieces melt in it. */
    var melted: Melted? = null
        private set

    private val melt = if (melts) Melt(layer) else null
    private val copy = layer()
    private val whole = layer()
    private val pair = if (melts) layer() else null

    // What the copy shows of the page, its blur, and how much of a color lies on the page.
    private var copied = emptyList<Any>()

    /** What it reads of the window. */
    lateinit var page: GraphicsLayer
        private set

    /** How wide the blur of [glass] is that has [formed] so far, in pixels of the copy. */
    private fun Density.blur(glass: Rim, formed: Float = 1f) =
        wide(glass.traits(density).blur(glaze) * formed, density) / 2

    /** What glass shows [now] of the window. */
    fun Density.sees(now: Frame): IntRect {
        val (at, scale) = place
        val seen =
            Rect(now.box.topLeft * scale, now.box.size * scale)
                .translate(at)
                .inflate((BENDS * now.box.minDimension + BLURS * radius(blur(now.glass))) * scale)
                .roundToIntRect()
        page = appearance().page(seen)
        return seen.within(page.run { IntRect(topLeft, (size.toSize() * scaleX).roundToIntSize()) })
    }

    /**
     * Records it, and gives what draws it, also into another layer. In a flight the [words] and
     * those of the button lie right below what the glass shows. While it forms or is not opaque
     * yet, the page without a blur lies below that.
     */
    fun DrawScope.recorded(
        now: Frame,
        seen: IntRect,
        part: Part,
        words: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val (at, scale) = place
        melted = melt?.run { melted(now.glass) }
        fill = now.fill?.times(now.share)
        val forms = formed < 1f
        val blur = blur(now.glass, formed) * scale
        val blurred =
            if (now.both == null && now.glass.size.minDimension <= SMALL * density)
                part.run { blurred(page, seen, blur) }
            else {
                part.leave()
                blurred(seen, radius(blur))
            }
        val rows = if (now.opacity < 1f || forms) ROWS else if (now.both == null) 1 else 2
        Programs.glass.setFloatUniform("clear", 0f, 0f, 0f, if (now.both == null) 0f else 1f)
        // Of whole pixels, for the program would read half of one at its end as darker.
        val lies =
            Rect(
                (seen.topLeft.toOffset() - at) / scale,
                (seen.size.toSize() / scale).toIntSize().toSize(),
            )
        val both = flown(now, words)
        fun DrawScope.row(at: Int, what: DrawScope.() -> Unit) =
            translate(0f, at * lies.height) {
                clipRect(0f, 0f, lies.width, lies.height, block = what)
            }
        return shown(now.glass, now.box, lies, rows, now.opacity) {
            clipRect(right = lies.width, bottom = lies.height) {
                scale(2f / scale, Offset.Zero, blurred)
            }
            row(1) { translate(-lies.left, -lies.top, both) }
            if (rows == ROWS) row(2) { behind(page, seen.topLeft.toOffset(), scale) }
        }
    }

    /**
     * What is [recorded], with the color [below] also [over] it. Glass that it hides is not made.
     */
    fun DrawScope.covered(
        over: Float,
        now: Frame,
        seen: IntRect,
        part: Part,
        words: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val glass = if (over < 1f) recorded(now, seen, part, words) else null
        val (_, color) = below
        return {
            glass?.invoke(this)
            color(over)
        }
    }

    /** Records the [words] of a flight and those of its button, and gives what draws them. */
    private fun DrawScope.flown(now: Frame, words: DrawScope.() -> Unit): DrawScope.() -> Unit {
        if (pair == null || now.both == null) return {}
        val seen = now.box.inflate(SPREADS * now.blur).roundToIntRect()
        pair.renderEffect = soft(now.blur)
        pair.topLeft = seen.topLeft
        pair.record(seen.size) {
            translate(-seen.left.toFloat(), -seen.top.toFloat()) { now.both.invoke(this, words) }
        }
        return { drawLayer(pair) }
    }

    /** What draws the [seen] part of the page for glass that shares no copy. */
    private fun DrawScope.blurred(seen: IntRect, blur: Float): DrawScope.() -> Unit {
        val (share, color) = below
        val shows = listOf(page, seen, blur, share)
        if (copied != shows) {
            copied = shows
            copy.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
            copy.record(IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)) {
                scale(scale = 0.5f, Offset.Zero) {
                    val from = seen.topLeft.toOffset()
                    behind(page, from)
                    val (at, scale) = place
                    placed(at - from, Offset(scale, scale)) { color(share) }
                }
            }
        }
        return { drawLayer(copy) }
    }

    /**
     * Draws a lens of [clear] glass and its shadow at its [lift] over [content], which is told what
     * it fills. The words of the lens lie right below that, and its [pill] over it. A page that is
     * blurred bends in the copy, before its blur, and else in the glass program.
     */
    fun DrawScope.lens(
        glass: Rim,
        box: Rect,
        clear: Clear,
        lift: Float,
        pill: DrawScope.() -> Unit = {},
        content: DrawScope.(seen: Rect) -> Unit,
    ) {
        if (lift <= 0f) return
        val seen = box.whole()
        val shade = clear.shadow
        shadow(glass, box, shade, shade.alpha * lift, low = 7 * lift, wide = 8 * lift)
        val blur = clear.blur(lift) * density
        val page = clear.page(lift)
        Programs.glass.setFloatUniform("page", if (blur > 0f) 0f else page)
        if (blur > 0f) {
            Programs.page.setFloatUniform("page", page)
            val bent = effect(Programs.page, glass, box, seen)
            val (x, y) = glass.size.grows(box) * blur
            copy.renderEffect = BlurEffect(bent, radius(x), radius(y), TileMode.Decal)
            copy.record(seen.size.roundToIntSize()) { content(seen) }
        }
        Programs.glass.setFloatUniform("clear", clear.at(lift))
        shown(glass, box, seen, rows = if (clear.words > 0) 2 else 1) {
            content(seen)
            if (blur > 0f) drawLayer(copy)
            translate(-seen.left, -seen.top, pill)
        }()
    }

    /** The [program] over a layer that holds [seen], in which the [glass] lies in its [box]. */
    private fun DrawScope.effect(program: RuntimeShader, glass: Rim, box: Rect, seen: Rect) =
        program.run {
            outline(glass, box.center - seen.topLeft, density, glass.grows(box))
            setFloatUniform("seen", seen.width, seen.height)
            RenderEffect.createRuntimeShaderEffect(this, "blurred").asComposeRenderEffect()
        }

    /**
     * The glass of a [program] over [content], which fills the first of its [rows] of the size of
     * [seen]. Below them lies the picture of a melt.
     */
    private fun DrawScope.shown(
        glass: Rim,
        box: Rect,
        seen: Rect,
        rows: Int = 1,
        opacity: Float = 1f,
        content: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val tone = appearance().tone
        Programs.glass.colors(fill, tone)
        Programs.glass.setFloatUniform("formed", formed)
        Programs.glass.setFloatUniform("opacity", opacity)
        val traits = glass.traits(density)
        Programs.lights(Programs.glass, traits, tone.dark, formed)
        val (own, laid) =
            listOf(glaze, flatGlaze).map {
                it.face(tone.dark).face(formed * traits.face, tone.dark)
            }
        // So mixed each pixel has the color that it would have if the one faded in over the other.
        Programs.glass.setFloatUniform(
            "face",
            FloatArray(own.size) { lerp(own[it], laid[it], traits.flat) },
        )
        Programs.glass.setFloatUniform("inner", traits.inner.x, traits.inner.y)
        Programs.glass.setFloatUniform("outer", traits.outer.x, traits.outer.y)
        Programs.glass.setFloatUniform("least", traits.least)
        // As strong as the glass's own bend is now, and no higher than its middle is deep.
        val (high, far) = glass.lens
        val shorter = box.minDimension / density / 2
        Programs.glass.setFloatUniform("over", minOf(high, shorter), far * -traits.inner.y / LENS)
        Programs.glass.setFloatUniform("whole", box.width, box.height)
        Programs.glass.setFloatUniform("beside", glass.away.x / density, glass.away.y / density)
        val low = seen.height * rows
        Programs.glass.reads(melted, low)
        whole.renderEffect = effect(Programs.glass, glass, box, seen)
        val (wide, tall) = melted?.count ?: Offset.Zero
        // As large as the picture of it. Where a layer is smaller and asked beyond, Android takes
        // 0.25 seconds to translate the program once more. No test off a phone can show that.
        whole.record(IntSize(filled(maxOf(seen.width, wide)), filled(low + tall))) {
            clipRect(right = seen.width, bottom = low, block = content)
            melted?.let { translate(top = low) { drawLayer(it.picture) } }
        }
        return {
            // Android runs the program only as far as the clip.
            clipRect(box.left, box.top, box.right, box.bottom) {
                translate(seen.left, seen.top) { drawLayer(whole) }
            }
        }
    }
}

/**
 * The numbers of a lens of clear glass. It bends what lies behind it so [high] and so [far], and
 * its [words], if it has any, so high. These are shares of its shorter side. Before that all below
 * it bends outward, by [page] in dp at a lift, and gets a [blur]. Its [shadow] lies around it.
 */
internal data class Clear(
    val high: Float,
    val far: Float,
    val words: Float = 0f,
    val page: (lift: Float) -> Float = { 0f },
    val blur: (lift: Float) -> Float = { 0f },
    val shadow: Color = Color.Black.copy(alpha = 0.1f),
) {
    /** What the glass program is told of it at this [lift]. */
    fun at(lift: Float) = floatArrayOf(high * lift, far * lift, lift, words)
}

internal val overPage = Clear(high = 0.18f, far = -0.5f)
internal val overBar = Clear(high = 0.1f, far = -0.25f, words = 0.16f, page = { 9 * it })

// How far down the shadow of glass lies.
private const val LOW = 8f

// How far a corner reaches into the box of its glass, in its radii: 1 - sqrt(0.5), and some room.
private const val CUTS = 0.32f

// How far a melt moves an edge at most, in melts: 1.253, and some room.
private const val MOVES = 1.5f

/**
 * The shadow of regular glass [now] that has [formed] so far and [casts] so much of it, if it has
 * any in a tone so [dark]. There is none below the glass. A solid surface is drawn with it, in its
 * [own] color.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.shadow(
    now: Frame,
    dark: Float,
    casts: Float,
    formed: Float = 1f,
    melted: Pair<Melted, GraphicsLayer>? = null,
    own: Color = Color.Transparent,
) {
    val share = minOf(formed, 1f)
    val traits = now.glass.traits(density)
    val shade = traits.shadow * (1 - dark) * casts * share * share * now.opacity
    if (shade + own.alpha == 0f) return
    Programs.lights(Programs.shadow, traits, dark, formed)
    val (x, y) = now.glass.grows(now.box)
    val corner = maxOf(now.glass.corner, now.glass.lower)
    // The edge light takes 1 dp more.
    val edge = (CUTS * corner + MOVES * now.glass.melt) * maxOf(x, y) + 1 + own.alpha * density
    val hole = now.menu.deflate(minOf(edge, now.menu.minDimension / 2))
    // Android cuts to whole pixels, these and those around them alike, so no page shows between.
    if (own.alpha > 0f) clipRect(hole.left, hole.top, hole.right, hole.bottom) { drawRect(own) }
    shadow(now.glass, now.box, Color.Black, shade, LOW, wide = 24 * formed, hole, melted, own)
}

/**
 * The shadow alone, so [low] and up to twice so [wide] around, but for a [hole]. What casts it lies
 * over it, or has a color of its [own] here. That of [melted] glass has a layer.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun DrawScope.shadow(
    glass: Rim,
    box: Rect,
    color: Color,
    alpha: Float,
    low: Float = LOW,
    wide: Float,
    hole: Rect = Rect(box.center, radius = 0f),
    melted: Pair<Melted, GraphicsLayer>? = null,
    own: Color = Color.Transparent,
) {
    val grows = glass.grows(box)
    Programs.shadow.setFloatUniform("color", color.red, color.green, color.blue, alpha)
    Programs.shadow.setFloatUniform("own", own.red, own.green, own.blue, own.alpha)
    Programs.shadow.setFloatUniform("low", low)
    Programs.shadow.setFloatUniform("wide", wide)
    val around =
        if (alpha == 0f) box.inflate(1f)
        else
            box.translate(0f, low * density * grows.y)
                .inflate(2 * wide * density * maxOf(grows.x, grows.y))
    val shadow = around.roundToIntRect().toRect()
    val beside = shadow.copy(top = hole.top, bottom = hole.bottom)
    val from = if (melted == null) Offset.Zero else shadow.topLeft
    Programs.shadow.outline(glass, box.center - from, density, grows)
    Programs.shadow.reads(melted?.first, down = 0f)
    val drawn: DrawScope.() -> Unit
    if (melted == null) {
        val paint = Paint().also { it.shader = Programs.shadow }
        // With Android's own scatter beside ours a color that is a level would not stay as it is.
        paint.asFrameworkPaint().isDither = false
        drawn = { drawContext.canvas.drawRect(shadow, paint) }
    } else {
        // A brush cannot read a layer.
        val (melt, shade) = melted
        shade.renderEffect =
            RenderEffect.createRuntimeShaderEffect(Programs.shadow, "blurred")
                .asComposeRenderEffect()
        shade.record(IntSize(filled(shadow.width), filled(shadow.height))) {
            drawLayer(melt.picture)
        }
        drawn = { translate(from.x, from.y) { drawLayer(shade) } }
    }
    // Android would run the program below a cut out hole too.
    listOf(
            shadow.copy(bottom = hole.top),
            shadow.copy(top = hole.bottom),
            beside.copy(right = hole.left),
            beside.copy(left = hole.right),
        )
        .forEach {
            clipRect(it.left, it.top, it.right, it.bottom, block = drawn)
        }
}

/** The [page] below the surfaces of the window, seen [from] a place that is drawn in [scale]. */
internal fun DrawScope.behind(page: GraphicsLayer, from: Offset, scale: Float = 1f) =
    scale(1 / scale, Offset.Zero) {
        translate(-from.x, -from.y) { drawLayer(page) }
    }

/**
 * The lights of this finger and of those before it, over glass that is so at [rest] and lies [now]
 * in a layer from this [corner]. The one over the whole glass is there once, below the others.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Press.lit(rest: Rim, now: Frame, corner: Offset, tone: Tone, density: Float) =
    lights
        .mapIndexed { index, light ->
            Programs.light.run {
                val at = now.menu.topLeft + light.at * now.grows - corner
                outline(rest, at, density, now.grows)
                colors(now.fill, tone)
                setFloatUniform("share", now.share)
                setFloatUniform("dark", tone.dark)
                setFloatUniform("level", tone.level)
                val radius = minOf(SPREAD * rest.size.minDimension / density, WIDEST)
                setFloatUniform("radius", radius * light.scale.value)
                setFloatUniform("broad", if (index == 0) broad.value else 0f)
                setFloatUniform("local", light.strength.value)
                setFloatUniform("most", maxOf(broad.value, light.strength.value))
                RenderEffect.createRuntimeShaderEffect(this, "below")
            }
        }
        .reduce { below, above -> RenderEffect.createChainEffect(above, below) }

/** Every surface sets the values of its own before it draws, and Android then copies them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Programs {
    val glass = program(EDGE + BEHIND + OUTLINE + SHINE + GLASS)
    val page = program(EDGE + BEHIND + PAGE)
    val shadow = program(EDGE + INPUT + OUTLINE + SHINE + SHADOW)
    val light = program(EDGE + LIGHT)

    /** Tells a [program] the edge light of glass with these [traits] that has [formed] so far. */
    fun lights(program: RuntimeShader, traits: Traits, dark: Float, formed: Float) {
        program.setFloatUniform("dark", dark)
        program.setFloatUniform("strong", minOf(formed, 1f) * traits.edge)
        program.setFloatUniform("spread", traits.spread)
    }
}

/**
 * Tells a program where the [glass] is, the middle of whose box it finds at the pixel [middle], and
 * how much a finger [grows] it across and down.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun RuntimeShader.outline(
    glass: Rim,
    middle: Offset,
    density: Float,
    grows: Offset,
) {
    setFloatUniform("dp", density * grows.x, density * grows.y)
    setFloatUniform("middle", middle.x + glass.away.x, middle.y + glass.away.y)
    val (width, height) = glass.size
    setFloatUniform("size", width / density, height / density)
    setFloatUniform("upper", glass.bends(glass.corner, density))
    setFloatUniform("lower", glass.bends(glass.lower, density))
    val other = glass.other
    if (other == null) return setFloatUniform("other", 0f, 0f, 0f, 0f)
    val (x, y) = (other.away - glass.away) / density
    val (wide, tall) = other.size
    setFloatUniform("other", x, y, wide / density, tall / density)
    setFloatUniform("bends", other.bends(other.corner, density))
}

/** Tells a program the tint of the glass, which is its [fill], in its [tone]. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.colors(fill: Shade?, tone: Tone) {
    val tint = fill?.at(tone) ?: Color.Transparent
    setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
}

/** The level of the light around a finger, on glass without a tint. */
private val Tone.level: Float
    get() {
        val bright = (this as? Ground)?.bright ?: return lerp(start = 0.45f, stop = 0.85f, dark)
        return lerp(start = 0.9f, stop = 0.25f, bright.pow(x = 1.25f))
    }

/** What every program begins with. Lengths are in dp, from the middle of the glass. */
internal const val EDGE =
    """
    uniform float2 dp;
    uniform float2 middle;
    uniform float2 size;
    // The corners at the top: their radius, how far along a side they begin, and how much of a circle
    // they are along the width and the height. And those at the bottom.
    uniform float4 upper;
    uniform float4 lower;
    uniform float4 other; // the middle of the second piece and its size, which is 0 without one
    uniform float4 bends; // the corners of that

    float luma(float3 color) {
        return dot(color, float3(0.2126, 0.7152, 0.0722));
    }

    // The way out over the nearest edge of one piece, and the depth below it.
    float3 edge(float2 at, float2 size, float4 bends) {
        float2 corner = bends.xy;
        float2 circle = bends.zw;
        float2 side = abs(at) - size / 2;
        float2 past = side + mix(corner.y, corner.x, max(circle.x, circle.y));
        // In the middle the way is that over the nearer side.
        float2 way = normalize(max(past, past.x > past.y ? float2(0.0001, 0) : float2(0, 0.0001)));
        float depth = corner.x - length(max(side + corner.x, 0));
        if (min(circle.x, circle.y) < 1) {
            float2 v = max(side / corner.y + 1, 0);
            float far = length(v);
            float t = min(v.x, v.y) / max(max(v.x, v.y), 0.0001);
            float bend = (((3.15600991 - 0.926054 * t) * t - 3.64122009) * t + 1.26803005) * t
                + 0.26853099;
            float soft = corner.y * (1 / (1 - t * t * min(far, 1) * bend) - far);
            float across = clamp(v.x > v.y ? 1.5 - t : t - 0.5, 0, 1);
            depth = mix(soft, depth, mix(circle.x, circle.y, across));
        }
        return float3(way * sign(at), depth - min(max(past.x, past.y), 0));
    }

    float3 edge(float2 at) {
        return edge(at, size, at.y < 0 ? upper : lower);
    }

    // How much is left at a depth of a shape with a soft edge, which is so wide to either side.
    float soft(float depth, float wide) {
        float x = clamp(-depth / wide, -2, 2);
        float q = x * x;
        return 0.5 + x * (-0.560546875 + q *
            (0.168212890625 + q * (-0.034454345703125 + q * 0.0029544830322265625)));
    }
    """

/** The edge light. It reads the color that is ready below it. */
private const val SHINE =
    """
    uniform float dark;
    uniform float strong; // how strong it is, and how far it goes to each side
    uniform float spread;

    // Its color, and how much of that is there. The line loses what it `fades` to its inner side.
    float4 shine(float3 color, float2 way, float depth, float one, float fades) {
        float y = luma(color);
        float3 lit = mix(
            0.9 + 0.1 * y + 1.5 * (color - y), 2.5 * (0.06 + 0.54 * y + 1.2 * (color - y)), dark);
        float line = depth < 1
            ? clamp(depth / one + 0.5, 0, 1) * clamp((1 - depth) / one + 0.5, 0, 1)
                * (1 - fades * clamp(depth, 0, 1))
            : 0;
        // Two lights across from each other, each wider on larger glass.
        float wide = cos(spread);
        float along = dot(way, float2(0.7071));
        return float4(lit, line * (max(along - wide, 0) + max(-along - wide, 0)) / (1 - wide));
    }
    """

private const val SHADOW =
    """
    uniform float4 color;
    uniform float4 own; // the color of a solid surface, or none below glass
    uniform float low;
    uniform float wide;

    half4 drawn(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        float shadow = soft(outline(at - float2(0, low), -1).z, wide);
        float4 shade = float4(color.rgb, 1) * color.a * shadow;
        if (own.a == 0) return half4(shade);
        float3 near = edge(at);
        float one = dot(abs(near.xy), 1 / dp);
        float4 light = shine(own.rgb, near.xy, near.z, one, 0.7);
        float3 lit = mix(own.rgb, clamp(light.rgb, 0, 1), light.a * strong);
        return half4(mix(shade, float4(lit, 1), clamp(near.z / one + 0.5, 0, 1)));
    }
    """

/** What lies behind the glass, and how it bends. */
private const val BEHIND =
    """
    uniform shader blurred;
    uniform float2 seen;
    uniform float page; // how far the page below clear glass bends outward

    // Beyond the window there is nothing, so its last pixel goes on.
    float3 behind(float2 pixel) {
        return blurred.eval(clamp(pixel, float2(0.5), seen - 0.5)).rgb;
    }

    float bend(float depth, float high, float far) {
        float t = clamp(depth / max(high, 0.0001), 0, 1);
        return far * (1 - sqrt(t * (2 - t)));
    }

    float3 below(float2 pixel) {
        if (page == 0) return behind(pixel);
        float3 near = edge((pixel - middle) / dp);
        return behind(pixel + bend(near.z, 36, page) * near.xy * dp);
    }
    """

/** The page as it bends below clear glass, cut to its outline. */
private const val PAGE =
    """
    half4 drawn(float2 pixel) {
        float inside = clamp(edge((pixel - middle) / dp).z * dp.y + 0.5, 0, 1);
        return half4(half3(below(pixel)), 1) * inside;
    }
    """

/**
 * The glass. In this order: the two bends, the face with its fill, the tint, and the edge light,
 * which reads the color that is ready here. Clear glass has one bend, below which the page may bend
 * first, and its two lights differ. It splits the colors at its edge. It has its words and a shadow
 * over the light. All of this grows with its lift. Glass that forms can have its bends a little
 * beyond their ends, and no opacity. In a flight a lens lies over all that the glass shows: the
 * page and the words, but not the line of light. What is not opaque mixes with the sharp page here,
 * before the scatter. A layer that fades would round once more after that, and show bands.
 */
private const val GLASS =
    """
    uniform float2 inner; // how high each bend is, and how far it goes
    uniform float2 outer;
    uniform float least; // the shorter side of clear glass
    uniform float2 over; // how high the lens of a flight is, and how far it bends
    uniform float2 whole; // the size of both pieces together
    uniform float2 beside; // how far this one lies from their middle
    uniform float4 clear; // how high and how far by now, the lift, and how high the words
    uniform float4 tint;
    uniform float formed;
    uniform float opacity;
    uniform float3 face;

    // The page without a blur.
    float3 sharp(float2 pixel) {
        return blurred.eval(clamp(pixel, float2(0.5), seen - 0.5) + float2(0, 2 * seen.y)).rgb;
    }

    // The page through glass that forms: that without a blur goes.
    float3 through(float2 pixel) {
        if (formed >= 1) return behind(pixel);
        return mix(sharp(pixel), behind(pixel), formed);
    }

    // The tones of the tint: the brighter the glass is without it, the brighter they are.
    float3 tinted(float3 color) {
        float y = luma(color);
        float most = max(max(tint.r, tint.g), tint.b);
        float least = min(min(tint.r, tint.g), tint.b);
        float middle = (most + least) / 2;
        if (most == least) return color - y + mix(0.95 * middle, 0.1 + 0.9 * middle, y);
        // The tint at another lightness and saturation of HSL.
        float light = mix(0.6, 1.1, dark) * middle;
        float strong = mix(1.2, 0.95, dark) * (1 - abs(2 * light - 1)) / (1 - abs(2 * middle - 1));
        float3 other = light + strong * (tint.rgb - middle);
        return mix(
            mix(other, tint.rgb, (y - 0.15) / 0.85), mix(tint.rgb, other, (y - 0.15) / 0.6), dark);
    }

    // The page bends by its depth where the glass takes it from. The colors split last. So each of
    // their samples bends at its own place, and not outside.
    float3 lens(float2 pixel) {
        float3 near = edge((pixel - middle) / dp);
        float2 from = pixel + bend(near.z, clear.x * least, clear.y * least) * near.xy * dp;
        float3 color;
        if (clear.w > 0) color = below(from);
        else {
            float2 ring = max(1 - edge((from - middle) / dp).z / 10, 0) * clear.z * dp;
            float2 a = ring * float2(1, 0.333333);
            float2 b = ring * float2(-0.333333, 1);
            color = 0.25 * (below(from + a) + below(from - a) + below(from + b) + below(from - b));
            color = (color + 0.1 * clear.z * (1 - luma(color))) * (1 - 0.03 * clear.z);
        }
        return mix(behind(pixel), color, clamp(near.z * dp.y + 0.5, 0, 1));
    }

    half4 drawn(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        float4 near = outline(at, max(20, over.x));
        float2 way = near.xy;
        float depth = near.z;
        // A pixel. In the middle there is no way out.
        float one = max(near.w * dot(abs(way), 1 / dp), 0.0001);
        float inside = clamp(depth / one + 0.5, 0, 1);
        if (inside == 0) return half4(0);

        float2 outward = way * dp;
        float2 from = pixel;
        float4 there = near;
        if (over.x > max(depth, 0)) {
            float2 round = (at + beside) * float2(1, whole.x / whole.y);
            round /= max(length(round), 0.0001);
            from += bend(depth, over.x, over.y) * mix(way, round, 0.5) * dp;
            there = outline((from - middle) / dp, 20);
        }
        float3 color;
        if (clear.x > 0) {
            color = lens(pixel);
            float split = clear.z * (1 - depth / (0.2 * least));
            if (split > 0) {
                // Mostly along the edge, and longer along the longer side.
                float2 wide = size + 2 * least / 19;
                float2 turned = float2(
                    dot(way, float2(-0.258819, 0.965926)), dot(way, float2(0.965926, 0.258819)));
                float2 shift = mix(-5, least / 19, clear.z) * turned * wide / wide.yx * dp;
                float3 apart = float3(0);
                for (int i = -3; i <= 3; i++) {
                    float s = float(i) / 3;
                    apart += lens(pixel + s * shift)
                        * float3(max(s, 0) / 2, (1 - abs(s)) / 3, max(-s, 0) / 2);
                }
                color = mix(color, apart, split);
            }
        } else {
            float2 deeper = inner * formed;
            float2 beyond = outer * formed;
            color = mix(
                through(from + bend(there.z, deeper.x, deeper.y) * there.xy * dp),
                through(from + bend(there.z, beyond.x, beyond.y) * there.xy * dp),
                0.3 * min(formed, 1) * clamp((1 - there.z) / one, 0, 1));
            color = face.x * color + face.y - face.z * luma(color);
        }
        color = clamp(color, 0, 1);
        if (tint.a > 0) color = mix(color, clamp(tinted(color), 0, 1), tint.a);

        float4 light = shine(color, way, depth, one, mix(0.7, 1, clear.z));
        if (clear.x > 0) {
            float y = luma(color);
            if (dot(way, float2(1)) < 0) light.rgb = 0.2 + 0.3 * y + 1.2 * (color - y);
            else {
                light.rgb = mix(float3(1), 0.75 + 0.5 * y + 1.5 * (color - y), dark);
                light.a /= 1 + (1 - light.a) * (1 / mix(0.5, 0.25, clear.z) - 2);
            }
            light.a *= clear.z;
        }
        color = mix(color, clamp(light.rgb, 0, 1), light.a * strong);
        if (clear.w > 0) {
            float2 bent = from + bend(depth, clear.w * least, clear.y * least) * outward;
            float4 words = blurred.eval(bent + float2(0, seen.y));
            color = words.rgb + (1 - words.a) * color;
        }
        if (clear.z > 0) {
            float shadow = soft(-edge(at - float2(0, 7 * clear.z)).z, 4.242641 * clear.z);
            color *= 1 - 0.12 * clear.z * shadow;
        }
        if (opacity < 1) color = mix(sharp(pixel), color, opacity);
        return half4(half3(color * inside), inside);
    }
    """

/**
 * The two lights of a finger, over the glass and all that lies on it: the one over the whole of it,
 * and then the one around the finger. They paint nothing; each changes the colors it finds. In
 * light the second goes at most the share `most` of the way to white, so that the gray of a menu
 * stays darker than its glass.
 */
private const val LIGHT =
    """
    uniform shader below;
    uniform float4 tint;
    uniform float share; // how much of the tint is there
    uniform float dark;
    uniform float level;
    uniform float radius;
    uniform float broad;
    uniform float local;
    uniform float most;

    half4 drawn(float2 pixel) {
        float4 found = below.eval(pixel);
        if (found.a == 0) return half4(0);
        float3 color = found.rgb / found.a;
        color = mix(color, 0.05 + mix(float3(luma(color)), color, 1.2), broad);
        float2 far = (pixel - middle) / dp / radius;
        float near = 0.393 * exp(-0.39 * dot(far, far));
        float q = tint.a > 0
            ? mix(level, mix(0.7, 0.25, pow(luma(tint.rgb) * tint.a, 1.25)), share)
            : level;
        color = min(
            mix(color, mix(float3(luma(color)), color, 1.5) / (1 - q), local * near),
            mix(color, float3(1), mix(most, 1, dark)));
        return half4(half3(clamp(color, 0, 1) * found.a), found.a);
    }
    """
