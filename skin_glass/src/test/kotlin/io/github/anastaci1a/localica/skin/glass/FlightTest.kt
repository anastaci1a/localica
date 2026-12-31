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

    /**
     * The zoom, the blur of both pieces and that of the menu alone, in 22 frames at 60 Hz. A spring
     * of Compose counts whole milliseconds.
     */
    private fun Flight.blurs(zoom: String, both: String, menu: String, turns: Boolean = false) {
        val frames =
            List(22) {
                if (turns && it == 6) close(100 * MILLIS, kick = 80f)
                checkNotNull(at((it + 1) * 1000 / 60 * MILLIS))
            }
        fun holds(expected: String, actual: (Moment) -> Float) =
            assertArrayEquals(
                expected.split(" ").map { it.toFloat() }.toFloatArray(),
                frames.map(actual).toFloatArray(),
                0.001f,
            )
        holds(zoom) { it.zoomed(this@FlightTest.menu.height) }
        holds(both) { SOFT * maxOf(it.zoom, 0f) }
        holds(menu) { SOFT * maxOf(1 - it.way, 0f) }
    }

    @Test
    fun `what lies on an opening menu is zoomed and blurred as in the twin`() {
        val flight = Flight(way = 0f, corner = 0.5f)
        flight.open(time = 0, round, kick = 80f)
        flight.blurs(
            zoom =
                "1.052 1.16 1.272 1.362 1.437 1.491 1.493 1.453 1.389 1.322 1.253 1.19 " +
                    "1.14 1.096 1.063 1.039 1.02 1.008 1 0.996 0.993 0.993",
            both =
                "0.335 1.038 1.763 2.348 2.837 3.187 3.203 2.939 2.526 2.092 1.64 1.234 " +
                    "0.907 0.625 0.406 0.251 0.132 0.052 0.003 0 0 0",
            menu =
                "3.857 3.481 2.985 2.482 1.959 1.484 1.095 0.751 0.478 0.28 0.125 0.018 0 " +
                    "0 0 0 0 0 0 0 0 0",
        )
    }

    @Test
    fun `what lies on a closing menu is zoomed and blurred as in the twin`() {
        val flight = Flight(way = 1f, round)
        flight.close(time = 0, kick = 80f)
        flight.blurs(
            zoom =
                "1.052 1.16 1.272 1.362 1.436 1.456 1.43 1.377 1.313 1.252 1.192 1.14 1.1 " +
                    "1.067 1.041 1.024 1.01 1.002 0.997 0.994 0.993 0.993",
            both =
                "0.335 1.038 1.763 2.348 2.831 2.96 2.792 2.447 2.031 1.635 1.247 0.911 " +
                    "0.651 0.432 0.266 0.153 0.068 0.013 0 0 0 0",
            menu =
                "0.075 0.285 0.582 0.906 1.272 1.64 1.973 2.304 2.606 2.859 3.096 3.298 " +
                    "3.46 3.604 3.721 3.81 3.885 3.942 3.983 4.014 4.036 4.049",
        )
    }

    @Test
    fun `what lies on a menu that turns round is zoomed and blurred as in the twin`() {
        val flight = Flight(way = 0f, corner = 0.5f)
        flight.open(time = 0, round, kick = 80f)
        flight.blurs(
            zoom =
                "1.052 1.16 1.272 1.362 1.437 1.491 1.52 1.547 1.567 1.582 1.592 1.562 " +
                    "1.499 1.417 1.333 1.259 1.19 1.134 1.091 1.057 1.032 1.016",
            both =
                "0.335 1.038 1.763 2.348 2.837 3.187 3.378 3.551 3.684 3.778 3.843 3.646 " +
                    "3.241 2.709 2.161 1.681 1.236 0.869 0.594 0.371 0.208 0.101",
            menu =
                "3.857 3.481 2.985 2.482 1.959 1.484 1.176 1.054 1.085 1.213 1.418 1.666 " +
                    "1.918 2.19 2.455 2.689 2.917 3.121 3.291 3.447 3.579 3.683",
            turns = true,
        )
    }
}
