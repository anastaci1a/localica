package io.github.anastaci1a.localica.skin.glass

import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Test

// The numbers are those of the reading of iOS that docs/skin_glass.md names.
class BounceTest {
    /** The places after the times in ms, from a [start] in dp and a [speed] in dp in a ms. */
    private fun assertGoes(start: Float, speed: Float, vararg places: Pair<Int, Float>) {
        for ((time, place) in places) {
            val now = Bounce.getValueFromNanos(time * MILLIS, start, 0f, speed * 1000)
            assertEquals("at $time ms", place, now, 0.06f)
        }
    }

    @Test
    fun `a page comes back from past its end as in iOS`() {
        assertGoes(
            start = 100f,
            speed = 0f,
            16 to 85.15f,
            33 to 71.77f,
            50 to 60.5f,
            75 to 47.06f,
            100 to 36.6f,
            150 to 22.15f,
            200 to 13.4f,
            300 to 4.9f,
            400 to 1.8f,
            500 to 0.66f,
        )
        // It is there with the first frame after its time, which was read at 533 ms.
        assertEquals(32.0, ceil(Bounce.getDurationNanos(100f, 0f, 0f) * 60 / 1e9), 0.0)
    }

    @Test
    fun `a fling goes past the end and comes back as in iOS`() {
        assertGoes(
            start = 0f,
            speed = 1f,
            10 to 8.94f,
            20 to 16.02f,
            40 to 25.69f,
            60 to 30.9f,
            91 to 33.3f,
            120 to 31.91f,
            160 to 27.39f,
            240 to 17.06f,
            320 to 9.47f,
            480 to 2.48f,
        )
        assertGoes(100f, 1f, 50 to 89.3f, 100 to 69.7f, 200 to 35.5f, 400 to 6.7f)
    }

    @Test
    fun `its speed is that of its way`() {
        for (time in 1L..500L) {
            val (before, after) =
                listOf(-1, 1).map { Bounce.getValueFromNanos((time + it) * MILLIS, 50f, 0f, 900f) }
            val speed = Bounce.getVelocityFromNanos(time * MILLIS, 50f, 0f, 900f)
            assertEquals("at $time ms", (after - before) * 500, speed, 0.5f)
        }
    }
}
