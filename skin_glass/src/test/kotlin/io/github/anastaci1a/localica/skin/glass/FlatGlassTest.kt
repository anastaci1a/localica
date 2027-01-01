package io.github.anastaci1a.localica.skin.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import io.github.anastaci1a.localica.ui.spec.Role
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val STEP = 130
private const val BUTTON = 44

@RunWith(RobolectricTestRunner::class)
class FlatGlassTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /** What a button samples, and its sheet if it has one, with how large all of it is drawn. */
    private data class Place(
        val tone: Tone,
        val solid: Boolean?,
        val grays: List<Int>,
        val scale: Float = 1f,
    )

    private var place by mutableStateOf(Place(Tone.Light, solid = null, listOf(0, 0, 0)))
    // A solid one has grown.
    private val turns = Turns(solid) { if (place.solid == true) 1f else 0f }
    private val sheetGlass = Glass(::clearFace, answer = null, turns = turns)

    private fun Modifier.small() =
        graphicsLayer(place.scale, place.scale, transformOrigin = TransformOrigin(0f, 0f))

    /**
     * Holds the middle of each button over each gray of the [next] place to its color in [rows].
     */
    private fun shows(next: Place, vararg rows: String) {
        place = next
        val drawn = compose.runOnIdle { compose.activity.picture() }
        fun middle(at: Int) = ((at + 0.5f) * STEP * next.scale * compose.density.density).toInt()
        for ((row, colors) in rows.withIndex()) {
            for ((column, color) in colors.split(" / ").withIndex()) {
                val parts = color.split(" ").map { it.toFloat() }
                val found = drawn.getPixel(middle(column), middle(row))
                for ((at, part) in listOf(found.red, found.green, found.blue).withIndex()) {
                    val message = "$next $row $column $at"
                    assertEquals(message, parts.getOrElse(at) { parts[0] }, part.toFloat(), 2f)
                }
            }
        }
    }

    @Test
    fun `a button is flat on a sheet of glass, and full glass on a page and on a solid sheet`() {
        val plain = Context(GroupKind.Toolbar, Kind.Float)
        val accent = plain.copy(role = Role.Primary)
        val buttons =
            listOf(plain, accent, accent.copy(enabled = false)).map {
                GlassSkin.recipe(Kind.Action, it)
            }
        compose.setContent {
            val below = rememberGraphicsLayer()
            val page = Modifier.drawBehind {
                val step = STEP.dp.toPx() * place.scale
                below.record {
                    for ((at, gray) in place.grays.withIndex()) {
                        drawRect(Color(gray, gray, gray), Offset(at * step, 0f))
                    }
                }
            }
            val sheet = place.solid?.let { Appearance(place.tone, it, below) }
            val room = Modifier.fillMaxSize().then(page).small()
            val rested = sheet?.let {
                with(sheetGlass) { room.rest(RectangleShape, null, it) }
            }
            Box(rested ?: room) {
                for ((row, button) in buttons.withIndex()) for (column in 0..2) {
                    fun at(step: Int) = (step * STEP + (STEP - BUTTON) / 2).dp
                    val sized = Modifier.offset(at(column), at(row)).size(BUTTON.dp)
                    val appearance = Appearance(place.tone, solid = false, below)
                    Box(
                        with(button.material!!) { sized.rest(CircleShape, button.fill, appearance) }
                    )
                }
            }
        }
        // The sheets of the reading. Its light one over white is above 255, which no layer holds,
        // so there a button has 244 for the 247 that FormingTest finds.
        shows(
            Place(Tone.Light, solid = false, listOf(179, 219, 255)),
            "192 / 219 / 244",
            "0 120 230 / 0 127 241 / 0 134 252",
            "170 / 186 / 202",
        )
        shows(Place(Tone.Light, solid = false, listOf(179, 219, 255), 0.25f), "192 / 219 / 244")
        shows(
            Place(Tone.Dark, solid = false, listOf(31, 61, 92)),
            "31 / 39 / 48",
            "0 145 255 / 0 145 255 / 2 146 255",
            "68 / 73 / 80",
        )
        // The reading leaves out the 0.97 of glass on a page, so its rows are brighter than these.
        // The accent in light lies between its rows at the darker grays.
        for (solid in listOf(null, true)) {
            val page = listOf(0, 128, 255)
            shows(
                Place(Tone.Light, solid, page),
                "174 / 212 / 252",
                "0 116 222 / 0 126 238 / 0 136 254",
            )
            shows(
                Place(Tone.Dark, solid, page),
                "30 / 59 / 89",
                "0 144 255 / 5 147 254 / 11 149 253",
            )
        }
    }
}
