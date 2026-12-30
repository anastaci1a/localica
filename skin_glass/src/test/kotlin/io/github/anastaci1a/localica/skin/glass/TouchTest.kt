package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.getVelocityFromNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import org.junit.Assert.assertEquals
import org.junit.Test

class TouchTest {
    @Test
    fun `glass follows a finger faster outside itself, and keeps its area`() {
        val size = Size(100f, 50f)
        val answer = swells(size).copy(lift = 0f)
        fun pulled(travel: Float, inside: Float) =
            answer.edges(size, Offset(-travel, 0f), Offset(-inside, 0f), 1f)
        // A quarter of 40 in 2000 while inside, and all of it beyond.
        assertEquals(-0.005f * 100, pulled(40f, 40f).center.x, 0.001f)
        assertEquals(-0.025f * 100, pulled(80f, 40f).center.x, 0.001f)
        assertEquals(0.025f * 100, pulled(80f, 40f).width, 0.001f)
        assertEquals(-0.025f * 50, pulled(80f, 40f).height, 0.001f)
    }

    /** The place and speed on this spring a frame of 1/120 s later. */
    private fun <T, V : AnimationVector> SpringSpec<T>.next(
        type: TwoWayConverter<T, V>,
        now: Pair<T, T>,
        goal: T,
    ): Pair<T, T> =
        TargetBasedAnimation(this, type, now.first, goal, now.second).run {
            getValueFromNanos(FRAME) to getVelocityFromNanos(FRAME)
        }

    /** The scales of a menu, and how far its pivot is, after a drag of 24 frames and a rest. */
    private fun dragged(by: Offset, frames: Int): List<Float> {
        val size = Size(250f, 300f)
        val answer = hangs(size)
        val menu = Hung(size.toRect(), Rect.Zero, middle = 437f)
        var fall = 0f to 0f
        var box = Rect.Zero to Rect.Zero
        var goal = Rect.Zero
        var travel = Offset.Zero
        for (frame in 1..frames) {
            fall = evens.next(Float.VectorConverter, fall, travel.y)
            box = answer.held.next(Rect.VectorConverter, box, goal)
            travel = by * minOf(frame / 24f, 1f)
            val inside = Offset(minOf(travel.x, size.width / 2), travel.y)
            val next = answer.edges(menu, travel, inside, 1f, fall.second)
            box = box.first to answer.pushed(box.second, goal, next, answer.held)
            goal = next
        }
        return box.first.run {
            listOf(1 + width / size.width, 1 + height / size.height, left, top)
        }
    }

    @Test
    fun `a menu stretches under a finger as in iOS`() {
        // Rows 10, 15 and 30 down, and 15 to the right. At another frame rate iOS itself is up to
        // 0.003 and 0.3 from them.
        val rows =
            listOf(
                dragged(Offset(0f, 100f), 20) to listOf(0.9898f, 1.0063f, 0f, 1.46f),
                dragged(Offset(0f, 100f), 30) to listOf(0.9861f, 1.0085f, 0f, 2.08f),
                dragged(Offset(0f, 100f), 60) to listOf(0.9984f, 1.0019f, 0f, 0.59f),
                dragged(Offset(185f, 0f), 30) to listOf(1.0149f, 0.9851f, 3.78f, 0f),
            )
        for ((ours, read) in rows) {
            for (scale in 0..1) assertEquals(read[scale], ours[scale], 0.001f)
            for (shift in 2..3) assertEquals(read[shift], ours[shift], 0.05f)
        }
    }
}

private const val FRAME = 1_000_000_000L / 120
