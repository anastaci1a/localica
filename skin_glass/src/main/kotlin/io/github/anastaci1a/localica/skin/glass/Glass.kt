package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Indication
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.Ref
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.exp
import kotlin.math.pow

// The source of every value here is in docs/skin_glass.md, and of a lens in docs/glass_controls.md.

private val plain = PlainSkin.materials.floating
private val solid =
    Shade(
        Color(red = 0.98f, green = 0.98f, blue = 0.98f),
        Color(red = 0.08f, green = 0.08f, blue = 0.08f),
    )

/**
 * Glass of any size and any shape with equal corners at an end. It is solid where the phone asks
 * for that or is too old. Under a finger it does what [answer] says for its size in dp, or nothing,
 * and what lies on it is [pressed]. It starts larger and shrinks when its [goal] is first 1. A menu
 * comes [from] the box of its button, and is [less] of its size smaller under its submenu. A fill
 * is its tint, and [ground] its color where it is solid. Its edge has the soft corners of iOS,
 * while its shape cuts what lies on it round: Android cuts to a path only with a mask, anew in
 * every frame. A menu may be [flying], and a button [forming].
 */
internal open class Glass(
    private val answer: ((Size) -> Answer)?,
    private val pressed: Pressed = glassRow,
    private val goal: () -> Float = { 1f },
    private val from: (() -> Rect?)? = null,
    private val less: () -> Float = { 0f },
    private val ground: Shade = solid,
    val flying: Ref<Flying>? = null,
    private val forming: Ref<Forming>? = null,
) : Material {
    /** How far it is there, from 0 to 1 and a little beyond. */
    val formed
        get() = forming?.value?.by ?: 1f

    /** How far each edge is from rest at this [size], because it still comes. */
    fun outside(size: Size) = forming?.value?.outside(size) ?: Rect.Zero

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (!appearance.glassy)
            with(plain) {
                val whole = rest(shape, ground, appearance)
                if (fill == null) whole else whole.rest(shape, fill, appearance)
            }
        else {
            val press = Ref<Press>()
            // Inside the clip, so that it takes no finger beside the glass.
            glass(this@Glass, shape, fill, appearance, press)
                .then(if (forming == null) Modifier else Modifier.fades { formed })
                .cut(shape)
                .then(if (answer == null) Modifier else Finger(press, answer, goal, from, less))
        }

    override fun touch(appearance: Appearance): Indication = Presses(pressed, appearance.tone)
}

/** Glass that can form in its place and dissolve there. A solid one fades. */
internal open class Button(
    private val answer: ((Size) -> Answer)?,
    private val pressed: Pressed = glassRow,
) : Glass(answer, pressed) {
    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier {
        val forms = way.forms.takeIf { appearance.glassy }
        val forming = forms?.let { Ref<Forming>() }
        return with(Glass(answer, pressed, forming = forming)) {
            if (forming == null) appear(shape, fill, appearance, motion, way)
            else then(Appears(forming, way, forms)).rest(shape, fill, appearance)
        }
    }
}

/** The glass of what floats. A solid one has no light, so what lies on it answers more strongly. */
internal object Floating : Button(::swells, onGlass) {
    override fun touch(appearance: Appearance): Indication =
        if (appearance.glassy) super.touch(appearance) else filledButton.touch(appearance)
}

/** A block of rows on a sheet. It darkens the glass, and has its fill where that is solid. */
internal object Sunken : Material {
    private val shade = Shade(Color.Black.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f))

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(plain) { rest(shape, if (appearance.glassy) shade else fill, appearance) }

    override fun touch(appearance: Appearance): Indication =
        Presses(if (appearance.glassy) blockRow else row, appearance.tone)
}

/** What a tab lies on. It is no glass and does not dim, because the [Mark] answers the finger. */
internal object Bare : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        clip(shape)

    override fun touch(appearance: Appearance): Indication = Presses(Pressed(), appearance.tone)
}

// The densities between which the blur was fitted, and the radius in the middle.
private const val MIDDLE = 2.625f
private const val MOST = 3f
private const val AT_MIDDLE = 5.755008753607619f

// The shorter sides, in dp, between which the blur and the shadow change.
private const val LEAST = 48f
private const val LARGEST = 160f

// The shorter side, in dp, up to which glass shares one blur with all other that lies over the same
// page. On larger glass more pixels would each take more of the page than Android's blur does.
private const val SMALL = 80f

// How far beyond itself glass shows the page: by the outer bend, as a share of the shorter side,
// and by the blur, in its radii.
private const val BENDS = 0.2f
private const val BLURS = 4f

// The radius of the light around a finger, as a share of the shorter side and at most in dp.
private const val SPREAD = 0.75f
private const val WIDEST = 80f

/** How far glass has grown from the smallest to the largest. */
private fun Rim.grown(density: Float) =
    ((like.minDimension / density - LEAST) / (LARGEST - LEAST)).coerceIn(0f, 1f)

/**
 * Draws the glass [of] a material in [shape], which may be another one in every frame: its shadow,
 * and over it the [Pane].
 *
 * The glass and what lies on it are drawn as large as the [press] has made them. Only while that
 * has lights, both go into one more layer, which a second program lights. Its marks lie above them.
 * What lies on glass that is flying goes under the glass program, which cuts it to the outline. So
 * only glass that never flies is the [Backing] of what lies on it.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(
    of: Glass,
    shape: Shape,
    fill: Shade?,
    appearance: Appearance,
    press: Ref<Press>,
): Modifier {
    var at by mutableStateOf(Offset.Zero)
    val backing = Ref<Backing>()
    val part = Ref<Part>()
    return onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val pane = Pane(this::obtainGraphicsLayer) { appearance }
            val lit = obtainGraphicsLayer()
            onDrawWithContent {
                val flight = of.flying?.value
                if (flight?.source?.taken == false) return@onDrawWithContent
                val outline = shape.createOutline(size, layoutDirection, this)
                // Without a size it has no corners.
                if (outline !is Outline.Rounded) return@onDrawWithContent drawContent()
                val round = outline.roundRect
                val lower = round.bottomLeftCornerRadius.x
                val rest = Rim(outline.bounds.size, round.topLeftCornerRadius.x, lower = lower)
                val finger = press.value
                val moved = (finger?.moved(rest.size) ?: Rect.Zero).moved(of.outside(rest.size))
                val share = minOf(of.formed, 1f)
                val now =
                    flight?.run { flown(rest.size, moved, source.recipe.material !is Glass) }
                        ?: rest.frame(moved, fill?.times(share))
                pane.fill = now.fill
                pane.formed = of.formed
                val seen = pane.run { sees(now, at) }
                if (seen.isEmpty) return@onDrawWithContent drawContent()
                shadow(now, appearance.tone.dark, of.formed)
                val words: DrawScope.() -> Unit = {
                    placed(now.menu.topLeft, now.grows) { this@onDrawWithContent.drawContent() }
                }
                val alone = pane.run { recorded(now, at, seen, part.value!!, words) }
                backing.value?.layer?.record { back(now.menu.topLeft, now.grows, alone) }
                val all: DrawScope.() -> Unit = {
                    alone()
                    if (now.button == null) words()
                }
                var drawn = all
                if (finger != null && finger.lights.isNotEmpty()) {
                    val cut = now.box.inflate(1f).roundToIntRect()
                    val corner = cut.topLeft.toOffset()
                    lit.renderEffect = finger.lit(rest, now, corner, appearance.tone, density)
                    lit.record(cut.size) { translate(-corner.x, -corner.y) { all() } }
                    drawn = { translate(corner.x, corner.y) { drawLayer(lit) } }
                }
                drawn()
                val below: DrawScope.() -> Unit = {
                    back(now.menu.topLeft, now.grows) {
                        // The lens reaches beyond the glass.
                        behind(appearance, at)
                        drawn()
                    }
                }
                placed(now.menu.topLeft, now.grows) {
                    for (mark in finger?.marks.orEmpty()) mark(below)
                }
            }
        }
        .then(if (of.flying == null) Backs(backing) else Modifier)
        .then(Shares(part))
}

/**
 * The glass alone, over what lies behind it. That goes first into a copy of half the size that is
 * blurred, for small glass as a [Part], and then into a layer of full size, over which the program
 * runs. Both hold only what the glass can show. A lens has the second alone, but for a page that is
 * blurred while it grows.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Pane(
    layer: () -> GraphicsLayer,
    var fill: Shade? = null,
    private val appearance: () -> Appearance,
) {
    /** How far the glass is there, above 0 and up to a little beyond 1. */
    var formed = 1f
    private val copy = layer()
    private val whole = layer()

    /**
     * Android's radius for the blur of [glass], in pixels of the copy. The fit is for the smallest
     * glass, and the largest blurs three times as far.
     */
    private fun Density.blur(glass: Rim): Float {
        val at = density.coerceIn(2f, MOST)
        val fitted =
            if (at < MIDDLE) lerp(start = 5.16559357624602f, AT_MIDDLE, (at - 2) / (MIDDLE - 2))
            else lerp(AT_MIDDLE, stop = 6.062170952331097f, (at - MIDDLE) / (MOST - MIDDLE))
        return fitted * (1 + 2 * glass.grown(density))
    }

    /** What glass shows [now] of the window, in which it lies [at] a place. */
    fun Density.sees(now: Frame, at: Offset): IntRect =
        now.box
            .translate(at)
            .inflate(BENDS * now.box.minDimension + BLURS * blur(now.glass))
            .roundToIntRect()
            .intersect(appearance().behind.run { IntRect(topLeft, size) })

    /**
     * Records it, and gives what draws it, also into another layer. In a flight the [words] and the
     * button, each cut to its box, lie right below what the glass shows. While it forms, the page
     * without a blur does.
     */
    fun DrawScope.recorded(
        now: Frame,
        at: Offset,
        seen: IntRect,
        part: Part,
        words: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val forms = formed < 1f
        val blur = blur(now.glass) * formed
        val blurred =
            if (now.glass.run { maxOf(like.minDimension, size.minDimension) } <= SMALL * density)
                part.run { blurred(appearance().behind, seen, wide(blur)) }
            else {
                part.leave()
                blurred(seen, blur)
            }
        val rows = if (now.button == null && !forms) 1 else 2
        Programs.glass.setFloatUniform("clear", 0f, 0f, 0f, if (now.button == null) 0f else 1f)
        val lies = seen.toRect().translate(-at)
        return shown(now.glass, now.box, lies, rows) {
            clipRect(right = lies.width, bottom = lies.height) {
                scale(scale = 2f, Offset.Zero, blurred)
            }
            if (forms)
                translate(0f, lies.height) {
                    clipRect(0f, 0f, lies.width, lies.height) {
                        behind(appearance(), seen.topLeft.toOffset())
                    }
                }
            if (now.button != null)
                translate(-lies.left, lies.height - lies.top) {
                    now.menu.run { clipRect(left, top, right, bottom) { words() } }
                    now.button.invoke(this)
                }
        }
    }

    /** What draws the [seen] part of the page for glass that shares no copy. */
    private fun DrawScope.blurred(seen: IntRect, blur: Float): DrawScope.() -> Unit {
        copy.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
        copy.record(IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)) {
            scale(scale = 0.5f, Offset.Zero) { behind(appearance(), seen.topLeft.toOffset()) }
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
     * [seen].
     */
    private fun DrawScope.shown(
        glass: Rim,
        box: Rect,
        seen: Rect,
        rows: Int = 1,
        content: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val tone = appearance().tone
        Programs.glass.colors(fill, tone)
        Programs.glass.setFloatUniform("dark", tone.dark)
        Programs.glass.setFloatUniform("formed", formed)
        Programs.glass.setFloatUniform("face", face(formed, tone.dark))
        whole.renderEffect = effect(Programs.glass, glass, box, seen)
        val low = seen.height * rows
        // As large as the picture of it. Where a layer is smaller and asked beyond, Android takes
        // 0.25 seconds to translate the program once more. No test off a phone can show that.
        whole.record(IntSize(filled(seen.width), filled(low))) {
            clipRect(right = seen.width, bottom = low, block = content)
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

// How far a corner reaches into the box of its glass, in its radii: 1 - sqrt(0.5), and some room.
private const val CUTS = 0.32f

/**
 * The shadow of regular glass [now] that has [formed] so far, if it is not quite [dark]. There is
 * none below the glass.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.shadow(now: Frame, dark: Float, formed: Float) {
    if (dark == 1f) return
    val large = now.glass.grown(density)
    val alpha = lerp(start = 0.2f, stop = 0.36f, large) * lerp(start = 0.5f, stop = 0.25f, large)
    val (x, y) = now.glass.grows(now.box)
    val corner = maxOf(now.glass.corner, now.glass.lower)
    val edge = (CUTS * corner + REACH * now.glass.melt) * maxOf(x, y) + 1
    val hole = now.menu.deflate(minOf(edge, now.menu.minDimension / 2))
    val share = minOf(formed, 1f)
    val shade = alpha * (1 - dark) * share * share
    shadow(now.glass, now.box, Color.Black, shade, wide = 24 * formed, hole = hole)
}

/**
 * The shadow alone, so [low] and up to twice so [wide] around, but for a [hole]. What casts it lies
 * over it.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.shadow(
    glass: Rim,
    box: Rect,
    color: Color,
    alpha: Float,
    low: Float = 8f,
    wide: Float,
    hole: Rect = Rect(box.center, radius = 0f),
) {
    val grows = glass.grows(box)
    Programs.shadow.outline(glass, box.center, density, grows)
    Programs.shadow.setFloatUniform("color", color.red, color.green, color.blue, alpha)
    Programs.shadow.setFloatUniform("low", low)
    Programs.shadow.setFloatUniform("wide", wide)
    val shadow =
        box.translate(0f, low * density * grows.y)
            .inflate(2 * wide * density * maxOf(grows.x, grows.y))
    val beside = shadow.copy(top = hole.top, bottom = hole.bottom)
    val brush = ShaderBrush(Programs.shadow)
    // Android would run the program below a cut out hole too.
    listOf(
            shadow.copy(bottom = hole.top),
            shadow.copy(top = hole.bottom),
            beside.copy(right = hole.left),
            beside.copy(left = hole.right),
        )
        .forEach {
            clipRect(it.left, it.top, it.right, it.bottom) {
                drawRect(brush, shadow.topLeft, shadow.size)
            }
        }
}

/** What lies below the surfaces of the window, seen [from] a place in it. */
internal fun DrawScope.behind(appearance: Appearance, from: Offset) =
    translate(-from.x, -from.y) { drawLayer(appearance.behind) }

private operator fun Offset.times(by: Offset) = Offset(x * by.x, y * by.y)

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
        .asComposeRenderEffect()

/** Every surface sets the values of its own before it draws, and Android then copies them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Programs {
    val glass = program(EDGE + MELTS + BEHIND + GLASS)
    val page = program(EDGE + BEHIND + PAGE)
    val shadow = program(EDGE + MELTS + SHADOW)
    val light = program(EDGE + LIGHT)
}

/**
 * Tells a program where the [glass] is, the middle of whose box it finds at the pixel [middle], and
 * how much a finger [grows] it across and down.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.outline(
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
    setFloatUniform("least", glass.like.minDimension / density)
    setFloatUniform("melt", glass.melt / density)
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

// How many rows sum up two pieces of glass that melt, and their shadow. Fewer cost less time.
private const val ROWS = 6
private const val SHADOWS = 6

// How far up and down those rows go, in melts.
private const val REACH = 2.3f

/**
 * So many rows in a program: how high they are, how far from the pixel, and how much each counts.
 */
private fun rows(count: Int): String {
    val high = 2 * REACH / count
    val places = List(count) { REACH * (2 * it + 1 - count) / count }
    val counts = places.map { exp(-it * it / 2) }
    return places
        .zip(counts) { up, one -> "sum += row(at, wide, $high, $up, ${one / counts.sum()});" }
        .joinToString("\n")
}

/** What every program begins with. Lengths are in dp, from the middle of the glass. */
private const val EDGE =
    """
    uniform float2 dp;
    uniform float2 middle;
    uniform float2 size;
    // The corners at the top: their radius, how far along a side they begin, and how much of a circle
    // they are along the width and the height. And those at the bottom.
    uniform float4 upper;
    uniform float4 lower;
    uniform float least; // the shorter side of the glass that this looks like
    uniform float melt; // how far two pieces of glass run into each other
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

    // How far the shorter side is from one length to another.
    float grown(float from, float to) {
        return clamp((least - from) / (to - from), 0, 1);
    }

    // How much is left at a depth of a shape with a soft edge, which is so wide to either side.
    float soft(float depth, float wide) {
        float x = clamp(-depth / wide, -2, 2);
        float q = x * x;
        return 0.5 + x * (-0.560546875 + q *
            (0.168212890625 + q * (-0.034454345703125 + q * 0.0029544830322265625)));
    }
    """

/**
 * The edge of two pieces of glass that melt: where a blur of both would be half as strong. A row
 * gives the way in, and what the pieces cover of it. Each counts by the share of the row that it
 * covers, at the middle of that share, and what both cover counts once. The source is in
 * docs/glass_flight.md.
 */
private val MELTS =
    """
    // The area of the bell curve below a place, at which it is so high.
    float3 area(float3 x, float3 high) {
        float3 t = 1 / (1 + 0.33267 * abs(x));
        float3 beyond = high * t * (0.4361836 + t * (-0.1201676 + 0.937298 * t));
        return mix(beyond, 1 - beyond, step(0, x));
    }

    float3 row(float2 at, float wide, float high, float up, float counts) {
        float2 y = float2(at.y + up * wide);
        float2 middles = float2(0, other.y);
        float2 round = float2(upper.x, bends.x);
        float2 tall = float2(size.y, other.w) / 2;
        float2 from = max(y - high * wide / 2, middles - tall);
        float2 to = min(y + high * wide / 2, middles + tall);
        float2 share = max(to - from, 0) / (high * wide);
        float2 past = max(abs((from + to) / 2 - middles) - tall + round, 0);
        float2 across =
            float2(size.x, other.z) / 2 - round + sqrt(max(round * round - past * past, 0));
        float2 left = (at.x - float2(0, other.x) + across) / wide;
        float2 right = left - 2 * across / wide;
        float3 starts = float3(left, min(left.x, left.y));
        float3 ends = float3(right, min(max(right.x, right.y), starts.z));
        float3 shares = float3(share, -min(share.x, share.y));
        float3 a = 0.3989423 * exp(-starts * starts / 2);
        float3 b = 0.3989423 * exp(-ends * ends / 2);
        float covers = dot(shares, area(starts, a) - area(ends, b));
        return counts * float3(dot(shares, a - b), up * covers, covers);
    }

    float shade(float2 at, float wide) {
        float3 sum = float3(0);
        ${rows(SHADOWS)}
        return sum.z;
    }

    float3 outline(float2 at) {
        float3 near = edge(at);
        if (other.z == 0) return near;
        float3 second = edge(at - other.xy, other.zw, bends);
        if (second.z > near.z) near = second;
        if (melt == 0 || abs(near.z) > $REACH * melt) return near;
        float wide = melt;
        float3 sum = float3(0);
        ${rows(ROWS)}
        float covers = clamp(sum.z, 0.01, 0.99);
        float t = sqrt(-2 * log(min(covers, 1 - covers)));
        float far = t - (2.30753 + 0.27061 * t) / (1 + t * (0.99229 + 0.04481 * t));
        float2 way = -sum.xy / max(length(sum.xy), 0.0001);
        // The rows know only round corners, so the soft ones come back as the melt goes.
        return mix(near, float3(way, melt * sign(covers - 0.5) * far), min(melt / 4, 1));
    }
    """

private const val SHADOW =
    """
    uniform float4 color;
    uniform float low;
    uniform float wide;

    half4 drawn(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        at.y -= low;
        float shadow = other.z == 0 ? soft(edge(at).z, wide) : shade(at, 0.7 * wide);
        return half4(half3(color.rgb), 1) * color.a * shadow;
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
        float t = clamp(depth / high, 0, 1);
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
 * over the light. All of this grows with its lift. Glass that forms has its sharp page in the
 * second row. Its bends can go a little beyond their ends, and no opacity does.
 */
private const val GLASS =
    """
    uniform float dark;
    uniform float4 clear; // how high and how far by now, the lift, and how high the words
    uniform float4 tint;
    uniform float formed;
    uniform float3 face;

    // The page through glass that forms: that without a blur goes.
    float3 through(float2 pixel) {
        if (formed >= 1) return behind(pixel);
        float2 sharp = clamp(pixel, float2(0.5), seen - 0.5) + float2(0, seen.y);
        return mix(blurred.eval(sharp).rgb, behind(pixel), formed);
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
        float3 near = outline(at);
        float2 way = near.xy;
        float depth = near.z;
        float one = max(dot(abs(way), 1 / dp), 0.0001); // a pixel; in the middle there is no way out
        float inside = clamp(depth / one + 0.5, 0, 1);
        if (inside == 0) return half4(0);

        float2 outward = way * dp;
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
            float2 inner = float2(min(0.25 * least, 20), -min(0.8 * least, 60)) * formed;
            float2 outer = float2(0.125 * least, 0.2 * least) * formed;
            color = mix(
                through(pixel + bend(depth, inner.x, inner.y) * outward),
                through(pixel + bend(depth, outer.x, outer.y) * outward),
                0.3 * min(formed, 1) * clamp((1 - depth) / one, 0, 1));
            color = face.x * color + face.y - face.z * luma(color);
        }
        color = clamp(color, 0, 1);
        if (tint.a > 0) color = mix(color, clamp(tinted(color), 0, 1), tint.a);

        float y = luma(color);
        float3 lit = mix(
            0.9 + 0.1 * y + 1.5 * (color - y), 2.5 * (0.06 + 0.54 * y + 1.2 * (color - y)), dark);
        float line = depth < 1
            ? inside * clamp((1 - depth) / one + 0.5, 0, 1)
                * (1 - mix(0.7, 1, clear.z) * clamp(depth, 0, 1))
            : 0;
        // Two lights across from each other, each wider on larger glass.
        float wide = cos(mix(1.5707963, 2.7925268, grown(166, 201.3)));
        float along = dot(way, float2(0.7071));
        float light = line * (max(along - wide, 0) + max(-along - wide, 0)) / (1 - wide);
        if (clear.x > 0) {
            if (along < 0) lit = 0.2 + 0.3 * y + 1.2 * (color - y);
            else {
                lit = mix(float3(1), 0.75 + 0.5 * y + 1.5 * (color - y), dark);
                light /= 1 + (1 - light) * (1 / mix(0.5, 0.25, clear.z) - 2);
            }
            light *= clear.z;
        }
        light *= min(formed, 1);
        lit = clamp(lit, 0, 1);
        color = mix(color, lit, light);
        if (clear.w > 0) {
            float2 bent = pixel + bend(depth, clear.w * least, clear.y * least) * outward;
            float4 words = blurred.eval(bent + float2(0, seen.y));
            color = words.rgb + (1 - words.a) * color;
        }
        if (clear.z > 0) {
            float shadow = soft(-edge(at - float2(0, 7 * clear.z)).z, 4.242641 * clear.z);
            color *= 1 - 0.12 * clear.z * shadow;
        }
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
            ? mix(0.7, 0.25, pow(luma(tint.rgb) * tint.a, 1.25))
            : level;
        color = min(
            mix(color, mix(float3(luma(color)), color, 1.5) / (1 - q), local * near),
            mix(color, float3(1), mix(most, 1, dark)));
        return half4(half3(clamp(color, 0, 1) * found.a), found.a);
    }
    """
