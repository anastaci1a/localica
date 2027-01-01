package io.github.anastaci1a.localica.skin.glass

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.red
import kotlin.time.DurationUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Android blurs the shadow's picture on the processor, here as on a phone. */
@RunWith(RobolectricTestRunner::class)
class PassingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `beside a page lies one Gaussian all the way, and nothing at rest`() {
        var at by mutableFloatStateOf(0f)
        compose.setContent {
            // The room at the left shows what a page at rest would still have beside it.
            Box(Modifier.fillMaxSize().background(Color.White).padding(start = 40.dp)) {
                Box(Modifier.fillMaxSize().slide(RoundedCornerShape(40.dp)) { at })
            }
        }
        // Of 255 levels .04, times the part of a Gaussian 12 wide that lies beyond 6, 12 and 24.
        val shadow = floatArrayOf(3.15f, 1.62f, 0.23f)
        val expected = mapOf(0.25f to shadow, 0.75f to shadow, 1f to FloatArray(3))
        for ((way, levels) in expected) {
            at = way
            val seen = compose.runOnIdle {
                val window = compose.activity.window
                window.decorView
                    .run { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
                    .also { PixelCopy.request(window, it, {}, Handler(Looper.getMainLooper())) }
            }
            val density = compose.density.density
            val room = 40 * density
            val edge = room + (1 - way) * (seen.width - room)
            val rows = seen.height / 4 until seen.height * 3 / 4
            val found =
                listOf(6, 12, 24).map { far ->
                    val x = (edge - far * density).toInt()
                    rows.map { 255 - seen.getPixel(x, it).red }.average().toFloat()
                }
            assertArrayEquals("$way $found", levels, found.toFloatArray(), 0.15f)
        }
    }

    @Test
    fun `a tab is full before the one below it starts to fade`() {
        for ((time, expected) in
            listOf(
                // Opacity and scale of the new tab, then of the old one, by steps of the springs.
                0f to floatArrayOf(0f, 0.9933f, 1f, 1f),
                0.05f to floatArrayOf(0f, 0.9933f, 1f, 0.99688f),
                0.1165f to floatArrayOf(0.8210f, 0.99453f, 1f, 0.99410f),
                0.183f to floatArrayOf(0.9864f, 0.99694f, 1f, 0.99344f),
                0.2495f to floatArrayOf(0.9992f, 0.99853f, 0.1790f, 0.99332f),
                0.316f to floatArrayOf(1f, 0.99934f, 0.0136f, 0.9933f),
                0.467f to floatArrayOf(1f, 0.99991f, 0f, 0.9933f),
            )) {
            val new = time / fade.lasts.toDouble(DurationUnit.SECONDS).toFloat()
            val seen = listOf(new, 1 + new).flatMap { listOf(fade.alpha(it), fade.scale(it)) }
            assertArrayEquals("$time", expected, seen.toFloatArray(), 1e-4f)
        }
    }
}
