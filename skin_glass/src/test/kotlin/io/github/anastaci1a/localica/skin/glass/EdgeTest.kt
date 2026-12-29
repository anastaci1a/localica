package io.github.anastaci1a.localica.skin.glass

import org.junit.Assert.assertEquals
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
}
