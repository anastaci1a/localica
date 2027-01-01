package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Rect
import io.github.anastaci1a.localica.ui.spec.Id
import org.junit.Assert.assertEquals
import org.junit.Test

class OpeningTest {
    private val source = Id("row")
    private val row = Rect(0f, 0f, 100f, 50f)
    private val moved = Rect(0f, 30f, 100f, 80f)

    @Test
    fun theClosedEndFollowsItsSourceAndNeverTakesUpAnother() {
        val first = origin(null, source, row)
        assertEquals(Origin(source, row, true), first)
        assertEquals(Origin(source, moved, true), origin(first, source, moved))
        for ((other, seen) in listOf(source to null, Id("other") to moved, null to null)) {
            val left = origin(first, other, seen)
            assertEquals(Origin(source, row, false), left)
            assertEquals(left, origin(left, source, moved))
        }
        val none = origin(null, source, null)
        assertEquals(Origin(source, null, false), none)
        assertEquals(none, origin(none, source, row))
    }

    // What iOS does in a window of 402 × 874, in 2.17.17 and 2.17.18 of the model. Each row is a
    // speed, a place, the stop above it and that below it.
    @Test
    fun aSheetGoesToTheStopThatAFingerMeans() {
        val (top, low, away) = listOf(-338f, 0f, 464f)
        fun to(by: Float, speed: Float, stops: List<Float> = listOf(top, low, away)) =
            goes(by, speed, 1000f, stops)
        for ((speed, up, down) in
            listOf(
                Triple(0f, -169f, 232f),
                Triple(500f, -218.5f, 182.5f),
                Triple(999f, -267.9f, 133.1f),
                Triple(-500f, -119.5f, 281.5f),
                Triple(-999f, -70.1f, 330.9f),
            )) {
            assertEquals(top, to(up - 1, speed))
            assertEquals(low, to(up + 1, speed))
            assertEquals(low, to(down - 1, speed))
            assertEquals(away, to(down + 1, speed))
        }
        // One that is thrown goes on, over the lower stop too if it is fast enough.
        for ((speed, down) in listOf(3000f to -65f, 4000f to -164f, 5000f to -263f)) {
            assertEquals(low, to(down - 1, speed))
            assertEquals(away, to(down + 1, speed))
        }
        assertEquals(away, to(low, 1000f))
        assertEquals(top, to(-1f, -1000f))
        assertEquals(low, to(away - 1, -1000f))
        assertEquals(top, to(top - 5, -1000f))
        // Without a higher stop.
        assertEquals(low, to(-50f, 1000f, listOf(low, low, 812f)))
        assertEquals(away, to(away + 5, 1000f))
    }
}
