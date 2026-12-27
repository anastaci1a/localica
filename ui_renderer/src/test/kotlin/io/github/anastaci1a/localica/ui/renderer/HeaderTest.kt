package io.github.anastaci1a.localica.ui.renderer

import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderTest {
    @Test
    fun theHeaderIsWholeAtTheTopAndCollapsesWithTheTitle() {
        for (title in 0..40) {
            val scrolled = (0..50).map { collapse(0, it, title) } + collapse(1, 0, title)
            assertEquals(0f to 1f, scrolled.first() to scrolled.last())
            assertEquals(scrolled.sorted(), scrolled)
        }
        assertEquals(0.5f, collapse(0, offset = 20, title = 40))
    }
}
