package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Indication
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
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
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.pow

// The source of every value here is in docs/skin_glass.md, and of a lens in docs/glass_controls.md.

private val plain = PlainSkin.materials.floating
private val solid =
    Shade(
        Color(red = 0.98f, green = 0.98f, blue = 0.98f),
        Color(red = 0.08f, green = 0.08f, blue = 0.08f),
    )

/** Whether a surface is glass: the phone can draw it and does not ask for a solid one. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal val Appearance.glassy
    get() = !solid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Glass of any size and any shape with four equal corners. It is solid where the phone asks for
 * that or is too old. What floats and what opens have one each, because a recipe tells the two
 * apart. Under a finger it does what [answer] says for its size in dp, or nothing, and what lies on
 * it is [pressed]. It starts larger and shrinks when its [goal] is first 1. A menu comes [from] the
 * box of its button, and is [less] of its size smaller under its submenu. A fill is its tint, and
 * [ground] its color where it is solid. Its edge has the [soft] corners of iOS, while its shape
 * cuts what lies on it round: Android cuts to a path only with a mask, anew in every frame.
 */
internal open class Glass(
    private val answer: ((Size) -> Answer)?,
    private val pressed: Pressed = glassRow,
    private val goal: () -> Float = { 1f },
    private val from: (() -> Rect?)? = null,
    private val less: () -> Float = { 0f },
    val soft: Boolean = true,
    private val ground: Shade = solid,
) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (!appearance.glassy)
            with(plain) {
                val whole = rest(shape, ground, appearance)
                if (fill == null) whole else whole.rest(shape, fill, appearance)
            }
        else {
            val press = Ref<Press>()
            // Inside the clip, so that it takes no finger beside the glass.
            glass(shape, soft, fill, appearance, press)
                .clip(shape)
                .then(if (answer == null) Modifier else Finger(press, answer, goal, from, less))
        }

    override fun touch(appearance: Appearance): Indication = Presses(pressed, appearance.tone)
}

/** The glass of what floats. A solid one has no light, so what lies on it answers more strongly. */
internal object Floating : Glass(::swells, onGlass) {
    override fun touch(appearance: Appearance): Indication =
        if (appearance.glassy) super.touch(appearance) else filledButton.touch(appearance)
}

/** A block of rows on a sheet. It darkens the glass, and has its fill where that is solid. */
internal object Sunken : Material by plain {
    private val shade = Shade(Color.Black.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f))

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        with(plain) { rest(shape, if (appearance.glassy) shade else fill, appearance) }

    override fun touch(appearance: Appearance): Indication =
        Presses(if (appearance.glassy) blockRow else row, appearance.tone)
}

/** What a tab lies on. It is no glass and does not dim, because the [Mark] answers the finger. */
internal object Bare : Material by Floating {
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

// How far beyond itself glass shows the page: by the outer bend, as a share of the shorter side,
// and by the blur, in its radii.
private const val BENDS = 0.2f
private const val BLURS = 4f

// The radius of the light around a finger, as a share of the shorter side and at most in dp.
private const val SPREAD = 0.75f
private const val WIDEST = 80f

/** How far glass has grown from the smallest to the largest. */
private fun Rim.grown(density: Float) =
    ((size.minDimension / density - LEAST) / (LARGEST - LEAST)).coerceIn(0f, 1f)

/**
 * Draws glass in [shape], which may be another one in every frame: its shadow, and over it the
 * [Pane].
 *
 * The glass and what lies on it are drawn as large as the [press] has made them. Only while that
 * has lights, both go into one more layer, which a second program lights. Its marks lie above them.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(
    shape: Shape,
    soft: Boolean,
    fill: Shade?,
    appearance: Appearance,
    press: Ref<Press>,
): Modifier {
    var at by mutableStateOf(Offset.Zero)
    return onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val pane = Pane(this, fill) { appearance }
            val lit = obtainGraphicsLayer()
            onDrawWithContent {
                val outline = shape.createOutline(size, layoutDirection, this)
                // Without a size it has no corners.
                if (outline !is Outline.Rounded) return@onDrawWithContent drawContent()
                val glass = Rim(outline.bounds.size, outline.roundRect.topLeftCornerRadius.x, soft)
                val finger = press.value
                val rest = glass.size.toRect()
                val moved = finger?.moved(rest.size) ?: Rect.Zero
                val box = Rect(rest.topLeft + moved.topLeft, rest.bottomRight + moved.bottomRight)
                val grows = glass.size.grows(box)
                // Where the corner of the layout goes.
                val origin = box.topLeft - rest.topLeft * grows
                val page = appearance.behind.run { IntRect(topLeft, size) }
                val seen = pane.run { sees(glass, box, at) }.intersect(page)
                if (seen.isEmpty) return@onDrawWithContent drawContent()
                val dark = appearance.tone.dark
                if (dark < 1f) {
                    val large = glass.grown(density)
                    val alpha =
                        lerp(start = 0.2f, stop = 0.36f, large) *
                            lerp(start = 0.5f, stop = 0.25f, large)
                    shadow(glass, box, Color.Black, alpha * (1 - dark))
                }
                val alone = pane.run { recorded(glass, box, at, seen) }
                fun DrawScope.moved(what: DrawScope.() -> Unit) = placed(origin, grows, what)
                val all: DrawScope.() -> Unit = {
                    alone()
                    moved { this@onDrawWithContent.drawContent() }
                }
                var drawn = all
                if (finger != null && finger.lights.isNotEmpty()) {
                    val cut = box.inflate(1f).roundToIntRect()
                    val corner = cut.topLeft.toOffset()
                    lit.renderEffect =
                        finger.lit(minOf(SPREAD * rest.minDimension / density, WIDEST)) {
                            outline(glass, origin + it * grows - corner, density, grows)
                            colors(fill, appearance.tone)
                            setFloatUniform("dark", appearance.tone.dark)
                            setFloatUniform("level", appearance.tone.level)
                        }
                    lit.record(cut.size) { translate(-corner.x, -corner.y) { all() } }
                    drawn = { translate(corner.x, corner.y) { drawLayer(lit) } }
                }
                drawn()
                val below: DrawScope.() -> Unit = {
                    scale(1 / grows.x, 1 / grows.y, Offset.Zero) {
                        translate(-origin.x, -origin.y) {
                            // The lens reaches beyond the glass.
                            behind(appearance, at)
                            drawn()
                        }
                    }
                }
                moved { for (mark in finger?.marks.orEmpty()) mark(below) }
            }
        }
}

/**
 * The glass alone, over what lies behind it. That goes first into a copy of half the size that is
 * blurred, and then into a layer of full size, over which the program runs. Both hold only what the
 * glass can show. A lens has the second alone.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Pane(
    scope: CacheDrawScope,
    private val fill: Shade? = null,
    private val appearance: () -> Appearance,
) {
    private val copy = scope.obtainGraphicsLayer()
    private val whole = scope.obtainGraphicsLayer()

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

    /** What [glass] that is drawn in [box] shows of the window, in which it lies [at] a place. */
    fun Density.sees(glass: Rim, box: Rect, at: Offset): IntRect =
        box.translate(at).inflate(BENDS * box.minDimension + BLURS * blur(glass)).roundToIntRect()

    /** Records it, and gives what draws it, also into another layer. */
    fun DrawScope.recorded(
        glass: Rim,
        box: Rect,
        at: Offset,
        seen: IntRect,
    ): DrawScope.() -> Unit {
        val blur = blur(glass)
        copy.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
        copy.record(IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)) {
            scale(scale = 0.5f, Offset.Zero) {
                behind(appearance(), seen.topLeft.toOffset())
            }
        }
        Programs.glass.setFloatUniform("clear", 0f, 0f, 0f, 0f)
        return shown(glass, box, seen.toRect().translate(-at)) {
            scale(scale = 2f, Offset.Zero) { drawLayer(copy) }
        }
    }

    /**
     * Draws a lens of [clear] glass and its shadow at its [lift] over [content], which is told what
     * it fills. The words of the lens lie right below that.
     */
    fun DrawScope.lens(
        glass: Rim,
        box: Rect,
        clear: Clear,
        lift: Float,
        content: DrawScope.(seen: Rect) -> Unit,
    ) {
        val page = clear.page(lift)
        val reach = glass.size.grows(box).run { page * density * maxOf(x, y) }
        val seen = box.inflate(reach).roundToIntRect().toRect()
        whole.alpha = clear.glass(lift)
        val shade = clear.shadow
        shadow(glass, box, shade, shade.alpha * whole.alpha, low = 7f, wide = 8f)
        clear.run { Programs.glass.setFloatUniform("clear", high, far, lift, words) }
        Programs.glass.setFloatUniform("page", page)
        shown(glass, box, seen, rows = if (clear.words > 0) 2 else 1) { content(seen) }()
    }

    /** The glass over [content], which fills the first of its [rows] of the size of [seen]. */
    private fun DrawScope.shown(
        glass: Rim,
        box: Rect,
        seen: Rect,
        rows: Int = 1,
        content: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val grows = glass.size.grows(box)
        val tone = appearance().tone
        Programs.glass.outline(glass, box.center - seen.topLeft, density, grows)
        Programs.glass.setFloatUniform("seen", seen.width, seen.height)
        Programs.glass.colors(fill, tone)
        Programs.glass.setFloatUniform("dark", tone.dark)
        whole.renderEffect =
            RenderEffect.createRuntimeShaderEffect(Programs.glass, "blurred")
                .asComposeRenderEffect()
        whole.record(Size(seen.width, seen.height * rows).roundToIntSize(), content)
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
 * it bends outward, by [page] in dp at a lift. Its [shadow] lies around it.
 */
internal data class Clear(
    val high: Float,
    val far: Float,
    val words: Float = 0f,
    val page: (lift: Float) -> Float = { 0f },
    val shadow: Color = Color.Black.copy(alpha = 0.1f),
) {
    /** How strong the glass is at this [lift]. */
    fun glass(lift: Float) = (SOONER * lift).coerceIn(0f, 1f)
}

internal val overPage = Clear(high = 0.18f, far = -0.5f)
internal val overBar = Clear(high = 0.1f, far = -0.25f, words = 0.16f, page = { 9 * it })

// How much sooner a lens is all glass.
private const val SOONER = 4

/** The shadow alone, so [low] and up to twice so [wide] around. What casts it lies over it. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.shadow(
    glass: Rim,
    box: Rect,
    color: Color,
    alpha: Float,
    low: Float = 8f,
    wide: Float = 24f,
) {
    val grows = glass.size.grows(box)
    Programs.shadow.outline(glass, box.center, density, grows)
    Programs.shadow.setFloatUniform("color", color.red, color.green, color.blue, alpha)
    Programs.shadow.setFloatUniform("low", low)
    Programs.shadow.setFloatUniform("wide", wide)
    val shadow =
        box.translate(0f, low * density * grows.y)
            .inflate(2 * wide * density * maxOf(grows.x, grows.y))
    drawRect(ShaderBrush(Programs.shadow), shadow.topLeft, shadow.size)
}

/** What lies below the surfaces of the window, seen [from] a place in it. */
internal fun DrawScope.behind(appearance: Appearance, from: Offset) =
    translate(-from.x, -from.y) { drawLayer(appearance.behind) }

/** Draws [what] with its corner [at] a place and as much larger as it [grows]. */
internal inline fun DrawScope.placed(at: Offset, grows: Offset, what: DrawScope.() -> Unit) =
    translate(at.x, at.y) { scale(grows.x, grows.y, Offset.Zero, what) }

/** How much wider and how much taller [box] is than this. */
internal fun Size.grows(box: Rect) = Offset(box.width / width, box.height / height)

private operator fun Offset.times(by: Offset) = Offset(x * by.x, y * by.y)

/**
 * The lights of this finger and of those before it, each around the place that [glass] tells the
 * program. The one over the whole glass is there once, below the others.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Press.lit(radius: Float, glass: RuntimeShader.(Offset) -> Unit) =
    lights
        .mapIndexed { index, light ->
            Programs.light.run {
                glass(light.at)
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
    val glass = program(EDGE + GLASS)
    val shadow = program(EDGE + SHADOW)
    val light = program(EDGE + LIGHT)
}

/**
 * Tells a program where the [glass] is, whose middle it finds at the pixel [middle], and how much a
 * finger [grows] it across and down.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.outline(
    glass: Rim,
    middle: Offset,
    density: Float,
    grows: Offset,
) {
    setFloatUniform("dp", density * grows.x, density * grows.y)
    setFloatUniform("middle", middle.x, middle.y)
    val (width, height) = glass.size
    setFloatUniform("size", width / density, height / density)
    setFloatUniform("corner", glass.corner / density, glass.begins / density)
    setFloatUniform("circle", glass.round(width), glass.round(height))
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
private const val EDGE =
    """
    uniform float2 dp;
    uniform float2 middle;
    uniform float2 size;
    uniform float2 corner; // its radius, and how far along a side a soft one begins
    uniform float2 circle; // how much of a circle it is along the width and the height

    float luma(float3 color) {
        return dot(color, float3(0.2126, 0.7152, 0.0722));
    }

    // The way out over the nearest edge, and the depth below it.
    float3 edge(float2 at) {
        float2 side = abs(at) - size / 2;
        float2 past = side + mix(corner.y, corner.x, max(circle.x, circle.y));
        // In the middle the way is that over the nearer side.
        float2 way = normalize(max(past, past.x > past.y ? float2(0.0001, 0) : float2(0, 0.0001)));
        float depth = corner.x - length(max(side + corner.x, 0));
        if (min(circle.x, circle.y) < 1) {
            float2 v = max(side / corner.y + 1, 0);
            float far = length(v);
            float t = min(v.x, v.y) / max(max(v.x, v.y), 0.0001);
            float bends = (((3.15600991 - 0.926054 * t) * t - 3.64122009) * t + 1.26803005) * t
                + 0.26853099;
            float soft = corner.y * (1 / (1 - t * t * min(far, 1) * bends) - far);
            float across = clamp(v.x > v.y ? 1.5 - t : t - 0.5, 0, 1);
            depth = mix(soft, depth, mix(circle.x, circle.y, across));
        }
        return float3(way * sign(at), depth - min(max(past.x, past.y), 0));
    }

    // How far the shorter side is from one length to another.
    float grown(float from, float to) {
        return clamp((min(size.x, size.y) - from) / (to - from), 0, 1);
    }

    // How much is left at a depth of a shape with a soft edge, which is so wide to either side.
    float soft(float depth, float wide) {
        float x = clamp(-depth / wide, -2, 2);
        float q = x * x;
        return 0.5 + x * (-0.560546875 + q *
            (0.168212890625 + q * (-0.034454345703125 + q * 0.0029544830322265625)));
    }
    """

private const val SHADOW =
    """
    uniform float4 color;
    uniform float low;
    uniform float wide;

    half4 drawn(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        float shadow = soft(edge(at - float2(0, low)).z, wide);
        return half4(half3(color.rgb), 1) * color.a * shadow;
    }
    """

/**
 * The glass. In this order: the two bends, the face with its fill, the tint, and the edge light,
 * which reads the color that is ready here. Clear glass has one bend, below which the page may bend
 * first, and its two lights differ. It splits the colors at its edge. It has its words and a shadow
 * over the light.
 */
private const val GLASS =
    """
    uniform shader blurred;
    uniform float2 seen;
    uniform float dark;
    uniform float4 clear; // how high, how far, the lift, and how high the words
    uniform float page; // how far the page below clear glass bends outward
    uniform float4 tint;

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

    // Beyond the window there is nothing, so its last pixel goes on.
    float3 behind(float2 pixel) {
        return blurred.eval(clamp(pixel, float2(0.5), seen - 0.5)).rgb;
    }

    float bend(float depth, float high, float far) {
        float t = clamp(depth / high, 0, 1);
        return far * (1 - sqrt(t * (2 - t)));
    }

    // The page bends by its depth where the glass takes it from. The colors split last. So each of
    // their samples bends at its own place, and not outside.
    float3 lens(float2 pixel) {
        float3 near = edge((pixel - middle) / dp);
        float least = min(size.x, size.y);
        float2 bent = pixel + bend(near.z, clear.x * least, clear.y * least) * near.xy * dp;
        float3 below = edge((bent - middle) / dp);
        bent += bend(below.z, 36, page) * below.xy * dp;
        float2 ring = max(1 - below.z / 10, 0) * dp;
        float2 a = ring * float2(1, 0.333333);
        float2 b = ring * float2(-0.333333, 1);
        float3 color = clear.w > 0
            ? behind(bent)
            : 0.25 * (behind(bent + a) + behind(bent - a) + behind(bent + b) + behind(bent - b));
        if (clear.w == 0) color += 0.1 - 0.1 * luma(color);
        return mix(behind(pixel), color, clamp(near.z * dp.y + 0.5, 0, 1));
    }

    half4 drawn(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        float3 near = edge(at);
        float2 way = near.xy;
        float depth = near.z;
        float one = max(dot(abs(way), 1 / dp), 0.0001); // a pixel; in the middle there is no way out
        float inside = clamp(depth / one + 0.5, 0, 1);
        if (inside == 0) return half4(0);

        float least = min(size.x, size.y);
        float2 outward = way * dp;
        float3 color;
        if (clear.x > 0) {
            color = lens(pixel);
            float split = 1 - depth / (0.2 * least);
            if (split > 0) {
                // Mostly along the edge, and longer along the longer side.
                float2 wide = size + 2 * least / 19;
                float2 turned = float2(
                    dot(way, float2(-0.258819, 0.965926)), dot(way, float2(0.965926, 0.258819)));
                float2 shift = least / 19 * turned * wide / wide.yx * dp;
                float3 apart = float3(0);
                for (int i = -3; i <= 3; i++) {
                    float s = float(i) / 3;
                    apart += lens(pixel + s * shift)
                        * float3(max(s, 0) / 2, (1 - abs(s)) / 3, max(-s, 0) / 2);
                }
                color = mix(color, apart, split);
            }
        } else {
            color = mix(
                behind(pixel + bend(depth, min(0.25 * least, 20), -min(0.8 * least, 60)) * outward),
                behind(pixel + bend(depth, 0.125 * least, 0.2 * least) * outward),
                0.3 * clamp((1 - depth) / one, 0, 1));
            color = 0.97 * (0.6 * color
                + mix(0.7 - 0.282 * luma(color), 0.12 - 0.36 * luma(color), dark));
        }
        color = clamp(color, 0, 1);
        if (tint.a > 0) color = mix(color, clamp(tinted(color), 0, 1), tint.a);

        float y = luma(color);
        float3 lit = mix(
            0.9 + 0.1 * y + 1.5 * (color - y), 2.5 * (0.06 + 0.54 * y + 1.2 * (color - y)), dark);
        float line = depth < 1
            ? inside * clamp((1 - depth) / one + 0.5, 0, 1) * (1 - 0.7 * clamp(depth, 0, 1))
            : 0;
        // Two lights across from each other, each wider on larger glass.
        float wide = cos(mix(1.5707963, 2.7925268, grown(166, 201.3)));
        float along = dot(way, float2(0.7071));
        float light = (max(along - wide, 0) + max(-along - wide, 0)) / (1 - wide);
        if (clear.x > 0 && along < 0) lit = 0.2 + 0.3 * y + 1.2 * (color - y);
        else if (clear.x > 0) {
            lit = mix(float3(1), 0.75 + 0.5 * y + 1.5 * (color - y), dark);
            light /= 2;
        }
        lit = clamp(lit, 0, 1);
        color = mix(color, lit, line * light);
        if (clear.w > 0) {
            float2 bent = pixel + bend(depth, clear.w * least, clear.y * clear.z * least) * outward;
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
