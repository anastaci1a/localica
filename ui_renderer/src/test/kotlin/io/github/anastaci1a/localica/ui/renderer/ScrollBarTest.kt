package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.unit.dp
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WINDOW = 700

/** What lies under the bars above and below it. */
private const val UNDER = 200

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

        fun length(): Int {
            val hidden = hidden().run { first + second }
            val each = WINDOW / (tops.lastIndex - hidden)
            return length(share(WINDOW + UNDER, hidden * each), WINDOW, 52)
        }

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
                    page.apply { offset = it }.run { place() * (WINDOW - length()) }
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
        /**
         * The [length] of the thumb, and where it starts [halfway] and at the [end], in a [view]
         * with so much room under the bars [above] and [below] the content of the [page].
         */
        fun check(
            view: Int,
            above: Int,
            below: Int,
            page: Int,
            length: Float,
            halfway: Float,
            end: Float,
        ) {
            val room = view - above - below - 6
            val whole = above + page + below
            val hidden = (whole - view).toFloat()
            val own = length(share(view, hidden), room, least = 36)
            assertEquals(length, own.toFloat(), 0.5f)
            val start = above + 3
            assertEquals(halfway, start + place(hidden / 2, hidden / 2) * (room - own), 0.5f)
            assertEquals(end, start + place(hidden, 0f) * (room - own), 0.5f)
            // Under a finger the page goes as much farther as it is longer than the thumb's room.
            val way = way(1f / (room - own), 1f, 0f, hidden)!!
            if (own > 36) assertEquals(whole / room.toFloat(), way, 0.02f)
        }
        check(874, 116, 83, 800, 585.3f, 160.8f, 202.7f)
        check(874, 116, 83, 1200, 418f, 244.5f, 370f)
        check(874, 116, 83, 2000, 266f, 320.5f, 522f)
        check(874, 116, 83, 5000, 112.3f, 397.5f, 675.7f)
        check(874, 116, 83, 20000, 36f, 435.5f, 752f)
        check(874, 0, 0, 1200, 632.3f, 120.7f, 238.7f)
        check(874, 0, 0, 20000, 38f, 418f, 833f)
        check(402, 0, 0, 800, 199f, 101.7f, 200f)
        check(402, 0, 0, 2000, 79.7f, 161f, 319.3f)
        check(402, 0, 0, 20000, 36f, 183f, 363f)
        // All elements went while the bar was still fading.
        assertEquals(36, length(Float.NaN, 669, least = 36))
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
