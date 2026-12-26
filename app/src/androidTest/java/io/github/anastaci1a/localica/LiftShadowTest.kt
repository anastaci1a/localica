package io.github.anastaci1a.localica

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.engine.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** #553: the lift shadow has the Glass shadow's spread and strength, and is a glow on light-icon menus. */
class LiftShadowTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var scene: SelectionScene
    private var selected by mutableStateOf(false)

    private var glassState by mutableStateOf(GlassAppearance())
    private var inkState by mutableStateOf(Color.Black)
    private var started = false

    @Composable private fun Fixture() {
        val glass = glassState; val ink = inkState
        LocalicaTheme {
            val source = rememberFrostedBackdrop(Unit, dark = false)
            Box(Modifier.size(360.dp, 320.dp).testTag("lift-scene")) {
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) { drawRect(Color(.5f, .5f, .5f)) }
                CompositionLocalProvider(LocalFrostedBackdrop provides source, LocalGlassAppearance provides glass,
                    LocalContentColor provides ink) {
                    ConnectedSelectionHost(Modifier.fillMaxSize()) {
                        scene = checkNotNull(LocalSelectionScene.current)
                        Column(Modifier.padding(horizontal = 24.dp, vertical = 80.dp)) {
                            Box(Modifier.fillMaxWidth().height(72.dp).selectionLens(selected, false, itemKey = "first"))
                        }
                    }
                }
            }
        }
    }

    private fun lum(c: Color) = .3f * c.red + .59f * c.green + .11f * c.blue
    private fun capture(): PixelMap = compose.onNodeWithTag("lift-scene").captureToImage().toPixelMap()

    /** Signed luminance change below the lifted bottom edge, per pixel row, from the selected frame against rest. */
    private class Profile(val signed: List<Float>, val peak: Float)

    private fun profile(glass: GlassAppearance, ink: Color): Profile {
        if (!started) { started = true; compose.setContent { Fixture() } }
        compose.runOnIdle { selected = false; glassState = glass; inkState = ink }
        compose.waitForIdle()
        val rest = capture()
        compose.runOnIdle { selected = true }
        compose.waitUntil(5000) { scene.lastDrawnRegions.isNotEmpty() }
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        val now = capture()
        val bottom = scene.lastDrawnRegions.first().bounds.bottom.toInt()
        val x = now.width / 2
        val signed = (bottom until now.height).map { lum(now[x, it]) - lum(rest[x, it]) }
        return Profile(signed, signed.maxOf { kotlin.math.abs(it) })
    }

    @Test fun darkIconMenusGetADarkShadowAndLightIconMenusAWhiteGlow() {
        val glass = GlassAppearance(shadowStrength = 1f, shadowSpread = .6f)
        val dark = profile(glass, Color.Black)
        assertTrue("Dark shadow darkens: ${dark.peak}", dark.signed.minOrNull()!! < -.02f && dark.signed.maxOrNull()!! < .004f)
    }

    @Test fun lightIconMenusGetAWhiteGlow() {
        val glass = GlassAppearance(shadowStrength = 1f, shadowSpread = .6f)
        val light = profile(glass, Color.White)
        assertTrue("White glow lightens: ${light.peak}", light.signed.maxOrNull()!! > .02f && light.signed.minOrNull()!! > -.004f)
    }
}
