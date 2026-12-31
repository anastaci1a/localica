package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormingTest {
    @Test
    fun `a face starts as the page and ends as that of glass that stands`() {
        val dark = 1f
        val light = 0f
        for ((formed, tone, expected) in
            listOf(
                Triple(0f, light, floatArrayOf(1f, 0f, 0f)),
                Triple(0f, dark, floatArrayOf(1f, 0f, 0f)),
                Triple(0.5f, light, floatArrayOf(0.788f, 0.2955f, 0.09259f)),
                Triple(0.5f, dark, floatArrayOf(0.788f, 0.0394f, 0.1182f)),
                Triple(1f, light, floatArrayOf(0.582f, 0.679f, 0.27354f)),
                Triple(1f, dark, floatArrayOf(0.582f, 0.1164f, 0.3492f)),
            )) assertArrayEquals("$formed $tone", expected, face(formed, tone), 1e-5f)
    }

    @Test
    fun `glass comes a fifth larger, but no side by more than 16 dp, and shrinks into place`() {
        val button = Size(width = 48f, height = 48f)
        val bar = Size(width = 200f, height = 48f)
        for ((size, still, expected) in
            listOf(
                Triple(button, 1f, floatArrayOf(-4.8f, -4.8f, 4.8f, 4.8f)),
                Triple(bar, 1f, floatArrayOf(-8f, -4.8f, 8f, 4.8f)),
                Triple(bar, 0.5f, floatArrayOf(-4f, -2.4f, 4f, 2.4f)),
                Triple(bar, 0f, floatArrayOf(0f, 0f, 0f, 0f)),
            )) {
            val seen = outside(size, larger = 1.2f, still, most = 16f)
            val edges = seen.run { floatArrayOf(left, top, right, bottom) }
            assertArrayEquals("$size $still", expected, edges, 1e-5f)
        }
    }

    @Test
    fun `a picture is halved until its blur is at most 4 wide, and no further`() {
        for (wide in 1..400) {
            val left = wide / 10f / (1 shl halvings(wide / 10f))
            assertTrue("$wide", left <= 4 && (left > 2 || halvings(wide / 10f) == 0))
        }
    }
}
