package io.github.anastaci1a.localica

import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GlassMenuForegroundTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anchoredMenuKeepsLightInkDespiteOppositeGlobalScene() = verify(true, true)
    @Test fun anchoredMenuKeepsDarkInkDespiteOppositeGlobalScene() = verify(false, true)
    @Test fun detachedMenuUsesCurrentLightInkInsteadOfItsOldAnchorSeed() = verify(true, false)
    @Test fun detachedMenuUsesCurrentDarkInkInsteadOfItsOldAnchorSeed() = verify(false, false)

    private fun verify(lightInk: Boolean, anchored: Boolean) {
        val ink = if (lightInk) Color.White else Color(0xFF202124)
        val outerInk = if (lightInk) Color(0xFF202124) else Color.White
        var open by mutableStateOf(false)
        var nested by mutableStateOf(false)
        lateinit var anchor: GlassAnchor
        lateinit var popupView: View
        var observed: Triple<Color, Color, Boolean>? = null
        var nestedAppearance: Pair<Color, Boolean>? = null
        @Composable fun Menu() {
            GlassMenu(open, anchor, { open = false }) {
                val content = LocalContentColor.current
                val theme = MaterialTheme.colorScheme.onSurface
                val dark = LocalFrostedBackdrop.current?.dark == true
                val view = LocalView.current
                SideEffect { observed = Triple(content, theme, dark); popupView = view }
                Text("Menu foreground", Modifier.testTag("menu-foreground"))
                ActionTextButton({ nested = true }) { Text("Open nested") }
                ActionTextButton({ open = false }) { Text("Close menu") }
                if (nested) GlassAlertDialog({ nested = false }, title = { Text("Nested foreground") }, text = {
                    val nestedInk = LocalContentColor.current
                    val nestedDark = LocalFrostedBackdrop.current?.dark == true
                    SideEffect { nestedAppearance = nestedInk to nestedDark }
                }, confirmButton = { ActionTextButton({ nested = false }) { Text("Close nested") } })
            }
        }
        compose.setContent { LocalicaTheme {
            CompositionLocalProvider(LocalContentColor provides outerInk) {
                anchor = rememberGlassAnchor()
                // The global recorder's flag is deliberately opposite to the
                // actual page/trigger, as on a dark collection with player closed.
                val source = rememberFrostedBackdrop(Unit, dark = !lightInk)
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                        drawRect(if (lightInk) Color(0xFF202020) else Color(0xFFEAEAEA))
                    }
                    CompositionLocalProvider(LocalModalBackdrop provides source, LocalFrostedBackdrop provides source) {
                        CompositionLocalProvider(LocalContentColor provides ink) {
                            if (anchored) {
                                anchor.captureInk()
                                GlassActionButton(AppIcon.ActionInfo, "Open menu",
                                    Modifier.padding(32.dp).glassAnchor(anchor).testTag("menu-trigger")) { open = true }
                            } else ActionTextButton({ open = true }, Modifier.testTag("menu-trigger")) { Text("Open menu") }
                        }
                        // Anchored declarations live outside the page's ink scope.
                        if (anchored) Menu()
                        else CompositionLocalProvider(LocalContentColor provides ink) { Menu() }
                    }
                }
            }
        } }
        compose.onNodeWithTag("menu-trigger").performClick()
        compose.onNodeWithTag("menu-foreground").assertIsDisplayed()
        compose.runOnIdle {
            val appearance = requireNotNull(observed)
            assertEquals("Menu content follows page ink", lightInk, appearance.first.luminance() > .5f)
            assertEquals("Menu theme agrees", lightInk, appearance.second.luminance() > .5f)
            assertEquals("Menu material agrees", lightInk, appearance.third)
            if (!anchored) assertEquals("Detached anchor retains its original seed", outerInk, anchor.ink)
        }
        compose.waitUntil(5000) {
            val pixels = capturePopupPixels(compose, compose.onNodeWithTag("menu-foreground")) { popupView }
            (0 until pixels.height).sumOf { y -> (0 until pixels.width).count { x ->
                val color = pixels[x, y]
                if (lightInk) color.red > .85f && color.green > .85f && color.blue > .85f
                else color.red < .2f && color.green < .2f && color.blue < .2f
            } } > 12
        }
        compose.onNodeWithText("Open nested").performClick()
        compose.onNodeWithText("Nested foreground").assertIsDisplayed()
        compose.runOnIdle {
            val appearance = requireNotNull(nestedAppearance)
            assertEquals("Nested text inherits menu ink", lightInk, appearance.first.luminance() > .5f)
            assertEquals("Nested material agrees", lightInk, appearance.second)
        }
        compose.onNodeWithText("Close nested").performClick()
        compose.onNodeWithText("Close menu").performClick()
        awaitGlassReturn(compose, anchor) { "lightInk=$lightInk anchored=$anchored open=$open nested=$nested" }
        compose.onNodeWithTag("menu-trigger").assertIsDisplayed()
        if (anchored) compose.runOnIdle { assertEquals("Returned trigger keeps its ink", ink, anchor.ink) }
    }
    @Test fun menuMatchesItsTriggersInkInEveryFrameOfAnEase() =
        verifyInkEase(compose) { open, anchor, content -> GlassMenu(open, anchor, {}) { content() } }

    @Test fun lightParentInkSurvivesDetachedChildDeclaration() = verifyDetached(true)
    @Test fun darkParentInkSurvivesDetachedChildDeclaration() = verifyDetached(false)

    @Test fun detachedChildFollowsLightToDarkParentAndReturn() = verifyDetached(true, changeParent = true)
    @Test fun detachedChildFollowsDarkToLightParentAndReturn() = verifyDetached(false, changeParent = true)

    private fun verifyDetached(light: Boolean, changeParent: Boolean = false) {
        var appearance by mutableStateOf<GlassDialogAppearance?>(null)
        var child by mutableStateOf(false)
        var parentLight by mutableStateOf(light)
        lateinit var childView: View
        var observed: Triple<Color, Color, Boolean>? = null
        compose.setContent { LocalicaTheme {
            // The root can still display artwork with the opposite polarity from Settings.
            GlassPanelTheme(!light) {
                GlassPanelTheme(parentLight) {
                    GlassDialog({}) {
                        Column {
                            Text("Parent settings")
                            val launchAppearance = currentGlassDialogAppearance()
                            ActionTextButton({ appearance = launchAppearance; child = true }) {
                                Text("Customize player actions")
                            }
                        }
                    }
                }
                // Mirrors the root-owned child reached through the Settings callback.
                if (child) CompositionLocalProvider(LocalGlassDialogAppearance provides appearance) {
                    GlassAlertDialog({ child = false }, title = { Text("Child actions", Modifier.testTag("detached-child-title")) }, text = {
                        val view = LocalView.current
                        val ink = LocalContentColor.current
                        val theme = MaterialTheme.colorScheme.onSurface
                        val dark = LocalFrostedBackdrop.current?.dark == true
                        SideEffect { observed = Triple(ink, theme, dark); childView = view }
                        ActionTextButton({}, enabled = false) { Text("Unavailable action") }
                    }, confirmButton = { ActionTextButton({ child = false }) { Text("Return to settings") } })
                }
            }
        } }
        fun assertAppearance(expected: Boolean) {
            compose.runOnIdle {
                val actual = requireNotNull(observed)
                assertEquals("Child content keeps the launching parent ink", expected, actual.first.luminance() > .5f)
                assertEquals("Child theme agrees", expected, actual.second.luminance() > .5f)
                assertEquals("Child material agrees", expected, actual.third)
            }
            compose.waitUntil(5000) {
                val pixels = capturePopupPixels(compose, compose.onNodeWithTag("detached-child-title")) { childView }
                (0 until pixels.height).sumOf { y -> (0 until pixels.width).count { x ->
                    val color = pixels[x, y]
                    if (expected) color.red > .85f && color.green > .85f && color.blue > .85f
                    else color.red < .2f && color.green < .2f && color.blue < .2f
                } } > 12
            }
        }
        repeat(2) {
            compose.onNodeWithText("Customize player actions").performClick()
            compose.onNodeWithText("Child actions").assertIsDisplayed()
            assertAppearance(parentLight)
            if (changeParent) {
                compose.runOnIdle { parentLight = !parentLight }
                assertAppearance(parentLight)
            }
            compose.onNodeWithText("Unavailable action").assertIsNotEnabled()
            compose.onNodeWithText("Return to settings").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Parent settings").assertIsDisplayed()
        }
    }
}

/** Moves the page's ink by more than the tolerance in every frame while [popup] opens and closes, and holds it in between. */
internal fun verifyInkEase(compose: ComposeContentTestRule,
    popup: @Composable (Boolean, GlassAnchor, @Composable () -> Unit) -> Unit) {
    var mix by mutableFloatStateOf(.3f)
    var open by mutableStateOf(false)
    lateinit var anchor: GlassAnchor
    var seen: Triple<Color, Color, FrostedBackdrop>? = null
    var drawn: GlassSurfaceDrawObservation? = null
    compose.setContent { LocalicaTheme {
        CompositionLocalProvider(LocalGlassSurfaceDrawObserver provides { glassDrawProbe?.invoke(it)
            (it as? GlassSurfaceDrawObservation)?.takeIf { o -> o.presented != null }?.let { o -> drawn = o } }) {
            // The scene keeps dark ink, which a popup that reads its sample would show.
            val source = rememberFrostedBackdrop(Unit, dark = false)
            Box(Modifier.fillMaxSize()) {
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) { drawRect(Color.Gray) }
                CompositionLocalProvider(LocalModalBackdrop provides source, LocalFrostedBackdrop provides source) {
                    GlassPanelTheme(mix) {
                        anchor = rememberGlassAnchor()
                        anchor.captureInk()
                        GlassActionButton(AppIcon.ActionInfo, "Open popup", Modifier.padding(32.dp).glassAnchor(anchor)) {}
                        popup(open, anchor) {
                            val text = LocalContentColor.current
                            val theme = MaterialTheme.colorScheme.onSurface
                            val panel = checkNotNull(LocalFrostedBackdrop.current)
                            SideEffect { seen = Triple(text, theme, panel) }
                            DisposableEffect(Unit) { onDispose { seen = null } }
                            Text("Eased foreground")
                        }
                    }
                }
            }
        }
    } }
    fun frames(phase: String, count: Int, ink: (Int) -> Float): Int {
        var checked = 0
        repeat(count) { frame ->
            val before = compose.runOnIdle { anchor.ink.inkLightMix().also { mix = ink(frame) } }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnIdle { seen?.let { (text, theme, panel) ->
                val now = anchor.ink.inkLightMix()
                for ((name, shown) in listOf("panel" to panel.lightMix, "text" to text.inkLightMix(), "theme" to theme.inkLightMix()))
                    assertTrue("$phase frame $frame: $name $shown matches the trigger's $before or $now",
                        minOf(kotlin.math.abs(shown - before), kotlin.math.abs(shown - now)) <= 1f / 255f)
                checked++
            } }
        }
        return checked
    }
    fun wave(frame: Int) = kotlin.math.abs(frame % 48 - 24) / 24f
    compose.waitForIdle()
    compose.mainClock.autoAdvance = false
    try {
        compose.runOnIdle { open = true }
        compose.waitUntil(15_000) { frames("Opening", 24, ::wave) > 12 }
        assertEquals(4, frames("At rest", 4) { .3f })
        compose.waitUntil(5000) { drawn?.let { kotlin.math.abs(it.toneLightMix - anchor.ink.inkLightMix()) <= 1f / 255f } == true }
        compose.runOnIdle { open = false }
        // The caller leaves in the first frame and its dialog starts closing in the second, so the ease starts after both.
        assertEquals(2, frames("Leaving", 2) { .3f })
        assertTrue("The closing showed its content", frames("Closing", 60, ::wave) > 8)
    } finally { compose.mainClock.autoAdvance = true }
    awaitGlassReturn(compose, anchor) { "mix=$mix" }
}
