package io.github.anastaci1a.localica.skin.glass

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.red
import org.junit.Assert.assertEquals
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
}
