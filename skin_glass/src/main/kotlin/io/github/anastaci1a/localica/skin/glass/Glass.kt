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
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.geometry.minDimension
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
import androidx.compose.ui.unit.dp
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

// The source of every value here is in docs/skin_glass.md.

internal val plain = PlainSkin.materials.floating
private val solid =
    Shade(
        Color(red = 0.98f, green = 0.98f, blue = 0.98f),
        Color(red = 0.08f, green = 0.08f, blue = 0.08f),
    )

/**
 * Glass of any size and any rounded shape. It is solid where the phone asks for that or is too old.
 * What floats and what opens have one each, because a recipe tells the two apart. Under a finger it
 * does what [answer] says for its size in dp, or nothing. A fill is its tint.
 */
internal open class Glass(private val answer: ((Size) -> Answer)?) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            with(plain) {
                val whole = rest(shape, solid, appearance)
                if (fill == null) whole else whole.rest(shape, fill, appearance)
            }
        else {
            val press = Ref<Press>()
            // Inside the clip, so that it takes no finger beside the glass.
            glass(shape, fill, appearance, press)
                .clip(shape)
                .then(if (answer == null) Modifier else Finger(press, answer))
        }

    override fun touch(appearance: Appearance): Indication = plain.touch(appearance)
}

/** The glass of what floats. What lies on it dims under a finger, unless it is solid. */
internal object Floating : Glass(::swells) {
    override fun touch(appearance: Appearance): Indication =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            super.touch(appearance)
        else Dims(appearance)
}

/** What a tab lies on. It is no glass and does not dim, because the [Mark] answers the finger. */
internal object Bare : Material by Floating {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        clip(shape)

    override fun touch(appearance: Appearance): Indication = Dims(appearance, left = 1f)
}

// The densities between which the blur was fitted, and the radius in the middle.
private const val MIDDLE = 2.625f
private const val MOST = 3f
private const val AT_MIDDLE = 5.755008753607619f

// The shorter sides, in dp, between which the blur grows.
private const val LEAST = 48f
private const val LARGEST = 160f

// Clear glass of any size blurs as if it had grown so far.
private const val CLEAR = 0.25f

// The bend of a thumb, as shares of its shorter side.
private const val HIGH = 0.18f
private const val FAR = -0.5f

// How far beyond itself glass shows the page: by the outer bend, as a share of the shorter side,
// and by the blur, in its radii.
private const val BENDS = 0.2f
private const val BLURS = 4f

// How far the light around a finger reaches, as a share of the shorter side and at most in dp, and
// how much brighter it makes what it falls on.
private const val SPREAD = 0.75f
private const val WIDEST = 80f
private const val IN_LIGHT = 1 / 0.55f
private const val IN_DARK = 1 / 0.15f

/**
 * Android's radius for the blur of glass at a [density], in pixels of the copy. The fit is for the
 * smallest glass, and glass that has [grown] to its largest blurs three times as far.
 */
private fun blur(density: Float, grown: Float): Float {
    val at = density.coerceIn(2f, MOST)
    val fitted =
        if (at < MIDDLE) lerp(start = 5.16559357624602f, AT_MIDDLE, (at - 2) / (MIDDLE - 2))
        else lerp(AT_MIDDLE, stop = 6.062170952331097f, (at - MIDDLE) / (MOST - MIDDLE))
    return fitted * (1 + 2 * grown)
}

/**
 * Draws glass in [shape], which may be another one in every frame: its shadow, and over it the
 * [Pane].
 *
 * The glass and what lies on it are drawn as large as the [press] has made them. Only while that
 * has lights, both go into one more layer, which a second program lights. The lens of a [Mark] lies
 * above them.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(
    shape: Shape,
    fill: Shade?,
    appearance: Appearance,
    press: Ref<Press>,
): Modifier {
    var at by mutableStateOf(Offset.Zero)
    val tint = fill?.at(appearance.tone) ?: Color.Transparent
    return onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val pane = Pane(this, appearance, tint)
            val lit = obtainGraphicsLayer()
            val lens by lazy { Pane(this, appearance) }
            onDrawWithContent {
                val outline = shape.createOutline(size, layoutDirection, this)
                // Without a size it is not rounded.
                val glass =
                    (outline as? Outline.Rounded)?.roundRect
                        ?: return@onDrawWithContent drawContent()
                val moved = press.value?.box?.value ?: Rect.Zero
                val rest = glass.boundingRect
                val box = Rect(rest.topLeft + moved.topLeft, rest.bottomRight + moved.bottomRight)
                val grows = Offset(box.width / glass.width, box.height / glass.height)
                // Where the corner of the layout goes.
                val origin = box.topLeft - rest.topLeft * grows
                val page = appearance.behind.run { IntRect(topLeft, size) }
                val seen = pane.run { sees(glass, box, at) }.intersect(page)
                if (seen.isEmpty) return@onDrawWithContent drawContent()
                if (appearance.tone == Tone.Light) shadow(glass, box, grows)
                val alone = pane.run { recorded(glass, box, at, seen) }
                fun DrawScope.moved(what: DrawScope.() -> Unit) =
                    translate(origin.x, origin.y) { scale(grows.x, grows.y, Offset.Zero, what) }
                val all: DrawScope.() -> Unit = {
                    alone()
                    moved { this@onDrawWithContent.drawContent() }
                }
                val finger = press.value
                if (finger == null || finger.lights.isEmpty()) all()
                else {
                    val cut = box.inflate(1f).roundToIntRect()
                    val corner = cut.topLeft.toOffset()
                    lit.renderEffect =
                        finger.lit(
                            appearance.tone,
                            minOf(SPREAD * rest.minDimension / density, WIDEST),
                        ) {
                            outline(glass, origin + it * grows - corner, density, grows)
                        }
                    lit.record(cut.size) { translate(-corner.x, -corner.y) { all() } }
                    translate(corner.x, corner.y) { drawLayer(lit) }
                }
                moved { for (mark in finger?.marks.orEmpty()) mark.run { lens(lens) } }
            }
        }
}

/**
 * The glass alone, over what lies behind it. That goes first into a copy of half the size that is
 * blurred, and then into a layer of full size, over which the program runs. Both hold only what the
 * glass can show. It is clear if it has a [ground], on which it sees what is behind.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Pane(
    scope: CacheDrawScope,
    private val appearance: Appearance,
    private val tint: Color = Color.Transparent,
    private val ground: Color? = null,
) {
    private val copy = scope.obtainGraphicsLayer()
    val whole = scope.obtainGraphicsLayer()

    private fun Density.blur(glass: RoundRect): Float {
        val short = glass.minDimension / density
        val grown = ((short - LEAST) / (LARGEST - LEAST)).coerceIn(0f, 1f)
        return blur(density, if (ground == null) grown else CLEAR)
    }

    /** What [glass] that is drawn in [box] shows of the window, in which it lies [at] a place. */
    fun Density.sees(glass: RoundRect, box: Rect, at: Offset): IntRect =
        box.translate(at).inflate(BENDS * box.minDimension + BLURS * blur(glass)).roundToIntRect()

    /** Records it, and gives what draws it, also into another layer. */
    fun DrawScope.recorded(
        glass: RoundRect,
        box: Rect,
        at: Offset,
        seen: IntRect,
    ): DrawScope.() -> Unit {
        val blur = blur(glass)
        copy.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
        copy.record(IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)) {
            if (ground != null) drawRect(ground)
            scale(scale = 0.5f, Offset.Zero) {
                translate(-seen.left.toFloat(), -seen.top.toFloat()) {
                    drawLayer(appearance.behind)
                }
            }
            if (ground != null) drawRect(Color.White, alpha = 0.1f)
        }
        val clear = if (ground == null) Offset.Zero else Offset(HIGH, FAR)
        return shown(glass, box, seen.toRect().translate(-at), clear) {
            scale(scale = 2f, Offset.Zero) { drawLayer(copy) }
        }
    }

    /**
     * The glass over [content], which fills [seen]. It is [clear] if it has a bend that is so high
     * and so far, as shares of its shorter side, and then what lies below shows between the
     * content.
     */
    fun DrawScope.shown(
        glass: RoundRect,
        box: Rect,
        seen: Rect,
        clear: Offset,
        content: DrawScope.() -> Unit,
    ): DrawScope.() -> Unit {
        val grows = Offset(box.width / glass.width, box.height / glass.height)
        Programs.glass.outline(glass, box.center - seen.topLeft, density, grows)
        Programs.glass.setFloatUniform("seen", seen.width, seen.height)
        Programs.glass.setIntUniform("dark", if (appearance.tone == Tone.Dark) 1 else 0)
        Programs.glass.setFloatUniform("clear", clear.x, clear.y)
        Programs.glass.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        whole.renderEffect =
            RenderEffect.createRuntimeShaderEffect(Programs.glass, "blurred")
                .asComposeRenderEffect()
        whole.record(seen.size.roundToIntSize(), content)
        return {
            // Android runs the program only as far as the clip.
            clipRect(box.left, box.top, box.right, box.bottom) {
                translate(seen.left, seen.top) { drawLayer(whole) }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.shadow(glass: RoundRect, box: Rect, grows: Offset) {
    Programs.shadow.outline(glass, box.center, density, grows)
    val shadow =
        box.translate(0f, 8.dp.toPx() * grows.y).inflate(48.dp.toPx() * maxOf(grows.x, grows.y))
    drawRect(ShaderBrush(Programs.shadow), shadow.topLeft, shadow.size)
}

internal operator fun Offset.times(by: Offset) = Offset(x * by.x, y * by.y)

/**
 * The lights of this finger and of those before it, each around the place that [outline] tells the
 * program. The one over the whole glass is there once, below the others.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Press.lit(tone: Tone, radius: Float, outline: RuntimeShader.(Offset) -> Unit) =
    lights
        .mapIndexed { index, light ->
            Programs.light.run {
                outline(light.at)
                setFloatUniform("radius", radius * light.scale.value)
                setFloatUniform("gain", if (tone == Tone.Dark) IN_DARK else IN_LIGHT)
                setFloatUniform("broad", if (index == 0) broad.value else 0f)
                setFloatUniform("local", light.strength.value)
                RenderEffect.createRuntimeShaderEffect(this, "below")
            }
        }
        .reduce { below, above -> RenderEffect.createChainEffect(above, below) }
        .asComposeRenderEffect()

/** Every surface sets the values of its own before it draws, and Android then copies them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Programs {
    val glass = RuntimeShader(EDGE + GLASS)
    val shadow = RuntimeShader(EDGE + SHADOW)
    val light = RuntimeShader(EDGE + LIGHT)
}

/**
 * Tells a program where the [glass] is, whose middle it finds at the pixel [middle], and how much a
 * finger [grows] it across and down.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.outline(
    glass: RoundRect,
    middle: Offset,
    density: Float,
    grows: Offset,
) {
    setFloatUniform("dp", density * grows.x, density * grows.y)
    setFloatUniform("middle", middle.x, middle.y)
    setFloatUniform("size", glass.width / density, glass.height / density)
    setFloatUniform(
        "corners",
        glass.topLeftCornerRadius.x / density,
        glass.topRightCornerRadius.x / density,
        glass.bottomRightCornerRadius.x / density,
        glass.bottomLeftCornerRadius.x / density,
    )
}

/** What every program begins with. Lengths are in dp, from the middle of the glass. */
private const val EDGE =
    """
    uniform float2 dp;
    uniform float2 middle;
    uniform float2 size;
    uniform float4 corners;

    float luma(float3 color) {
        return dot(color, float3(0.2126, 0.7152, 0.0722));
    }

    // The way out over the nearest edge, and the depth below it.
    float3 edge(float2 at) {
        float2 side = at.x < 0 ? corners.xw : corners.yz;
        float round = at.y < 0 ? side.x : side.y;
        float2 past = abs(at) - size / 2 + round;
        bool corner = min(past.x, past.y) > 0;
        float away = corner ? length(past) : max(past.x, past.y);
        float2 way = corner ? past / away : past.x > past.y ? float2(1, 0) : float2(0, 1);
        return float3(way * sign(at), round - away);
    }

    // How far the shorter side is from one length to another.
    float grown(float from, float to) {
        return clamp((min(size.x, size.y) - from) / (to - from), 0, 1);
    }
    """

/** The shadow alone, 8 down and up to 48 around. The glass lies over its middle. */
private const val SHADOW =
    """
    half4 main(float2 pixel) {
        float2 at = (pixel - middle) / dp;
        float x = clamp(-edge(at - float2(0, 8)).z / 24, -2, 2);
        float q = x * x;
        float shadow = 0.5 + x * (-0.560546875 + q *
            (0.168212890625 + q * (-0.034454345703125 + q * 0.0029544830322265625)));
        return half4(0, 0, 0, 0.12 * mix(0.5, 0.25, grown(48, 160)) * shadow);
    }
    """

/**
 * The glass. In this order: the two bends, the face with its fill, the tint, and the edge light,
 * which reads the color that is ready here. Clear glass has one bend, and its two lights differ.
 */
private const val GLASS =
    """
    uniform shader blurred;
    uniform float2 seen;
    uniform int dark;
    uniform float2 clear;
    uniform float4 tint;

    // The tones of the tint: the brighter the glass is without it, the brighter they are.
    float3 tinted(float3 color) {
        float y = luma(color);
        float most = max(max(tint.r, tint.g), tint.b);
        float least = min(min(tint.r, tint.g), tint.b);
        float middle = (most + least) / 2;
        if (most == least) return color - y + mix(0.95 * middle, 0.1 + 0.9 * middle, y);
        // The tint at another lightness and saturation of HSL.
        float light = (dark == 1 ? 1.1 : 0.6) * middle;
        float strong = (dark == 1 ? 0.95 : 1.2) * (1 - abs(2 * light - 1)) / (1 - abs(2 * middle - 1));
        float3 other = light + strong * (tint.rgb - middle);
        return dark == 1
            ? mix(tint.rgb, other, (y - 0.15) / 0.6)
            : mix(other, tint.rgb, (y - 0.15) / 0.85);
    }

    // Beyond the window there is nothing, so its last pixel goes on.
    float4 behind(float2 pixel) {
        return blurred.eval(clamp(pixel, float2(0.5), seen - 0.5));
    }

    half4 main(float2 pixel) {
        float3 near = edge((pixel - middle) / dp);
        float2 way = near.xy;
        float depth = near.z;
        float one = max(dot(abs(way), 1 / dp), 0.0001); // a pixel; in the middle there is no way out
        float inside = clamp(depth / one + 0.5, 0, 1);
        if (inside == 0) return half4(0);

        float least = min(size.x, size.y);
        float2 high = float2(min(0.25 * least, 20), 0.125 * least);
        float2 far = float2(-min(0.8 * least, 60), 0.2 * least);
        if (clear.x > 0) { high.x = clear.x * least; far.x = clear.y * least; }
        float2 t = clamp(depth / high, 0, 1);
        float2 bend = far * (1 - sqrt(t * (2 - t)));
        float2 outward = way * dp;
        float4 found = behind(pixel + bend.x * outward);
        float3 color = found.rgb;

        if (clear.x > 0) {
            // What shows through is about as bright as the tone.
            color = found.rgb + (1 - found.a) * (dark == 1 ? 0.0 : 1.0);
        } else {
            color = mix(color, behind(pixel + bend.y * outward).rgb, 0.3);
            color = 0.6 * color
                + (dark == 1 ? 0.12 - 0.36 * luma(color) : 0.7 - 0.282 * luma(color));
        }
        color = clamp(color, 0, 1);
        if (tint.a > 0) color = mix(color, clamp(tinted(color), 0, 1), tint.a);

        float y = luma(color);
        float3 lit = dark == 1
            ? 2.5 * (0.06 + 0.54 * y + 1.2 * (color - y))
            : 0.9 + 0.1 * y + 1.5 * (color - y);
        float line = depth < 1
            ? inside * clamp((1 - depth) / one + 0.5, 0, 1) * (1 - 0.7 * clamp(depth, 0, 1))
            : 0;
        // Two lights across from each other, each wider on larger glass.
        float wide = cos(mix(1.5707963, 2.7925268, grown(166, 201.3)));
        float along = dot(way, float2(0.7071));
        float light = (max(along - wide, 0) + max(-along - wide, 0)) / (1 - wide);
        if (clear.x > 0 && along < 0) lit = 0.2 + 0.3 * y + 1.2 * (color - y);
        else if (clear.x > 0) {
            lit = dark == 1 ? 0.75 + 0.5 * y + 1.5 * (color - y) : float3(1);
            light /= 2;
        }
        lit = clamp(lit, 0, 1);
        if (clear.x > 0) return half4(mix(found, float4(lit, 1), line * light) * inside);
        color = mix(color, lit, line * light);
        return half4(half3(color * inside), inside);
    }
    """

/**
 * The two lights of a finger, over the glass and all that lies on it: the one over the whole of it,
 * and then the one around the finger. They paint nothing; each changes the colors it finds.
 */
private const val LIGHT =
    """
    uniform shader below;
    uniform float radius;
    uniform float gain;
    uniform float broad;
    uniform float local;

    float3 lit(float3 color, float least, float gray, float chroma) {
        float y = luma(color);
        return clamp(least + gray * y + chroma * (color - y), -0.75, 1);
    }

    half4 main(float2 pixel) {
        float4 found = below.eval(pixel);
        if (found.a == 0) return half4(0);
        float3 color = found.rgb / found.a;
        color = mix(color, lit(color, 0.05, 1, 1.2), broad);
        float near = 1 - smoothstep(0, radius, length((pixel - middle) / dp));
        color = mix(color, lit(color, 0, gain, 1.5 * gain), local * near);
        return half4(half3(clamp(color, 0, 1) * found.a), found.a);
    }
    """
