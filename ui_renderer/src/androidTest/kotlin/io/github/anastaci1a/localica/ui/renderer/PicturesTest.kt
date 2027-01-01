package io.github.anastaci1a.localica.ui.renderer

import android.graphics.Color
import androidx.compose.animation.core.snap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color.Companion.Red
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.experimental.categories.Category

/** Nothing fades, so what shows is in its own color at its turn. */
private object Quick : Skin by Marked {
    override val motion =
        object : Motion by PlainSkin.motion {
            override fun <T> move() = snap<T>()
        }
}

/** Its light is easy to tell. It counts how often that is [asked]. */
private open class Lit(private val brush: Brush = SolidColor(Red)) : Hearing() {
    var asked = 0

    override val motion =
        object : Motion by PlainSkin.motion {
            override val wave
                get() = 1f.also { asked++ }
        }

    override fun light(
        color: androidx.compose.ui.graphics.Color,
        gray: androidx.compose.ui.graphics.Color,
    ) = brush
}

/** A list with a picture in each row, which comes when the test says so. */
class PicturesTest : Shown() {
    /** What each row asked for last. */
    private val files = mutableMapOf<String, CompletableDeferred<ImageBitmap?>>()
    private var skin by mutableStateOf<Skin>(PlainSkin)
    private var page by mutableStateOf("list")
    private var view by mutableStateOf("rows")
    private var previews by mutableStateOf(emptyList<Int>())

    // Two of 1000 by 1000 pixels, 4 bytes each, fit in.
    override val pictures =
        Pictures(9_000_000) { picture, _ ->
            CompletableDeferred<ImageBitmap?>().also { files[picture.name] = it }.await()
        }

    @Before
    fun showRows() {
        show({ skin }) {
            val rows =
                List(200) { Action(Id("$it"), "Row $it", Picture("$it", previews.getOrNull(it))) }
            val list = Screen(Id(page), "List", content = listOf(ElementList(Id(view), rows)))
            if (page == "dialog") Screen(Id("below"), "", opens = Dialog(list, "Close")) else list
        }
        clock.autoAdvance = false
    }

    private fun settle() = repeat(60) { nextFrame() }

    /** On the main thread, as in the app: under the rule the page goes on where this is called. */
    private fun CompletableDeferred<ImageBitmap?>.give(image: ImageBitmap?) {
        compose.runOnUiThread { complete(image) }
    }

    private fun come(row: String, color: Int, side: Int = 1000) {
        val image = ImageBitmap(side, side).apply { asAndroidBitmap().eraseColor(color) }
        files.getValue(row).give(image)
        nextFrame()
    }

    /** How many pixels of the window have [color]. */
    private fun pixels(color: Int) = picture().buffer.count { it == color }

    /** Whether the first line of pixels in [color] starts farther in than one below it. */
    private fun round(color: Int): Boolean {
        val window = picture()
        val starts = window.buffer.indices.filter { window.buffer[it] == color }
        return starts.first() % window.width > starts.minOf { it % window.width }
    }

    /** Whether the words of [row] show. A soft edge can have the text color of the other tone. */
    private fun reads(row: String): Boolean {
        val color = PlainSkin.colors.text.light.toArgb()
        val node = compose.onNodeWithText("Row $row")
        return node.captureToImage().toPixelMap().buffer.any { it == color }
    }

    /** Whether all of [row] is in the window. One that is built ahead has no place yet. */
    private fun whole(row: String) =
        compose.onAllNodesWithText("Row $row").fetchSemanticsNodes().any {
            it.layoutInfo.isPlaced && it.boundsInRoot.height >= it.size.height
        }

    @Test
    @Category(Pixels::class)
    fun aPageThatOpensShowsAllFromTheTopOnceNothingInViewIsAwaited() {
        skin = Quick
        nextFrame()
        val rows = files.keys.toList()
        // One is broken.
        files.getValue("1").give(null)
        for (row in rows - "0" - "1") come(row, Color.RED)
        assertFalse(reads("0"))
        assertEquals(0, pixels(Color.RED))
        come("0", Color.RED)
        repeat(8) { nextFrame() }
        assertTrue(reads("1"))
        val last = rows.last(::whole)
        assertFalse(reads(last))
        settle()
        assertTrue(reads(last))
    }

    @Test
    @Category(Pixels::class)
    fun aPageThatMovesOrIsShownAgainHidesNoWords() {
        assertFalse(reads("1"))
        scrollBy(100f)
        repeat(3) { nextFrame() }
        assertTrue(reads("1"))
        page = "other"
        nextFrame()
        assertFalse(reads("1"))
        page = "list"
        nextFrame()
        assertTrue(reads("1"))
    }

    @Test
    @Category(Pixels::class)
    fun anotherViewOfThePageOpensAtItsTopAndOneThatWasShownHidesNoWords() {
        skin = Quick
        settle()
        scrollBy(1000f)
        view = "sorted"
        repeat(2) { nextFrame() }
        assertTrue(whole("0"))
        assertFalse(reads("0"))
        settle()
        assertTrue(reads("0"))
        view = "rows"
        repeat(2) { nextFrame() }
        assertTrue(reads("0"))
    }

    @Test
    @Category(Pixels::class)
    fun aPictureFadesInWithoutMovingAnythingAndIsThereAtOnceWhenItIsKept() {
        // The page no longer waits.
        settle()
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
    @Category(Pixels::class)
    fun aPictureAndTheLightBeforeItHaveRoundCorners() {
        skin = Lit()
        settle()
        assertTrue(round(Color.RED))
        come("0", Color.BLUE)
        settle()
        assertTrue(round(Color.BLUE))
    }

    /**
     * How Android lays a gradient of one alpha on any color. Rounding and dither each move both
     * ends of both steps by up to half a level: 4 in all.
     */
    @Test
    @Category(Pixels::class)
    fun theLightChangesACoverOfAnyColorAsMuchAsAGrayOne() {
        previews =
            listOf("#000000", "#402010", "#47B285", "#FFD060", "#FAFAFA").map(Color::parseColor)
        for (look in listOf(PlainSkin, GlassSkin)) for (dark in listOf(false, true)) {
            night = dark
            skin =
                object : Skin by look {
                    override val motion =
                        object : Motion by look.motion {
                            // So a cover has a whole one.
                            override val wave = 0.05f
                        }
                }
            settle()
            val window = picture()
            val steps =
                List(previews.size + 1) {
                    val row = compose.onNodeWithText("Row $it").fetchSemanticsNode().boundsInRoot
                    val part = window.width / 16
                    val line = List(part) { x -> window[part + x, row.center.y.toInt()].green }
                    line.max() - line.min()
                }
            for (step in steps) assertEquals("$look, $dark, $steps", steps.last(), step, 4 / 255f)
            assertTrue("$look, $dark, $steps", steps.min() > 10 / 255f)
        }
    }

    /** Compose draws a layer again without what lies in it, also while a list scrolls. */
    @Test
    @Category(Pixels::class)
    fun theLightGoesOnWhileThePageMovesUntilNothingWaits() {
        // From red to blue and red, which is magenta.
        val colors = listOf(Red, Red.copy(blue = 1f))
        val look = Lit(Brush.horizontalGradient(colors, tileMode = TileMode.Repeated))
        skin = look
        // How blue one place was at the time 0, which is the same unless the light rests or jumps.
        val starts = mutableListOf<Float>()
        fun goesOn(frames: Int) {
            repeat(frames) { nextFrame() }
            val line = picture().run { List(height) { get(width / 10, it) } }
            val blue = line.first { it.green == 0f }.blue
            starts += (blue + clock.currentTime / 600f) % 1
        }
        goesOn(3)
        // Its words are covered too, and in the layer of their row.
        look.drawn = 0
        goesOn(1)
        assertEquals(0, look.drawn)
        scrollBy(1000f)
        goesOn(4)
        // The page comes to rest on the way.
        goesOn(250)
        finger {
            down(center)
            moveBy(Offset(0f, -height / 4f))
        }
        goesOn(60)
        assertEquals(starts.min(), starts.max(), 3 / 255f)
        for (file in files.values) file.give(null)
        repeat(2) {
            look.asked = 0
            nextFrame()
            picture()
        }
        assertEquals(0, look.asked)
    }

    @Test
    @Category(Pixels::class)
    fun aLargerPlaceShowsWhatItHasUntilALargerPictureComes() {
        settle()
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
    @Category(LinesAhead::class)
    fun aPlaceAsksOnlyWhereTheThumbLandsAndThePicturesThereComeTogether() {
        skin = Quick
        scrollBy(1f)
        nextFrame()
        clock.autoAdvance = true
        bar.performTouchInput {
            down(center)
            moveBy(Offset(0f, 9999f))
        }
        waitFor("Row 199")
        compose.waitUntil { "199" in files }
        clock.autoAdvance = false
        assertNull(files["100"])
        assertTrue(reads("199"))
        come("199", Color.RED)
        repeat(8) { nextFrame() }
        assertEquals(0, pixels(Color.RED))
        for (file in files.values) file.give(null)
        repeat(20) { nextFrame() }
        assertTrue(pixels(Color.RED) > 0)
    }

    @Test
    @Category(Pixels::class)
    fun theLightEndsWhereItsListDoes() {
        skin =
            object : Skin by Lit() {
                // Higher than the window, so the list cuts its cover.
                override val spacing = PlainSkin.spacing.copy(picture = 2000.dp)
            }
        page = "dialog"
        settle()
        val end = compose.onNodeWithText("Row 0").fetchSemanticsNode().boundsInRoot.bottom
        val window = picture()
        assertEquals(end, window.buffer.lastIndexOf(Color.RED) / window.width + 1f)
    }

    @Test
    fun memoryHoldsNoMoreThanItsBytes() {
        for (row in 0..2) come("$row", Color.RED)
        assertNull(pictures.kept(Picture("0")))
    }
}
