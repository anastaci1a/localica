package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// The numbers are those of the twin that docs/glass_flight.md names, for a round button of 44 dp.
class FlightTest {
    private val menu = Size(width = 254f, height = 238f)
    private val button = Rect(left = 201f, top = 1f, right = 245f, bottom = 45f)
    private val round = 26 / menu.width

    @Test
    fun `a menu is kicked away from its button, and further if it is high`() {
        val low = button.translate(0f, menu.height - 46)
        assertEquals(80f, kick(menu, button, density = 1f))
        assertEquals(-80f, kick(menu, low, density = 1f))
        assertEquals(40f, kick(menu, button, density = 2f))
    }

    /** The middle, the size and the corner of the menu and of the button, and then the melt. */
    private fun Flight.goes(at: Int, menu: String, button: String, melt: String) {
        val now = checkNotNull(at(at * MILLIS)) { "It has ended at $at ms" }
        val pieces =
            listOf(
                now.menu(this@FlightTest.menu, this@FlightTest.button, density = 1f),
                now.button(this@FlightTest.menu, this@FlightTest.button, round = 22f, 1f),
            )
        val actual = pieces.flatMap {
            it.box.run { listOf(center.x, center.y, width, height, it.corner) }
        }
        val expected = "$menu $button $melt".split(" ").map { it.toFloat() }
        assertArrayEquals(
            "at $at ms",
            expected.toFloatArray(),
            (actual + now.melt).toFloatArray(),
            0.03f,
        )
    }

    @Test
    fun `a menu leaves its button as in the twin`() {
        val flight = Flight(way = 0f, corner = 0.5f)
        flight.open(time = 0, round, kick = 80f)
        flight.goes(50, "198.65 64.06 80.85 79.56 39.78", "216.91 29.09 35.63 35.63 17.81", "18.77")
        flight.goes(100, "162.61 130.67 167.95 161.29 80.65", "207.9 38.1 23.24 23.24 11.62", "20")
        flight.goes(200, "127.43 141.96 252.95 237.09 82.51", "199.11 46.89 11.15 11.15 5.57", "20")
        flight.goes(
            400,
            "126.52 117.83 255.16 239.01 22.18",
            "198.88 47.12 10.83 10.83 5.42",
            "5.22",
        )
        flight.goes(800, "127 119 254 238 26.01", "199 47 11 11 5.5", "0")
        assertNull(flight.at(1200 * MILLIS))
    }

    @Test
    fun `a menu goes back into its button as in the twin`() {
        val flight = Flight(way = 1f, round)
        flight.close(time = 0, kick = 80f)
        flight.goes(50, "140.96 150.55 220.26 208.4 35.28", "202.49 41.42 15.8 15.8 7.9", "18.77")
        flight.goes(
            100,
            "166.35 125.71 158.9 152.99 42.17",
            "208.84 28.02 24.53 24.53 12.26",
            "19.29",
        )
        flight.goes(200, "206.16 50.89 62.69 62 26.97", "218.79 10.56 38.21 38.21 19.11", "9.42")
        flight.goes(400, "224.45 21.64 18.5 18.52 9.25", "223.36 21.05 44.5 44.5 22.25", "0.98")
        flight.goes(800, "222.98 23.02 22.05 22.05 11.02", "222.99 23.03 43.99 43.99 22", "0")
        assertNull(flight.at(1300 * MILLIS))
    }

    @Test
    fun `a menu that turns round goes on from where it is and as fast`() {
        val flight = Flight(way = 0f, corner = 0.5f)
        flight.open(time = 0, round, kick = 80f)
        flight.close(100 * MILLIS, kick = 80f)
        flight.goes(150, "153.03 150.36 191.09 182.32 91.16", "205.51 37.86 19.95 19.95 9.97", "20")
        flight.goes(300, "201.91 55.5 72.97 71.96 35.98", "217.73 12.26 36.75 36.75 18.38", "9.29")
        flight.open(500 * MILLIS, round, kick = 80f)
        flight.goes(
            550,
            "199.57 62.64 78.63 77.42 38.71",
            "217.14 28.59 35.95 35.95 17.97",
            "18.82",
        )
        flight.goes(700, "127.49 141.91 252.83 236.98 82.48", "199.12 46.96 11.17 11.17 5.58", "20")
    }
}
