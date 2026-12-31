package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.FloatAnimationSpec
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

// The source of every value here is in docs/skin_glass.md.

// How fast the way back is over, for each millisecond.
private const val ENDS = 0.01005f

// The speed goes on as that of a flight: so much of it is left after each millisecond, and so many
// times its way in one is still to come.
private const val KEPT = 0.998f
private const val WAY = 499

// It is there when it is so near, in dp, and so slow, in dp a second.
private const val NEAR = 0.5f
internal const val STILL = 10f

// In milliseconds.
private const val SECOND = 1000

/**
 * The way back of a page from past its end, in dp. It takes over all of the speed, so it may go
 * further first, or through the end.
 */
internal object Bounce : FloatAnimationSpec {
    override fun getValueFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        val time = playTimeNanos / MILLIS.toFloat()
        val flown = WAY * (1 - KEPT.pow(time)) * initialVelocity / SECOND
        return targetValue + exp(-ENDS * time) * (initialValue - targetValue + flown)
    }

    override fun getVelocityFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        val time = playTimeNanos / MILLIS.toFloat()
        val left = getValueFromNanos(playTimeNanos, initialValue, targetValue, initialVelocity)
        val flies = -WAY * ln(KEPT) * KEPT.pow(time) * initialVelocity
        return exp(-ENDS * time) * flies - ENDS * SECOND * (left - targetValue)
    }

    override fun getDurationNanos(
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Long =
        generateSequence(0L) { it + MILLIS }
            .first {
                val at = getValueFromNanos(it, initialValue, targetValue, initialVelocity)
                val speed = getVelocityFromNanos(it, initialValue, targetValue, initialVelocity)
                abs(at - targetValue) < NEAR && abs(speed) < STILL
            }
}
