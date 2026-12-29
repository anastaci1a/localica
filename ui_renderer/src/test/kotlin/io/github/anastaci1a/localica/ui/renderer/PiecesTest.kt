package io.github.anastaci1a.localica.ui.renderer

import org.junit.Assert.assertEquals
import org.junit.Test

class PiecesTest {
    @Test
    fun aButtonStandsAloneAndTheOthersNextToEachOtherShare() {
        assertEquals(
            listOf(0..1, 2..2, 3..3, 4..5),
            pieces(listOf(false, false, true, true, false, false)),
        )
        assertEquals(listOf(0..0), pieces(listOf(false)))
    }
}
