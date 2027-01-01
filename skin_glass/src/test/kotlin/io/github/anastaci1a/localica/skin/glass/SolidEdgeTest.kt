package io.github.anastaci1a.localica.skin.glass

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.green
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Tone
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

private const val HIGH = 62
private val gray = Color(red = 242, green = 242, blue = 247)
private val red = Color(red = 255, green = 56, blue = 60, alpha = 128)

@RunWith(RobolectricTestRunner::class)
class SolidEdgeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /** A solid pill on a [page], [moved] by a part of a pixel. */
    private data class Look(
        val tone: Tone = Tone.Light,
        val fill: Shade? = null,
        val page: Color = gray,
        val wide: Int = 250,
        val moved: Float = 0f,
    )

    private var look by mutableStateOf(Look())

    private fun shows() = compose.setContent {
        val appearance = Appearance(look.tone, solid = true, rememberGraphicsLayer())
        val place =
            Modifier.offset(HIGH.dp, HIGH.dp).size(look.wide.dp, HIGH.dp).graphicsLayer {
                translationX = look.moved
                translationY = look.moved
            }
        Box(Modifier.fillMaxSize().background(look.page)) {
            Box(with(Floating(::clearFace)) { place.rest(CircleShape, look.fill, appearance) })
        }
    }

    /** How green the [next] look is at [places] in dp from the corner of the pill. */
    private fun greens(next: Look, places: List<Offset>): FloatArray {
        look = next
        val drawn = compose.runOnIdle { compose.activity.picture() }
        fun pixel(at: Float) = ((HIGH + at) * compose.density.density).toInt()
        return places
            .map { drawn.getPixel(pixel(it.x), pixel(it.y)).green.toFloat() }
            .toFloatArray()
    }

    @Test
    fun `it has a shadow in light, and light at two corners in the color of its fill`() {
        shows()
        // Below, above and beside it, then its line from the upper left end clockwise.
        val places =
            listOf(125f to 62.5f, 125f to -0.5f, -0.5f to 31f) +
                listOf(9.4f to 9.4f, 240.6f to 9.4f, 240.6f to 52.6f, 9.4f to 52.6f)
        val now = Build.VERSION.SDK_INT
        try {
            for ((sdk, next, wanted) in
                listOf(
                    Triple(now, Look(), "226 234 230 251 242 248 242"),
                    Triple(now, Look(Tone.Dark), "242 242 242 54 20 46 20"),
                    Triple(now, Look(fill = Shade(red, red)), "226 234 230 199 149 186 149"),
                    Triple(Build.VERSION_CODES.S, Look(), "226 234 233 242 242 242 242"),
                )) {
                ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk)
                val found = greens(next, places.map { (x, y) -> Offset(x, y) })
                val colors = wanted.split(" ").map { it.toFloat() }.toFloatArray()
                assertArrayEquals("$sdk $next ${found.toList()}", colors, found, 2f)
            }
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", now)
        }
    }

    @Test
    fun `no page shows through it between two pixels`() {
        shows()
        for (wide in listOf(HIGH, 250)) for (moved in listOf(0.25f, 0.5f, 0.75f)) {
            val inside =
                (0..wide * 2)
                    .flatMap { x -> (0..HIGH * 2).map { Offset(x / 2f, it / 2f) } }
                    .filter {
                        (it - Offset(it.x.coerceIn(31f, wide - 31f), 31f)).getDistance() < 29
                    }
            val found = greens(Look(page = Color.Black, wide = wide, moved = moved), inside)
            assertEquals("$wide $moved", 242f, found.min())
        }
    }
}
