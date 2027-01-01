package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** So many milliseconds pass from frame to frame. */
private const val STEP = 10

class PressedTest {
    /** How strong it is in each frame if a finger lands and lifts, by turns, in the frames [at]. */
    private fun strengths(pressed: Pressed, vararg at: Int): List<Float> = runBlocking {
        val clock = BroadcastFrameClock()
        val source = MutableInteractionSource()
        val strength = Animatable(0f)
        launch(Dispatchers.Unconfined + clock) { strength.follow(source, pressed) }
        val press = PressInteraction.Press(Offset.Zero)
        val all =
            List(200) { frame ->
                at.forEachIndexed { turn, then ->
                    val told = if (turn % 2 == 0) press else PressInteraction.Release(press)
                    if (then == frame) source.emit(told)
                }
                clock.sendFrame(frame * STEP * 1_000_000L)
                strength.value
            }
        coroutineContext.cancelChildren()
        all
    }

    @Test
    fun `a pill fades as in iOS, from the start of each way, whenever a finger lifts or lands`() {
        val curve = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
        fun way(frames: Int) = curve.transform(minOf(frames * STEP / 100f, 1f))
        for (lift in 0..12) for (again in lift..lift + 12) {
            val iOS =
                List(200) {
                    when {
                        it >= again -> way(it - again)
                        it >= lift -> 1 - way(it - lift)
                        else -> way(it)
                    }
                }
            val ours = strengths(alertPill, 0, lift, again)
            assertArrayEquals("$lift, $again", iOS.toFloatArray(), ours.toFloatArray(), 0.001f)
        }
    }

    @Test
    fun `any other press has come in full before it goes`() {
        for (pressed in listOf(row, glassRow, blockRow, onGlass, menuTitle)) {
            val held = strengths(pressed, 0)
            val full = held.indexOf(1f)
            for (lift in 0..full) {
                val ours = strengths(pressed, 0, lift)
                assertEquals(held.take(full + 1), ours.take(full + 1))
                assertEquals(0f, ours.last())
            }
        }
    }
}
