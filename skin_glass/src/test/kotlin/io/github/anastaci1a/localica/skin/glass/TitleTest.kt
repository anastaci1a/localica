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
        // Beside Back, with 44 and with 120 of buttons at the end: the example of 2.14.9c.
        val after = 44 + 12
        assertEquals(
            listOf(126, 72),
            listOf(44, 120).map { 16 + after + start(370 - after - 12 - it, after = after)!! },
        )
    }

    @Test
    fun `the large title grows with a pull, but not beyond a tenth or its room`() {
        fun grown(past: Float, words: Int = 100) = grown(past, window = 1000, words, room = 370)
        assertEquals(listOf(1f, 1f, 1.05f, 1.1f), listOf(-40f, 0f, 33f, 400f).map { grown(it) })
        assertEquals(listOf(370 / 352f, 1f), listOf(352, 370).map { grown(400f, it) })
    }
}
