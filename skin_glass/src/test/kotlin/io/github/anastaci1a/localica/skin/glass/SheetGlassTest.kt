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
import androidx.compose.ui.util.lerp
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val PLACE = 100
private val places =
    listOf(0.5f to 0.5f, 1.5f to 1.5f, 2.5f to 2.5f, 1.5f to 2.999f, 0.14f to 2.92f)

@RunWith(RobolectricTestRunner::class)
class SheetGlassTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var grown by mutableStateOf(0f)
    private var look by mutableStateOf(Tone.Light as Tone to GroupKind.List)
    private var reduced by mutableStateOf(false)
    private var page by mutableStateOf(Color.Gray)

    /**
     * The colors of a sheet, of a button and of a block on it, after so many [frames]. Two more
     * [spots] are its edge and its shadow.
     */
    private fun seen(frames: Int, pictures: Int = 2, spots: Int = 3): String {
        compose.waitForIdle()
        repeat(frames) { compose.mainClock.advanceTimeByFrame() }
        // Off a phone a copy of the page that is made anew is only in the second picture.
        val drawn = compose.runOnIdle { List(pictures) { compose.activity.picture() }.last() }
        val place = PLACE * compose.density.density
        return places.take(spots).joinToString(" / ") { (x, y) ->
            drawn.getPixel((x * place).toInt(), (y * place).toInt()).run { "$red $green $blue" }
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
    fun `under a finger a ground covers glass in one frame, and bares it in one`() {
        shows()
        val light = "215 215 215 / 164 164 164 / 202 202 202 / 245 245 245"
        // Glass, what covers it, and glass in the frame that bares it.
        for ((next, colors) in
            listOf(
                Tone.Light to
                    GroupKind.List to
                    Triple(
                        light,
                        "255 255 255 / 216 216 216 / 255 255 255 / 255 255 255",
                        "252 252 252 / 164 164 164 / 237 237 237 / 254 254 254",
                    ),
                Tone.Light to
                    GroupKind.Section to
                    Triple(
                        light,
                        "242 242 247 / 216 216 216 / 255 255 255 / 242 242 247",
                        "248 248 251 / 164 164 164 / 233 233 236 / 253 253 254",
                    ),
                Tone.Dark to
                    GroupKind.Section to
                    Triple(
                        "62 62 62 / 60 60 60 / 72 72 72 / 111 111 111",
                        "28 28 30 / 62 62 62 / 44 44 46 / 28 28 30",
                        "37 37 38 / 60 60 60 / 49 49 50 / 79 79 82",
                    ),
            )) {
            val (glass, solid, bared) = colors
            look = next
            grown = 0.49f
            assertEquals(glass, seen(60, spots = 4))
            val shadow = seen(0, spots = 5).substringAfterLast(" / ")
            grown = 0.51f
            assertEquals(List(12) { "$solid / $shadow" }, List(12) { seen(1, spots = 5) })
            assertEquals("$solid / 250 250 250", seen(60, spots = 5))
            // It trembles around the middle.
            for ((place, seen) in listOf(0.49f to bared, 0.51f to solid, 0.49f to bared)) {
                grown = place
                assertEquals(seen, seen(1, spots = 4))
            }
            val grays = List(30) { seen(1).substringBefore(" ").toInt() }
            assertTrue("$grays", grays.zipWithNext { a, b -> abs(a - b) <= 5 }.all { it })
            assertEquals(glass, seen(0, spots = 4))
        }
    }

    @Test
    fun `the glass of a sheet shows its page of the same frame`() {
        shows()
        val gray = seen(60)
        page = Color.Black
        // A second picture would hide a page that comes one too late.
        val black = seen(1, pictures = 1)
        assertNotEquals(gray, black)
        assertEquals(black, seen(60))
    }

    @Test
    fun `after a lift all on a sheet turns with it, and goes on from what is seen`() {
        shows()
        var last = emptyList<Int>()
        fun next(frames: Int = 1) =
            seen(frames).split(" / ").map { it.substringBefore(" ").toInt() }.also { last = it }
        fun goes(goal: Float, frames: Int, together: Boolean = true) {
            grown = goal
            repeat(frames) {
                val before = last
                val (sheet, button, block) = next()
                val message = "$goal $it $before $last"
                assertTrue(message, last.zip(before).all { (now, then) -> abs(now - then) <= 10 })
                if (!together) return@repeat
                // Its glass is there until the end, and is then 252.5 over white.
                val share = ((sheet - 215) / 37.5f).coerceAtMost(1f)
                assertEquals(message, lerp(163f, 216f, share), button.toFloat(), 3f)
                val shaded = sheet * (1 - 0.06f * (1 - share))
                assertEquals(message, lerp(shaded, 255f, share), block.toFloat(), 3f)
            }
        }
        next(60)
        goes(1f, frames = 6)
        assertTrue("$last", last[1] in 180..200)
        goes(0f, frames = 4)
        goes(1f, frames = 60)
        assertEquals(listOf(255, 216, 255), last)
        goes(0f, frames = 60)
        assertEquals(listOf(215, 164, 202), last)
        // A finger had them solid before the sheet was.
        grown = 0.51f
        next(2)
        goes(0f, frames = 60, together = false)
        assertEquals(listOf(215, 164, 202), last)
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
        // After a lift a button goes over softly.
        grown = 0f
        assertEquals("18 18 18", seen(6).split(" / ")[1])
    }
}
