package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class TrailTest {
    @Test
    fun theLinesAheadFillTheWindowAndNoneIsInView() {
        val seen = 10..12
        assertEquals(listOf(50, 51, 52), ahead(50, 99, seen))
        assertEquals(listOf(13), ahead(11, 99, seen))
        assertEquals(listOf(97, 98, 99), ahead(99, 99, seen))
        assertEquals(listOf(8, 9), ahead(8, 99, seen))
        assertEquals(emptyList<Int>(), ahead(1, 1, 0..1))
    }

    @Test
    fun theThumbIsTakenBeyondItsEndsButNotBeyondTheRoomOfItsBar() {
        val room = Rect(0f, 100f, 48f, 800f)
        fun area(top: Float, end: Float) = area(Rect(0f, top, 48f, end), room, 20f)
        assertEquals(Rect(0f, 100f, 48f, 159f), area(103f, 139f))
        assertEquals(Rect(0f, 180f, 48f, 800f), area(200f, 797f))
    }
}
