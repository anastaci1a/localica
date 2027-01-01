package io.github.anastaci1a.localica.skin.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val PLACE = 100

@RunWith(RobolectricTestRunner::class)
class SheetGlassTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var grown by mutableStateOf(0f)
    private var look by mutableStateOf(Tone.Light as Tone to GroupKind.List)
    private var reduced by mutableStateOf(false)
    private var page by mutableStateOf(Color.Gray)

    /** The colors of a sheet, of a button and of a block on it, after so many [frames]. */
    private fun seen(frames: Int): String {
        compose.waitForIdle()
        repeat(frames) { compose.mainClock.advanceTimeByFrame() }
        val drawn = compose.runOnIdle { compose.activity.picture() }
        return (0..2).joinToString(" / ") {
            val at = ((it + 0.5f) * PLACE * compose.density.density).toInt()
            drawn.getPixel(at, at).run { "$red $green $blue" }
        }
    }

    private fun shows() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val below = rememberGraphicsLayer()
            below.compositingStrategy = CompositingStrategy.Offscreen
            val (tone, holds) = look
            val sheet = GlassSkin.recipe(Kind.Sheet, Context(holds, Kind.Page))
            val button = GlassSkin.recipe(Kind.Action, Context(GroupKind.Toolbar, Kind.Float))
            val block = GlassSkin.recipe(Kind.Group, Context(GroupKind.Section, Kind.Sheet))
            val appearance = Appearance(tone, reduced, below)
            val way = Way({ null }, { 1f }, grown = { grown })
            val shape = RoundedCornerShape(38.dp)
            val sized = Modifier.drawBehind { below.record { drawRect(page) } }.size((3 * PLACE).dp)
            key(look) {
                Box(
                    with(sheet.material!!) {
                        sized.appear(shape, sheet.fill, appearance, GlassSkin.motion, way)
                    }
                ) {
                    for ((at, part) in listOf(button, block).withIndex()) {
                        val place = ((at + 1) * PLACE + PLACE / 4).dp
                        val lies = Modifier.offset(place, place).size((PLACE / 2).dp)
                        Box(with(part.material!!) { lies.rest(CircleShape, part.fill, appearance) })
                    }
                }
            }
        }
    }

    @Test
    fun `half way up a sheet of glass turns into its color, and back`() {
        shows()
        val light = "215 215 215 / 163 163 163 / 202 202 202"
        val dark = "62 62 62 / 60 60 60 / 72 72 72"
        for ((next, glass, solid) in
            listOf(
                Triple(
                    Tone.Light to GroupKind.List,
                    light,
                    "255 255 255 / 216 216 216 / 255 255 255",
                ),
                Triple(
                    Tone.Light to GroupKind.Section,
                    light,
                    "242 242 247 / 216 216 216 / 255 255 255",
                ),
                Triple(Tone.Dark to GroupKind.Section, dark, "28 28 30 / 62 62 62 / 44 44 46"),
            )) {
            look = next
            grown = 0.49f
            assertEquals(glass, seen(60))
            grown = 0.51f
            val parts = solid.substringAfter(" / ")
            // What lies on it changes at once, and the sheet on a spring.
            val turns = List(4) { seen(4) }
            assertEquals(List(4) { parts }, turns.map { it.substringAfter(" / ") })
            val grays = (listOf(glass) + turns).map { it.substringBefore(" ").toInt() }
            assertTrue(
                "$grays",
                grays.zipWithNext { a, b -> a < b == (glass == light) && a != b }.all { it },
            )
            assertEquals(solid, seen(60))
            grown = 0.49f
            assertEquals(glass, seen(60))
        }
    }

    @Test
    fun `the glass of a sheet shows its page of the same frame`() {
        shows()
        val gray = seen(60)
        page = Color.Black
        val black = seen(1)
        assertNotEquals(gray, black)
        assertEquals(black, seen(60))
    }

    @Test
    fun `with the switch a low sheet has its color too, with an edge and flat buttons`() {
        reduced = true
        shows()
        val light = listOf("215 215 215", "242 242 242")
        val dark = listOf("15 15 15", "20 20 20")
        for ((next, color, buttons) in
            listOf(
                Triple(Tone.Light to GroupKind.List, "242 242 242", light),
                Triple(Tone.Light to GroupKind.Section, "242 242 247", light),
                Triple(Tone.Dark to GroupKind.List, "20 20 20", dark),
                Triple(Tone.Dark to GroupKind.Section, "28 28 30", dark),
            )) {
            look = next
            for ((low, button) in listOf(true, false).zip(buttons)) {
                grown = if (low) 0.49f else 0.51f
                assertEquals("$next $low", "$color / $button", seen(60).substringBeforeLast(" / "))
                val end = (2.999f * PLACE * compose.density.density).toInt()
                val line = compose.activity.picture().getPixel(end / 2, end).red
                assertEquals("$next $low", low, line > color.substringBefore(" ").toInt() + 2)
            }
        }
    }
}
