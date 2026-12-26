package io.github.anastaci1a.localica

import io.github.anastaci1a.localica.localicaRunComposeUiTest as runComposeUiTest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.components.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

private val Resting = 48.dp

/** A floating control's one body, without its glass. */
@Composable private fun control(shown: Boolean): FaceExpansion {
    val face = rememberControlExpansion(shown)
    if (face.retained(shown)) Box(face.body(Resting, { TriggerRole.Itself() }).glassShadowOpacity { face.progress }
        .background(Color.Red, CircleShape).testTag("body"))
    return face
}

class FloatingControlMotionTest {
    @get:Rule val compose = createComposeRule()

    /** Red on white tells outline and opacity apart: the run through the middle is the width, its centre pixel the opacity. */
    private fun PixelMap.body(name: String, slots: IntRange): Pair<Int, Float> {
        val y = height / 2
        val run = slots.filter { this[it, y].green < .985f }
        if (run.isEmpty()) return 0 to 0f
        assertEquals("$name has one outline: $run", run.last() - run.first() + 1, run.size)
        assertEquals("$name stays on its centre", (slots.first + slots.last) / 2f, (run.first() + run.last()) / 2f, 1.1f)
        return run.size to 1f - this[(slots.first + slots.last) / 2, y].green
    }

    @Test fun everyTurnContinuesFromThePictureOnScreen() {
        var shown by mutableStateOf(false)
        compose.setContent { EngineTheme { Row(Modifier.background(Color.White).testTag("scene")) {
            Box(Modifier.size(80.dp), Alignment.Center) { control(shown) }
            Box(Modifier.size(80.dp), Alignment.Center) {
                GlassPresence(shown) { Box(Modifier.size(Resting).background(Color.Red, CircleShape)) }
            }
        } } }
        val side = with(compose.density) { Resting.toPx() }
        val opacity = mutableMapOf("control" to 0f, "presence" to 0f)
        compose.mainClock.autoAdvance = false
        // Early turns, late turns, several in a row, then rest at both ends.
        for (frames in listOf(3, 2, 12, 12, 14, 3, 1, 1, 2, 1, 3, 2, 35, 45)) {
            compose.runOnIdle { shown = !shown }
            repeat(frames) {
                compose.mainClock.advanceTimeByFrame()
                val pixels = compose.onNodeWithTag("scene").captureToImage().toPixelMap()
                for ((name, slots) in listOf("control" to (0 until pixels.width / 2), "presence" to (pixels.width / 2 until pixels.width))) {
                    val (width, alpha) = pixels.body(name, slots)
                    assertEquals("$name never jumps on frame $it of $frames", opacity.getValue(name), alpha, .25f)
                    opacity[name] = alpha
                    if (width > 0) assertEquals("$name grows and fades on one phase", side * (.82f + .18f * alpha), width.toFloat(), 3f)
                    if (name == "control" && width > 0) assertEquals("Input covers what is drawn", width.toFloat(),
                        compose.onNodeWithTag("body").fetchSemanticsNode().size.width.toFloat(), 2.1f)
                }
            }
            if (frames == 35) opacity.values.forEach { assertEquals("Shown at rest", 1f, it, .01f) }
        }
        assertEquals("Nothing stays drawn", setOf(0f), opacity.values.toSet())
        compose.onNodeWithTag("body").assertDoesNotExist()
    }
}

@OptIn(ExperimentalTestApi::class)
class FloatingControlSystemMotionTest {
    @Test fun liveSystemDisableSnapsAndCannotOverrideExplicitAppReduction() {
        val scale = object : MotionDurationScale { override var scaleFactor by mutableFloatStateOf(1f) }
        runComposeUiTest(effectContext = scale) {
            var shown by mutableStateOf(false)
            var appReduced by mutableStateOf(false)
            lateinit var face: FaceExpansion
            setContent { FixtureTime.WithClock { EngineTheme(reduced = rememberEffectiveReducedMotion(appReduced)) { face = control(shown) } } }
            mainClock.autoAdvance = false
            runOnIdle { shown = true }
            mainClock.advanceTimeBy(64)
            runOnIdle { assertTrue(face.progress in .01f.. .99f); scale.scaleFactor = 0f }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals(1f, face.progress, 0f); appReduced = true; scale.scaleFactor = 1f; shown = false }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals(0f, face.progress, 0f); shown = true }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals(1f, face.progress, 0f); appReduced = false }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals(1f, face.progress, 0f); shown = false }
            mainClock.advanceTimeBy(64)
            runOnIdle { assertTrue(face.progress in .01f.. .99f); appReduced = true }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals("Reduction snaps a running exit", 0f, face.progress, 0f); appReduced = false }
            mainClock.advanceTimeByFrame()
            runOnIdle { assertEquals("Restoring motion cannot replay it", 0f, face.progress, 0f); shown = true }
            mainClock.advanceTimeBy(64)
            runOnIdle { assertTrue(face.progress in .01f.. .99f) }
        }
    }
}
