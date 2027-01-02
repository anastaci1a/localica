package io.github.anastaci1a.localica.skin.glass

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.FrameLayout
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.util.lerp
import androidx.core.graphics.green
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric draws with the blur of Android, but not on a GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xxhdpi")
class WordsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun picture() = compose.runOnIdle { compose.activity.picture() }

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

    private val layers by lazy { GraphicsContext(FrameLayout(compose.activity)) }
    private var goal by mutableFloatStateOf(0f)
    private var rests = false
    private val page =
        Brush.horizontalGradient(listOf(Color.Black, Color.Cyan), startX = 300f, endX = 760f)
    private val words =
        Brush.linearGradient(
            listOf(Color.Blue, Color.Yellow, Color.Transparent, Color.Transparent),
            end = Offset(120f, 120f),
            tileMode = TileMode.Mirror,
        )
    private val sign =
        Brush.linearGradient(
            listOf(Color.Red, Color.Black),
            end = Offset(20f, 20f),
            tileMode = TileMode.Mirror,
        )

    /** Shows a menu of glass and its [own] button [at] a place, over a [page], with both words. */
    private fun flies(
        page: Brush,
        words: @Composable (Modifier) -> Unit,
        sign: @Composable (Modifier) -> Unit,
        own: Recipe = Recipe(Floating(clearGlaze), shape = CircleShape),
        at: Rect = button,
        source: Source = Source(),
        tone: Tone = Tone.Light,
        home: Boolean = false,
    ): Source {
        source.recipe = own
        val density = compose.density.density
        val from = Rect(at.topLeft * density, at.size * density)
        val way = Way(other = { from }, goal = { goal }, onRest = { rests = true }, source = source)
        val recipe = GlassSkin.recipe(Kind.Menu, Context(GroupKind.List, Kind.Page))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val below = rememberGraphicsLayer()
            val picture = rememberGraphicsLayer().also { source.picture = it }
            val look = Appearance(tone, solid = false, below)
            if (home) source.floors = listOf(below)
            val behind = Modifier.drawWithContent {
                below.record { drawRect(page) }
                drawLayer(below)
                source.flight?.let { drawLayer(it) }
                drawContent()
            }
            Box(Modifier.fillMaxSize().then(behind)) {
                val drawn =
                    if (source.taken && !source.covered)
                        Modifier.drawWithContent {
                            picture.record { this@drawWithContent.drawContent() }
                        }
                    else
                        own.material?.run { Modifier.rest(own.shape, fill = null, look) }
                            ?: Modifier
                sign(Modifier.offset(at.left.dp, at.top.dp).size(at.width.dp).then(drawn))
                val appears =
                    with(checkNotNull(recipe.material)) {
                        Modifier.appear(recipe.shape, recipe.fill, look, GlassSkin.motion, way)
                    }
                words(Modifier.size(menu.width.dp, menu.height.dp).then(appears))
            }
        }
        return source
    }

    private fun Bitmap.colors() =
        FloatArray(700 * 1000 * 3) {
            (getPixel(it / 3 % 700, it / 3 / 700) shr 8 * (it % 3) and 255).toFloat()
        }

    /** The last frame of a flight, which lasts longer than these [millis], is that of rest. */
    private fun assertEnds(to: Float, millis: Long, near: Float = 1f) {
        goal = to
        picture()
        rests = false
        compose.mainClock.advanceTimeBy(millis)
        assertFalse(rests)
        var last: Bitmap
        do {
            last = picture()
            compose.mainClock.advanceTimeByFrame()
        } while (!rests)
        compose.mainClock.advanceTimeByFrame()
        assertArrayEquals("$to", picture().colors(), last.colors(), near)
    }

    @Test
    fun `the last frame of a flight has the pixels of rest`() {
        flies(
            SolidColor(Color.Cyan),
            { BasicText("Select", it.padding(24.dp)) },
            { BasicText("Go", it.padding(12.dp)) },
        )
        for (to in listOf(1f, 0f)) assertEnds(to, millis = 950)
    }

    @Test
    fun `a row is lifted out of its place and back into it without a jump`() {
        val row = Rect(Offset(x = 40f, y = 260f), button.size)
        val source =
            flies(
                SolidColor(Color.Cyan),
                { Box(it) },
                { BasicText("Go", it.background(Color.Red).padding(12.dp)) },
                Recipe(),
                row,
                Source(stays = true),
            )
        val rest = picture().colors()
        goal = 1f
        while (!source.taken) compose.mainClock.advanceTimeByFrame()
        assertArrayEquals(rest, picture().colors(), 1f)
        assertEnds(to = 1f, millis = 400)
        // It is 52 dp wide now, and its shadow lies around it.
        val held = picture()
        fun beside(dp: Int) = Color(held.getPixel((row.right.toInt() + dp) * 3, 282 * 3))
        assertEquals(Color.Red, beside(3))
        assertTrue(beside(5).green < 0.9f)
        // Far from the menu, it fades to nothing.
        val below = held.getPixel(row.center.x.toInt() * 3, (row.bottom.toInt() + 40) * 3)
        assertTrue(Color(below).green > 0.95f)
        assertEnds(to = 0f, millis = 200)
        assertArrayEquals(rest, picture().colors(), 0f)
    }

    /**
     * Two copies cover a pixel more than one does, but not where that covers it whole or not at
     * all.
     */
    @Test
    fun `the first frame of a menu that closes is heavier only where it is half clear`() {
        val row = Rect(Offset(x = 40f, y = 260f), button.size)
        flies(
            SolidColor(Color.Cyan),
            { BasicText("Select", it.padding(24.dp)) },
            {
                Box(it.background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black))))
            },
            Recipe(),
            row,
            Source(stays = true),
            home = true,
        )
        goal = 1f
        picture()
        compose.mainClock.advanceTimeBy(1000)
        val open = picture()
        goal = 0f
        picture()
        compose.mainClock.advanceTimeByFrame()
        val closes = picture()
        var heavier = 0
        for (y in 0 until 1000) for (x in 0 until 700) {
            val one = open.getPixel(x, y).green
            val two = closes.getPixel(x, y).green
            assertTrue("$x $y $one $two", two in one * one / 255 - 2..one + 2)
            if (two < one - 2) heavier++
        }
        assertTrue(heavier > 1000)
        // With nothing left on top the picture in the page still moves, and ends as the row.
        compose.mainClock.advanceTimeBy(300)
        val late = picture().colors()
        assertEnds(to = 0f, millis = 50, near = 2f)
        assertFalse(late.contentEquals(picture().colors()))
    }

    /** What a layer fades it rounds once more, to one level for all that is nearly the same. */
    @Test
    fun `a dark menu that is hardly there yet has no steps over a dark page`() {
        val middle = Rect(Offset(menu.width / 2, menu.height / 2), radius = 22f)
        flies(
            SolidColor(Color(0xFF141414)),
            { Box(it) },
            { Box(it) },
            Recipe(),
            middle,
            Source(stays = true),
            Tone.Dark,
        )
        fun mean() =
            picture().run {
                (0 until 900).map { getPixel(366 + it % 30, 342 + it / 30).red }.average().toFloat()
            }
        val page = mean()
        goal = 1f
        compose.mainClock.advanceTimeByFrame()
        val flight = Flight(way = 0f, corner = 0f).apply { hold(time = 0, open = true) }
        val fades =
            List(10) {
                compose.mainClock.advanceTimeByFrame()
                checkNotNull(flight.at(it * 16_000_000L)).way to mean()
            }
        compose.mainClock.advanceTimeBy(1000)
        val rest = mean()
        for ((way, mean) in fades) assertEquals(lerp(page, rest, 0.02f + 0.98f * way), mean, 0.1f)
    }

    @Test
    fun `the first frame of a flight out of a button without glass has the pixels of rest`() {
        val source =
            flies(
                SolidColor(Color.Cyan),
                { BasicText("Select", it.padding(24.dp)) },
                { BasicText("Go", it.padding(12.dp)) },
                Recipe(),
            )
        val rest = picture().colors()
        goal = 1f
        while (!source.taken) compose.mainClock.advanceTimeByFrame()
        assertArrayEquals(rest, picture().colors(), 1f)
    }

    /** What lies on a piece of this [size] when it is so [strong]: what a [brush] fills it with. */
    private fun DrawScope.fill(brush: Brush, size: Size, strong: Float): GraphicsLayer {
        val what = layers.createGraphicsLayer()
        what.renderEffect = soft(4 * (1 - strong) * density)
        what.alpha = strong
        what.record((size * density).roundToIntSize()) { drawRect(brush) }
        return what
    }

    /** Draws [what] lies on a [piece], larger by the [zoom] from the middle of its top. */
    private fun DrawScope.lay(piece: Piece, zoom: Float, what: GraphicsLayer) {
        val edge = RoundRect(piece.box * 3f, CornerRadius(piece.corner * 3))
        val (x, y) = piece.box.topCenter * 3f
        scale(zoom, Offset(x, y)) {
            clipPath(Path().apply { addRoundRect(edge) }) {
                translate(x, y) {
                    scale(piece.scale, Offset.Zero) {
                        translate(-what.size.width / 2f) { drawLayer(what) }
                    }
                }
            }
        }
    }

    private operator fun Rect.times(by: Float) = Rect(topLeft * by, size * by)

    private fun Offset.way() = this / getDistance().coerceAtLeast(0.001f)

    /**
     * Holds a picture to the steps of docs/glass_flight.md: both pieces are drawn plainly, and then
     * each pixel is looked up where the lens bends it to, at the depth that iOS has there. From
     * there the glass bends the page once more.
     */
    @Test
    fun `a flight shows what lies on both pieces through its lens`() {
        flies(page, { Box(it.background(words)) }, { Box(it.background(sign)) })
        goal = 1f
        picture()
        // The first of these six frames begins the flight.
        compose.mainClock.advanceTimeBy(96)
        val seen = picture()
        compose.mainClock.advanceTimeBy(3000)
        val rest = picture()

        val time = 80 * MILLIS
        val flight = Flight(way = 0f, corner = 0.5f, high = 20f)
        flight.open(time = 0, round = 26 / menu.width, kick = 80f, lens(menu, density = 1f))
        val now = checkNotNull(flight.at(time))
        val side = 780
        val all = IntSize(side, side)
        val plain =
            drawn(all) {
                val zoom = now.zoomed(menu.height)
                val low = fill(words, menu, now.way)
                val top = fill(sign, button.size, 1 - now.way)
                val both = layers.createGraphicsLayer()
                both.renderEffect = soft(4 * now.zoom * density)
                both.record(all) {
                    lay(now.menu(menu, button, 1f), zoom, low)
                    lay(now.button(menu, button, 22f, 1f), zoom, top)
                }
                drawLayer(both)
            }
        val colors =
            listOf<(Int) -> Int>(AndroidColor::red, AndroidColor::green, AndroidColor::blue)
        fun part(of: (Int) -> Float) =
            List(side) { y -> FloatArray(side) { of(plain.getPixel(it, y)) } }
        val clear = part { 1 - AndroidColor.alpha(it) / 255f }
        val parts = colors.map { color -> part { color(it) * AndroidColor.alpha(it) / 255f } }

        val glass = flight.glass(time)
        val (deep) = MeltTest().run { glass.depths() }
        val boxes = listOf(glass, checkNotNull(glass.other)).map { it.box() }
        val left = boxes.minOf { it.left }
        val top = boxes.minOf { it.top }
        val box = Rect(left, top, boxes.maxOf { it.right }, boxes.maxOf { it.bottom })
        val (high, far) = now.glass(menu, button.size, 1f).inner
        fun way(at: Offset): Offset {
            val (right, down) = listOf(Offset(1f, 0f), Offset(0f, 1f))
            return Offset(deep(at - right) - deep(at + right), deep(at - down) - deep(at + down))
        }
        fun bend(at: Offset, high: Float, far: Float): Float {
            val t = minOf(deep(at) / high, 1f)
            return 3 * far * (1 - sqrt(t * (2 - t)))
        }
        for (y in 0 until side step 7) for (x in 0 until side step 7) {
            val at = Offset(x + 0.5f, y + 0.5f)
            // Above this lies the line of light.
            if (deep(at) < 2) continue
            val round = (at - box.center).run { copy(y = this.y * box.width / box.height) }
            val both = (way(at).way() + round.way()) / 2f
            val bent = at + both * bend(at, now.high, now.far * far / -75)
            val own = (bent + way(bent).way() * bend(bent, high, far)).x.toInt()
            // Where no words lie on the menu at rest. The page is the same all the way down.
            val below = rest.getPixel(own, 120 + (120 - own).mod(480))
            for ((color, part) in colors.zip(parts)) {
                val expected = part.at(bent) + clear.at(bent) * color(below)
                assertEquals("$at", expected, color(seen.getPixel(x, y)).toFloat(), 4f)
            }
        }
    }
}
