package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Rect
import io.github.anastaci1a.localica.ui.spec.Id
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningTest {
    private val source = Id("row")
    private val row = Rect(0f, 0f, 100f, 50f)
    private val moved = Rect(0f, 30f, 100f, 80f)

    @Test
    fun theClosedEndFollowsItsSourceAndNeverTakesUpAnother() {
        val first = origin(null, source, row)
        assertEquals(Origin(source, row, true), first)
        assertEquals(Origin(source, moved, true), origin(first, source, moved))
        for ((other, seen) in listOf(source to null, Id("other") to moved, null to null)) {
            val left = origin(first, other, seen)
            assertEquals(Origin(source, row, false), left)
            assertEquals(left, origin(left, source, moved))
        }
        val none = origin(null, source, null)
        assertEquals(Origin(source, null, false), none)
        assertEquals(none, origin(none, source, row))
    }

    // What iOS does with a sheet that is 812 high, in 2.16 of the model.
    @Test
    fun aSheetThatIsLetGoFastClosesEarlier() {
        for ((speed, by) in listOf(0f to 407f, 500f to 357f, 999f to 308f)) {
            assertTrue(leaves(by, speed, 812f))
            assertFalse(leaves(by - 1, speed, 812f))
        }
        assertTrue(leaves(0f, 1000f, 812f))
    }
}
