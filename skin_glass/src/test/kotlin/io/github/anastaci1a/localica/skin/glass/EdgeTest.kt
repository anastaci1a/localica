package io.github.anastaci1a.localica.skin.glass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeTest {
    @Test
    fun `a bar turns where iOS does and stays as it is in between`() {
        fun looks(own: Float, dark: Boolean, vararg pages: Float): String {
            var look = Look(veil = true, light = !dark)
            return pages.joinToString(" ") {
                look = look.next(it, own, dark, slow = true)
                (if (look.veil) "veil" else "shade") + if (look.light) "/light" else "/dark"
            }
        }

        // Of a white page the veil goes below .7 and comes above .9, the glass turns at .2 and .5.
        assertEquals(
            "veil/light shade/light shade/light shade/dark shade/dark shade/light veil/light",
            looks(own = 1f, dark = false, 0.75f, 0.65f, 0.25f, 0.15f, 0.45f, 0.85f, 0.95f),
        )
        // Of a black page the veil goes above .3 and comes below .1, the glass turns at .9 and .6.
        assertEquals(
            "veil/dark shade/dark shade/dark shade/light shade/light shade/dark veil/dark",
            looks(own = 0f, dark = true, 0.25f, 0.35f, 0.85f, 0.95f, 0.65f, 0.15f, 0.05f),
        )
    }

    @Test
    fun `the veil waits for a slow page, but goes over a fast one`() {
        val shade = Look(veil = false, light = true)
        val veil = Look(veil = true, light = true)
        assertEquals(shade, shade.next(brightness = 1f, own = 1f, dark = false, slow = false))
        assertEquals(veil, shade.next(brightness = 1f, own = 1f, dark = false, slow = true))
        assertEquals(shade, veil.next(brightness = 0.6f, own = 1f, dark = false, slow = false))
    }

    /** The title of a white page in a light app is 1 on the shade. */
    @Test
    fun `a page comes back with its last look, and turns on its spring alone`() {
        val clock = BroadcastFrameClock()
        var time = 0L
        fun Ground.runs(page: CoroutineScope, l: Float?, frames: Int, rests: Boolean = false) {
            page.run { hears(Color.White, l, rests, slow = true) }
            repeat(frames) {
                val before = words.dark
                time += 16_666_667
                clock.sendFrame(time)
                // At most 2 pi / 0.6 s / e, in the 17 ms that Compose makes of a frame.
                assertEquals(before, words.dark, 0.066f)
            }
        }
        fun Ground.comes() =
            CoroutineScope(Dispatchers.Unconfined + clock).also { it.run { returns() } }
        // Dark below it, a first measure that counts too little alone, and the end of the page.
        for ((l, look) in listOf(0.1f to 1f, 0.6f to 1f, 0.9f to 0f, null to 0f)) {
            val ground = Ground(Tone.Light, last = Tone.Dark)
            val first = ground.comes()
            assertEquals(0f, ground.words.dark)
            assertEquals(1f, ground.dark)
            ground.runs(first, l, frames = 5)
            assertTrue("$l", ground.words.dark < 0.5f)
            first.cancel()
            val second = ground.comes()
            assertEquals("$l", look, ground.words.dark)
            // Its color changed while it was covered.
            ground.runs(second, look, frames = 90, rests = true)
            assertEquals("$l", 1 - look, ground.words.dark, 1e-2f)
        }
    }

    @Test
    fun `the blur begins at a fifth of the edge and grows to all of it`() {
        val radii = floatArrayOf(0f, 0f, 0.375f, 0.8f, 1f)
        val found = listOf(0f, 0.2f, 0.5f, 0.84f, 1f).map(::blurred)
        assertArrayEquals(radii, found.toFloatArray(), 1e-6f)
    }

    @Test
    fun `the blur goes in 16 steps while the page gets fast`() {
        val read = mapOf(0f to 1f, 0.15f to 1f, 0.3f to 1f, 0.6f to 0f, 1f to 0f, 3f to 0f)
        assertEquals(read, read.mapValues { (speed) -> remains(speed) })
        // In the middle of each step, down from the one that ends at .3.
        val steps = List(16) { (15 - it) / 16f }
        assertEquals(steps, List(16) { remains(0.3f + (it + 0.5f) * 0.3f / 16) })
    }

    @Test
    fun `a finger that stops is still at its second touch`() {
        val ways = listOf(Offset.Zero, Offset(3f, 4f), Offset(3f, 4f), Offset.Zero, Offset.Zero)
        val speeds = ways.zipWithNext { before, new -> smooth(new, before).getDistance() }
        assertArrayEquals(floatArrayOf(1f, 5f, 4f, 0f), speeds.toFloatArray(), 1e-6f)
    }
}
