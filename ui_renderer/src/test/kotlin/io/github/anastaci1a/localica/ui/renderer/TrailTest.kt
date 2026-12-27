package io.github.anastaci1a.localica.ui.renderer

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
}
