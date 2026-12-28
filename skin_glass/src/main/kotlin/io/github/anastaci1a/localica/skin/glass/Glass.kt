package io.github.anastaci1a.localica.skin.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.ceil

// The source of every value here is in docs/skin_glass.md.

private val floating = PlainSkin.materials.floating
private val solid =
    Shade(
        Color(red = 0.98f, green = 0.98f, blue = 0.98f),
        Color(red = 0.08f, green = 0.08f, blue = 0.08f),
    )

// How far the shadow falls: 8 down and 48 around.
private val reach = 56.dp

/**
 * The glass of a bar, always a capsule. It is solid where the phone asks for that or is too old.
 */
internal object Glass : Material by floating {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier =
        if (appearance.solid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            with(floating) { rest(shape, solid, appearance) }
        else glass(appearance)
}

/**
 * What marks the chosen tab: the glass below it in other colors. It is no glass. It is laid on what
 * is there, so it needs no layer and nothing is drawn again for it.
 */
internal object Chosen : Material by floating {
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

/** Android's radius for the blur of glass at a [density], in pixels of the copy. */
private fun blur(density: Float): Float {
    val at = density.coerceIn(2f, MOST)
    return if (at < MIDDLE) lerp(start = 5.16559357624602f, AT_MIDDLE, (at - 2) / (MIDDLE - 2))
    else lerp(AT_MIDDLE, stop = 6.062170952331097f, (at - MIDDLE) / (MOST - MIDDLE))
}

/**
 * Draws what lies behind this and [reach] around it: first into a copy of half the size that is
 * blurred, and that into a layer of full size, over which the program runs.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.glass(appearance: Appearance): Modifier {
    var at by mutableStateOf(Offset.Zero)
    return onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val copy = obtainGraphicsLayer()
            copy.renderEffect = BlurEffect(blur(density), blur(density), TileMode.Clamp)
            val whole = obtainGraphicsLayer()
            whole.renderEffect = program(appearance.tone)
            // Else the program runs over the whole window.
            whole.clip = true
            val edge = reach.roundToPx()
            val all = IntSize(size.width.toInt() + 2 * edge, size.height.toInt() + 2 * edge)
            val half = IntSize(ceil(all.width / 2f).toInt(), ceil(all.height / 2f).toInt())
            onDrawBehind {
                // A bar without tabs.
                if (size.isEmpty()) return@onDrawBehind
                copy.record(half) {
                    scale(scale = 0.5f, Offset.Zero) {
                        translate(edge - at.x, edge - at.y) { drawLayer(appearance.behind) }
                    }
                }
                whole.record(all) { scale(scale = 2f, Offset.Zero) { drawLayer(copy) } }
                translate(-edge.toFloat(), -edge.toFloat()) { drawLayer(whole) }
            }
        }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun CacheDrawScope.program(tone: Tone): RenderEffect {
    val program = RuntimeShader(GLASS)
    program.setFloatUniform("dp", density)
    program.setFloatUniform("size", size.width / density, size.height / density)
    program.setFloatUniform("around", reach.roundToPx().toFloat())
    program.setIntUniform("dark", if (tone == Tone.Dark) 1 else 0)
    return android.graphics.RenderEffect.createRuntimeShaderEffect(program, "blurred")
        .asComposeRenderEffect()
}

/**
 * The glass and its shadow. Lengths are in dp, from the middle of the capsule. In this order: the
 * shadow, which is all there is outside the glass, the two bends, the face with its fill, and the
 * edge light, which reads the color that is ready here.
 */
private const val GLASS =
    """
    uniform shader blurred;
    uniform float dp;
    uniform float2 size;
    uniform float around;
    uniform int dark;

    // The way out over the nearest edge, and the depth below it.
    float3 edge(float2 at) {
        float straight = (size.x - size.y) / 2;
        at.x -= clamp(at.x, -straight, straight);
        float away = max(length(at), 0.0001);
        return float3(at / away, size.y / 2 - away);
    }

    float luma(float3 color) {
        return dot(color, float3(0.2126, 0.7152, 0.0722));
    }

    half4 main(float2 pixel) {
        float2 at = (pixel - around) / dp - size / 2;
        float3 near = edge(at);
        float2 way = near.xy;
        float depth = near.z;
        float one = max((abs(way.x) + abs(way.y)) / dp, 0.0001); // a pixel
        float inside = clamp(depth / one + 0.5, 0, 1);

        float x = clamp(-edge(at - float2(0, 8)).z / 24, -2, 2);
        float q = x * x;
        float shadow = dark == 1 ? 0 : 0.12 * 0.46875 * (0.5 + x * (-0.560546875 + q *
            (0.168212890625 + q * (-0.034454345703125 + q * 0.0029544830322265625))));
        if (inside == 0) return half4(0, 0, 0, shadow);

        float2 t = clamp(depth / float2(15.5, 7.75), 0, 1);
        float2 bend = float2(-49.6, 12.4) * (1 - sqrt(t * (2 - t))) * dp;
        float3 color = mix(
            blurred.eval(pixel + bend.x * way),
            blurred.eval(pixel + bend.y * way),
            0.3
        ).rgb;

        color = 0.6 * color + (dark == 1 ? 0.12 - 0.36 * luma(color) : 0.7 - 0.282 * luma(color));
        color = clamp(color, 0, 1);

        float y = luma(color);
        float3 lit = dark == 1
            ? 2.5 * (0.06 + 0.54 * y + 1.2 * (color - y))
            : 0.9 + 0.1 * y + 1.5 * (color - y);
        float line = depth < 1
            ? inside * clamp((1 - depth) / one + 0.5, 0, 1) * (1 - 0.7 * clamp(depth, 0, 1))
            : 0;
        color = mix(color, clamp(lit, 0, 1), line * abs(dot(way, float2(0.7071, 0.7071))));
        return half4(half3(color * inside), inside + shadow * (1 - inside));
    }
    """
