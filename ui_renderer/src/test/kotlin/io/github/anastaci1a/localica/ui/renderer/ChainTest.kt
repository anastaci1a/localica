package io.github.anastaci1a.localica.ui.renderer

import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ChainTest {
    private fun chain(vararg pages: Int, last: List<Passing> = emptyList()) =
        passing(last, pages.map { Screen(Id("$it"), "Page $it") })

    /** Lets the last page be [way] in. */
    private fun List<Passing>.on(way: Float) = also { runBlocking { it.last().way.snapTo(way) } }

    /** Where each page is, from back to front. */
    private fun List<Passing>.places() = map { it.shows.id.value.toInt() to it.at() }

    /** Goes through every three changes of a chain, with the pages on their way anywhere. */
    @Test
    fun eachPageIsThereOnceInItsOrderAndNoneInViewJumps() {
        fun orders(of: Set<Int>): List<List<Int>> =
            listOf(listOf(0)) + of.flatMap { last -> orders(of - last).map { it + last } }
        fun change(last: List<Passing>, left: Int) {
            val ways = last.map { it.way.value }
            for (way in listOf(0f, 0.5f, 1f)) for (pages in orders(setOf(1, 2, 3))) {
                runBlocking {
                    last.zip(ways) { page, was ->
                        page.way.snapTo(if (was == page.goal) was else way)
                    }
                }
                val now = chain(*pages.toIntArray(), last = last)
                val drawn = now.places().map { it.first }
                assertEquals(drawn.distinct(), drawn)
                assertEquals(pages, drawn.filter { it in pages })
                // Else docs/ui_renderer.md says that one can jump.
                val before = last.places().map { it.first }
                val inOrder = before.filter { it in pages } == pages.takeWhile { it in before }
                val under = last.take(last.indexOfLast { it.goal == 1f }).filter { it.goal == 0f }
                if (inOrder && under.places().none { it.first in pages }) {
                    val seen = last.drop(maxOf(0, last.indexOfLast { it.stands })).places()
                    val stay = seen.filter { it.second > 0f }
                    assertEquals(stay, now.places().filter { it in stay })
                }
                if (left > 1) change(now, left - 1)
            }
        }
        change(chain(0), 3)
    }

    @Test
    fun atRestTheLastPageLeavesFromWhateverIsDescribed() {
        val rest = chain(0, 1, 2, 3)
        assertEquals(listOf(0 to 2f, 3 to 1f), chain(0, last = rest).places())
        assertEquals(listOf(0 to 2f, 4 to 2f, 3 to 1f), chain(0, 4, last = rest).places())
        val gone = chain(0, 4, last = rest).on(0f)
        assertEquals(listOf(0 to 2f, 4 to 1f), chain(0, 4, last = gone).places())
    }

    @Test
    fun aPageDescribedWhileAnotherIsOnItsWayComesInFrontOfIt() {
        val half = chain(0, 1, last = chain(0)).on(0.5f)
        val both = listOf(0 to 1.5f, 1 to 0.5f, 2 to 0f)
        assertEquals(both, chain(0, 1, 2, last = half).places())
        val next = chain(0, 2, last = half)
        assertEquals(both, next.places())
        // The one that is gone goes on alone.
        assertEquals(listOf(0 to 1.5f, 1 to 0.5f, 2 to 0.5f), next.on(0.5f).places())
    }
}
