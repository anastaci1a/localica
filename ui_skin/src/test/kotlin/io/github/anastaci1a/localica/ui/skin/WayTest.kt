package io.github.anastaci1a.localica.ui.skin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class WayTest {
    private val own = Rect(100f, 200f, 300f, 600f)
    private val other = Rect(0f, 0f, 50f, 20f)
    private val edge = Offset(0f, 16f)

    @Test
    fun theBoxGoesStraightFromTheOtherPlaceToItsOwn() {
        assertEquals(other, box(other, own, edge, 0f))
        assertEquals(Rect(50f, 100f, 175f, 310f), box(other, own, edge, 0.5f))
        assertEquals(own, box(other, own, edge, 1f))
    }

    @Test
    fun withoutAnotherPlaceItComesWholeFromItsEdge() {
        assertEquals(own.translate(edge), box(null, own, edge, 0f))
        assertEquals(own, box(null, own, edge, 1f))
    }
}
