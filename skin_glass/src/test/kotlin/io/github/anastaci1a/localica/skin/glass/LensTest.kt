package io.github.anastaci1a.localica.skin.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class LensTest {
    @Test
    fun `a finger keeps the time of the clock, and only animations off stops both`() {
        for (phone in listOf(0.5f, 1f, 3f)) {
            assertEquals(1f, Pace(held = true, phone).scaleFactor)
            assertEquals(phone, Pace(held = false, phone).scaleFactor)
        }
        for (held in listOf(true, false)) assertEquals(0f, Pace(held, phone = 0f).scaleFactor)
    }
}
