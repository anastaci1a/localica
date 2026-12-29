package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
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

    @Test
    fun theColorEndsWithTheThumbAndAtBothEndsWithTheTrack() {
        fun insets(past: Dp) =
            listOf(0, 1, 2, 50, 98, 100).map { inset(past, it / 100f).value.roundToInt() }
        assertEquals(listOf(0, 10, 20, 20, 20, 0), insets(20.dp))
        assertEquals(List(6) { 0 }, insets(0.dp))
    }
}
