package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp

// The source of every value here is in docs/skin_glass.md.

// The shorter sides between which the blur and the shadow change, and those for the edge light.
private const val LEAST = 48f
private const val LARGEST = 160f
private const val FLAT_LARGEST = 120f
private const val SPREADS_FROM = 166f
private const val SPREADS_TO = 201.3f

// What is left of an angle that must be above 0.
private const val SOME = 0.01f

/**
 * The numbers of regular glass that follow from its shorter side. Each is that of glass without a
 * size, and for each side in [like] a share of what glass of that side has more. No glass, a side
 * of null, has 0 for each. All lengths are in dp.
 */
internal open class Traits(private vararg val like: Pair<Float?, Float>) {
    /** How much glass it is, which its face goes with. */
    val face
        get() = number { 1f }.coerceAtLeast(0f)

    /** How strong its edge light is. */
    open val edge
        get() = face

    /** What iOS has as the radius of the blur of its [glaze]. */
    open fun blur(glaze: Glaze) = number { glaze.blur(grown(it, LEAST, LARGEST)) }

    open val shadow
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

    /** How far its face is that of glass on other glass. */
    open val flat = 0f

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

/**
 * What glass does to its page: it blurs it, with what iOS has as the radius from the [smallest] to
 * the [largest] glass, and makes it the colors of its [face], by how dark its tone is.
 */
internal class Glaze(
    private val smallest: Float = 1.3333334f,
    private val largest: Float = 4f,
    val face: (dark: Float) -> Tones,
) {
    fun blur(grown: Float) = lerp(smallest, largest, grown)
}

/** That of regular glass in the look Clear of iOS. */
internal val clearGlaze = Glaze { dark ->
    Tones(
        black = lerp(start = 0.5f, stop = 0.2f, dark),
        white = lerp(start = 1.03f, stop = 0.6f, dark),
        fill = 0.4f,
        screen = 0.97f,
    )
}

/** The same in the look Tinted. */
internal val tintedGlaze = Glaze { dark ->
    Tones(
        black = lerp(start = 0.25f, stop = 0.2f, dark),
        white = lerp(start = 1.03f, stop = 0.75f, dark),
        fill = lerp(start = 0.8f, stop = 0.6f, dark),
        colors = 2f,
        screen = 0.97f,
    )
}

/** That of glass on other glass, which is the same in both looks. */
internal val flatGlaze =
    Glaze(smallest = 4f, largest = 6f) { dark ->
        Tones(
            black = lerp(start = 0.2f, stop = 0.15f, dark),
            white = lerp(start = 0.95f, stop = 0.6f, dark),
            fill = lerp(start = 0.1f, stop = 0.4f, dark),
        )
    }

/**
 * What a face makes of black and of white, how strong it makes [colors], how much of that its
 * [fill] covers, and how bright a [screen] shows it.
 */
internal class Tones(
    val black: Float,
    val white: Float,
    val fill: Float,
    val colors: Float = 1f,
    val screen: Float = 1f,
) {
    /**
     * What a face that has [formed] so far makes of the page: by how much it multiplies its color,
     * what it adds, and how much of its brightness it takes away. No opacity goes beyond 1. The
     * source is in docs/glass_buttons.md.
     */
    fun face(formed: Float, dark: Float): FloatArray {
        val share = minOf(formed, 1f)
        val page = 1 - fill * share * share
        val square = share * formed * (1 - fill * share)
        val adds = square * black + (1 - page) * (1 - dark)
        val evens = square * (colors + black - white)
        val shown = lerp(start = 1f, screen, share)
        return floatArrayOf(shown * (page + square * (colors - 1)), shown * adds, shown * evens)
    }
}

/**
 * The numbers of regular glass of this [side] that is so far [flat], as iOS draws it on other
 * glass.
 */
internal class FlatTraits(private val side: Float, override val flat: Float) :
    Traits(side to 1 - flat) {
    override val edge = 1 - flat

    override fun blur(glaze: Glaze) =
        lerp(super.blur(glaze), flatGlaze.blur(grown(side, LEAST, FLAT_LARGEST)), flat)

    override val shadow
        get() = super.shadow * (1 - flat)
}

private fun part(side: Float, of: Float, most: Float = Float.MAX_VALUE) = minOf(of * side, most)

/** How far a [side] is from one length to another. */
private fun grown(side: Float, from: Float, to: Float) =
    ((side - from) / (to - from)).coerceIn(0f, 1f)
