package io.github.anastaci1a.localica.ui.renderer

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Test

class SlidTest {
    @Test
    fun aThumbFollowsAFingerFromWhereItIsAndStaysOnItsWay() {
        for (start in (0..10).map { it / 10f }) {
            val places = (-40..40).map { slid(start, travel = it.toFloat(), width = 40f) }
            assertEquals(start, places[40])
            assertEquals(places.sorted(), places)
            assertEquals(0f to 1f, places.first() to places.last())
        }
    }

    @Test
    fun aSwitchFlipsAtATapOrOnItsOtherSide() {
        val either = listOf(true, false)
        val ways = (-60..60 step 2).flatMap { last -> (abs(last)..60 step 2).map { last to it } }
        for (selected in either) {
            for ((last, furthest) in ways) {
                val across = (if (selected) -last else last) >= 20
                val expected = if (furthest < 20) either else listOf(across, across)
                val flips = either.map { flips(selected, last * 1f, furthest * 1f, 40f, it) }
                assertEquals("$selected, $last of $furthest", expected, flips)
            }
        }
    }
}
