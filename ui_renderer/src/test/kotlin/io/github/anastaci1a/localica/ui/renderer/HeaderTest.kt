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
        // It is whole only once nothing of the room is left.
        assertEquals(
            listOf(-0.5f, 0.5f, 0.975f, 1f),
            listOf(-20, 20, 39, 40).map { collapse(0, it, room = 40) },
        )
    }

    @Test
    fun theLargeTitleKeepsItsStartEdge() {
        val docked = Rect(10f, 4f, 50f, 24f)
        assertEquals(Rect(5f, 90f, 65f, 120f), large(docked, 1.5f, 90f, 5f, right = false))
        assertEquals(Rect(-5f, 90f, 55f, 120f), large(docked, 1.5f, 90f, 55f, right = true))
    }
}
