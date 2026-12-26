package io.github.anastaci1a.localica.ui

import androidx.compose.ui.graphics.Color
import io.github.anastaci1a.localica.navigation.*
import org.junit.Assert.*
import org.junit.Test

/** #553: the lift shadow is the Glass shadow, a dark shadow or a white glow by ink. */
class LiftShadowStyleTest {
    @Test fun shadowAndGlowKeepTheGlassStrengthAndSpread() {
        val glass = GlassAppearance()
        assertEquals(LiftShadow(.12f, .6f, Color.Black), liftShadow(glass, false))
        assertEquals(LiftShadow(.12f, .6f, Color.White), liftShadow(glass, true))
    }
}
