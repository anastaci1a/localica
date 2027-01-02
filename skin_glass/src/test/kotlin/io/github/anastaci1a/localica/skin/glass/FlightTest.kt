package io.github.anastaci1a.localica.skin.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.node.Ref
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The numbers are those of the twin that docs/glass_flight.md names, for a round button of 44 dp.
@RunWith(RobolectricTestRunner::class)
class FlightTest {
    private val pace =
        object : MotionDurationScale {
            override var scaleFactor = 1f
        }

    @OptIn(ExperimentalTestApi::class)
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(pace)

    private val menu = Size(width = 254f, height = 238f)
    private val button = Rect(left = 201f, top = 1f, right = 245f, bottom = 45f)
    private val round = 26 / menu.width
    private val opens = lens(menu, density = 1f)
    private val closes = lens(button.size, density = 1f)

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
        flight.open(time = 0, round, kick = 80f, opens)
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
        flight.close(time = 0, kick = 80f, closes)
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
        flight.open(time = 0, round, kick = 80f, opens)
        flight.close(100 * MILLIS, kick = 80f, closes)
        flight.goes(150, "153.03 150.36 191.09 182.32 91.16", "205.51 37.86 19.95 19.95 9.97", "20")
        flight.goes(300, "201.91 55.5 72.97 71.96 35.98", "217.73 12.26 36.75 36.75 18.38", "9.29")
        flight.open(500 * MILLIS, round, kick = 80f, opens)
        flight.goes(
            550,
            "199.57 62.64 78.63 77.42 38.71",
            "217.14 28.59 35.95 35.95 17.97",
            "18.82",
        )
        flight.goes(700, "127.49 141.91 252.83 236.98 82.48", "199.12 46.96 11.17 11.17 5.58", "20")
    }

    /** The numbers are worked out apart from the code, for a menu below a row of a page. */
    @Test
    fun `a menu grows from a pill behind its row, turns round on the way and ends there`() {
        val flight = Flight(way = 0f, corner = 0f)
        fun goes(at: Int, expected: String) {
            val now = checkNotNull(flight.at(at * MILLIS))
            val row = Rect(Offset(0f, -56f), Size(370f, 48f))
            val piece = now.held(Size(250f, 200f), row, round = 32f)
            val box = piece.box.run { listOf(center.x, center.y, width, height) }
            assertArrayEquals(
                "at $at ms",
                expected.split(" ").map { it.toFloat() }.toFloatArray(),
                (box + piece.corner + now.lifted * 100).toFloatArray(),
                0.1f,
            )
        }
        flight.hold(time = 0, open = true)
        goes(0, "185 -32 80 19.2 9.6 0")
        goes(50, "166.35 9.03 126.42 55.87 15.54 21.95")
        flight.hold(100 * MILLIS, open = false)
        goes(100, "142.71 61.03 193.57 127.64 24.39 60.19")
        goes(150, "148.31 48.71 176.82 108.08 22.16 56.15")
        goes(600, "185 -32 80 19.2 9.6 0")
    }

    /**
     * 22 frames at 60 Hz of a flight that may turn round at 100 ms. A spring of Compose counts
     * whole milliseconds.
     */
    private fun Flight.frames(turn: Flight.() -> Unit = {}) =
        List(22) {
            if (it == 6) turn()
            checkNotNull(at((it + 1) * 1000 / 60 * MILLIS))
        }

    private fun List<Moment>.hold(
        expected: String,
        near: Float = 0.001f,
        actual: (Moment) -> Float,
    ) =
        assertArrayEquals(
            expected.split(" ").map { it.toFloat() }.toFloatArray(),
            map(actual).toFloatArray(),
            near,
        )

    /** The zoom, the blur of both pieces and that of the menu alone. */
    private fun List<Moment>.blurs(zoom: String, both: String, menu: String) {
        hold(zoom) { it.zoomed(this@FlightTest.menu.height) }
        hold(both) { SOFT * maxOf(it.zoom, 0f) }
        hold(menu) { SOFT * maxOf(1 - it.way, 0f) }
    }

    @Test
    fun `what lies on an opening menu is zoomed and blurred as in the twin`() {
        val flight = Flight(way = 0f, corner = 0.5f)
        flight.open(time = 0, round, kick = 80f, opens)
        flight
            .frames()
            .blurs(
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
        flight.close(time = 0, kick = 80f, closes)
        flight
            .frames()
            .blurs(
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
        flight.open(time = 0, round, kick = 80f, opens)
        flight
            .frames { close(100 * MILLIS, kick = 80f, closes) }
            .blurs(
                zoom =
                    "1.052 1.16 1.272 1.362 1.437 1.491 1.52 1.547 1.567 1.582 1.592 1.562 " +
                        "1.499 1.417 1.333 1.259 1.19 1.134 1.091 1.057 1.032 1.016",
                both =
                    "0.335 1.038 1.763 2.348 2.837 3.187 3.378 3.551 3.684 3.778 3.843 3.646 " +
                        "3.241 2.709 2.161 1.681 1.236 0.869 0.594 0.371 0.208 0.101",
                menu =
                    "3.857 3.481 2.985 2.482 1.959 1.484 1.176 1.054 1.085 1.213 1.418 1.666 " +
                        "1.918 2.19 2.455 2.689 2.917 3.121 3.291 3.447 3.579 3.683",
            )
    }

    /** How high the lens is and how far it goes, in the same frames. In the twin 0 is -0.001. */
    private fun List<Moment>.bend(high: String, far: String) {
        hold(high) { it.high }
        hold(far, near = 0.002f) { it.far }
    }

    @Test
    fun `the lens over a flight comes and goes as in the twin`() {
        val out = Flight(way = 0f, corner = 0.5f, high = 20f)
        out.open(time = 0, round, kick = 80f, opens)
        out.frames()
            .bend(
                high =
                    "21.834 26.664 33.038 39.51 46.222 52.189 54.253 52.923 49.455 45.163 " +
                        "40.158 35.124 30.598 26.159 22.17 18.848 15.766 13.118 10.987 9.064 " +
                        "7.451 6.178",
                far =
                    "-2.548 -9.258 -18.111 -27.103 -36.425 -44.762 -48.602 -48.703 -46.307 " +
                        "-42.777 -38.385 -33.808 -29.606 -25.426 -21.63 -18.443 -15.47 -12.902 " +
                        "-10.827 -8.948 -7.368 -6.117",
            )
        val back = Flight(way = 1f, round)
        back.close(time = 0, kick = 80f, closes)
        back
            .frames()
            .bend(
                high =
                    "0.249 0.941 1.92 2.991 4.176 4.6 4.361 3.812 3.172 2.589 2.04 1.578 1.224 " +
                        "0.924 0.691 0.523 0.386 0.283 0.211 0.153 0.111 0.082",
                far =
                    "-0.25 -0.942 -1.92 -2.992 -4.177 -4.601 -4.362 -3.813 -3.173 -2.59 -2.041 " +
                        "-1.579 -1.225 -0.925 -0.692 -0.523 -0.387 -0.284 -0.212 -0.154 -0.112 " +
                        "-0.083",
            )
    }

    @Test
    fun `the lens over a flight that turns round is as in the twin`() {
        val back = Flight(way = 0f, corner = 0.5f, high = 20f)
        back.open(time = 0, round, kick = 80f, opens)
        back
            .frames { close(100 * MILLIS, kick = 80f, closes) }
            .bend(
                high =
                    "21.834 26.664 33.038 39.51 46.222 52.189 55.046 55.581 54.265 51.872 " +
                        "48.497 42.855 36.329 29.451 23.282 18.343 14.038 10.618 8.094 6.019 " +
                        "4.447 3.326",
                far =
                    "-2.548 -9.258 -18.111 -27.103 -36.425 -44.762 -49.474 -51.63 -51.616 " +
                        "-50.194 -47.616 -42.475 -36.209 -29.475 -23.371 -18.453 -14.148 " +
                        "-10.717 -8.179 -6.089 -4.502 -3.37",
            )
    }

    /** A flight that begins so and turns round at each of these times in ms. */
    private fun flight(open: Boolean, turns: List<Int> = emptyList()): Flight {
        val flight = if (open) Flight(way = 0f, corner = 0.5f, high = 20f) else Flight(1f, round)
        for ((index, at) in (listOf(0) + turns).withIndex()) if (open == (index % 2 == 0))
            flight.open(at * MILLIS, round, kick = 80f, opens)
        else flight.close(at * MILLIS, kick = 80f, closes)
        return flight
    }

    private fun Traits.numbers() =
        listOf(blur(clearGlaze), inner.y, inner.x, outer.y, outer.x, shadow, spread)

    /** Of a menu of 250 dp and a button of 48, which the reading has. */
    private fun Flight.traits(at: Int) =
        checkNotNull(at(at * MILLIS)).glass(Size(250f, 300f), Size(48f, 48f), 1f).numbers()

    /**
     * Holds the glass at these [frames] to a row of the reading for each number. The reading has
     * three digits, and its frames are up to a third of a millisecond beside ours.
     */
    private fun Flight.reads(rows: String) {
        val actual = frames.map { traits(it) }
        val near = listOf(0.015f, 0.2f, 0.1f, 0.2f, 0.15f, 0.0015f, 0.01f)
        for ((index, row) in rows.trim().lines().withIndex()) {
            val read = row.trim().split(" ").map { it.toFloat() }
            // The reading has the opacity of the shadow, with which its fill gets darker.
            val expected = if (index == 5) read.map { it * (0.52f - 0.64f * it) } else read
            for ((at, time) in frames.withIndex()) assertEquals(
                "$index at $time ms",
                expected[at],
                actual[at][index],
                near[index],
            )
        }
    }

    // Frames 0 to 8 at 60 Hz, then 200 and 400 ms. Frame 6 is 100 ms.
    private val frames = listOf(0, 17, 33, 50, 67, 83, 100, 117, 133, 200, 400)

    @Test
    fun `the glass of an opening menu is that of iOS`() {
        flight(open = true)
            .reads(
                """
                1.33 1.44 1.68 2.01 2.36 2.7 3.01 3.28 3.5 3.99 4.01
                0 -2.31 -7.91 -15.2 -23.1 -30.8 -37.7 -43.8 -48.8 -59.7 -60.3
                0 0.77 2.64 5.07 7.7 10.3 12.6 14.6 16.3 19.9 20.1
                0 1.92 6.59 12.7 19.2 25.6 31.5 36.5 40.7 49.8 50.3
                0 1.2 4.12 7.93 12 16 19.7 22.8 25.4 31.1 31.4
                0.5 0.49 0.47 0.44 0.4 0.37 0.34 0.32 0.3 0.25 0.25
                1.57 1.62 1.73 1.88 2.04 2.2 2.34 2.46 2.56 2.79 2.8
                """
            )
    }

    @Test
    fun `the glass of a closing menu is that of iOS`() {
        flight(open = false)
            .reads(
                """
                1.33 1.33 1.33 1.33 1.33 1.33 1.33 1.33 1.33 1.33 1.33
                0 -0.78 -2.79 -5.58 -8.84 -12.3 -15.7 -19.1 -22.2 -31.7 -39
                0 0.24 0.87 1.75 2.76 3.84 4.92 5.96 6.93 9.9 12.2
                0 0.2 0.7 1.4 2.21 3.07 3.94 4.77 5.54 7.92 9.74
                0 0.12 0.44 0.87 1.38 1.92 2.46 2.98 3.47 4.95 6.09
                0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5
                1.57 1.57 1.57 1.57 1.57 1.57 1.57 1.57 1.57 1.57 1.57
                """
            )
    }

    @Test
    fun `a flight has no glass at a button without glass`() {
        for ((open, at) in listOf(true to 0, false to 1000)) {
            val now = checkNotNull(flight(open).at(at * MILLIS))
            now.glass(menu, button = null, density = 1f).run {
                assertEquals("$open", 0f, face + shadow + inner.y + outer.y, 0.01f)
            }
        }
    }

    @Test
    fun `no number of the glass or the lens jumps when a menu turns round`() {
        val full = Traits(250f to 1f).numbers() + listOf(1f, opens, opens)
        fun Flight.numbers(at: Int): FloatArray {
            val lens = checkNotNull(at(at * MILLIS)).run { listOf(asButton, high, far) }
            return (traits(at) + lens).zip(full) { now, most -> now / abs(most) }.toFloatArray()
        }
        for (open in listOf(true, false)) for (turn in listOf(50, 100, 250)) {
            for (turns in listOf(listOf(turn), listOf(turn, turn + 30))) {
                // As if it had not turned, but for what a spring moves in the first millisecond.
                val at = turns.last() + 1
                val expected = flight(open, turns.dropLast(1)).numbers(at)
                assertArrayEquals("$turns", expected, flight(open, turns).numbers(at), 0.001f)
            }
        }
    }

    @Test
    fun `a menu stands at once if the phone stops its animations on the way`() {
        var goal by mutableFloatStateOf(0f)
        val flying = Ref<Flying>()
        compose.setContent {
            val way = Way(other = { button }, goal = { goal })
            Box(Modifier.size(200.dp).then(Flies(flying, RectangleShape, way, Source())))
        }
        compose.mainClock.autoAdvance = false
        for ((speed, flies) in listOf(1f to true, 0f to false)) {
            pace.scaleFactor = speed
            goal = 1 - goal
            repeat(5) {
                compose.waitForIdle()
                compose.mainClock.advanceTimeByFrame()
            }
            assertEquals(flies, flying.value!!.moment != null)
        }
    }
}
