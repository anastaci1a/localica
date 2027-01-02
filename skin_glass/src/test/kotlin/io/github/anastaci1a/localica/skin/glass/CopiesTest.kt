package io.github.anastaci1a.localica.skin.glass

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.RenderNode
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.node.Ref
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Tone
import java.lang.reflect.Proxy
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

internal fun Activity.picture(): Bitmap =
    window.decorView
        .run { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
        .also { PixelCopy.request(window, it, {}, Handler(Looper.getMainLooper())) }

@RunWith(RobolectricTestRunner::class)
class CopiesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun picture() = compose.runOnIdle { compose.activity.picture() }

    @Test
    fun `a part has the first place where it lies on no other`() {
        for (columns in 0 until 256) for (wide in 1..3) {
            val taken = (0 until 8).filter { columns shr it and 1 == 1 }
            val first = (0..8).first { from -> taken.none { it in from until from + wide } }
            assertEquals("$taken $wide", first, free(taken.map { it..it }, wide))
        }
    }

    /** Off a phone Android blurs with boxes, so this holds each part to what its GPU works out. */
    @Test
    fun `parts beside each other are each a Gaussian of their own width`() {
        val lies = IntRect(IntOffset(1, 1), IntSize(600, 300))
        // The narrowest, one that the page cuts, and the widest.
        val parts =
            listOf(
                IntRect(302, 102, 501, 301).within(lies) to 0.5f,
                IntRect(-4, -3, 201, 181).within(lies) to 3.9f,
                IntRect(201, 62, 700, 400).within(lies) to 20f,
            )
        val random = Random(1)
        val white = List(50) { BooleanArray(100) { random.nextBoolean() } }
        compose.setContent {
            val page = rememberGraphicsLayer().apply { topLeft = lies.topLeft }
            val refs = parts.map { Ref<Part>() }
            Canvas(refs.fold(Modifier.fillMaxSize()) { all, ref -> all.then(Shares(ref)) }) {
                page.record(size = lies.size) {
                    for (y in 0 until 50) for (x in 0 until 100) {
                        val color = if (white[y][x]) Color.White else Color.Black
                        drawRect(color, Offset(6f * x, 6f * y), Size(6f, 6f))
                    }
                }
                parts.forEachIndexed { row, (seen, wide) ->
                    val blurred = refs[row].value!!.run { blurred(page, seen, wide) }
                    translate(top = 200f * row) {
                        clipRect(right = seen.width / 2f, bottom = seen.height / 2f) { blurred() }
                    }
                }
            }
        }
        val drawn = picture()
        parts.forEachIndexed { row, (seen, wide) ->
            val far = -60..60
            val shares = far.map { exp(-it * it / (2 * wide * wide)) }
            val (width, height) = seen.size / 2
            val across =
                List(height) { y ->
                    List(width) { x ->
                        far.sumOf { by ->
                            val from = (x + by).coerceIn(0, width - 1) + seen.left / 2
                            val lit = white[(y + seen.top / 2) / 3][from / 3]
                            if (lit) 255.0 * shares[by + 60] else 0.0
                        } / shares.sum()
                    }
                }
            for (y in 0 until height) for (x in 0 until width) {
                val expected =
                    far.sumOf { across[(y + it).coerceIn(0, height - 1)][x] * shares[it + 60] } /
                        shares.sum()
                val found = drawn.getPixel(x, y + 200 * row).red
                assertEquals("$row $x $y", expected.roundToInt().toFloat(), found.toFloat(), 1f)
            }
        }
    }

    @Test
    fun `glass shows its page of the same frame as that moves and as other glass goes`() {
        var below by mutableIntStateOf(0)
        var glass by mutableIntStateOf(3)
        val places = listOf(0, 300, 600)
        compose.setContent {
            val page = rememberGraphicsLayer()
            val shows = Modifier.drawWithContent {
                page.record { this@drawWithContent.drawContent() }
                drawLayer(page)
            }
            Box(shows.fillMaxSize().background(Color.White)) {
                Box(Modifier.offset { IntOffset(below, 0) }.size(80.dp).background(Color.Black))
            }
            val appearance = Appearance(Tone.Light, solid = false, page)
            for (at in places.takeLast(glass)) key(at) {
                val room = Modifier.offset { IntOffset(at, 0) }.size(60.dp)
                Box(with(Floating(clearGlaze)) { room.rest(CircleShape, fill = null, appearance) })
            }
        }
        for (count in 3 downTo 1) for (over in places) {
            glass = count
            below = over
            val seen = picture()
            for (at in places.takeLast(count)) {
                val dark = seen.getPixel(at + 80, 80).red < 200
                assertEquals("$count $over $at", over == at, dark)
            }
        }
    }

    /** Android has no public count of this, but tells a listener that it hides from apps. */
    @Test
    fun `Android walks through the page once for each piece of glass over it`() {
        var walks = 0
        val type = Class.forName("android.graphics.RenderNode\$PositionUpdateListener")
        val hears = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> walks++ }
        val node = RenderNode(null).apply { setPosition(0, 0, 10, 10) }
        node.javaClass.getMethod("addPositionUpdateListener", type).invoke(node, hears)
        var glass by mutableIntStateOf(0)
        compose.setContent {
            val page = rememberGraphicsLayer()
            val shows = Modifier.drawWithContent {
                page.record {
                    drawIntoCanvas {
                        // It tells only of another place than the last, so each walk finds two.
                        it.nativeCanvas.drawRenderNode(node)
                        it.nativeCanvas.translate(100f, 0f)
                        it.nativeCanvas.drawRenderNode(node)
                    }
                }
                drawLayer(page)
            }
            Box(shows.fillMaxSize())
            val appearance = Appearance(Tone.Light, solid = false, page)
            repeat(glass) { at ->
                val room = Modifier.offset { IntOffset(at * 101, at * at) }.size(48.dp)
                Box(with(Floating(clearGlaze)) { room.rest(CircleShape, fill = null, appearance) })
            }
        }
        for (count in 0..7) {
            glass = count
            picture()
            walks = 0
            picture()
            assertEquals("$count", 2 * (1 + count), walks)
        }
    }
}
