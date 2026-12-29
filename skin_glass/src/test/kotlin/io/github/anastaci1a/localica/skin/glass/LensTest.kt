package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LensTest {
    @Test
    fun `a finger keeps the time of the clock, and only animations off stops both`() {
        for (phone in listOf(0.5f, 1f, 3f)) {
            assertEquals(1f, Pace(held = true, phone).scaleFactor)
            assertEquals(phone, Pace(held = false, phone).scaleFactor)
        }
        for (held in listOf(true, false)) assertEquals(0f, Pace(held, phone = 0f).scaleFactor)
    }

    // The table of "A quick tap on a switch" in the model: the milliseconds, then the size, the way
    // in percent, the bend, the blur and the pill. The finger lifts after 70 ms.
    @Test
    fun `a tap on a switch runs as the model computes it`() {
        val rows =
            listOf(
                floatArrayOf(60f, 47.7f, 31.3f, 0f, 29f, 2.9f, 0.49f),
                floatArrayOf(120f, 57.7f, 38.1f, 28f, 9.6f, 0.1f, 0.01f),
                floatArrayOf(170f, 59.7f, 39.5f, 62f, 5.7f, 0f, 0f),
                floatArrayOf(250f, 56.1f, 37f, 89f, 12.7f, 0.5f, 0.09f),
                floatArrayOf(350f, 43.7f, 28.6f, 98f, 37f, 4.1f, 0.68f),
                floatArrayOf(470f, 36.7f, 23.8f, 100f, 50f, 6f, 1f),
            )
        val clock = BroadcastFrameClock()
        runBlocking(clock) {
            val lift = Animatable(0f)
            val way = Animatable(0f)
            fun starts(act: suspend () -> Unit) =
                launch(start = CoroutineStart.UNDISPATCHED) { act() }
            for (now in 0..470) {
                if (now == 0) starts { lift.turn(true, thumbFeel) }
                if (now == 70) starts { way.animateTo(1f, GlassSkin.motion.cross()) }
                if (now == SHORTEST) starts { lift.turn(false, thumbFeel) }
                clock.sendFrame(now * 1_000_000L)
                yield()
                val row = rows.find { it[0] == now.toFloat() } ?: continue
                val up = lift.value
                val (wide, high) = lerp(GlassSkin.spacing.thumb, ofSwitch.large, up)
                val clear = ofSwitch.clear(high.value, up)
                val bend = (clear.far * high.value).coerceAtMost(50f)
                val blur = (clear.blur * SOFTENS).coerceIn(0f, 6f)
                val pill = (1 - up).coerceIn(0f, 1f)
                val seen =
                    floatArrayOf(row[0], wide.value, high.value, 100 * way.value, bend, blur, pill)
                assertArrayEquals(row, seen, 0.2f)
            }
            coroutineContext.cancelChildren()
        }
    }
}
