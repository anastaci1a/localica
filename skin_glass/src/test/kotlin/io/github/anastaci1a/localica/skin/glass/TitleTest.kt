package io.github.anastaci1a.localica.skin.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleTest {
    @Test
    fun `the small title is centred, else at the start, and gone from too small a room`() {
        fun start(room: Int, words: Int = 150, after: Int = 0) =
            start(words, room, after, bar = 370, least = 75)
        // Beside no buttons, up to the last one it can be centred beside, and beyond that.
        assertEquals(listOf(110, 110, 0), listOf(370, 260, 259).map { start(it) })
        // Cut to its room.
        assertEquals(listOf(0, null), listOf(75, 74).map { start(it, words = it) })
        // Beside a button that leads back, up to a room that starts beyond the middle place.
        assertEquals(listOf(50, 0, 0), listOf(60, 110, 111).map { start(200, after = it) })
    }

    @Test
    fun `the large title grows with a pull, but not beyond a tenth or its room`() {
        fun grown(past: Float, words: Int = 100) = grown(past, window = 1000, words, room = 370)
        assertEquals(listOf(1f, 1f, 1.05f, 1.1f), listOf(-40f, 0f, 33f, 400f).map { grown(it) })
        assertEquals(listOf(370 / 352f, 1f), listOf(352, 370).map { grown(400f, it) })
    }
}
