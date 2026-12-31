package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.unit.dp
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WINDOW = 700

class ScrollBarTest {
    /** A page of elements as high as [heights] say, scrolled to [offset]. */
    private class Page(heights: List<Int>, var offset: Int) {
        private val tops = heights.runningFold(0, Int::plus)
        val end = tops.last() - WINDOW

        fun hidden(): Pair<Float, Float> {
            val first = tops.indexOfLast { it <= offset }
            val last = tops.indexOfFirst { it >= offset + WINDOW }
            val spans = (first until last).map { tops[it] - offset..tops[it + 1] - offset }
            val below = tops.lastIndex - above(WINDOW, first, spans)
            return above(0, first, spans) to below
        }

        fun place() = hidden().let { (above, below) -> place(above, below) }

        /** Goes [way] elements on, as if each was as high as the first one in view. */
        fun go(way: Float) {
            val first = tops.indexOfLast { it <= offset }
            val height = tops[first + 1] - tops[first]
            offset = (offset + Math.round(way * height)).coerceIn(0, end)
        }
    }

    private val random = Random(1)
    // From hardly taller than the window to many times as tall.
    private val pages =
        (1..40)
            .map { List(random.nextInt(4, 80)) { random.nextInt(48, 400) } + WINDOW / 2 }
            .filter { it.sum() > WINDOW }

    @Test
    fun theThumbMovesWithThePageAndNeverJumps() {
        for (heights in pages) {
            val page = Page(heights, 0)
            val places = (0..page.end).map { page.apply { offset = it }.place() }
            assertEquals(0f to 1f, places.first() to places.last())
            for ((one, next) in places.zipWithNext()) assertTrue(next > one)
            val tops =
                (0..page.end).map {
                    val (above, below) = page.apply { offset = it }.hidden()
                    place(above, below) * (WINDOW - length(above + below, heights.size, WINDOW, 52))
                }
            for ((one, next) in tops.zipWithNext()) assertEquals(one, next, 3f)
        }
    }

    @Test
    fun aThumbOfOneHeightHasNoRoomBesideItWhileItGrows() {
        for (step in 0..10_000) assertEquals(0.dp, beside(36.dp, 36.dp, grown = step / 10_000f))
        assertEquals(listOf(4.dp, 0.dp), listOf(0f, 1f).map { beside(44.dp, 52.dp, it) })
    }

    @Test
    fun theThumbHasTheLengthAndThePlacesOfIos() {
        /** The [length] of the thumb, and where it starts [halfway] and at the [end]. */
        fun check(window: Int, page: Int, length: Float, halfway: Float, end: Float) {
            val room = window - 6
            val hidden = (page - window).toFloat()
            val own = length(hidden, page, room, least = 36)
            assertEquals(length, own.toFloat(), 1f)
            assertEquals(halfway, 3 + place(hidden / 2, hidden / 2) * (room - own), 1f)
            assertEquals(end, 3 + place(hidden, 0f) * (room - own), 1f)
            // Under a finger the page goes as much farther as it is longer than the thumb's room.
            val way = way(1f / (room - own), 1f, 0f, hidden)!!
            if (own > 36) assertEquals(page / room.toFloat(), way, 0.1f)
        }
        check(874, 1200, 632.3f, 120.7f, 238.7f)
        check(874, 20000, 38f, 418f, 833f)
        check(402, 800, 199f, 101.7f, 200f)
        check(402, 2000, 79.7f, 161f, 319.3f)
        check(402, 20000, 36f, 183f, 363f)
    }

    @Test
    fun aDragNeverRunsBack() {
        // The finger is past the end, and elements came there.
        assertEquals(null, way(1.1f, -0.1f, 90f, 900f))
        for (heights in pages) {
            val page = Page(heights, 0)
            var place = 0f
            for (step in
                List(60) { 0.05f * random.nextFloat() } +
                    1f +
                    List(60) { -0.05f * random.nextFloat() } +
                    -1f) {
                val before = page.offset
                place = (place + step).coerceIn(0f, 1f)
                val (above, below) = page.hidden()
                page.go(way(place, step, above, below) ?: 0f)
                assertTrue((page.offset - before) * step >= 0)
            }
        }
    }
}
