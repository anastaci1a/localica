package io.github.anastaci1a.localica.ui.renderer

import io.github.anastaci1a.localica.skin.glass.GlassSkin
import org.junit.Assert.assertEquals
import org.junit.Test

class SlideTest {
    @Test
    fun aFingerLeavesTheScrollBarAsFastAsInIos() {
        // The last two speeds of a finger in dp a millisecond, and the reading of iOS 26.
        // At 0 the page stays.
        val table =
            listOf(
                Triple(0.6f, 0.2f, 0.52f),
                Triple(0.3f, 0.1f, 0.26f),
                Triple(2f, 0.1f, 1.62f),
                Triple(0.1f, 0.1f, 0f),
                Triple(1.4375f, 1.8125f, 1.513f),
            )
        for ((before, last, speed) in table) {
            val moves = listOf(0L to 0f, 16L to 16 * before, 32L to 16 * (before + last))
            val lift = GlassSkin.motion.lift(leaves(moves, 32))
            assertEquals("$before, $last", 660 * speed, lift, 1f)
        }
    }

    @Test
    fun aFingerThatRestedDoesNotThrowAndMovesAtOnceDoNotCount() {
        val moves = listOf(0L to 0f, 8L to 16f, 16L to 32f)
        assertEquals(2000f, leaves(moves, 56))
        assertEquals(0f, leaves(moves, 57))
        assertEquals(1600f, leaves(moves.take(2) + (8L to 32f), 8))
    }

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
