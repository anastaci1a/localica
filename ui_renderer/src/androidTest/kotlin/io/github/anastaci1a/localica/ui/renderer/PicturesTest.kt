package io.github.anastaci1a.localica.ui.renderer

import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A list with a picture in each row, which comes when the test says so. */
class PicturesTest : Shown() {
    /** What each row asked for last. */
    private val files = mutableMapOf<String, CompletableDeferred<ImageBitmap>>()
    private var skin by mutableStateOf<Skin>(PlainSkin)

    // Two of 1000 by 1000 pixels, 4 bytes each, fit in.
    override val pictures =
        Pictures(9_000_000) { picture, _ ->
            CompletableDeferred<ImageBitmap>().also { files[picture.name] = it }.await()
        }

    @Before
    fun showRows() {
        val rows = List(200) { Action(Id("$it"), "Row $it", Picture("$it")) }
        show({ skin }) {
            Screen(Id("list"), "List", content = listOf(ElementList(Id("rows"), rows)))
        }
        compose.mainClock.autoAdvance = false
    }

    private fun settle() = repeat(60) { nextFrame() }

    private fun come(row: String, color: Int, side: Int = 1000) {
        val image = ImageBitmap(side, side).apply { asAndroidBitmap().eraseColor(color) }
        files.getValue(row).complete(image)
        nextFrame()
    }

    /** How many pixels of the window have [color]. */
    private fun pixels(color: Int) =
        compose.onRoot().captureToImage().toPixelMap().buffer.count { it == color }

    @Test
    fun aPictureFadesInWithoutMovingAnythingAndIsThereAtOnceWhenItIsKept() {
        val words = bounds("Row 0")
        come("0", Color.RED)
        assertEquals(0, pixels(Color.RED))
        // Everything around the picture is made anew while it fades in.
        skin = object : Skin by PlainSkin {}
        settle()
        val whole = pixels(Color.RED)
        assertTrue(whole > 0)
        assertEquals(words, bounds("Row 0"))
        // The rows are used again for other elements.
        scrollTo(100)
        nextFrame()
        assertEquals(0, pixels(Color.RED))
        settle()
        scrollTo(0)
        nextFrame()
        assertEquals(whole, pixels(Color.RED))
        settle()
        assertTrue(files.getValue("0").isCompleted)
    }

    @Test
    fun aLargerPlaceShowsWhatItHasUntilALargerPictureComes() {
        come("0", Color.RED, side = 8)
        settle()
        val small = pixels(Color.RED)
        skin =
            object : Skin by PlainSkin {
                override val spacing = PlainSkin.spacing.copy(picture = 99.dp)
            }
        settle()
        val large = pixels(Color.RED)
        assertTrue(large > small)
        come("0", Color.BLUE)
        assertEquals(large, pixels(Color.BLUE))
    }

    @Test
    fun aPlaceAsksForNothingUntilThePageNoLongerPasses() {
        pictures.passes.value = true
        scrollTo(100)
        nextFrame()
        assertNull(files["100"])
        pictures.passes.value = false
        nextFrame()
        assertTrue("100" in files)
    }

    @Test
    fun memoryHoldsNoMoreThanItsBytes() {
        for (row in 0..2) come("$row", Color.RED)
        assertNull(pictures.kept(Picture("0")))
    }
}
