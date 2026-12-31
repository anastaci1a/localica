package io.github.anastaci1a.localica.ui.renderer

import org.junit.Assert.assertEquals
import org.junit.Test

class SlideTest {
    @Test
    fun whatIsPastItsEndFollowsAsInIosAndTellsTheWayOfTheFinger() {
        val ways = listOf(10, 20, 40, 80, 120, 160, 240, 320, 480, 640)
        // The reading of iOS 26 for windows of these heights.
        val places =
            mapOf(
                874f to
                    listOf(5.47, 10.86, 21.46, 41.89, 61.37, 79.95, 114.68, 146.5, 202.76, 250.94),
                402f to
                    listOf(5.43, 10.71, 20.86, 39.66, 56.69, 72.2, 99.37, 122.41, 159.35, 187.67),
            )
        for ((height, expected) in places) for ((way, place) in ways zip expected) {
            for (side in listOf(-1f, 1f)) {
                val by = followed(side * way, height)
                assertEquals(place * side, by.toDouble(), 0.01)
                assertEquals(side * way, led(by, height), 0.01f)
            }
        }
    }
}
