package io.github.anastaci1a.localica.ui.skin

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class WayTest {
    private val own = Rect(100f, 200f, 300f, 600f)
    private val other = Rect(0f, 0f, 50f, 20f)

    @Test
    fun theBoxGoesStraightFromTheOtherPlaceToItsOwn() {
        assertEquals(other, box(other, own, 0f))
        assertEquals(Rect(50f, 100f, 175f, 310f), box(other, own, 0.5f))
        assertEquals(own, box(other, own, 1f))
    }

    @Test
    fun withoutAnotherPlaceItComesFromItsOwnMiddle() {
        assertEquals(Rect(200f, 400f, 200f, 400f), box(null, own, 0f))
        assertEquals(own, box(null, own, 1f))
    }
}
