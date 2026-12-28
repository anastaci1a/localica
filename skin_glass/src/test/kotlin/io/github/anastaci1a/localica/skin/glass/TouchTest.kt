package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
}
