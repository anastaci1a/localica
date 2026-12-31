package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp

// The source of every value here is in docs/skin_glass.md.

// The shorter sides between which the blur and the shadow change, and those for the edge light.
private const val LEAST = 48f
private const val LARGEST = 160f
private const val SPREADS_FROM = 166f
private const val SPREADS_TO = 201.3f

// What is left of a number that must be above 0.
private const val SOME = 0.01f

/**
 * The numbers of regular glass that follow from its shorter side. Each is that of glass without a
 * size, and for each side in [like] a share of what glass of that side has more. No glass, a side
 * of null, has 0 for each. All lengths are in dp.
 */
internal class Traits(private vararg val like: Pair<Float?, Float>) {
    /** How much glass it is, which its face goes with. */
    val face
        get() = number { 1f }.coerceAtLeast(0f)

    /** How many times as wide as on the smallest glass, above 0. */
    val blur
        get() = number {
            lerp(start = 1f, stop = 3f, grown(it, LEAST, LARGEST))
        }
            .coerceAtLeast(SOME)

    val shadow
        get() =
            number { lerp(start = 0.2f, stop = 0.36f, grown(it, LEAST, LARGEST)) } *
                number { lerp(start = 0.5f, stop = 0.25f, grown(it, LEAST, LARGEST)) }

    /** How high the inner bend is, and how far it goes. */
    val inner
        get() =
            Offset(
                number { part(it, of = 0.25f, most = 20f) },
                number { -part(it, of = 0.8f, most = 60f) },
            )

    val outer
        get() = Offset(number { part(it, of = 0.125f) }, number { part(it, of = 0.2f) })

    /** How far to each side a light of the edge goes, as an angle above 0. */
    val spread
        get() = number {
            lerp(start = 1.5707964f, stop = 2.7925268f, grown(it, SPREADS_FROM, SPREADS_TO))
        }
            .coerceAtLeast(SOME)

    /** What clear glass has its numbers from. */
    val least
        get() = number { it }

    private fun number(of: (least: Float) -> Float): Float {
        val none = of(0f)
        return like.fold(none) { all, (least, share) ->
            all + share * ((least?.let(of) ?: 0f) - none)
        }
    }
}

private fun part(side: Float, of: Float, most: Float = Float.MAX_VALUE) = minOf(of * side, most)

/** How far a [side] is from one length to another. */
private fun grown(side: Float, from: Float, to: Float) =
    ((side - from) / (to - from)).coerceIn(0f, 1f)
