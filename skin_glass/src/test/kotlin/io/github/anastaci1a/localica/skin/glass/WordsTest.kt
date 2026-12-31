package io.github.anastaci1a.localica.skin.glass

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric draws with the blur of Android, but not on a GPU. */
@RunWith(RobolectricTestRunner::class)
class WordsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun picture(): Bitmap = compose.runOnIdle {
        val window = compose.activity.window
        window.decorView
            .run { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
            .also {
                PixelCopy.request(window, it, {}, Handler(Looper.getMainLooper()))
            }
    }

    @Test
    fun `words come out of the same blur as one that Android works out in each frame`() {
        var formed by mutableFloatStateOf(0f)
        var apart = 0
        val plain = Modifier.graphicsLayer {
            val blur = radius(10 * (1 - formed) * density)
            alpha = formed
            renderEffect = BlurEffect(blur, blur, TileMode.Decal)
        }
        compose.setContent {
            Row(Modifier.fillMaxSize().background(Color.White)) {
                for (way in listOf(plain, Modifier.fades { formed })) {
                    val room = Modifier.onSizeChanged { apart = it.width }.padding(40.dp)
                    BasicText("Select", room.then(way).clip(RectangleShape).padding(12.dp))
                }
            }
        }
        // Each takes a smaller picture than the one before it, as when glass goes.
        for (share in listOf(0.9f, 0.5f, 0.3f, 0.1f)) {
            formed = share
            val seen = picture()
            for (y in 0 until apart) for (x in 0 until apart) {
                val expected = seen.getPixel(x, y).red
                assertEquals(
                    "$share $x $y",
                    expected.toFloat(),
                    seen.getPixel(x + apart, y).red.toFloat(),
                    2f,
                )
            }
        }
    }

    private fun Bitmap.colors() =
        FloatArray(700 * 700 * 3) {
            (getPixel(it / 3 % 700, it / 3 / 700) shr 8 * (it % 3) and 255).toFloat()
        }

    @Test
    fun `the last frame of a flight has the pixels of rest`() {
        var goal by mutableFloatStateOf(0f)
        var rests = false
        val source = Source()
        source.recipe = Recipe(Floating, shape = CircleShape)
        val button = Rect(525f, 0f, 641f, 116f)
        val way =
            Way(other = { button }, goal = { goal }, onRest = { rests = true }, source = source)
        val menu = GlassSkin.recipe(Kind.Menu, Context(GroupKind.List, Kind.Page))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val page = rememberGraphicsLayer()
            val sign = rememberGraphicsLayer().also { source.picture = it }
            val look = Appearance(Tone.Light, solid = false, page)
            val behind = Modifier.drawWithContent {
                page.record { drawRect(Color.Cyan) }
                drawLayer(page)
                drawContent()
            }
            Box(Modifier.fillMaxSize().then(behind)) {
                val drawn =
                    if (source.taken)
                        Modifier.drawWithContent {
                            sign.record { this@drawWithContent.drawContent() }
                        }
                    else with(Floating) { Modifier.rest(CircleShape, fill = null, look) }
                BasicText("Go", Modifier.offset(200.dp).size(44.dp).then(drawn).padding(12.dp))
                val appears =
                    with(checkNotNull(menu.material)) {
                        Modifier.appear(menu.shape, menu.fill, look, GlassSkin.motion, way)
                    }
                BasicText("Select", Modifier.size(244.dp, 238.dp).then(appears).padding(24.dp))
            }
        }
        for (to in listOf(1f, 0f)) {
            goal = to
            picture()
            rests = false
            compose.mainClock.advanceTimeBy(950)
            assertFalse(rests)
            var last: Bitmap
            do {
                last = picture()
                compose.mainClock.advanceTimeByFrame()
            } while (!rests)
            compose.mainClock.advanceTimeByFrame()
            assertArrayEquals("$to", picture().colors(), last.colors(), 1f)
        }
    }
}
