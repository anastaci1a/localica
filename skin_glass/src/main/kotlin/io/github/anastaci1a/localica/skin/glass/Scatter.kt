package io.github.anastaci1a.localica.skin.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush

// The source of every value here is in docs/skin_glass.md.

/**
 * The program of this [text], in which `drawn` gives the color of a pixel, premultiplied. A copy
 * that another program scatters has no [end].
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun program(text: String, end: String = SCATTERED) = RuntimeShader(text + end)

/**
 * A [gradient] of Android that is see-through. Android scatters its colors, but not how much it
 * covers, so nothing of a black one. Below half of [fold] it comes again, from there up.
 */
internal fun scattered(gradient: Shader, fold: Float = Float.MAX_VALUE) =
    ShaderBrush(
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) gradient
        else
            Gradients.android.apply {
                setInputShader("gradient", gradient)
                setFloatUniform("fold", fold)
            }
    )

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Gradients {
    val android =
        program(
            """
            uniform shader gradient;
            uniform float fold;

            half4 drawn(float2 pixel) {
                return gradient.eval(float2(pixel.x, min(pixel.y, fold - pixel.y)));
            }
            """
        )
}

/**
 * What every program ends with. A screen rounds to 255 levels, and a soft gradient then shows them
 * as bands. So each pixel is moved by its own part of a level: in its color, or in how much it
 * covers. Less than half a level to either side leaves a color that is a level as it is.
 */
private const val SCATTERED =
    """
    half4 main(float2 pixel) {
        float4 color = drawn(pixel);
        float by = 0.0034 * (fract(dot(pixel, float2(0.753, 0.433))) - 0.5);
        return half4(color.a < 1
            ? color * (1 + by / max(color.a, 0.0001))
            : float4(color.rgb + by, 1));
    }
    """
