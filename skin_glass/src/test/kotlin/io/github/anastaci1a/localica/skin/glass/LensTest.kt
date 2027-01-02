package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderNode
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Tone
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a thumb that is held stays the same lens when the solid surface below it turns glass`() {
        val source = MutableInteractionSource()
        var solid by mutableStateOf(true)
        val touches = mutableSetOf<Indication>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val look = Appearance(Tone.Light, solid, rememberGraphicsLayer())
            val thumb = GlassSkin.recipe(Kind.SwitchThumb, Context(GroupKind.List, Kind.Float))
            val (below, pill) = GlassSkin.materials.floating to thumb.material!!
            val touch = pill.touch(look).also(touches::add)
            Box(with(below) { Modifier.size(200.dp).rest(CircleShape, null, look) }) {
                val lies = Modifier.offset(80.dp, 80.dp).indication(source, touch)
                Box(with(pill) { lies.size(37.dp, 24.dp).rest(CircleShape, thumb.fill, look) })
            }
        }
        fun drawn(): ByteArray {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(3000)
            val shown = compose.runOnIdle { compose.activity.picture() }
            return ByteBuffer.allocate(shown.byteCount).also(shown::copyPixelsToBuffer).array()
        }
        val rest = drawn()
        val drag = DragInteraction.Start()
        source.tryEmit(drag)
        val held = drawn()
        solid = false
        drawn()
        solid = true
        assertArrayEquals(held, drawn())
        source.tryEmit(DragInteraction.Stop(drag))
        assertArrayEquals(rest, drawn())
        assertFalse(rest.contentEquals(held))
        assertEquals(1, touches.size)
    }

    private var tone by mutableStateOf<Tone>(Tone.Light)
    private val source = MutableInteractionSource()

    /** The colors that the shadow of iOS gives the page 4 and 10 below a lens. */
    @Test
    fun `the shadow of a held switch has its hue and follows it`() {
        var on by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val look = Appearance(tone, solid = false, rememberGraphicsLayer())
            val context = Context(GroupKind.List, Kind.Page, selected = on)
            val track = GlassSkin.recipe(Kind.SwitchTrack, context).fill!!.at(tone)
            val thumb = GlassSkin.recipe(Kind.SwitchThumb, context)
            val page =
                with(GlassSkin.materials.content) {
                    Modifier.size(200.dp).rest(RectangleShape, null, look)
                }
            Box(page, Alignment.Center) {
                Box(Modifier.size(63.dp, 28.dp).background(track, CircleShape))
                with(thumb.material!!) {
                    val lies = Modifier.indication(source, touch(look)).size(37.dp, 24.dp)
                    Box(lies.rest(CircleShape, thumb.fill, look))
                }
            }
        }
        fun rested(): PixelMap {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1000)
            return compose.runOnIdle { compose.activity.picture() }.asImageBitmap().toPixelMap()
        }
        val found =
            listOf(Tone.Light, Tone.Dark).flatMap { day ->
                tone = day
                // The thumb hears a finger only from its second frame on.
                rested()
                val start = DragInteraction.Start()
                source.tryEmit(start)
                val held =
                    listOf(false, true).flatMap {
                        on = it
                        val colors = rested()
                        listOf(4.dp, 10.dp).map { far ->
                            val below = 100.dp + ofSwitch.large.height / 2 + far
                            with(compose.density) {
                                colors[100.dp.roundToPx(), below.toPx().toInt()]
                            }
                        }
                    }
                source.tryEmit(DragInteraction.Stop(start))
                rested()
                held
            }
        val shades =
            listOf(0xEDEDED, 0xF7F7F7, 0xEBEFEC, 0xF7F8F7, 0x0D0D10, 0x060607, 0x0C110D, 0x050706)
        for ((shade, color) in shades.map { Color(it) } zip found) {
            val apart =
                listOf(color.red - shade.red, color.green - shade.green, color.blue - shade.blue)
            assertTrue("$found", apart.all { abs(it) < 2.5f / 255 })
        }
    }

    /** Its surface is drawn anew before the layer in which it lies. */
    @Test
    fun `a lens that is held before it was drawn is drawn`() {
        compose.setContent {
            val look = Appearance(Tone.Light, solid = false, rememberGraphicsLayer())
            val thumb = GlassSkin.recipe(Kind.SliderThumb, Context(GroupKind.List, Kind.Page))
            val touch = Modifier.indication(source, thumb.material!!.touch(look.copy(tone = tone)))
            val page =
                with(GlassSkin.materials.content) { Modifier.rest(RectangleShape, null, look) }
            Box(page.graphicsLayer()) { Box(Modifier.graphicsLayer().then(touch).size(50.dp)) }
        }
        val window = compose.activity.window.decorView
        fun draw() = window.draw(RenderNode("window").beginRecording(window.width, window.height))
        compose.runOnIdle(::draw)
        compose.mainClock.autoAdvance = false
        tone = Tone.Dark
        compose.waitForIdle()
        // The phone draws nothing in between.
        compose.runOnUiThread {
            compose.mainClock.advanceTimeByFrame()
            source.tryEmit(DragInteraction.Start())
            compose.mainClock.advanceTimeBy(100)
            draw()
        }
    }

    @Test
    fun `a finger keeps the time of the clock, and only animations off stops both`() {
        for (phone in listOf(0.5f, 1f, 3f)) {
            assertEquals(1f, Pace(held = true, phone).scaleFactor)
            assertEquals(phone, Pace(held = false, phone).scaleFactor)
        }
        for (held in listOf(true, false)) assertEquals(0f, Pace(held, phone = 0f).scaleFactor)
    }

    // As iOS 26.6.2 has them: the lift, the bend of the page and its blur, and how high and how far
    // the glass bends.
    @Test
    fun `the numbers of a switch grow evenly with its lift`() {
        val rows =
            listOf(
                floatArrayOf(0.1f, 45.9f, 5.4f, 0.69f, -1.92f),
                floatArrayOf(0.25f, 39.75f, 4.5f, 1.73f, -4.79f),
                floatArrayOf(0.5f, 29.5f, 3f, 3.45f, -9.58f),
                floatArrayOf(1f, 9f, 0f, 6.9f, -19.17f),
            )
        val least = ofSwitch.large.height.value
        for (row in rows) {
            val up = row[0]
            val (high, far, lift) = ofSwitch.clear.at(up)
            val (bend, blur) = ofSwitch.clear.run { page(up) to blur(up) }
            assertArrayEquals(row, floatArrayOf(lift, bend, blur, least * high, least * far), 0.01f)
        }
    }

    // The pixels of a dp, the rows of the track, and the height from which on more is recorded. The
    // first height was read in iOS 26.6.2.
    @Test
    fun `the picture in a switch changes at one height on the way up and down`() {
        val phones = listOf(Triple(3f, 84f, 28.67f), Triple(2.48f, 69f, 28.63f))
        for ((density, rows, change) in phones) {
            val way = (2400..3833).map { it / 100f }
            for (high in way + way.reversed()) {
                val seen = Rect(0f, 0f, 1f, rows).inflate((high * density - rows) / 2).whole()
                assertEquals("$high above", high >= change, seen.top < 0)
                assertEquals("$high below", high >= change, seen.bottom > rows)
            }
        }
    }

    // The table of "A quick tap on a switch" in the model: the milliseconds, then the size, the way
    // in percent, the bend of the page and the pill. The finger lifts after 70 ms.
    @Test
    fun `a tap on a switch runs as the model computes it`() {
        val rows =
            listOf(
                floatArrayOf(60f, 47.7f, 31.3f, 0f, 29f, 0.49f),
                floatArrayOf(120f, 57.7f, 38.1f, 28f, 9.6f, 0.01f),
                floatArrayOf(170f, 59.7f, 39.5f, 62f, 5.7f, 0f),
                floatArrayOf(250f, 56.1f, 37f, 89f, 12.7f, 0.09f),
                floatArrayOf(350f, 43.7f, 28.6f, 98f, 37f, 0.68f),
                floatArrayOf(470f, 36.7f, 23.8f, 100f, 50f, 1f),
            )
        val clock = BroadcastFrameClock()
        runBlocking(clock) {
            val lift = Animatable(0f)
            val way = Animatable(0f)
            fun starts(act: suspend () -> Unit) =
                launch(start = CoroutineStart.UNDISPATCHED) { act() }
            for (now in 0..470) {
                if (now == 0) starts { lift.turn(true, thumbFeel) }
                if (now == 70) starts { way.animateTo(1f, GlassSkin.motion.cross()) }
                if (now == SHORTEST) starts { lift.turn(false, thumbFeel) }
                clock.sendFrame(now * 1_000_000L)
                yield()
                val row = rows.find { it[0] == now.toFloat() } ?: continue
                val up = lift.value
                val (wide, high) = lerp(GlassSkin.spacing.thumb, ofSwitch.large, up)
                val bend = ofSwitch.clear.page(up).coerceAtMost(50f)
                val pill = (1 - up).coerceIn(0f, 1f)
                val seen = floatArrayOf(row[0], wide.value, high.value, 100 * way.value, bend, pill)
                assertArrayEquals(row, seen, 0.2f)
            }
            coroutineContext.cancelChildren()
        }
    }
}
