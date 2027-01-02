package io.github.anastaci1a.localica.skin.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Tone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScatterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /**
     * Fades a [color] to nothing over a [page], as a gradient or as a picture below a bar. At most
     * so many [rows] are like the one above them. White and black have the most, as nothing but how
     * much they cover can move.
     */
    private data class Fading(
        val color: Color,
        val page: Int,
        val scrolls: Boolean = false,
        val rows: Int = 2,
    )

    private val fades = run {
        val white = Color.White.copy(alpha = 0.1f)
        // The shadow of a green lens.
        val green = Color(red = 0.384f, green = 0.516f, blue = 0.417f, alpha = 0.18f)
        listOf(
            Fading(white, page = 0, rows = 3),
            Fading(white, page = 44, rows = 8),
            Fading(Color.Black.copy(alpha = 0.1f), page = 255, rows = 3),
            Fading(green, page = 44),
            Fading(green, page = 255),
            Fading(Color.White, page = 28, scrolls = true),
            Fading(gray(44), page = 28, scrolls = true),
            Fading(gray(44), page = 255, scrolls = true),
            Fading(gray(242), page = 250, scrolls = true),
        )
    }

    private fun gray(level: Int) = Color(level, level, level)

    /** A gradient without Android's own scatter, as the shadow of a lens has it. */
    private fun Modifier.gradient(color: Color) = drawBehind {
        val colors = listOf(color, color.copy(alpha = 0f))
        val paint = Paint().apply { asFrameworkPaint().isDither = false }
        scattered(LinearGradientShader(Offset.Zero, Offset(0f, size.height), colors))
            .applyTo(size, paint, alpha = 1f)
        drawContext.canvas.drawRect(size.toRect(), paint)
    }

    @Composable
    private fun Scrolls(color: Color) {
        val look = Appearance(Tone.Dark, solid = true, rememberGraphicsLayer())
        val scroll = rememberScrollState(initial = 100)
        val ends =
            with(GlassBars(look, last = null)) {
                Modifier.fade(page = null, look, { 64.dp }, { 54.dp }, scroll)
            }
        Box(ends.verticalScroll(scroll)) { Box(Modifier.background(color).size(30.dp, 900.dp)) }
    }

    @Test
    fun `what fades has no bands, whatever its color and the page`() {
        compose.setContent {
            Row {
                for ((color, page, scrolls) in fades) {
                    Box(Modifier.background(gray(page)).size(30.dp, 240.dp)) {
                        if (scrolls) Scrolls(color) else Box(Modifier.fillMaxSize().gradient(color))
                    }
                }
            }
        }
        val drawn = compose.runOnIdle { compose.activity.picture() }
        val (wide, high) = with(compose.density) { 30.dp.roundToPx() to 240.dp.roundToPx() }
        val bands =
            fades.withIndex().associate { (at, fading) ->
                val whole = (if (fading.scrolls) fading.color else gray(fading.page)).toArgb()
                var even = 0
                fading to
                    (0 until high)
                        .map { y -> List(wide) { drawn.getPixel(at * wide + it, y) }.distinct() }
                        .zipWithNext { above, row ->
                            even =
                                if (row == above && row.size == 1 && row[0] != whole) even + 1
                                else 0
                            even
                        }
                        .max()
            }
        assertEquals(emptyMap<Fading, Int>(), bands.filter { (fading, rows) -> rows > fading.rows })
    }

    /**
     * The light of a page that is loading is never still, and in the plain skin letters end in a
     * gradient, so their steps do not show. The colors of a melt are numbers. What scrolls on glass
     * goes through the scatter with its edges.
     */
    @Test
    fun `every other gradient and program goes through the scatter`() {
        val past = Regex("""(?<!scattered\()\b(RuntimeShader|\w*Gradient\w*)\(""")
        val found =
            File("..")
                .listFiles()!!
                .flatMap { it.resolve("src/main").walk() }
                .filter { it.extension == "kt" }
                .flatMap { file ->
                    past.findAll(file.readText()).map { file.name to it.groupValues[1] }
                }
        assertEquals(
            setOf(
                "Edge.kt" to "LinearGradientShader",
                "Melt.kt" to "RuntimeShader",
                "PlainSkin.kt" to "horizontalGradient",
                "Scatter.kt" to "RuntimeShader",
                "Skin.kt" to "verticalGradient",
            ),
            found.toSet(),
        )
    }
}
