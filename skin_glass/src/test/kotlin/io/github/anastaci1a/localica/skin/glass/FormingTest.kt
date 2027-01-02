package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Shade
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
                Triple(0.5f, light, floatArrayOf(0.8865f, 0.197f, 0.09259f)),
                Triple(0.5f, dark, floatArrayOf(0.8865f, 0.0394f, 0.1182f)),
                Triple(1f, light, floatArrayOf(0.582f, 0.679f, 0.27354f)),
                Triple(1f, dark, floatArrayOf(0.582f, 0.1164f, 0.3492f)),
            )) assertArrayEquals(
            "$formed $tone",
            expected,
            clearGlaze.face(tone).face(formed, tone),
            1e-5f,
        )
    }

    @Test
    fun `black stays as far from white below a face as in iOS`() {
        for ((formed, light, dark) in
            listOf(
                Triple(0.25f, 0.95f, 0.94f),
                Triple(0.5f, 0.81f, 0.78f),
                Triple(0.75f, 0.59f, 0.54f),
            )) for ((tone, expected) in listOf(0f to light, 1f to dark)) {
            val (page, _, evens) = clearGlaze.face(tone).face(formed, tone)
            // The reading of iOS has no factor of 0.97.
            val apart = (page - evens) / lerp(start = 1f, stop = 0.97f, formed)
            assertEquals("$formed $tone", expected, apart, 0.005f)
        }
    }

    @Test
    fun `each look makes the colors of iOS of black, gray, white and teal`() {
        val pages = listOf(Color.Black, Color(0xff808080), Color.White, Color(0xff00968c))
        for ((glaze, tone, over) in
            listOf(
                Triple(clearGlaze, 0f, listOf(173, 213, 252, 141, 228, 223)),
                Triple(clearGlaze, 1f, listOf(30, 59, 89, 0, 76, 70)),
                Triple(tintedGlaze, 0f, listOf(210, 230, 249, 182, 241, 237)),
                Triple(tintedGlaze, 1f, listOf(20, 47, 74, 0, 70, 62)),
            )) {
            val (keeps, adds, evens) = glaze.face(tone).face(formed = 1f, tone)
            val made = pages.flatMap { page ->
                listOf(page.red, page.green, page.blue).map {
                    (keeps * it + adds - evens * luma(page.red, page.green, page.blue)) * 255
                }
            }
            for ((color, at) in over.zip(listOf(0, 3, 6, 9, 10, 11))) {
                assertEquals("$tone $at", color.toFloat(), made[at].coerceIn(0f, 255f), 1f)
            }
        }
    }

    @Test
    fun `glass on a sheet of glass blurs as wide as in iOS and has its fills`() {
        for ((side, blur) in listOf(28 to 4f, 44 to 4f, 84 to 5f, 120 to 6f, 200 to 6f)) {
            assertEquals("$side", blur, FlatTraits(side.toFloat(), 1f).blur(clearGlaze), 1e-5f)
        }
        val fills = listOf(0f to listOf(192f, 219f, 247f), 1f to listOf(31f, 39f, 48f))
        for ((tone, over) in fills) for ((page, fill) in listOf(0f, 0.5f, 1f).zip(over)) {
            // The reading has no factor of 0.97 here either.
            fun Tones.over(gray: Float): Float {
                val (keeps, adds, evens) = face(formed = 1f, tone)
                return (gray * (keeps - evens) + adds) / screen
            }
            val sheet = clearGlaze.face(tone).over(page)
            assertEquals("$tone $page", fill, 255 * flatGlaze.face(tone).over(sheet), 1f)
        }
    }

    @Test
    fun `a radius of iOS is as wide as its two halved pictures make it`() {
        // In dp, for the smallest glass and the largest.
        for ((density, small, large) in
            listOf(
                Triple(2f, 3.43f, 8.22f),
                Triple(2.625f, 2.9f, 8.03f),
                Triple(3f, 2.66f, 8.61f),
            )) {
            assertEquals("$density", small, wide(4 / 3f, density) / density, 0.005f)
            assertEquals("$density", large, wide(4f, density) / density, 0.005f)
        }
    }

    @Test
    fun `a tint comes as late as in iOS and never beyond its own opacity`() {
        val tint = Shade(Color.Red, Color.Blue.copy(alpha = 0.6f))
        for ((formed, share) in
            listOf(0.25f to 0.0625f, 0.5f to 0.25f, 0.75f to 0.5625f, 1f to 1f, 1.03f to 1f)) {
            val (light, dark) = tint * tinted(formed)
            // A color holds its opacity in 8 bits.
            assertEquals("$formed", share, light.alpha, 0.002f)
            assertEquals("$formed", share * 0.6f, dark.alpha, 0.002f)
        }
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
