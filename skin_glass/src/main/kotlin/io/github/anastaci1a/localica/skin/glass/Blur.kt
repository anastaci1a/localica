package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.roundToIntSize

// The source of every value here is in docs/skin_glass.md.

/**
 * What blurs the part of a [picture] that is as large as [size]. Each pixel has a radius of its
 * own: [radius] where the [mask] is opaque, and none where it is empty. It is told how much of it
 * is there, works the blur out once, and gives what lays it over the picture, in as many clips as
 * one likes. That leaves the pixels without a radius as they are. A mask that ends has to do so
 * before [size] does, or the last row shows twice.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun CacheDrawScope.blur(
    size: Size,
    radius: Dp,
    mask: ShaderBrush,
    picture: DrawScope.() -> Unit,
): DrawScope.(Float) -> DrawScope.() -> Unit {
    val half = (size / 2f).roundToIntSize()
    val copy = obtainGraphicsLayer()
    copy.renderEffect =
        Blurs.program.run {
            setInputShader("mask", mask.createShader(size))
            setFloatUniform("radius", radius.toPx() / 2)
            setFloatUniform("size", half.width.toFloat(), half.height.toFloat())
            fun pass(across: Float): RenderEffect {
                setFloatUniform("next", across, 1 - across)
                return RenderEffect.createRuntimeShaderEffect(this, "picture")
            }
            RenderEffect.createChainEffect(pass(0f), pass(1f)).asComposeRenderEffect()
        }
    // Both hold pixels. Words drawn anew at half size would move to whole pixels of that. And
    // Android runs a program anew for each clip its layer is drawn in, so for each glass above. It
    // also cuts the first of the chain to that clip, so the copy is drawn once, and whole.
    val (whole, blurred) =
        List(2) {
            obtainGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }
        }
    val over: DrawScope.() -> Unit = { scale(scale = 2f, Offset.Zero) { drawLayer(blurred) } }
    return {
        whole.record(half * 2, picture)
        copy.record(half) { scale(scale = 0.5f, Offset.Zero) { drawLayer(whole) } }
        blurred.record(half) { drawLayer(copy) }
        blurred.alpha = it
        over
    }
}

/** Every blur sets the values of its own when it is made, and Android then copies them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Blurs {
    val program: RuntimeShader = program(BLUR)
}

/** Blurs a copy of half the size in one direction, in which the [next] pixel lies. */
private const val BLUR =
    """
    uniform shader picture;
    uniform shader mask;
    uniform float radius;
    uniform float2 size;
    uniform float2 next;

    float4 at(float2 pixel) {
        return picture.eval(clamp(pixel, float2(0.5), size - 0.5));
    }

    half4 drawn(float2 pixel) {
        float wide = radius * mask.eval(2 * pixel).a;
        if (wide == 0) return half4(0);
        float4 sum = at(pixel);
        float all = 1;
        for (float far = 1; far < 32; far++) {
            if (far > 3 * wide) break;
            float part = exp(-far * far / (2 * wide * wide));
            sum += part * (at(pixel - far * next) + at(pixel + far * next));
            all += 2 * part;
        }
        return half4(sum / all);
    }
    """
