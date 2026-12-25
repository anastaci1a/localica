package io.github.anastaci1a.localica

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.navigation.GlassRendererMode
import io.github.anastaci1a.localica.ui.*
import org.junit.Rule
import org.junit.Test

/** The glass over lyrics, whose scene takes over the backdrop, at every opacity of theirs. */
class BoundaryAdoptionPixelReferenceTest {
    @get:Rule val compose = localicaComposeRule()

    @Test fun NormalLive() = fixture(true, GlassRendererMode.Normal)
    @Test fun NormalRetained() = fixture(false, GlassRendererMode.Normal)
    @Test fun FlatNoneLive() = fixture(true, GlassRendererMode.FlatNone)
    @Test fun FlatNoneRetained() = fixture(false, GlassRendererMode.FlatNone)

    private fun fixture(live: Boolean, mode: GlassRendererMode) {
        var owner: LyricsBackdropScene? = null
        captureControlledReference(compose, live, mode, listOf(1f, .5f, 0f, 1f), retheme = { owner = null },
            name = { branch, isDark -> "boundary-${mode.name}-$branch-$isDark-${compose.mainClock.currentTime}" }) { dark, opacity ->
            LyricsBackdrop("boundary", Modifier.size(240.dp, 220.dp), contentAlpha = opacity) {
                val scene = requireNotNull(LocalLyricsBackdropScene.current)
                SideEffect {
                    check(owner == null || owner === scene) { "Lyrics owner changed during boundary updates" }
                    owner = scene
                }
                Canvas(Modifier.fillMaxSize().recordLyricsLayer(scene, opacity, dark)) {
                    for (y in 0 until 22) drawRect(if (y % 2 == 0) Color.Green else Color.Red,
                        Offset(0f, y * 10f), Size(240f, 5f))
                }
                CompositionLocalProvider(LocalFrostedBackdrop provides scene.source) {
                    LiquidGlassSurface(Modifier.padding(top = 120.dp).size(180.dp, 56.dp),
                        cornerRadius = 28.dp, pressFeedback = false) {}
                }
            }
        }
    }
}
