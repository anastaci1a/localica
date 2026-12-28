package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone

// The source of every value here is in docs/skin_glass.md.

private val plain = PlainSkin.materials.floating
private val solid =
    Shade(
        Color(red = 0.98f, green = 0.98f, blue = 0.98f),
        Color(red = 0.08f, green = 0.08f, blue = 0.08f),
    )

/**
 * Glass of any size and any rounded shape. It is solid where the phone asks for that or is too old.
 * What floats and what opens have one each, because a recipe tells the two apart.
 */
internal class Glass : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            with(plain) { rest(shape, solid, appearance) }
        else glass(shape, appearance).clip(shape)

    override fun touch(appearance: Appearance) = plain.touch(appearance)
}

/**
 * What marks the chosen tab: the glass below it in other colors. It is no glass. It is laid on what
 * is there, so it needs no layer and nothing is drawn again for it.
 */
internal object Chosen : Material by plain {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        clip(shape).drawBehind {
            if (appearance.tone == Tone.Dark) drawRect(lift, blendMode = BlendMode.Plus)
            else {
                drawRect(contrast, blendMode = BlendMode.Overlay)
                drawRect(dim, blendMode = BlendMode.Modulate)
            }
        }
}

private val lift = Color(red = 0.129f, green = 0.129f, blue = 0.129f)
private val contrast = Color(red = 0.3925f, green = 0.3925f, blue = 0.3925f)
private val dim = Color(red = 0.93f, green = 0.93f, blue = 0.93f)

// The densities between which the blur was fitted, and the radius in the middle.
private const val MIDDLE = 2.625f
private const val MOST = 3f
private const val AT_MIDDLE = 5.755008753607619f

// The shorter sides, in dp, between which the blur grows.
private const val LEAST = 48f
private const val LARGEST = 160f

// How far beyond itself glass shows the page: by the outer bend, as a share of the shorter side,
// and by the blur, in its radii.
private const val BENDS = 0.2f
private const val BLURS = 4f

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
 * Draws glass in [shape], which may be another one in every frame: its shadow, and over it what
 * lies behind. That goes first into a copy of half the size that is blurred, and then into a layer
 * of full size, over which the program runs. Both hold only what the glass can show of the page.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(shape: Shape, appearance: Appearance): Modifier {
    var at by mutableStateOf(Offset.Zero)
    return onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val copy = obtainGraphicsLayer()
            val whole = obtainGraphicsLayer()
            onDrawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                // Without a size it is not rounded.
                val glass = (outline as? Outline.Rounded)?.roundRect ?: return@onDrawBehind
                val box = glass.boundingRect
                val short = box.minDimension / density
                val grown = ((short - LEAST) / (LARGEST - LEAST)).coerceIn(0f, 1f)
                val page = appearance.behind.run { IntRect(topLeft, size) }
                val blur = blur(density, grown)
                val reach = BENDS * box.minDimension + BLURS * blur
                val seen = box.translate(at).inflate(reach).roundToIntRect().intersect(page)
                if (seen.isEmpty) return@onDrawBehind
                val offset = seen.topLeft.toOffset() - at
                if (appearance.tone == Tone.Light) {
                    Programs.shadow.outline(glass, box.center, density)
                    val shadow = box.translate(0f, 8.dp.toPx()).inflate(48.dp.toPx())
                    drawRect(ShaderBrush(Programs.shadow), shadow.topLeft, shadow.size)
                }
                copy.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
                copy.record(IntSize((seen.width + 1) / 2, (seen.height + 1) / 2)) {
                    scale(scale = 0.5f, Offset.Zero) {
                        translate(-seen.left.toFloat(), -seen.top.toFloat()) {
                            drawLayer(appearance.behind)
                        }
                    }
                }
                Programs.glass.outline(glass, box.center - offset, density)
                Programs.glass.setFloatUniform("seen", seen.width.toFloat(), seen.height.toFloat())
                Programs.glass.setIntUniform("dark", if (appearance.tone == Tone.Dark) 1 else 0)
                whole.renderEffect =
                    RenderEffect.createRuntimeShaderEffect(Programs.glass, "blurred")
                        .asComposeRenderEffect()
                whole.record(seen.size) { scale(scale = 2f, Offset.Zero) { drawLayer(copy) } }
                // Android runs the program only as far as the clip.
                clipRect(box.left, box.top, box.right, box.bottom) {
                    translate(offset.x, offset.y) { drawLayer(whole) }
                }
            }
        }
}

/** Every surface sets the values of its own before it draws, and Android then copies them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Programs {
    val glass = RuntimeShader(EDGE + GLASS)
    val shadow = RuntimeShader(EDGE + SHADOW)
}

/** Tells a program where the [glass] is, whose middle it finds at the pixel [middle]. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.outline(glass: RoundRect, middle: Offset, density: Float) {
    setFloatUniform("dp", density)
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

/** What both programs begin with. Lengths are in dp, from the middle of the glass. */
private const val EDGE =
    """
    uniform float dp;
    uniform float2 middle;
    uniform float2 size;
    uniform float4 corners;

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
 * The glass. In this order: the two bends, the face with its fill, and the edge light, which reads
 * the color that is ready here.
 */
private const val GLASS =
    """
    uniform shader blurred;
    uniform float2 seen;
    uniform int dark;

    float luma(float3 color) {
        return dot(color, float3(0.2126, 0.7152, 0.0722));
    }

    // Beyond the window there is nothing, so its last pixel goes on.
    float3 behind(float2 pixel) {
        return blurred.eval(clamp(pixel, float2(0.5), seen - 0.5)).rgb;
    }

    half4 main(float2 pixel) {
        float3 near = edge((pixel - middle) / dp);
        float2 way = near.xy;
        float depth = near.z;
        float one = (abs(way.x) + abs(way.y)) / dp; // a pixel
        float inside = clamp(depth / one + 0.5, 0, 1);
        if (inside == 0) return half4(0);

        float least = min(size.x, size.y);
        float2 t = clamp(depth / float2(min(0.25 * least, 20), 0.125 * least), 0, 1);
        float2 bend = float2(-min(0.8 * least, 60), 0.2 * least) * (1 - sqrt(t * (2 - t))) * dp;
        float3 color = mix(behind(pixel + bend.x * way), behind(pixel + bend.y * way), 0.3);

        color = 0.6 * color + (dark == 1 ? 0.12 - 0.36 * luma(color) : 0.7 - 0.282 * luma(color));
        color = clamp(color, 0, 1);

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
        color = mix(color, clamp(lit, 0, 1), line * light);
        return half4(half3(color * inside), inside);
    }
    """
