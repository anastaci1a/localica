package io.github.anastaci1a.localica.ui

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** OKLab lightness bounds per theme: dark/light art still reads as a quiet tile in both themes. */
internal object ArtworkTintTuning {
    const val DarkMinLightness = .32f
    const val DarkMaxLightness = .66f
    const val LightMinLightness = .52f
    const val LightMaxLightness = .86f
    const val MaxChroma = .13f
    /** Gray to tint, staggered by the loading wave's distance delay (#525). */
    const val CascadeMillis = 200
}

private fun lab(argb: Int) = BackdropGrade.labOf((argb shr 16 and 0xFF) / 255.0, (argb shr 8 and 0xFF) / 255.0, (argb and 0xFF) / 255.0)

/** Stored average (opaque ARGB) to the placeholder base: OKLCH lightness clamped per theme and
 * chroma capped, hue preserved. Pure; computed once per cell and colour, never per frame. */
internal fun placeholderTint(argb: Int, dark: Boolean): Int {
    val (lightness, labA, labB) = lab(argb)
    val (minL, maxL) = if (dark) ArtworkTintTuning.DarkMinLightness to ArtworkTintTuning.DarkMaxLightness
        else ArtworkTintTuning.LightMinLightness to ArtworkTintTuning.LightMaxLightness
    val chroma = hypot(labA, labB).coerceAtMost(ArtworkTintTuning.MaxChroma.toDouble())
    val hue = atan2(labB, labA)
    val rgb = BackdropGrade.fromLab(lightness.coerceIn(minL.toDouble(), maxL.toDouble()), chroma * cos(hue), chroma * sin(hue))
    fun channel(i: Int) = (BackdropGrade.delinear(rgb[i]) * 255).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
}

/** OKLab lightness of an opaque ARGB colour, for tests and tuning checks. */
internal fun oklabLightness(argb: Int): Float = lab(argb)[0].toFloat()
