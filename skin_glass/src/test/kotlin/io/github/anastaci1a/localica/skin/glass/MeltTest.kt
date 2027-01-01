package io.github.anastaci1a.localica.skin.glass

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.media.ImageReader
import android.widget.FrameLayout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Tone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

internal val menu = Size(width = 254f, height = 238f)
internal val button = Rect(left = 201f, top = 1f, right = 245f, bottom = 45f)

/**
 * Frames of the twin that docs/glass_flight.md names, for a round button: the middle and the size
 * of the menu, the middle of the button, the corners of both, the melt, and where the outline is on
 * both sides of the neck. They are frame 3 of the way out, 9 and 15 of the way back, and 15 and 21
 * of one that turns after 100 ms, all at 60 Hz.
 */
private const val TWIN =
    """
    198.4 64.08 80.34 79.21 216.91 29.09 39.6 17.81 18.766 193.26 26.5 232.56 47.29
    189.19 82.46 102.18 100.2 214.63 14.82 36.95 16.25 14.52 194.52 26.37 226.71 38.47
    216.24 33.72 38.03 37.89 221.33 12.12 17.96 20.85 5.667 200.52 19.51 236.55 28
    185.52 86.79 110.86 108.48 213.73 16.36 54.24 15.62 14.368 193.68 28.17 220.81 39.03
    212.78 37.21 46.22 45.95 220.47 13.32 22.98 20.26 5.571 198.28 17.91 235.84 30.01
    """

// The passes of iOS as 6.5e of the model gives them: how far from the middle, and how much.
private val byFour =
    listOf(
        0.0 to 0.18899369 / 2,
        1.9716856 to 0.16900714,
        3.9435523 to 0.12085755,
        5.9157763 to 0.06910989,
        7.8885255 to 0.03159967,
        9.8619537 to 0.01155237,
        11.8362007 to 0.00337652,
    )
private val byTwo =
    listOf(
        0.0 to 0.25342491 / 2,
        1.9513265 to 0.20945647,
        3.9035668 to 0.11824646,
        5.8575673 to 0.04558462,
    )

/** The blur of one round, by 6.5d and 6.5f. */
private fun round(variance: Double): List<Pair<Double, Double>> {
    fun high(at: Int) = exp(-at * at / (2 * variance))
    if (variance <= 0.6) return listOf(4 * high(1) / (1 + 2 * high(1)).pow(2) to 0.5)
    val all = (-13..13).sumOf(::high)
    val pairs =
        (2..12 step 2)
            .map {
                it + high(it + 1) / (high(it) + high(it + 1)) to (high(it) + high(it + 1)) / all
            }
            .filter { it.second >= 0.002 }
    return pairs + (high(1) / (0.5 + high(1)) to 0.5 - pairs.sumOf { it.second })
}

internal typealias Depths = List<FloatArray>

/** What lies at a place between the middles of two pixels. Beyond the last one is that again. */
private fun FloatArray.at(place: Double): Double {
    val from = floor(place - 0.5)
    val part = place - 0.5 - from
    val one = this[from.toInt().coerceIn(indices)]
    val next = this[(from.toInt() + 1).coerceIn(indices)]
    return one * (1 - part) + next * part
}

internal fun Depths.at(place: Offset): Float {
    val down = map { it.at(place.x.toDouble()).toFloat() }.toFloatArray()
    return down.at(place.y.toDouble()).toFloat()
}

/** A pass that makes this so many times smaller [by] sums on both sides, across and then down. */
private fun Depths.passed(by: Int, sums: List<Pair<Double, Double>>): Depths {
    fun Depths.turned() = first().indices.map { x -> FloatArray(size) { y -> this[y][x] } }
    fun Depths.across() = map { row ->
        FloatArray(row.size / by) { to ->
            val at = (to + 0.5) * by
            sums.sumOf { (far, much) -> much * (row.at(at - far) + row.at(at + far)) }.toFloat()
        }
    }
    return across().turned().across().turned()
}

/**
 * The outline of iOS by a plain sum of its passes, as 6.5 tells them, and how large its pixels are.
 */
private fun Depths.blurred(melt: Float): Pair<Depths, Int> {
    var left = (3.0 * melt).pow(2)
    val much = left > 100
    var large = 1
    var all = this
    while (left / 16 - 1.1025 >= if (much) 7.5 else 3.5) {
        all = all.passed(by = 4, byFour)
        left = left / 16 - 1.1025
        large *= 4
    }
    while (left > if (much) 56.25 else 12.25) {
        all = all.passed(by = 2, byTwo)
        left = left / 4 - 2.56
        large *= 2
    }
    val rounds = ceil(left / 37.21).toInt()
    repeat(rounds) { all = all.passed(by = 1, round(left / rounds)) }
    return all to large
}

/** What the phone's own renderer makes of it, with 3 pixels for a dp as iOS has. */
internal fun drawn(size: IntSize, draw: DrawScope.() -> Unit): Bitmap {
    val reader = ImageReader.newInstance(size.width, size.height, PixelFormat.RGBA_8888, 1)
    val renderer = HardwareRenderer()
    val root = RenderNode("root")
    root.setPosition(0, 0, size.width, size.height)
    val canvas = Canvas(root.beginRecording())
    val all = Size(size.width.toFloat(), size.height.toFloat())
    CanvasDrawScope().draw(Density(density = 3f), LayoutDirection.Ltr, canvas, all, draw)
    root.endRecording()
    renderer.setSurface(reader.surface)
    renderer.setContentRoot(root)
    renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
    return reader.use {
        val plane = it.acquireNextImage().planes[0]
        val made = Bitmap.createBitmap(plane.rowStride / 4, size.height, Bitmap.Config.ARGB_8888)
        made.copyPixelsFromBuffer(plane.buffer)
        renderer.destroy()
        made
    }
}

internal fun Rim.box() = Rect(away - size.center, size)

/** This frame with its button, in the place of the menu at rest. */
internal fun Flight.glass(time: Long): Rim {
    val now = checkNotNull(at(time))
    val one = now.menu(menu, button, density = 1f)
    val two = now.button(menu, button, round = 22f, density = 1f)
    val other = Rim(two.box.size * 3f, two.corner * 3, two.box.center * 3f)
    return Rim(
        one.box.size * 3f,
        one.corner * 3,
        one.box.center * 3f,
        other,
        now.melt * 3,
    )
}

@RunWith(RobolectricTestRunner::class)
class MeltTest {
    private val layers = GraphicsContext(FrameLayout(RuntimeEnvironment.getApplication()))
    private val melt = Melt(layers::createGraphicsLayer)
    private val reads = layers.createGraphicsLayer()
    private val program =
        RuntimeShader(
            EDGE +
                INPUT +
                OUTLINE +
                "half4 main(float2 at) { return pack(outline((at - middle) / dp, -1).z); }"
        )

    /**
     * The depth in each pixel from a [corner] on. Without a melt it is that in the nearer piece.
     */
    private fun read(glass: Rim, corner: Offset, size: IntSize, melts: Boolean): Depths {
        val picture =
            drawn(size) {
                val melted = if (melts) melt.run { melted(glass) } else null
                program.outline(glass, -corner, density, Offset(1f, 1f))
                program.reads(melted, down = 0f)
                val effect = RenderEffect.createRuntimeShaderEffect(program, "blurred")
                reads.renderEffect = effect.asComposeRenderEffect()
                reads.record(size) {
                    if (melted == null) drawRect(Color.Black) else drawLayer(melted.picture)
                }
                drawLayer(reads)
            }
        val row = IntArray(size.width)
        return List(size.height) { y ->
            picture.getPixels(row, 0, size.width, 0, y, size.width, 1)
            FloatArray(size.width) { (row[it] and 0xffffff) / 16384f - 512 }
        }
    }

    /** The depth at a place in this glass, by iOS and by ours. */
    internal fun Rim.depths(): List<(Offset) -> Float> {
        val one = box()
        val two = checkNotNull(other).box()
        // iOS begins its pixels here, a whole number of them from the middle of the menu.
        val before = 2.8f * melt
        val left = floor(minOf(one.left, two.left) - before - away.x) + away.x
        val top = floor(minOf(one.top, two.top) - before - away.y) + away.y
        val corner = Offset(left, top)
        val size =
            IntSize(
                filled(maxOf(one.right, two.right) + before - left),
                filled(maxOf(one.bottom, two.bottom) + before - top),
            )
        val (sum, large) = read(this, corner, size, melts = false).blurred(melt / 3)
        val ours = read(this, corner, size, melts = true)
        return listOf({ sum.at((it - corner) / large.toFloat()) }, { ours.at(it - corner) })
    }

    /** How wide the glass is in dp at a [neck], along a way [across] that. */
    private fun wide(neck: Offset, across: Offset, depth: (Offset) -> Float): Float {
        fun side(way: Offset): Float {
            val depths = generateSequence(0) { it + 1 }.map { depth(neck + way * (it / 4f)) }
            val inside = depths.takeWhile { it > 0 }.toList()
            if (inside.isEmpty()) return 0f
            return inside.size - 1 + inside.last() / (inside.last() - depths.elementAt(inside.size))
        }
        return (side(across) + side(-across)) / 12
    }

    /** Holds the neck to iOS from a [frame] at 60 Hz on, and gives how many frames have one. */
    private fun necks(flight: Flight, frame: Int): Int =
        generateSequence(frame) { it + 1 }
            .map { flight.glass(it * 1000 * MILLIS / 60) }
            .takeWhile { it.melt > 1.17f * 3 }
            .filterNot { it.holds(it.other!!) || it.other!!.holds(it) }
            .count { glass ->
                val (right, ours) = glass.depths()
                val end = glass.other!!.away
                val neck = (0..200).map { lerp(glass.away, end, it / 200f) }.minBy(right)
                val along = (end - glass.away).run { this / getDistance() }
                val across = Offset(-along.y, along.x)
                val wide = wide(neck, across, right)
                assertEquals(wide, wide(neck, across, ours), 0.15f)
                wide > 0
            }

    @Test
    fun `the plain sum has the outline of iOS`() {
        for (frame in TWIN.trim().lines().map { it.trim().split(" ").map(String::toFloat) }) {
            fun places(from: List<Float>) = from.chunked(2) { Offset(it[0], it[1]) * 3f }
            val (at, size, to) = places(frame.take(6))
            val (corner, round, melt) = frame.drop(6).map { it * 3 }
            val other = Rim(Size(2 * round, 2 * round), round, to)
            val (right) = Rim(Size(size.x, size.y), corner, at, other, melt).depths()
            for (end in places(frame.drop(9))) {
                assertEquals(0f, right(end), 0.02f)
            }
        }
    }

    @Test
    fun `the neck of a flying menu is as wide as that of iOS`() {
        val round = 26 / menu.width
        val opens =
            Flight(way = 0f, corner = 0.5f).apply { open(time = 0, round, kick = 80f, strong = 0f) }
        val closes = Flight(way = 1f, round).apply { close(time = 0, kick = 80f, strong = 0f) }
        val turns =
            Flight(way = 0f, corner = 0.5f).apply { open(time = 0, round, kick = 80f, strong = 0f) }
        turns.close(100 * MILLIS, kick = 80f, strong = 0f)
        val seen = necks(opens, 1) + necks(closes, 1) + necks(turns, 7)
        assertTrue("$seen", seen > 25)
    }

    @Test
    fun `glass that the window cuts has the pixels of the whole`() {
        // Here the picture of the melt is wider than what the window leaves of the glass.
        val flight =
            Flight(way = 1f, corner = 0.1f).apply { close(time = 0, kick = 80f, strong = 0f) }
        val glass = flight.glass(250 * MILLIS)
        val box = Rect(Offset(0f, 128f), radius = 800f)
        val now = Frame(glass, box, menu = box, grows = Offset(1f, 1f), fill = null, share = 1f) {}
        val strip = IntRect(684, 128, 748, 384)
        fun colors(window: IntRect): List<Int> {
            val behind = layers.createGraphicsLayer()
            behind.topLeft = window.topLeft
            val look = Appearance(Tone.Light, solid = false, behind)
            val pane = Pane(::clearFace, layers::createGraphicsLayer, melts = true) { look }
            val picture =
                drawn(IntSize(768, 384)) {
                    behind.record(window.size) { drawRect(Color.Gray) }
                    drawRect(Color.Blue)
                    pane.run { recorded(now, Offset.Zero, sees(now, Offset.Zero), Part()) {} }()
                }
            return List(64 * 256) { picture.getPixel(strip.left + it % 64, strip.top + it / 64) }
        }
        val whole = colors(IntRect(0, 0, 768, 384))
        val cut = colors(strip)
        val right = whole.drop(71 * 64).take(64) // of the neck
        assertNotEquals(AndroidColor.BLUE, right.first())
        assertEquals(AndroidColor.BLUE, right.last())
        for (color in
            listOf(AndroidColor::red, AndroidColor::green, AndroidColor::blue)) assertTrue(
            whole.indices.all { abs(color(whole[it]) - color(cut[it])) <= 1 }
        )
    }

    @Test
    fun `a page is blurred again only for another part of it`() {
        val made = mutableListOf<GraphicsLayer>()
        val behind = layers.createGraphicsLayer()
        val look = Appearance(Tone.Light, solid = false, behind)
        val pane = Pane(::clearFace, { layers.createGraphicsLayer().also(made::add) }) { look }
        val box = Rect(Offset(100f, 100f), Size(400f, 400f))
        val glass = Rim(box.size, corner = 20f)
        val now = Frame(glass, box, menu = box, grows = Offset(1f, 1f), fill = null, share = 1f)
        drawn(IntSize(768, 768)) {
            behind.record { drawRect(Color.Gray) }
            val seen = pane.run { sees(now, Offset.Zero) }
            fun blurs(part: IntRect): Boolean {
                val copy = made.first()
                copy.record(IntSize(1, 1)) {}
                pane.run { recorded(now, Offset.Zero, part, Part()) {} }
                return copy.size != IntSize(1, 1)
            }
            assertEquals(
                listOf(true, false, true),
                listOf(seen, seen, seen.deflate(1)).map(::blurs),
            )
        }
    }
}
