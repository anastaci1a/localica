package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderTest {
    @Test
    fun theHeaderCollapsesWhileTheRoomOfTheTitlePasses() {
        for (room in 0..40) {
            val scrolled = (0..50).map { collapse(0, it, room) } + collapse(1, 0, room)
            assertEquals(0f to 1f, scrolled.first() to scrolled.last())
            assertEquals(scrolled.sorted(), scrolled)
        }
        assertEquals(0.5f, collapse(0, offset = 20, room = 40))
    }

    @Test
    fun theLargeTitleKeepsItsStartEdge() {
        val docked = Rect(10f, 4f, 50f, 24f)
        assertEquals(Rect(10f, 90f, 70f, 120f), large(docked, 1.5f, 90f, right = false))
        assertEquals(Rect(-10f, 90f, 50f, 120f), large(docked, 1.5f, 90f, right = true))
    }
}
