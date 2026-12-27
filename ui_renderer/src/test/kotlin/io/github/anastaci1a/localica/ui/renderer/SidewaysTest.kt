package io.github.anastaci1a.localica.ui.renderer

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SidewaysTest {
    @Test
    fun aValueWithStepsIsAlwaysTheNearestStep() {
        for (steps in 1..12) {
            val places = (0..steps).map { it / steps.toFloat() }
            assertEquals(places, places.map { stepped(it, steps) })
            for (value in (0..1000).map { it / 1000f }) {
                val step = stepped(value, steps)
                assertTrue("$value of $steps", step in places)
                assertTrue("$value of $steps", abs(step - value) <= 0.5001f / steps)
            }
        }
        assertEquals(0.3f, stepped(0.3f, 0))
    }
}
